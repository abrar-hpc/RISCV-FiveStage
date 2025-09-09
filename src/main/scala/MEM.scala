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
      val memRead     = Input(Bool())
      val memWrite    = Input(Bool())
      val storeData   = Input(UInt(32.W))
      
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
  DMEM.io.dataIn      := io.storeData
  DMEM.io.dataAddress := io.aluResult 
  DMEM.io.writeEnable := io.memWrite  

  val memReadReg = RegNext(io.memRead, false.B)
  val aluResultReg = RegNext(io.aluResult, 0.U(32.W))
  val rdReg = RegNext(io.rd, 0.U(5.W))
  val regWriteReg = RegNext(io.regWrite, false.B)

  io.writeData := Mux(memReadReg, DMEM.io.dataOut, aluResultReg)
  io.rdOut := rdReg
  io.regWriteOut := regWriteReg
  //printf("MEM: memRead=%b, ALU=%d, DMEM=%d, writeData=%d\n", io.memRead, io.aluResult, DMEM.io.dataOut, io.writeData)
}
