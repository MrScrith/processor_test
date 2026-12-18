package com.realityshards.pycpu;


import com.realityshards.pycpu.interfaces.i_pybus;
//import com.sun.istack.internal.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;

public class PyCPU
{
    // Definition of instructions
    private static final char INST_HALT = 0x0;
    private static final char INST_COPY = 0x1;
    private static final char INST_SET = 0x2;
    private static final char INST_INCDEC = 0x3;
    private static final char INST_ADDSUB = 0x4;
    private static final char INST_MULDIV = 0x5;
    private static final char INST_ANDOR = 0x6;
    private static final char INST_NOTNEG = 0x7;
    private static final char INST_SHIFT = 0x8;
    private static final char INST_SETVAL = 0x9;
    private static final char INST_STACK = 0xA;
    private static final char INST_MODIFIER = 0x01;

    // Definition of jumps
    private static final char JUMP_NONE = 0x0;
    private static final char JUMP_GTZ  = 0x1;
    private static final char JUMP_EZ   = 0x2;
    private static final char JUMP_GTEZ = 0x3;
    private static final char JUMP_LTZ  = 0x4;
    private static final char JUMP_LTEZ = 0x5;
    private static final char JUMP_NZ   = 0x6;
    private static final char JUMP_JUMP = 0x7;

    // Definition of registers
    private static final char REG_JUMP = 0x0;
    private static final char REG_MEMADD = 0x1;
    private static final char REG_MEMDATA = 0x2;
    private static final char REG_GP0 = 0x3;
    private static final char REG_GP1 = 0x4;
    private static final char REG_GP2 = 0x5;
    private static final char REG_GP3 = 0x6;
    private static final char REG_GP4 = 0x7;
    // These instructions are 'read only' so cannot be used for a 'destination'
    // they are only updated by internal processes.
    // the only exception is the flags register which is 'clear on read', which is in effect an external action.
    private static final char REG_INST = 0x8;
    private static final char REG_PC = 0x9;
    private static final char REG_STACK = 0xA;
    private static final char REG_ALU = 0xB;
    private static final char REG_UN0 = 0xC; // Unused
    private static final char REG_UN1 = 0xD; // Unused
    private static final char REG_UN2 = 0xE; // Unused
    private static final char REG_FLAGS = 0xF;

    // These flags are set in the flag register on ALU operations
    // These values should be publicly available to make it easier to test for them
    // being set by an operation.
    public static final char FLAG_CARRY_BIT    = 0x0001;
    public static final char FLAG_BORROW_BIT   = 0x0002;
    public static final char FLAG_ZERO_BIT     = 0x0004;
    public static final char FLAG_NEGATIVE_BIT = 0x0008;
    public static final char FLAG_HALT_BIT     = (char)0x8000;
    public static final char FLAG_RESET_BIT    = 0x4000;
    public static final char FLAG_ERROR_BIT    = 0x2000;

    public static final char STACK_START_LOCATION = (char)0x8000;

    public static final int CHAR_UNSIGNED_MAX = 65535;
    public static final int CHAR_SIGNED_MIN = -32768;
    public static final int CHAR_SIGNED_MAX = 32767;

    private i_pybus userRom;
    private i_pybus mainRom;
    private i_pybus ramBlock;
    private ArrayList<i_pybus> peripherals = new ArrayList<>();
    private int cycleCount;

    private char RegJump;    // Jump Register (if jump instruction set this is the address to jump to).
    private char RegMemAdd;  // Memory Address Register
    private char RegMemData; // Memory Data Register (value to write to or read from memory)
    private char RegInst;    // Instruction Register
    private char RegPC;      // Program Counter Register
    private char RegStack;   // Stack Pointer Register
    private char RegALU;     // ALU Output Register
    private char RegFlags;   // Flags Register
    private char[] RegGp = new char[5];    // 5 General Purpose Registers.

    public PyCPU (i_pybus uRom, i_pybus mRom, i_pybus uRam, i_pybus[] periphs)
    {
        userRom = uRom;
        mainRom = mRom;
        ramBlock = uRam;
        if ( periphs != null )
        {
            Collections.addAll(peripherals,periphs);
        }
    }



