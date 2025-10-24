package FiveStage
import chisel3._
import chisel3.experimental.MultiIOModule

/**
 * Instruction Fetch (IF) Stage with Fast Branch Handling support
 * Fetches instructions from memory and manages PC updates
 * Handles both early branches (from ID) and late branches (from EX)
 * Early branch signal is already registered in ID to avoid combinational loops
 */
class InstructionFetch extends MultiIOModule {

  // Don't touch
  val testHarness = IO(
    new Bundle {
      val IMEMsetup = Input(new IMEMsetupSignals)
      val PC        = Output(UInt())
    }
  )

  val io = IO(
    new Bundle {
      // Early branch (from ID stage - BEQ/BNE) - already registered
      val earlyBranchTaken  = Input(Bool())
      val earlyBranchTarget = Input(UInt(32.W))
      
      // Late branch (from EX stage - BGE/BLT/jumps)
      val lateBranchTaken   = Input(Bool())
      val lateBranchTarget  = Input(UInt(32.W))

      val currentPC      = Output(UInt())     // Current program counter
      val instruction    = Output(new Instruction)

      val stallPipeline  = Input(Bool())      // Stall signal from hazard detection
    })

  val IMEM = Module(new IMEM)
  val programCounter = RegInit(UInt(32.W), 0.U)

  /**
    * Setup. You should not change this code
    */
  IMEM.testHarness.setupSignals := testHarness.IMEMsetup
  testHarness.PC := IMEM.testHarness.requestedAddress

  // Delay late branch signal for proper NOP insertion timing
  val lateBranchPrev = RegInit(false.B)
  lateBranchPrev := io.lateBranchTaken

  // PC update logic with priority: early branch > late branch > stall > increment
  // Early branch is already registered in ID, so no combinational loop here
  when(io.earlyBranchTaken) {
    // Early branch from ID (BEQ/BNE with no hazard)
    programCounter := io.earlyBranchTarget
  }.elsewhen(io.lateBranchTaken) {
    // Late branch from EX (BGE/BLT/jumps or BEQ/BNE with hazard)
    programCounter := io.lateBranchTarget
  }.elsewhen(io.stallPipeline) {
    // Stall: hold current PC
    programCounter := programCounter
  }.otherwise {
    // Normal: increment by 4
    programCounter := programCounter + 4.U
  }
  
  io.currentPC := programCounter
  IMEM.io.instructionAddress := programCounter

  // Fetch instruction from memory
  val fetchedInstr = Wire(new Instruction)
  fetchedInstr := IMEM.io.instruction.asTypeOf(new Instruction)
  
  // Insert NOP if:
  // - Early branch taken (already registered, so check directly)
  // - Late branch was taken in previous cycle
  val insertNOP = io.earlyBranchTaken || lateBranchPrev
  io.instruction := Mux(insertNOP, Instruction.NOP, fetchedInstr)

  /**
    * Setup. You should not change this code.
    */
  when(testHarness.IMEMsetup.setup) {
    programCounter := 0.U
    fetchedInstr := Instruction.NOP
  }
}
