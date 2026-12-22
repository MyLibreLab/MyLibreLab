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
import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.opentest4j.TestAbortedException;

import VisualLogic.variables.VSBoolean;

/**
 * Runs the tests of all simulators and some own ones with SimulIDE.
 *
 * <p>
 * They are skipped if SimulIDE 2 isn't installed. Set the environment variable SIMULIDE_REQUIRED=1
 * to let
 * them fail instead.
 */
class SimulideEndToEndTest extends SimulatorTest {

    @BeforeAll
    static void hideTheWindow() {
        System.setProperty(Simulide.WINDOW, "false");
    }

    @Override
    String plant() {
        return "plant.sim1";
    }

    @Override
    String simulator() {
        return "SimulIDE was closed or has ended";
    }

    @Override
    TestAbortedException missing(final String reason) {
        return missing("SIMULIDE_REQUIRED", reason);
    }

    @Override
    void locate() {
        try {
            new SimulideLocator(System.getenv(), List.of(new File("").getAbsoluteFile())).find("",
                    new SimulideCircuit(new File(EXAMPLES, "UART_Panel/plant.sim1")).getInstalledTypes());
        } catch (BoardException e) {
            throw missing(e.getMessage());
        }
    }

    @Test
    void theCircuitIsMeasured() throws Exception {
        ElementRunner board = board("UART_Panel", "simulator", "", "");
        start(board);
        for (double knob : new double[] {0.8, 0.3}) {
            board.send("knob", knob);
            assertTrue(ElementRunner.until(REACTION, () -> Math.abs((Double) board.get("knob_v") - 5 * knob) < 0.05
                    && Math.abs((Double) board.get("duty") - knob) < 0.01
                    && Math.abs((Double) board.get("filtered_v") - 5 * knob) < 0.2, board),
                    () -> knob + ": " + board.get("knob_v") + " V, " + board.get("duty") + ", "
                            + board.get("filtered_v") + " V");
        }
        assertTrue(ElementRunner.until(REACTION, () -> board.getStatus().contains("of real time"), board), "speed");
    }

    @Test
    void aResetRestartsTheFirmware() throws Exception {
        ElementRunner board = board("UART_Panel", "simulator", "", "");
        int run = BoardElement.FIRST_OUTPUT + (int) BoardDescription.parse(description("UART_Panel")).getSignals()
                .stream().filter(signal -> !signal.isInput()).count();
        board.wire(run, new VSBoolean(true));
        board.wire(run + 1, new VSBoolean(false));
        start(board);
        assertTrue(ElementRunner.until(REACTION, () -> (Integer) board.get("count") > 30, board), "count");
        board.send(run + 1, true);
        assertTrue(ElementRunner.until(REACTION, () -> (Integer) board.get("count") < 20, board), "reset");
    }

    private String description(final String example) throws Exception {
        BoardSettings settings = new BoardSettings();
        settings.plant = plant();
        settings.folder = new File(EXAMPLES, example).getAbsoluteFile();
        return settings.readDescription(text -> {
        }).toText();
    }

    /** A sensor at the I2C bus, which PyVSM doesn't have. The firmware also writes to a display. */
    @Test
    void theFirmwareReadsASensor() throws Exception {
        ElementRunner board = board("Thermostat_LCD", "simulator", "", "");
        start(board);
        board.send("setpoint", 21.0);
        for (double room : new double[] {25.5, 17}) {
            board.send("room", room);
            assertTrue(ElementRunner.until(REACTION, () -> board.get("temperature").equals(room)
                    && board.get("heating").equals(room < 21), board),
                    () -> room + ": " + board.get("temperature") + ", " + board.get("heating"));
        }
        assertEquals(false, board.get("sensor_error"));
        board.send("setpoint", 15.0);
        assertTrue(ElementRunner.until(REACTION, () -> board.get("setpoint").equals(15.0)
                && board.get("heating").equals(false), board), "command");
    }

    /** The diagram is the controller, the capacitor in the circuit is the room. */
    @Test
    void theOutputOfTheDiagramHeatsTheRoom() throws Exception {
        ElementRunner board =
                board("Temperature_Control", "simulator:firmata", "", "sensor: A0 analog; heating: D9 pwm");
        ElementRunner room = board("Temperature_Control", "simulator", "", "");
        start(board, room);
        // 0 V over 10 kOhm against 1 V over 5 kOhm
        double cold = 2 / 3.0 / 5 * 1023;
        assertTrue(ElementRunner.until(60, () -> Math.abs((Integer) board.get("sensor") - cold) < 5, board, room),
                () -> "cold " + board.get("sensor"));
        board.send("heating", 1.0);
        // 5 V over 10 kOhm against 1 V over 5 kOhm
        assertTrue(ElementRunner.until(60, () -> Math.abs((Double) room.get("sensor") - 7 / 3.0) < 0.05
                && Math.abs((Integer) board.get("sensor") - 7 / 15.0 * 1023) < 12, board, room),
                () -> "warm " + room.get("sensor") + " V, " + board.get("sensor"));
        assertEquals(1, (Double) room.get("heating"), 0.01);
    }

    @Test
    void theMegaIsSimulated() throws Exception {
        Path project = Files.createDirectory(temporary.resolve("project"));
        for (String name : new String[] {"mega.sim1", "mega_io.hex"}) {
            Files.copy(SimulideEndToEndTest.class.getResourceAsStream(name), project.resolve(name));
        }
        Files.move(project.resolve("mega.sim1"), project.resolve(plant()));
        Files.writeString(project.resolve("plant.link.json"),
                Files.readString(EXAMPLES.toPath().resolve("UART_Panel/plant.link.json")).replace("arduino-uno",
                        "arduino-mega").replace("D9", "D11").replaceAll("(?m)^.*FILTERED.*$", ""));
        ElementRunner board = board(project.toFile(), "simulator", "", "");
        start(board);
        assertEquals(List.of(), problems(board, REACTION));
        assertTrue(ElementRunner.until(REACTION, () -> Math.abs((Double) board.get("duty") - 0.75) < 0.01, board),
                () -> "duty " + board.get("duty"));
    }

    /** The signals are derived from the circuit, and a push button can be pressed. */
    @Test
    void aCircuitNeedsNoDescription() throws Exception {
        Path project = Files.createDirectory(temporary.resolve("project"));
        String circuit = Files.readString(EXAMPLES.toPath().resolve("Blink_and_Button/plant.sim1"));
        Files.writeString(project.resolve("plant.sim1"),
                circuit.replace("itemtype=\"Switch\"", "itemtype=\"Push\"").replace("Switch-", "Push-"));
        File program = new File(EXAMPLES, "Blink_and_Button/program/program.hex").getAbsoluteFile();
        ElementRunner board = board(project.toFile(), "simulator", program.getPath(), "");
        start(board);
        board.send("SW1", false);
        for (boolean value : new boolean[] {true, false, true}) {
            assertTrue(ElementRunner.until(REACTION, () -> board.get("D13").equals(value), board), "blinks");
        }
        board.send("SW1", true);
        ElementRunner.until(1, () -> false, board);
        assertFalse(ElementRunner.until(2, () -> board.get("D13").equals(false), board), "stays on");
    }

    @Test
    void theCircuitOfTheUserIsNotChanged() throws Exception {
        Path plant = EXAMPLES.toPath().resolve("UART_Panel/plant.sim1");
        byte[] before = Files.readAllBytes(plant);
        start(board("UART_Panel", "simulator", "", ""));
        assertArrayEquals(before, Files.readAllBytes(plant));
    }
}