    public boolean init()
    {
        boolean retVal = true;

        RegJump = 0;
        RegMemAdd = 0;
        RegMemData = 0;
        RegInst = 0;
        RegPC = 0;
        RegStack = STACK_START_LOCATION;
        RegALU = 0;
        RegFlags = 0;
        Arrays.fill(RegGp,(char)0);
        cycleCount = 0;
        /*
            64k Address space:
                0x0000 - 0x1FFF : OS ROM is 8k
                0x2000 - 0x3FFF : Peripheral space is 8K
                0x4000 - 0x7FFF : User ROM is 16k, 1k to 16k can be utilized (based on item)
                0x8000 - 0xFFFF : User RAM is 32k, 1k to 32k can be utilized (based on item)
         */
        mainRom.init();
        if ( userRom != null)
        {
            userRom.init();
        }
        else
        {
            RegFlags |= FLAG_ERROR_BIT | FLAG_HALT_BIT;
            retVal = false;
        }

        if ( ramBlock != null)
        {
            ramBlock.init();
        }
        else
        {
            RegFlags |= FLAG_ERROR_BIT | FLAG_HALT_BIT;
            retVal = false;
        }

        loadNextInstruction(false);

        return retVal;
    }

    public void cycle(int count)
    {
        for ( int i = 0; i < count && !halt(); i++ )
        {
            // Execute is evaluated first, then it's return is
            // passed to load, which decides if the PC is incremented or not
            // (aka. if a jump instruction happened or not)
            loadNextInstruction(executeInstruction());
            cycleCount++;
        }
    }

    public boolean halt()
    {
      boolean retVal = false;

      if ( (RegFlags & FLAG_HALT_BIT) == FLAG_HALT_BIT )
      {
        retVal = true;
      }

      return retVal;
    }

    public void run()
    {
      while ( !halt() )
      {
        loadNextInstruction(executeInstruction());
        cycleCount++;
      }
    }

    public boolean reset(boolean cold)
    {
        boolean retVal = true;

        if( cold )
        {
            retVal = init();
        }
        else
        {
            RegPC = 0;
            RegStack = STACK_START_LOCATION;
            RegFlags |= FLAG_RESET_BIT;
        }

        return retVal;
    }

    public boolean addPeripheral(i_pybus periph)
    {
        return peripherals.add(periph);
    }

    public boolean removePeripheral(int periphIndex)
    {
        i_pybus item = peripherals.remove(periphIndex);

        return (item != null);
    }

    private boolean executeInstruction()
    {
        // IIII SSSS DDDT JJJM
        char inst = (char)((RegInst >> 12) & 0xF);
        char source = (char)((RegInst >> 8) & 0xF);
        char dest = (char)((RegInst >> 5) & 0x7);
        char jump = (char)((RegInst >> 1) & 0x7);
        boolean signed = ( (RegInst & 0x0010) == 0x0010);
        boolean modPos = ( (RegInst & 0x0001) == 0x0000);
        boolean doJump = false;

        if ( RegInst == 0x0 )
        {
          // Instruction is completely empty, probably off into unused/empty ROM
          RegFlags |= FLAG_HALT_BIT;
          doJump = false;
          jump = JUMP_NONE;
        }

        switch ( inst )
        {
            case INST_COPY:
                instruction_copy(source, dest, signed, modPos);
                break;
            case INST_SET:
                instruction_set(dest, modPos);
                break;
            case INST_INCDEC:
                instruction_incdec(source, signed, modPos);
                break;
            case INST_ADDSUB:
                instruction_addsub(source, dest, signed, modPos);
                break;
            case INST_MULDIV:
                instruction_muldiv(source, dest, signed, modPos);
                break;
            case INST_ANDOR:
                instruction_andor(source, dest, modPos);
                break;
            case INST_NOTNEG:
                instruction_notneg(source, modPos);
                break;
            case INST_SHIFT:
                instruction_shift(source, modPos);
                break;
            case INST_SETVAL:
                instruction_setval(dest);
                break;
            case INST_STACK:
                instruction_stack(source, dest, signed, modPos);
                doJump = true;
                jump = JUMP_NONE;
                // Set jump to None to ignore any jump instructions that might have
                // accidentally been tacked on.
                break;
            case INST_HALT:
            default:
                RegFlags |= FLAG_HALT_BIT;
                doJump = false;
                jump = JUMP_NONE;
        }


        switch ( jump )
        {
            case JUMP_NONE:
                // NO action
                break;
            case JUMP_GTZ:
                if ( ( RegFlags & (FLAG_ZERO_BIT | FLAG_NEGATIVE_BIT )) == 0 )
                {
                    doJump = true;
                }
                break;
            case JUMP_EZ:
                if ( ( RegFlags & FLAG_ZERO_BIT ) > 0 )
                {
                    doJump = true;
                }
                break;
            case JUMP_GTEZ:
                if ( ( RegFlags & ( FLAG_NEGATIVE_BIT )) == 0 )
                {
                    doJump = true;
                }
                break;
            case JUMP_LTZ:
                if ( ( RegFlags & ( FLAG_NEGATIVE_BIT ) ) > 0 )
                {
                    doJump = true;
                }
                break;
            case JUMP_LTEZ:
                if ( ( RegFlags & (FLAG_ZERO_BIT | FLAG_NEGATIVE_BIT )) > 0 )
                {
                    doJump = true;
                }
                break;
            case JUMP_NZ:
                if ( ( RegFlags & ( FLAG_ZERO_BIT ) ) == 0 )
                {
                    doJump = true;
                }
                break;
            case JUMP_JUMP:
                doJump = true;
        }

        if ( doJump )
        {
            // Load the address to jump to.
            RegPC = RegJump;
        }

        return !doJump;
    }

