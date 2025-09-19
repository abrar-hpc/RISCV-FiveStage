package FiveStage

import chisel3._
import chisel3.experimental.MultiIOModule
import chisel3.util.MuxLookup

class Execute extends MultiIOModule {
  val io = IO(new Bundle {
    // Inputs from ID stage
    val op1        = Input(UInt(32.W))
    val op2        = Input(UInt(32.W))
    val aluOp      = Input(UInt(4.W))
    val rd         = Input(UInt(5.W))
    val regWriteIn = Input(Bool())
    val memReadIn  = Input(Bool())
    val memWriteIn = Input(Bool())
    val writeDataIn = Input(UInt(32.W))
    val jumpIn      = Input(Bool())
    val returnAddrIn = Input(UInt(32.W))
    val branchIn    = Input(Bool())
    val branchTypeIn = Input(UInt(3.W))
    val branchTargetIn = Input(UInt(32.W))

    // Outputs to MEM stage
    val aluResult  = Output(UInt(32.W))
    val rdOut      = Output(UInt(5.W))
    val regWriteOut= Output(Bool())
    val memReadOut = Output(Bool())
    val memWriteOut= Output(Bool())
    val writeDataOut = Output(UInt(32.W))
    val jumpTarget = Output(UInt(32.W))
    val jumpOut      = Output(Bool())
    val returnAddrOut = Output(UInt(32.W))

    // Branch resolution outputs (fed back to IF stage)
    val branchTaken = Output(Bool()) 
    val branchTarget = Output(UInt(32.W))
  })

  val alu = Module(new ALU)
  alu.io.op1   := io.op1
  alu.io.op2   := io.op2
  alu.io.aluOp := io.aluOp

  val branchCondition = Wire(Bool())

  val aluResult = alu.io.result
  val op1Signed = io.op1.asSInt  // For signed comparisons
  val op2Signed = io.op2.asSInt
  
  // Branch condition evaluation based on comparison type
  branchCondition := MuxLookup(io.branchTypeIn, false.B, Array(
    branchType.beq  -> (aluResult === 0.U),           // Equal (op1 - op2 == 0)
    branchType.neq  -> (aluResult =/= 0.U),           // Not equal (op1 - op2 != 0)
    branchType.lt   -> (op1Signed < op2Signed),       // Less than (signed)
    branchType.gte  -> (op1Signed >= op2Signed),      // Greater or equal (signed)
    branchType.ltu  -> (io.op1 < io.op2),             // Less than (unsigned)
    branchType.gteu -> (io.op1 >= io.op2)             // Greater or equal (unsigned)
  ))

  val branchTaken = io.branchIn && branchCondition

  val jumpTarget = Wire(UInt(32.W))

  // JALR requires clearing the LSB of the computed address
  jumpTarget := Mux(io.jumpIn, 
    alu.io.result & "hFFFFFFFE".U,  // Clear LSB for JALR
    alu.io.result
  )

  // Pass-through outputs to MEM stage
  io.aluResult   := alu.io.result
  io.rdOut       := io.rd
  io.regWriteOut := io.regWriteIn

  io.memReadOut  := io.memReadIn
  io.memWriteOut := io.memWriteIn
  io.writeDataOut := io.writeDataIn

  io.jumpOut   := io.jumpIn
  io.jumpTarget := jumpTarget
  io.returnAddrOut := io.returnAddrIn

  // Branch resolution for IF stage
  io.branchTaken := branchTaken
  io.branchTarget := io.branchTargetIn
}
