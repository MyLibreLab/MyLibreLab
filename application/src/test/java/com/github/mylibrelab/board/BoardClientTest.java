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

import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Predicate;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

class BoardClientTest {

    private static final String DESCRIPTION = "{'format': 'board-link-description/1', 'title': 'Test', 'signals': ["
            + "{'name': 'lamp', 'direction': 'in', 'type': 'bool'}, {'name': 'text', 'direction': 'in', 'type': 'string'},"
            + "{'name': 'level', 'direction': 'in', 'type': 'float', 'min': 0, 'max': 1},"
            + "{'name': 'lamp', 'direction': 'out', 'type': 'bool'}, {'name': 'raw', 'direction': 'out', 'type': 'bytes'}]}";

    private boolean lamp;

    private JSONObject reply(final JSONObject request) {
        JSONObject reply = new JSONObject().put("ok", true);
        JSONObject set = request.optJSONObject("set");
        if (set != null && set.has("lamp")) {
            lamp = set.getBoolean("lamp");
        }
        return reply.put("time", new JSONObject("{'sim_s': 1.5, 'state': 'running', 'realtime_factor': 0.5}"))
                .put("description", new JSONObject(DESCRIPTION))
                .put("values", new JSONObject().put("lamp", lamp).put("raw", "YQ=="));
    }

    private static BoardClient client(final int port) throws BoardException {
        BoardClient client = new BoardClient(new BoardConnector(BoardAddress.parse("link://127.0.0.1:" + port),
                BoardDescription.parse(""), null), 5);
        client.start();
        return client;
    }

    static BoardClient.Snapshot await(final BoardClient client, final Predicate<BoardClient.Snapshot> condition) {
        return assertTimeoutPreemptively(Duration.ofSeconds(20), () -> {
            BoardClient.Snapshot state = client.poll();
            while (!condition.test(state)) {
                LockSupport.parkNanos(5_000_000);
                state = client.poll();
            }
            return state;
        });
    }

    @Test
    void valuesTravelInBothDirections() throws Exception {
        try (ScriptedServer server = new ScriptedServer(0, this::reply);
                BoardClient client = client(server.getPort())) {
            client.write("lamp", true);
            BoardClient.Snapshot state = await(client, s -> Boolean.TRUE.equals(s.getValues().get("lamp")));
            assertTrue(state.isConnected());
            assertEquals(1.5, state.getSeconds());
            assertEquals("Connected, 50 % of real time", state.getStatus());
            assertEquals("Test", state.getDescription().getTitle());
        }
    }

    @Test
    void shortPulsesAndEqualTextsAreNotLost() throws Exception {
        try (ScriptedServer server = new ScriptedServer(0, this::reply);
                BoardClient client = client(server.getPort())) {
            await(client, BoardClient.Snapshot::isConnected);
            for (int i = 0; i < 3; i++) {
                client.write("lamp", true);
                client.write("lamp", false);
                client.write("text", "A");
                client.write("level", i / 10.0);
            }
            await(client, s -> count(server, "lamp") == 6 && count(server, "text") == 3);
            assertTrue(count(server, "level") >= 1);
        }
    }

    private static long count(final ScriptedServer server, final String value, final String key) {
        return server.requests.stream().filter(request -> value.equals(request.optString(key))).count();
    }

    private static long count(final ScriptedServer server, final String name) {
        return server.requests.stream().filter(r -> r.optJSONObject("set") != null && r.getJSONObject("set").has(name))
                .count();
    }

    @Test
    void bytesAreCollectedUntilTheyArePolled() throws Exception {
        try (ScriptedServer server = new ScriptedServer(0, this::reply);
                BoardClient client = client(server.getPort())) {
            await(client, BoardClient.Snapshot::isConnected);
            long before = count(server, "exchange", "op");
            assertTimeoutPreemptively(Duration.ofSeconds(20), () -> {
                while (count(server, "exchange", "op") < before + 6) {
                    LockSupport.parkNanos(5_000_000);
                }
            });
            byte[] bytes = (byte[]) client.poll().getValues().get("raw");
            assertTrue(bytes.length > 3, "only " + bytes.length);
        }
    }

