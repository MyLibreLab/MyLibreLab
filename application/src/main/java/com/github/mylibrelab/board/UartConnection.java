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

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * A connection to a board with its own firmware which exchanges text lines. The meaning of the
 * lines
 * is part of the description, so it is the same as in the simulator.
 */
final class UartConnection implements BoardConnection {

    private static final int MAX_LINE = 4096;
    private static final long SILENCE = 5_000_000_000L;

    private final Transport transport;
    private final BoardDescription description;
    private final Map<String, JSONObject> fields = new LinkedHashMap<>();
    private final Map<String, Object> inputs = new HashMap<>();
    private final Map<String, Object> values = new LinkedHashMap<>();
    private final List<Signal> unavailable = new ArrayList<>();
    private final java.io.ByteArrayOutputStream line = new java.io.ByteArrayOutputStream();
    private final long opened = System.nanoTime();
    private long lastLine = opened;
    private long lastPoll = opened - (1L << 60);

    UartConnection(final Transport transport, final BoardDescription description) throws BoardException {
        this.transport = transport;
        this.description = description;
        for (Signal signal : description.getSignals()) {
            JSONObject uart = signal.getUart();
            if (uart == null) {
                unavailable.add(signal);
            } else if (signal.isInput()) {
                Object initial = signal.getInitial();
                if (initial != null) {
                    inputs.put(signal.getName(), initial);
                }
            } else if (uart.has("uart")) {
                fields.put(signal.getName(), uart.getJSONObject("uart"));
            }
        }
        if (unavailable.size() == description.getSignals().size()) {
            throw new BoardException(BoardException.SETTINGS,
                    "The description has no signals for the UART. Read it from a simulator whose profile maps the lines of the firmware.");
        }
    }

    @Override
    public BoardDescription getDescription() {
        return description;
    }

    @Override
    public List<Signal> getUnavailable() {
        return unavailable;
    }

    @Override
    public State exchange(final Map<String, Object> changed) throws IOException, BoardException {
        poll();
        inputs.putAll(changed);
        sendCommands(changed);
        byte[] data = transport.read(1);
        receive(data);
        Map<String, Object> result = new LinkedHashMap<>(values);
        for (Signal signal : description.getSignals()) {
            JSONObject uart = signal.isInput() ? null : signal.getUart();
            if (uart != null && uart.has("uart_bytes")) {
                result.put(signal.getName(), data);
            } else if (uart != null && uart.has("rules")) {
                result.put(signal.getName(), UartMapping.applyRules(uart.getJSONArray("rules"), values));
            }
        }
        if (!fields.isEmpty() && System.nanoTime() - lastLine > SILENCE) {
            lastLine = System.nanoTime();
            throw new IOException(
                    "The board sends no lines which match the description. Check the firmware and the baud rate.");
        }
        return new State(result, (System.nanoTime() - opened) / 1e9, "");
    }

    /** Asks a firmware which doesn't send its values on its own. */
    private void poll() throws IOException {
        long now = System.nanoTime();
        String poll = description.getUart().optString("poll");
        if (!poll.isEmpty() && now - lastPoll >= description.getUart().optDouble("poll_s", 0) * 1e9) {
            lastPoll = now;
            transport.write(poll.getBytes(StandardCharsets.US_ASCII));
        }
    }

    private void sendCommands(final Map<String, Object> changed) throws IOException {
        java.io.ByteArrayOutputStream commands = new java.io.ByteArrayOutputStream();
        for (Signal signal : description.getSignals()) {
            if (signal.isInput() && changed.containsKey(signal.getName()) && signal.getUart() != null) {
                append(commands, signal.getUart().getJSONArray("sinks"), changed.get(signal.getName()));
            }
        }
        if (commands.size() > 0) {
            transport.write(commands.toByteArray());
        }
    }

    private void append(final java.io.ByteArrayOutputStream commands, final JSONArray sinks, final Object value) {
        for (int i = 0; i < sinks.length(); i++) {
            JSONObject sink = sinks.getJSONObject(i);
            if (sink.has("map")) {
                JSONArray mapped = sink.getJSONObject("map").optJSONArray(String.valueOf(value));
                if (mapped != null) {
                    append(commands, mapped, value);
                }
            } else if (sink.has("uart_bytes")) {
                commands.writeBytes((byte[]) value);
            } else {
                Object item = sink.has("mask") ? (Object) (((Number) value).intValue() & sink.getInt("mask")) : value;
                commands.writeBytes(UartMapping.formatCommand(sink.getString("uart"), item, inputs,
                        sink.optDouble("scale", 1.0)).getBytes(StandardCharsets.US_ASCII));
            }
        }
    }

    private void receive(final byte[] data) {
        for (byte value : data) {
            if (value == '\n') {
                parse(line.toString(StandardCharsets.US_ASCII));
                line.reset();
            } else if (line.size() < MAX_LINE) {
                line.write(value);
            } else {
                line.reset();
            }
        }
    }

    private void parse(final String text) {
        Map<String, Object> parsed = UartMapping.parseLine(
                description.getUart().has("line") ? description.getUart().getJSONObject("line") : new JSONObject(),
                fields, text);
        if (parsed == null) {
            return;
        }
        lastLine = System.nanoTime();
        values.putAll(parsed);
        for (Signal signal : description.getSignals()) {
            if (!signal.isInput() && signal.getUart() != null && signal.getUart().has("uart_line")) {
                values.put(signal.getName(), text.trim());
            }
        }
    }

    @Override
    public void close() throws IOException {
        transport.close();
    }
}
