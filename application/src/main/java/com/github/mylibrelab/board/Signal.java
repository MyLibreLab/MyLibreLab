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
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import org.jetbrains.annotations.Nullable;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * A named value of a board, for example a pin or a field of the lines sent by the firmware.
 *
 * <p>
 * The values are of the types Boolean, Integer, Double, String and byte[].
 */
public final class Signal {

    /** The type of the values. */
    public enum Type {
        BOOL,
        INT,
        FLOAT,
        STRING,
        BYTES;

        static Type of(final String name) throws BoardException {
            for (Type type : values()) {
                if (type.name().toLowerCase(Locale.ROOT).equals(name)) {
                    return type;
                }
            }
            throw new BoardException(BoardException.SETTINGS, "Unknown type of a signal: " + name);
        }
    }

    private final String name;
    private final boolean input;
    private final Type type;
    private final JSONObject json;

    Signal(final JSONObject json) throws BoardException {
        this.json = json;
        this.name = json.optString("name");
        String direction = json.optString("direction");
        if (name.isEmpty() || !("in".equals(direction) || "out".equals(direction))) {
            throw new BoardException(BoardException.SETTINGS,
                    "A signal needs a name and the direction in or out: " + json);
        }
        this.input = "in".equals(direction);
        this.type = Type.of(json.optString("type"));
    }

    public String getName() {
        return name;
    }

    /**
     * Returns true for values which are written to the board.
     */
    public boolean isInput() {
        return input;
    }

    public Type getType() {
        return type;
    }

    public String getUnit() {
        return json.optString("unit");
    }

    public String getDescription() {
        return json.optString("description");
    }

    /**
     * Returns the pin of the board or an empty string.
     */
    public String getPin() {
        return json.optString("pin");
    }

    /**
     * Returns the use of the pin: input, pullup, output, analog or pwm.
     */
    public String getMode() {
        return json.optString("mode");
    }

    List<String> getChoices() {
        JSONArray choices = json.optJSONArray("choices");
        if (choices == null) {
            return Collections.emptyList();
        }
        List<String> result = new ArrayList<>();
        for (int i = 0; i < choices.length(); i++) {
            result.add(choices.getString(i));
        }
        return result;
    }

    /**
     * Returns how the signal is carried in the lines of the firmware, or null.
     */
    @Nullable
    JSONObject getUart() {
        return json.optJSONObject("uart");
    }

    /**
     * Returns the value after a reset, or null if it isn't known.
     */
    @Nullable
    public Object getInitial() {
        return json.isNull("initial") ? null : fromJson(json.get("initial"));
    }

    /**
     * Returns the value which stops a drive, or null if the signal has none.
     */
    @Nullable
    public Object getSafe() {
        return json.isNull("safe") ? null : fromJson(json.get("safe"));
    }

    JSONObject toJson() {
        return json;
    }

    /**
     * Returns a text for the pin of the element.
     */
    public String getLabel() {
        StringBuilder text = new StringBuilder(name);
        if (!getUnit().isEmpty()) {
            text.append(" (").append(getUnit()).append(')');
        }
        if (!getPin().isEmpty() && !getPin().equals(name)) {
            text.append(" [").append(getPin()).append(']');
        }
        if (!getDescription().isEmpty()) {
            text.append(": ").append(getDescription());
        }
        return text.toString();
    }

    /**
     * Converts a value for this signal and limits it to its range.
     *
     * @param value the value from the diagram.
     * @return the value to write.
     * @throws BoardException if the value isn't suitable.
     */
    public Object convert(final Object value) throws BoardException {
        switch (type) {
            case BOOL:
                if (value instanceof Boolean) {
                    return value;
                }
                break;
            case INT, FLOAT:
                if (value instanceof Number && Double.isFinite(((Number) value).doubleValue())) {
                    double number = ((Number) value).doubleValue();
                    number = Math.max(json.optDouble("min", Double.NEGATIVE_INFINITY), number);
                    number = Math.min(json.optDouble("max", Double.POSITIVE_INFINITY), number);
                    return type == Type.INT ? (Object) (int) number : (Object) number;
                }
                break;
            case BYTES:
                if (value instanceof byte[]) {
                    return value;
                }
                break;
            default:
                if (value instanceof String) {
                    return choice((String) value);
                }
                break;
        }
        throw new BoardException("bad_value", name + " can't have the value " + value);
    }

    private String choice(final String value) throws BoardException {
        List<String> choices = getChoices();
        if (choices.isEmpty()) {
            return value;
        }
        for (String choice : choices) {
            if (choice.equalsIgnoreCase(value)) {
                return choice;
            }
        }
        throw new BoardException("bad_value", name + " must be one of " + String.join(", ", choices));
    }

    Object fromJson(final Object value) {
        switch (type) {
            case BOOL:
                return Boolean.TRUE.equals(value);
            case INT:
                return ((Number) value).intValue();
            case FLOAT:
                return ((Number) value).doubleValue();
            case BYTES:
                return Base64.getDecoder().decode((String) value);
            default:
                return String.valueOf(value);
        }
    }

    static Object toJson(final Object value) {
        return value instanceof byte[] ? Base64.getEncoder().encodeToString((byte[]) value) : value;
    }

    @Override
    public String toString() {
        return (input ? "in " : "out ") + name;
    }
}
