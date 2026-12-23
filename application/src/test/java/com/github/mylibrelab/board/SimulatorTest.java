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

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.opentest4j.TestAbortedException;


/**
 * Runs the elements of the library with real firmware in a simulator. All simulators must pass the
 * same
 * tests with the same diagrams, descriptions and firmware.
 *
 * <p>
 * The tests are skipped if the simulator isn't installed.
 */
abstract class SimulatorTest {

    static final File EXAMPLES = new File("../elements/VirtualMachines/English Examples/Boards");
    static final double START = 95;
    static final double REACTION = 20;

    @TempDir
    Path temporary;

    final List<ElementRunner> running = new ArrayList<>();
    private int count;

    /** The name of the schematic in the examples. */
    abstract String plant();

    /** The name of the simulator in the messages. */
    abstract String simulator();

    /** Skips the test if the simulator isn't installed. */
    abstract void locate();

    /** Returns the exception for a missing simulator, or throws an error if it must exist. */
    abstract TestAbortedException missing(String reason);

    /** Returns the exception for a missing simulator, or throws an error if a variable demands it. */
    static TestAbortedException missing(final String variable, final String reason) {
        if ("1".equals(System.getenv(variable))) {
            throw new AssertionError(reason);
        }
        return new TestAbortedException(reason);
    }

    @AfterEach
    void close() {
        running.forEach(ElementRunner::close);
    }

    ElementRunner board(final String example, final String connection, final String firmware, final String pins)
            throws Exception {
        return board(new File(EXAMPLES, example).getAbsoluteFile(), connection, firmware, pins);
    }

    ElementRunner board(final File project, final String connection, final String firmware, final String pins)
            throws Exception {
        locate();
        Path classes = Files.createDirectory(temporary.resolve("classes" + count++));
        ElementRunner board = new ElementRunner("CircuitElements/Interface/Board", "Board", classes,
                new File(project, "Main.vlogic"));
        BoardSettings settings = new BoardSettings();
        settings.connection = connection;
        settings.plant = plant();
        settings.folder = project;
        settings.firmware = firmware;
        if (pins.isEmpty()) {
            try {
                board.set("description", settings.readDescription(text -> {
                }).toText());
            } catch (BoardException e) {
                throw missing(e.getMessage());
            }
        }
        board.set("connection", connection).set("plant", plant()).set("firmware", firmware).set("pins", pins)
                .updatePins();
        return board;
    }

    void start(final ElementRunner... boards) throws Exception {
        for (ElementRunner board : boards) {
            running.add(board);
            board.start();
        }
        boolean connected = ElementRunner.until(START, () -> Arrays.stream(boards)
                .allMatch(board -> board.isConnected() || !board.messages.isEmpty()), boards);
        for (ElementRunner board : boards) {
            assertEquals(List.of(), board.messages);
        }
        assertTrue(connected, "connected");
    }

    /** Returns what doesn't work, so that the same check can be used for a wrong firmware. */
    static List<String> problems(final ElementRunner board, final double seconds) throws Exception {
        List<String> problems = new ArrayList<>();
        board.send("knob", 0.25);
        if (!ElementRunner.until(seconds, () -> Math.abs((Integer) board.get("adc") - 256) <= 3, board)) {
            problems.add("the firmware reads the knob");
        }
        board.send("knob", 0.75);
        if (!ElementRunner.until(seconds, () -> Math.abs((Integer) board.get("adc") - 767) <= 3, board)) {
            problems.add("the firmware reads the turned knob");
        }
        for (boolean value : new boolean[] {true, false}) {
            board.send("button", value);
            if (!ElementRunner.until(seconds,
                    () -> board.get("button").equals(value) && board.get("led").equals(value), board)) {
                problems.add("the button is " + value);
            }
        }
        return problems;
    }

    static List<ProcessHandle> processes() {
        return ProcessHandle.current().descendants().collect(Collectors.toList());
    }

    static boolean isPython(final ProcessHandle process) {
        return process.info().command().orElse("").toLowerCase(java.util.Locale.ROOT).contains("python");
    }

