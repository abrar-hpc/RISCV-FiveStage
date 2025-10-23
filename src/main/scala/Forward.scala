package FiveStage
import chisel3._
import chisel3.experimental.MultiIOModule

class ForwardingUnit() extends MultiIOModule {
  import ALUOps._

  val io = IO(
    new Bundle {
      val inputReg    = Input(UInt(32.W))
      val inputVal    = Input(UInt(32.W))
      val rdWB        = Input(UInt(32.W))
      val valWB       = Input(UInt(32.W))
      val rdMEM       = Input(UInt(32.W))
      val valMEM      = Input(UInt(32.W))

      val maybeStall  = Input(Bool())
      val stall       = Output(Bool())

      val realStall   = Input(Bool())

      val valueToUse  = Output(UInt(32.W))
    })

  val delayedRealStall = RegInit(false.B)
  delayedRealStall := io.realStall

  val delayedValWBWhenChosen = RegInit(0.U(32.W))
  delayedValWBWhenChosen := io.inputVal

  when (io.inputReg === 0.U) {
    io.valueToUse := io.inputVal
    io.stall := false.B
  }.elsewhen (io.inputReg === io.rdMEM) {
    io.valueToUse := io.valMEM
    io.stall := io.maybeStall
  } .elsewhen (io.inputReg === io.rdWB) {
    delayedValWBWhenChosen := io.valWB
    io.valueToUse := io.valWB
    io.stall := io.maybeStall
  } .otherwise {
    io.valueToUse := Mux(delayedRealStall, delayedValWBWhenChosen, io.inputVal)
    io.stall := false.B
  }
}
