package FiveStage
import chisel3._
import chisel3.util.{ BitPat, MuxCase, MuxLookup }
import chisel3.experimental.MultiIOModule

/**
 * Execute (EX) Stage with support for Fast Branch Handling
 * Performs ALU operations, evaluates branches (BGE, BLT, etc.), handles forwarding
 * Note: BEQ/BNE are handled in ID stage for better performance
 */
class Execute extends MultiIOModule {
  val io = IO(
    new Bundle {
      val pcIn            = Input(UInt(32.W))
      val branchTargetOut = Output(UInt(32.W))

      val immediate       = Input(UInt(32.W))

      val jumpSignal      = Input(Bool())
      val branchSignal    = Input(Bool())
      val takeBranchOut   = Output(Bool())
      val branchType      = Input(UInt(3.W))
      
      val isEarlyBranch   = Input(Bool())  // Was this branch resolved in ID?

      val destRegMEM      = Input(UInt(32.W))  // rd in MEM stage
      val destRegWB       = Input(UInt(32.W))  // rd in WB stage
      val sourceReg1      = Input(UInt(32.W))  // rs1 from ID
      val sourceReg2      = Input(UInt(32.W))  // rs2 from ID

      val valueMEM        = Input(UInt(32.W))  // Forwarded from MEM
      val valueWB         = Input(UInt(32.W))  // Forwarded from WB

      val op1Selector     = Input(UInt(1.W))
      val regData1        = Input(UInt(32.W))
      val op2Selector     = Input(UInt(1.W))
      val regData2        = Input(UInt(32.W))
      
      val aluOperation    = Input(UInt(4.W))
      val aluResultOut    = Output(UInt(32.W))

      val memWriteSig     = Input(Bool())
      val memWriteDataOut = Output(UInt(32.W))

      val loadInProgress  = Input(Bool())  // Load in MEM stage
      val stallRequired   = Output(Bool()) // Stall needed
    }
  )

  import branchType._

  val alu = Module(new ALU).io
  val forwardUnit1 = Module(new ForwardingUnit).io  // For operand 1
  val forwardUnit2 = Module(new ForwardingUnit).io  // For operand 2

  // Configure forwarding unit 1
  forwardUnit1.loadInMEM   := io.loadInProgress
  forwardUnit1.actualStall := io.stallRequired
  forwardUnit1.sourceReg   := io.sourceReg1
  forwardUnit1.regValue    := io.regData1
  forwardUnit1.destRegWB   := io.destRegWB
  forwardUnit1.valueWB     := io.valueWB
  forwardUnit1.destRegMEM  := io.destRegMEM
  forwardUnit1.valueMEM    := io.valueMEM

  // Configure forwarding unit 2
  forwardUnit2.loadInMEM   := io.loadInProgress
  forwardUnit2.actualStall := io.stallRequired
  forwardUnit2.sourceReg   := io.sourceReg2
  forwardUnit2.regValue    := io.regData2
  forwardUnit2.destRegWB   := io.destRegWB
  forwardUnit2.valueWB     := io.valueWB
  forwardUnit2.destRegMEM  := io.destRegMEM
  forwardUnit2.valueMEM    := io.valueMEM

  // Stall if any needed operand has load-use hazard
  val needsOp1 = io.op1Selector === Op1Select.rs1
  val needsOp2 = io.op2Selector === Op2Select.rs2
  io.stallRequired := (forwardUnit1.needsStall && needsOp1) || 
                      (forwardUnit2.needsStall && needsOp2) || 
                      (forwardUnit2.needsStall && io.memWriteSig)

  // Get forwarded operand values
  val finalOp1 = forwardUnit1.forwardedValue
  val finalOp2 = forwardUnit2.forwardedValue

  // Select ALU operands
  alu.operand1 := Mux(io.op1Selector === Op1Select.rs1, finalOp1, io.pcIn)
  alu.operand2 := Mux(io.op2Selector === Op2Select.rs2, finalOp2, io.immediate)
  alu.operation := io.aluOperation

  // Branch condition evaluation (for BGE, BLT, BGEU, BLTU - NOT for BEQ/BNE)
  val branchConditions = Array(
    branchType.beq  -> (alu.result === 0.U),      // These two won't be used
    branchType.neq  -> (alu.result =/= 0.U),      // if early branch works
    branchType.gte  -> !alu.result(0).asBool,     // BGE
    branchType.lt   -> alu.result(0).asBool,      // BLT
    branchType.gteu -> !alu.result(0).asBool,     // BGEU
    branchType.ltu  -> alu.result(0).asBool,      // BLTU
    branchType.jump -> false.B,
    branchType.DC   -> false.B,
  )

  val branchCondMet = MuxLookup(io.branchType, false.B, branchConditions).asBool

  // Take branch if:
  // - Jump instruction (JAL, JALR), OR
  // - Branch instruction AND condition met AND not already resolved in ID
  // Note: If isEarlyBranch is true, the branch was handled in ID, so we output false here
  io.takeBranchOut := io.jumpSignal || (branchCondMet && io.branchSignal && !io.isEarlyBranch)

  // Calculate branch target
  io.branchTargetOut := Mux(io.branchSignal, io.pcIn + io.immediate, alu.result)
  
  // ALU result: PC+4 for jumps, ALU result otherwise
  io.aluResultOut := Mux(io.jumpSignal, io.pcIn + 4.U, alu.result)
  
  // Memory write data from forwarded operand 2
  io.memWriteDataOut := finalOp2
}