    private void instruction_copy(char source, char dest, boolean signed, boolean modPos)
    {
        if ( modPos )
        {
            write_to_reg(dest,read_from_reg(source));
        }
        else
        {
            write_to_reg(dest, (char)0x0);
            RegFlags |= FLAG_ZERO_BIT;
        }

    }

    private void instruction_set (char dest, boolean modPos)
    {
        if ( modPos )
        {
            write_to_reg(dest,(char)1);
        }
        else
        {
            write_to_reg(dest, (char)-1);
            RegFlags |= FLAG_NEGATIVE_BIT;
        }
    }

    private void instruction_incdec (char source, boolean signed, boolean modPos)
    {
        // This is an ALU operation, clear the flags register of ALU flags.
        RegFlags &= 0xFFF0;

        if ( modPos )
        {
            if ( signed )
            {
                int tmpVal = read_from_reg(source) + 1;

                if ( tmpVal == 0 )
                {
                    RegFlags |= FLAG_ZERO_BIT;
                }
                else if ( tmpVal > Short.MAX_VALUE )
                {
                    tmpVal = Short.MIN_VALUE;
                    RegFlags |= FLAG_CARRY_BIT | FLAG_NEGATIVE_BIT;
                }
                else if ( tmpVal < 0 )
                {
                    RegFlags |= FLAG_NEGATIVE_BIT;
                }

                RegALU = (char)tmpVal;

            }
            else
            {
                int val = read_from_reg(source);
                val += 1;
                if ( val > CHAR_UNSIGNED_MAX)
                {
                    val = 0;
                    RegFlags |= FLAG_CARRY_BIT | FLAG_ZERO_BIT;
                }

                RegALU = (char)val;
            }
        }
        else
        {
            if ( signed )
            {
                int tmpVal = read_from_reg(source) - 1;

                if ( tmpVal == 0 )
                {
                    RegFlags |= FLAG_ZERO_BIT;
                }
                else if ( tmpVal < Short.MIN_VALUE )
                {
                    tmpVal = Short.MAX_VALUE;
                    RegFlags |= FLAG_BORROW_BIT;
                }
                else if ( tmpVal < 0 )
                {
                    RegFlags |= FLAG_NEGATIVE_BIT;
                }

                RegALU = (char)tmpVal;
            }
            else
            {
                int val = read_from_reg(source);
                val -= 1;

                if ( val == 0)
                {
                    RegFlags |= FLAG_ZERO_BIT;
                }
                if ( val < 0 )
                {
                    val = CHAR_UNSIGNED_MAX;
                    RegFlags |= FLAG_BORROW_BIT;
                }

                RegALU = (char)val;
            }
        }
    }

