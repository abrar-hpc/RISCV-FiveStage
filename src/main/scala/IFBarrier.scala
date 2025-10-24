package FiveStage
import chisel3._
import chisel3.experimental.MultiIOModule

/**
 * IF/ID Pipeline Barrier
 * Separates Instruction Fetch from Instruction Decode
 * Handles stalls (freeze) and flushes (insert NOP)
 */
class IFBarrier extends MultiIOModule {
  val io = IO(
    new Bundle {
      val pcIn    = Input(UInt())
      val pcOut   = Output(UInt())

      val instrIn  = Input(new Instruction)
      val instrOut = Output(new Instruction)

      val stallPipeline = Input(Bool())  // Hold current values
      val flushPipeline = Input(Bool())  // Insert NOP (branch taken)
    })

  // Internal storage for pipeline values
  val storedPC = RegInit(0.U(32.W))
  storedPC := Mux(io.flushPipeline, 0.U, Mux(io.stallPipeline, storedPC, io.pcIn))
  io.pcOut := Mux(io.flushPipeline, 0.U, storedPC)

  // Delay signals for proper timing
  val stallDelayed = RegInit(false.B)
  stallDelayed := io.stallPipeline
  
  val flushDelayed = RegInit(false.B)
  flushDelayed := io.flushPipeline
  
  // Instruction storage and control
  val storedInstr = RegInit(Instruction.NOP)
  storedInstr := Mux(io.flushPipeline, Instruction.NOP, io.instrIn)
  io.instrOut := Mux(io.flushPipeline, Instruction.NOP, 
                   Mux(stallDelayed, storedInstr, io.instrIn))
}
