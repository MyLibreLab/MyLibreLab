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

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.jetbrains.annotations.Nullable;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * The signals of a circuit in SimulIDE and how they are connected.
 *
 * <p>
 * They come from the same file {@code <circuit>.link.json} as for PyVSM, so one file can describe
 * both circuits. Without this file they are the connected pins, switches, potentiometers and
 * probes.
 */
final class SimulideProfile {

    private static final String FORMAT = "board-link-profile/1";
    private static final int DEFAULT_BAUD = 57600;
    /** Half of the supply of the boards. */
    private static final double THRESHOLD = 2.5;

    private static final String FORMAT_KEY = "format";
    private static final String SIGNALS = "signals";
    private static final String NAME = "name";
    private static final String VALUE = "value";
    private static final String DIRECTION = "direction";
    private static final String TYPE = "type";
    private static final String INITIAL = "initial";
    private static final String TEXT = "description";
    private static final String SOURCE = "source";
    private static final String SINK = "sink";
    private static final String UART = "uart";
    private static final String UART_BYTES = "uart_bytes";
    private static final String PARAM = "param";
    private static final String PROBE = "probe";
    private static final String PIN = "pin";
    private static final String PWM = "pwm";
    private static final String MODE = "mode";
    private static final String MAP = "map";
    private static final String BIT = "bit";
    private static final String BOOL = "bool";
    private static final String FLOAT = "float";
    private static final String BYTES = "bytes";

    /** Turns a value into a command for the bridge. */
    @FunctionalInterface
    private interface Writer {
        /** Returns what is written, so that a later value can replace it, and the command. */
        String[] command(Object value);
    }

    private final SimulideCircuit circuit;
    private final BoardDescription description;
    private final int baud;
    private final Map<String, Integer> measured = new LinkedHashMap<>();
    private final List<Integer> pulses = new ArrayList<>();
    private final Map<String, JSONArray> sinks = new LinkedHashMap<>();
    private final Map<String, Writer> writers = new HashMap<>();
    private final int resetPin;

    private SimulideProfile(final JSONObject data, final SimulideCircuit circuit) throws BoardException {
        this.circuit = circuit;
        if (!FORMAT.equals(data.optString(FORMAT_KEY))) {
            throw wrong("unknown format \"" + data.optString(FORMAT_KEY) + "\", expected " + FORMAT);
        }
        SimulideCircuit.Board board = circuit.getBoard();
        String wanted = data.optString("board", board.id);
        if (!wanted.equals(board.id)) {
            throw wrong("it is for the board " + wanted + ", but the circuit contains an " + board.title);
        }
        JSONArray signals = new JSONArray();
        JSONArray items = data.getJSONArray(SIGNALS);
        for (int i = 0; i < items.length(); i++) {
            signals.put(signal(items.getJSONObject(i)));
        }
        JSONObject uart = data.optJSONObject(UART);
        baud = uart == null ? DEFAULT_BAUD : uart.optInt("baud", DEFAULT_BAUD);
        JSONObject json = new JSONObject().put(FORMAT_KEY, "board-link-description/1")
                .put("title", data.optString("title"))
                .put("board", new JSONObject().put("id", board.id).put(NAME, board.title)).put(SIGNALS, signals);
        if (uart != null) {
            json.put(UART, uart);
        }
        description = new BoardDescription(json);
        resetPin = circuit.drivePin("RST");
    }

    /**
     * Reads or derives the signals and prepares the circuit for them.
     *
     * @param file the circuit.
     * @param circuit its content.
     */
    static SimulideProfile load(final File file, final SimulideCircuit circuit) throws BoardException {
        String name = file.getName();
        File profile = new File(file.getAbsoluteFile().getParentFile(),
                name.substring(0, name.lastIndexOf('.')) + ".link.json");
        try {
            return new SimulideProfile(
                    profile.isFile() ? new JSONObject(Files.readString(profile.toPath())) : derive(circuit), circuit);
        } catch (IOException e) {
            throw new BoardException(BoardException.SIMULATOR, "The file " + profile + " can't be read.");
        } catch (JSONException e) {
            throw wrong(e.getMessage());
        } catch (BoardException e) {
            throw new BoardException(e.getCode(), profile.isFile() ? profile.getName() + ": " + e.getMessage()
                    : e.getMessage());
        }
    }

