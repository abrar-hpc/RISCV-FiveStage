package FiveStage
import chisel3._
import chisel3.util.{ BitPat, MuxCase, MuxLookup }
import chisel3.experimental.MultiIOModule

/**
 * Instruction Decode (ID) Stage
 * Decodes instructions, reads registers, generates immediates
 */
class InstructionDecode extends MultiIOModule {

  // Don't touch the test harness
  val testHarness = IO(
    new Bundle {
      val registerSetup = Input(new RegisterSetupSignals)
      val registerPeek  = Output(UInt(32.W))
      val testUpdates   = Output(new RegisterUpdates)
    })

  val io = IO(
    new Bundle {
      val instruction    = Input(new Instruction)
      val pcIn           = Input(UInt())

      val immediate      = Output(UInt(32.W))

      val jumpSignal     = Output(Bool())
      val branchSignal   = Output(Bool())
      val branchType     = Output(UInt(3.W))

      val memWriteSig    = Output(Bool())
      val memReadSig     = Output(Bool())

      val aluOperation   = Output(UInt(4.W))
      val regData1       = Output(UInt(32.W))
      val op1Selector    = Output(UInt(1.W))
      val regData2       = Output(UInt(32.W))
      val op2Selector    = Output(UInt(1.W))

      val sourceReg1     = Output(UInt(32.W))  // rs1 address
      val sourceReg2     = Output(UInt(32.W))  // rs2 address

      val wbData         = Input(UInt(32.W))   // Write-back data

      val regWriteOut    = Output(Bool())      // Register write enable (to next stage)
      val regWriteIn     = Input(Bool())       // Register write enable (from WB)
      val destRegOut     = Output(UInt(32.W))  // Destination register (to next stage)
      val destRegIn      = Input(UInt(32.W))   // Destination register (from WB)
    }
  )

  val registers = Module(new Registers)
  val decoder   = Module(new Decoder).io

  /**
    * Setup. You should not change this code
    */
  registers.testHarness.setup := testHarness.registerSetup
  testHarness.registerPeek    := registers.io.readData1
  testHarness.testUpdates     := registers.testHarness.testUpdates

  // Connect decoder
  decoder.instruction := io.instruction

  // Output control signals
  io.memWriteSig := decoder.controlSignals.memWrite
  io.memReadSig  := decoder.controlSignals.memRead
  io.regWriteOut := decoder.controlSignals.regWrite
  io.destRegOut  := Mux(decoder.controlSignals.regWrite, io.instruction.registerRd, 0.U)

  io.jumpSignal   := decoder.controlSignals.jump
  io.branchSignal := decoder.controlSignals.branch
  io.branchType   := decoder.branchType

  // Register file connections
  registers.io.readAddress1 := io.instruction.registerRs1
  registers.io.readAddress2 := io.instruction.registerRs2
  registers.io.writeEnable  := io.regWriteIn
  registers.io.writeAddress := io.destRegIn
  registers.io.writeData    := io.wbData

  // Internal forwarding for same-cycle write-read
  val forwardRs1 = (io.instruction.registerRs1 === io.destRegIn) && (io.destRegIn =/= 0.U)
  val forwardRs2 = (io.instruction.registerRs2 === io.destRegIn) && (io.destRegIn =/= 0.U)
  
  io.regData1 := Mux(forwardRs1, io.wbData, registers.io.readData1)
  io.op1Selector := decoder.op1Select
  io.regData2 := Mux(forwardRs2, io.wbData, registers.io.readData2)
  io.op2Selector := decoder.op2Select

  io.sourceReg1 := io.instruction.registerRs1
  io.sourceReg2 := io.instruction.registerRs2

  io.aluOperation := decoder.ALUop

  // Generate immediate based on format
  val rawImmediate = MuxLookup(decoder.immType, 0.S(32.W), Seq(
    ImmFormat.ITYPE -> io.instruction.immediateIType,
    ImmFormat.STYPE -> io.instruction.immediateSType,
    ImmFormat.BTYPE -> io.instruction.immediateBType,
    ImmFormat.UTYPE -> io.instruction.immediateUType,
    ImmFormat.JTYPE -> io.instruction.immediateJType
  ))

  io.immediate := rawImmediate.pad(32).asUInt
}
