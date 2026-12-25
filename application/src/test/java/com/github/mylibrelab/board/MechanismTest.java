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
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import VisualLogic.variables.VSBoolean;
import VisualLogic.variables.VSDouble;

/**
 * The parts of the connection to mechanisms and of its elements which need no mechanism.
 */
class MechanismTest {

    private static final double WATCHDOG = 0.3;

    @TempDir
    Path folder;

    private ElementRunner element;

    @AfterEach
    void close() {
        if (element != null) {
            element.close();
        }
    }

    private static JSONObject signal(final String name, final String direction, final String unit) {
        return new JSONObject().put("name", name).put("direction", direction).put("type", "float").put("unit", unit);
    }

    private static JSONObject description(final String unit) {
        return new JSONObject().put("format", "board-link-description/1").put("title", "Test")
                .put("fingerprint", "new").put("watchdog_s", WATCHDOG).put("signals", new JSONArray()
                        .put(signal("target", "in", unit).put("safe", 0)).put(signal("angle", "out", unit)));
    }

    private static ScriptedServer server(final JSONObject description) throws Exception {
        return new ScriptedServer(0, request -> new JSONObject().put("ok", true).put("description", description)
                .put("time", new JSONObject().put("sim_s", 1).put("state", "running"))
                .put("values", new JSONObject().put("angle", 1.5)));
    }

    private static BoardException fails(final BoardConnector connector) {
        return assertThrows(BoardException.class, () -> connector.open(text -> {
        }).close());
    }

    @Test
    void aChangedUnitIsRefused() throws Exception {
        try (ScriptedServer server = server(description("rad"))) {
            BoardAddress address = BoardAddress.parse("link://127.0.0.1:" + server.getPort());
            BoardException error =
                    fails(new BoardConnector(address, new BoardDescription(description("deg")), null));
            assertTrue(error.isPermanent());
            assertTrue(error.getMessage().contains("target is rad now"), error.getMessage());
            // the same unit and an element without signals are accepted
            for (BoardDescription saved : List.of(new BoardDescription(description("rad")),
                    BoardDescription.parse(""))) {
                try (BoardConnection connection = new BoardConnector(address, saved, null).open(text -> {
                })) {
                    assertEquals(2, connection.getDescription().getSignals().size());
                }
            }
        }
    }

    private static long exchanges(final ScriptedServer server) {
        return server.requests.stream().filter(request -> "exchange".equals(request.optString("op"))).count();
    }

