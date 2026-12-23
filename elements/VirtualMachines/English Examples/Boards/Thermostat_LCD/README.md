# Thermostat with a sensor and a display

The board runs its own firmware, `firmware/thermostat.c`. It reads a temperature sensor at the I2C bus, writes to a display and switches a heating at D13. The panel shows the values of the firmware and changes its setpoint. PyVSM has neither the sensor nor the display, so this example needs SimulIDE.

## Run it with the simulator

1. Install SimulIDE 2, see [Boards](https://github.com/MyLibreLab/MyLibreLab/blob/dev/docs/boards.md). Open the project, start `Main.vlogic` and wait for *Connected*.
2. The window of SimulIDE shows the display with 18.0 °C, the setpoint 21.0 °C and a star, because the heating is on.
3. Change *Room* to 24.5. The firmware reads it from the sensor, and the heating goes off.
4. Change *Setpoint* to 27. This is a command to the firmware. The heating goes on.

The upper element *Board* has the connection `simulator:uart`, so it uses the same bytes as a real board. The lower element *Circuit* has the connection `simulator`; it sets the temperature of the simulated sensor and reads D13.

Do not change the circuit in the window of SimulIDE: it is a copy which is deleted when the diagram stops. Open `plant.sim1` with SimulIDE to change the circuit.

## Use a real Arduino Uno

1. Compile `firmware/thermostat.c` and write it to the board. The comment at its beginning has the command for the compiler and the pins.
2. Connect a DS1621 to A4 and A5, a display with the controller HD44780 to D2 to D5, D11 and D12, and an LED with a resistor to D13. Never connect mains voltage.
3. Double-click *Board* and replace `simulator:uart` by `uart://COM5?baud=38400` with your port. Delete the lower element.

This was tested with the simulated board only, not with a real one.

## Files

| File | Content |
|---|---|
| `plant.sim1` | the circuit for SimulIDE: Uno, sensor, display, LED |
| `plant.link.json` | the signals and the lines of the firmware |
| `firmware/` | source and HEX file of the firmware |