    private static BoardException wrong(final String reason) {
        return new BoardException(BoardException.SIMULATOR, "The description of the signals is wrong: " + reason + ".");
    }

    private static JSONObject derive(final SimulideCircuit circuit) {
        JSONArray signals = new JSONArray();
        for (String pin : circuit.wiredPins()) {
            if (!Set.of("D0", "D1").contains(pin)) {
                signals.put(item(pin, "out", BOOL, "Level of " + pin).put(SOURCE, new JSONObject().put(PIN, pin)));
            }
        }
        for (String label : circuit.labels("Switch", "Push")) {
            signals.put(item(label, "in", BOOL, "Switch " + label + " closed").put(INITIAL, false).put(SINK,
                    new JSONObject().put(PARAM, label + ".closed")));
        }
        for (String label : circuit.labels("Potentiometer")) {
            signals.put(item(label, "in", FLOAT, "Position of " + label).put("min", 0).put("max", 1).put(INITIAL, 0.5)
                    .put(SINK, new JSONObject().put(PARAM, label + ".alpha")));
        }
        for (String label : circuit.labels("Probe")) {
            signals.put(item(label, "out", FLOAT, "Voltage of probe " + label).put("unit", "V").put(SOURCE,
                    new JSONObject().put(PROBE, label)));
        }
        signals.put(item("uart.tx", "out", BYTES, "Bytes sent by the board").put(SOURCE,
                new JSONObject().put(UART_BYTES, true)));
        signals.put(item("uart.rx", "in", BYTES, "Bytes received by the board").put(SINK,
                new JSONObject().put(UART_BYTES, true)));
        return new JSONObject().put(FORMAT_KEY, FORMAT).put(SIGNALS, signals);
    }

    private static JSONObject item(final String name, final String direction, final String type, final String text) {
        return new JSONObject().put(NAME, name).put(DIRECTION, direction).put(TYPE, type).put(TEXT, text);
    }

    // ------------------------------------------------------------------------- signals

    private JSONObject signal(final JSONObject item) throws BoardException {
        JSONObject signal = new JSONObject();
        for (String key : new String[] {NAME, DIRECTION, TYPE, "unit", "min", "max", INITIAL, TEXT, MODE}) {
            if (item.has(key)) {
                signal.put(key, item.get(key));
            }
        }
        Signal checked = new Signal(signal);
        if (checked.isInput()) {
            input(checked, item, signal);
        } else {
            output(checked, item.optJSONObject(SOURCE), signal);
        }
        return signal;
    }

    private void output(final Signal signal, @Nullable final JSONObject source, final JSONObject json)
            throws BoardException {
        if (source == null) {
            throw wrong(signal.getName() + " has no source");
        }
        if (!json.has(INITIAL) && !"".equals(zero(signal.getType()))) {
            json.put(INITIAL, zero(signal.getType()));
        }
        if (source.has(PWM)) {
            int number = measurePin(signal, source.getString(PWM), PWM, json);
            pulses.add(number);
        } else if (source.has(PIN)) {
            String pin = source.getString(PIN);
            boolean analog = signal.getType() == Signal.Type.FLOAT && pin.toUpperCase(Locale.ROOT).startsWith("A");
            measurePin(signal, pin, analog ? "analog" : "output", json);
        } else if (source.has(PROBE)) {
            measured.put(signal.getName(), circuit.measureProbe(source.getString(PROBE)));
        } else {
            json.put(UART, uartSource(signal, source));
        }
    }

    private int measurePin(final Signal signal, final String name, final String mode, final JSONObject json)
            throws BoardException {
        String pin = name.toUpperCase(Locale.ROOT);
        int number = circuit.measurePin(pin);
        measured.put(signal.getName(), number);
        putIfMissing(json.put(PIN, pin), MODE, mode);
        return number;
    }

