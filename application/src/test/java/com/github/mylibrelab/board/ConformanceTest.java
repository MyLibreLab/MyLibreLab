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
     * Replays the answers of the specification to the client, for all sessions which consist of
     * requests
     * the client can send.
     */
    @TestFactory
    Stream<DynamicTest> sessions() {
        return cases("sessions", item -> {
            JSONArray exchanges = item.getJSONArray("exchanges");
            Deque<JSONObject> replies = new ArrayDeque<>();
            for (int i = 0; i < exchanges.length(); i++) {
                JSONObject exchange = exchanges.getJSONObject(i);
                assumeTrue(exchange.optJSONObject("send") != null && isSentByClient(exchange.getJSONObject("send")),
                        "The client doesn't send such a request");
                JSONObject reply = new JSONObject(exchange.getJSONObject("reply").toString());
                if (reply.has("description")) {
                    reply.put("description", CASES.getJSONObject("description"));
                }
                replies.add(reply);
            }
            try (ScriptedServer server = new ScriptedServer(0, request -> replies.remove())) {
                replay(exchanges, server);
                for (int i = 0; i < exchanges.length(); i++) {
                    JSONObject expected = new JSONObject(exchanges.getJSONObject(i).getJSONObject("send").toString());
                    expected.remove("id");
                    expected.remove("client");
                    server.requests.get(i).remove("client");
                    assertTrue(expected.similar(server.requests.get(i)), expected + " != " + server.requests.get(i));
                }
            }
        });
    }

    private static boolean isSentByClient(final JSONObject request) {
        switch (request.optString("op")) {
            case "hello":
                return LinkConnection.VERSION.equals(request.optString("version"))
                        && "board-link".equals(request.optString("protocol"));
            case "exchange":
                return request.optJSONObject("set") != null && !request.has("get") && !request.has("sync");
            case "control":
                return List.of("run", "pause", "reset").contains(request.optString("action"));
            default:
                return false;
        }
    }

    private static void replay(final JSONArray exchanges, final ScriptedServer server) throws Exception {
        try (LinkConnection connection = new LinkConnection("127.0.0.1", server.getPort())) {
            assertEquals(CASES.getJSONObject("description").getJSONArray("signals").length(),
                    connection.getDescription().getSignals().size());
            for (int i = 1; i < exchanges.length(); i++) {
                JSONObject send = exchanges.getJSONObject(i).getJSONObject("send");
                JSONObject reply = exchanges.getJSONObject(i).getJSONObject("reply");
                try {
                    if ("control".equals(send.getString("op"))) {
                        connection.control(BoardConnection.Action
                                .valueOf(send.getString("action").toUpperCase(java.util.Locale.ROOT)));
                    } else {
                        Map<String, Object> inputs = new LinkedHashMap<>();
                        JSONObject set = send.getJSONObject("set");
                        for (String name : set.keySet()) {
                            Object value = java(set.get(name));
                            inputs.put(name,
                                    "serial".equals(name) && value instanceof String && !((String) value).contains("*")
                                            ? Base64.getDecoder().decode((String) value)
                                            : value);
                        }
                        BoardConnection.State state = connection.exchange(inputs);
                        assertEquals(values(reply.getJSONObject("values")), normalize(state.getValues()));
                        assertEquals(reply.getJSONObject("time").getDouble("sim_s"), state.getSeconds());
                    }
                    assertTrue(reply.getBoolean("ok"));
                } catch (BoardException e) {
                    assertEquals(reply.getJSONObject("error").getString("code"), e.getCode());
                }
            }
        }
    }
}
