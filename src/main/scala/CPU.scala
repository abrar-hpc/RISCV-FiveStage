package FiveStage

import chisel3._
import chisel3.core.Input
import chisel3.experimental.MultiIOModule
import chisel3.experimental._


class CPU extends MultiIOModule {

  val testHarness = IO(
    new Bundle {
      val setupSignals = Input(new SetupSignals)
      val testReadouts = Output(new TestReadouts)
      val regUpdates   = Output(new RegisterUpdates)
      val memUpdates   = Output(new MemUpdates)
      val currentPC    = Output(UInt(32.W))
    }
  )

  /**
    You need to create the classes for these yourself
    */
  val IFBarrier  = Module(new IFBarrier).io
  val IDBarrier  = Module(new IDBarrier).io
  val EXBarrier  = Module(new EXBarrier).io
  val MEMBarrier = Module(new MEMBarrier).io

  val ID  = Module(new InstructionDecode)
  val IF  = Module(new InstructionFetch)
  val EX  = Module(new Execute)
  val MEM = Module(new MemoryFetch)
  // val WB  = Module(new Execute) (You may not need this one?)


  /**
    * Setup. You should not change this code
    */
  IF.testHarness.IMEMsetup     := testHarness.setupSignals.IMEMsignals
  ID.testHarness.registerSetup := testHarness.setupSignals.registerSignals
  MEM.testHarness.DMEMsetup    := testHarness.setupSignals.DMEMsignals

  testHarness.testReadouts.registerRead := ID.testHarness.registerPeek
  testHarness.testReadouts.DMEMread     := MEM.testHarness.DMEMpeek

  /**
    spying stuff
    */
  testHarness.regUpdates := ID.testHarness.testUpdates
  testHarness.memUpdates := MEM.testHarness.testUpdates
  testHarness.currentPC  := IF.testHarness.PC


  /**
    TODO: Your code here
    */

  IFBarrier.PC_in := IF.io.PC
  IFBarrier.instruction_in := IF.io.instruction
  IFBarrier.stall := EX.io.stall
  IFBarrier.jumpOrBranch := EXBarrier.jumpORbranch_out

  ID.io.PC          := IFBarrier.PC_out
  ID.io.instruction := IFBarrier.instruction_out

  IDBarrier.PC_in         := IFBarrier.PC_out
  IDBarrier.imm_in        := ID.io.imm
  IDBarrier.jump_in       := ID.io.jump
  IDBarrier.branch_in     := ID.io.branch
  IDBarrier.branchtype_in := ID.io.branchtype
  IDBarrier.op1Select_in  := ID.io.op1Select
  IDBarrier.op2Select_in  := ID.io.op2Select
  IDBarrier.readData1_in  := ID.io.readData1
  IDBarrier.readData2_in  := ID.io.readData2
  IDBarrier.ALUop_in      := ID.io.ALUop
  IDBarrier.memWrite_in   := ID.io.memWrite
  IDBarrier.memRead_in    := ID.io.memRead
  IDBarrier.rs1_in        := ID.io.rs1
  IDBarrier.rs2_in        := ID.io.rs2
  IDBarrier.regWrite_in   := ID.io.regWrite_out
  IDBarrier.registerRd_in := ID.io.registerRd_out
  IDBarrier.stall := EX.io.stall
  IDBarrier.jumpOrBranch := EXBarrier.jumpORbranch_out

  EX.io.PC          := IDBarrier.PC_out
  EX.io.imm         := IDBarrier.imm_out
  EX.io.jump        := IDBarrier.jump_out
  EX.io.branch      := IDBarrier.branch_out
  EX.io.branchtype  := IDBarrier.branchtype_out
  EX.io.op1Select   := IDBarrier.op1Select_out
  EX.io.op2Select   := IDBarrier.op2Select_out
  EX.io.readData1   := IDBarrier.readData1_out
  EX.io.readData2   := IDBarrier.readData2_out
  EX.io.rs1         := IDBarrier.rs1_out
  EX.io.rs2         := IDBarrier.rs2_out
  EX.io.ALUop       := IDBarrier.ALUop_out
  EX.io.memWrite    := IDBarrier.memWrite_out

  EX.io.maybeStall  := MEM.io.maybeStall

  EXBarrier.aluResult_in    := EX.io.aluResult
  EXBarrier.PC_new_in       := EX.io.PC_new
  EXBarrier.jumpORbranch_in := EX.io.jumpORbranch
  EXBarrier.memWrite_in     := IDBarrier.memWrite_out
  EXBarrier.memRead_in      := IDBarrier.memRead_out
  EXBarrier.readData2_in    := EX.io.memWriteData
  EXBarrier.regWrite_in     := IDBarrier.regWrite_out
  EXBarrier.registerRd_in   := IDBarrier.registerRd_out
  EXBarrier.stall := EX.io.stall

  IF.io.jumpORbranch  := EXBarrier.jumpORbranch_out
  IF.io.PC_new        := EXBarrier.PC_new_out
  IF.io.stall         := EX.io.stall

  EX.io.rdMEM  := EXBarrier.registerRd_out
  EX.io.valMEM := EXBarrier.aluResult_out
  EX.io.rdWB   := MEMBarrier.registerRd_out
  EX.io.valWB  := MEMBarrier.memOut_out

  MEM.io.memWrite  := EXBarrier.memWrite_out
  MEM.io.memRead   := EXBarrier.memRead_out
  MEM.io.readData2       := EXBarrier.readData2_out
  MEM.io.aluResult := EXBarrier.aluResult_out


  MEMBarrier.memOut_in := MEM.io.memOut
  MEMBarrier.regWrite_in := EXBarrier.regWrite_out
  MEMBarrier.registerRd_in := EXBarrier.registerRd_out

  ID.io.writeData := MEMBarrier.memOut_out
  ID.io.regWrite_in := MEMBarrier.regWrite_out
  ID.io.registerRd_in := MEMBarrier.registerRd_out
}
