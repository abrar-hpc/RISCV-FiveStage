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
    * Pipeline barrier registers
    */
   val IFBarrier  = Module(new IFBarrier).io
   val IDBarrier  = Module(new IDBarrier).io
   val EXBarrier  = Module(new EXBarrier).io
   val MEMBarrier = Module(new MEMBarrier).io

  /**
    * Pipeline stages
    */
  val ID  = Module(new InstructionDecode)
  val IF  = Module(new InstructionFetch)
  val EX  = Module(new Execute)
  val MEM = Module(new MemoryFetch)
  val hazardUnit = Module(new HazardDetectionUnit)
val cycleCounter = RegInit(0.U(32.W))
cycleCounter := cycleCounter + 1.U

  /**
    * Setup. You should not change this code
    */
  IF.testHarness.IMEMsetup     := testHarness.setupSignals.IMEMsignals
  ID.testHarness.registerSetup := testHarness.setupSignals.registerSignals
  MEM.testHarness.DMEMsetup    := testHarness.setupSignals.DMEMsignals

  testHarness.testReadouts.registerRead := ID.testHarness.registerPeek
  testHarness.testReadouts.DMEMread     := MEM.testHarness.DMEMpeek

  /**
    * Spying stuff
    */
  testHarness.regUpdates := ID.testHarness.testUpdates
  testHarness.memUpdates := MEM.testHarness.testUpdates
  testHarness.currentPC  := IF.testHarness.PC


  // Connect hazard detector - it looks at ID and EX stages
  hazardUnit.io.rs1_ID := ID.io.rs1
  hazardUnit.io.rs2_ID := ID.io.rs2
  hazardUnit.io.op1Select_ID := ID.io.op1Select
  hazardUnit.io.op2Select_ID := ID.io.op2Select

  hazardUnit.io.rd_EX := IDBarrier.rdOut
  hazardUnit.io.memRead_EX := IDBarrier.memReadOut

  /**
    * Pipeline connections with Forwarding
    */

   // Connect stall signals
  IF.io.stall := hazardUnit.io.stall
  IFBarrier.stall := hazardUnit.io.stall

  // IF Stage -> IF/ID Barrier
  IFBarrier.PCIn := IF.io.PC
  IFBarrier.instructionIn := IF.io.instruction 

  // IF/ID Barrier -> ID Stage
  ID.io.instruction := IFBarrier.instructionOut
  ID.io.currentPC   := IFBarrier.PCOut



  // ID Stage -> ID/EX barrier
  // When stalling, insert NOP into ID/EX barrier
  when(hazardUnit.io.stall) {
    IDBarrier.op1In := 0.U
    IDBarrier.op2In := 0.U
    IDBarrier.aluOpIn := ALUOps.ADD
    IDBarrier.rdIn := 0.U
    IDBarrier.regWriteIn := false.B
    IDBarrier.memReadIn := false.B
    IDBarrier.memWriteIn := false.B
    IDBarrier.writeDataIn := 0.U
    IDBarrier.jumpIn := false.B
    IDBarrier.returnAddrIn := 0.U
    IDBarrier.branchIn := false.B
    IDBarrier.branchTypeIn := 0.U
    IDBarrier.branchTargetIn := 0.U
    IDBarrier.rs1In := 0.U
    IDBarrier.rs2In := 0.U
    IDBarrier.op1SelectIn := Op1Select.rs1
    IDBarrier.op2SelectIn := Op2Select.rs2
  }.otherwise {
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
    
    // Pass register addresses for forwarding
    IDBarrier.rs1In       := ID.io.rs1
    IDBarrier.rs2In       := ID.io.rs2
    
    // Pass operand select signals
    IDBarrier.op1SelectIn := ID.io.op1Select
    IDBarrier.op2SelectIn := ID.io.op2Select
  }

  // ID/EX Barrier -> EX Stage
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
  
  // Pass register addresses for forwarding
  EX.io.rs1        := IDBarrier.rs1Out
  EX.io.rs2        := IDBarrier.rs2Out
  
  // Forwarding connections from MEM stage to EX stage
  EX.io.rd_MEM     := EXBarrier.rdOut
  EX.io.regWrite_MEM := EXBarrier.regWriteOut
  EX.io.aluResult_MEM := EXBarrier.aluResultOut
  
  // Forwarding connections from WB stage to EX stage  
  EX.io.rd_WB      := MEMBarrier.rdOut
  EX.io.regWrite_WB := MEMBarrier.regWriteOut
  EX.io.writeData_WB := MEMBarrier.writeDataOut

  EX.io.op1Select := IDBarrier.op1SelectOut
  EX.io.op2Select := IDBarrier.op2SelectOut

  // EX Stage -> EX/MEM Barrier
  EXBarrier.aluResultIn := EX.io.aluResult
  EXBarrier.rdIn        := EX.io.rdOut
  EXBarrier.regWriteIn  := EX.io.regWriteOut
  EXBarrier.memReadIn   := EX.io.memReadOut
  EXBarrier.memWriteIn  := EX.io.memWriteOut
  EXBarrier.writeDataIn := EX.io.writeDataOut
  EXBarrier.jumpIn      := EX.io.jumpOut
  EXBarrier.jumpTargetIn := EX.io.jumpTarget
  EXBarrier.returnAddrIn := EX.io.returnAddrOut 

  // EX/MEM Barrier -> MEM Stage
  MEM.io.aluResult := EXBarrier.aluResultOut
  MEM.io.rd        := EXBarrier.rdOut
  MEM.io.regWrite  := EXBarrier.regWriteOut
  MEM.io.memRead   := EXBarrier.memReadOut
  MEM.io.memWrite  := EXBarrier.memWriteOut
  MEM.io.storeData := EXBarrier.writeDataOut
  MEM.io.jump       := EXBarrier.jumpOut    
  MEM.io.jumpTarget := EXBarrier.jumpTargetOut 
  MEM.io.returnAddr := EXBarrier.returnAddrOut 

  // Control flow: branches resolved in EX, jumps resolved in MEM
  IF.io.jumpEnable  := MEM.io.jumpOut
  IF.io.jumpTarget  := MEM.io.jumpTargetOut
  IF.io.branchTaken := EX.io.branchTaken
  IF.io.branchTarget := EX.io.branchTarget

  // MEM Stage -> MEM/WB Barrier
  MEMBarrier.writeDataIn := MEM.io.writeData
  MEMBarrier.rdIn        := MEM.io.rdOut
  MEMBarrier.regWriteIn  := MEM.io.regWriteOut


  // Write Back: MEM/WB Barrier -> Registers (via ID stage)
  ID.io.writeBack.writeEnable  := MEMBarrier.regWriteOut
  ID.io.writeBack.writeAddress := MEMBarrier.rdOut
  ID.io.writeBack.writeData    := MEMBarrier.writeDataOut


  // Add this at the very end of CPU.scala, just before the closing brace

// Debug prints - print every cycle
/*  printf("=== CYCLE %d ===\n", cycleCounter)
  printf("IF: PC=%x\n", IF.testHarness.PC)
  printf("IFBarrier: PCOut=%x instrOut=%x\n", IFBarrier.PCOut, IFBarrier.instructionOut.asUInt)
  printf("ID: PC=%x instr=%x\n", ID.io.currentPC, ID.io.instruction.asUInt)
  printf("IDBarrier: rdOut=%d\n", IDBarrier.rdOut)
  printf("EXBarrier: rdOut=%d regWriteOut=%b\n", EXBarrier.rdOut, EXBarrier.regWriteOut)
  printf("MEMBarrier: rdOut=%d regWriteOut=%b writeDataOut=%x\n", 
         MEMBarrier.rdOut, MEMBarrier.regWriteOut, MEMBarrier.writeDataOut)
  printf("\n")*/

}
