package FiveStage
import chisel3._
import chisel3.experimental.MultiIOModule

/**
 * ID/EX Pipeline Barrier with Fast Branch Handling support
 * Separates Instruction Decode from Execute stage
 * Handles stalls and flushes for all control/data signals
 * Passes early branch information through the pipeline
 */
class IDBarrier extends MultiIOModule {
  val io = IO(
    new Bundle {
      val pcIn         = Input(UInt(32.W))
      val pcOut        = Output(UInt(32.W))

      val immIn        = Input(UInt(32.W))
      val immOut       = Output(UInt(32.W))

      val jumpIn       = Input(Bool())
      val jumpOut      = Output(Bool())

      val branchIn     = Input(Bool())
      val branchOut    = Output(Bool())

      val branchTypeIn = Input(UInt(3.W))
      val branchTypeOut = Output(UInt(3.W))

      val aluOpIn      = Input(UInt(4.W))
      val aluOpOut     = Output(UInt(4.W))

      val op1SelIn     = Input(UInt(32.W))
      val op1SelOut    = Output(UInt(32.W))

      val op2SelIn     = Input(UInt(32.W))
      val op2SelOut    = Output(UInt(32.W))

      val regData1In   = Input(UInt(32.W))
      val regData1Out  = Output(UInt(32.W))
      val regData2In   = Input(UInt(32.W))
      val regData2Out  = Output(UInt(32.W))

      val memWriteIn   = Input(Bool())
      val memWriteOut  = Output(Bool())

      val memReadIn    = Input(Bool())
      val memReadOut   = Output(Bool())

      val sourceReg1In = Input(UInt(32.W))
      val sourceReg1Out = Output(UInt(32.W))

      val sourceReg2In = Input(UInt(32.W))
      val sourceReg2Out = Output(UInt(32.W))

      val regWriteIn   = Input(Bool())
      val regWriteOut  = Output(Bool())

      val destRegIn    = Input(UInt(32.W))
      val destRegOut   = Output(UInt(32.W))
      
      // Fast branch handling signals
      val isEarlyBranchIn  = Input(Bool())
      val isEarlyBranchOut = Output(Bool())

      val stallPipeline = Input(Bool())  // Hold values
      val flushPipeline = Input(Bool())  // Insert bubble
    })

  // PC barrier
  val storedPC = RegInit(0.U(32.W))
  storedPC := Mux(io.stallPipeline, storedPC, io.pcIn)
  io.pcOut := Mux(io.flushPipeline, 0.U, storedPC)

  // Immediate barrier
  val storedImm = RegInit(0.U(32.W))
  storedImm := Mux(io.stallPipeline, storedImm, io.immIn)
  io.immOut := Mux(io.flushPipeline, 0.U, storedImm)

  // Jump control barrier
  val storedJump = RegInit(false.B)
  storedJump := Mux(io.stallPipeline, storedJump, io.jumpIn)
  io.jumpOut := Mux(io.flushPipeline, false.B, storedJump)

  // Branch control barrier
  val storedBranch = RegInit(false.B)
  storedBranch := Mux(io.stallPipeline, storedBranch, io.branchIn)
  io.branchOut := Mux(io.flushPipeline, false.B, storedBranch)

  // Branch type barrier
  val storedBranchType = RegInit(branchType.DC)
  storedBranchType := Mux(io.stallPipeline, storedBranchType, io.branchTypeIn)
  io.branchTypeOut := Mux(io.flushPipeline, branchType.DC, storedBranchType)

  // ALU operation barrier
  val storedAluOp = RegInit(0.U(4.W))
  storedAluOp := Mux(io.stallPipeline, storedAluOp, io.aluOpIn)
  io.aluOpOut := Mux(io.flushPipeline, 0.U, storedAluOp)

  // Operand selector barriers
  val storedOp1Sel = RegInit(0.U(32.W))
  storedOp1Sel := Mux(io.stallPipeline, storedOp1Sel, io.op1SelIn)
  io.op1SelOut := Mux(io.flushPipeline, 0.U, storedOp1Sel)

  val storedOp2Sel = RegInit(0.U(32.W))
  storedOp2Sel := Mux(io.stallPipeline, storedOp2Sel, io.op2SelIn)
  io.op2SelOut := Mux(io.flushPipeline, 0.U, storedOp2Sel)

  // Register data barriers
  val storedRegData1 = RegInit(0.U(32.W))
  storedRegData1 := Mux(io.stallPipeline, storedRegData1, io.regData1In)
  io.regData1Out := Mux(io.flushPipeline, 0.U, storedRegData1)

  val storedRegData2 = RegInit(0.U(32.W))
  storedRegData2 := Mux(io.stallPipeline, storedRegData2, io.regData2In)
  io.regData2Out := Mux(io.flushPipeline, 0.U, storedRegData2)

  // Memory control barriers
  val storedMemWrite = RegInit(false.B)
  storedMemWrite := Mux(io.stallPipeline, storedMemWrite, io.memWriteIn)
  io.memWriteOut := Mux(io.flushPipeline, false.B, storedMemWrite)

  val storedMemRead = RegInit(false.B)
  storedMemRead := Mux(io.stallPipeline, storedMemRead, io.memReadIn)
  io.memReadOut := Mux(io.flushPipeline, false.B, storedMemRead)

  // Source register barriers (for forwarding)
  val storedSrcReg1 = RegInit(0.U(32.W))
  storedSrcReg1 := Mux(io.stallPipeline, storedSrcReg1, io.sourceReg1In)
  io.sourceReg1Out := Mux(io.flushPipeline, 0.U, storedSrcReg1)

  val storedSrcReg2 = RegInit(0.U(32.W))
  storedSrcReg2 := Mux(io.stallPipeline, storedSrcReg2, io.sourceReg2In)
  io.sourceReg2Out := Mux(io.flushPipeline, 0.U, storedSrcReg2)

  // Register write control barriers
  val storedRegWrite = RegInit(false.B)
  storedRegWrite := Mux(io.stallPipeline, storedRegWrite, io.regWriteIn)
  io.regWriteOut := Mux(io.flushPipeline, false.B, storedRegWrite)

  val storedDestReg = RegInit(0.U(32.W))
  storedDestReg := Mux(io.stallPipeline, storedDestReg, io.destRegIn)
  io.destRegOut := Mux(io.flushPipeline, 0.U, storedDestReg)
  
  // Early branch signal barrier
  val storedIsEarlyBranch = RegInit(false.B)
  storedIsEarlyBranch := Mux(io.stallPipeline, storedIsEarlyBranch, io.isEarlyBranchIn)
  io.isEarlyBranchOut := Mux(io.flushPipeline, false.B, storedIsEarlyBranch)
}
