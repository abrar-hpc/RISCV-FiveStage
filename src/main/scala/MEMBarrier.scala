package FiveStage

import chisel3._
import chisel3.experimental.MultiIOModule

class MEMBarrier extends MultiIOModule {
  val io = IO(new Bundle {
    // Inputs from MEM stage
    val writeDataIn  = Input(UInt(32.W))  
    val rdIn         = Input(UInt(5.W))  
    val regWriteIn   = Input(Bool())    

    // Outputs to WB stage
    val writeDataOut = Output(UInt(32.W))
    val rdOut        = Output(UInt(5.W))
    val regWriteOut  = Output(Bool())
  })

  // Tous les signaux sont retardés d'un cycle pour le stage WB
io.writeDataOut := io.writeDataIn
io.rdOut        := io.rdIn
io.regWriteOut  := io.regWriteIn
}
