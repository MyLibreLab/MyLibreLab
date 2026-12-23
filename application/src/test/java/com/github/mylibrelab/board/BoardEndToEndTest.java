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
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.opentest4j.TestAbortedException;

import VisualLogic.variables.VSBoolean;
import VisualLogic.variables.VSDouble;

/**
 * Runs the tests of all simulators and some own ones with PyVSM.
 *
 * <p>
 * They are skipped if PyVSM or its simulators aren't installed. Set the environment variable
 * PYVSM_REQUIRED=1 to let them fail instead.
 */
class BoardEndToEndTest extends SimulatorTest {

    @Override
    String plant() {
        return "plant.json";
    }

    @Override
    String simulator() {
        return "PyVSM has ended";
    }

    @Override
    TestAbortedException missing(final String reason) {
        return missing("PYVSM_REQUIRED", reason);
    }

    @Override
    void locate() {
        command();
    }

    private PyVsmLocator.Command command() {
        try {
            return new PyVsmLocator(System.getenv(), List.of(new File("").getAbsoluteFile())).find("");
        } catch (BoardException e) {
            throw missing(e.getMessage());
        }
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

    /** Compiles a program for the PIC18F452 or skips the test if SDCC isn't installed. */
    private File picProgram(final Diagram diagram) throws Exception {
        BoardProgram.Source source = BoardProgram.generate(diagram, "Test");
        assertEquals("PIC18F452", source.target().getName());
        try {
            return source.target().getToolchain(System.getenv()).compile(source.text(),
                    temporary.resolve("program").toFile());
        } catch (BoardException e) {
            throw e.getMessage().contains("Install SDCC") ? missing(e.getMessage()) : e;
        }
    }

    /**
     * The committed program of the example: the LED blinks and stays on while the button is pressed.
     */
    @Test
    void theExampleForThePicRuns() throws Exception {
        ElementRunner board = board("PIC_Blink_and_Button", "simulator", "", "");
        start(board);
        assertEquals(List.of(), blinkProblems(board));
        // The watchdog would reset the controller after 2.3 seconds if its configuration was read wrongly.
        board.send("press", false);
        double time = (Double) board.get(2);
        within(Math.max(0, 2.5 - time), board, () -> false);
        assertTrue(within(0.6, board, () -> board.get("led").equals(false)), "still blinks");
    }

    @Test
    void theCheckOfTheExampleFailsWithAnotherProgram() throws Exception {
        File hex = picProgram(BoardProgramTest.calculations(BoardProgramTest.INTEGERS, 0));
        ElementRunner board = board("PIC_Blink_and_Button", "simulator", hex.getPath(), "");
        start(board);
        assertTrue(blinkProblems(board).contains("the LED blinks"));
    }

    /** Waits in simulated time, because the simulated PIC is much slower than a real one. */
    private static boolean within(final double seconds, final ElementRunner board, final BooleanSupplier condition)
            throws Exception {
        double end = (Double) board.get(2) + seconds;
        boolean[] result = {false};
        ElementRunner.until(START, () -> {
            result[0] = condition.getAsBoolean();
            return result[0] || !board.messages.isEmpty() || (Double) board.get(2) > end;
        }, board);
        assertEquals(List.of(), board.messages);
        assertTrue(result[0] || (Double) board.get(2) > end, () -> "The simulation stopped: " + board.get(1));
        return result[0];
    }

    private static List<String> blinkProblems(final ElementRunner board) throws Exception {
        List<String> problems = new ArrayList<>();
        board.send("press", false);
        for (boolean value : new boolean[] {true, false, true, false}) {
            if (!within(0.4, board, () -> board.get("led").equals(value))) {
                problems.add("the LED blinks");
                break;
            }
        }
        board.send("press", true);
        within(0.1, board, () -> false);
        if (within(0.6, board, () -> board.get("led").equals(false))) {
            problems.add("the LED stays on");
        }
        return problems;
    }

    @ParameterizedTest
    @CsvSource({"true, 0", "true, 1", "false, 0", "false, 1"})
    void thePicCalculatesLikeTheDiagram(final boolean integers, final int mistake) throws Exception {
        String names = integers ? BoardProgramTest.INTEGERS : BoardProgramTest.OTHERS;
        File hex = picProgram(BoardProgramTest.calculations(names, mistake));
        Path project = Files.createDirectory(temporary.resolve("calculations"));
        Files.copy(EXAMPLES.toPath().resolve("PIC_Blink_and_Button/plant.json"), project.resolve("plant.json"));
        List<Signal> pins = BoardDescription.ofPins(names).getSignals();
        Files.writeString(project.resolve("plant.link.json"), pins.stream()
                .map(pin -> "{\"name\": \"" + pin.getName() + "\", \"direction\": \"out\", \"type\": \"bool\", "
                        + "\"source\": {\"pin\": \"" + pin.getPin() + "\"}}")
                .collect(Collectors.joining(",",
                        "{\"format\": \"board-link-profile/1\", \"title\": \"Calculations\", \"board\": \"pic18f452\", "
                                + "\"signals\": [",
                        "]}")));
        ElementRunner board = board(project.toFile(), "simulator", hex.getPath(), "");
        start(board);
        within(0.5, board, () -> false);
        for (Signal pin : pins) {
            assertEquals(mistake == 0, board.get(pin.getName()), pin.getName());
        }
    }

    /** The element for the CHC-102WR as it is used in existing diagrams. */
    @Test
    void theOldBridgeWorksWithTheGenericServer() throws Exception {
        PyVsmLocator.Command command = command();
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
