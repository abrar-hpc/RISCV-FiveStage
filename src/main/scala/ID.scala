package FiveStage
import chisel3._
import chisel3.util.{ BitPat, MuxCase, MuxLookup }
import chisel3.experimental.MultiIOModule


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
      val instruction = Input(new Instruction)
      val currentPC   = Input(UInt(32.W))
      
      val op1         = Output(UInt(32.W))
      val op2         = Output(UInt(32.W))
      val aluOp       = Output(UInt(4.W))
      val rd          = Output(UInt(5.W))
      val regWrite    = Output(Bool())

      val memRead     = Output(Bool())
      val memWrite    = Output(Bool())

      val writeData   = Output(UInt(32.W))

      val jump        = Output(Bool())
      val returnAddr  = Output(UInt(32.W))

      val branch      = Output(Bool())
      val branchType  = Output(UInt(3.W))
      val branchTarget = Output(UInt(32.W))
      
      val writeBack = Input(new Bundle {
        val writeEnable  = Bool()
        val writeAddress = UInt(5.W)
        val writeData    = UInt(32.W)
      })
    }
  )

  val registers = Module(new Registers)
  val decoder   = Module(new Decoder)


  /**
    * Setup. You should not change this code
    */
  registers.testHarness.setup := testHarness.registerSetup
  testHarness.registerPeek    := registers.io.readData1
  testHarness.testUpdates     := registers.testHarness.testUpdates


  /**
    * Connect decoder
    */
  decoder.io.instruction := io.instruction

  /**
    * Connect register file for reading
    */
  registers.io.readAddress1 := io.instruction.registerRs1
  registers.io.readAddress2 := io.instruction.registerRs2
  
  /**
    * Connect register file for writing (writeback from WB stage)
    */
  registers.io.writeEnable  := io.writeBack.writeEnable
  registers.io.writeAddress := io.writeBack.writeAddress
  registers.io.writeData    := io.writeBack.writeData


  
  val op1 = Wire(UInt(32.W))
  op1 := MuxLookup(decoder.io.op1Select, registers.io.readData1, Array(
    Op1Select.rs1 -> registers.io.readData1,
    Op1Select.PC  -> io.currentPC  
  ))

  // Sélection de l'opérande 2

  val immediate = Wire(SInt(32.W))
  immediate := MuxLookup(decoder.io.immType, 0.S, Array(
  ImmFormat.ITYPE -> io.instruction.immediateIType,
  ImmFormat.STYPE -> io.instruction.immediateSType,
  ImmFormat.BTYPE -> io.instruction.immediateBType,
  ImmFormat.UTYPE -> io.instruction.immediateUType.asSInt,
  ImmFormat.JTYPE -> io.instruction.immediateJType
))

  val op2 = Wire(UInt(32.W))
  op2 := MuxLookup(decoder.io.op2Select, registers.io.readData2, Array(
    Op2Select.rs2 -> registers.io.readData2,
    Op2Select.imm -> immediate.asUInt
  ))

  io.op1      := op1
  io.op2      := op2
  io.aluOp    := decoder.io.ALUop
  io.rd       := io.instruction.registerRd
  io.regWrite := decoder.io.controlSignals.regWrite
  
  io.memRead  := decoder.io.controlSignals.memRead
  io.memWrite := decoder.io.controlSignals.memWrite
  io.writeData := registers.io.readData2

  io.jump     := decoder.io.controlSignals.jump
  io.returnAddr := io.currentPC + 4.U

  io.branch   := decoder.io.controlSignals.branch
  io.branchType := decoder.io.branchType
  io.branchTarget := io.currentPC + immediate.asUInt
  /*printf("ID: LW detected, memRead=%b, memWrite=%b\n", 
       io.memRead, io.memWrite)

  printf("ID RAW: instr=%x, opcode=%x, funct3=%x\n", 
       io.instruction.asUInt, io.instruction.opcode, io.instruction.funct3)*/
}