    private void instruction_addsub(char source, char source_two, boolean signed, boolean modPos)
    {
        int tmpVal;
        short tmps1, tmps2;

        // This is an ALU operation, clear the flags register of ALU flags.
        RegFlags &= 0xFFF0;

        if ( modPos )
        {
            if ( signed )
            {
                tmps1 = (short)read_from_reg(source);
                tmps2 = (short)read_from_reg(source_two);
                tmpVal = (int)tmps1 + (int)tmps2;

                if ( tmpVal > CHAR_SIGNED_MAX )
                {
                    tmpVal = -(tmpVal & 0xFFFF);
                    RegFlags |= FLAG_CARRY_BIT;
                }

                if ( tmpVal < CHAR_SIGNED_MIN )
                {
                    tmpVal = tmpVal & 0xFFFF;
                    RegFlags |= FLAG_CARRY_BIT;
                }

            }
            else
            {
                tmpVal = read_from_reg(source) + read_from_reg(source_two);
                
                if ( tmpVal > CHAR_UNSIGNED_MAX )
                {
                    tmpVal = tmpVal & 0xFFFF;
                    RegFlags |= FLAG_CARRY_BIT;
                }
            }
        }
        else
        {

            if ( signed )
            {
                tmps1 = (short)read_from_reg(source);
                tmps2 = (short)read_from_reg(source_two);
                tmpVal = (int)tmps1 - (int)tmps2;
                if ( tmpVal < CHAR_SIGNED_MIN )
                {
                    RegFlags |= FLAG_BORROW_BIT;
                    tmpVal = tmpVal - CHAR_SIGNED_MIN;
                }

            }
            else
            {
                tmpVal = read_from_reg(source) - read_from_reg(source_two);
                if ( tmpVal < 0)
                {
                  RegFlags |= FLAG_BORROW_BIT;
                  tmpVal = tmpVal + CHAR_UNSIGNED_MAX;
                }
            }
        }

        RegALU = (char)tmpVal;

        if ( tmpVal < 0 )
        {
            RegFlags |= FLAG_NEGATIVE_BIT;
        }
        else if ( tmpVal == 0 )
        {
            RegFlags |= FLAG_ZERO_BIT;
        }

    }

    private void instruction_muldiv(char source, char source_two, boolean signed, boolean modPos)
    {
        int tmpVal;

        // This is an ALU operation, clear the flags register of ALU flags.
        RegFlags &= 0xFFF0;

        if ( modPos )
        {
            if ( signed )
            {
                tmpVal = read_from_reg(source) * read_from_reg(source_two);

                if ( tmpVal > Short.MAX_VALUE )
                {
                    RegFlags |= FLAG_CARRY_BIT;
                }

            }
            else
            {
                tmpVal = read_from_reg(source);
                tmpVal = tmpVal * read_from_reg(source_two);
                if ( tmpVal > CHAR_UNSIGNED_MAX )
                {
                    tmpVal = 0;
                    RegFlags |= FLAG_CARRY_BIT;
                }
            }
        }
        else
        {
            if ( signed )
            {
                tmpVal = read_from_reg(source) / read_from_reg(source_two);

            }
            else
            {
                tmpVal = read_from_reg(source);
                tmpVal = tmpVal / read_from_reg(source_two);
            }
        }

        RegALU = (char)tmpVal;

        if ( tmpVal > Short.MAX_VALUE )
        {
            RegFlags |= FLAG_CARRY_BIT;
        }
        else if ( tmpVal < 0 )
        {
            RegFlags |= FLAG_NEGATIVE_BIT;
        }
        else if ( tmpVal == 0 )
        {
            RegFlags |= FLAG_ZERO_BIT;
        }
    }

    private void instruction_andor (char source, char source_two, boolean modPos)
    {
        int tmpVal;

        // This is an ALU operation, clear the flags register of ALU flags.
        RegFlags &= 0xFFF0;

        if ( modPos )
        {

            tmpVal = read_from_reg(source) & read_from_reg(source_two);

        }
        else
        {

            tmpVal = read_from_reg(source) | read_from_reg(source_two);

        }

        if ( tmpVal == 0 )
        {
            RegFlags |= FLAG_ZERO_BIT;
        }

        RegALU = (char)tmpVal;
    }

