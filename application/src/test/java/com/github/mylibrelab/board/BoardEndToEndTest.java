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

import VisualLogic.variables.VSBoolean;
import VisualLogic.variables.VSDouble;

/**
 * Runs the elements of the library with real firmware in PyVSM.
 *
 * <p>
 * The tests are skipped if PyVSM or its simulators aren't installed. Set the environment variable
 * PYVSM_REQUIRED=1 to let them fail instead.
 */
class BoardEndToEndTest {

    private static final boolean REQUIRED = "1".equals(System.getenv("PYVSM_REQUIRED"));
    private static final File EXAMPLES = new File("../elements/VirtualMachines/English Examples/Boards");
    private static final double START = 95;
    private static final double REACTION = 20;

    @TempDir
    Path temporary;

    private final List<ElementRunner> running = new ArrayList<>();
    private int count;

    private static TestAbortedException missing(final String reason) {
        if (REQUIRED) {
            throw new AssertionError(reason);
        }
        return new TestAbortedException(reason);
    }

    private static PyVsmLocator.Command locate() {
        try {
            return new PyVsmLocator(System.getenv(), List.of(new File("").getAbsoluteFile())).find("");
        } catch (BoardException e) {
            throw missing(e.getMessage());
        }
    }

    @AfterEach
    void close() {
        running.forEach(ElementRunner::close);
    }

    private ElementRunner board(final String example, final String connection, final String firmware, final String pins)
            throws Exception {
        return board(new File(EXAMPLES, example).getAbsoluteFile(), connection, firmware, pins);
    }

    private ElementRunner board(final File project, final String connection, final String firmware, final String pins)
            throws Exception {
        locate();
        Path classes = Files.createDirectory(temporary.resolve("classes" + count++));
        ElementRunner board = new ElementRunner("CircuitElements/Interface/Board", "Board", classes,
                new File(project, "Main.vlogic"));
        BoardSettings settings = new BoardSettings();
        settings.connection = connection;
        settings.plant = "plant.json";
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
        board.set("connection", connection).set("plant", "plant.json").set("firmware", firmware).set("pins", pins)
                .updatePins();
        return board;
    }

