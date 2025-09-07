package FiveStage

import chisel3._
import chisel3.experimental.MultiIOModule

class EXBarrier extends MultiIOModule {
  val io = IO(new Bundle {
    // Inputs from EX stage
    val aluResultIn  = Input(UInt(32.W))
    val rdIn         = Input(UInt(5.W))
    val regWriteIn   = Input(Bool())

    // Outputs to MEM stage
    val aluResultOut = Output(UInt(32.W))
    val rdOut        = Output(UInt(5.W))
    val regWriteOut  = Output(Bool())
  })

  // Tous les signaux sont retardés d'un cycle
  io.aluResultOut := RegNext(io.aluResultIn, 0.U(32.W))
  io.rdOut        := RegNext(io.rdIn, 0.U(5.W))
  io.regWriteOut  := RegNext(io.regWriteIn, false.B)
}
