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
    Pipeline connections
    */

  // IF -> IFID Barrier
  IFBarrier.PCIn := IF.io.PC
  IFBarrier.instructionIn := IF.io.instruction 

  // IFID Barrier -> ID
  ID.io.instruction := IFBarrier.instructionOut
  ID.io.currentPC   := IFBarrier.PCOut

  // ID -> IDEX Barrier
  IDBarrier.op1In       := ID.io.op1
  IDBarrier.op2In       := ID.io.op2
  IDBarrier.aluOpIn     := ID.io.aluOp
  IDBarrier.rdIn        := ID.io.rd
  IDBarrier.regWriteIn  := ID.io.regWrite
  IDBarrier.memReadIn   := ID.io.memRead
  IDBarrier.memWriteIn  := ID.io.memWrite
  IDBarrier.writeDataIn := ID.io.writeData
  IDBarrier.jumpIn      := ID.io.jump 
  IDBarrier.returnAddrIn:= ID.io.returnAddr
  IDBarrier.branchIn    := ID.io.branch 
  IDBarrier.branchTypeIn:= ID.io.branchType 
  IDBarrier.branchTargetIn:= ID.io.branchTarget 

  // IDEX Barrier -> EX
  EX.io.op1        := IDBarrier.op1Out
  EX.io.op2        := IDBarrier.op2Out
  EX.io.aluOp      := IDBarrier.aluOpOut
  EX.io.rd         := IDBarrier.rdOut
  EX.io.regWriteIn := IDBarrier.regWriteOut
  EX.io.memReadIn  := IDBarrier.memReadOut
  EX.io.memWriteIn := IDBarrier.memWriteOut
  EX.io.writeDataIn := IDBarrier.writeDataOut
  EX.io.jumpIn     := IDBarrier.jumpOut
  EX.io.returnAddrIn:= IDBarrier.returnAddrOut
  EX.io.branchIn   := IDBarrier.branchOut    
  EX.io.branchTypeIn := IDBarrier.branchTypeOut 
  EX.io.branchTargetIn := IDBarrier.branchTargetOut

  // EX -> EXMEM Barrier
  EXBarrier.aluResultIn := EX.io.aluResult
  EXBarrier.rdIn        := EX.io.rdOut
  EXBarrier.regWriteIn  := EX.io.regWriteOut
  EXBarrier.memReadIn   := EX.io.memReadOut
  EXBarrier.memWriteIn  := EX.io.memWriteOut
  EXBarrier.writeDataIn := EX.io.writeDataOut
  EXBarrier.jumpIn      := EX.io.jumpOut
  EXBarrier.jumpTargetIn := EX.io.jumpTarget
  EXBarrier.returnAddrIn := EX.io.returnAddrOut 

  // EXMEM Barrier -> MEM
  MEM.io.aluResult := EXBarrier.aluResultOut
  MEM.io.rd        := EXBarrier.rdOut
  MEM.io.regWrite  := EXBarrier.regWriteOut
  MEM.io.memRead   := EXBarrier.memReadOut
  MEM.io.memWrite  := EXBarrier.memWriteOut
  MEM.io.storeData := EXBarrier.writeDataOut
  MEM.io.jump       := EXBarrier.jumpOut    
  MEM.io.jumpTarget := EXBarrier.jumpTargetOut 
  MEM.io.returnAddr := EXBarrier.returnAddrOut 

  IF.io.jumpEnable  := MEM.io.jumpOut
  IF.io.jumpTarget  := MEM.io.jumpTargetOut
  IF.io.branchTaken := EX.io.branchTaken
  IF.io.branchTarget := EX.io.branchTarget

  // MEM -> MEMWB Barrier
  MEMBarrier.writeDataIn := MEM.io.writeData
  MEMBarrier.rdIn        := MEM.io.rdOut
  MEMBarrier.regWriteIn  := MEM.io.regWriteOut

  // Write Back (MEMWB Barrier -> Registers via ID)
  // Utilisation des nouveaux ports IO de ID
  ID.io.writeBack.writeEnable  := MEMBarrier.regWriteOut
  ID.io.writeBack.writeAddress := MEMBarrier.rdOut
  ID.io.writeBack.writeData    := MEMBarrier.writeDataOut

  //printf("EX Stage: ALUResult=%d, RD=%d, RegWrite=%b\n", 
  //     EX.io.aluResult, EX.io.rdOut, EX.io.regWriteOut)
  //printf("WB Stage: WriteData=%d, WriteAddr=%d, WriteEnable=%b\n",
  //     MEMBarrier.writeDataOut, MEMBarrier.rdOut, MEMBarrier.regWriteOut)
}
