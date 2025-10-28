package FiveStage

import chisel3._
import chisel3.core.Input
import chisel3.experimental.MultiIOModule
import chisel3.experimental._

/**
 * Five-Stage Pipelined CPU with FULL Fast Branch Handling
 * Stages: IF -> ID -> EX -> MEM -> WB
 * Handles data hazards via forwarding and stalling
 * Handles control hazards via flushing
 * Optimization: BEQ/BNE resolved in ID stage with forwarding from EX/MEM/WB
 */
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

  // Pipeline barriers
  val ifIdBarrier  = Module(new IFBarrier).io
  val idExBarrier  = Module(new IDBarrier).io
  val exMemBarrier = Module(new EXBarrier).io
  val memWbBarrier = Module(new MEMBarrier).io

  // Pipeline stages
  val ifStage  = Module(new InstructionFetch)
  val idStage  = Module(new InstructionDecode)
  val exStage  = Module(new Execute)
  val memStage = Module(new MemoryFetch)

  /**
    * Setup. You should not change this code
    */
  ifStage.testHarness.IMEMsetup     := testHarness.setupSignals.IMEMsignals
  idStage.testHarness.registerSetup := testHarness.setupSignals.registerSignals
  memStage.testHarness.DMEMsetup    := testHarness.setupSignals.DMEMsignals

  testHarness.testReadouts.registerRead := idStage.testHarness.registerPeek
  testHarness.testReadouts.DMEMread     := memStage.testHarness.DMEMpeek

  /**
    * Spying stuff
    */
  testHarness.regUpdates := idStage.testHarness.testUpdates
  testHarness.memUpdates := memStage.testHarness.testUpdates
  testHarness.currentPC  := ifStage.testHarness.PC

  // ========== IF Stage Connections ==========
  // Early branch from ID stage (BEQ/BNE with forwarding)
  ifStage.io.earlyBranchTaken := idStage.io.earlyBranchTaken
  ifStage.io.earlyBranchTarget := idStage.io.earlyBranchTarget
  
  // Late branch from EX stage (other branches, jumps, or BEQ/BNE with load-use)
  ifStage.io.lateBranchTaken := exMemBarrier.takeBranchOut
  ifStage.io.lateBranchTarget := exMemBarrier.branchTargetOut
  
  // Stall control
  ifStage.io.stallPipeline := exStage.io.stallRequired

  // ========== IF/ID Barrier Connections ==========
  ifIdBarrier.pcIn          := ifStage.io.currentPC
  ifIdBarrier.instrIn       := ifStage.io.instruction
  ifIdBarrier.stallPipeline := exStage.io.stallRequired
  // Only flush on late branch (early branch handled by IF directly)
  ifIdBarrier.flushPipeline := exMemBarrier.takeBranchOut

  // ========== ID Stage Connections ==========
  idStage.io.pcIn        := ifIdBarrier.pcOut
  idStage.io.instruction := ifIdBarrier.instrOut
  
  // Write-back connections (from WB stage)
  idStage.io.wbData      := memWbBarrier.wbDataOut
  idStage.io.regWriteIn  := memWbBarrier.regWriteOut
  idStage.io.destRegIn   := memWbBarrier.destRegOut
  
  // ===== FORWARDING PATHS TO ID STAGE =====
  // These allow ID to forward values when resolving early branches
  
  // Forward from EX stage (EX/MEM barrier)
  idStage.io.exAluResult := exMemBarrier.aluResultOut
  idStage.io.exDestReg   := exMemBarrier.destRegOut
  idStage.io.exRegWrite  := exMemBarrier.regWriteOut
  idStage.io.exMemRead   := exMemBarrier.memReadOut  // For load-use detection
  
  // Forward from MEM stage (MEM/WB barrier)
  idStage.io.memWbData   := memWbBarrier.wbDataOut
  idStage.io.memDestReg  := memWbBarrier.destRegOut
  idStage.io.memRegWrite := memWbBarrier.regWriteOut

  // ========== ID/EX Barrier Connections ==========
  idExBarrier.pcIn          := ifIdBarrier.pcOut
  idExBarrier.immIn         := idStage.io.immediate
  idExBarrier.jumpIn        := idStage.io.jumpSignal
  idExBarrier.branchIn      := idStage.io.branchSignal
  idExBarrier.branchTypeIn  := idStage.io.branchType
  idExBarrier.op1SelIn      := idStage.io.op1Selector
  idExBarrier.op2SelIn      := idStage.io.op2Selector
  idExBarrier.regData1In    := idStage.io.regData1
  idExBarrier.regData2In    := idStage.io.regData2
  idExBarrier.aluOpIn       := idStage.io.aluOperation
  idExBarrier.memWriteIn    := idStage.io.memWriteSig
  idExBarrier.memReadIn     := idStage.io.memReadSig
  idExBarrier.sourceReg1In  := idStage.io.sourceReg1
  idExBarrier.sourceReg2In  := idStage.io.sourceReg2
  idExBarrier.regWriteIn    := idStage.io.regWriteOut
  idExBarrier.destRegIn     := idStage.io.destRegOut
  idExBarrier.isEarlyBranchIn := idStage.io.isEarlyBranch
  idExBarrier.stallPipeline := exStage.io.stallRequired
  // Don't flush IDBarrier on early branch - the branch instruction is in ID!
  idExBarrier.flushPipeline := exMemBarrier.takeBranchOut

  // ========== EX Stage Connections ==========
  exStage.io.pcIn           := idExBarrier.pcOut
  exStage.io.immediate      := idExBarrier.immOut
  exStage.io.jumpSignal     := idExBarrier.jumpOut
  exStage.io.branchSignal   := idExBarrier.branchOut
  exStage.io.branchType     := idExBarrier.branchTypeOut
  exStage.io.isEarlyBranch  := idExBarrier.isEarlyBranchOut
  exStage.io.op1Selector    := idExBarrier.op1SelOut
  exStage.io.op2Selector    := idExBarrier.op2SelOut
  exStage.io.regData1       := idExBarrier.regData1Out
  exStage.io.regData2       := idExBarrier.regData2Out
  exStage.io.sourceReg1     := idExBarrier.sourceReg1Out
  exStage.io.sourceReg2     := idExBarrier.sourceReg2Out
  exStage.io.aluOperation   := idExBarrier.aluOpOut
  exStage.io.memWriteSig    := idExBarrier.memWriteOut
  exStage.io.loadInProgress := memStage.io.loadInProgress

  // Forwarding from later stages to EX
  exStage.io.destRegMEM := exMemBarrier.destRegOut
  exStage.io.valueMEM   := exMemBarrier.aluResultOut
  exStage.io.destRegWB  := memWbBarrier.destRegOut
  exStage.io.valueWB    := memWbBarrier.wbDataOut

  // ========== EX/MEM Barrier Connections ==========
  exMemBarrier.aluResultIn    := exStage.io.aluResultOut
  exMemBarrier.branchTargetIn := exStage.io.branchTargetOut
  exMemBarrier.takeBranchIn   := exStage.io.takeBranchOut
  exMemBarrier.memWriteIn     := idExBarrier.memWriteOut
  exMemBarrier.memReadIn      := idExBarrier.memReadOut
  exMemBarrier.memDataIn      := exStage.io.memWriteDataOut
  exMemBarrier.regWriteIn     := idExBarrier.regWriteOut
  exMemBarrier.destRegIn      := idExBarrier.destRegOut
  exMemBarrier.stallPipeline  := exStage.io.stallRequired

  // ========== MEM Stage Connections ==========
  memStage.io.memWriteEn   := exMemBarrier.memWriteOut
  memStage.io.memReadEn    := exMemBarrier.memReadOut
  memStage.io.memWriteData := exMemBarrier.memDataOut
  memStage.io.memAddress   := exMemBarrier.aluResultOut

  // ========== MEM/WB Barrier Connections ==========
  memWbBarrier.wbDataIn  := memStage.io.wbDataOut
  memWbBarrier.regWriteIn := exMemBarrier.regWriteOut
  memWbBarrier.destRegIn  := exMemBarrier.destRegOut
}
