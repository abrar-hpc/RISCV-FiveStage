package FiveStage
import chisel3._
import chisel3.experimental.MultiIOModule

/**
 * MEM/WB Pipeline Barrier
 * Separates Memory from Write-Back stage
 * Simple passthrough for write-back data
 */
class MEMBarrier extends MultiIOModule {
  val io = IO(
    new Bundle {
      val wbDataIn     = Input(UInt(32.W))
      val wbDataOut    = Output(UInt(32.W))

      val regWriteIn   = Input(Bool())
      val regWriteOut  = Output(Bool())

      val destRegIn    = Input(UInt(32.W))
      val destRegOut   = Output(UInt(32.W))
    })

  // Write-back data (direct passthrough for timing)
  val storedWbData = RegInit(0.U(32.W))
  io.wbDataOut := io.wbDataIn

  // Register write enable
  val storedRegWrite = RegInit(false.B)
  storedRegWrite := io.regWriteIn
  io.regWriteOut := storedRegWrite

  // Destination register
  val storedDestReg = RegInit(0.U(32.W))
  storedDestReg := io.destRegIn
  io.destRegOut := storedDestReg
}
