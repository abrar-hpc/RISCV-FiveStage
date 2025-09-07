package FiveStage
import chisel3._
import chisel3.util._
import chisel3.experimental.MultiIOModule


class MemoryFetch() extends MultiIOModule {


  // Don't touch the test harness
  val testHarness = IO(
    new Bundle {
      val DMEMsetup      = Input(new DMEMsetupSignals)
      val DMEMpeek       = Output(UInt(32.W))

      val testUpdates    = Output(new MemUpdates)
    })

  val io = IO(
    new Bundle {
      // Inputs from EX stage 
      val aluResult   = Input(UInt(32.W))
      val rd          = Input(UInt(5.W))
      val regWrite    = Input(Bool())
      
      // Outputs to WB 
      val writeData   = Output(UInt(32.W))  // Donnée à écrire dans le registre
      val rdOut       = Output(UInt(5.W))
      val regWriteOut = Output(Bool())
    })


  val DMEM = Module(new DMEM)


  /**
    * Setup. You should not change this code
    */
  DMEM.testHarness.setup  := testHarness.DMEMsetup
  testHarness.DMEMpeek    := DMEM.io.dataOut
  testHarness.testUpdates := DMEM.testHarness.testUpdates


  /**
    * Your code here.
    */
  DMEM.io.dataIn      := 0.U
  DMEM.io.dataAddress := 0.U
  DMEM.io.writeEnable := false.B

  io.writeData   := io.aluResult 
  io.rdOut       := io.rd       
  io.regWriteOut := io.regWrite
  
  //printf("MEM Stage: ALUResult=%d, RD=%d, RegWrite=%b\n", 
       //io.aluResult, io.rdOut, io.regWriteOut)
}
