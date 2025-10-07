package FiveStage
import chisel3._
import chisel3.experimental.MultiIOModule

class InstructionFetch extends MultiIOModule {

  // Don't touch
  val testHarness = IO(
    new Bundle {
      val IMEMsetup = Input(new IMEMsetupSignals)
      val PC        = Output(UInt())
    }
  )

  /**
    * TODO: Add input signals for handling events such as jumps
    * TODO: Add output signal for the instruction. 
    * The instruction is of type Bundle, which means that you must
    * use the same syntax used in the testHarness for IMEM setup signals
    * further up.
    */
  val io = IO(
    new Bundle {
      val PC = Output(UInt())
      val instruction = Output(new Instruction)

      // Control flow inputs from later pipeline stages
      val jumpTarget = Input(UInt(32.W))    // Target address for jumps (JAL/JALR)
      val jumpEnable = Input(Bool())        // Signal from MEM stage for jumps

      val branchTarget = Input(UInt(32.W))  // Target address for branches
      val branchTaken = Input(Bool())       // Signal from EX stage for taken branches

      val stall = Input(Bool())
    })

  val IMEM = Module(new IMEM)
  val PC   = RegInit(UInt(32.W), 0.U)  // Program counter register

  /**
    * Setup. You should not change this code
    */
  IMEM.testHarness.setupSignals := testHarness.IMEMsetup
  testHarness.PC := IMEM.testHarness.requestedAddress

  /**
    * TODO: Your code here.
    * 
    * You should expand on or rewrite the code below.
    */
  io.PC := PC
  IMEM.io.instructionAddress := PC

  // PC update logic with priority: jumps > branches > sequential
  when(!io.stall) {
    when(io.jumpEnable) {
      PC := io.jumpTarget
    }.elsewhen(io.branchTaken) {
      PC := io.branchTarget
    }.otherwise {
      PC := PC + 4.U  // Normal sequential execution (4 bytes per instruction)
    }
  }

  val instruction = Wire(new Instruction)
  instruction := IMEM.io.instruction.asTypeOf(new Instruction)

  io.instruction := instruction

  /**
    * Setup. You should not change this code.
    */
  when(testHarness.IMEMsetup.setup) {
    PC := 0.U
    instruction := Instruction.NOP  // Override with NOP during setup
  }
}
