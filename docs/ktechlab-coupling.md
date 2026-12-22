# KTechLab as a simulator for the Board element

Result: **MyLibreLab has no connection to KTechLab.** The current release, KTechLab 0.51.0, cannot be used for it, because a simulated microcontroller hardly runs there. The cause is a small defect, and a tested repair exists. This page gives the evidence, the possible ways and what has to happen first. The other simulators are described in [Boards](boards.md).

Everything here was examined on 22 December 2026 with the package `ktechlab 0.51.0-2build2` and gpsim 0.32.1 of Ubuntu 24.04, and in the source code: tag `v0.51.0` and the development version `bf450ca5` of 21 December 2026.

## What KTechLab is

- The original repository is KDE's, <https://invent.kde.org/sdk/ktechlab>, mirrored at <https://github.com/KDE/ktechlab>. Its README calls `github.com/ktechlab/ktechlab` deprecated.
- The last release is 0.51.0 of March 2023. KDE publishes source archives only. Linux distributions have packages. We found no build for Windows; there it runs in WSL.
- The licence is GPL, version 2 or later, according to the metadata of the project and most source files. 36 files under `src` have no such note in them, and the *About* window names version 2. Check each file before copying code or circuits from it.

## What it offers for a connection

| Subject | Result | Checked in |
|---|---|---|
| Microcontrollers | PIC only, simulated by gpsim, for example PIC16F84 and PIC18F452. No AVR, so no Arduino. | source |
| Pins of a running PIC | digital inputs and outputs work | program |
| Timers, UART and ADC of a PIC | stand still, see [below](#the-defect) | program |
| Speed with a running PIC18F452 | 0.3 to 1.1 % of real time | program |
| Voltage at an analog input of a PIC | not possible. A pin gets only high or low. | source, `piccomponentpin.cpp` |
| Part *Serial Port* | transfers no bytes. Inputs are the modem lines CD, CTS and RI, outputs are DTR and the break state. | source and program |
| Part *Parallel Port* | outputs only. The five status inputs are always high because of a defect. | program |
| Program for a PIC | `.cod`, `.asm`, `.c`, `.microbe`, `.flowcode`. A `.hex` file needs the `.cod` file next to it. | source |
| Start from another program | `ktechlab file.circuit` opens the circuit and simulates it at once. The PIC waits until someone clicks on its *run* button. Saving the pressed button in the file does not help. | program |
| D-Bus | the menu commands, for example *Run Simulation*. No pins, no values, no command to start a PIC. | program |
| Network | nothing | source |
| Without a visible window | works in a virtual display (Xvfb) | program |

**A virtual serial port does not help.** A pseudo terminal, as made by `socat`, has no modem lines: the system answers the requests of KTechLab with `ENOTTY`, and the break state does not arrive at the other end. For programs which send bytes see [Virtual serial ports](boards.md).

## The defect

KTechLab runs each instruction with the function `step_one()` of gpsim. With gpsim 0.32.1 this executes the instruction, but the counter of the cycles stays at 0. Therefore timers, UART and ADC never advance. In addition, KTechLab updates the display of all registers "every 10 000 cycles", which is now after every instruction. This makes it slow.

A repair of a few lines uses the function `step()` instead. We built version 0.51.0 with it and ran the same programs in both, on a computer with 100 % load:

| PIC18F452 | Release 0.51.0 | Repaired |
|---|---|---|
| Speed | 0.6 to 1.1 % of real time | about 200 to 250 % of real time |
| Pulses made with timer 0 in about 5 seconds | 0 | 15 292 |
| UART at 1200 baud | nothing is sent | correct length of every bit |
| Conversions of the ADC | never finish | finish |
| Status inputs of *Parallel Port* (second repair, one character) | always high | correct |

The same program toggles its pin with the timer in gpsim alone, so neither the program nor gpsim is the reason. The development version of KTechLab contains the same lines, and both patches fit it. It was not built or tested, because it needs Qt 6.

After the repair the simulation is faster than real time, not equal to it: KTechLab calculates 50 ms in each step of 20 ms. One second in the program of the PIC takes 0.4 seconds. This is a separate defect and not repaired.

## Possible ways

| Way | What it could transfer | Platform | Effort and maintenance | Result |
|---|---|---|---|---|
| Virtual serial port and the part *Serial Port* | nothing | Linux | small | does not work |
| Kernel module with modem lines, for example `tty0tty` | a few digital signals | Linux, administrator rights | module for each kernel | rejected, not tested |
| A library loaded into KTechLab which imitates serial ports | digital signals. Tried: 200 of 200 changes went through the program of the PIC and back, median 8 ms, maximum 31 ms. | one version of Linux and gpsim | depends on internals of both programs; would also have to repair the defect at run time | rejected |
| Mouse clicks and reading the colours of the window | digital signals | Linux | breaks with every change of the window | rejected |
| Exchange of files only | the program of the PIC | Linux | small | useful after the repair |
| A part for KTechLab which offers signals through the network | digital signals, voltages of the circuit, start of the PIC | every platform of KTechLab | not estimated in detail; must be accepted by KDE | **best way**, after the repair |

The experiment with the loaded library shows that signals can pass in both directions. It does not make the release usable: without timers a program cannot measure time, and one second of a PIC18F452 takes between one and a half and five and a half minutes.

## Recommendation

1. Offer both repairs to KDE. They are small and useful for every user of KTechLab.
2. When a release contains them, contribute a part which speaks the [Board Link](https://github.com/Foadsf/pyvsm/blob/main/docs/BOARD_LINK.md) protocol. The *Board* element already has the connection `link://host:port` for such programs.
3. Until then use PyVSM for PIC microcontrollers. It runs the PIC18F452 and PIC16F84A, also with gpsim. Diagrams can become programs for the PIC18F452, see [Programs for a PIC](boards.md#programs-for-a-pic).

A board in KTechLab would be *firmware in the loop*, like the other simulators, not hardware in the loop.

## Which one for what

| | PyVSM | KTechLab 0.51.0 | Real board |
|---|---|---|---|
| Works with the *Board* element | yes | no | yes |
| Arduino Uno (ATmega328P) | yes | no | yes |
| PIC | PIC18F452, PIC16F84A | many, but without timers, UART and ADC | with its own firmware through UART, not tested |
| Good for | panels and programs before the hardware exists | drawing and trying circuits without a microcontroller | the final test |

[Boards](boards.md#which-simulator) compares PyVSM with SimulIDE.
