# StandardFirmata for the simulated Arduino Uno

`StandardFirmata.hex` is the unmodified example *StandardFirmata* of the Firmata library 2.5.9 for the Arduino Uno. `scripts/build_standard_firmata.py` of [PyVSM](https://github.com/Foadsf/pyvsm) builds it from the tagged sources:

| Component | Version | Source |
|---|---|---|
| Firmata library, Copyright (C) Hans-Christoph Steiner, Paul Stoffregen, Shigeru Kobayashi, Jeff Hoefs and others | 2.5.9 | https://github.com/firmata/arduino |
| Arduino core and Wire for AVR, Copyright (c) Arduino LLC, David A. Mellis and others | 1.8.6 | https://github.com/arduino/ArduinoCore-avr |
| Servo library, Copyright (c) Michael Margolis and Arduino LLC | 1.2.1 | https://github.com/arduino-libraries/Servo |

All three are licensed under the GNU Lesser General Public License, version 2.1 or (at your option) any later version. This folder contains the compiled program only; the license text is `LICENSE.txt` of the Firmata library.

Two seconds pass before the firmware answers, because it blinks its version number on D13 first, as on a real board.
