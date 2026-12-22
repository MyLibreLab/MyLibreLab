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
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

/**
 * Runs the cases which PyVSM publishes for Board Link. PyVSM tests its server with the same file.
 */
class ConformanceTest {

    private static final JSONObject CASES = new JSONObject(resource());

    private static String resource() {
        try (InputStream stream = ConformanceTest.class.getResourceAsStream("conformance.json")) {
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    static Object value(final Object value) {
        return value == JSONObject.NULL ? null
                : value instanceof Number ? (Object) ((Number) value).doubleValue() : value;
    }

    private static Map<String, Object> values(final JSONObject json) {
        Map<String, Object> result = new LinkedHashMap<>();
        json.keySet().forEach(key -> result.put(key, value(json.get(key))));
        return result;
    }

    private static Map<String, Object> normalize(final Map<String, Object> values) {
        Map<String, Object> result = new LinkedHashMap<>();
        values.forEach((key, value) -> result.put(key, value(Signal.toJson(value))));
        return result;
    }

    private static Stream<DynamicTest> cases(final String name, final CaseTest test) {
        JSONArray items = CASES.getJSONArray(name);
        assertTrue(items.length() > 3);
        List<DynamicTest> tests = new ArrayList<>();
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.getJSONObject(i);
            tests.add(DynamicTest.dynamicTest(i + " " + item.optString("name"), () -> test.run(item)));
        }
        return tests.stream();
    }

    @FunctionalInterface
    private interface CaseTest {
        void run(JSONObject item) throws Exception;
    }

    @Test
    void theCopyOfTheCasesIsUpToDate() throws IOException {
        File current = null;
        for (File folder = new File("").getAbsoluteFile(); folder != null; folder = folder.getParentFile()) {
            File candidate = new File(folder, "pyvsm/pyvsm/link/spec/conformance.json");
            current = candidate.isFile() ? candidate : current;
        }
        assumeTrue(current != null, "There is no checkout of PyVSM to compare with");
        assertTrue(new JSONObject(Files.readString(current.toPath())).similar(CASES),
                "Copy " + current + " to the test resources");
    }

    @TestFactory
    Stream<DynamicTest> commands() {
        return cases("commands", item -> {
            Map<String, Object> values = new LinkedHashMap<>();
            JSONObject others = item.optJSONObject("values");
            if (others != null) {
                others.keySet().forEach(key -> values.put(key, java(others.get(key))));
            }
            String template = item.getString("template");
            double scale = item.optDouble("scale", 1.0);
            Object value = java(item.get("value"));
            if (item.isNull("expect")) {
                assertThrows(IllegalArgumentException.class,
                        () -> UartMapping.formatCommand(template, value, values, scale));
            } else {
                assertEquals(item.getString("expect"), UartMapping.formatCommand(template, value, values, scale));
            }
        });
    }

    private static Object java(final Object value) {
        return value instanceof java.math.BigDecimal ? (Object) ((java.math.BigDecimal) value).doubleValue() : value;
    }

    @TestFactory
    Stream<DynamicTest> fields() {
        return cases("fields", item -> assertEquals(value(item.get("expect")),
                value(UartMapping.parseField(item.getString("raw"), item.getJSONObject("field")))));
    }

    @TestFactory
    Stream<DynamicTest> lines() {
        return cases("lines", item -> {
            Map<String, JSONObject> fields = new LinkedHashMap<>();
            JSONObject json = item.getJSONObject("fields");
            json.keySet().forEach(key -> fields.put(key, json.getJSONObject(key)));
            Map<String, Object> parsed =
                    UartMapping.parseLine(item.getJSONObject("line"), fields, item.getString("text"));
            assertEquals(item.isNull("expect") ? null : values(item.getJSONObject("expect")),
                    parsed == null ? null : normalize(parsed));
        });
    }

    @TestFactory
    Stream<DynamicTest> rules() {
        return cases("rules", item -> {
            Map<String, Object> values = new LinkedHashMap<>();
            JSONObject json = item.getJSONObject("values");
            json.keySet().forEach(key -> values.put(key, java(json.get(key))));
            assertEquals(item.getString("expect"), UartMapping.applyRules(item.getJSONArray("rules"), values));
        });
    }

    /**
     * Replays the answers of the specification. Requests which the client sends itself are made with
     * its
     * methods and compared with the specification, the others are sent as they are.
     */
    @TestFactory
    Stream<DynamicTest> sessions() {
        return cases("sessions", item -> {
            JSONArray exchanges = item.getJSONArray("exchanges");
            Deque<JSONObject> replies = new ArrayDeque<>();
            for (int i = 0; i < exchanges.length(); i++) {
                JSONObject reply = new JSONObject(exchanges.getJSONObject(i).getJSONObject("reply").toString());
                if (reply.has("description")) {
                    reply.put("description", CASES.getJSONObject("description"));
                }
                replies.add(reply);
            }
            try (ScriptedServer server = new ScriptedServer(0, request -> replies.remove())) {
                replay(exchanges, server);
                boolean refused = !exchanges.getJSONObject(0).getJSONObject("reply").getBoolean("ok");
                assertTrue(refused || replies.isEmpty(), "not replayed: " + replies);
            }
        });
    }

    private static boolean isSentByClient(final JSONObject request) {
        return "exchange".equals(request.opt("op")) && request.opt("set") instanceof JSONObject && !request.has("get")
                && !request.has("sync")
                || "control".equals(request.opt("op"))
                        && List.of("run", "pause", "reset").contains(request.optString("action"));
    }

    private static void replay(final JSONArray exchanges, final ScriptedServer server) throws Exception {
        JSONObject first = exchanges.getJSONObject(0).getJSONObject("reply");
        if (!first.getBoolean("ok")) {
            // The client always greets correctly, but it must understand a refusal.
            assertCode(first, assertThrows(BoardException.class,
                    () -> new LinkConnection("127.0.0.1", server.getPort()).close()));
            return;
        }
        try (LinkConnection connection = new LinkConnection("127.0.0.1", server.getPort())) {
            assertEquals(CASES.getJSONObject("description").getJSONArray("signals").length(),
                    connection.getDescription().getSignals().size());
            assertEquals("hello", server.requests.get(0).getString("op"));
            for (int i = 1; i < exchanges.length(); i++) {
                JSONObject send = exchanges.getJSONObject(i).getJSONObject("send");
                JSONObject reply = exchanges.getJSONObject(i).getJSONObject("reply");
                try {
                    if (isSentByClient(send)) {
                        exchange(connection, send, reply);
                    } else {
                        assertTrue(reply.similar(connection.request(send)));
                    }
                    assertTrue(reply.getBoolean("ok"));
                } catch (BoardException e) {
                    assertCode(reply, e);
                }
                JSONObject expected = new JSONObject(send.toString());
                JSONObject actual = new JSONObject(server.requests.get(i).toString());
                expected.remove("id");
                actual.remove("id");
                assertTrue(expected.similar(actual), expected + " != " + actual);
            }
        }
    }

    private static void assertCode(final JSONObject reply, final BoardException actual) {
        assertFalse(reply.getBoolean("ok"), actual.getMessage());
        assertEquals(reply.getJSONObject("error").getString("code"), actual.getCode());
    }

    private static void exchange(final LinkConnection connection, final JSONObject send, final JSONObject reply)
            throws Exception {
        if ("control".equals(send.getString("op"))) {
            connection.control(
                    BoardConnection.Action.valueOf(send.getString("action").toUpperCase(java.util.Locale.ROOT)));
            return;
        }
        Map<String, Object> inputs = new LinkedHashMap<>();
        JSONObject set = send.getJSONObject("set");
        set.keySet().forEach(name -> inputs.put(name, java(set.get(name))));
        if (inputs.containsKey("serial") && reply.getBoolean("ok")) {
            inputs.put("serial", Base64.getDecoder().decode((String) inputs.get("serial")));
        }
        BoardConnection.State state = connection.exchange(inputs);
        assertEquals(values(reply.getJSONObject("values")), normalize(state.getValues()));
        assertEquals(reply.getJSONObject("time").getDouble("sim_s"), state.getSeconds());
    }
}
