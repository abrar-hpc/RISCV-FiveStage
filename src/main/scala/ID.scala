package FiveStage
import chisel3._
import chisel3.util.{ BitPat, MuxCase, MuxLookup }
import chisel3.experimental.MultiIOModule

/**
 * Instruction Decode (ID) Stage with FULL Fast Branch Handling
 * Decodes instructions, reads registers, generates immediates
 * Resolves BEQ/BNE branches early WITH FORWARDING from EX/MEM/WB stages
 * Only falls back to EX for load-use hazards
 */
class InstructionDecode extends MultiIOModule {

  // Don't touch the test harness
  val testHarness = IO(
    new Bundle {
      val registerSetup = Input(new RegisterSetupSignals)
      val registerPeek  = Output(UInt(32.W))
      val testUpdates   = Output(new RegisterUpdates)
    })

  val io = IO(
    new Bundle {
      val instruction    = Input(new Instruction)
      val pcIn           = Input(UInt())

      val immediate      = Output(UInt(32.W))

      val jumpSignal     = Output(Bool())
      val branchSignal   = Output(Bool())
      val branchType     = Output(UInt(3.W))

      val memWriteSig    = Output(Bool())
      val memReadSig     = Output(Bool())

      val aluOperation   = Output(UInt(4.W))
      val regData1       = Output(UInt(32.W))
      val op1Selector    = Output(UInt(1.W))
      val regData2       = Output(UInt(32.W))
      val op2Selector    = Output(UInt(1.W))

      val sourceReg1     = Output(UInt(32.W))  // rs1 address
      val sourceReg2     = Output(UInt(32.W))  // rs2 address

      val wbData         = Input(UInt(32.W))   // Write-back data

      val regWriteOut    = Output(Bool())      // Register write enable (to next stage)
      val regWriteIn     = Input(Bool())       // Register write enable (from WB)
      val destRegOut     = Output(UInt(32.W))  // Destination register (to next stage)
      val destRegIn      = Input(UInt(32.W))   // Destination register (from WB)
      
      // Fast branch handling outputs (registered to avoid combinational loop)
      val earlyBranchTaken  = Output(Bool())      // Branch resolved in ID
      val earlyBranchTarget = Output(UInt(32.W))  // Target address
      val isEarlyBranch     = Output(Bool())      // This is a BEQ/BNE that was resolved early
      
      // Forwarding inputs from EX stage (EX/MEM barrier)
      val exAluResult    = Input(UInt(32.W))   // ALU result from EX
      val exDestReg      = Input(UInt(32.W))   // Destination register in EX
      val exRegWrite     = Input(Bool())       // EX will write to register
      val exMemRead      = Input(Bool())       // EX is doing a load (for load-use detection)
      
      // Forwarding inputs from MEM stage (MEM/WB barrier)
      val memWbData      = Input(UInt(32.W))   // Data from MEM stage
      val memDestReg     = Input(UInt(32.W))   // Destination register in MEM
      val memRegWrite    = Input(Bool())       // MEM will write to register
    }
  )

  val registers = Module(new Registers)
  val decoder   = Module(new Decoder).io

  /**
    * Setup. You should not change this code
    */
  registers.testHarness.setup := testHarness.registerSetup
  testHarness.registerPeek    := registers.io.readData1
  testHarness.testUpdates     := registers.testHarness.testUpdates

  // Connect decoder
  decoder.instruction := io.instruction

  // Output control signals
  io.memWriteSig := decoder.controlSignals.memWrite
  io.memReadSig  := decoder.controlSignals.memRead
  io.regWriteOut := decoder.controlSignals.regWrite
  io.destRegOut  := Mux(decoder.controlSignals.regWrite, io.instruction.registerRd, 0.U)

  io.jumpSignal   := decoder.controlSignals.jump
  io.branchSignal := decoder.controlSignals.branch
  io.branchType   := decoder.branchType

  // Register file connections
  registers.io.readAddress1 := io.instruction.registerRs1
  registers.io.readAddress2 := io.instruction.registerRs2
  registers.io.writeEnable  := io.regWriteIn
  registers.io.writeAddress := io.destRegIn
  registers.io.writeData    := io.wbData

  // Internal forwarding for same-cycle write-read
  val forwardRs1 = (io.instruction.registerRs1 === io.destRegIn) && 
                   (io.destRegIn =/= 0.U) && io.regWriteIn
  val forwardRs2 = (io.instruction.registerRs2 === io.destRegIn) && 
                   (io.destRegIn =/= 0.U) && io.regWriteIn
  
  io.regData1 := Mux(forwardRs1, io.wbData, registers.io.readData1)
  io.op1Selector := decoder.op1Select
  io.regData2 := Mux(forwardRs2, io.wbData, registers.io.readData2)
  io.op2Selector := decoder.op2Select

