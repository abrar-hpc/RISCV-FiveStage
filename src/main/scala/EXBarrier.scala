package FiveStage
import chisel3._
import chisel3.experimental.MultiIOModule

/**
 * EX/MEM Pipeline Barrier
 * Separates Execute from Memory stage
 * Clears control signals on stall (inserts bubble)
 */
class EXBarrier extends MultiIOModule {
  val io = IO(
    new Bundle {
      val aluResultIn     = Input(UInt(32.W))
      val aluResultOut    = Output(UInt(32.W))

      val memWriteIn      = Input(Bool())
      val memWriteOut     = Output(Bool())

      val memReadIn       = Input(Bool())
      val memReadOut      = Output(Bool())

      val memDataIn       = Input(UInt(32.W))
      val memDataOut      = Output(UInt(32.W))

      val regWriteIn      = Input(Bool())
      val regWriteOut     = Output(Bool())

      val destRegIn       = Input(UInt(32.W))
      val destRegOut      = Output(UInt(32.W))

      val branchTargetIn  = Input(UInt(32.W))
      val branchTargetOut = Output(UInt(32.W))

      val takeBranchIn    = Input(Bool())
      val takeBranchOut   = Output(Bool())

      val stallPipeline   = Input(Bool())  // Insert bubble
    })

  // ALU result storage
  val storedAluResult = RegInit(0.U(32.W))
  storedAluResult := Mux(io.stallPipeline, 0.U, io.aluResultIn)
  io.aluResultOut := storedAluResult
  
  // Memory write control
  val storedMemWrite = RegInit(false.B)
  storedMemWrite := Mux(io.stallPipeline, false.B, io.memWriteIn)
  io.memWriteOut := storedMemWrite

  // Memory read control
  val storedMemRead = RegInit(false.B)
  storedMemRead := Mux(io.stallPipeline, false.B, io.memReadIn)
  io.memReadOut := storedMemRead

  // Memory write data
  val storedMemData = RegInit(0.U(32.W))
  storedMemData := Mux(io.stallPipeline, 0.U, io.memDataIn)
  io.memDataOut := storedMemData

  // Register write control
  val storedRegWrite = RegInit(false.B)
  storedRegWrite := Mux(io.stallPipeline, false.B, io.regWriteIn)
  io.regWriteOut := storedRegWrite

  // Destination register
  val storedDestReg = RegInit(0.U(32.W))
  storedDestReg := Mux(io.stallPipeline, 0.U, io.destRegIn)
  io.destRegOut := storedDestReg

  // Branch target address
  val storedBranchTarget = RegInit(0.U(32.W))
  storedBranchTarget := Mux(io.stallPipeline, 0.U, io.branchTargetIn)
  io.branchTargetOut := storedBranchTarget

  // Branch taken signal
  val storedTakeBranch = RegInit(false.B)
  storedTakeBranch := Mux(io.stallPipeline, false.B, io.takeBranchIn)
  io.takeBranchOut := storedTakeBranch
}