    @Test
    void aDiagramWhichHangsIsNotCoveredUp() throws Exception {
        try (ScriptedServer server = server(description("deg"));
                BoardClient client = new BoardClient(
                        new BoardConnector(BoardAddress.parse("link://127.0.0.1:" + server.getPort()),
                                BoardDescription.parse(""), null),
                        5000)) {
            client.start();
            BoardClientTest.await(client, BoardClient.Snapshot::isConnected);
            // The interval of 5 s is shortened, so the watchdog of the server is content.
            long before = exchanges(server);
            BoardClientTest.await(client, state -> exchanges(server) >= before + 5);
            // Nobody polls: the exchanges end, so the server can switch off the drives.
            LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos((long) (WATCHDOG * 2000)));
            long silent = exchanges(server);
            LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos((long) (WATCHDOG * 2000)));
            assertEquals(silent, exchanges(server));
            assertEquals("The diagram doesn't respond", client.poll().getStatus());
            BoardClientTest.await(client, state -> exchanges(server) > silent);
        }
    }

    private BoardException start(final String plant, final String firmware) throws Exception {
        BoardSettings settings = new BoardSettings();
        settings.plant = plant;
        settings.firmware = firmware;
        settings.folder = folder.toFile();
        return fails(settings.createConnector());
    }

    @Test
    void wrongFilesAreExplained() throws Exception {
        Files.writeString(folder.resolve("axis.fmu"), "x");
        Files.writeString(folder.resolve("a.hex"), "x");
        assertTrue(start("axis.fmu", "a.hex").getMessage().contains("has no board"));
        Files.writeString(folder.resolve("a.wiring.json"), "{broken");
        assertTrue(start("a.wiring.json", "").getMessage().contains("isn't a wiring file"));
        Files.writeString(folder.resolve("a.wiring.json"), "{'board': 'plant.json'}");
        assertEquals("The mechanism in a.wiring.json is missing.", start("a.wiring.json", "").getMessage());
        Files.writeString(folder.resolve("a.wiring.json"), "{'mechanism': 'axis.fmu', 'board': 'plant.json'}");
        String message = start("a.wiring.json", "").getMessage();
        assertTrue(message.contains("The board in a.wiring.json doesn't exist") || message.contains("needs Python"),
                message);
    }

    @Test
    void mechanismsAreKnownByTheirNames() {
        assertTrue(Mechanism.isMechanism(new File("Axis.FMU")));
        assertTrue(Mechanism.isMechanism(new File("axis.wiring.json")));
        assertFalse(Mechanism.isMechanism(new File("plant.json")));
    }

    // -------------------------------------------------------------- the elements
    private void create(final String name) throws Exception {
        element = new ElementRunner("CircuitElements/Automation/" + name, name,
                Files.createDirectory(folder.resolve("classes")), folder.resolve("Main.vlogic").toFile());
    }

    private double output(final double time) throws Exception {
        element.send(1, time);
        return (Double) element.get(0);
    }

    @Test
    void theControllerCalculatesWithTheTimeOfThePlant() throws Exception {
        create("PID_Limited");
        element.set("kp", 2.0).set("ki", 0.5).set("kd", 0.1).set("minimum", -10.0).set("maximum", 10.0);
        element.wire(1, new VSDouble(5));
        element.wire(2, new VSDouble(1));
        element.wire(3, new VSDouble(0));
        element.wire(4, new VSBoolean(false));
        element.start();
        assertEquals(0, output(5.1), "off");
        element.send(4, true);
        assertEquals(2, output(5.1), 1e-12, "the proportional part");
        // a constant error of 1 for 2 s, sampled irregularly
        for (double time : new double[] {5.2, 5.25, 6, 7.1}) {
            output(time);
        }
        assertEquals(2 + 0.5 * 2, output(7.1), 1e-12, "the integral part grows although no value changes");
        element.send(3, 0.5); // the actual value rises by 0.5 in 0.1 s
        assertEquals(2 * 0.5 + (1 + 0.5 * 0.5 * 0.1) - 0.1 * 5, output(7.2), 1e-12, "the derivative part");
        element.send(2, 100.0);
        for (int i = 0; i < 100; i++) {
            assertEquals(10, output(7.3 + i), "limited");
        }
        element.send(2, 0.5);
        assertTrue(output(108) < 2, "the integral part hasn't grown at the limit: " + element.get(0));
        element.send(4, false);
        assertEquals(0.0, element.get(0), "off at once");
        element.send(4, true);
        element.send(2, 1.5);
        assertEquals(2, output(108), 1e-12, "the integral part is cleared");
        assertEquals(2, output(0), 1e-12, "a reset of the plant is no step");
    }

    @Test
    void taughtPositionsAreRepeatedWithoutJumps() throws Exception {
        create("Taught_Positions");
        element.set("axes", 2).set("speed", 10.0).set("pause", 0.2).updatePins("createPins");
        // outputs 0..3: playing, number, two targets; inputs 4..: time, on, teach, play, clear, two set
        // points
        for (int pin = 4; pin <= 10; pin++) {
            element.wire(pin, pin == 4 || pin > 8 ? new VSDouble(0) : new VSBoolean(pin == 5));
        }
        element.start();
        double[] time = {0};
        element.send(9, 4.0);
        element.send(10, -2.0);
        run(time, 0.2);
        assertEquals(2, (Double) element.get(2), 1e-9, "10 per second");
        assertEquals(-1, (Double) element.get(3), 1e-9, "both axes arrive together");
        run(time, 0.4);
        press(6);
        element.send(9, -4.0);
        element.send(10, 8.0);
        run(time, 2);
        press(6);
        assertEquals(2, element.get(1), "stored");
        element.send(9, 0.0);
        element.send(10, 0.0);
        run(time, 2);
        press(7);
        assertEquals(true, element.get(0), "playing");
        run(time, 0.5);
        assertEquals(1, element.get(1), "it pauses");
        assertEquals(List.of(4.0, -2.0), List.of(element.get(2), element.get(3)), "the first position");
        run(time, 0.2);
        assertEquals(2, element.get(1));
        run(time, 1);
        assertEquals(List.of(-4.0, 8.0), List.of(element.get(2), element.get(3)), "the second position");
        run(time, 1.2);
        assertEquals(false, element.get(0), "ended");
        assertEquals(List.of(0.0, 0.0), List.of(element.get(2), element.get(3)), "back to the set points");
        press(7);
        element.send(5, false);
        assertEquals(false, element.get(0), "without power it doesn't go on");
        press(7);
        assertEquals(false, element.get(0), "and doesn't begin");
        press(8);
        assertEquals(0, element.get(1), "cleared");
    }

    @Test
    void aBadSetPointStopsOnlyItsAxisAndOnlyForThatTime() throws Exception {
        create("Taught_Positions");
        // positions of three axes, for example from before the number of axes was changed
        element.set("axes", 2).set("speed", 10.0).set("positions", "1 2 3; 4 5 6").updatePins("createPins");
        for (int pin = 4; pin <= 10; pin++) {
            element.wire(pin, pin == 4 || pin > 8 ? new VSDouble(0) : new VSBoolean(pin == 5));
        }
        element.start();
        assertEquals(1, element.messages.size(), "wrong positions are reported");
        double[] time = {0};
        press(7);
        assertEquals(false, element.get(0), "and are not played");
        run(time, 0.1);
        for (double bad : new double[] {Double.NaN, Double.POSITIVE_INFINITY}) {
            element.send(9, bad);
            element.send(10, 3.0);
            run(time, 1);
            assertEquals(List.of(0.0, 3.0), List.of(element.get(2), element.get(3)), "the other axis goes on");
            element.send(9, 5.0);
            run(time, 1);
            assertEquals(5.0, element.get(2), "a good value is followed again");
            element.send(9, 0.0);
            element.send(10, 0.0);
            run(time, 1);
        }
    }

    private void press(final int pin) throws Exception {
        element.send(pin, true);
        element.send(pin, false);
    }

    /** Lets the time pass in steps of 10 ms. */
    private void run(final double[] time, final double seconds) throws Exception {
        for (int i = 0; i < Math.round(seconds * 100); i++) {
            time[0] += 0.01;
            element.send(4, time[0]);
            assertTrue(Double.isFinite((Double) element.get(2)));
        }
    }
}
