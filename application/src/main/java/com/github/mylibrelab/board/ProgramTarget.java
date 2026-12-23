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

/**
 * What the program of a diagram needs to know about a controller: its pins, its arithmetic and its
 * compiler.
 */
abstract class ProgramTarget {

    static final String ANALOG = "analog";
    static final String PULLUP = "pullup";
    static final String PWM = "pwm";

    /** The statements which prepare the controller. */
    final StringBuilder setup = new StringBuilder();

    /**
     * Returns the controller of a board. The names of the pins tell which one it is.
     */
    static ProgramTarget of(final List<Signal> signals) {
        return signals.stream().anyMatch(signal -> PicTarget.isPin(signal.getPin())) ? new PicTarget(signals)
                : new AvrTarget();
    }

    static BoardException error(final String text) {
        return new BoardException(BoardException.UNSUPPORTED, text);
    }

    /** Returns the name of the controller. */
    abstract String getName();

    /** Returns the supported modes of the pins for messages. */
    abstract String getModes();

    /** Returns the name of the resource with the frame of the program. */
    abstract String getTemplate();

    /**
     * Prepares an input. Returns the expression which reads it, an int32_t for analog inputs or a bool.
     */
    abstract String read(Signal signal) throws BoardException;

    /**
     * Prepares an output. Returns the statement which writes it.
     *
     * @param signal the pin.
     * @param value an expression, a float from 0 to 1 for PWM or a bool.
     */
    abstract String write(Signal signal, String value) throws BoardException;

    /**
     * Declares a value of the diagram. Returns the statement which calculates it.
     *
     * @param globals receives declarations outside of the loop.
     * @param optional true if the value may be unused.
     */
    String declare(final StringBuilder globals, final String type, final String name, final String expression,
            final boolean optional) {
        return (optional ? "UNUSED " : "") + type + " " + name + " = " + expression + ";";
    }

    /**
     * Declares a constant of the diagram.
     *
     * @param globals receives declarations outside of the loop.
     * @param loop receives statements at the beginning of the loop.
     */
    void constant(final StringBuilder globals, final StringBuilder loop, final String type, final String name,
            final String value, final String comment) {
        BoardProgram.line(loop, declare(globals, type, name, value, true), comment);
    }

    /** Is called after all pins are known. */
    void finishSetup() {}

    /**
     * Returns the expression for an operation with 32 bit integers, which are limited like in the
     * diagram.
     */
    abstract String calculate(String operator, String a, String b);

    /** Returns the expression for the division of two numbers of the type float. */
    String quotient(final String a, final String b) {
        return "(float) " + a + " / (float) " + b;
    }

    abstract Toolchain getToolchain(Map<String, String> environment);
}
