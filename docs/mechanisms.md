# Mechanisms: panels and controllers for machines from FreeCAD

A mechanism drawn in [FreeCAD NX-Style](https://github.com/Foadsf/freecad-nxstyle) gets motors and sensors there and is exported as one file. The element *Board* runs this file. The diagram commands the motors, reads the sensors, and you see the machine move before it exists. Later the same panel controls the real one.

This is a *virtual twin*: the mechanism, its motors and its sensors are simulated. With the program of a microcontroller on a simulated board it is *software in the loop*. It is not hardware in the loop, and nothing here is hard real time. No real machine was used for the tests.

![The lift of this guide in FreeCAD NX-Style](images/mechanism-lift.png)

Three examples are in *English Examples/Mechanisms*, each with its FreeCAD file and steps:

| Example | Shows |
|---|---|
| `Motor_Axis` | DC motor, gearbox, encoder and PID controller. One panel for three controllers: the diagram, a program on a simulated Arduino Uno, and the pins of an Uno. |
| `Motor_Crank` | four-bar linkage with a limit switch, moving to its home position |
| `Robot_Arm` | six servos with sliders, the position of the tool, taught positions |

## What you need

| To | You need |
|---|---|
| run an exported machine | Python 3.9 or newer on the `PATH`. No FreeCAD. The file runs on the kind of system on which it was exported; those of the examples are for 64 bit Windows. |
| make or change one | FreeCAD NX-Style and JModelica, which NX-Style installs with *Install JModelica* |
| run a program on a simulated board with it | PyVSM, see [Boards](boards.md) |

An `*.fmu` file is a program. Open only files from people you trust.

## From a FreeCAD assembly to a control panel in 10 steps

The example is a small lift: a carriage slides on a column, and a motor with a spindle moves it. A script has built this lift with both programs and checked the numbers, so they are those which you should see.

**In FreeCAD NX-Style**

1. **Draw the parts.** A column of 40 x 40 x 300 mm. A carriage of 100 x 100 x 40 mm with a square hole of 42 mm in its middle. Give both a material with *Render > Material > Assign Material*: Steel-Generic. A part without a material has no mass and is refused.
2. **Assemble them.** *Assemblies*: add both parts and ground the column. Raise the carriage by 20 mm, then choose *Slider*, and select the bottom face of the column and the bottom face of the carriage. The joint now measures the height of the carriage. Name it `Slide`, and set its limits to 0 and 250 mm: they become end stops.
3. **Add the motor.** *Application > Motion*, tab *Machine*. Select the joint and choose *DC Motor*. Keep the numbers, choose *Holding Brake* with 0.1 N m for *Without power*, and name it `Motor`. Its spindle moves the carriage by 5 mm per turn.
4. **Add the sensors.** Select the joint and choose *Sensor*: once with the type *Position* and the name `Height`, once with the type *Limit Switch*, 5 mm, *Below*, and the name `Bottom`.
5. **Try it.** *Run Machine*, 6 V, *Drives On*. The carriage rises at 82.56 mm/s and the motor takes 0.406 A. *STOP* holds it. *Close* puts the parts back.
6. **Export it.** *Export Machine*, and save `lift.fmu` in the folder of your MyLibreLab project.

**In MyLibreLab**

7. **Add the machine.** Save the diagram in the project first. Add the element *Board* (Circuit elements > Interface), and double-click it. Leave the connection `simulator`, choose `lift.fmu` as the plant, select *Connect and read signals*, then OK. The element gets the pins `enable`, `Motor.voltage`, `Height.position`, `Bottom.contact` and others.
8. **Build START and STOP.** Two buttons and a *FlipFlop*: STOP resets it, START sets it through an *AND* with the inverted STOP, so STOP wins if both are pressed. The output goes to `enable`. You can copy this part from `Motor_Axis`.
9. **Build the panel.** A spinner from -12 to 12 to `Motor.voltage`, a number display at `Height.position`, lamps at `drives_on` and `Bottom.contact`, a text display at `status`.
10. **Run it.** Set 6 V: nothing moves. START: the carriage rises. STOP, -6 V, START: it goes down at 108.4 mm/s, `Bottom.contact` switches at 5 mm, and the carriage stands on its end stop at 0.

![The panel of the lift](images/mechanism-panel.png)

The numbers can be calculated by hand, which is a good check of every new machine. The carriage has 0.0003294 m³ x 7900 kg/m³ = 2.603 kg and weighs 25.52 N. Lifting it with a spindle of 5 mm per turn takes 25.52 N x 0.005 m / 2π = 0.0203 N m, and with 0.05 N m/A a current of 0.406 A. This current needs 0.812 V in the winding of 2 Ω. The rest of the 6 V is the speed: 5.188 V / 0.05 V s = 103.8 rad/s, times 5 mm / 2π = 82.56 mm/s. Downwards the weight helps: 6.812 V give 108.4 mm/s.

## See the machine move while the diagram runs

Open the FreeCAD file of the machine, start the diagram, and choose *Watch Machine* with the port 19110. If this port was in use, the machine has taken another one, and *Watch Machine* finds nothing or another machine. You can also do it the other way round: *Run Machine* in FreeCAD, and `link://127.0.0.1:19110` as the connection of the element.

## Drives and STOP

- The motors have power only after `enable` has changed from false to true. It must be the same diagram which had it switched off before, so a diagram that always sends true cannot start a machine, and cannot undo the STOP of somebody else.
- They lose their power when `enable` is false, when the diagram stops, hangs or loses its connection for a second, when the simulation fails, and after `reset`. `fault` says why. After that, STOP and START are needed again.
- An input whose value is not a number gets its safe value, for example 0 V. Values beyond the limits of a joint or of the supply are limited.
- The element refuses to connect if a signal has another unit than when it was read, for example after a turning joint was replaced by a sliding one. If only the mechanism has changed, `status` says so. *Connect and read signals* confirms it.

These rules make the twin behave as a safe machine should, so you can test your panel for it. **They are not a safety function for a real machine.** That needs an emergency stop in hardware which works without a computer.

## Elements for controllers

| Element (Circuit elements > Automation) | Use |
|---|---|
| *PID_Limited* | A controller which calculates with the time of the machine. Connect its input `time` to the output `time` of *Board*. The older *PID* uses the clock of the computer and is wrong when the simulation is slower than real time. The output is limited, and the integral part stops at the limit. |
| *Taught_Positions* | Between set points and servos: stores positions, plays them, and moves all axes so that they begin and end together. *Largest speed* limits the targets. The delay of the diagram changes, and a servo that catches up is faster for a moment, up to its own limit. Set that one in FreeCAD if it must never be passed. |

## The program of a microcontroller moves the mechanism

A *wiring file* connects the pins of a simulated board with the motors and sensors:

```json
{"format": "mechanism-wiring/1", "mechanism": "axis.fmu", "board": "plant.json", "firmware": "program/program.hex",
 "wires": [{"from": "board.forward", "to": "Motor.voltage", "scale": 24},
           {"from": "board.reverse", "to": "Motor.voltage", "scale": -24},
           {"from": "Pot.voltage", "to": "board.position"}]}
```

`plant.json` is the circuit of PyVSM, and `board.forward` the signal *forward* of its description. Save the file as `axis.wiring.json` and choose it as the plant of *Board*. Several wires to one input are added. Signals with different units need a `scale`. The element shows both: the signals of the mechanism with their names, and those signals of the board which have no wire as `board.…`. An input which the board drives becomes an output, so you can watch it. `enable` always stays with the panel. The board belongs to the mechanism: another element with `plant.json` itself as the plant starts a second board, which has nothing to do with it.

The mechanism waits for the board in each step. Both have the same time, so a slow computer makes the run longer, but not wrong. Use a second *Board* element with `simulator:firmata` and the same wiring file to let the diagram itself control the pins, as in `Real_Board.vlogic`.

## Go to the real machine

1. Let the panel and the controller work with the wiring file first, so with the pins of the board and not with the signals of the mechanism.
2. Write your program, or StandardFirmata, to the real board.
3. Replace `simulator:firmata` by `firmata://COM5?baud=57600`, or `simulator:uart` by `uart://COM5?baud=38400`, with your port.
4. Remove the element with the wiring file. The real mechanism takes its place, and the values which only a twin knows, such as the true angle, are gone with it.
5. Begin with the motor's supply off, then with a low voltage and a hand at the emergency stop.

A pin of a board cannot supply a motor, so a driver stage is needed between them. Boards with StandardFirmata keep their last output when the connection is lost: the watchdog of the twin does not exist there.

## How fast it is

Measured on a laptop with an Intel Core i7-11850H under Windows while other programs used all of its cores.

| | Axis | Crank | Arm |
|---|---|---|---|
| step of 5 ms, calculated in | 0.25 ms | 0.49 ms | 0.74 ms |
| possible speed | 20 x real time | 10 x | 6.8 x |
| write and read all signals, median (95 %) | 0.7 (1.6) ms | 0.8 (2.5) ms | 1.2 (3.7) ms |
| run with its diagram | 100 % of real time | 100 % | 100 % |

From a click on STOP until the diagram sees that the power is gone it takes 26 to 52 ms (medians of 20 clicks each, with the axis and the arm; the slowest took 204 ms). With a simulated Arduino the time runs at 15 to 40 % of real time, because PyVSM calculates processor and circuit.

The element gives new values to the diagram only when the diagram has worked through the last ones. A diagram that is too slow therefore sees fewer values, but never old ones.

## If something doesn't work

| Message or effect | Reason |
|---|---|
| A mechanism needs Python 3.9 or newer | Install Python 3.9 or newer with the option to add it to the `PATH`. |
| The FMU has no library for this computer | The file was exported on another system. Export it again from the FreeCAD file on this computer. |
| START does nothing, `fault` says *switch it off and on again* | `enable` was true from the beginning. Use the flip-flop of step 8. |
| `fault` says that the controller was silent | The diagram was stopped, or it is too slow. |
| `fault` stays empty, the motor has power, and nothing moves | The torque is too low, or the joint is at its end stop. Compare `Motor.current` with a calculation by hand. |
| the set point is passed again and again | The gains are too high for the reaction time of the diagram. Lower them, or let the program of the board control. |
| the status shows less than 100 % of real time | The computer is busy, or a simulated board is connected. The results stay right for controllers which use `time`. |

The [design document](board-interface-design.md#8-a-mechanism-is-another-partner-of-the-same-element) explains the decisions behind it. The machine file, its motors and sensors are described in the documentation of FreeCAD NX-Style.
