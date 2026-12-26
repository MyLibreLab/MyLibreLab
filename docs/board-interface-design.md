# Boards in MyLibreLab: design of the simulator integration

Goal: develop a front panel for a microcontroller board, and control or program that board from a diagram, against the board simulated by [PyVSM](https://github.com/Foadsf/pyvsm) or [SimulIDE](https://simulide.com) first and against the real board later, by changing only the connection.

## Starting point

The first coupling (December 2026) had one bridge element per machine: `PyVSM_HIL` for the CHC-102WR and `PyVSM_CHA102_HIL` for the CHA-102WR. The pins were fixed in Java, the JSON keys (`setup_temp_f`, `out34`, `p30`) in Java and Python, and the firmware's UART telemetry was parsed by Python code written for each machine. Every new board or plant needed code in both projects.

Two technical defects came with it. The bridges called `notifyPin` from their own thread, while the event list of the VM is a plain `ArrayList` which the VM thread changes at the same time. The server advanced the CPU by at least 500 000 cycles (31 ms) per step, even when the circuit advanced by 20 ms, so the two clocks drifted apart.

## Decisions

### 1. One interface: Board Link 1.0

The simulator describes itself, and one element creates its pins from the description. The [specification](https://github.com/Foadsf/pyvsm/blob/main/docs/BOARD_LINK.md) is in the PyVSM repository, together with conformance cases in `pyvsm/link/spec/conformance.json`. MyLibreLab holds a copy of the cases for its tests; a test compares the copy with a PyVSM checkout if there is one.

Board Link is one JSON object per line over TCP on the port of the existing HIL server. Requests with `op` are Board Link, requests with `cmd` are the old protocol, which stays.

| Candidate | Result | Reason |
|---|---|---|
| FMI/FMU co-simulation | vocabulary used, not the binary interface | An FMU is a native library per platform and is loaded into the host process. The simulators run in WSL on Windows and need their own process, and Java has no maintained standard importer. The description follows FMI's `modelDescription.xml`: named variables with direction, type, unit, range and start value. An FMU can later be a wrapper around Board Link. |
| Firmata | used, for the board side | Standard for pins of a real board. It has no names, units, simulated time, reset or signals of the plant around the board. |
| Modbus | rejected | Numbered registers without names, types, units or a description, so the map would again be code or a table per machine. |
| OPC UA | rejected | It describes itself, but needs a large stack on both sides for a connection on one computer. |
| Virtual serial port | replaced by TCP | On Windows it needs a kernel driver (com0com) with administrator rights. The simulated UART is offered as a raw TCP port, as `ser2net` and the `socket://` URLs of pySerial do. |
| Extend the old JSON keys | rejected | Neither a version nor a description, which is the defect itself. |

### 2. Boards, plants and signals are data

A *board* (for example `arduino-uno.json`) names the pins of a board and says what they can do. A *profile* next to the plant lists the signals. A signal is bound to a pin, a component value (switch, potentiometer, source), a voltage probe, or a field in the lines which the firmware sends by UART. Without a profile the signals follow from the schematic: connected pins, switches, potentiometers and probes. The CHC-102WR and CHA-102WR are two such profiles now, and the parsers written for them are gone.

### 3. The connection decides between simulation and hardware

| Connection | Meaning |
|---|---|
| `simulator` | start the simulator of the plant file: PyVSM with Board Link, or SimulIDE (decision 7) |
| `simulator:firmata` | the same simulator, Firmata over the simulated UART |
| `simulator:uart` | the same simulator, the lines of the firmware over the simulated UART |
| `link://host:port` | a running PyVSM |
| `firmata://COM5?baud=57600` | real board with StandardFirmata |
| `uart://COM5?baud=38400` | real board with its own firmware |

The simulated board with `simulator:firmata` runs the unmodified StandardFirmata, so the same bytes are exchanged as with a real Uno. Going to hardware replaces `simulator:firmata` by `firmata://COM5`. Signals which exist in the simulated plant only, such as the position of a simulated switch, are not available on a real board; the element reports them by name. They belong in a second element with the connection `simulator`.

The existing Firmata and RS232 elements stay as they are. They save the position of the port in the list of ports, so simulated ports in that list could let a saved file open another, real port. A separate address field was considered and rejected, because it would change the file format of these elements for something the *Board* element does already. The old Firmata element remains the way to use servos, which the *Board* element does not support.

### 4. Threads

Network and serial traffic run in a worker. The element exchanges values with it in `processClock`, i.e. in the thread of the VM. The worker never touches the event list. The element publishes new values only when the diagram has worked through the last ones, at the latest after 100 ms. Before, a diagram slower than the simulation worked through a growing queue of old values: the reaction took half a second, and a position controller oscillated.

### 5. The simulator is a child process

The element starts PyVSM with free ports, waits for its ready line and stops only this process. PyVSM also ends when its standard input closes, so it does not survive a crash of MyLibreLab. The search order is: property of the element, `PYVSM_HOME`, a `pyvsm` checkout next to MyLibreLab, a `pyvsm` program or portable binary on the `PATH`. If nothing is found, the message lists what was tried.

### 6. Programming

*Tethered*: the diagram runs on the PC, the board runs StandardFirmata. This is how LabVIEW's LINX and Arduino toolkits work as well. The PC is part of every reaction, so it is as fast as the measured round trip and it is not real time.

*Standalone*: C code is generated from the diagram, compiled with `avr-gcc` and run in PyVSM. The element of the board is the same, its pins become port accesses. It supports two controllers, the ATmega328P and the PIC18F452, and a documented set of elements; anything else is an error which names the element. The event driven diagram becomes a loop which evaluates all elements in the order of the data flow, as a PLC does. A closed loop needs a delay element.

Interpreting the diagram on the board was rejected: it needs a runtime for each controller and hides the timing. Generating Arduino sketches was rejected because the Arduino core would become a dependency of every build; the generated C needs only `avr-libc`.

The two controllers share the generator (`BoardProgram`). A `ProgramTarget` knows the pins, the arithmetic and the frame of the program for one controller, and a `Toolchain` its compiler. The names of the pins choose the controller, because `RB1` exists only on a PIC and `D13` only on an Arduino. So no saved diagram needs a new property.

The PIC18F452 was chosen because it is the larger one of the two PICs which PyVSM can simulate: 32 KiB for the program and 1.5 KiB of memory, against 1.75 KiB and 68 bytes of the PIC16F84A. Its compiler is SDCC, because it is free software. XC8 of Microchip is not. The target has these limits:

| Limit | Reason |
|---|---|
| Digital pins only | PyVSM has no analog inputs and no PWM for PICs. A mode which nobody can test is not offered. |
| `pullup` for all inputs at port B or for none, RA4 only as an input | The hardware is like this. A program which ignores it would work in some circuits only. |
| 0/0 is 0 for `double` | The library of SDCC cannot test for *not a number*, and its optimiser removes `v != v`. |
| Sums and products are limited without 64 bit integers | SDCC has no 64 bit integers for PICs. The results are the same as on the Uno. |
| No writing to a real PIC | Each programmer has its own program, and none was available for a test. |

Tests with the simulated PIC found errors of the tools, which the target avoids:

- SDCC 4.5.0 makes wrong code for the C type `bool`, for example for a function which returns `a ? !b : b`. The program uses a byte with the values 0 and 1 instead.
- SDCC keeps local variables in the 128 fast registers of the PIC and does not complain if they need more. The addresses behind them are the ports, so such a program overwrites its own outputs. The values of the diagram are therefore in normal memory, and MyLibreLab reads the map of the linker and refuses a program which needs more than 128.
- SDCC needs more than two minutes for a diagram with about 200 elements. Without one optimisation (`--nogcse`) it needs about 10 seconds.
- gpsim, the PIC simulator of PyVSM, reads the configuration wrongly if its record in the HEX file begins at an odd address, which is what gputils writes. The watchdog then stays on and resets the controller after 2.3 seconds. MyLibreLab splits this record; the content of the file stays the same.

Flashing an Arduino always asks for the port and a confirmation. Nothing is preselected.

### 7. SimulIDE is a second simulator of the same element

A circuit of SimulIDE (`*.sim1`, `*.sim2`) as the plant selects SimulIDE. Panel, diagram, `plant.link.json` and the created program stay the same. The class `SimulatedBoard` is what both simulators have in common: signals, a UART as a stream of bytes, and an end.

These versions were examined, from the sources and the running programs:

| | 1.1.0-SR2 (stable, 12 March 2026) | 2.0.0 R261223 ("unstable", "stable enough to be used daily") |
|---|---|---|
| Licence | GPL-3.0 | AGPL-3.0 |
| Start with a running circuit | no, someone must click on the power button | `simulide -test <folder>` |
| Network in scripted parts | no. The part *Esp01* can send but never receives | TCP client |
| Own parts | in the folder `data` next to the circuit | the same |
| Builds | Windows, Linux | Windows, Linux |

The repository `SimulIDE/SimulIDE` on GitHub is a fork which stopped at 0.4.13 in 2021. The development is in `Arcachofo/SimulIDE-dev`.

| Way to connect | Signals of the circuit | Installation | Maintenance | Result |
|---|---|---|---|---|
| Virtual serial ports and the part *Serial Port* | UART only | a driver with administrator rights on Windows, a helper program on Linux and macOS | none | documented for SimulIDE 1.1 and other programs, not used |
| TCP server in SimulIDE | | | | does not exist |
| Part *Esp01* as a network connection | UART only, one direction | none | none | does not work, see above |
| Scripted part with a TCP client | everything: pins, voltages, PWM, UART, switches, properties of parts | none | one script of about 350 lines | **chosen** |
| Change SimulIDE | everything | a build of our own for each platform | permanent, and AGPL-3.0 | rejected |

The unmodified release is used. MyLibreLab writes a copy of the circuit to a temporary folder and adds the scripted part, tunnels to the measured pins, and links to the operated parts. The circuit of the user is never changed. The script connects to a port on 127.0.0.1 and proves itself with a random token, so another program on the computer cannot take its place.

Consequences:

- *Values are exchanged once per picture* (50 ms), because SimulIDE is written so that a script may use the network only while the simulation waits. PWM is measured in the script from the edges, so its value is exact.
- *The simulated time cannot be stopped or stepped.* `run` is reported as not available. `reset` pulls the reset pin.
- *A push button becomes a switch in the copy*, because SimulIDE cannot hold a push button from outside.
- *SimulIDE survives a crash of MyLibreLab.* There is no option like the end of the standard input of PyVSM. In all other cases MyLibreLab ends the process which it started and deletes the copy.

Two defects of R261223 needed a way around:

- `asCContext::executeJit0` starts the functions `voltChanged`, `runEvent`, `runStep` and `extClock` of a script without clearing their local object variables. A script which uses an array there releases a random address, and SimulIDE crashes. In the bridge these functions only call another function, whose variables are cleared as usual.
- `UartRx::byteReceived` accepts three bytes for a buffer of two, and the third overwrites its counter. The receiver does not work after that. The bridge sends a byte only while the board sends nothing. With `UART_Panel` 546 of 546 commands arrived this way, and 1 of 47 without it. The public repository has already corrected this function.

These earlier decisions were changed:

| Before | Now | Reason |
|---|---|---|
| "PyVSM" is the only simulator, the property of the element is named after it | the property is named *Simulator*. Its place in the saved file is the same. | it chooses a folder of either program |
| Every simulator speaks Board Link | Board Link stays the interface for PyVSM and other servers. SimulIDE has a small protocol of its own between MyLibreLab and the script. | AngelScript in SimulIDE has no JSON, and TCP carries text only |
| The simulator describes itself | with SimulIDE, MyLibreLab reads the circuit file. The rules of `plant.link.json` are the same. | the signals must be known without starting SimulIDE |
| Virtual serial ports are not used | still so, but `uart://` and `firmata://` now accept them on Linux | users of other programs need them |

### 8. A mechanism is another partner of the same element

A machine designed in [FreeCAD NX-Style](https://github.com/Foadsf/freecad-nxstyle) is connected like a board: it describes its signals, and the *Board* element creates its pins from the description. The [guide](mechanisms.md) shows the use.

**Roles**

| Part | Does | Repository |
|---|---|---|
| FreeCAD NX-Style | geometry, masses, joints, drives, sensors; writes the machine file; shows the moving parts | freecad-nxstyle |
| Machine file `*.fmu` | the mechanism as an FMI 2.0 co-simulation FMU, its signals, and the server | made by the user |
| Mechanism server | steps the FMU, speaks Board Link, switches the drives off if something is wrong | freecad-nxstyle, a copy is in every machine file |
| *Board* element | starts the server, creates the pins, panel and controller | MyLibreLab |
| Board Link | the protocol. Two optional additions are proposed below. | PyVSM |

The machine file is an ordinary FMU, and at the same time a program for Python: `python axis.fmu` starts its server. A finished machine therefore needs Python 3.9 or newer, but neither FreeCAD, nor NX-Style, nor JModelica. The price is that a correction in the server reaches a machine only when it is exported again, and that the file works only on the kind of computer (for example Windows, 64 bits) on which it was exported. An FMU is a program, so only machine files from a trusted source should be opened.

| Candidate | Result | Reason |
|---|---|---|
| Board Link and a small server which steps the FMU | **chosen** | the element, its dialog, its threads and its tests exist. The connection to a mechanism and to a board is the same, so one can replace the other. |
| MyLibreLab as FMI master in Java | rejected | The native library would run inside MyLibreLab, and its crash would end the editor with the unsaved diagram. FreeCAD could not show the same run. Java has no maintained standard importer. |
| FMI 3.0 | not yet | Its clocks and arrays are not needed here, and JModelica writes FMI 2.0. |
| OPC UA | rejected as the inner connection | large stack on both sides for a connection on one computer. It is the right choice for a real PLC later, as a separate connection. |
| ROS 2 | rejected | an installation of several gigabytes and a separate world on Windows. URDF, its robot description, is exported by NX-Style. |
| URDF and an external simulator | rejected | URDF has no closed loops, so no four-bar linkage, and no motor model. |

The open standards are at the outer edges: Modelica (`*.mo`), FMU and URDF can be used with other programs.

**Signals and units.** The units are those of the drawing: degrees and mm, N m and N, V and A. The names consist of the label in FreeCAD and the quantity, for example `Motor.voltage` or `Encoder.counts`. A sensor gives what a real one gives: counts, volts, a contact. A diagram remembers the units with its pins. If the unit of a signal differs from the remembered one, the element refuses to connect, because a set point in the wrong unit moves the machine to the wrong place.

**Time.** The server leads. It advances the FMU in steps (5 ms by default), not faster than real time. Inputs are constant during a step. If the computer is too slow, the simulated time falls behind and `status` shows it. With `pause` and `step` a run is repeatable. A mechanism together with a simulated board needs one clock for both, because PyVSM is slower than real time. The *wiring file* describes the wires between them, and the mechanism server then steps both alternately.

**Start and stop.** The element starts the server as a child process, as with PyVSM (decision 5), and shares it between elements with the same file. The machine starts at rest in the position in which it was drawn. `reset` returns to it.

**Safety.** A machine with drives always has the input `enable` and the outputs `drives_on` and `fault`.

- The drives are off after the start. They are switched on when `enable` *changes* from false to true, and both must come from the same client. Otherwise a controller which sends true all the time would undo the emergency stop in FreeCAD's window. An emergency stop is `enable` = false.
- The drives are switched off if a client which has written a value closes its connection, or sends nothing for the time `watchdog_s` (1 s). The element also stops sending if the diagram itself hangs.
- After that they stay off, even if the client connects again and sends `enable` = true as before. Someone must switch off and on again, as an emergency stop of a real machine requires.
- A drive without power coasts, brakes by its short-circuited winding, or is held by a brake, as chosen in FreeCAD. End stops are part of the mechanics. Set points outside of the limits of a joint are limited.
- The server listens at 127.0.0.1 only, unless asked otherwise. Board Link has no authentication.

This makes the twin behave like a safe machine. It is not a safety function for a real one: that needs an emergency stop in hardware.

**Errors.** Mistakes in the model are reported in FreeCAD with the name of the part. If the solver fails, the drives go off, the state is `failed`, and `status` has the reason; `reset` starts again. Each machine file has a fingerprint of its model. The element says so if the machine has changed since its signals were read, and FreeCAD says so if a machine file is older than the assembly.

**Proposed additions to Board Link.** Both are optional keys of the description, so that old clients and servers work as before. They are announced in `capabilities`. The patch for the specification with conformance cases is [board-link-additions.patch](board-link-additions.patch); PyVSM passes its own protocol tests with it, and the server of a mechanism passes the new cases.

| Capability | Addition |
|---|---|
| `safe` | an input may have `safe`, the value which the server sets if the connection to a client which has written is lost. `watchdog_s` is the time after which a silent client counts as lost. |
| `auxiliary` | a list like `signals` of further outputs, which are sent only if `get` names them. A number may have `size` and is then a list. The view in FreeCAD reads the positions of the parts this way, and they do not become pins. |

## What this is not

The firmware is the real binary and the circuit is solved by ngspice or SimulIDE, but the processor is simulated and nothing runs in real time. The correct names are *firmware in the loop* with a simulator and *software in the loop* for a tethered diagram with a simulated board. *Hardware in the loop* applies only when a real board is connected.

With PyVSM, GPIO, ADC and circuit exchange values once per step (10 ms by default). Effects within a step, such as the ripple of a filtered PWM signal, are not simulated; the circuit sees the mean value of the PWM output.

## KTechLab

KTechLab was examined as a further simulator and is not connected: a simulated microcontroller hardly runs in its release 0.51.0. [KTechLab as a simulator](ktechlab-coupling.md) has the evidence, the possible ways and the recommendation.
