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

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.BooleanSupplier;

import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.api.io.TempDir;
import org.opentest4j.TestAbortedException;

/**
 * Runs the <i>Board</i> element with the mechanisms of the examples, which were exported by
 * FreeCAD NX-Style. The programs in these files are for 64 bit Windows.
 *
 * <p>
 * The tests are skipped on other systems and without Python, those with a board also without
 * PyVSM. Set the environment variable MECHANISM_REQUIRED=1 to let them fail instead.
 */
class MechanismEndToEndTest {

    private static final File EXAMPLES = new File("../elements/VirtualMachines/English Examples/Mechanisms");
    private static final double START = 60;
    /**
     * The voltage at which gravity and motor are in balance, calculated by hand from the masses in
     * FreeCAD.
     */
    private static final double LEVEL_VOLTAGE = 1.0444;

    @TempDir
    Path temporary;

    private final List<ElementRunner> running = new ArrayList<>();
    private int count;

    @AfterEach
    void close() {
        running.forEach(ElementRunner::close);
    }

    private static TestAbortedException missing(final String reason) {
        return SimulatorTest.missing("MECHANISM_REQUIRED", reason);
    }

    private static BoardSettings settings(final File project, final String plant) {
        BoardSettings settings = new BoardSettings();
        settings.connection = "simulator";
        settings.plant = plant;
        settings.folder = project;
        return settings;
    }

    private static BoardDescription describe(final BoardSettings settings) throws Exception {
        if (!System.getProperty("os.name").startsWith("Windows")) {
            throw missing("The mechanisms of the examples are for Windows.");
        }
        if (PyVsmLocator.pythonOnPath(System.getenv()) == null) {
            throw missing("There is no Python.");
        }
        try {
            return settings.readDescription(text -> {
            });
        } catch (BoardException e) {
            throw e.getMessage().contains("PyVSM was not found") || e.getMessage().contains("No module named")
                    ? missing(e.getMessage())
                    : e;
        }
    }

    private static File example(final String name) {
        return new File(EXAMPLES, name).getAbsoluteFile();
    }

    private ElementRunner element(final File project, final String plant, final String connection,
            final String description) throws Exception {
        ElementRunner board = new ElementRunner("CircuitElements/Interface/Board", "Board",
                Files.createDirectory(temporary.resolve("classes" + count++)), new File(project, "Main.vlogic"));
        board.set("description", description).set("connection", connection).set("plant", plant).updatePins();
        running.add(board);
        return board;
    }

    private ElementRunner start(final ElementRunner board) throws Exception {
        board.start();
        assertTrue(ElementRunner.until(START, () -> board.isConnected() || !board.messages.isEmpty(), board));
        assertEquals(List.of(), board.messages);
        // The time is 0 until the first values arrive, but the mechanism runs already.
        assertTrue(ElementRunner.until(START, () -> (Double) board.get(2) > 0, board));
        return board;
    }

    private ElementRunner axis() throws Exception {
        File project = example("Motor_Axis");
        return start(element(project, "axis.fmu", "simulator",
                describe(settings(project, "axis.fmu")).toText()));
    }

    /** Waits in the time of the mechanism. */
    private static boolean within(final double seconds, final ElementRunner board, final BooleanSupplier condition)
            throws Exception {
        double end = (Double) board.get(2) + seconds;
        ElementRunner.until(START, () -> condition.getAsBoolean() || (Double) board.get(2) > end, board);
        return condition.getAsBoolean();
    }

    private static void pass(final double seconds, final ElementRunner board) throws Exception {
        within(seconds, board, () -> false);
    }

    private static double angle(final ElementRunner board) {
        return (Double) board.get("Level.angle");
    }

    private static void switchOn(final ElementRunner board) throws Exception {
        board.send("enable", false);
        board.send("enable", true);
    }

    /** Returns by how much the arm moves in a second with a voltage, starting level. */
    private static double moved(final ElementRunner board, final double voltage) throws Exception {
        board.send("Motor.voltage", voltage);
        switchOn(board);
        assertTrue(within(1, board, () -> Boolean.TRUE.equals(board.get("drives_on"))), board::getStatus);
        pass(1, board);
        return angle(board);
    }

    @Test
    void theCalculatedVoltageHoldsTheArm() throws Exception {
        assertEquals(0, moved(axis(), LEVEL_VOLTAGE), 0.01);
    }

