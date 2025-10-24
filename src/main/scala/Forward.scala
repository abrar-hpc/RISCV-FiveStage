package FiveStage
import chisel3._
import chisel3.experimental.MultiIOModule

/**
 * Forwarding Unit
 * Handles data hazards by forwarding values from later pipeline stages
 * Priority: x0 > MEM stage > WB stage > original value
 */
class ForwardingUnit() extends MultiIOModule {
  import ALUOps._

  val io = IO(
    new Bundle {
      val sourceReg       = Input(UInt(32.W))  // Source register address
      val regValue        = Input(UInt(32.W))  // Original register value from ID
      
      val destRegWB       = Input(UInt(32.W))  // Destination register in WB stage
      val valueWB         = Input(UInt(32.W))  // Value from WB stage
      
      val destRegMEM      = Input(UInt(32.W))  // Destination register in MEM stage
      val valueMEM        = Input(UInt(32.W))  // Value from MEM stage

      val loadInMEM       = Input(Bool())      // MEM stage has active load
      val needsStall      = Output(Bool())     // Stall required for this operand
      
      val actualStall     = Input(Bool())      // Actual stall signal from Execute

      val forwardedValue  = Output(UInt(32.W)) // Final value to use
    })

  // Track stall from previous cycle
  val stallPrevCycle = RegInit(false.B)
  stallPrevCycle := io.actualStall

  // Save WB value when chosen during stall
  val savedWBvalue = RegInit(0.U(32.W))
  savedWBvalue := io.regValue

  // Forwarding logic with priority
  when (io.sourceReg === 0.U) {
    // Register x0 always reads as 0
    io.forwardedValue := io.regValue
    io.needsStall := false.B
    
  }.elsewhen (io.sourceReg === io.destRegMEM) {
    // Forward from MEM stage
    io.forwardedValue := io.valueMEM
    io.needsStall := io.loadInMEM  // Stall if load not complete
    
  }.elsewhen (io.sourceReg === io.destRegWB) {
    // Forward from WB stage
    savedWBvalue := io.valueWB
    io.forwardedValue := io.valueWB
    io.needsStall := io.loadInMEM  // Stall if WB had a load
    
  }.otherwise {
    // No hazard - use original or saved value
    io.forwardedValue := Mux(stallPrevCycle, savedWBvalue, io.regValue)
    io.needsStall := false.B
  }
}
