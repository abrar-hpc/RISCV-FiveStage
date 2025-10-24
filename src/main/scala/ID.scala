package FiveStage
import chisel3._
import chisel3.util.{ BitPat, MuxCase, MuxLookup }
import chisel3.experimental.MultiIOModule

/**
 * Instruction Decode (ID) Stage with Fast Branch Handling
 * Decodes instructions, reads registers, generates immediates
 * Resolves BEQ/BNE branches early (in ID instead of EX) when no data hazard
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
      val earlyBranchTaken  = Output(Bool())      // Branch resolved in ID (delayed by 1 cycle)
      val earlyBranchTarget = Output(UInt(32.W))  // Target address
      val isEarlyBranch     = Output(Bool())      // This is a BEQ/BNE
      
      // Hazard detection inputs (from later stages)
      val exDestReg      = Input(UInt(32.W))   // Destination in EX stage
      val memDestReg     = Input(UInt(32.W))   // Destination in MEM stage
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

  // ========== FAST BRANCH HANDLING ==========
  
  // Identify BEQ and BNE (simple equality branches)
  val isBEQ = decoder.branchType === branchType.beq
  val isBNE = decoder.branchType === branchType.neq
  val isSimpleBranch = isBEQ || isBNE
  
  // Check for data hazards on branch operands
  val rs1HasHazard = (io.instruction.registerRs1 =/= 0.U) && 
                     ((io.instruction.registerRs1 === io.exDestReg) ||
                      (io.instruction.registerRs1 === io.memDestReg))
                      
  val rs2HasHazard = (io.instruction.registerRs2 =/= 0.U) && 
                     ((io.instruction.registerRs2 === io.exDestReg) ||
                      (io.instruction.registerRs2 === io.memDestReg))
  
  val hasDataHazard = rs1HasHazard || rs2HasHazard
  
  // Detect if current instruction is a NOP (flushed instruction)
  val isNOP = io.instruction.asUInt === Instruction.NOP.asUInt
  
  // Can only resolve early if:
  // 1. It's a simple branch (BEQ or BNE)
  // 2. It's actually a branch instruction
  // 3. No data hazards on the operands
  // 4. Not a NOP (flushed instruction)
  val canResolveEarly = isSimpleBranch && 
                        decoder.controlSignals.branch && 
                        !hasDataHazard &&
                        !isNOP
  
  // Evaluate branch condition
  val branchCondition = Wire(Bool())
  when(isBEQ) {
    branchCondition := io.regData1 === io.regData2
  }.elsewhen(isBNE) {
    branchCondition := io.regData1 =/= io.regData2
  }.otherwise {
    branchCondition := false.B
  }
  
  // Calculate branch target (PC + immediate)
  val branchTarget = io.pcIn + io.immediate
  
  // Register outputs to break combinational loop
  val earlyBranchTakenReg = RegInit(false.B)
  val earlyBranchTargetReg = RegInit(0.U(32.W))
  val isEarlyBranchReg = RegInit(false.B)
  
  earlyBranchTakenReg := canResolveEarly && branchCondition
  earlyBranchTargetReg := branchTarget
  isEarlyBranchReg := canResolveEarly
  
  // Output registered signals
  io.earlyBranchTaken := earlyBranchTakenReg
  io.earlyBranchTarget := earlyBranchTargetReg
  io.isEarlyBranch := isEarlyBranchReg
}
