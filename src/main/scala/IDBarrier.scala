package FiveStage

import chisel3._
import chisel3.experimental.MultiIOModule

class IDBarrier extends MultiIOModule {
  val io = IO(new Bundle {
    // Data inputs from ID stage
    val op1In       = Input(UInt(32.W))
    val op2In       = Input(UInt(32.W))
    val aluOpIn     = Input(UInt(4.W))
    val rdIn        = Input(UInt(5.W))
    val regWriteIn  = Input(Bool())
    val memReadIn   = Input(Bool())
    val memWriteIn  = Input(Bool())
    val writeDataIn = Input(UInt(32.W))
    val jumpIn      = Input(Bool())
    val returnAddrIn = Input(UInt(32.W))
    val branchIn      = Input(Bool())
    val branchTypeIn  = Input(UInt(3.W))
    val branchTargetIn = Input(UInt(32.W))
    
    // Register source addresses for forwarding
    val rs1In       = Input(UInt(5.W))
    val rs2In       = Input(UInt(5.W))
    
    // Operand select signals to know if we actually use rs1/rs2
    val op1SelectIn = Input(UInt(1.W))
    val op2SelectIn = Input(UInt(1.W))

    // Data outputs to EX stage
    val op1Out      = Output(UInt(32.W))
    val op2Out      = Output(UInt(32.W))
    val aluOpOut    = Output(UInt(4.W))
    val rdOut       = Output(UInt(5.W))
    val regWriteOut = Output(Bool())
    val memReadOut  = Output(Bool())
    val memWriteOut = Output(Bool())
    val writeDataOut = Output(UInt(32.W))
    val jumpOut      = Output(Bool())
    val returnAddrOut = Output(UInt(32.W))
    val branchOut      = Output(Bool())
    val branchTypeOut  = Output(UInt(3.W))
    val branchTargetOut = Output(UInt(32.W))
    
    // Register source addresses outputs for forwarding
    val rs1Out      = Output(UInt(5.W))
    val rs2Out      = Output(UInt(5.W))
    
    // Operand select outputs
    val op1SelectOut = Output(UInt(1.W))
    val op2SelectOut = Output(UInt(1.W))
  })

  // Pipeline registers with default values
  io.op1Out      := RegNext(io.op1In, 0.U(32.W))
  io.op2Out      := RegNext(io.op2In, 0.U(32.W))
  io.aluOpOut    := RegNext(io.aluOpIn, 0.U(4.W)) 
  io.rdOut       := RegNext(io.rdIn, 0.U(5.W))
  io.regWriteOut := RegNext(io.regWriteIn, false.B)

  io.memReadOut  := RegNext(io.memReadIn, false.B)
  io.memWriteOut := RegNext(io.memWriteIn, false.B)
  io.writeDataOut := RegNext(io.writeDataIn, 0.U(32.W))

  io.jumpOut     := RegNext(io.jumpIn, false.B)
  io.returnAddrOut := RegNext(io.returnAddrIn, 0.U(32.W))

  io.branchOut    := RegNext(io.branchIn, false.B)
  io.branchTypeOut := RegNext(io.branchTypeIn, 0.U(3.W))
  io.branchTargetOut := RegNext(io.branchTargetIn, 0.U(32.W))
  
  // Pass register addresses for forwarding
  io.rs1Out      := RegNext(io.rs1In, 0.U(5.W))
  io.rs2Out      := RegNext(io.rs2In, 0.U(5.W))
  
  // Pass operand select signals
  io.op1SelectOut := RegNext(io.op1SelectIn, Op1Select.rs1)
  io.op2SelectOut := RegNext(io.op2SelectIn, Op2Select.rs2)
}
