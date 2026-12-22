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

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;

/**
 * A connection to a board with StandardFirmata or a compatible firmware.
 */
final class FirmataConnection implements BoardConnection {

    private static final int VERSION = 0xF9;
    private static final int SYSEX = 0xF0;
    private static final int SYSEX_END = 0xF7;
    private static final int PIN_MODE = 0xF4;
    private static final int DIGITAL_VALUE = 0xF5;
    private static final int DIGITAL_PORT = 0x90;
    private static final int ANALOG_VALUE = 0xE0;
    private static final int REPORT_ANALOG = 0xC0;
    private static final int REPORT_DIGITAL = 0xD0;
    private static final int CAPABILITY_QUERY = 0x6B;
    private static final int CAPABILITY_RESPONSE = 0x6C;
    private static final int ANALOG_MAPPING_QUERY = 0x69;
    private static final int ANALOG_MAPPING_RESPONSE = 0x6A;
    private static final int EXTENDED_ANALOG = 0x6F;
    private static final int FIRMWARE = 0x79;
    private static final int SAMPLING_INTERVAL = 0x7A;
    private static final int NONE = 0x7F;
    private static final String ANALOG = "analog";

    private static final int INPUT = 0;
    private static final int PULLUP = 11;
    private static final Map<String, Integer> MODES =
            Map.of("input", INPUT, "output", 1, ANALOG, 2, "pwm", 3, "pullup", PULLUP);
    private static final Map<Integer, Integer> EMPTY = Map.of();

    private static final long SECOND = 1_000_000_000L;
    private static final long BOOT_TIME = 20 * SECOND;
    private static final long QUIET_AFTER_OPEN = 5 * SECOND / 2;
    private static final long SILENCE = 5 * SECOND;
    private static final int SAMPLING_MILLIS = 20;

    private final Transport transport;
    private final BoardDescription description;
    private final long opened = System.nanoTime();
    private final ByteArrayOutputStream message = new ByteArrayOutputStream();
    private final Map<String, Object> values = new LinkedHashMap<>();
    /** The pin numbers of the signals. */
    private final Map<String, Integer> pins = new HashMap<>();
    private final int[] ports = new int[16];
    private final boolean[] knownPorts = new boolean[16];
    private boolean versionKnown;
    private boolean ready;
    private List<Map<Integer, Integer>> capabilities;
    private byte[] analogChannels;
    private long lastReceived = opened;
    private long lastQuery = opened;

    /**
     * Connects to the firmware and sets the modes of the pins.
     *
     * @param transport the connection, which is closed if this fails.
     * @param description the pins, see {@link BoardDescription#ofPins(String)}.
     * @param restarts true if opening the connection restarts the board, as an Arduino does.
     */
    FirmataConnection(final Transport transport, final BoardDescription description, final boolean restarts)
            throws IOException, BoardException {
        this.transport = transport;
        this.description = description;
        try {
            if (description.getSignals().isEmpty()) {
                throw new BoardException(BoardException.SETTINGS,
                        "Firmata needs a list of pins, for example \"led: D13 output\".");
            }
            greet(restarts);
            configure();
        } catch (IOException | BoardException | RuntimeException e) {
            transport.close();
            throw e;
        }
    }

    private void greet(final boolean restarts) throws IOException, BoardException {
        // The boot loader of a board which has just restarted must not get any data.
        long nextQuery = opened + (restarts ? QUIET_AFTER_OPEN : 0);
        while (!versionKnown) {
            long now = System.nanoTime();
            if (now - opened > BOOT_TIME) {
                throw new BoardException(BoardException.NO_ANSWER,
                        "The board doesn't answer. Check that StandardFirmata is installed and the baud rate is 57600.");
            }
            if (now >= nextQuery) {
                nextQuery = now + SECOND;
                send(VERSION);
            }
            receive(50);
        }
        send(SYSEX, CAPABILITY_QUERY, SYSEX_END, SYSEX, ANALOG_MAPPING_QUERY, SYSEX_END);
        long asked = System.nanoTime();
        while (capabilities == null || analogChannels == null) {
            if (System.nanoTime() - asked > SILENCE * 2) {
                throw new BoardException(BoardException.NO_ANSWER, "The firmware doesn't describe its pins.");
            }
            receive(50);
        }
        ready = true;
    }

    private void configure() throws IOException, BoardException {
        send(SYSEX, SAMPLING_INTERVAL, SAMPLING_MILLIS & 0x7F, SAMPLING_MILLIS >> 7, SYSEX_END);
        TreeSet<Integer> inputPorts = new TreeSet<>();
        for (Signal signal : description.getSignals()) {
            int pin = pinNumber(signal.getPin());
            setMode(signal, pin);
            pins.put(signal.getName(), pin);
            if (ANALOG.equals(signal.getMode())) {
                send(REPORT_ANALOG | analogChannels[pin], 1);
            } else if (!signal.isInput()) {
                inputPorts.add(pin / 8);
            }
        }
        for (int port : inputPorts) {
            send(REPORT_DIGITAL | port, 1);
        }
    }

    private void setMode(final Signal signal, final int pin) throws IOException, BoardException {
        Integer mode = MODES.get(signal.getMode());
        Map<Integer, Integer> supported = pin < 0 || pin >= capabilities.size() ? EMPTY : capabilities.get(pin);
        boolean oldPullup = mode != null && mode == PULLUP && !supported.containsKey(PULLUP);
        if (mode == null || !supported.containsKey(oldPullup ? (Integer) INPUT : mode)) {
            throw new BoardException(BoardException.SETTINGS,
                    "The pin " + signal.getPin() + " of this board can't be used as " + signal.getMode() + ".");
        }
        send(PIN_MODE, pin, oldPullup ? INPUT : mode);
        if (oldPullup) {
            send(DIGITAL_VALUE, pin, 1);
        }
    }