    private static JSONObject uartSource(final Signal signal, final JSONObject source) throws BoardException {
        if (source.has(UART)) {
            JSONObject field = new JSONObject(source.getJSONObject(UART).toString());
            putIfMissing(field, TYPE, signal.getType().name().toLowerCase(Locale.ROOT));
            return new JSONObject().put(UART, field);
        }
        for (String key : new String[] {"uart_line", UART_BYTES, "rules"}) {
            if (source.has(key)) {
                return new JSONObject().put(key, source.get(key));
            }
        }
        throw wrong(signal.getName() + " has the unknown source " + source);
    }

    private static void putIfMissing(final JSONObject json, final String key, final Object value) {
        if (!json.has(key)) {
            json.put(key, value);
        }
    }

    private static Object zero(final Signal.Type type) {
        return switch (type) {
            case BOOL -> false;
            case INT -> 0;
            case FLOAT -> 0.0;
            default -> "";
        };
    }

    private void input(final Signal signal, final JSONObject item, final JSONObject json) throws BoardException {
        JSONArray list = list(item.opt(SINK));
        sinks.put(signal.getName(), list);
        for (int i = 0; i < list.length(); i++) {
            JSONObject sink = list.getJSONObject(i);
            prepare(signal, sink, json);
            if (sink.has(MAP) && signal.getType() == Signal.Type.STRING) {
                json.put("choices", new JSONArray(sink.getJSONObject(MAP).keySet()));
            }
        }
        JSONArray uart = uartSinks(list);
        if (uart.length() > 0) {
            json.put(UART, new JSONObject().put("sinks", uart));
        }
    }

    private static JSONArray list(@Nullable final Object value) {
        if (value instanceof JSONArray) {
            return (JSONArray) value;
        }
        return value == null ? new JSONArray() : new JSONArray().put(value);
    }

    private static JSONArray uartSinks(final JSONArray sinks) {
        JSONArray result = new JSONArray();
        for (int i = 0; i < sinks.length(); i++) {
            JSONObject sink = sinks.getJSONObject(i);
            if (sink.has(MAP)) {
                JSONObject mapped = new JSONObject();
                for (String key : sink.getJSONObject(MAP).keySet()) {
                    JSONArray kept = uartSinks(list(sink.getJSONObject(MAP).get(key)));
                    if (kept.length() > 0) {
                        mapped.put(key, kept);
                    }
                }
                if (!mapped.isEmpty()) {
                    result.put(new JSONObject().put(MAP, mapped));
                }
            } else if (sink.has(UART) || sink.has(UART_BYTES)) {
                result.put(sink);
            }
        }
        return result;
    }

    private void prepare(final Signal signal, final JSONObject sink, final JSONObject json) throws BoardException {
        if (sink.has(MAP)) {
            for (String key : sink.getJSONObject(MAP).keySet()) {
                JSONArray mapped = list(sink.getJSONObject(MAP).get(key));
                for (int i = 0; i < mapped.length(); i++) {
                    prepare(signal, mapped.getJSONObject(i), json);
                }
            }
        } else if (sink.has(PARAM)) {
            writers.putIfAbsent(sink.getString(PARAM), parameter(sink.getString(PARAM)));
        } else if (sink.has(PIN)) {
            preparePin(signal, sink, json);
        } else if (!sink.has(UART) && !sink.has(UART_BYTES)) {
            throw wrong(signal.getName() + " has the unknown sink " + sink);
        }
    }

    private void preparePin(final Signal signal, final JSONObject sink, final JSONObject json) throws BoardException {
        if (signal.getType() != Signal.Type.BOOL && !sink.has(VALUE) && !sink.has(BIT)) {
            throw wrong(signal.getName() + " drives a pin, which is only possible with the type bool in SimulIDE");
        }
        String pin = sink.getString(PIN).toUpperCase(Locale.ROOT);
        int number = circuit.drivePin(pin);
        writers.putIfAbsent("pin " + pin,
                value -> new String[] {"D " + number, "D " + number + " " + (isOn(value) ? 1 : 0)});
        putIfMissing(json.put(PIN, pin), MODE, "input");
    }

