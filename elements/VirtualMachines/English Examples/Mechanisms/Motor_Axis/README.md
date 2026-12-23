# Motor axis with a position controller

A DC motor with a gearbox lifts an arm with a weight. In the drawing the yellow gear motor is fixed behind the grey post, its shaft goes through the pivot and turns the blue arm; the dark disc at the arm's end is the load. An encoder sits on the motor's shaft and a potentiometer on the arm.

The same panel works with three controllers: the diagram itself, a program made from a diagram on a simulated Arduino Uno, and the diagram through the pins of an Uno, which is the step to a real board.

Install Python 3.9 or newer first; FreeCAD isn't needed to run the example. The mechanism file is for 64 bit Windows. On another system open the `.FCStd` file in [FreeCAD NX-Style](https://github.com/Foadsf/freecad-nxstyle) and export it again, see [Mechanisms](https://github.com/MyLibreLab/MyLibreLab/blob/dev/docs/mechanisms.md).

## Run it

1. Open the project and start `Main.vlogic`. Wait for *Connected*.
2. Set 45 degrees and press *START*. The arm rises, passes 45 degrees by at most about 2 degrees and stands within 0.5 degrees after 1.5 to 3 seconds. The voltage goes to 0.74 V, which is what holds the weight at this angle.
3. Press *STOP*. The motor loses its power and the brake holds the arm. Change the set point: nothing moves until you press *START* again.

*Watch Machine* in FreeCAD NX-Style shows the arm move while the diagram runs: open `axis.FCStd`, then *Motion > Machine > Watch Machine*, port 19110.

## Three controllers

| Diagram | Controller | 45 degrees give |
|---|---|---|
| `Main.vlogic` | this diagram, with the element *PID controller with clock and limits* and the encoder | 45.0 |
| `Program_Test.vlogic` | the program `program/program.hex` on a simulated Uno, made from `Controller.vlogic` | 43.8, see below |
| `Real_Board.vlogic` | this diagram, through the pins of a simulated Uno with the firmware StandardFirmata | 45.0 |

The last two need [PyVSM](https://github.com/Foadsf/pyvsm) as well. The simulated Uno runs at about 0.15 to 0.4 of real time; the mechanism waits for it, so the result of `Program_Test` doesn't depend on the speed of your computer.

`axis.wiring.json` connects the Uno with the machine: D9 and D10 are the voltage up and down (24 V at full duty), the potentiometer goes to A0 and the set point to A1.

**The error of the program.** It is a proportional controller with 0.0045 duty per step of the converter, which is 0.61 V per degree. Holding the arm at 44 degrees takes 1.044 V x cos(44) = 0.75 V, so 1.2 degrees are left. Open `Controller.vlogic`, change the gain, choose *Create program* in the setup of *Board*, and see the error change.

## Go to a real board

Either write `program/program.hex` to an Uno, or write StandardFirmata to it and use `Real_Board.vlogic`: replace `simulator:firmata` in the element *Board* by `firmata://COM5?baud=57600` with your port, and delete the element *Machine*, which is the simulated mechanism. D9 and D10 are for the inputs of a motor driver, never for the motor itself.

This is a virtual twin: motor, gearbox, brake, sensors and masses are simulated. Nothing here was tested with a real machine. A real one needs an emergency stop that works without any program.

## Files

| File | Content |
|---|---|
| `axis.FCStd` | the mechanism with its motor and sensors, for FreeCAD NX-Style |
| `axis.fmu` | the exported mechanism; `python axis.fmu --describe` lists its signals |
| `axis.wiring.json` | the wires between the Uno and the mechanism |
| `plant.json`, `plant.link.json` | the circuit of the Uno for PyVSM and its signals |
| `program/` | the program made from `Controller.vlogic` |

The `.fmu` file was made by FreeCAD NX-Style (LGPL-2.1-or-later) with [JModelica](https://github.com/JModelica/JModelica), whose run-time library is in it (GPL-3.0, the libraries in it have licences of their own).