    @Test
    void aLostServerIsReportedAndFoundAgainWithTheLatestValues() throws Exception {
        ScriptedServer first = new ScriptedServer(0, this::reply);
        try (BoardClient client = client(first.getPort())) {
            client.write("lamp", true);
            await(client, s -> Boolean.TRUE.equals(s.getValues().get("lamp")));
            first.close();
            BoardClient.Snapshot state = await(client, s -> !s.isConnected());
            assertFalse(state.hasFailed());
            assertEquals(true, state.getValues().get("lamp"), "the last value is kept");
            lamp = false;
            try (ScriptedServer second = new ScriptedServer(first.getPort(), this::reply)) {
                await(client, s -> s.isConnected() && lamp);
                assertEquals(1, count(second, "lamp"));
            }
        }
    }

    @Test
    void anotherVersionIsAnErrorWithoutFurtherAttempts() throws Exception {
        JSONObject refusal = new JSONObject(
                "{'ok': false, 'error': {'code': 'version_mismatch', 'message': 'this server speaks board-link 2.0'}}");
        try (ScriptedServer server = new ScriptedServer(0, r -> refusal);
                BoardClient client = client(server.getPort())) {
            BoardClient.Snapshot state = await(client, BoardClient.Snapshot::hasFailed);
            assertFalse(state.isConnected());
            assertEquals("this server speaks board-link 2.0", state.getStatus());
            assertTrue(client.awaitEnd(5000));
            assertEquals(1, server.requests.size());
        }
    }

    @Test
    void aServerWithoutBoardLinkIsTooOld() throws Exception {
        try (ScriptedServer server =
                new ScriptedServer(0, r -> new JSONObject("{'ok': false, 'error': 'unknown cmd'}"));
                BoardClient client = client(server.getPort())) {
            assertTrue(await(client, BoardClient.Snapshot::hasFailed).getStatus().contains("too old"));
        }
    }

    @Test
    void theOldBridgesStillWorkWithAnOldServer() throws Exception {
        try (ScriptedServer server = new ScriptedServer(0, request -> {
            if (request.has("op")) {
                return new JSONObject("{'ok': false, 'error': 'unknown cmd'}");
            }
            lamp = "update".equals(request.getString("cmd")) ? request.optBoolean("lamp", lamp) : lamp;
            return new JSONObject().put("ok", true).put("lamp", lamp);
        })) {
            BoardConnector connector =
                    BoardConnector.withLegacyProtocol("127.0.0.1", server.getPort(),
                            BoardDescription.parse(DESCRIPTION));
            try (BoardClient client = new BoardClient(connector, 5)) {
                client.write("lamp", true);
                client.start();
                await(client, s -> s.isConnected() && Boolean.TRUE.equals(s.getValues().get("lamp")));
            }
        }
    }

    @Test
    void refusedValuesAreReportedAndTheConnectionStays() throws Exception {
        JSONObject error =
                new JSONObject("{'ok': false, 'error': {'code': 'simulation_failed', 'message': 'no convergence'}}");
        try (ScriptedServer server =
                new ScriptedServer(0, r -> "exchange".equals(r.getString("op")) ? error : reply(r));
                BoardClient client = client(server.getPort())) {
            BoardClient.Snapshot state = await(client, s -> "no convergence".equals(s.getStatus()));
            assertTrue(state.isConnected());
        }
    }

    @Test
    void aBoardWithoutAnswerIsNotConnected() throws IOException, BoardException {
        int port;
        try (ScriptedServer server = new ScriptedServer(0, this::reply)) {
            port = server.getPort();
        }
        try (BoardClient client = client(port)) {
            assertTrue(await(client, s -> s.getStatus().contains("no connection")).getStatus()
                    .contains(String.valueOf(port)));
        }
    }

    @Test
    void signalsWithoutATypeAreRejected() {
        JSONObject json = new JSONObject(DESCRIPTION).put("signals",
                new JSONArray("[{'name': 'x', 'direction': 'in', 'type': 'y'}]"));
        assertThrows(BoardException.class, () -> BoardDescription.parse(json.toString()));
    }
}
