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

import java.io.EOFException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * A connection to PyVSM with the protocol Board Link.
 */
public final class LinkConnection implements BoardConnection {

    /** The version of the protocol. */
    static final String VERSION = "1.0";
    private static final int TIMEOUT = 35_000;

    private final JsonLines lines;
    private final BoardDescription description;

    LinkConnection(final String host, final int port) throws IOException, BoardException {
        lines = new JsonLines(new TcpTransport(host, port));
        try {
            JSONObject reply = request(new JSONObject().put("op", "hello").put("protocol", "board-link")
                    .put("version", VERSION).put("client", "MyLibreLab"));
            description = new BoardDescription(reply.getJSONObject("description"));
        } catch (JSONException e) {
            lines.close();
            throw new BoardException(BoardException.VERSION_MISMATCH,
                    "The server doesn't speak Board Link: " + e.getMessage());
        } catch (IOException | BoardException | RuntimeException e) {
            lines.close();
            throw e;
        }
    }

    @Override
    public BoardDescription getDescription() {
        return description;
    }

    @Override
    public State exchange(final Map<String, Object> inputs) throws IOException, BoardException {
        JSONObject set = new JSONObject();
        inputs.forEach((name, value) -> set.put(name, Signal.toJson(value)));
        JSONObject reply = request(new JSONObject().put("op", "exchange").put("set", set));
        JSONObject received = reply.getJSONObject("values");
        Map<String, Object> values = new LinkedHashMap<>();
        for (Signal signal : description.getSignals()) {
            if (!signal.isInput() && received.has(signal.getName())) {
                values.put(signal.getName(), signal.fromJson(received.get(signal.getName())));
            }
        }
        JSONObject time = reply.getJSONObject("time");
        return new State(values, time.getDouble("sim_s"), note(time));
    }

    private static String note(final JSONObject time) {
        if (!"running".equals(time.optString("state"))) {
            return time.optString("state");
        }
        double factor = time.optDouble("realtime_factor", Double.NaN);
        return Double.isNaN(factor) ? "" : String.format(Locale.ROOT, "%.0f %% of real time", factor * 100);
    }

    @Override
    public void control(final Action action) throws IOException, BoardException {
        request(new JSONObject().put("op", "control").put("action", action.name().toLowerCase(Locale.ROOT)));
    }

    private JSONObject request(final JSONObject request) throws IOException, BoardException {
        JSONObject reply = lines.request(request, TIMEOUT);
        if (reply.optBoolean("ok")) {
            return reply;
        }
        JSONObject error = reply.optJSONObject("error");
        if (error == null) {
            throw new BoardException(BoardException.VERSION_MISMATCH,
                    "This PyVSM is too old for Board Link " + VERSION + ". Version 0.2 or newer is needed.");
        }
        throw new BoardException(error.optString("code"), error.optString("message"));
    }

    @Override
    public void close() throws IOException {
        lines.close();
    }

    /**
     * Sends a JSON object per line and reads one for each.
     */
    static final class JsonLines implements AutoCloseable {
        private static final int MAX_LINE = 1 << 24;

        private final Transport transport;
        private final java.io.ByteArrayOutputStream pending = new java.io.ByteArrayOutputStream();

        JsonLines(final Transport transport) {
            this.transport = transport;
        }

        JSONObject request(final JSONObject request, final int timeoutMillis) throws IOException {
            transport.write((request + "\n").getBytes(StandardCharsets.UTF_8));
            long end = System.nanoTime() + timeoutMillis * 1_000_000L;
            while (System.nanoTime() < end) {
                byte[] data = transport.read(500);
                for (int i = 0; i < data.length; i++) {
                    if (data[i] == '\n') {
                        pending.write(data, 0, i);
                        String line = pending.toString(StandardCharsets.UTF_8);
                        pending.reset();
                        pending.write(data, i + 1, data.length - i - 1);
                        return parse(line);
                    }
                }
                pending.write(data, 0, data.length);
                if (pending.size() > MAX_LINE) {
                    throw new IOException("The answer of the server is too long");
                }
            }
            throw new EOFException("The simulator doesn't answer");
        }

        private static JSONObject parse(final String line) throws IOException {
            try {
                return new JSONObject(line);
            } catch (JSONException e) {
                throw new IOException("The server doesn't answer with JSON", e);
            }
        }

        @Override
        public void close() throws IOException {
            transport.close();
        }
    }
}
