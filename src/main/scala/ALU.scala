package FiveStage
import chisel3._
import chisel3.util.BitPat
import chisel3.util.MuxLookup
import chisel3.experimental.MultiIOModule

/**
 * Arithmetic Logic Unit (ALU)
 * Performs arithmetic and logical operations based on operation control signal
 */
class ALU() extends MultiIOModule {
  import ALUOps._

  val io = IO(
    new Bundle {
      val operand1  = Input(UInt(32.W))  // First operand
      val operand2  = Input(UInt(32.W))  // Second operand
      val operation = Input(UInt(4.W))   // ALU operation code

      val result = Output(UInt(32.W))    // Result of operation
    })

  // Map ALU operations to their implementations
  val operationMap = Array(
    ADD  -> (io.operand1 + io.operand2),
    SUB  -> (io.operand1 - io.operand2),
    AND  -> (io.operand1 & io.operand2),
    OR   -> (io.operand1 | io.operand2),
    XOR  -> (io.operand1 ^ io.operand2),
    SLT  -> (io.operand1.asSInt < io.operand2.asSInt).asUInt,  // Signed comparison
    SLL  -> (io.operand1 << io.operand2(4, 0)),                 // Shift left logical
    SLTU -> (io.operand1 < io.operand2),                         // Unsigned comparison
    SRL  -> (io.operand1 >> io.operand2(4, 0)),                 // Shift right logical
    SRA  -> (io.operand1.asSInt >> io.operand2(4, 0)).asUInt,   // Shift right arithmetic
  )

  // Select operation result, default to operand2 (for LUI instruction)
  io.result := MuxLookup(io.operation, io.operand2, operationMap)
}
