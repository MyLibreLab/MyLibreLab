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

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AvrProgramTest {

    private static final String PINS = "knob: A0 analog; button: D2 pullup; led: D13 output; heat: D9 pwm";
    private static final int KNOB = 3;
    private static final int BUTTON = 4;
    private static final int LED = 7;
    private static final int HEAT = 8;

    /**
     * Builds diagrams. The pins of elements have no types, like in a loop which the editor can't
     * resolve.
     */
    private static final class Builder {
        final Diagram diagram = new Diagram();

        Diagram.Node add(final String kind, final int pins, final Object... properties) {
            Diagram.Node node = new Diagram.Node(diagram.nodes.size(), kind, kind + " " + diagram.nodes.size(),
                    Arrays.asList(properties), Collections.nCopies(pins, Diagram.Type.OTHER), null);
            diagram.nodes.add(node);
            return node;
        }

        Diagram.Node board(final String pins) throws BoardException {
            Diagram.Type b = Diagram.Type.BOOL;
            Diagram.Type f = Diagram.Type.FLOAT;
            Diagram.Node node = new Diagram.Node(diagram.nodes.size(), "Interface/Board", "Board", List.of(),
                    List.of(b, Diagram.Type.OTHER, f, Diagram.Type.INT, b, b, b, b, f),
                    BoardDescription.ofPins(pins).getSignals());
            diagram.nodes.add(node);
            return node;
        }

        void wire(final Diagram.Node source, final int sourcePin, final Diagram.Node target, final int targetPin) {
            diagram.wires.add(new Diagram.Wire(source, sourcePin, target, targetPin));
        }
    }

    /**
     * The duty is the knob from 0 to 1. The LED is on 20 ms after the button was pressed and the knob
     * turned above one half.
     */
    static Diagram panel() throws BoardException {
        Builder b = new Builder();
        Diagram.Node board = b.board(PINS);
        Diagram.Node reading = b.add("Numerik/INT2DBL", 2);
        Diagram.Node full = b.add("Numerik/Const", 1, 1023.0);
        Diagram.Node part = b.add("Numerik/dividierer", 3);
        Diagram.Node split = b.add("Node", 4);
        Diagram.Node half = b.add("Numerik/Const", 1, 0.5);
        Diagram.Node above = b.add("Abfragen/isGroesser", 3);
        Diagram.Node pressed = b.add("Boolean/NOT", 2);
        Diagram.Node and = b.add("Boolean/AND2", 3, 2, 0);
        Diagram.Node delay = b.add("CounterTimer/Delay", 2, 20);
        b.wire(board, KNOB, reading, 1);
        b.wire(reading, 0, part, 1);
        b.wire(full, 0, part, 2);
        b.wire(part, 0, split, 3);
        b.wire(split, 1, board, HEAT);
        b.wire(split, 2, above, 1);
        b.wire(half, 0, above, 2);
        b.wire(board, BUTTON, pressed, 1);
        b.wire(above, 0, and, 1);
        b.wire(pressed, 0, and, 2);
        b.wire(and, 0, delay, 1);
        b.wire(delay, 0, board, LED);
        return b.diagram;
    }

    /** NOT and Delay in a loop, all pins without types. */
    private static Builder loop(final boolean withDelay) throws BoardException {
        Builder b = new Builder();
        Diagram.Node board = b.board(PINS);
        Diagram.Node not = b.add("Boolean/NOT", 2);
        Diagram.Node split = b.add("Node", 4);
        Diagram.Node back = withDelay ? b.add("CounterTimer/Delay", 2, 250) : b.add("Boolean/NOT", 2);
        b.wire(not, 0, split, 3);
        b.wire(split, 1, board, LED);
        b.wire(split, 2, back, 1);
        b.wire(back, 0, not, 1);
        return b;
    }

    private static String failure(final Diagram diagram) {
        return assertThrows(BoardException.class, () -> AvrProgram.generate(diagram, "Test")).getMessage();
    }

    @Test
    void programsContainTheDiagram() throws Exception {
        String source = AvrProgram.generate(panel(), "Test */ \\ \u00fc");
        assertTrue(source.contains("read_adc(0)"), source);
        assertTrue(source.contains("PORTD |= _BV(2)"), "pullup");
        assertTrue(source.contains("OCR1A = duty("), "pwm");
        assertTrue(source.contains(">= 20UL"), "delay");
        assertTrue(source.startsWith("/* Test * / / ?\n"), source);
        assertTrue(AvrProgram.generate(loop(true).diagram, "Loop").contains(">= 250UL"));
    }

    @Test
    void aLoopNeedsADelay() throws Exception {
        assertTrue(failure(loop(false).diagram).contains("A loop needs a Delay"));
    }

    @Test
    void unsupportedElementsAreNamed() throws Exception {
        Builder b = loop(true);
        b.wire(b.add("Numerik/sinus", 2), 0, b.add("2Numerisch/Tacho", 1), 0);
        String message = failure(b.diagram);
        assertTrue(message.contains("Numerik/sinus") && message.contains("Supported are"), message);
        Builder decoration = loop(true);
        decoration.add("2Dekoratoren/Label", 0);
        assertDoesNotThrow(() -> AvrProgram.generate(decoration.diagram, "Test"));
    }

    @Test
    void exactlyOneBoardIsNeeded() throws Exception {
        assertTrue(failure(new Diagram()).contains("no Board"));
        Builder b = loop(true);
        b.board(PINS);
        assertTrue(failure(b.diagram).contains("several"));
    }

    @ParameterizedTest
    @CsvSource({"led: D5 pwm, D5", "led: D14 output, D14", "led: A7 output, analog input only"})
    void pinsWhichTheControllerDoesNotHaveAreNamed(final String pins, final String expected) throws Exception {
        Builder b = new Builder();
        try {
            b.board(pins);
        } catch (BoardException e) {
            assertTrue(e.getMessage().contains(expected), e.getMessage());
            return;
        }
        assertTrue(failure(b.diagram).contains(expected), failure(b.diagram));
    }

    @Test
    void wrongConnectionsAreErrors() throws Exception {
        Builder computer = new Builder();
        Diagram.Node board = computer.board(PINS);
        computer.wire(board, 0, board, LED);
        assertTrue(failure(computer.diagram).contains("on the computer only"));

        Builder types = new Builder();
        board = types.board(PINS);
        types.wire(board, KNOB, board, LED);
        assertTrue(failure(types.diagram).contains("expects BOOL but gets INT"));

        Builder open = new Builder();
        open.board(PINS);
        open.add("CounterTimer/Delay", 2, 5);
        assertTrue(failure(open.diagram).contains("isn't connected"));

        Builder range = new Builder();
        range.board(PINS);
        range.add("Numerik/Const", 1, 1e300);
        assertTrue(failure(range.diagram).contains("range"));
    }

    @Test
    void programsCompileWithoutWarnings(@TempDir final Path folder) throws Exception {
        AvrToolchain toolchain = new AvrToolchain(System.getenv());
        Builder b = loop(true);
        Diagram.Node one = b.add("Numerik/IntConst", 1, 1);
        for (String kind : new String[] {"addierer", "subtrahierer", "multiplizierer", "dividierer"}) {
            Diagram.Node node = b.add("Numerik/" + kind, 3);
            b.wire(b.add("Numerik/IntConst", 1, -7), 0, node, 1);
            b.wire(b.add("Numerik/DBL2INT", 2), 0, node, 2);
        }
        for (String kind : new String[] {"isGleich", "isGroesser", "isGroesserGleich", "isKleiner",
                "isKleinerGleich"}) {
            Diagram.Node node = b.add("Abfragen/" + kind, 3);
            b.wire(b.add("Numerik/IntConst", 1, 3), 0, node, 1);
            b.wire(b.add("Numerik/IntConst", 1, 4), 0, node, 2);
        }
        for (String kind : new String[] {"AND2", "OR3", "NAND", "NOR", "XOR", "NXOR"}) {
            b.add("Boolean/" + kind, 3);
        }
        b.wire(one, 0, b.add("Numerik/INT2DBL", 2), 1);
        b.wire(b.add("Boolean/const", 1, true), 0, b.add("Boolean/NOT", 2), 1);
        for (Diagram diagram : List.of(panel(), b.diagram)) {
            try {
                assertTrue(toolchain.compile(AvrProgram.generate(diagram, "Test"), folder.toFile()).length() > 0);
            } catch (BoardException e) {
                assumeTrue(!e.getMessage().contains("PATH"), e.getMessage());
                throw e;
            }
        }
    }

    @Test
    void writingToABoardNeedsAPortChosenByTheUser(@TempDir final Path folder) throws Exception {
        AvrToolchain toolchain = new AvrToolchain(Map.of("PATH", ""));
        for (String port : new String[] {null, "", " "}) {
            assertTrue(assertThrows(BoardException.class,
                    () -> toolchain.flashCommand(folder.resolve("program.hex").toFile(), port)).getMessage()
                            .contains("Choose the port"));
        }
        assertTrue(assertThrows(BoardException.class,
                () -> toolchain.flashCommand(folder.resolve("program.hex").toFile(), "COM99")).getMessage()
                        .contains("avrdude"));
    }
}
