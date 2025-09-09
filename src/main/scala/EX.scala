package FiveStage

import chisel3._
import chisel3.experimental.MultiIOModule

class Execute extends MultiIOModule {
  val io = IO(new Bundle {
    val op1        = Input(UInt(32.W))
    val op2        = Input(UInt(32.W))
    val aluOp      = Input(UInt(4.W))
    val rd         = Input(UInt(5.W))
    val regWriteIn = Input(Bool())
    val memReadIn  = Input(Bool())
    val memWriteIn = Input(Bool())
    val writeDataIn = Input(UInt(32.W))

    val aluResult  = Output(UInt(32.W))
    val rdOut      = Output(UInt(5.W))
    val regWriteOut= Output(Bool())
    val memReadOut = Output(Bool())
    val memWriteOut= Output(Bool())
    val writeDataOut = Output(UInt(32.W))

    val jumpTarget = Output(UInt(32.W))
    val jumpEnable = Output(Bool())
  })

  val alu = Module(new ALU)
  alu.io.op1   := io.op1
  alu.io.op2   := io.op2
  alu.io.aluOp := io.aluOp

  io.aluResult   := alu.io.result
  io.rdOut       := io.rd
  io.regWriteOut := io.regWriteIn

  io.memReadOut  := io.memReadIn
  io.memWriteOut := io.memWriteIn
  io.writeDataOut := io.writeDataIn

  val jumpTarget = Wire(UInt(32.W))
  jumpTarget := alu.io.result
}
