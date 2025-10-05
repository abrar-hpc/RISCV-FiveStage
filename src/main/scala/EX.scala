package FiveStage

import chisel3._
import chisel3.experimental.MultiIOModule
import chisel3.util.{MuxLookup, MuxCase}

class Execute extends MultiIOModule {
  val io = IO(new Bundle {
    // Inputs from ID stage
    val op1        = Input(UInt(32.W))
    val op2        = Input(UInt(32.W))
    val aluOp      = Input(UInt(4.W))
    val rd         = Input(UInt(5.W))
    val regWriteIn = Input(Bool())
    val memReadIn  = Input(Bool())
    val memWriteIn = Input(Bool())
    val writeDataIn = Input(UInt(32.W))
    val jumpIn      = Input(Bool())
    val returnAddrIn = Input(UInt(32.W))
    val branchIn    = Input(Bool())
    val branchTypeIn = Input(UInt(3.W))
    val branchTargetIn = Input(UInt(32.W))
    
    // Register source addresses for forwarding (from ID/EX barrier)
    val rs1        = Input(UInt(5.W))
    val rs2        = Input(UInt(5.W))
    
    // Operand select signals to know if we use registers or immediates/PC
    val op1Select  = Input(UInt(1.W))
    val op2Select  = Input(UInt(1.W))
    
    // Forwarding inputs from MEM stage (from EX/MEM barrier)
    val rd_MEM     = Input(UInt(5.W))
    val regWrite_MEM = Input(Bool())
    val aluResult_MEM = Input(UInt(32.W))
    
    // Forwarding inputs from WB stage (from MEM/WB barrier)
    val rd_WB      = Input(UInt(5.W))
    val regWrite_WB = Input(Bool())
    val writeData_WB = Input(UInt(32.W))

    // Outputs to MEM stage
    val aluResult  = Output(UInt(32.W))
    val rdOut      = Output(UInt(5.W))
    val regWriteOut= Output(Bool())
    val memReadOut = Output(Bool())
    val memWriteOut= Output(Bool())
    val writeDataOut = Output(UInt(32.W))
    val jumpTarget = Output(UInt(32.W))
    val jumpOut      = Output(Bool())
    val returnAddrOut = Output(UInt(32.W))

    // Branch resolution outputs (fed back to IF stage)
    val branchTaken = Output(Bool()) 
    val branchTarget = Output(UInt(32.W))
  })

  val alu = Module(new ALU)
  val forwarder = Module(new ForwardingUnit)
  
  // Connect forwarding unit inputs
  forwarder.io.rs1_EX := io.rs1
  forwarder.io.rs2_EX := io.rs2
  
  forwarder.io.rd_MEM := io.rd_MEM
  forwarder.io.regWrite_MEM := io.regWrite_MEM
  forwarder.io.aluResult_MEM := io.aluResult_MEM
  
  forwarder.io.rd_WB := io.rd_WB
  forwarder.io.regWrite_WB := io.regWrite_WB
  forwarder.io.writeData_WB := io.writeData_WB
  
  forwarder.io.regData1 := io.op1
  forwarder.io.regData2 := io.op2
  
  // Use forwarded operands for ALU
  alu.io.op1   := forwarder.io.forwardedOp1
  alu.io.op2   := forwarder.io.forwardedOp2
  alu.io.aluOp := io.aluOp

  // Branch condition evaluation
  val branchCondition = Wire(Bool())
  val aluResult = alu.io.result
  val op1Signed = forwarder.io.forwardedOp1.asSInt  // Use forwarded values for comparisons
  val op2Signed = forwarder.io.forwardedOp2.asSInt
  
  // Branch condition evaluation based on comparison type
  branchCondition := MuxLookup(io.branchTypeIn, false.B, Array(
    branchType.beq  -> (aluResult === 0.U),                    // Equal (op1 - op2 == 0)
    branchType.neq  -> (aluResult =/= 0.U),                    // Not equal (op1 - op2 != 0)
    branchType.lt   -> (op1Signed < op2Signed),                // Less than (signed)
    branchType.gte  -> (op1Signed >= op2Signed),               // Greater or equal (signed)
    branchType.ltu  -> (forwarder.io.forwardedOp1 < forwarder.io.forwardedOp2),  // Less than (unsigned)
    branchType.gteu -> (forwarder.io.forwardedOp1 >= forwarder.io.forwardedOp2)  // Greater or equal (unsigned)
  ))

  val branchTaken = io.branchIn && branchCondition

  // JALR requires clearing the LSB of the computed address
  val jumpTarget = Wire(UInt(32.W))
  jumpTarget := Mux(io.jumpIn, 
    alu.io.result & "hFFFFFFFE".U,  // Clear LSB for JALR
    alu.io.result
  )

  // Pass-through outputs to MEM stage
  io.aluResult   := alu.io.result
  io.rdOut       := io.rd
  io.regWriteOut := io.regWriteIn

  io.memReadOut  := io.memReadIn
  io.memWriteOut := io.memWriteIn
  
  // For store operations, we need to forward the write data as well
  // This handles cases like: lw x1, 0(x2); sw x1, 4(x3)
  val forwardedWriteData = Wire(UInt(32.W))
  forwardedWriteData := MuxCase(io.writeDataIn, Array(
    // Forward from MEM stage if rs2 (write data source) matches rd_MEM
    (io.regWrite_MEM && (io.rd_MEM =/= 0.U) && (io.rd_MEM === io.rs2)) -> io.aluResult_MEM,
    // Forward from WB stage if rs2 matches rd_WB  
    (io.regWrite_WB && (io.rd_WB =/= 0.U) && (io.rd_WB === io.rs2)) -> io.writeData_WB
  ))
  
  io.writeDataOut := forwardedWriteData

  io.jumpOut   := io.jumpIn
  io.jumpTarget := jumpTarget
  io.returnAddrOut := io.returnAddrIn

  // Branch resolution for IF stage
  io.branchTaken := branchTaken
  io.branchTarget := io.branchTargetIn


  printf("EX: rs1=%d rs2=%d op1Sel=%d op2Sel=%d \n",
       io.rs1, io.rs2, io.op1Select, io.op2Select)
printf("EX: op1=%d op2=%d fwd1=%d fwd2=%d result=%d\n",
       io.op1, io.op2, forwarder.io.forwardedOp1, forwarder.io.forwardedOp2, alu.io.result)
}
