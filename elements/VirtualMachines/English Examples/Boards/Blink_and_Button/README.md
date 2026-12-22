# Blink and button

The LED at D13 blinks and stays on while the button at D2 is pressed. The diagram `Main.vlogic` is the program: it runs on the computer and controls the pins of a simulated Arduino Uno with StandardFirmata.

## Run it with the simulator

PyVSM and SimulIDE can simulate the board. The elements use PyVSM (`plant.json`). For SimulIDE, double-click both elements and choose `plant.sim1` as the plant. The values below are the same with both.

1. Install PyVSM or SimulIDE 2, see [Boards](https://github.com/MyLibreLab/MyLibreLab/blob/dev/docs/boards.md). Open the project and start `Main.vlogic`.
2. Wait for *Connected*. This takes 5 to 25 seconds, because the simulator starts and StandardFirmata begins with a pause.
3. The lamp shows the LED of the simulated circuit. Hold *Press the button*: the LED stays on.

The upper element *Board* has the connection `simulator:firmata` and the pins `led: D13 output` and `button: D2 pullup`. The button connects D2 to ground, therefore *Pressed* inverts it. The lower element *Circuit* has the connection `simulator` and shows the same simulation from the side of the circuit.

*Half period* is 250 ticks. A tick is at least 1 ms, so the LED blinks slower on a busy computer.

## Use a real Arduino Uno

Connect a button between D2 and ground. Double-click *Board* and replace `simulator:firmata`. Use `firmata://COM5?baud=57600` with your port. Write StandardFirmata to the board first (Arduino IDE: *File > Examples > Firmata*). Delete the lower element, because the real circuit takes its place. [Boards](https://github.com/MyLibreLab/MyLibreLab/blob/dev/docs/boards.md) has more about this.

## Let the board run without the computer

`Standalone.vlogic` contains the same logic without a panel.

1. Double-click *Board* and select *Create program...*, then *Compile*. This needs `avr-gcc`. The folder `program` already contains the result.
2. Open `Standalone_Test.vlogic` and start it. The compiled program runs in the simulator, and the panel shows the circuit only.
3. With a real Uno: *Write to a board...* asks for the port and replaces the program of the board.

## Files

| File | Content |
|---|---|
| `plant.json` | the circuit for PyVSM: Uno, LED with resistor, button |
| `plant.sim1` | the same circuit for SimulIDE |
| `plant.link.json` | names of its signals |
| `firmware/` | StandardFirmata and its licence |
| `program/` | the program created from `Standalone.vlogic` |
