# OS v0.1.1
# Updated with latest assembly language spec, otherwise same functionality.

# Set GP Registers to 0 to start out.
st0 gp0 # Set GP0 to 0
st0 gp1 # Set GP1 to 0
st0 gp2 # Set GP2 to 0
st0 gp3 # Set GP3 to 0
st0 gp4 # Set GP4 to 0

# Set Jump register to beginning of User ROM area
set jmp 0x4000 # Set the Jump register to the start of user ROM space, hex 0x4000
st0 gp0 jmp

hlt # if it reaches here then halt