    private void start(final ElementRunner... boards) throws Exception {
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
    private static List<String> problems(final ElementRunner board, final double seconds) throws Exception {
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

    private static List<ProcessHandle> processes() {
        return ProcessHandle.current().descendants().collect(Collectors.toList());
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
    void runAndResetControlTheSimulatedTime() throws Exception {
        ElementRunner board = board("UART_Panel", "simulator", "", "");
        int run = BoardElement.FIRST_OUTPUT
                + BoardDescription.ofSignals(signals("UART_Panel")).getSignals().stream()
                        .filter(signal -> !signal.isInput()).collect(Collectors.toList()).size();
        board.wire(run, new VSBoolean(true));
        board.wire(run + 1, new VSBoolean(false));
        start(board);
        assertTrue(ElementRunner.until(REACTION, () -> (Double) board.get(2) > 0.5, board), "time passes");
        board.send(run, false);
        ElementRunner.until(1.5, () -> false, board);
        double paused = (Double) board.get(2);
        ElementRunner.until(1, () -> false, board);
        assertEquals(paused, (Double) board.get(2), "paused");
        board.send(run + 1, true);
        assertTrue(ElementRunner.until(REACTION, () -> (Double) board.get(2) < 0.1, board), "reset");
        board.send(run, true);
        assertTrue(ElementRunner.until(REACTION, () -> (Double) board.get(2) > 0.2, board), "runs again");
    }

    private static List<Signal> signals(final String example) throws Exception {
        BoardSettings settings = new BoardSettings();
        settings.plant = "plant.json";
        settings.folder = new File(EXAMPLES, example).getAbsoluteFile();
        return settings.readDescription(text -> {
        }).getSignals();
    }

    @Test
    void anEndedSimulatorIsReported() throws Exception {
        ElementRunner board = board("UART_Panel", "simulator", "", "");
        start(board);
        processes().forEach(ProcessHandle::destroyForcibly);
        assertTrue(ElementRunner.until(REACTION, () -> !board.isConnected() && !board.messages.isEmpty(), board));
        assertTrue(board.messages.get(0).contains("PyVSM has ended"), board.messages.toString());
        assertTrue(board.getStatus().contains("PyVSM has ended"), board.getStatus());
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
            hex = toolchain.compile(AvrProgram.generate(AvrProgramTest.panel(), "Test"),
                    temporary.resolve("program").toFile());
        } catch (BoardException e) {
            assumeTrue(REQUIRED || !e.getMessage().contains("PATH"), e.getMessage());
            throw e;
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

    /** Follows the steps of docs/boards.md. */
    @Test
    void aNewBoardNeedsNoCode() throws Exception {
        locate();
        Path project = Files.createDirectory(temporary.resolve("project"));
        Files.copy(EXAMPLES.toPath().resolve("Blink_and_Button/plant.json"), project.resolve("plant.json"));
        Files.writeString(project.resolve("my-board.json"),
                "{\"format\": \"board-link-board/1\", \"id\": \"my-board\", \"name\": \"My board\","
                        + "\"mcu\": \"ATMEGA328P\", \"clock_hz\": 16000000, \"pins\": ["
                        + "{\"name\": \"LAMP\", \"mcu\": \"PB5\", \"modes\": [\"input\", \"output\"]},"
                        + "{\"name\": \"KEY\", \"mcu\": \"PD2\", \"modes\": [\"input\", \"output\", \"pullup\"]}]}");
        Files.writeString(project.resolve("plant.link.json"),
                "{\"format\": \"board-link-profile/1\", \"title\": \"Lamp and key\", \"board\": \"my-board.json\","
                        + "\"signals\": [{\"name\": \"key\", \"direction\": \"in\", \"type\": \"bool\","
                        + "\"sink\": {\"param\": \"SW1.closed\"}},"
                        + "{\"name\": \"lamp\", \"direction\": \"out\", \"type\": \"bool\", \"source\": {\"pin\": \"LAMP\"}}]}");
        File program = new File(EXAMPLES, "Blink_and_Button/program/program.hex").getAbsoluteFile();
        ElementRunner board = board(project.toFile(), "simulator", program.getPath(), "");
        start(board);
        board.send("key", false);
        for (boolean value : new boolean[] {true, false, true}) {
            assertTrue(ElementRunner.until(REACTION, () -> board.get("lamp").equals(value), board), "blinks");
        }
        board.send("key", true);
        ElementRunner.until(1, () -> false, board);
        assertFalse(ElementRunner.until(2, () -> board.get("lamp").equals(false), board), "stays on");
    }

    /** The element for the CHC-102WR as it is used in existing diagrams. */
    @Test
    void theOldBridgeWorksWithTheGenericServer() throws Exception {
        PyVsmLocator.Command command = locate();
        File plant = new File(command.directory == null ? new File("") : command.directory,
                "pyvsm/mcu/examples/ATMEGA328P/chc102_hmi/chc102_hmi_plant.json");
        assumeTrue(plant.isFile(), "The example " + plant.getName() + " isn't in this installation of PyVSM.");
        Simulator simulator;
        try {
            simulator = Simulator.open(new Simulator.Settings(plant, null, ""), text -> {
            });
        } catch (BoardException e) {
            throw missing(e.getMessage());
        }
        try (simulator) {
            ElementRunner bridge = new ElementRunner("CircuitElements/Interface/PyVSM_HIL", "PyVSMHil",
                    Files.createDirectory(temporary.resolve("old")), plant);
            bridge.set("port", simulator.getPort());
            bridge.wire(8, new VSBoolean(false));
            bridge.wire(15, new VSDouble(78));
            running.add(bridge);
            bridge.start();
            assertTrue(ElementRunner.until(REACTION, () -> Boolean.TRUE.equals(bridge.get(3)), bridge), "connected");
            double before = (Double) bridge.get(0);
            bridge.send(8, true);
            assertTrue(ElementRunner.until(REACTION, () -> (Double) bridge.get(0) > before + 2, bridge), "heats");
            assertTrue(((String) bridge.get(2)).startsWith("Running"), (String) bridge.get(2));
        }
    }
}
