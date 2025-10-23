package FiveStage
import chisel3._
import chisel3.util.{ BitPat, MuxCase, MuxLookup }
import chisel3.experimental.MultiIOModule


class Execute extends MultiIOModule {
  val io = IO(
    new Bundle {
      val PC        = Input(UInt(32.W))
      val PC_new    = Output(UInt(32.W))

      val imm       = Input(UInt(32.W))

      val jump          = Input(Bool())
      val branch        = Input(Bool())
      val jumpORbranch  = Output(Bool())
      val branchtype    = Input(UInt(3.W))

      val rdMEM   = Input(UInt(32.W))
      val rdWB    = Input(UInt(32.W))
      val rs1     = Input(UInt(32.W))
      val rs2     = Input(UInt(32.W))

      val valMEM  = Input(UInt(32.W))
      val valWB   = Input(UInt(32.W))

      val op1Select = Input(UInt(1.W))
      val readData1 = Input(UInt(32.W))
      val op2Select = Input(UInt(1.W))
      val readData2 = Input(UInt(32.W))
      
      val ALUop     = Input(UInt(4.W))
      val aluResult = Output(UInt(32.W))

      val memWrite = Input(Bool())
      val memWriteData = Output(UInt(32.W))

      val maybeStall = Input(Bool())
      val stall = Output(Bool())
    }
  )

  import branchType._

  val alu = Module(new ALU).io
  val forwardOp1 = Module(new ForwardingUnit).io
  val forwardOp2 = Module(new ForwardingUnit).io

  val actionOnBranchType = Array(
    branchType.beq    -> (alu.aluResult === 0.U),
    branchType.neq    -> (alu.aluResult =/= 0.U),
    branchType.gte    -> !alu.aluResult(0).asBool,
    branchType.lt     -> alu.aluResult(0).asBool,
    branchType.gteu   -> !alu.aluResult(0).asBool,
    branchType.ltu    -> alu.aluResult(0).asBool,
    branchType.jump   -> (false.B),
    branchType.DC     -> (false.B),
    )

  val branchComp = MuxLookup(io.branchtype, false.B, actionOnBranchType).asBool


  io.jumpORbranch := io.jump | (branchComp & io.branch)


  forwardOp1.maybeStall := io.maybeStall
  forwardOp1.realStall  := io.stall
  forwardOp1.inputReg := io.rs1
  forwardOp1.inputVal := io.readData1
  forwardOp1.rdWB := io.rdWB
  forwardOp1.valWB := io.valWB
  forwardOp1.rdMEM := io.rdMEM
  forwardOp1.valMEM := io.valMEM

  forwardOp2.maybeStall := io.maybeStall
  forwardOp2.realStall  := io.stall
  forwardOp2.inputReg := io.rs2
  forwardOp2.inputVal := io.readData2
  forwardOp2.rdWB := io.rdWB
  forwardOp2.valWB := io.valWB
  forwardOp2.rdMEM := io.rdMEM
  forwardOp2.valMEM := io.valMEM


  io.stall := (forwardOp1.stall & (io.op1Select === Op1Select.rs1)) | (forwardOp2.stall & (io.op2Select === Op2Select.rs2)) | (forwardOp2.stall & io.memWrite) 

  val op1 = forwardOp1.valueToUse
  val op2 = forwardOp2.valueToUse
  alu.op1 := Mux(io.op1Select === Op1Select.rs1, op1, io.PC)
  alu.op2 := Mux(io.op2Select === Op2Select.rs2, op2, io.imm)
  alu.ALUop := io.ALUop

  io.PC_new := Mux(io.branch, io.PC + io.imm, alu.aluResult)
  io.aluResult := Mux(io.jump, io.PC + 4.U, alu.aluResult)
  io.memWriteData := op2
}

