/*
 * Copyright (C) 2020 MyLibreLab
 * Based on MyOpenLab by Carmelo Salafia www.myopenlab.de
 * Copyright (C) 2004 Carmelo Salafia cswi@gmx.de
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 *
 */

package com.github.mylibrelab.board;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * The ATmega328P of the Arduino Uno and Nano.
 */
final class AvrTarget extends ProgramTarget {

    /**
     * The PWM pins: timer, output compare register, bits of the control register. Timer 0 counts the
     * time.
     */
    private static final Map<String, String[]> PWM_PINS = Map.of("D9", new String[] {"1", "OCR1A", "COM1A1"}, "D10",
            new String[] {"1", "OCR1B", "COM1B1"}, "D11", new String[] {"2", "OCR2A", "COM2A1"}, "D3",
            new String[] {"2", "OCR2B", "COM2B1"});

    private final Set<String> timers = new LinkedHashSet<>();
    private boolean usesAdc;

    @Override
    String getName() {
        return "ATmega328P";
    }

    @Override
    String getModes() {
        return "output, input, pullup, analog and pwm";
    }

    @Override
    String getTemplate() {
        return "program.c.txt";
    }

    @Override
    String read(final Signal signal) throws BoardException {
        Pin pin = new Pin(signal);
        if (ANALOG.equals(signal.getMode())) {
            if (pin.channel < 0) {
                throw error("The pin " + signal.getPin() + " has no analog input.");
            }
            usesAdc = true;
            return "read_adc(" + pin.channel + ")";
        }
        if (PULLUP.equals(signal.getMode())) {
            BoardProgram.line(setup, pin.set("PORT"), signal.getName());
        }
        return "PIN" + pin.port + " & _BV(" + pin.bit + ")";
    }

    @Override
    String write(final Signal signal, final String value) throws BoardException {
        Pin pin = new Pin(signal);
        BoardProgram.line(setup, pin.set("DDR"), signal.getName());
        if (PWM.equals(signal.getMode())) {
            String[] timer = PWM_PINS.get(signal.getPin());
            if (timer == null) {
                throw error("Programs support PWM at D3, D9, D10 and D11, not at " + signal.getPin() + ".");
            }
            timers.add(timer[0]);
            BoardProgram.line(setup, "TCCR" + timer[0] + "A |= _BV(" + timer[2] + ");", "");
            return timer[1] + " = duty(" + value + ");";
        }
        return "if (" + value + ") " + pin.set("PORT") + " else PORT" + pin.port + " &= (uint8_t) ~_BV(" + pin.bit
                + ");";
    }

    @Override
    void finishSetup() {
        for (String timer : timers) {
            setup.append("1".equals(timer) ? "    TCCR1A |= _BV(WGM10); TCCR1B = _BV(CS11) | _BV(CS10);\n"
                    : "    TCCR2A |= _BV(WGM20); TCCR2B = _BV(CS22);\n");
        }
        if (usesAdc) {
            BoardProgram.line(setup, "ADMUX = _BV(REFS0);", "reference: supply voltage");
            BoardProgram.line(setup, "ADCSRA = _BV(ADEN) | _BV(ADPS2) | _BV(ADPS1) | _BV(ADPS0);", "");
        }
    }

    @Override
    String calculate(final String operator, final String a, final String b) {
        return "/".equals(operator) ? "divide(" + a + ", " + b + ")"
                : "limit((int64_t) " + a + " " + operator + " " + b + ")";
    }

    @Override
    Toolchain getToolchain(final Map<String, String> environment) {
        return new AvrToolchain(environment);
    }

    /** The port of an Arduino pin. */
    private static final class Pin {
        final char port;
        final int bit;
        final int channel;

        Pin(final Signal signal) throws BoardException {
            String name = signal.getPin();
            boolean analog = name.matches("A[0-7]");
            int number = analog || name.matches("D(\\d|1[0-3])") ? Integer.parseInt(name.substring(1)) : -1;
            if (number < 0 || signal.getMode().isEmpty()) {
                throw error(
                        "A program for the ATmega328P can't use the signal " + signal.getName() + " at \"" + name + "\""
                                + ". It needs a pin D0 to D13 or A0 to A7 in the list of pins.");
            }
            if (analog && number > 5 && !ANALOG.equals(signal.getMode())) {
                throw error("The pin " + name + " is an analog input only.");
            }
            channel = analog ? number : -1;
            boolean portB = !analog && number >= 8;
            char digital = portB ? 'B' : 'D';
            port = analog ? 'C' : digital;
            bit = portB ? number - 8 : number;
        }

        /** Returns the statement which sets the bit of the pin in a register. */
        String set(final String register) {
            return register + port + " |= _BV(" + bit + ");";
        }
    }
}
