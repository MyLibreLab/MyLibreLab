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

import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * The PIC18F452 with a crystal of 4 MHz. Its pins are digital, because the simulators have neither
 * analog inputs nor PWM for it, so such programs could not be tested.
 */
final class PicTarget extends ProgramTarget {

    private static final Pattern PIN = Pattern.compile("R(A[0-5]|[BCD][0-7]|E[0-2])");

    private final List<Signal> signals;
    private boolean pullups;

    PicTarget(final List<Signal> signals) {
        this.signals = signals;
    }

    static boolean isPin(final String name) {
        return PIN.matcher(name).matches();
    }

    @Override
    String getName() {
        return "PIC18F452";
    }

    @Override
    String getModes() {
        return "output, input and pullup";
    }

    @Override
    String getTemplate() {
        return "program-pic18.c.txt";
    }

    private static String pin(final Signal signal) throws BoardException {
        String name = signal.getPin();
        if (!isPin(name) || signal.getMode().isEmpty()) {
            throw error("A program for the PIC18F452 can't use the signal " + signal.getName() + " at \"" + name
                    + "\". It needs a pin RA0 to RA5, RB0 to RB7, RC0 to RC7, RD0 to RD7 or RE0 to RE2 in the list of pins.");
        }
        if (ANALOG.equals(signal.getMode()) || PWM.equals(signal.getMode())) {
            throw error("Programs for the PIC18F452 don't support the mode " + signal.getMode() + " of "
                    + signal.getName() + " at " + name + ". Its pins can be output, input or pullup.");
        }
        return name.substring(1);
    }

    @Override
    String read(final Signal signal) throws BoardException {
        String pin = pin(signal);
        if (PULLUP.equals(signal.getMode())) {
            usePullups(signal);
        }
        return "PORT" + pin.charAt(0) + "bits.R" + pin;
    }

    /** The controller has one switch for all pull-up resistors of port B. */
    private void usePullups(final Signal signal) throws BoardException {
        if (!signal.getPin().startsWith("RB")) {
            throw error("The PIC18F452 has pull-up resistors at RB0 to RB7 only, not at " + signal.getPin() + ".");
        }
        for (Signal other : signals) {
            if (other.getPin().startsWith("RB") && "input".equals(other.getMode())) {
                throw error(
                        "The PIC18F452 switches the pull-up resistors of all inputs at port B together. Use pullup for "
                                + other.getPin() + " as well, or another port for it.");
            }
        }
        if (!pullups) {
            pullups = true;
            BoardProgram.line(setup, "INTCON2bits.RBPU = 0;", "pull-up resistors of port B on");
        }
    }

    @Override
    String write(final Signal signal, final String value) throws BoardException {
        String pin = pin(signal);
        if ("A4".equals(pin)) {
            throw error("The pin RA4 of the PIC18F452 can only connect to ground and not give a voltage. "
                    + "Use another pin as an output.");
        }
        BoardProgram.line(setup, "TRIS" + pin.charAt(0) + "bits.TRIS" + pin + " = 0;", signal.getName());
        return "LAT" + pin.charAt(0) + "bits.LAT" + pin + " = " + value + ";";
    }

    /**
     * Keeps the values in normal memory. SDCC puts local variables into the 128 fast registers of the
     * controller, and a longer program would silently use the addresses behind them, which are the
     * ports.
     */
    @Override
    String declare(final StringBuilder globals, final String type, final String name, final String expression,
            final boolean optional) {
        BoardProgram.line(globals, "static " + type + " " + name + ";", "");
        return name + " = " + expression + ";";
    }

    @Override
    void constant(final StringBuilder globals, final StringBuilder loop, final String type, final String name,
            final String value, final String comment) {
        BoardProgram.line(globals, "#define " + name + " ((" + type + ") " + value + ")", comment);
    }

    @Override
    String calculate(final String operator, final String a, final String b) {
        String function = switch (operator) {
            case "+" -> "add";
            case "-" -> "subtract";
            case "*" -> "multiply";
            default -> "divide";
        };
        return function + "(" + a + ", " + b + ")";
    }

    /** SDCC doesn't know the result "not a number" of 0/0. */
    @Override
    String quotient(final String a, final String b) {
        return "quotient(" + a + ", " + b + ")";
    }

    @Override
    Toolchain getToolchain(final Map<String, String> environment) {
        return new PicToolchain(environment);
    }
}
