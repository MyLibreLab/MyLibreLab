# Boards: panels and programs for microcontrollers

The element *Board* (Circuit elements > Interface > Board) connects a diagram to a microcontroller board. The board can be simulated by [PyVSM](https://github.com/Foadsf/pyvsm) or [SimulIDE](https://simulide.com), or be a real one; the panel and the diagram stay the same and only the connection changes. The same element runs machines from FreeCAD NX-Style with motors and sensors, see [Mechanisms](mechanisms.md). The [design document](board-interface-design.md) explains the decisions behind it.

There are two ways to use it:

- **Panel (HMI)**: the board runs its own firmware, and the panel shows and changes its values.
- **Programming**: the diagram is the program. *Tethered*, it runs on the computer and the board runs StandardFirmata. *Standalone*, a C program is created from the diagram and runs on the board without the computer.

The project *English Examples/Boards* contains an example for each: `Blink_and_Button`, `Temperature_Control`, `UART_Panel`, `PIC_Blink_and_Button` for a program on a PIC and, for SimulIDE only, `Thermostat_LCD`. Each has a README with steps.

## What you need

| For | You need |
|---|---|
| Simulated boards, one of | PyVSM with Board Link (newer than 0.1.1) and its simulators (ngspice, libsimavr), see its README |
| | SimulIDE 2.0.0 (R261223) or newer for Windows or Linux with the sets *Arduino* and *AVR*, see [below](#simulide) |
| Standalone programs for an Arduino Uno or Nano | `avr-gcc`, `avr-libc` and `avr-objcopy` on the `PATH` |
| Standalone programs for a PIC18F452 | [SDCC](https://sdcc.sourceforge.net) with its libraries for PICs, and [gputils](https://gputils.sourceforge.io), see [below](#create-a-standalone-program) |
| Writing a program to a real board | `avrdude` on the `PATH` |

The plant file selects the simulator: `*.json` is a schematic of PyVSM, `*.sim1` and `*.sim2` are circuits of SimulIDE.

MyLibreLab looks for PyVSM in this order: the property *Simulator* of the element, the environment variable `PYVSM_HOME` (a folder or a program), a folder `pyvsm` next to MyLibreLab, a program `pyvsm` on the `PATH`. If nothing is found, the message lists what was tried.

## Use a board

1. Save the diagram first, because files are saved relative to it. Add the element *Board* and double-click it.
2. Choose the connection.

   | Connection | Meaning |
   |---|---|
   | `simulator` | start the simulator with the plant file. The signals are the inputs and outputs of the simulated *circuit*. |
   | `simulator:firmata` | the pins of the simulated board, which runs StandardFirmata |
   | `simulator:uart` | the text lines which the firmware of the simulated board sends |
   | `link://host:port` | a PyVSM server which is already running |
   | `firmata://COM5?baud=57600` | the pins of a real board with StandardFirmata |
   | `uart://COM5?baud=38400` | the text lines of a real board |

3. For a simulator, choose the plant: a schematic (`*.json`) of PyVSM or a circuit (`*.sim1`, `*.sim2`) of SimulIDE. Its firmware is used unless you choose another one.
4. For Firmata and programs, write one pin per line, for example `led: D13 output`. The modes are `output`, `input`, `pullup`, `analog` and `pwm`. In all other cases select *Connect and read signals*. The description is saved in the diagram, so it can be opened and edited without the board.
5. Select OK. The element has one pin per signal. Signals with wires keep their places when the description changes.

The outputs `connected`, `status` and `time` and the inputs `run` and `reset` are always there. `run` and `reset` control the simulated time and work with `simulator` and `link://` only. Without a wire at `run` the simulator runs. With SimulIDE, `reset` presses the reset button of the board and `run` cannot stop the time.

Two elements with the same plant share one simulator. Use one with `simulator:firmata` or `simulator:uart` for the board and one with `simulator` for the circuit around it, for example to press a simulated button. MyLibreLab starts the simulator with the first element and ends it with the last one. It never stops a simulator which it did not start.

## Change to the real board

1. Simulated and real pins must agree: the pins in the element are those of an Arduino Uno.
2. Write StandardFirmata (57600 baud) or your own firmware to the board.
3. Replace `simulator:firmata` by `firmata://COM5?baud=57600`, or `simulator:uart` by `uart://COM5?baud=38400`, with your port and baud rate.
4. Remove the second element with the connection `simulator`. The real circuit takes its place.

Check voltages, currents and what the outputs do when the connection is lost: the outputs of a board with StandardFirmata keep their last value. The diagram cannot switch anything off then. Stopping the diagram normally switches the outputs of a Firmata board off.

## SimulIDE

### Install it

1. Get version 2.0.0 or newer from [simulide.com](https://simulide.com) and unpack it to a folder `SimulIDE` next to MyLibreLab. Nothing in SimulIDE is changed, and no driver is needed. There is no build of version 2 for macOS.
2. Version 2 comes without the Arduino boards. Start it, open the second tab at its left side and install the sets *Arduino* and *AVR*. If SimulIDE 1.1 is installed too, MyLibreLab uses its boards and this step is not necessary.
3. On Linux make the file `simulide` executable.

MyLibreLab looks for SimulIDE in this order: the property *Simulator* of the element, the environment variable `SIMULIDE_HOME` (a folder or a program), folders whose name starts with `SimulIDE` next to MyLibreLab, the `PATH`, the usual places for programs (`C:\tools`, `Program Files`, `/opt`, the home folder). The newest version in a place comes first. If only version 1.1 is found, the message says so, because that version cannot exchange data without a virtual serial port.

SimulIDE asks its web site for a new version a few seconds after each start. Switch this off in its settings if you do not want it.

### Use it

Choose the circuit as the plant, for example `plant.sim1`. MyLibreLab makes a copy of the circuit in a folder for temporary files, adds one part named *MyLibreLab* to it, and starts SimulIDE with the copy. The window shows the running circuit, and you can turn its knobs and press its buttons. Your file is never changed, and changes in the window are lost when the diagram stops. To change the circuit, open your own file with SimulIDE. Version 2 saves it as `plant.sim2`; choose this file as the plant then.

Set the Java property `mylibrelab.simulide.window` to `false` to start SimulIDE without its window, for example for tests.

The signals come from `plant.link.json`, as with PyVSM. Without this file they are derived from the circuit: the connected pins of the board, probes, and each switch, button and potentiometer with a label. A label is the name which you see in SimulIDE.

| In `plant.link.json` | Meaning with SimulIDE |
|---|---|
| `"sink": {"param": "SW1.closed"}` | the switch or button with the label SW1. A button becomes a switch in the copy, so that it stays pressed. |
| `"sink": {"param": "POT1.alpha"}` | the position 0 to 1 of the potentiometer with the label POT1 |
| `"sink": {"param": "SENSOR.Temp"}` | the property *Temp* of the part with the label SENSOR. All properties of a part can be used, see its line in the file of the circuit. |
| `"sink": {"pin": "D2"}` | drive a pin with 0 V or 5 V |
| `"source": {"pin": "A0"}`, `{"pwm": "D9"}`, `{"probe": "TEMP"}` | level or voltage of a pin, its duty cycle, voltage of a probe |
| `"sink": {"uart": ...}`, `"source": {"uart": ...}` | the lines of the firmware at the pins 0 and 1 |

### What to know

- The boards Arduino Uno, Nano and Mega can be used. The Uno and the Mega were tested. With SimulIDE, programs from diagrams run on the Uno and Nano only. A PIC needs PyVSM.
- The firmware must be a HEX file.
- The firmware needs time to read what it receives. Version R261223 of SimulIDE keeps only two received bytes, a real AVR three, and more bytes damage its receiver until the next start. MyLibreLab therefore sends while the board itself sends nothing. A firmware which waits for something else for a long time can still lose bytes.
- The copy is simulated in steps. If `status` shows much less than 100 % of real time, increase *reaStep* in the first line of the circuit file. `UART_Panel` runs at 32 % with 1 µs and at full speed with 10 µs on a busy computer.
- If MyLibreLab is ended by force, for example in the task manager, SimulIDE stays open. Close its window.

### Which simulator?

| | PyVSM | SimulIDE | Real board |
|---|---|---|---|
| Controllers | ATmega328P, PIC18F452, PIC16F84A | in MyLibreLab: Arduino Uno, Nano, Mega. SimulIDE itself has more. | any with StandardFirmata or lines by UART |
| Parts around the board | circuits for ngspice, exact analogue values | displays, keypads, motors, I2C and SPI parts; simpler analogue models | real |
| Window with the running circuit | no | yes | |
| Pause, exact time steps | yes, repeatable | no, it runs with the clock of the computer | no |
| Speed with `UART_Panel` | 34 % of real time | 92 to 100 % of real time | real time |
| Button on the panel to LED, median | 216 ms | 153 ms | not measured |
| Platforms | see its README | Windows, Linux | |
| Use without a screen, for automatic tests | yes | yes, but the start takes longer | no |
| Licence | GPL-3.0 | AGPL-3.0. MyLibreLab starts it as a separate program and contains no part of it. | |

Use PyVSM for repeatable tests and accurate analogue circuits, SimulIDE if you want to see the board and the parts around it, and the real board for everything about timing. A result from a simulator is no proof for the real board: voltages, currents, noise and the timing of the connection differ.

The numbers for both simulators come from the same hour on the same fully loaded notebook, see [How fast it is](#how-fast-it-is).

## Virtual serial ports

The *Board* element does not need them. They connect programs which only know serial ports: the elements *RS232* and *Firmata* of MyLibreLab, SimulIDE 1.1 or a terminal. Two ports are connected with each other, and each program opens one of them.

In SimulIDE, add the part *Serial Port* (*Peripherals*), connect its Tx to pin 0 (RX) and its Rx to pin 1 (TX) of the Arduino, and set *Port Name*, *Baudrate* and *Auto Open*. In the other program choose the second port with the same baud rate. In a *Board* element that is `uart://COM7?baud=38400` or `firmata://COM7?baud=57600`. Start the circuit in SimulIDE first.

| | How to create two connected ports |
|---|---|
| Windows | Install the driver [com0com](https://com0com.sourceforge.net) as administrator. Run `setupc.exe` in its folder and enter `install PortName=COM6 PortName=COM7`. The graphical program does not create names which start with COM. |
| Linux | `socat pty,raw,echo=0,link=/tmp/port-a pty,raw,echo=0,link=/tmp/port-b` in a terminal, as long as the ports are needed. The names are `/tmp/port-a` and `/tmp/port-b`. |
| macOS | the same command, `socat` is in Homebrew and MacPorts |

Without `socat`, this program for Python 3 does the same on Linux and macOS:

```python
import os, select, tty

names, ports = ["/tmp/port-a", "/tmp/port-b"], []
for name in names:
    port, side = os.openpty()
    tty.setraw(side)
    if os.path.islink(name):
        os.unlink(name)
    os.symlink(os.ttyname(side), name)
    ports.append(port)
while True:
    for port in select.select(ports, [], [])[0]:
        os.write(ports[1 - ports.index(port)], os.read(port, 4096))
```

The way with Python was tested on Linux with SimulIDE 2 and a *Board* element. `com0com`, `socat` and macOS were not tested. The older elements *RS232* and *Firmata* offer only the ports which the system lists, and these names are not among them on Linux and macOS. *Serial Port* of SimulIDE does not wait for the firmware, so commands with three or more characters can be lost, see [What to know](#what-to-know).

A port of the computer can look like a board. *Intel Active Management Technology - SOL*, often COM3, belongs to the remote maintenance of the computer. The *Board* element refuses it. The board is the port which appears when you connect it.

## Create a standalone program

*Create program...* in the settings of the board shows the C program of the diagram. *Compile* writes `program/program.c` and `program/program.hex` next to the diagram. To test it, make a second diagram with a *Board* element, the connection `simulator`, the same plant and `program/program.hex` as the firmware; `Standalone_Test.vlogic` in the examples is such a diagram. *Write to a board...* asks for the port and a confirmation. Nothing is selected in advance.

The names of the pins in the element choose the controller:

| | Arduino Uno and Nano | PIC18F452 |
|---|---|---|
| Pins | D0 to D13, A0 to A5, on the Nano also A6 and A7 for `analog` | RA0 to RA5, RB0 to RB7, RC0 to RC7, RD0 to RD7, RE0 to RE2 |
| Modes | `output`, `input`, `pullup`, `analog` and `pwm` (D3, D9, D10, D11) | `output`, `input` and `pullup` |
| Clock | 16 MHz | crystal with 4 MHz |
| Compiler | `avr-gcc` | SDCC and gputils |
| *Write to a board...* | yes, with `avrdude` | no, use the program of your programmer, for example MPLAB IPE |
| Test in a simulator | PyVSM, SimulIDE | PyVSM |

These elements are supported:

| Elements | Remarks |
|---|---|
| Board | exactly one |
| And, Or, Nand, Nor, Xor, Nxor, Not, Boolean constant | without a gate delay |
| Constants, add, subtract, multiply, divide, integer to double, double to integer | `double` has 32 bits on the controller, about 7 digits |
| Comparisons | both inputs of the same type |
| Delay | one tick is 1 ms on the controller. On the computer a tick is one cycle of the virtual machine, which takes 1 ms at best and usually longer. |
| Nodes, labels and other decorations | |

Any other element with pins is an error which names the element. Panels do not exist on the board, so a diagram with a spinner or an indicator needs a constant instead.

The program is a loop: it reads the inputs, evaluates all elements in the order of the data flow and writes the outputs. The diagram on the computer reacts to events instead. Both give the same result for the supported elements except for their timing. A closed loop of wires needs a *Delay*.

### Programs for a PIC

1. Get SDCC with gputils. With MSYS2 these are the packages `mingw-w64-ucrt-x86_64-sdcc` and `mingw-w64-ucrt-x86_64-gputils`; this was tested with SDCC 4.5.0 and gputils 1.5.2. The PIC18F452 needs the files in the folder `non-free` of SDCC, whose licence allows them for PICs only. Some Linux distributions leave this folder out; then use the release from the web site of SDCC. MyLibreLab looks on the `PATH` and in the usual folders of MSYS2 and of the installer of SDCC.
2. Write the pins with the names of the PIC, for example `led: RB1 output`. This list is only for the program: there is no StandardFirmata for PICs, so a diagram with these pins cannot run on the computer. The element says so if you try.
3. Select *Create program...* and *Compile*, and test the result with PyVSM as described above.

What differs from the Uno:

- The pins are digital. PyVSM has neither analog inputs nor PWM for this PIC, so such programs could not be tested. The error names the pin.
- `pullup` works at port B only, and the PIC switches the resistors of all inputs of this port together. Use `pullup` for all inputs at port B or for none.
- RA4 can be an input but not an output, because it can only connect to ground.
- 0 divided by 0 is 0 for `double`. On the computer and on the Uno the result is *not a number*.
- The program sets the configuration of the PIC: crystal, no watchdog, no programming with low voltage.
- The memory is small. A *Delay* of an integer needs 13 bytes of about 1200, and the message says so if a diagram is too large. The largest diagram in the tests has 45 of them.
- Use the `program.hex` which MyLibreLab writes. If you compile `program.c` yourself, PyVSM stops after 2.3 seconds of simulated time, because its simulator misreads the configuration in the file of the linker. A real PIC is not affected.

No program was tested on a real PIC.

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

### PyVSM

The numbers were measured on a notebook (Intel Core i7-11850H, Windows 11, PyVSM with libsimavr in WSL) with 30 to 40 % load by other programs. `scripts/measure_link.py` of PyVSM repeats the measurement.

| | Median | 95 % | Maximum |
|---|---|---|---|
| Read all signals of the simulator | 0.4 ms | 0.6 ms | 1.6 ms |
| Write a signal and wait for the next step of the simulation | 29 ms | 40 ms | 44 ms |
| Button to LED through the firmware, seen by a program | 70 ms | 88 ms | 101 ms |
| Button on the panel to LED in the diagram | 84 ms | 110 ms | 118 ms |

With 50 to 60 % load the last line became 114 ms, 158 ms and 252 ms. Use it for panels and slow control loops with up to about 5 changes per second, or 10 on a computer with little load. Nothing here is real time: the simulation ran at 40 to 60 % of real time in these measurements and at 15 to 25 % on a fully loaded computer, and neither Windows nor the virtual machine of MyLibreLab guarantees a reaction time. The element shows the present speed in `status` if it is below real time. Timing with a real board was not measured.

A PIC is slower: `PIC_Blink_and_Button` ran at 7 to 28 % of real time on the same computer, fully loaded.

### SimulIDE

Measured on the same notebook with SimulIDE 2.0.0 (R261223) for Windows and `UART_Panel` in MyLibreLab. All processors were busy with other programs, so these are bad cases. The speed of the simulation was changed with *reaStep*.

| Speed of the simulation | Button on the panel to LED: median | 95 % | Maximum | New readings shown per second |
|---|---|---|---|---|
| 92 % of real time | 153 ms | 173 ms | 203 ms | 19 |
| 32 % | 116 ms | 143 ms | 159 ms | 16 |
| 9 % | 122 ms | 161 ms | 188 ms | 5 |
| PyVSM at the same time, 34 % | 216 ms | 328 ms | 433 ms | 11 |

SimulIDE exchanges data once per picture, 20 times per second. A reaction takes two to three pictures, whatever the speed is. This is the limit for panels: about 5 to 8 actions and 20 new values per second. The speed matters for everything which the firmware does with its own clock. At 9 % the firmware sends its line, 50 times per second on a real board, only 5 times per second. Starting SimulIDE took 5 to 19 seconds here.

### What it is

These are the correct names: a simulated board with its firmware is *firmware in the loop*, a tethered diagram with a simulated board is *software in the loop*. It is *hardware in the loop* only with a real board.

## Tests

`BoardEndToEndTest` compiles the elements and runs them with real firmware in PyVSM, `SimulideEndToEndTest` does the same with SimulIDE. The tests are reported as skipped if the simulator is not installed. Set `PYVSM_REQUIRED=1` or `SIMULIDE_REQUIRED=1` to let them fail instead. Gradle does not see changes in the simulators, therefore use `--rerun`:

```
./gradlew :mylibrelab-application:test --rerun --tests "*.board.*"
```
