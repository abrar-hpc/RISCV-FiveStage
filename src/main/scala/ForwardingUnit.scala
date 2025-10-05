package FiveStage
import chisel3._
import chisel3.experimental.MultiIOModule
import chisel3.util.MuxCase

/**
 * Forwarding Unit for handling RAW (Read-After-Write) hazards
 * 
 * This unit detects when an instruction in EX stage needs data from:
 * - An instruction currently in MEM stage (EX/MEM forwarding)
 * - An instruction currently in WB stage (MEM/WB forwarding)
 * 
 * Priority (highest to lowest):
 * 1. MEM stage result (if register addresses match and MEM writes to register)
 * 2. WB stage result (if register addresses match and WB writes to register) 
 * 3. Original register file data
 */
class ForwardingUnit extends MultiIOModule {
  val io = IO(new Bundle {
    // Current instruction operand register addresses (from ID/EX barrier)
    val rs1_EX = Input(UInt(5.W))  // Source register 1 address
    val rs2_EX = Input(UInt(5.W))  // Source register 2 address
    
    // MEM stage info (from EX/MEM barrier)
    val rd_MEM = Input(UInt(5.W))        // Destination register in MEM
    val regWrite_MEM = Input(Bool())      // MEM stage writes to register
    val aluResult_MEM = Input(UInt(32.W)) // ALU result from MEM stage
    
    // WB stage info (from MEM/WB barrier)  
    val rd_WB = Input(UInt(5.W))         // Destination register in WB
    val regWrite_WB = Input(Bool())       // WB stage writes to register
    val writeData_WB = Input(UInt(32.W))  // Write data from WB stage
    
    // Original operand values from register file
    val regData1 = Input(UInt(32.W))     // Original rs1 data
    val regData2 = Input(UInt(32.W))     // Original rs2 data
    
    // Forwarded operand outputs
    val forwardedOp1 = Output(UInt(32.W)) // Final operand 1 for ALU
    val forwardedOp2 = Output(UInt(32.W)) // Final operand 2 for ALU
  })
  
  // Forward control signal encoding
  val NO_FORWARD = 0.U(2.W)
  val FORWARD_WB = 1.U(2.W)  
  val FORWARD_MEM = 2.U(2.W)
  
  // Forwarding logic for operand 1 (rs1)
  // Check MEM stage first (higher priority), then WB stage
  val forwardA = Wire(UInt(2.W))
  forwardA := MuxCase(NO_FORWARD, Array(
    // Forward from MEM stage (highest priority)
    // Only forward if: MEM writes to register AND destination is not x0 AND destination matches rs1
    (io.regWrite_MEM && (io.rd_MEM =/= 0.U) && (io.rd_MEM === io.rs1_EX)) -> FORWARD_MEM,
    // Forward from WB stage (lower priority)
    // Only forward if: WB writes to register AND destination is not x0 AND destination matches rs1
    (io.regWrite_WB && (io.rd_WB =/= 0.U) && (io.rd_WB === io.rs1_EX)) -> FORWARD_WB
  ))
  
  // Forwarding logic for operand 2 (rs2)
  // Same logic as operand 1
  val forwardB = Wire(UInt(2.W))
  forwardB := MuxCase(NO_FORWARD, Array(
    // Forward from MEM stage (highest priority)
    (io.regWrite_MEM && (io.rd_MEM =/= 0.U) && (io.rd_MEM === io.rs2_EX)) -> FORWARD_MEM,
    // Forward from WB stage (lower priority)
    (io.regWrite_WB && (io.rd_WB =/= 0.U) && (io.rd_WB === io.rs2_EX)) -> FORWARD_WB
  ))
  
  // Select final operand 1 based on forwarding decision
  io.forwardedOp1 := MuxCase(io.regData1, Array(
    (forwardA === FORWARD_WB)  -> io.writeData_WB,
    (forwardA === FORWARD_MEM) -> io.aluResult_MEM
  ))
  
  // Select final operand 2 based on forwarding decision  
  io.forwardedOp2 := MuxCase(io.regData2, Array(
    (forwardB === FORWARD_WB)  -> io.writeData_WB,
    (forwardB === FORWARD_MEM) -> io.aluResult_MEM
  ))
}