    private Writer parameter(final String name) throws BoardException {
        int dot = name.lastIndexOf('.');
        if (dot <= 0) {
            throw wrong("\"" + name + "\" isn't a value of a part. Write for example SW1.closed");
        }
        String property = name.substring(dot + 1);
        SimulideCircuit.Part part = circuit.link(name.substring(0, dot));
        String link = String.valueOf(part.link);
        if ("closed".equals(property) && "Switch".equals(part.type)) {
            boolean inverted = "true".equals(part.get("Norm_Close"));
            return value -> new String[] {"V " + link, "V " + link + " " + (isOn(value) == inverted ? 0 : 1)};
        }
        if ("alpha".equals(property) && "Potentiometer".equals(part.type)) {
            return value -> new String[] {"V " + link,
                    "V " + link + " " + Math.round(((Number) value).doubleValue() * 1000)};
        }
        if (!part.has(property)) {
            throw wrong("the " + part.type + " " + name.substring(0, dot) + " has no property " + property);
        }
        return value -> new String[] {"P " + link + " " + property, "P " + link + " " + property + " " + text(value)};
    }

    private static String text(final Object value) {
        return String.valueOf(value).replaceAll("[\\r\\n]", " ");
    }

    private static boolean isOn(final Object value) {
        return value instanceof Number ? ((Number) value).doubleValue() != 0 : Boolean.TRUE.equals(value);
    }

    // ------------------------------------------------------------------------- use

    BoardDescription getDescription() {
        return description;
    }

    int getBaud() {
        return baud;
    }

    int getResetPin() {
        return resetPin;
    }

    /**
     * Returns the measurements which report a duty cycle.
     */
    List<Integer> getPulses() {
        return pulses;
    }

    /**
     * Returns the values which are measured in the circuit.
     */
    Map<String, Object> read(final double[] values) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> entry : measured.entrySet()) {
            Signal signal = description.find(entry.getKey(), false);
            if (signal != null && entry.getValue() < values.length) {
                double value = values[entry.getValue()];
                result.put(entry.getKey(), switch (signal.getType()) {
                    case BOOL -> value > (pulses.contains(entry.getValue()) ? 0 : THRESHOLD);
                    case INT -> (int) Math.round(value);
                    default -> value;
                });
            }
        }
        return result;
    }

    /**
     * Collects the commands for a value.
     *
     * @param name the input.
     * @param value the value.
     * @param commands gets the commands. Their keys tell which later command replaces them.
     */
    void write(final String name, final Object value, final Map<String, String> commands) {
        JSONArray list = sinks.get(name);
        if (list != null) {
            write(list, value, commands);
        }
    }

    private void write(final JSONArray list, final Object value, final Map<String, String> commands) {
        for (int i = 0; i < list.length(); i++) {
            JSONObject sink = list.getJSONObject(i);
            if (sink.has(MAP)) {
                Object mapped = sink.getJSONObject(MAP).opt(String.valueOf(value));
                write(list(mapped), value, commands);
                continue;
            }
            Writer writer = writers.get(sink.has(PARAM) ? sink.getString(PARAM)
                    : "pin " + sink.optString(PIN).toUpperCase(Locale.ROOT));
            if (writer != null) {
                Object used = sink.has(VALUE) ? sink.get(VALUE) : value;
                if (sink.has(BIT)) {
                    used = (((Number) value).intValue() >> sink.getInt(BIT) & 1) != 0;
                }
                String[] command = writer.command(used);
                commands.put(command[0], command[1]);
            }
        }
    }

    /**
     * Collects the commands for the initial values.
     */
    void writeInitial(final Map<String, String> commands) {
        for (Signal signal : description.getSignals()) {
            if (signal.isInput() && signal.getInitial() != null) {
                write(signal.getName(), signal.getInitial(), commands);
            }
        }
    }
}