  io.sourceReg1 := io.instruction.registerRs1
  io.sourceReg2 := io.instruction.registerRs2

  io.aluOperation := decoder.ALUop

  // Generate immediate based on format
  val rawImmediate = MuxLookup(decoder.immType, 0.S(32.W), Seq(
    ImmFormat.ITYPE -> io.instruction.immediateIType,
    ImmFormat.STYPE -> io.instruction.immediateSType,
    ImmFormat.BTYPE -> io.instruction.immediateBType,
    ImmFormat.UTYPE -> io.instruction.immediateUType,
    ImmFormat.JTYPE -> io.instruction.immediateJType
  ))

  io.immediate := rawImmediate.pad(32).asUInt

  // ========== FULL FAST BRANCH HANDLING WITH FORWARDING ==========
  
  // Identify BEQ and BNE (simple equality branches)
  val isBEQ = decoder.branchType === branchType.beq
  val isBNE = decoder.branchType === branchType.neq
  val isSimpleBranch = isBEQ || isBNE
  
  // Detect if current instruction is a NOP (flushed instruction)
  val isNOP = io.instruction.asUInt === Instruction.NOP.asUInt
  
  // ===== FORWARDING LOGIC FOR RS1 =====
  val forwardedRs1 = Wire(UInt(32.W))
  val rs1 = io.instruction.registerRs1
  
  when(rs1 === 0.U) {
    // x0 is always 0
    forwardedRs1 := 0.U
  }.elsewhen((rs1 === io.exDestReg) && io.exRegWrite && !io.exMemRead) {
    // Forward from EX stage (highest priority, but not if it's a load)
    forwardedRs1 := io.exAluResult
  }.elsewhen((rs1 === io.memDestReg) && io.memRegWrite) {
    // Forward from MEM stage
    forwardedRs1 := io.memWbData
  }.otherwise {
    // Use value from register file (with internal forwarding)
    forwardedRs1 := io.regData1
  }
  
  // ===== FORWARDING LOGIC FOR RS2 =====
  val forwardedRs2 = Wire(UInt(32.W))
  val rs2 = io.instruction.registerRs2
  
  when(rs2 === 0.U) {
    // x0 is always 0
    forwardedRs2 := 0.U
  }.elsewhen((rs2 === io.exDestReg) && io.exRegWrite && !io.exMemRead) {
    // Forward from EX stage (highest priority, but not if it's a load)
    forwardedRs2 := io.exAluResult
  }.elsewhen((rs2 === io.memDestReg) && io.memRegWrite) {
    // Forward from MEM stage
    forwardedRs2 := io.memWbData
  }.otherwise {
    // Use value from register file (with internal forwarding)
    forwardedRs2 := io.regData2
  }
  
  // ===== LOAD-USE HAZARD DETECTION =====
  // Can't forward if EX stage has a load that will write to our source registers
  // The data won't be available until MEM stage
  val rs1LoadUseHazard = (rs1 === io.exDestReg) && io.exMemRead && (rs1 =/= 0.U)
  val rs2LoadUseHazard = (rs2 === io.exDestReg) && io.exMemRead && (rs2 =/= 0.U)
  val hasLoadUseHazard = rs1LoadUseHazard || rs2LoadUseHazard
  
  // Can resolve early if:
  // 1. It's a simple branch (BEQ or BNE)
  // 2. It's actually a branch instruction
  // 3. NO load-use hazard (data is available via forwarding or register file)
  // 4. Not a NOP (flushed instruction)
  val canResolveEarly = isSimpleBranch && 
                        decoder.controlSignals.branch && 
                        !hasLoadUseHazard &&
                        !isNOP
  
  // Evaluate branch condition using FORWARDED values
  val branchCondition = Wire(Bool())
  when(isBEQ) {
    branchCondition := forwardedRs1 === forwardedRs2
  }.elsewhen(isBNE) {
    branchCondition := forwardedRs1 =/= forwardedRs2
  }.otherwise {
    branchCondition := false.B
  }
  
  // Calculate branch target (PC + immediate)
  val branchTarget = io.pcIn + io.immediate
  
  // Register outputs to break combinational loop
  val earlyBranchTakenReg = RegInit(false.B)
  val earlyBranchTargetReg = RegInit(0.U(32.W))
  val isEarlyBranchReg = RegInit(false.B)
  
  // Update registers
  earlyBranchTakenReg := canResolveEarly && branchCondition
  earlyBranchTargetReg := branchTarget
  isEarlyBranchReg := canResolveEarly
  
  // Output registered signals
  io.earlyBranchTaken := earlyBranchTakenReg
  io.earlyBranchTarget := earlyBranchTargetReg
  io.isEarlyBranch := isEarlyBranchReg
}
