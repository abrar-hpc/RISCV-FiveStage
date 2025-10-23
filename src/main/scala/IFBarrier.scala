package FiveStage
import chisel3._
import chisel3.experimental.MultiIOModule

class IFBarrier extends MultiIOModule {
  val io = IO(
    new Bundle {
      val PC_in = Input(UInt())
      val PC_out = Output(UInt())

      val instruction_in = Input(new Instruction)
      val instruction_out = Output(new Instruction)

      val stall = Input(Bool())
      val jumpOrBranch = Input(Bool())
    })

  val internal_PC   = RegInit(0.U(32.W))
  internal_PC   := Mux(io.jumpOrBranch, 0.U, Mux(io.stall, internal_PC, io.PC_in))
  io.PC_out     := Mux(io.jumpOrBranch, 0.U, internal_PC)

  val stall_delay = RegInit(false.B)
  stall_delay := io.stall
  val jOb_delay = RegInit(false.B)
  jOb_delay := io.jumpOrBranch
  val internal_instruction = RegInit(Instruction.NOP)
  internal_instruction := Mux(io.jumpOrBranch, Instruction.NOP, io.instruction_in)
  io.instruction_out := Mux(io.jumpOrBranch, Instruction.NOP, Mux(stall_delay, internal_instruction, io.instruction_in))
}
