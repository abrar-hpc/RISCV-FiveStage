package FiveStage
import chisel3._
import chisel3.experimental.MultiIOModule

/**
 * Instruction Fetch (IF) Stage
 * Fetches instructions from memory and manages PC updates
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
      val branchTarget   = Input(UInt(32.W))  // Target address for branch/jump
      val takeBranch     = Input(Bool())      // Branch/jump taken signal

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

  // Delay branch signal for NOP insertion timing
  val branchTakenPrev = RegInit(false.B)
  branchTakenPrev := io.takeBranch

  // PC update logic: branch > stall > increment
  programCounter := Mux(io.takeBranch, io.branchTarget, 
                      Mux(io.stallPipeline, programCounter, programCounter + 4.U))
  
  io.currentPC := programCounter
  IMEM.io.instructionAddress := programCounter

  // Fetch instruction from memory
  val fetchedInstr = Wire(new Instruction)
  fetchedInstr := IMEM.io.instruction.asTypeOf(new Instruction)
  
  // Insert NOP if branch was taken in previous cycle
  io.instruction := Mux(branchTakenPrev, Instruction.NOP, fetchedInstr)

  /**
    * Setup. You should not change this code.
    */
  when(testHarness.IMEMsetup.setup) {
    programCounter := 0.U
    fetchedInstr := Instruction.NOP
  }
}
