# Robot arm: sliders, tool position and taught moves

A six-axis arm with a servo at each joint. Move the axes with sliders, see where the tool is, teach positions and play them.

Install Python 3.9 or newer first; FreeCAD isn't needed to run the example. The mechanism file is for 64 bit Windows. On another system open the `.FCStd` file in [FreeCAD NX-Style](https://github.com/Foadsf/freecad-nxstyle) and export it again, see [Mechanisms](https://github.com/MyLibreLab/MyLibreLab/blob/dev/docs/mechanisms.md).

## Run it

1. Open the project and start `Main.vlogic`. Wait for *Connected* and press *START*.
2. Move the sliders. The target of each axis goes there with 60 degrees per second. With the axes at 30, 25, 35, 10, 40 and 20 degrees the tool is at x = 376.7, y = 236.8, z = 337.1 mm.
3. Press *PLAY*. The arm goes through the six positions stored in the diagram: above a place, down, up, over to another place 90 degrees further, down and up. It pauses half a second at each, then returns to the sliders.
4. *TEACH* adds the present position, *CLEAR* forgets all. Save the diagram to keep them.
5. *STOP* takes the power of all servos, and their brakes hold the arm. It also ends playing.

## How it works

The element *Taught positions* sits between the sliders and the arm. All axes of a move begin and end together, and no target is faster than the property *Largest speed*. The delay between diagram and machine changes by some hundredths of a second, and the servo catches up: 80 degrees per second were measured during 0.2 s, and 125 on an overloaded computer. If a limit must never be passed, set it as the largest speed of the servo in FreeCAD (here 180). *Positions* holds the list as text. The pause lets the servos arrive: while they move they are a few degrees behind their targets.

The joints have the limits of the drawing. A target beyond them is limited to them, whatever the diagram sends.

This is a virtual twin: motor, gearbox, brake, sensors and masses are simulated. Nothing here was tested with a real machine. A real one needs an emergency stop that works without any program.

The servos calculate with a torque limit and with the masses and the gravity of the drawing. The arm doesn't know about obstacles: there is no check for collisions.

The `.fmu` file was made by FreeCAD NX-Style (LGPL-2.1-or-later) with [JModelica](https://github.com/JModelica/JModelica), whose run-time library is in it (GPL-3.0, the libraries in it have licences of their own).
