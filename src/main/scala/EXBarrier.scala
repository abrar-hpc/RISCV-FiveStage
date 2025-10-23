package FiveStage
import chisel3._
import chisel3.experimental.MultiIOModule

class EXBarrier extends MultiIOModule {
  val io = IO(
    new Bundle {
      val aluResult_in    = Input(UInt(32.W))
      val aluResult_out   = Output(UInt(32.W))

      val memWrite_in     = Input(Bool())
      val memWrite_out    = Output(Bool())

      val memRead_in      = Input(Bool())
      val memRead_out     = Output(Bool())

      val readData2_in          = Input(UInt(32.W))
      val readData2_out         = Output(UInt(32.W))

      val regWrite_in     = Input(Bool())
      val regWrite_out    = Output(Bool())

      val registerRd_in   = Input(UInt(32.W))
      val registerRd_out  = Output(UInt(32.W))

      val PC_new_in       = Input(UInt(32.W))
      val PC_new_out      = Output(UInt(32.W))

      val jumpORbranch_in         = Input(Bool())
      val jumpORbranch_out        = Output(Bool())

      val stall = Input(Bool())
    })

  val internal_aluResult = RegInit(0.U(32.W))
  //internal_aluResult := Mux(io.jumpORbranch_out, 0.U, Mux(io.stall, 0.U, io.aluResult_in))
  internal_aluResult := Mux(io.stall, 0.U, io.aluResult_in)
  io.aluResult_out   := internal_aluResult
  
  val internal_memWrite = RegInit(false.B)
  internal_memWrite := Mux(io.stall, false.B, io.memWrite_in)
  io.memWrite_out   := internal_memWrite

  val internal_memRead = RegInit(false.B)
  internal_memRead  := Mux(io.stall, false.B, io.memRead_in)
  io.memRead_out    := internal_memRead

  val internal_readData2 = RegInit(0.U(32.W))
  internal_readData2  := Mux(io.stall, 0.U, io.readData2_in)
  io.readData2_out    := internal_readData2

  val internal_regWrite = RegInit(false.B)
  internal_regWrite := Mux(io.stall, false.B , io.regWrite_in)
  io.regWrite_out   := internal_regWrite

  val internal_regRd = RegInit(0.U(32.W))
  internal_regRd    := Mux(io.stall, 0.U, io.registerRd_in)
  io.registerRd_out := internal_regRd

  val internal_PC_new = RegInit(0.U(32.W))
  internal_PC_new := Mux(io.stall, 0.U , io.PC_new_in)
  io.PC_new_out   := internal_PC_new

  val internal_jumpORbranch = RegInit(false.B)
  internal_jumpORbranch := Mux(io.stall, false.B, io.jumpORbranch_in)
  io.jumpORbranch_out   := internal_jumpORbranch
}
