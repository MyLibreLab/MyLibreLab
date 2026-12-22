# Boards: panels and programs for microcontrollers

The element *Board* (Circuit elements > Interface > Board) connects a diagram to a microcontroller board. The board can be simulated by [PyVSM](https://github.com/Foadsf/pyvsm) or be a real one; the panel and the diagram stay the same and only the connection changes. The [design document](board-interface-design.md) explains the decisions behind it.

There are two ways to use it:

- **Panel (HMI)**: the board runs its own firmware, and the panel shows and changes its values.
- **Programming**: the diagram is the program. *Tethered*, it runs on the computer and the board runs StandardFirmata. *Standalone*, a C program is created from the diagram and runs on the board without the computer.

The project *English Examples/Boards* contains an example for each: `Blink_and_Button`, `Temperature_Control` and `UART_Panel`. Each has a README with steps.

## What you need

| For | You need |
|---|---|
| Simulated boards | PyVSM with Board Link (newer than 0.1.1) and its simulators (ngspice, libsimavr), see its README |
| Standalone programs | `avr-gcc`, `avr-libc` and `avr-objcopy` on the `PATH` |
| Writing a program to a real board | `avrdude` on the `PATH` |

MyLibreLab looks for PyVSM in this order: the property *PyVSM* of the element, the environment variable `PYVSM_HOME` (a folder or a program), a folder `pyvsm` next to MyLibreLab, a program `pyvsm` on the `PATH`. If nothing is found, the message lists what was tried.

## Use a board

1. Save the diagram first, because files are saved relative to it. Add the element *Board* and double-click it.
2. Choose the connection.

   | Connection | Meaning |
   |---|---|
   | `simulator` | start PyVSM with the plant file. The signals are the inputs and outputs of the simulated *circuit*. |
   | `simulator:firmata` | the pins of the simulated board, which runs StandardFirmata |
   | `simulator:uart` | the text lines which the firmware of the simulated board sends |
   | `link://host:port` | a PyVSM server which is already running |
   | `firmata://COM5?baud=57600` | the pins of a real board with StandardFirmata |
   | `uart://COM5?baud=38400` | the text lines of a real board |

3. For a simulator, choose the plant: a schematic (`*.json`) of PyVSM. Its firmware is used unless you choose another one.
4. For Firmata and programs, write one pin per line, for example `led: D13 output`. The modes are `output`, `input`, `pullup`, `analog` and `pwm`. In all other cases select *Connect and read signals*. The description is saved in the diagram, so it can be opened and edited without the board.
5. Select OK. The element has one pin per signal. Signals with wires keep their places when the description changes.

The outputs `connected`, `status` and `time` and the inputs `run` and `reset` are always there. `run` and `reset` control the simulated time and work with `simulator` and `link://` only. Without a wire at `run` the simulator runs.

Two elements with the same plant share one simulator. Use one with `simulator:firmata` or `simulator:uart` for the board and one with `simulator` for the circuit around it, for example to press a simulated button. MyLibreLab starts the simulator with the first element and ends it with the last one. It never stops a PyVSM which it did not start.

## Change to the real board

1. Simulated and real pins must agree: the pins in the element are those of an Arduino Uno.
2. Write StandardFirmata (57600 baud) or your own firmware to the board.
3. Replace `simulator:firmata` by `firmata://COM5?baud=57600`, or `simulator:uart` by `uart://COM5?baud=38400`, with your port and baud rate.
4. Remove the second element with the connection `simulator`. The real circuit takes its place.

Check voltages, currents and what the outputs do when the connection is lost: the outputs of a board with StandardFirmata keep their last value. The diagram cannot switch anything off then. Stopping the diagram normally switches the outputs of a Firmata board off.

## Create a standalone program

*Create program...* in the settings of the board shows the C program of the diagram. *Compile* writes `program/program.c` and `program/program.hex` next to the diagram. To test it, make a second diagram with a *Board* element, the connection `simulator`, the same plant and `program/program.hex` as the firmware; `Standalone_Test.vlogic` in the examples is such a diagram. *Write to a board...* asks for the port and a confirmation. Nothing is selected in advance.

The first version supports the ATmega328P at 16 MHz (Arduino Uno and Nano) and these elements:

| Elements | Remarks |
|---|---|
| Board | exactly one, with the modes `output`, `input`, `pullup`, `analog` and `pwm` (D3, D9, D10, D11) |
| And, Or, Nand, Nor, Xor, Nxor, Not, Boolean constant | without a gate delay |
| Constants, add, subtract, multiply, divide, integer to double, double to integer | `double` has 32 bits on the controller, about 7 digits |
| Comparisons | both inputs of the same type |
| Delay | one tick is 1 ms on the controller. On the computer a tick is one cycle of the virtual machine, which takes 1 ms at best and usually longer. |
| Nodes, labels and other decorations | |

Any other element with pins is an error which names the element. Panels do not exist on the board, so a diagram with a spinner or an indicator needs a constant instead.

The program is a loop: it reads the inputs, evaluates all elements in the order of the data flow and writes the outputs. The diagram on the computer reacts to events instead. Both give the same result for the supported elements except for their timing. A closed loop of wires needs a *Delay*.

## Add a new board

No Java code is needed. The simulator describes the board, and the element creates its pins from the description.

1. Draw the circuit with the controller in PyVSM and save it as `plant.json` in your project. Set the firmware of the controller.
2. If PyVSM does not know the board, write `my-board.json` next to the plant. It gives names to the pins of the controller:

   ```json
   {"format": "board-link-board/1", "id": "my-board", "name": "My board", "mcu": "ATMEGA328P", "clock_hz": 16000000,
    "pins": [{"name": "LAMP", "mcu": "PB5", "modes": ["input", "output"]},
             {"name": "KEY", "mcu": "PD2", "modes": ["input", "output", "pullup"]}]}
   ```

3. Write `plant.link.json` next to the plant. It names the signals and binds them to pins, parts of the circuit, probes or the text lines of the firmware:

   ```json
   {"format": "board-link-profile/1", "title": "Lamp and key", "board": "my-board.json",
    "signals": [
      {"name": "key", "direction": "in", "type": "bool", "sink": {"param": "SW1.closed"}},
      {"name": "lamp", "direction": "out", "type": "bool", "source": {"pin": "LAMP"}}]}
   ```

4. Check both files with `python -m pyvsm plant.json --describe`. It names mistakes.
5. Choose `simulator` and the plant in the element and select *Connect and read signals*.

The [specification of Board Link](https://github.com/Foadsf/pyvsm/blob/main/docs/BOARD_LINK.md) describes all kinds of signals and the protocol for other simulators. The test `aNewBoardNeedsNoCode` follows these steps. PyVSM simulates the ATmega328P, PIC18F452 and PIC16F84A; another controller needs work in PyVSM.

## How fast it is

The numbers were measured on a notebook (Intel Core i7-11850H, Windows 11, PyVSM with libsimavr in WSL) with 30 to 40 % load by other programs. `scripts/measure_link.py` of PyVSM repeats the measurement.

| | Median | 95 % | Maximum |
|---|---|---|---|
| Read all signals of the simulator | 0.4 ms | 0.6 ms | 1.6 ms |
| Write a signal and wait for the next step of the simulation | 29 ms | 40 ms | 44 ms |
| Button to LED through the firmware, seen by a program | 70 ms | 88 ms | 101 ms |
| Button on the panel to LED in the diagram | 84 ms | 110 ms | 118 ms |

With 50 to 60 % load the last line became 114 ms, 158 ms and 252 ms. Use it for panels and slow control loops with up to about 5 changes per second, or 10 on a computer with little load. Nothing here is real time: the simulation ran at 40 to 60 % of real time in these measurements and at 15 to 25 % on a fully loaded computer, and neither Windows nor the virtual machine of MyLibreLab guarantees a reaction time. The element shows the present speed in `status` if it is below real time. Timing with a real board was not measured.

These are the correct names: a simulated board with its firmware is *firmware in the loop*, a tethered diagram with a simulated board is *software in the loop*. It is *hardware in the loop* only with a real board.

## Tests

`BoardEndToEndTest` compiles the elements and runs them with real firmware in PyVSM. The tests are reported as skipped if PyVSM is not installed. Set `PYVSM_REQUIRED=1` to let them fail instead. Gradle does not see changes in PyVSM, therefore use `--rerun`:

```
./gradlew :mylibrelab-application:test --rerun --tests "*.board.*"
```
