package FiveStage
import chisel3._
import chisel3.util._
import chisel3.experimental.MultiIOModule


class MemoryFetch() extends MultiIOModule {


  // Don't touch the test harness
  val testHarness = IO(
    new Bundle {
      val DMEMsetup      = Input(new DMEMsetupSignals)
      val DMEMpeek       = Output(UInt(32.W))

      val testUpdates    = Output(new MemUpdates)
    })

  val io = IO(
    new Bundle {
      val memWrite    = Input(Bool())
      val memRead     = Input(Bool())
      val readData2   = Input(UInt(32.W))
      val aluResult   = Input(UInt(32.W))

      val memOut     = Output(UInt(32.W))
      val maybeStall = Output(Bool())
    })

  val DMEM = Module(new DMEM)


  /**
    * Setup. You should not change this code
    */
  DMEM.testHarness.setup  := testHarness.DMEMsetup
  testHarness.DMEMpeek    := DMEM.io.dataOut
  testHarness.testUpdates := DMEM.testHarness.testUpdates


  /**
    * Your code here.
    */

  val memReadDelayer = RegInit(false.B)
  memReadDelayer := io.memRead
  val aluResultDelayer = RegInit(0.U(32.W))
  aluResultDelayer := io.aluResult

  DMEM.io.dataIn      := io.readData2
  DMEM.io.dataAddress := io.aluResult
  DMEM.io.writeEnable := io.memWrite

  io.memOut := Mux(memReadDelayer, DMEM.io.dataOut, aluResultDelayer)

  io.maybeStall := io.memRead
}
