# Panel for a firmware with a serial interface

The board runs its own firmware, `firmware/uno_io.c`. It sends lines such as `B=0,A=512,L=0,N=17` (button, reading of A0, LED, number of lines) and accepts the commands `L1`, `L0` and `R`. The panel shows the values and sends the commands. This is how you develop a panel for a machine before you have it.

## Run it with the simulator

PyVSM and SimulIDE can simulate the board. The elements use PyVSM (`plant.json`). For SimulIDE, double-click both elements and choose `plant.sim1` as the plant. The values below are the same with both.

1. Install PyVSM or SimulIDE 2, see [Boards](https://github.com/MyLibreLab/MyLibreLab/blob/dev/docs/boards.md). Open the project, start `Main.vlogic` and wait for *Connected*.
2. Turn *Knob*. *Reading of A0* follows, 0.25 gives 256.
3. Hold *Press the button*. The firmware switches the LED on and reports the button.
4. *Switch the LED on* and *Reset the count* are commands to the firmware.

The upper element *Board* has the connection `simulator:uart`, so it uses the same bytes as a real board. The lower element *Circuit* has the connection `simulator`; it presses the simulated button and turns the simulated knob.

`plant.link.json` describes the lines (`"uart"`) and binds the signals to them, for example `"source": {"uart": {"key": "A"}}`. For your own firmware change these entries, not the element.

## Use a real Arduino Uno

1. Compile `firmware/uno_io.c` and write it to the board. The comment at its beginning has the command for the compiler.
2. Connect a button from D2 to ground and a potentiometer to A0.
3. Double-click *Board* and replace `simulator:uart` by `uart://COM5?baud=38400` with your port. Delete the lower element.

This was tested with the simulated board only, not with a real one.

## Files

| File | Content |
|---|---|
| `plant.json` | the circuit for PyVSM: Uno, button, potentiometer, LED, filter at D9 |
| `plant.sim1` | the same circuit for SimulIDE |
| `plant.link.json` | the signals and the lines of the firmware |
| `firmware/` | source and HEX file of the firmware |
