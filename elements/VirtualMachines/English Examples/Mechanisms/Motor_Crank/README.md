# Motor crank with a limit switch

A gear motor (yellow, behind the frame) turns the crank of a four-bar linkage, and the rocker swings to and fro. A limit switch closes when the rocker is beyond 150 degrees. *HOME* lets the crank go on until the switch closes and stops it there, as machines do to find a known position.

Install Python 3.9 or newer first; FreeCAD isn't needed to run the example. The mechanism file is for 64 bit Windows. On another system open the `.FCStd` file in [FreeCAD NX-Style](https://github.com/Foadsf/freecad-nxstyle) and export it again, see [Mechanisms](https://github.com/MyLibreLab/MyLibreLab/blob/dev/docs/mechanisms.md).

## Run it

1. Open the project and start `Main.vlogic`. Wait for *Connected*.
2. Press *START*. With 6 V the crank turns at about 280 degrees per second and the lamp *Limit switch* flashes once per turn.
3. Watch *Rocker*: it swings between 93.6 and 153.6 degrees. That follows from the four lengths alone (crank 60, coupler 150, rocker 120, frame 180 mm): crank and coupler are in line at both ends.
4. Press *HOME*. The crank stops with the switch closed and the rocker between 149 and 153.6 degrees.
5. *STOP* takes the power at once. *START* goes on from there.

## How it works

*START* sets a flip-flop, which gives the drives their power. *STOP* resets it, and so does the limit switch while the second flip-flop remembers *HOME*. While one of them is active *START* does nothing, so *STOP* always wins.

## Change it

Open `crank.FCStd` in FreeCAD NX-Style, change a length in the spreadsheet *Lengths*, then *Motion > Machine > Export Machine* over `crank.fmu`. The status of the diagram says that the mechanism has changed since its signals were read; *Read signals* in the setup of the element confirms the new one.

This is a virtual twin: motor, gearbox, brake, sensors and masses are simulated. Nothing here was tested with a real machine. A real one needs an emergency stop that works without any program.

The `.fmu` file was made by FreeCAD NX-Style (LGPL-2.1-or-later) with [JModelica](https://github.com/JModelica/JModelica), whose run-time library is in it (GPL-3.0, the libraries in it have licences of their own).
