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

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class BoardProgramTest {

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
            List<Signal> signals = BoardDescription.ofPins(pins).getSignals();
            List<Diagram.Type> types = new ArrayList<>(
                    List.of(Diagram.Type.BOOL, Diagram.Type.OTHER, Diagram.Type.FLOAT));
            signals.stream().filter(signal -> !signal.isInput()).forEach(signal -> types.add(type(signal)));
            types.addAll(List.of(Diagram.Type.BOOL, Diagram.Type.BOOL));
            signals.stream().filter(Signal::isInput).forEach(signal -> types.add(type(signal)));
            Diagram.Node node = new Diagram.Node(diagram.nodes.size(), "Interface/Board", "Board", List.of(), types,
                    signals);
            diagram.nodes.add(node);
            return node;
        }

        private static Diagram.Type type(final Signal signal) {
            return Diagram.Type.valueOf(signal.getType().name());
        }

        void wire(final Diagram.Node source, final int sourcePin, final Diagram.Node target, final int targetPin) {
            diagram.wires.add(new Diagram.Wire(source, sourcePin, target, targetPin));
        }

        /** Adds a constant whose value is known one millisecond after the start. */
        Diagram.Node later(final Object value) {
            String kind = value instanceof Boolean ? "Boolean/const"
                    : value instanceof Integer ? "Numerik/IntConst" : "Numerik/Const";
            Diagram.Node delay = add("CounterTimer/Delay", 2, 1);
            wire(add(kind, 1, value), 0, delay, 1);
            return delay;
        }

        Diagram.Node combine(final String kind, final Diagram.Node first, final Diagram.Node second) {
            Diagram.Node node = add(kind, 3);
            wire(first, 0, node, 1);
            wire(second, 0, node, 2);
            return node;
        }

        Diagram.Node convert(final String name, final Diagram.Node value) {
            Diagram.Node node = add("Numerik/" + name, 2);
            wire(value, 0, node, 1);
            return node;
        }

        Diagram.Node not(final Diagram.Node value) {
            Diagram.Node node = add("Boolean/NOT", 2);
            wire(value, 0, node, 1);
            return node;
        }

        Diagram.Node equal(final Diagram.Node value, final int expected) {
            return combine("Abfragen/isGleich", value, later(expected));
        }

        Diagram.Node all(final Diagram.Node... conditions) {
            Diagram.Node result = conditions[0];
            for (int i = 1; i < conditions.length; i++) {
                result = combine("Boolean/AND2", result, conditions[i]);
            }
            return result;
        }

        /** Checks an operation with rows of two values and the expected result. */
        Diagram.Node integers(final String name, final int[][] rows) {
            return all(Arrays.stream(rows)
                    .map(row -> equal(combine("Numerik/" + name, later(row[0]), later(row[1])), row[2]))
                    .toArray(Diagram.Node[]::new));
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

    /** The names of the calculations and the pins which show that their results are right. */
    static final String INTEGERS =
            "add: RC0 output; subtract: RC1 output; multiply: RC2 output; divide: RC3 output";
    static final String OTHERS = "float: RC4 output; convert: RC5 output; compare: RC6 output; gates: RC7 output";

    /**
     * Calculates on the controller and compares with the results of the diagram on the computer. The
     * values pass a delay, otherwise the compiler would calculate them.
     *
     * @param names what to calculate, INTEGERS or OTHERS.
     * @param mistake is added to one expected result of each kind, 0 for a correct program.
     */
    static Diagram calculations(final String names, final int mistake) throws BoardException {
        Builder b = new Builder();
        Diagram.Node board = b.board(names);
        int pin = BoardElement.FIRST_OUTPUT + BoardElement.FIRST_INPUT;
        if (INTEGERS.equals(names)) {
            integers(b, board, pin, mistake);
        } else {
            others(b, board, pin, mistake);
        }
        return b.diagram;
    }

    private static void integers(final Builder b, final Diagram.Node board, final int first, final int mistake) {
        int max = Integer.MAX_VALUE;
        int min = Integer.MIN_VALUE;
        int pin = first;
        b.wire(b.integers("addierer", new int[][] {{max, 1, max}, {min, -1, min}, {-5, 3, -2 + mistake}}), 0, board,
                pin++);
        b.wire(b.integers("subtrahierer", new int[][] {{min, 1, min}, {0, min, max}, {3, 5, -2 + mistake}}), 0, board,
                pin++);
        b.wire(b.integers("multiplizierer", new int[][] {{100000, 100000, max}, {65536, -32768, min}, {-7, 6, -42},
                {46341, 46340, 2147441940 + mistake}}), 0, board, pin++);
        b.wire(b.integers("dividierer", new int[][] {{7, 0, max}, {-7, 0, min}, {0, 0, 0}, {min, -1, max},
                {-7, 2, -3 + mistake}}), 0, board, pin);
    }

    private static void others(final Builder b, final Diagram.Node board, final int first, final int mistake) {
        int max = Integer.MAX_VALUE;
        int min = Integer.MIN_VALUE;
        int pin = first;
        Diagram.Node third = b.combine("Numerik/dividierer", b.later(1.0), b.later(3.0));
        Diagram.Node sum = b.combine("Numerik/addierer", b.later(0.1), b.later(0.2));
        b.wire(b.all(b.combine("Abfragen/isGroesser", third, b.later(0.33333 + mistake)),
                b.combine("Abfragen/isKleiner", third, b.later(0.33334)),
                b.combine("Abfragen/isGroesser", sum, b.later(0.29999)),
                b.combine("Abfragen/isKleiner", sum, b.later(0.30001))), 0, board, pin++);
        b.wire(b.all(b.equal(b.convert("DBL2INT", b.later(-2.9)), -2 + mistake),
                b.equal(b.convert("DBL2INT", b.later(1e10)), max), b.equal(b.convert("DBL2INT", b.later(-1e10)), min),
                b.equal(b.convert("DBL2INT", b.combine("Numerik/dividierer", b.later(0.0), b.later(0.0))), 0),
                b.combine("Abfragen/isGleich", b.convert("INT2DBL", b.later(-7)), b.later(-7.0))), 0, board, pin++);
        b.wire(b.all(b.combine("Abfragen/isKleiner", b.later(-1), b.later(1 - 9 * mistake)),
                b.combine("Abfragen/isKleinerGleich", b.later(min), b.later(min)),
                b.combine("Abfragen/isGroesserGleich", b.later(max), b.later(min)),
                b.not(b.combine("Abfragen/isGroesser", b.later(5), b.later(5)))), 0, board, pin++);
        Diagram.Node yes = b.later(true);
        Diagram.Node no = b.later(mistake != 0);
        b.wire(b.all(b.combine("Boolean/XOR", yes, no), b.not(b.combine("Boolean/NXOR", yes, no)),
                b.combine("Boolean/NAND", yes, no), b.not(b.combine("Boolean/NOR", yes, no)),
                b.combine("Boolean/OR2", no, yes)), 0, board, pin);
    }

    private static String failure(final Diagram diagram) {
        return assertThrows(BoardException.class, () -> BoardProgram.generate(diagram, "Test")).getMessage();
    }

    @Test
    void programsContainTheDiagram() throws Exception {
        String source = BoardProgram.generate(panel(), "Test */ \\ \u00fc").text();
        assertTrue(source.contains("read_adc(0)"), source);
        assertTrue(source.contains("PORTD |= _BV(2)"), "pullup");
        assertTrue(source.contains("OCR1A = duty("), "pwm");
        assertTrue(source.contains(">= 20UL"), "delay");
        assertTrue(source.startsWith("/* Test * / / ?\n"), source);
        assertTrue(BoardProgram.generate(loop(true).diagram, "Loop").text().contains(">= 250UL"));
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
        assertDoesNotThrow(() -> BoardProgram.generate(decoration.diagram, "Test"));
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
                assertTrue(
                        toolchain.compile(BoardProgram.generate(diagram, "Test").text(), folder.toFile()).length() > 0);
            } catch (BoardException e) {
                assumeTrue(!e.getMessage().contains("PATH"), e.getMessage());
                throw e;
            }
        }
    }

    @Test
    void thePinsChooseTheController() throws Exception {
        BoardProgram.Source uno = BoardProgram.generate(panel(), "Test");
        assertEquals("ATmega328P", uno.target().getName());
        assertTrue(uno.target().getToolchain(Map.of()).canFlash());
        Builder b = new Builder();
        Diagram.Node board = b.board("key: rb0 pullup; door: RC1 input; lamp: RB1 output");
        b.wire(board, BoardElement.FIRST_OUTPUT, board, BoardElement.FIRST_OUTPUT + 2 + BoardElement.FIRST_INPUT);
        BoardProgram.Source pic = BoardProgram.generate(b.diagram, "Test");
        assertEquals("PIC18F452", pic.target().getName());
        for (String expected : new String[] {"INTCON2bits.RBPU = 0;", "= PORTBbits.RB0;", "= PORTCbits.RC1;",
                "TRISBbits.TRISB1 = 0;", "LATBbits.LATB1 = e"}) {
            assertTrue(pic.text().contains(expected), expected + " in " + pic.text());
        }
        assertFalse(pic.text().contains("@"), pic.text());
        Toolchain toolchain = pic.target().getToolchain(Map.of());
        assertFalse(toolchain.canFlash());
        assertTrue(assertThrows(BoardException.class, () -> toolchain.flashCommand(new File("a.hex"), "PORT"))
                .getMessage().contains("programmer"));
    }

    @ParameterizedTest
    @CsvSource({"led: RB1 output; key: D2 input, can't use the signal key at \"D2\"",
            "knob: RA0 analog, mode analog of knob at RA0", "heat: RC2 pwm, mode pwm of heat at RC2",
            "key: RC0 pullup, not at RC0", "key: RB0 pullup; door: RB3 input, Use pullup for RB3",
            "lamp: RA4 output, can only connect to ground", "led: RB1 output; lamp: RA6 output, lamp at \"RA6\"",
            "led: RB1 output; lamp: RE3 output, lamp at \"RE3\""})
    void pinsWhichThePicDoesNotHaveAreNamed(final String pins, final String expected) throws Exception {
        Builder b = new Builder();
        b.board(pins);
        assertTrue(failure(b.diagram).contains(expected), failure(b.diagram));
    }

    @Test
    void unsupportedElementsAreNamedForThePic() throws Exception {
        Builder b = new Builder();
        b.board("led: RB1 output");
        b.add("Numerik/sinus", 2);
        String message = failure(b.diagram);
        assertTrue(message.contains("Numerik/sinus") && message.contains("modes output, input and pullup"), message);
    }

    @Test
    void programsForThePicCompile(@TempDir final Path folder) throws Exception {
        File project = folder.resolve("a folder \u00fc").toFile();
        BoardProgram.Source source = BoardProgram.generate(calculations(OTHERS, 0), "Test");
        try {
            File hex = source.target().getToolchain(System.getenv()).compile(source.text(), project);
            assertTrue(hex.length() > 0);
        } catch (BoardException e) {
            assumeTrue(!e.getMessage().contains("Install SDCC"), e.getMessage());
            throw e;
        }
        List<String> files = new ArrayList<>(List.of(project.list()));
        Collections.sort(files);
        assertEquals(List.of("program.c", "program.hex"), files);
    }

    /**
     * SDCC and gplink say nothing about too many local variables, and such a program overwrites the
     * ports.
     */
    @Test
    void aProgramWhichNeedsTooManyRegistersIsRefused() {
        String map = "  .idata_i    romdata   0x00609e    program   0x00004c\n"
                + "               .registers      udata   0x000000       data   0x0000";
        assertTrue(PicToolchain.fitsIntoRegisters(map + "80\n"));
        assertFalse(PicToolchain.fitsIntoRegisters(map + "81\n"));
        assertTrue(PicToolchain.exceedsMemory("program.asm:21214:Warning[220] Address exceeds maximum range for this "
                + "processor. BADROM_START: 0x008000 <= Bad address: 0x008000 <= BADROM_END: 0xEFFFFF"));
    }

    @Test
    void aDiagramWhichIsTooLargeForThePicIsRefused(@TempDir final Path folder) throws Exception {
        Builder b = new Builder();
        Diagram.Node board = b.board("led: RB1 output");
        Diagram.Node[] values = new Diagram.Node[55];
        for (int i = 0; i < values.length; i++) {
            values[i] = b.combine("Abfragen/isGroesser", b.later(i), b.later(5));
        }
        b.wire(b.all(values), 0, board, BoardElement.FIRST_OUTPUT + BoardElement.FIRST_INPUT);
        BoardProgram.Source source = BoardProgram.generate(b.diagram, "Test");
        Toolchain toolchain = source.target().getToolchain(System.getenv());
        BoardException error =
                assertThrows(BoardException.class, () -> toolchain.compile(source.text(), folder.toFile()));
        assumeTrue(!error.getMessage().contains("Install SDCC"), error.getMessage());
        assertTrue(error.getMessage().contains("too large for the PIC18F452"), error.getMessage());
        assertFalse(folder.resolve("program.hex").toFile().exists());
    }

    @Test
    void recordsAtOddAddressesAreSplit() {
        assertEquals(List.of(":020000040030CA", ":0100010021DD", ":020002000C0EE2", ":010006008079", ":00000001FF"),
                PicToolchain.splitOddRecords(
                        List.of(":020000040030CA", ":03000100210C0EC1", ":010006008079", ":00000001FF")));
    }

    @Test
    void aMissingPicCompilerIsNamed(@TempDir final Path folder) {
        Toolchain toolchain = new PicToolchain(Map.of("PATH", ""), List.of());
        assertTrue(assertThrows(BoardException.class, () -> toolchain.compile("", folder.toFile())).getMessage()
                .contains("sdcc isn't on the PATH. Install SDCC"));
    }

    @Test
    void writingToABoardNeedsAPortChosenByTheUser(@TempDir final Path folder) {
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
