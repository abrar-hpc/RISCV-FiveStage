package FiveStage
import chisel3._
import chisel3.experimental.MultiIOModule

/**
 * Hazard Detection Unit
 * 
 * Detects load-use hazards: when an instruction in ID stage needs
 * a register that's being loaded by the instruction currently in EX stage.
 * 
 * When detected, issues a stall signal that:
 * - Freezes PC (repeat same instruction fetch)
 * - Freezes IF/ID barrier (keep same instruction in ID)
 * - Inserts bubble (NOP) into ID/EX barrier
 */
class HazardDetectionUnit extends MultiIOModule {
  val io = IO(new Bundle {
    // Current instruction in ID stage - which registers does it read?
    val rs1_ID = Input(UInt(5.W))
    val rs2_ID = Input(UInt(5.W))
    val op1Select_ID = Input(UInt(1.W))  // Does it actually use rs1?
    val op2Select_ID = Input(UInt(1.W))  // Does it actually use rs2?
    
    // Instruction currently in EX stage
    val rd_EX = Input(UInt(5.W))
    val memRead_EX = Input(Bool())  // Is it a load instruction?
    
    // Output: should we stall?
    val stall = Output(Bool())
  })
  
  // Only check registers that are actually used
  val useRs1 = io.op1Select_ID === Op1Select.rs1
  val useRs2 = io.op2Select_ID === Op2Select.rs2
  
  // Detect hazard on rs1: EX has a load writing to the register we need
  val hazardRs1 = io.memRead_EX && useRs1 && 
                  (io.rd_EX =/= 0.U) && (io.rd_EX === io.rs1_ID)
  
  // Detect hazard on rs2
  val hazardRs2 = io.memRead_EX && useRs2 && 
                  (io.rd_EX =/= 0.U) && (io.rd_EX === io.rs2_ID)
  
  // Stall if either operand has a hazard
  io.stall := hazardRs1 || hazardRs2
}
