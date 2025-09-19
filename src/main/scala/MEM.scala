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
      val aluResult   = Input(UInt(32.W))    // Address for load/store or ALU result
      val rd          = Input(UInt(5.W))
      val regWrite    = Input(Bool())
      val memRead     = Input(Bool())
      val memWrite    = Input(Bool())
      val storeData   = Input(UInt(32.W))    // Data to write to memory
      val jump        = Input(Bool())
      val jumpTarget  = Input(UInt(32.W))
      val returnAddr  = Input(UInt(32.W))    // PC+4 for jump instructions
      
      // Outputs to WB stage
      val writeData     = Output(UInt(32.W)) // Data to write back to register
      val rdOut         = Output(UInt(5.W))
      val regWriteOut   = Output(Bool())
      val jumpOut       = Output(Bool())
      val jumpTargetOut = Output(UInt(32.W))
    })

  val DMEM = Module(new DMEM)

  /**
    * Setup. You should not change this code
    */
  DMEM.testHarness.setup  := testHarness.DMEMsetup
  testHarness.DMEMpeek    := DMEM.io.dataOut
  testHarness.testUpdates := DMEM.testHarness.testUpdates

  /**
    * Memory interface connections
    */
  DMEM.io.dataIn      := io.storeData   // Data for store operations
  DMEM.io.dataAddress := io.aluResult   // Memory address from ALU
  DMEM.io.writeEnable := io.memWrite    // Enable write for store operations

  // Pipeline registers to delay signals by one cycle for memory access
  val memReadReg = RegNext(io.memRead, false.B)
  val aluResultReg = RegNext(io.aluResult, 0.U(32.W))
  val rdReg = RegNext(io.rd, 0.U(5.W))
  val regWriteReg = RegNext(io.regWrite, false.B)

  val jumpReg = RegNext(io.jump, false.B)
  val jumpTargetReg = RegNext(io.jumpTarget, 0.U(32.W))
  val returnAddrReg = RegNext(io.returnAddr, 0.U(32.W))

  // Select writeback data based on instruction type
  val writeDataMux = Wire(UInt(32.W))
  writeDataMux := MuxCase(aluResultReg, Array(
    memReadReg -> DMEM.io.dataOut,    // LW: data read from memory
    jumpReg    -> returnAddrReg       // JAL/JALR: return address (PC+4)
  ))

  // Outputs to WB stage
  io.writeData := writeDataMux
  io.rdOut := rdReg
  io.regWriteOut := regWriteReg

  // Jump control outputs (fed back to IF stage)
  io.jumpOut  := jumpReg
  io.jumpTargetOut := jumpTargetReg
  
  //printf("MEM: memRead=%b, ALU=%d, DMEM=%d, writeData=%d\n", io.memRead, io.aluResult, DMEM.io.dataOut, io.writeData)
}