    @Test
    void valuesPassInBothDirectionsAndTheSimulatorEndsWithTheDiagram() throws Exception {
        ElementRunner board = board("UART_Panel", "simulator", "", "");
        // The console of this process is a process, too.
        List<ProcessHandle> before = processes();
        start(board);
        assertEquals(List.of(), problems(board, REACTION));
        board.send("force_led", true);
        assertTrue(ElementRunner.until(REACTION, () -> Boolean.TRUE.equals(board.get("led")), board), "command");
        assertTrue(ElementRunner.until(REACTION, () -> (Integer) board.get("count") > 20, board), "count");
        board.send("reset_count", true);
        assertTrue(ElementRunner.until(REACTION, () -> (Integer) board.get("count") < 20, board), "count reset");
        assertTrue(((String) board.get("line")).startsWith("B="), "text");

        List<ProcessHandle> processes = processes();
        processes.removeAll(before);
        assertFalse(processes.isEmpty());
        board.close();
        BooleanSupplier ended = () -> processes.stream().noneMatch(ProcessHandle::isAlive);
        assertTrue(ElementRunner.until(REACTION, ended), () -> "still running: " + processes.stream()
                .filter(ProcessHandle::isAlive)
                .map(process -> process.pid() + " " + process.info().command().orElse("?")
                        + process.parent().map(parent -> " of " + parent.pid()).orElse(" without parent"))
                .collect(Collectors.joining(", ")));
    }

    @Test
    void theCheckFailsWithAWrongFirmware() throws Exception {
        ElementRunner board = board("UART_Panel", "simulator", "../Blink_and_Button/program/program.hex", "");
        start(board);
        List<String> problems = problems(board, 2);
        assertTrue(problems.contains("the firmware reads the knob"), problems.toString());
        assertTrue(problems.contains("the button is true"), problems.toString());
    }

    @Test
    void anEndedSimulatorIsReported() throws Exception {
        ElementRunner board = board("UART_Panel", "simulator", "", "");
        start(board);
        processes().forEach(ProcessHandle::destroyForcibly);
        assertTrue(ElementRunner.until(REACTION, () -> !board.isConnected() && !board.messages.isEmpty(), board));
        assertTrue(board.messages.get(0).contains(simulator()), board.messages.toString());
        assertTrue(board.getStatus().contains(simulator()), board.getStatus());
    }

    @Test
    void firmataAndTheCircuitShareASimulator() throws Exception {
        ElementRunner board =
                board("Blink_and_Button", "simulator:firmata", "", "led: D13 output; button: D2 pullup");
        ElementRunner circuit = board("Blink_and_Button", "simulator", "", "");
        start(board, circuit);
        for (boolean value : new boolean[] {true, false, true}) {
            board.send("led", value);
            assertTrue(ElementRunner.until(REACTION, () -> circuit.get("led").equals(value), board, circuit),
                    "LED " + value);
            circuit.send("press", value);
            // The button connects the pin to ground.
            assertTrue(ElementRunner.until(REACTION, () -> board.get("button").equals(!value), board, circuit),
                    "button " + value);
        }
    }

    @Test
    void theUartOfTheFirmwareIsReachedWithoutTheSimulatorProtocol() throws Exception {
        ElementRunner board = board("UART_Panel", "simulator:uart", "", "");
        ElementRunner circuit = board("UART_Panel", "simulator", "", "");
        start(board, circuit);
        circuit.send("knob", 0.25);
        assertTrue(ElementRunner.until(REACTION, () -> Math.abs((Integer) board.get("adc") - 256) <= 3, board,
                circuit), "reading");
        board.send("force_led", true);
        assertTrue(ElementRunner.until(REACTION, () -> Boolean.TRUE.equals(circuit.get("led")), board, circuit),
                "command");
    }

    @Test
    void signalsWhichAConnectionDoesNotHaveAreNamed() throws Exception {
        ElementRunner board = board("UART_Panel", "simulator:uart", "", "");
        board.wired = true;
        running.add(board);
        board.start();
        assertTrue(ElementRunner.until(START, () -> !board.messages.isEmpty(), board));
        assertTrue(board.messages.get(0).contains("knob"), board.messages.toString());
    }

    @Test
    void aProgramMadeFromADiagramRuns() throws Exception {
        AvrToolchain toolchain = new AvrToolchain(System.getenv());
        File hex;
        try {
            hex = toolchain.compile(BoardProgram.generate(BoardProgramTest.panel(), "Test").text(),
                    temporary.resolve("program").toFile());
        } catch (BoardException e) {
            throw e.getMessage().contains("PATH") ? missing(e.getMessage()) : e;
        }
        ElementRunner board = board("UART_Panel", "simulator", hex.getAbsolutePath(), "");
        start(board);
        for (double knob : new double[] {0.8, 0.2}) {
            board.send("knob", knob);
            board.send("button", true);
            assertTrue(ElementRunner.until(REACTION, () -> board.get("led").equals(knob > 0.5)
                    && Math.abs((Double) board.get("duty") - knob) < 0.02, board),
                    knob + ": LED " + board.get("led") + ", duty " + board.get("duty"));
        }
        board.send("knob", 0.8);
        assertTrue(ElementRunner.until(REACTION, () -> board.get("led").equals(true), board), "on");
        board.send("button", false);
        assertTrue(ElementRunner.until(REACTION, () -> board.get("led").equals(false), board), "off");
    }
}
