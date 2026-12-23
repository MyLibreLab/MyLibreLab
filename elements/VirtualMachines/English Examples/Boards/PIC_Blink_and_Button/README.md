# Blink and button on a PIC

The LED at RB1 blinks and stays on while the button at RB0 is pressed. The diagram `Standalone.vlogic` is the program of a PIC18F452: MyLibreLab makes a C program of it, and the PIC runs it without the computer. It is the same logic as in `Blink_and_Button`, only the names of the pins differ.

## Run it with the simulator

1. Install PyVSM, see [Boards](https://github.com/MyLibreLab/MyLibreLab/blob/dev/docs/boards.md). Open `Standalone_Test.vlogic` and start it. The folder `program` already contains the compiled program.
2. Wait for *Connected*. The lamp shows the LED of the simulated circuit.
3. Hold *Press the button*: the LED stays on.

PyVSM can simulate this PIC, SimulIDE cannot be used for it here.

## Change the program

1. Open `Standalone.vlogic` and change it, for example the value *Half period*. It is 250, and a tick is 1 ms on the PIC.
2. Double-click *Board* and select *Create program...*, then *Compile*. This needs SDCC and gputils, see [Boards](https://github.com/MyLibreLab/MyLibreLab/blob/dev/docs/boards.md).
3. Start `Standalone_Test.vlogic` again.

`Standalone.vlogic` itself cannot be started. There is no StandardFirmata for PICs, so the computer cannot use the pins directly.

## Use a real PIC18F452

The program expects a crystal with 4 MHz at OSC1 and OSC2, and MCLR connected to 5 V with a resistor of 10 kΩ. Connect the LED with a resistor of 330 Ω between RB1 and ground, and the button between RB0 and ground. Write `program/program.hex` with your programmer. MyLibreLab cannot do that. This was not tested with a real PIC.

## Files

| File | Content |
|---|---|
| `Standalone.vlogic` | the diagram which becomes the program |
| `Standalone_Test.vlogic` | the panel for the simulated circuit |
| `plant.json` | the circuit for PyVSM: PIC, LED with resistor, button |
| `plant.link.json` | names of its signals |
| `program/` | the program created from `Standalone.vlogic` |
