package com.realityshards;

import com.realityshards.pycpu.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.io.FileWriter;
import java.io.IOException;

public class Main {
    private static boolean LogOutput;
    private static FileWriter LogFile;

    private static void printHelpMessage()
    {     
      System.out.println("Usage: processor_test -osrom path/to/osrom/file.dat -usrrom path/to/usrrom/file.dat [-uromsize 0x1000][-ramsize 0x1000][-logfile path/to/logfile.log][-logoutput][-cycles 0][--help]");
      System.out.println("Runs the PyCPU CPU emulator, using the ROMs specified for the executional code.\n\n");

      System.out.println("-- Examples: --\n");
      System.out.println("processor_test -osrom test1/osrom.dat -usrrom test1/usrrom.dat");
      System.out.println(" - Runs the PyCPU emulator using the roms from the test1 folder, defaults are used for uromsize (0x1000), ramsize (0x1000), and cycles (0)\n");
      System.out.println("processor_test -osrom test2/osrom.dat -usrrom test2/usrrom.dat -uromsize 0x2000 -ramsize 0x2000 -logfile test2/test2.log -logoutput -cycles 15");
      System.out.println(" - Runs the PyCPU emulator using the roms from the test2 folder, sets the user rom size to 0x2000 (8k words), sets ram size to 0x200 (8k words), sets the output of the log to test2/test2.log and turns on logging all output to file, finally sets cycles to 15.\n\n");

      System.out.println("-- Options: --\n");
      System.out.println(" -osrom FILE            Loads the specified binary file as the ROM for the OS portion of the processor. OS portion is read-only, the starting address (0x0000) is the first instruction read on bootup.");
      System.out.println(" -usrrom FILE           Loads the specified binary file as the ROM for the USER portion of the processor, USER portion is read-write, the starting address (0x8000) is the first instruction read on handoff from OS.");
      System.out.println(" -uromsize HEXVALUE     Sets the maximum ROM size for the USER portion, reading and writing will stop and raise an error if they go beyond this limit. Default is max value of 16k (0x4000)");
      System.out.println(" -ramsize HEXVALUE      Sets the maximum RAM size for the processor, memory accesses beyond this limit will raise an error flag. Default is max value of 32k (0x8000)");
      System.out.println(" -logfile FILE          Sets the location for logging output. logging defaults to error or halt conditions.");
      System.out.println(" -logoutput             Sets emulator to send all output to the specified log file, will default to pycpu.log in current directory.");
      System.out.println(" -cycles NUMBER         Sets the number of CPU cycles to run between outputting the value of all registers, default is 0 (only output on program halt)");
      System.out.println(" -h --help              Prints this message.\n\n");
    }

    private static void logMessage(String message)
    {
      if(LogOutput)
      {
        try
        {
          LogFile.write(message);
        }
        catch (IOException e)
        {
          System.out.println("Error occurred when trying to write to log file.");
          e.printStackTrace();
        }
      }
      else
      {
        System.out.println(message);
      }

    }
 
    public Main()
    {
      LogOutput = false;
    }

    public static void main(String[] args) {
        OsROM osROM;
        UserRom usROM;
        RamBlock RAMBlock;

        String OsRomName = "osrom.dat";
        String UserRomName = "userrom.dat";
        String LogFileName = "processor_test.log";
        int RamSize = 0x8000;
        int UserRomSize = 0x4000;
        int Cycles = 0;
        int i = 0;
        boolean RunCpu = true;

        if (args.length == 0)
        {
          printHelpMessage();
          RunCpu = false;
        }
        else
        {

          System.out.println(Arrays.toString(args));
          
          for (i = 0; i < args.length; i++)
          {
            if (args[i].equalsIgnoreCase("-osrom") && ((i + 1) < args.length))
            {
              i++;
              OsRomName = args[i];
            }
            else if (args[i].equalsIgnoreCase("-usrrom") && ((i + 1) < args.length))
            {
              i++;
              UserRomName = args[i];
            }
            else if (args[i].equalsIgnoreCase("-uromsize") && ((i + 1) < args.length))
            {
              i++;
              UserRomSize = Integer.parseInt(args[i]);
            }
            else if (args[i].equalsIgnoreCase("-ramsize") && ((i + 1) < args.length))
            {
              i++;
              RamSize = Integer.parseInt(args[i]);
            }
            else if (args[i].equalsIgnoreCase("-logfile") && ((i + 1) < args.length))
            {
              i++;
              LogFileName = args[i];
            }
            else if (args[i].equalsIgnoreCase("-logoutput"))
            {
              LogOutput = true;
            }
            else if (args[i].equalsIgnoreCase("-cycles") && ((i + 1) < args.length))
            {
              i++;
              Cycles = Integer.parseInt(args[i]);
            }
            else if (args[i].equalsIgnoreCase("-h") || args[i].equalsIgnoreCase("--help"))
            {
              RunCpu = false;
              printHelpMessage();
            }
            else
            {
              RunCpu = false;
              printHelpMessage();
              System.out.println("\n\n Arguments entered:");
              System.out.println(Arrays.toString(args));
            }
          }

//          try
//          {
            osROM = new OsROM(0x0000, OsRomName);
//          }
//          catch (IOException e)
//          {
//            logMessage("Error when opening OSROM file");
//            e.printStackTrace();
//            RunCpu = false;
//          }

//          try
//          {
            usROM = new UserRom(0x4000, UserRomSize, UserRomName);
//          }
//          catch (IOException e)
//          {
//            logMessage("Error when opening USRROM file.");
//            e.printStackTrace();
//            RunCpu = false;
//          }
            
          if (RamSize <= 0x8000)
          {
            RAMBlock = new RamBlock(0x8000, RamSize);
          }
          else
          {
            logMessage("RAM Size exceeds maximum value of 0x8000, entered: " + RamSize);
            logMessage("Initializing to default RAM size (0x8000)");
            RAMBlock = new RamBlock(0x8000, 0x8000);
          }

          if (LogOutput)
          {
            try
            {
              LogFile = new FileWriter(LogFileName);
            
              logMessage("About to instantiate CPU");
            }
            catch (IOException e)
            {
              System.out.println("Error occurred when attempting to open log file.");
              e.printStackTrace();
            }
          }
          else
          {
            logMessage("About to instantiate CPU");
          }

          if(RunCpu)
          {
            PyCPU cpu = new PyCPU(usROM, osROM, RAMBlock, null );

            logMessage("About to initialize CPU");

            cpu.init();

            logMessage(cpu.toString());

            if (Cycles > 0)
            {
              logMessage("CPU is initialized, now running " + Cycles + " cycles");

// TODO: Create a halt state flag that can be checked.
              //while (cpu.halt == false)
              //{
              for(i = 0; i<1000; i++)
              {
                cpu.cycle(Cycles);
            
                logMessage(cpu.toString());
              }
            }
            else
            {
// TODO: Implement halt functionality to allow running until halted then close vs just running 10000 cycles
              cpu.cycle(10000);
            }

            logMessage(cpu.toString());
            System.out.println("CPU Done.");
          }
        }
    }
}
