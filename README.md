# processor_test
Processor Definition test app (console)

This is a processor of my own design, it will be implemented in Java and C, eventually I would like to implement this in a Minecraft MOD, and in an FPGA (so eventually there will be a couple more repos for this CPU, but for the  moment this is it).

There is also a Pybox_tools repo, this will have the assembler and compiler for the code.

## Tests

Run `./test.sh` to build the emulator and execute the ROM tests. Each directory under
`tests/` contains an `osrom.dat`, a `usrrom.dat`, and an `expected.txt` file with
the expected final CPU state. ROM files contain little-endian 16-bit instruction
words. Arithmetic cases cover signed and unsigned addition/subtraction, including
overflow and underflow; each case copies the operation flags into a general-purpose
register so they can be checked in the expected state.