    private int pinNumber(final String name) {
        String text = name.toUpperCase(Locale.ROOT);
        try {
            if (text.startsWith("A")) {
                int channel = Integer.parseInt(text.substring(1));
                for (int pin = 0; pin < analogChannels.length; pin++) {
                    if (analogChannels[pin] == channel) {
                        return pin;
                    }
                }
                return -1;
            }
            return Integer.parseInt(text.startsWith("D") ? text.substring(1) : text);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    @Override
    public BoardDescription getDescription() {
        return description;
    }

    @Override
    public State exchange(final Map<String, Object> inputs) throws IOException, BoardException {
        for (Map.Entry<String, Object> entry : inputs.entrySet()) {
            write(entry.getKey(), entry.getValue());
        }
        receive(1);
        long now = System.nanoTime();
        if (now - lastReceived > SILENCE) {
            throw new IOException("The board doesn't answer any more");
        }
        if (now - lastReceived > SECOND && now - lastQuery > SECOND) {
            lastQuery = now;
            send(SYSEX, FIRMWARE, SYSEX_END);
        }
        for (Signal signal : description.getSignals()) {
            Integer pin = pins.get(signal.getName());
            if (!signal.isInput() && !ANALOG.equals(signal.getMode()) && knownPorts[pin / 8]) {
                values.put(signal.getName(), (ports[pin / 8] >> pin % 8 & 1) == 1);
            }
        }
        return new State(new LinkedHashMap<>(values), (now - opened) / 1e9, "");
    }

    private void write(final String name, final Object value) throws IOException {
        int pin = pins.get(name);
        if (value instanceof Boolean) {
            send(DIGITAL_VALUE, pin, Boolean.TRUE.equals(value) ? 1 : 0);
        } else {
            int resolution = capabilities.get(pin).get(MODES.get("pwm"));
            int raw = (int) Math.rint(((Number) value).doubleValue() * ((1 << resolution) - 1));
            send(SYSEX, EXTENDED_ANALOG, pin, raw & 0x7F, raw >> 7 & 0x7F, SYSEX_END);
        }
    }

    private void send(final int... bytes) throws IOException {
        byte[] data = new byte[bytes.length];
        for (int i = 0; i < bytes.length; i++) {
            data[i] = (byte) bytes[i];
        }
        transport.write(data);
    }

    private void receive(final int timeoutMillis) throws IOException {
        byte[] data = transport.read(timeoutMillis);
        if (data.length > 0) {
            lastReceived = System.nanoTime();
        }
        for (byte item : data) {
            int value = item & 0xFF;
            if (value >= 0x80 && value != SYSEX_END) {
                message.reset();
            }
            message.write(value);
            byte[] bytes = message.toByteArray();
            int command = bytes[0] & 0xFF;
            if (command == SYSEX ? value == SYSEX_END : bytes.length == 3 || command < 0x80) {
                message.reset();
                handle(command, bytes);
            }
        }
    }

    private void handle(final int command, final byte[] bytes) throws IOException {
        if (command == VERSION) {
            if (ready) {
                throw new IOException("The board has restarted");
            }
            versionKnown = true;
        } else if (command == SYSEX && bytes.length > 2) {
            if (bytes[1] == CAPABILITY_RESPONSE) {
                capabilities = parseCapabilities(bytes);
            } else if (bytes[1] == ANALOG_MAPPING_RESPONSE) {
                analogChannels = java.util.Arrays.copyOfRange(bytes, 2, bytes.length - 1);
            }
        } else if ((command & 0xF0) == DIGITAL_PORT) {
            ports[command & 0x0F] = number(bytes);
            knownPorts[command & 0x0F] = true;
        } else if ((command & 0xF0) == ANALOG_VALUE && ready) {
            storeAnalog(command & 0x0F, number(bytes));
        }
    }

    /** Returns the 14 bits of a message with two values of 7 bits. */
    private static int number(final byte[] bytes) {
        return bytes[1] & 0x7F | (bytes[2] & 0x7F) << 7;
    }

    private void storeAnalog(final int channel, final int value) {
        for (Signal signal : description.getSignals()) {
            Integer pin = pins.get(signal.getName());
            if (pin != null && ANALOG.equals(signal.getMode()) && analogChannels[pin] == channel) {
                values.put(signal.getName(), value);
            }
        }
    }

    private static List<Map<Integer, Integer>> parseCapabilities(final byte[] bytes) {
        List<Map<Integer, Integer>> result = new ArrayList<>();
        Map<Integer, Integer> pin = new HashMap<>();
        int i = 2;
        while (i < bytes.length - 1) {
            if (bytes[i] == NONE) {
                result.add(pin);
                pin = new HashMap<>();
                i++;
            } else {
                pin.put((int) bytes[i], (int) bytes[i + 1]);
                i += 2;
            }
        }
        return result;
    }

    /**
     * Switches the outputs off and closes the connection.
     */
    @Override
    public void close() throws IOException {
        try {
            for (Signal signal : description.getSignals()) {
                if (signal.isInput()) {
                    write(signal.getName(), signal.getType() == Signal.Type.BOOL ? (Object) false : (Object) 0.0);
                }
            }
        } finally {
            transport.close();
        }
    }
}