    @Test
    void theCheckFailsWithAWrongVoltage() throws Exception {
        assertTrue(moved(axis(), 1.5 * LEVEL_VOLTAGE) > 1);
    }

    @Test
    void sensorsUnitsAndTheEmergencyStop() throws Exception {
        ElementRunner board = axis();
        List<ProcessHandle> processes = SimulatorTest.processes();
        board.send("Motor.voltage", 6.0);
        pass(0.3, board);
        assertEquals(0, angle(board), 0.01, "no power, no movement");
        assertTrue(board.isPublished("fault"), "an output which stays empty has to reach its display, too");
        switchOn(board);
        assertTrue(within(5, board, () -> angle(board) > 30), "the arm rises");
        board.send("enable", false);
        assertTrue(within(0.5, board, () -> Boolean.FALSE.equals(board.get("drives_on"))));
        pass(0.3, board);
        double angle = angle(board);
        pass(0.5, board);
        assertEquals(angle, angle(board), 0.01, "the brake holds");
        assertEquals(angle * 50 / 360 * 2000, (Integer) board.get("Encoder.counts"), 1, "counts of the motor's shaft");
        assertEquals((angle + 90) / 180 * 5, (Double) board.get("Pot.voltage"), 1e-3, "volts");
        board.close();
        assertTrue(ElementRunner.until(20, () -> processes.stream().filter(SimulatorTest::isPython)
                .noneMatch(ProcessHandle::isAlive)), "the server ends with the diagram");
    }

    @Test
    void nonsenseFromTheDiagramStopsTheMotor() throws Exception {
        ElementRunner board = axis();
        board.send("Motor.voltage", 6.0);
        switchOn(board);
        assertTrue(within(5, board, () -> (Double) board.get("Motor.current") > 0.05), "it runs");
        board.send("Motor.voltage", Double.NaN);
        assertTrue(within(2, board, () -> (Double) board.get("Level.speed") < 1), "no voltage");
        assertEquals(1, board.messages.size(), board.messages.toString());
    }

    @Test
    void anEndedServerIsReported() throws Exception {
        ElementRunner board = axis();
        SimulatorTest.processes().stream().filter(SimulatorTest::isPython).forEach(ProcessHandle::destroyForcibly);
        assertTrue(ElementRunner.until(20, () -> !board.isConnected() && !board.messages.isEmpty(), board));
        assertTrue(board.messages.get(0).contains("The mechanism has ended"), board.messages.toString());
    }

    @Test
    void aMechanismWithoutBoardHasNoSerialInterface() throws Exception {
        File project = example("Motor_Axis");
        describe(settings(project, "axis.fmu"));
        ElementRunner board = element(project, "axis.fmu", "simulator:uart", "");
        board.start();
        assertTrue(ElementRunner.until(START, () -> !board.messages.isEmpty(), board));
        assertTrue(board.messages.get(0).contains("no serial interface"), board.messages.toString());
    }

    @Test
    void aStaleDescriptionIsNoticed() throws Exception {
        File project = example("Motor_Axis");
        String text = describe(settings(project, "axis.fmu")).toText();
        JSONObject old = new JSONObject(text).put("fingerprint", "before the change");
        ElementRunner board = start(element(project, "axis.fmu", "simulator", old.toString()));
        assertTrue(ElementRunner.until(5, () -> board.getStatus().contains("the mechanism has changed"), board),
                board::getStatus);
        ElementRunner other = element(project, "axis.fmu", "simulator", text.replace("\"deg\"", "\"rad\""));
        other.start();
        assertTrue(ElementRunner.until(START, () -> !other.messages.isEmpty(), other));
        assertTrue(other.messages.get(0).contains("is deg now, but the diagram was made for rad"),
                other.messages.toString());
        assertFalse(other.isConnected());
    }

