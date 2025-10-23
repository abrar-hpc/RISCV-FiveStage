package FiveStage
import chisel3._
import chisel3.experimental.MultiIOModule

class MEMBarrier extends MultiIOModule {
  val io = IO(
    new Bundle {
      val memOut_in        = Input(UInt(32.W))
      val memOut_out       = Output(UInt(32.W))

      val regWrite_in      = Input(Bool())
      val regWrite_out     = Output(Bool())

      val registerRd_in    = Input(UInt(32.W))
      val registerRd_out   = Output(UInt(32.W))
    })

  val internal_memOut = RegInit(0.U(32.W))
  io.memOut_out := io.memOut_in

  val internal_regWrite = RegInit(false.B)
  internal_regWrite := io.regWrite_in
  io.regWrite_out   := internal_regWrite

  val internal_regRd = RegInit(0.U(32.W))
  internal_regRd    := io.registerRd_in
  io.registerRd_out := internal_regRd
}
