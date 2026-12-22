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

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jetbrains.annotations.Nullable;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Converts between signals and the text lines of a firmware.
 *
 * <p>
 * The rules are described in the section "UART lines" of the Board Link specification and are part
 * of
 * the description of a board. PyVSM applies the same rules to simulated boards.
 */
final class UartMapping {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{(\\w+)(?::(d|0?\\d*X|\\.\\dfx?))?\\}");
    private static final Pattern RULE_PLACEHOLDER = Pattern.compile("\\{(\\w+)\\}");
    private static final Pattern NUMBER = Pattern.compile("[+-]?(\\d+(\\.\\d*)?|\\.\\d+)([eE][+-]?\\d+)?");

    private UartMapping() {}

    /**
     * Replaces the placeholders of a command.
     *
     * @param template the command, for example {@code T{value:d}\n}.
     * @param value the value of the signal.
     * @param values the values of all inputs.
     * @param scale a factor for the value.
     * @return the text to send.
     */
    static String formatCommand(final String template, final Object value, final Map<String, Object> values,
            final double scale) {
        Matcher matcher = PLACEHOLDER.matcher(template);
        StringBuilder result = new StringBuilder();
        while (matcher.find()) {
            boolean own = "value".equals(matcher.group(1));
            Object item = own ? value : values.get(matcher.group(1));
            if (item == null) {
                throw new IllegalArgumentException(
                        "There is no input " + matcher.group(1) + " for the command " + template);
            }
            matcher.appendReplacement(result,
                    Matcher.quoteReplacement(format(item, matcher.group(2), own ? scale : 1.0, template)));
        }
        return matcher.appendTail(result).toString();
    }

    private static String format(final Object item, @Nullable final String spec, final double scale,
            final String template) {
        if (item instanceof String) {
            return (String) item;
        }
        double number = scale;
        if (item instanceof Number) {
            number *= ((Number) item).doubleValue();
        } else if (Boolean.FALSE.equals(item)) {
            number = 0;
        }
        if (spec == null) {
            if (item instanceof Double || scale != 1.0) {
                throw new IllegalArgumentException("The command " + template + " needs a format such as {value:d}");
            }
            return Long.toString((long) number);
        }
        if (spec.contains("f")) {
            return round(number, spec.charAt(1) - '0').toPlainString();
        }
        long rounded = (long) Math.rint(number);
        if ("d".equals(spec)) {
            return Long.toString(rounded);
        }
        String digits = Long.toString(Math.abs(rounded), 16).toUpperCase(Locale.ROOT);
        String width = spec.substring(0, spec.length() - 1);
        String sign = rounded < 0 ? "-" : "";
        int missing = (width.isEmpty() ? 0 : Integer.parseInt(width)) - digits.length() - sign.length();
        String fill = (width.startsWith("0") ? "0" : " ").repeat(Math.max(0, missing));
        return width.startsWith("0") ? sign + fill + digits : fill + sign + digits;
    }

    /** Rounds the exact binary value, as Python does. */
    @SuppressWarnings("java:S2111")
    private static BigDecimal round(final double number, final int digits) {
        return new BigDecimal(number).setScale(digits, RoundingMode.HALF_EVEN);
    }

    /**
     * Reads a line of the firmware.
     *
     * @param line the format of the lines with the keys prefix, separator and assign.
     * @param fields the fields by the name of the signal.
     * @param text the line.
     * @return the values, or null if a mandatory field is missing or invalid.
     */
    @Nullable
    static Map<String, Object> parseLine(final JSONObject line, final Map<String, JSONObject> fields,
            final String text) {
        String trimmed = text.trim();
        if (trimmed.isEmpty() || !trimmed.startsWith(line.optString("prefix"))) {
            return null;
        }
        String assign = line.optString("assign", "=");
        Map<String, String> pairs = new HashMap<>();
        for (String part : trimmed.split(Pattern.quote(line.optString("separator", ",")))) {
            int index = part.indexOf(assign);
            if (index >= 0) {
                pairs.put(part.substring(0, index).trim(), part.substring(index + assign.length()).trim());
            }
        }
        Map<String, Object> result = new LinkedHashMap<>();
        for (Map.Entry<String, JSONObject> entry : fields.entrySet()) {
            JSONObject field = entry.getValue();
            String raw = pairs.getOrDefault(field.getString("key"), field.optString("default", null));
            Object value = raw == null ? null : parseField(raw, field);
            if (value == null) {
                return null;
            }
            result.put(entry.getKey(), value);
        }
        return result;
    }

    /**
     * Converts a field of a line.
     *
     * @param text the text of the field.
     * @param field the rules for the field.
     * @return the value or null if the text is invalid.
     */
    @Nullable
    static Object parseField(final String text, final JSONObject field) {
        String raw = text;
        if (field.has("index")) {
            int index = field.getInt("index");
            raw = index < raw.length() ? raw.substring(index, index + 1) : "";
        }
        if (field.has("equals")) {
            return raw.equals(field.getString("equals"));
        }
        if (field.has("map")) {
            Object mapped = field.getJSONObject("map").opt(raw);
            return mapped instanceof BigDecimal ? (Object) ((BigDecimal) mapped).doubleValue() : mapped;
        }
        switch (field.optString("type", "string")) {
            case "bool":
                return "1".equals(raw);
            case "int":
                try {
                    return Integer.parseInt(raw, field.optInt("base", 10));
                } catch (NumberFormatException e) {
                    return null;
                }
            case "float":
                return parseNumber(raw, field);
            default:
                return raw;
        }
    }

    @Nullable
    private static Double parseNumber(final String raw, final JSONObject field) {
        if (!NUMBER.matcher(raw).matches()) {
            return null;
        }
        double scale = field.optDouble("scale", 1.0);
        double number = Double.parseDouble(raw);
        // Dividing by 10 gives the nearest decimal, multiplying by 0.1 does not.
        number = scale > 0 && scale < 1 ? number / Math.rint(1 / scale) : number * scale;
        return field.has("digits") ? round(number, field.getInt("digits")).doubleValue() : number;
    }

    /**
     * Returns the text of the first rule which matches the values.
     */
    static String applyRules(final JSONArray rules, final Map<String, Object> values) {
        for (int i = 0; i < rules.length(); i++) {
            JSONObject rule = rules.getJSONObject(i);
            if (matches(rule.optJSONObject("when"), values)) {
                Matcher matcher = RULE_PLACEHOLDER.matcher(rule.getString("text"));
                return matcher
                        .replaceAll(m -> Matcher.quoteReplacement(String.valueOf(values.getOrDefault(m.group(1), ""))));
            }
        }
        return "";
    }

    private static boolean matches(@Nullable final JSONObject when, final Map<String, Object> values) {
        if (when == null) {
            return true;
        }
        for (String name : when.keySet()) {
            Object expected = when.get(name);
            Object actual = values.get(name);
            boolean equal = expected instanceof Number && actual instanceof Number
                    ? ((Number) expected).doubleValue() == ((Number) actual).doubleValue()
                    : expected.equals(actual);
            if (!equal) {
                return false;
            }
        }
        return true;
    }
}
