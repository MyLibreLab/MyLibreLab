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

package com.github.mylibrelab.debug;

import java.util.Locale;

import VisualLogic.variables.VS1DBoolean;
import VisualLogic.variables.VS1DByte;
import VisualLogic.variables.VS1DDouble;
import VisualLogic.variables.VS1DInteger;
import VisualLogic.variables.VS1DString;
import VisualLogic.variables.VS2DBoolean;
import VisualLogic.variables.VS2DByte;
import VisualLogic.variables.VS2DDouble;
import VisualLogic.variables.VS2DInteger;
import VisualLogic.variables.VS2DString;
import VisualLogic.variables.VSBoolean;
import VisualLogic.variables.VSByte;
import VisualLogic.variables.VSDouble;
import VisualLogic.variables.VSInteger;
import VisualLogic.variables.VSObject;
import VisualLogic.variables.VSString;

/**
 * Formats {@link VSObject} wire payloads into concise human-readable probe strings and extracts
 * numeric values for conditional breakpoints and sparklines.
 */
public final class VSValueFormatter {

    private static final int MAX_STRING_PREVIEW = 24;
    private static final int MAX_ARRAY_PREVIEW = 3;
    private static final String TYPE_DOUBLE = "double";
    private static final String TYPE_STRING = "string";

    private VSValueFormatter() {}

    /**
     * Formatted representation of a wire value with optional numeric value.
     */
    public record FormattedValue(String display, String rawText, String typeName, double numericValue) {
        public boolean hasNumericValue() {
            return !Double.isNaN(numericValue);
        }
    }

    public static FormattedValue format(final VSObject value) {
        if (value == null) {
            return new FormattedValue("null", "null", "null", Double.NaN);
        }
        FormattedValue scalar = formatScalar(value);
        if (scalar != null) {
            return scalar;
        }
        FormattedValue array1d = format1DArray(value);
        if (array1d != null) {
            return array1d;
        }
        FormattedValue array2d = format2DArray(value);
        if (array2d != null) {
            return array2d;
        }
        String type = value.getClass().getSimpleName();
        String raw = String.valueOf(value);
        return new FormattedValue(truncate(raw, MAX_STRING_PREVIEW), raw, type, Double.NaN);
    }

    private static FormattedValue formatScalar(final VSObject value) {
        if (value instanceof VSDouble) {
            double v = ((VSDouble) value).getValue();
            return new FormattedValue(formatDouble(v), Double.toString(v), TYPE_DOUBLE, v);
        }
        if (value instanceof VSInteger) {
            int v = ((VSInteger) value).getValue();
            String text = Integer.toString(v);
            return new FormattedValue(text, text, "int", v);
        }
        if (value instanceof VSBoolean) {
            boolean v = ((VSBoolean) value).getValue();
            String text = Boolean.toString(v);
            return new FormattedValue(text, text, "bool", v ? 1.0 : 0.0);
        }
        if (value instanceof VSByte) {
            int unsigned = ((VSByte) value).getValue() & 0xFF;
            String text = String.format(Locale.ROOT, "0x%02X (%d)", unsigned, unsigned);
            return new FormattedValue(text, Integer.toString(unsigned), "byte", unsigned);
        }
        if (value instanceof VSString) {
            String raw = ((VSString) value).getValue();
            String safe = raw == null ? "" : raw;
            return new FormattedValue("\"" + truncate(safe, MAX_STRING_PREVIEW) + "\"", safe, TYPE_STRING, Double.NaN);
        }
        return null;
    }

    private static FormattedValue format1DArray(final VSObject value) {
        if (value instanceof VS1DDouble) {
            return formatDoubleArray(((VS1DDouble) value).getValues());
        }
        if (value instanceof VS1DInteger) {
            int[] arr = ((VS1DInteger) value).getValues();
            return format1D("int", arr == null ? 0 : arr.length);
        }
        if (value instanceof VS1DBoolean) {
            boolean[] arr = ((VS1DBoolean) value).getValues();
            return format1D("bool", arr == null ? 0 : arr.length);
        }
        if (value instanceof VS1DByte) {
            byte[] arr = ((VS1DByte) value).getValues();
            return format1D("byte", arr == null ? 0 : arr.length);
        }
        if (value instanceof VS1DString) {
            String[] arr = ((VS1DString) value).getValues();
            return format1D(TYPE_STRING, arr == null ? 0 : arr.length);
        }
        return null;
    }

    private static FormattedValue format2DArray(final VSObject value) {
        if (value instanceof VS2DDouble) {
            VS2DDouble m = (VS2DDouble) value;
            return format2D(TYPE_DOUBLE, m.getRows(), m.getColumns());
        }
        if (value instanceof VS2DInteger) {
            VS2DInteger m = (VS2DInteger) value;
            return format2D("int", m.getRows(), m.getColumns());
        }
        if (value instanceof VS2DBoolean) {
            VS2DBoolean m = (VS2DBoolean) value;
            return format2D("bool", m.getRows(), m.getColumns());
        }
        if (value instanceof VS2DByte) {
            VS2DByte m = (VS2DByte) value;
            return format2D("byte", m.getRows(), m.getColumns());
        }
        if (value instanceof VS2DString) {
            VS2DString m = (VS2DString) value;
            return format2D(TYPE_STRING, m.getRows(), m.getColumns());
        }
        return null;
    }

    private static FormattedValue format1D(final String elemType, final int len) {
        String s = elemType + "[" + len + "]";
        return new FormattedValue(s, s, elemType + "[]", len);
    }

    private static FormattedValue format2D(final String elemType, final int rows, final int cols) {
        String s = elemType + "[" + rows + "x" + cols + "]";
        return new FormattedValue(s, s, elemType + "[][]", (double) rows * cols);
    }

    private static FormattedValue formatDoubleArray(final double[] arr) {
        if (arr == null || arr.length == 0) {
            return new FormattedValue("double[0]", "double[0]", "double[]", 0.0);
        }
        StringBuilder sb = new StringBuilder();
        sb.append("double[").append(arr.length).append("] [");
        int shown = Math.min(arr.length, MAX_ARRAY_PREVIEW);
        for (int i = 0; i < shown; i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append(formatDouble(arr[i]));
        }
        if (arr.length > shown) {
            sb.append(", ...");
        }
        sb.append(']');
        String text = sb.toString();
        return new FormattedValue(text, text, "double[]", arr.length);
    }

    static String formatDouble(final double value) {
        if (Double.isNaN(value)) {
            return "NaN";
        }
        if (Double.isInfinite(value)) {
            return value > 0 ? "+Inf" : "-Inf";
        }
        if (value == 0.0) {
            return "0";
        }
        double abs = Math.abs(value);
        if (abs >= 1e6 || abs < 1e-3) {
            return String.format(Locale.ROOT, "%.3e", value);
        }
        if (Math.rint(value) == value) {
            return Long.toString((long) value);
        }
        return stripTrailingZeros(String.format(Locale.ROOT, "%.4g", value));
    }

    private static String stripTrailingZeros(final String formatted) {
        if (formatted.indexOf('.') < 0 || formatted.indexOf('e') >= 0 || formatted.indexOf('E') >= 0) {
            return formatted;
        }
        int end = formatted.length();
        while (end > 0 && formatted.charAt(end - 1) == '0') {
            end--;
        }
        if (end > 0 && formatted.charAt(end - 1) == '.') {
            end--;
        }
        return formatted.substring(0, end);
    }

    private static String truncate(final String s, final int maxLen) {
        if (s.length() <= maxLen) {
            return s;
        }
        return s.substring(0, maxLen - 3) + "...";
    }
}
