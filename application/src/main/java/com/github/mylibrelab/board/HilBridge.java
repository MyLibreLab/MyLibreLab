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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;

import VisualLogic.ExternalIF;
import VisualLogic.variables.VSBoolean;
import VisualLogic.variables.VSDouble;
import VisualLogic.variables.VSInteger;
import VisualLogic.variables.VSObject;
import VisualLogic.variables.VSString;

/**
 * The connection of the elements "PyVSM HIL Bridge" and "PyVSM CHA-102WR HIL", whose pins are
 * fixed.
 *
 * <p>
 * New diagrams use the Board element, which takes its pins from the description of the board. These
 * elements remain for existing diagrams. They work with PyVSM 0.1 as well.
 */
public final class HilBridge {

    private static final int MIN_INTERVAL = 20;

    private final JSONArray signals = new JSONArray();
    private final Map<Integer, String> names = new LinkedHashMap<>();
    private final Map<Integer, VSObject> outputs = new LinkedHashMap<>();
    private final VSBoolean connected = new VSBoolean(false);
    private int connectedPin;
    private BoardClient client;

    /**
     * Adds an output of the element.
     *
     * @param pin the number of the pin.
     * @param signal the name of the signal.
     * @param initial the value before the connection exists.
     */
    public HilBridge output(final int pin, final String signal, final Object initial) {
        names.put(pin, signal);
        String type;
        if (initial instanceof Boolean) {
            outputs.put(pin, new VSBoolean((Boolean) initial));
            type = "bool";
        } else if (initial instanceof Integer) {
            outputs.put(pin, new VSInteger((Integer) initial));
            type = "int";
        } else if (initial instanceof Double) {
            outputs.put(pin, new VSDouble((Double) initial));
            type = "float";
        } else {
            outputs.put(pin, new VSString((String) initial));
            type = "string";
        }
        signals.put(new JSONObject().put("name", signal).put("direction", "out").put("type", type));
        return this;
    }

    /**
     * Adds a value written by the element.
     *
     * @param signal the name of the signal.
     * @param type the type in the protocol: bool, int, float or string.
     */
    public HilBridge input(final String signal, final String type) {
        signals.put(new JSONObject().put("name", signal).put("direction", "in").put("type", type));
        return this;
    }

    /**
     * Sets the output which shows whether the connection exists.
     */
    public HilBridge connected(final int pin) {
        connectedPin = pin;
        return this;
    }

    public void initOutputPins(final ExternalIF element) {
        outputs.forEach(element::setPinOutputReference);
        element.setPinOutputReference(connectedPin, connected);
    }

    /**
     * Connects to the server.
     */
    public void start(final ExternalIF element, final String host, final int port, final int interval) {
        stop();
        try {
            BoardDescription description = BoardDescription
                    .parse(new JSONObject().put("format", "board-link-description/1").put("signals", signals)
                            .toString());
            client = new BoardClient(BoardConnector.withLegacyProtocol(host, port, description),
                    Math.max(MIN_INTERVAL, interval));
            connected.setValue(false);
            element.jNotifyMeForClock();
        } catch (BoardException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Starts the exchange. Values written before are sent first.
     */
    public void open() {
        client.start();
    }

    public void stop() {
        if (client != null) {
            client.close();
            client = null;
        }
    }

    /**
     * Writes a value.
     */
    public void write(final String signal, final Object value) {
        if (client != null) {
            client.write(signal, value);
        }
    }

    /**
     * Publishes the latest values. It is called by the thread of the diagram.
     *
     * @return the pins which have changed.
     */
    public List<Integer> processClock(final ExternalIF element) {
        List<Integer> changed = new ArrayList<>();
        if (client == null) {
            return changed;
        }
        BoardClient.Snapshot state = client.poll();
        if (state.isConnected()) {
            for (Map.Entry<Integer, VSObject> entry : outputs.entrySet()) {
                if (set(entry.getValue(), state.getValues().get(names.get(entry.getKey())))) {
                    changed.add(entry.getKey());
                }
            }
        }
        if (connected.getValue() != state.isConnected()) {
            connected.setValue(state.isConnected());
            changed.add(connectedPin);
        }
        changed.forEach(element::notifyPin);
        return changed;
    }

    public boolean isConnected() {
        return connected.getValue();
    }

    public VSObject getOutput(final int pin) {
        return outputs.get(pin);
    }

    private static boolean set(final VSObject target, final Object value) {
        if (target instanceof VSBoolean && value instanceof Boolean && !value.equals(((VSBoolean) target).getValue())) {
            ((VSBoolean) target).setValue((Boolean) value);
        } else if (target instanceof VSInteger && value instanceof Integer
                && !value.equals(((VSInteger) target).getValue())) {
            ((VSInteger) target).setValue((Integer) value);
        } else if (target instanceof VSDouble && value instanceof Double
                && !value.equals(((VSDouble) target).getValue())) {
            ((VSDouble) target).setValue((Double) value);
        } else if (target instanceof VSString && value instanceof String
                && !value.equals(((VSString) target).getValue())) {
            ((VSString) target).setValue((String) value);
        } else {
            return false;
        }
        return true;
    }
}