    /** A server which was started by somebody else, such as FreeCAD. */
    private Process server(final int[] port) throws Exception {
        File project = example("Motor_Axis");
        describe(settings(project, "axis.fmu"));
        Process process = new ProcessBuilder(PyVsmLocator.pythonOnPath(System.getenv()).getPath(), "-I",
                new File(project, "axis.fmu").getPath(), "--port", "0", "--exit-with-stdin").start();
        String ready = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))
                .readLine();
        port[0] = new JSONObject(ready).getInt("port");
        return process;
    }

    private static Map<String, Object> look(final BoardConnection viewer) {
        try {
            return viewer.exchange(Map.of()).getValues();
        } catch (IOException | BoardException e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void theDrivesStopWithTheDiagramAndDoNotStartByThemselves() throws Exception {
        int[] port = new int[1];
        Process process = server(port);
        try (BoardConnection viewer = new LinkConnection("127.0.0.1", port[0])) {
            String text = viewer.getDescription().toText();
            ElementRunner board =
                    start(element(example("Motor_Axis"), "", "link://127.0.0.1:" + port[0], text));
            board.send("Motor.voltage", 3.0);
            switchOn(board);
            BooleanSupplier power = () -> Boolean.TRUE.equals(look(viewer).get("drives_on"));
            assertTrue(ElementRunner.until(5, power, board), "on");
            // The diagram hangs: nobody calls processClock.
            assertTrue(ElementRunner.until(5, () -> !power.getAsBoolean()), "the watchdog");
            assertTrue(((String) look(viewer).get("fault")).contains("silent"), look(viewer).toString());
            ElementRunner.until(1, () -> false, board);
            assertFalse(power.getAsBoolean(), "it stays off when the diagram goes on");
            switchOn(board);
            assertTrue(ElementRunner.until(5, power, board), "until it is switched on again");
            board.close();
            assertTrue(ElementRunner.until(5, () -> !power.getAsBoolean()), "the end of the diagram");
        } finally {
            process.getOutputStream().close();
        }
    }

    // ------------------------------------------------------------ with a board
    /**
     * Returns where the program of the example brings the arm for a set point of 45 degrees, in
     * simulated time.
     */
    private double controlled(final File project) throws Exception {
        return controlled(project, () -> {
        });
    }

    private double controlled(final File project, final Executable meanwhile) throws Exception {
        ElementRunner board = start(element(project, "axis.wiring.json", "simulator",
                describe(settings(project, "axis.wiring.json")).toText()));
        board.send("board.target", 2.5 + 45 / 36.0);
        switchOn(board);
        assertTrue(within(0.5, board, () -> Boolean.TRUE.equals(board.get("drives_on"))),
                () -> "no power: " + board.get("fault") + "; " + board.getStatus());
        CompletableFuture<Void> other = CompletableFuture.runAsync(() -> {
            try {
                meanwhile.execute();
            } catch (Throwable e) {
                throw new CompletionException(e);
            }
        });
        assertTrue(ElementRunner.until(2 * START, other::isDone, board));
        other.join();
        pass(1.5, board);
        assertEquals(true, board.get("drives_on"), () -> board.get("fault") + "; " + board.getStatus());
        double angle = angle(board);
        assertTrue(Math.abs((Double) board.get("Motor.voltage")) <= 24);
        return angle;
    }

    @Test
    void theProgramOfASimulatedBoardMovesTheMechanism() throws Exception {
        // The program is a proportional controller, so gravity leaves an error, see the README of the
        // example.
        File project = example("Motor_Axis");
        Simulator.Settings same = new Simulator.Settings(new File(project, "plant.json"), null, "");
        // Another element with the same board must not take the time of the mechanism's board.
        assertEquals(43.8, controlled(project, () -> {
            try (Simulator other = Simulator.open(same, text -> {
            }); BoardConnection connection = other.openLink()) {
                connection.control(BoardConnection.Action.RUN);
            }
        }), 0.3);
    }

    @Test
    void theCheckFailsWithAWrongWire() throws Exception {
        File project = Files.createDirectories(temporary.resolve("project/program")).getParent().toFile();
        for (String name : new String[] {"axis.fmu", "plant.json", "plant.link.json", "program/program.hex"}) {
            Files.copy(example("Motor_Axis").toPath().resolve(name), project.toPath().resolve(name),
                    StandardCopyOption.REPLACE_EXISTING);
        }
        String wiring = Files.readString(example("Motor_Axis").toPath().resolve("axis.wiring.json"));
        String swapped = wiring.replace("board.forward", "x").replace("board.reverse", "board.forward")
                .replace("\"x\"", "\"board.reverse\"");
        assertNotEquals(wiring, swapped);
        Files.writeString(project.toPath().resolve("axis.wiring.json"), swapped);
        assertTrue(controlled(project) < -70, "the arm goes the wrong way to its end stop");
    }
}