    private void instruction_notneg (char source, boolean modPos)
    {
        int tmpVal;

        // This is an ALU operation, clear the flags register of ALU flags.
        RegFlags &= 0xFFF0;

        if ( modPos )
        {
            tmpVal = read_from_reg(source) ^ CHAR_UNSIGNED_MAX;
        }
        else
        {

            tmpVal = -read_from_reg(source);

        }

        if ( tmpVal == 0 )
        {
            RegFlags |= FLAG_ZERO_BIT;
        }

        RegALU = (char)tmpVal;
    }

    private void instruction_shift (char source, boolean modPos)
    {
        int tmpVal;

        // This is an ALU operation, clear the flags register of ALU flags.
        RegFlags &= 0xFFF0;

        if ( modPos )
        {
            tmpVal = read_from_reg(source) << 1;
        }
        else
        {

            tmpVal = read_from_reg(source) >> 1;

        }

        if ( tmpVal > Short.MAX_VALUE )
        {
            RegFlags |= FLAG_CARRY_BIT;
        }
        else if ( tmpVal < 0 )
        {
            RegFlags |= FLAG_NEGATIVE_BIT;
        }
        else if ( tmpVal == 0 )
        {
            RegFlags |= FLAG_ZERO_BIT;
        }

        RegALU = (char)tmpVal;
    }

    private void instruction_setval (char dest)
    {
        loadNextInstruction(true);
        write_to_reg(dest, read_from_reg(REG_INST));
    }

    // TODO Implement Stack Instruction
    private void instruction_stack(char source, char dest, boolean signed, boolean modPos)
    {
        // Process for stack operation.
        // Stack register points to the beginning of the stack
        // Beginning of the stack holds the next available address (aka, end of the stack)
        //
        //
        // On call, with a pos mod, a 'function call' happens
        //  1 : Stack End is loaded into MemAddr
        //  2 : Current stack address is pushed to memory, MemAddr incremented
        //  3 : Next PC value is pushed to memory, MemAddr incremented
        //  4 : Stack address is updated to current address, next memory address written to this address
        //  5 : Execution continues at location of new function
        //
        // On call, with a neg mod, a 'function return' happens
        //  1 : Next PC value is pulled from memory and written to PC Reg
        //  2 : Previous stack address is pulled from memory and written to Stack Reg
        //  3 : Execution continues at location of function return.

        if ( modPos )
        {
            // Function call stack instruction

            //  1 : Stack End is loaded into MemAddr
            RegMemAdd = RegStack;
            updateMemoryAddress();

            //  2 : Current stack address is pushed to memory, MemAddr incremented
            RegMemData = RegStack;
            writeMemoryData();
            RegMemAdd = (char)(RegMemAdd + 1);
            updateMemoryAddress();

            //  3 : Next PC value is pushed to memory, MemAddr incremented
            RegMemData = (char)(RegPC + 1);
            writeMemoryData();
            RegMemAdd = (char)(RegMemAdd + 1);
            updateMemoryAddress();

            //  4 : Stack address is updated to current address, next memory address written to this address
            RegStack = RegMemAdd;
            RegMemData = (char)(RegMemAdd + 1);
            writeMemoryData();

            //  5 : Execution continues at location of new function
        }
        else
        {
            // Function return stack instruction

            //  1 : Next PC value is pulled from memory and written to PC Reg
            // Next PC value is Stack Address - 1
            RegMemAdd = (char)(RegStack - 1);
            updateMemoryAddress();
            RegJump = RegMemData; // put in Jump register and allow the jump action to handle it.

            //  2 : Previous stack address is pulled from memory and written to Stack Reg
            RegMemAdd = (char)(RegStack - 2);
            updateMemoryAddress();
            RegStack = RegMemData;

            //  3 : Execution continues at location of function return.
        }

    }

