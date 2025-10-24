package FiveStage
import chisel3._
import chisel3.util._
import chisel3.experimental.MultiIOModule

/**
 * Memory (MEM) Stage
 * Handles memory read/write operations
 * Selects between memory data and ALU result for write-back
 */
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
      val memWriteEn     = Input(Bool())
      val memReadEn      = Input(Bool())
      val memWriteData   = Input(UInt(32.W))
      val memAddress     = Input(UInt(32.W))

      val wbDataOut      = Output(UInt(32.W))  // Data for write-back
      val loadInProgress = Output(Bool())      // Signal load to EX
    })

  val DMEM = Module(new DMEM)

  /**
    * Setup. You should not change this code
    */
  DMEM.testHarness.setup  := testHarness.DMEMsetup
  testHarness.DMEMpeek    := DMEM.io.dataOut
  testHarness.testUpdates := DMEM.testHarness.testUpdates

  // Delay signals for synchronous memory timing
  val memReadPrevCycle = RegInit(false.B)
  memReadPrevCycle := io.memReadEn
  
  val aluResultPrevCycle = RegInit(0.U(32.W))
  aluResultPrevCycle := io.memAddress

  // Connect data memory
  DMEM.io.dataIn      := io.memWriteData
  DMEM.io.dataAddress := io.memAddress
  DMEM.io.writeEnable := io.memWriteEn

  // Select write-back data: memory data if load, else ALU result
  io.wbDataOut := Mux(memReadPrevCycle, DMEM.io.dataOut, aluResultPrevCycle)

  // Signal to EX stage for load-use hazard detection
  io.loadInProgress := io.memReadEn
}
