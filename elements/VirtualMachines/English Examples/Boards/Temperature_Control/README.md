# Temperature control

The diagram `Main.vlogic` is a proportional controller. It reads a temperature sensor at A0 (50 mV per degree) and sets the power of a heater with PWM at D9. The room is a circuit in the simulator, so the control loop is closed.

## Run it with the simulator

PyVSM and SimulIDE can simulate the board. The elements use PyVSM (`plant.json`). For SimulIDE, double-click both elements and choose `plant.sim1` as the plant. The values below are the same with both.

1. Install PyVSM or SimulIDE 2, see [Boards](https://github.com/MyLibreLab/MyLibreLab/blob/dev/docs/boards.md). Open the project and start `Main.vlogic`.
2. Wait for *Connected* (5 to 25 seconds). With the set point 35 the temperature goes to about 32.2 degrees. A proportional controller needs a remaining difference; here it is 2.8 degrees.
3. Select *Open the window*. More heat is lost, the heating rises from 0.57 to about 0.83 and the temperature falls to about 30.8 degrees.
4. Close the window and change the set point to 25. The temperature goes to about 23.5 degrees.

The room is a resistor and capacitor network with a time constant of about one second, so that you need not wait. Its voltages stand for temperatures. It is not a model of a real room.

## Use a real Arduino Uno

Connect a sensor with a voltage of 50 mV per degree to A0 (change *Degrees per step* for another one) and a low-voltage heater with a transistor to D9. Never connect mains voltage. Double-click *Board* and replace `simulator:firmata`. Use `firmata://COM5?baud=57600` with your port. Write StandardFirmata to the board first (Arduino IDE: *File > Examples > Firmata*). Delete the lower element, because the real circuit takes its place. [Boards](https://github.com/MyLibreLab/MyLibreLab/blob/dev/docs/boards.md) has more about this.

If the connection is lost, the heater keeps its last power. A real heater needs its own protection against overheating.

## Let the board run without the computer

`Standalone.vlogic` contains the same controller with a constant as the set point.

1. Double-click *Board* and select *Create program...*, then *Compile*. This needs `avr-gcc`. The folder `program` already contains the result.
2. Open `Standalone_Test.vlogic` and start it. The sensor shows about 1.61 V (32.2 degrees), and about 1.54 V (30.8 degrees) with the window open, as with `Main.vlogic`.
3. With a real Uno: *Write to a board...* asks for the port and replaces the program of the board.

## Files

| File | Content |
|---|---|
| `plant.json` | the circuit for PyVSM: Uno, heating, room, window |
| `plant.sim1` | the same circuit for SimulIDE |
| `plant.link.json` | names of its signals |
| `firmware/` | StandardFirmata and its licence |
| `program/` | the program created from `Standalone.vlogic` |