    private void write_to_reg(char dest, char value)
    {
        switch ( dest )
        {
            case REG_JUMP:
                RegJump = value;
                break;
            case REG_MEMADD:
                RegMemAdd = value;
                updateMemoryAddress(); // actions taken on update of value (like it would be in an actual CPU)
                break;
            case REG_MEMDATA:
                RegMemData = value;
                writeMemoryData(); // actions taken on update of value (like it would be in an actual CPU)
                break;
            case REG_GP0:
                RegGp[0] = value;
                break;
            case REG_GP1:
                RegGp[1] = value;
                break;
            case REG_GP2:
                RegGp[2] = value;
                break;
            case REG_GP3:
                RegGp[3] = value;
                break;
            case REG_GP4:
                RegGp[4] = value;
                break;
        }

    }

    private char read_from_reg(char source)
    {
        char value = 0;
        switch ( source )
        {
            case REG_JUMP:
                value = RegJump;
                break;
            case REG_MEMADD:
                value = RegMemAdd;
                break;
            case REG_MEMDATA:
                value = RegMemData;
                break;
            case REG_GP0:
                value = RegGp[0];
                break;
            case REG_GP1:
                value = RegGp[1];
                break;
            case REG_GP2:
                value = RegGp[2];
                break;
            case REG_GP3:
                value = RegGp[3];
                break;
            case REG_GP4:
                value = RegGp[4];
                break;
            case REG_INST:
                value = RegInst;
                break;
            case REG_PC:
                value = RegPC;
                break;
            case REG_STACK:
                value = RegStack;
                break;
            case REG_ALU:
                value = RegALU;
                break;
            case REG_FLAGS:
                value = RegFlags;
                RegFlags = 0; // Flags register is 'clear on read'
                break;

        }

        return value;
    }

    private void loadNextInstruction(boolean incPC)
    {
        if ( incPC )
        {
            RegPC++;
        }

        if (  RegPC < 0x2000 )
        {
            // Code is in OS ROM space
            RegInst = mainRom.read_mem(RegPC);
        }
        else if ( RegPC >= 0x4000 & RegPC < 0x8000 )
        {
            // Code is in User ROM space
            RegInst = userRom.read_mem(RegPC);
        }
        else
        {
            // We are off in the weeds, reset to address 0 and set error and reset flags
            RegPC = 0;
            RegFlags |= (FLAG_RESET_BIT | FLAG_ERROR_BIT);
            RegInst = mainRom.read_mem(RegPC);
        }
    }

    @Override
    public String toString() {
        String retStr = "pycpu{" +
                "RegJump = 0x" + Integer.toHexString((int)RegJump) +
                ", RegMemAdd = 0x" + Integer.toHexString((int)RegMemAdd) +
                ", RegMemData = 0x" + Integer.toHexString((int)RegMemData) +
                ", RegInst = 0x" + Integer.toHexString((int)RegInst) +
                ", RegPC = 0x" + Integer.toHexString((int)RegPC) +
                ", RegStack = 0x" + Integer.toHexString((int)RegStack) +
                ", RegALU = 0x" + Integer.toHexString((int)RegALU) +
                ", RegFlags = 0x" + Integer.toHexString((int)RegFlags) +
                ", RegGp = [ 0x" + Integer.toHexString((int)RegGp[0]) +
                ", 0x" + Integer.toHexString((int)RegGp[1]) +
                ", 0x" + Integer.toHexString((int)RegGp[2]) +
                ", 0x" + Integer.toHexString((int)RegGp[3]) +
                ", 0x" + Integer.toHexString((int)RegGp[4]) +
                "]}";
        retStr += "\nCycle count: " + Integer.toString(cycleCount);
        if ( halt() )
        {
          retStr += "\nCPU is halted.";
        }
        return retStr;
    }

    private void updateMemoryAddress()
    {
        if ( RegMemAdd >= ramBlock.getBaseAddress() &
                RegMemAdd < (ramBlock.getBaseAddress() + ramBlock.getSize()) )
        {
            RegMemData = ramBlock.read_mem(RegMemAdd);
        }
        else
        {
            RegFlags |= FLAG_ERROR_BIT;
        }
    }

    private void writeMemoryData()
    {
        if ( RegMemAdd >= ramBlock.getBaseAddress() &
                RegMemAdd < (ramBlock.getBaseAddress() + ramBlock.getSize()) )
        {
            ramBlock.write_mem(RegMemAdd, RegMemData);
        }
        else
        {
            RegFlags |= FLAG_ERROR_BIT;
        }

    }
}
