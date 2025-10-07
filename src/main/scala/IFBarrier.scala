package FiveStage

import chisel3._
import chisel3.experimental.MultiIOModule

/**
 * Barrier between IF (Instruction Fetch) and ID (Instruction Decode) stages
 * 
 * This barrier:
 * - Delays PC by one cycle using a register
 * - Passes instruction directly without delay
 *   (since instruction memory already takes one cycle)
 */
class IFBarrier extends MultiIOModule {

  val io = IO(
    new Bundle {
      // Input signals
      val PCIn = Input(UInt(32.W))
      val instructionIn = Input(new Instruction)

      val stall = Input(Bool())
      
      // Output signals
      val PCOut = Output(UInt(32.W))
      val instructionOut = Output(new Instruction)
    }
  )

  // Register to delay PC by one cycle
  val PCReg = RegInit(0.U(32.W))
  
  // PC is delayed by one cycle through the register
  when(!io.stall) {
    PCReg := io.PCIn
  }
  io.PCOut := PCReg
  
  // Instruction passes directly without delay
  val instrReg = RegInit(Instruction.NOP)
when(!io.stall) {
  instrReg := io.instructionIn
}
io.instructionOut := instrReg

}
