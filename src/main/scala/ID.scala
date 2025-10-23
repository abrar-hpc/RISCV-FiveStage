package FiveStage
import chisel3._
import chisel3.util.{ BitPat, MuxCase, MuxLookup }
import chisel3.experimental.MultiIOModule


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
      val PC             = Input(UInt())

      val imm            = Output(UInt(32.W))

      val jump           = Output(Bool())
      val branch         = Output(Bool())
      val branchtype     = Output(UInt(3.W))

      val memWrite       = Output(Bool())
      val memRead        = Output(Bool())

      val ALUop          = Output(UInt(4.W))
      val readData1      = Output(UInt(32.W))
      val op1Select      = Output(UInt(1.W))
      val readData2      = Output(UInt(32.W))
      val op2Select      = Output(UInt(1.W))

      val rs1            = Output(UInt(32.W))
      val rs2            = Output(UInt(32.W))

      val writeData      = Input(UInt(32.W))

      val regWrite_out   = Output(Bool())
      val regWrite_in    = Input(Bool())
      val registerRd_out = Output(UInt(32.W))
      val registerRd_in  = Input(UInt(32.W))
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

  /*
   * Your code here
   */
  io.memWrite := decoder.controlSignals.memWrite
  io.memRead := decoder.controlSignals.memRead

  io.regWrite_out := decoder.controlSignals.regWrite
  io.registerRd_out := Mux(decoder.controlSignals.regWrite, io.instruction.registerRd, 0.U)

  io.jump   := decoder.controlSignals.jump
  io.branch := decoder.controlSignals.branch
  io.branchtype := decoder.branchType

  registers.io.readAddress1 := io.instruction.registerRs1
  registers.io.readAddress2 := io.instruction.registerRs2
  registers.io.writeEnable  := io.regWrite_in
  registers.io.writeAddress := io.registerRd_in
  registers.io.writeData    := io.writeData

  decoder.instruction := io.instruction

  io.readData1 := Mux(io.instruction.registerRs1 === io.registerRd_in & io.registerRd_in =/= 0.U, io.writeData, registers.io.readData1)
  io.op1Select := decoder.op1Select
  io.readData2 := Mux(io.instruction.registerRs2 === io.registerRd_in & io.registerRd_in =/= 0.U, io.writeData, registers.io.readData2)
  io.op2Select := decoder.op2Select

  io.rs1 := io.instruction.registerRs1
  io.rs2 := io.instruction.registerRs2

  io.ALUop := decoder.ALUop

  val rawImm = MuxLookup(decoder.immType, 0.S(32.W), Seq(
    ImmFormat.ITYPE -> io.instruction.immediateIType,
    ImmFormat.STYPE -> io.instruction.immediateSType,
    ImmFormat.BTYPE -> io.instruction.immediateBType,
    ImmFormat.UTYPE -> io.instruction.immediateUType,
    ImmFormat.JTYPE -> io.instruction.immediateJType
  ))

  io.imm := rawImm.pad(32).asUInt
}
