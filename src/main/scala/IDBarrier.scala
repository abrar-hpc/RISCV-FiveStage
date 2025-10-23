package FiveStage
import chisel3._
import chisel3.experimental.MultiIOModule

class IDBarrier extends MultiIOModule {
  val io = IO(
    new Bundle {
      val PC_in         = Input(UInt(32.W))
      val PC_out        = Output(UInt(32.W))

      val imm_in          = Input(UInt(32.W))
      val imm_out         = Output(UInt(32.W))

      val jump_in       = Input(Bool())
      val jump_out      = Output(Bool())

      val branch_in     = Input(Bool())
      val branch_out    = Output(Bool())

      val branchtype_in     = Input(UInt(3.W))
      val branchtype_out    = Output(UInt(3.W))

      val ALUop_in      = Input(UInt(4.W))
      val ALUop_out     = Output(UInt(4.W))

      val op1Select_in        = Input(UInt(32.W))
      val op1Select_out       = Output(UInt(32.W))

      val op2Select_in        = Input(UInt(32.W))
      val op2Select_out       = Output(UInt(32.W))

      val readData1_in         = Input(UInt(32.W))
      val readData1_out        = Output(UInt(32.W))
      val readData2_in         = Input(UInt(32.W))
      val readData2_out        = Output(UInt(32.W))

      val memWrite_in   = Input(Bool())
      val memWrite_out  = Output(Bool())

      val memRead_in    = Input(Bool())
      val memRead_out   = Output(Bool())

      val rs1_in        = Input(UInt(32.W))
      val rs1_out       = Output(UInt(32.W))

      val rs2_in        = Input(UInt(32.W))
      val rs2_out       = Output(UInt(32.W))

      val regWrite_in     = Input(Bool())
      val regWrite_out    = Output(Bool())

      val registerRd_in   = Input(UInt(32.W))
      val registerRd_out  = Output(UInt(32.W))

      val stall = Input(Bool())
      val jumpOrBranch = Input(Bool())
    })

  val internal_PC   = RegInit(0.U(32.W))
  internal_PC   := Mux(io.stall, internal_PC, io.PC_in)
  io.PC_out     := Mux(io.jumpOrBranch, 0.U, internal_PC)

  val internal_imm   = RegInit(0.U(32.W))
  internal_imm   := Mux(io.stall, internal_imm, io.imm_in)
  io.imm_out     := Mux(io.jumpOrBranch, 0.U, internal_imm)

  val internal_jump   = RegInit(false.B)
  internal_jump   := Mux(io.stall, internal_jump, io.jump_in)
  io.jump_out     := Mux(io.jumpOrBranch, false.B, internal_jump)

  val internal_branch   = RegInit(false.B)
  internal_branch   := Mux(io.stall, internal_branch, io.branch_in)
  io.branch_out     := Mux(io.jumpOrBranch, false.B, internal_branch)

  val internal_branchtype   = RegInit(branchType.DC)
  internal_branchtype   := Mux(io.stall, internal_branchtype, io.branchtype_in)
  io.branchtype_out     := Mux(io.jumpOrBranch, branchType.DC, internal_branchtype)

  val internal_ALUop = RegInit(0.U(4.W))
  internal_ALUop := Mux(io.stall, internal_ALUop, io.ALUop_in)
  io.ALUop_out   := Mux(io.jumpOrBranch, 0.U, internal_ALUop)

  val internal_op1Select = RegInit(0.U(32.W))
  internal_op1Select := Mux(io.stall, internal_op1Select, io.op1Select_in)
  io.op1Select_out   := Mux(io.jumpOrBranch, 0.U, internal_op1Select)

  val internal_op2Select = RegInit(0.U(32.W))
  internal_op2Select := Mux(io.stall, internal_op2Select, io.op2Select_in)
  io.op2Select_out   := Mux(io.jumpOrBranch, 0.U, internal_op2Select)

  val internal_readData1 = RegInit(0.U(32.W))
  internal_readData1 := Mux(io.stall, internal_readData1, io.readData1_in)
  io.readData1_out   := Mux(io.jumpOrBranch, 0.U, internal_readData1)

  val internal_readData2 = RegInit(0.U(32.W))
  internal_readData2 := Mux(io.stall, internal_readData2, io.readData2_in)
  io.readData2_out   := Mux(io.jumpOrBranch, 0.U, internal_readData2)

  val internal_memWrite = RegInit(false.B)
  internal_memWrite := Mux(io.stall, internal_memWrite, io.memWrite_in)
  io.memWrite_out   := Mux(io.jumpOrBranch, false.B, internal_memWrite)

  val internal_memRead = RegInit(false.B)
  internal_memRead := Mux(io.stall, internal_memRead, io.memRead_in)
  io.memRead_out   := Mux(io.jumpOrBranch, false.B, internal_memRead)

  val internal_rs1 = RegInit(0.U(32.W))
  internal_rs1 := Mux(io.stall, internal_rs1, io.rs1_in)
  io.rs1_out   := Mux(io.jumpOrBranch, 0.U, internal_rs1)

  val internal_rs2 = RegInit(0.U(32.W))
  internal_rs2 := Mux(io.stall, internal_rs2, io.rs2_in)
  io.rs2_out   := Mux(io.jumpOrBranch, 0.U, internal_rs2)

  val internal_regWrite = RegInit(false.B)
  internal_regWrite := Mux(io.stall, internal_regWrite, io.regWrite_in)
  io.regWrite_out   := Mux(io.jumpOrBranch, false.B, internal_regWrite)

  val internal_regRd = RegInit(0.U(32.W))
  internal_regRd    := Mux(io.stall, internal_regRd, io.registerRd_in)
  io.registerRd_out := Mux(io.jumpOrBranch, 0.U, internal_regRd)
}
