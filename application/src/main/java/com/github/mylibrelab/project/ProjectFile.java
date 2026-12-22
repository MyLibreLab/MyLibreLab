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

package com.github.mylibrelab.project;

import static java.nio.charset.StandardCharsets.ISO_8859_1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The content of a <code>project.myopenlab</code> file. It consists of lines <code>KEY =
 * value</code>. The case of the keys is irrelevant and the last one wins. Everything else, e.g.
 * unknown keys, line ends and spaces, is preserved.
 */
final class ProjectFile {

    static final String MAIN_VM = "MAINVM";
    static final String PROJECT_TYPE = "PROJECTTYPE";

    // One character per byte, so any content can be restored independent of its encoding.
    private final String content;

    ProjectFile(final byte @NotNull [] bytes) {
        this(new String(bytes, ISO_8859_1));
    }

    private ProjectFile(final String content) {
        this.content = content;
    }

    byte @NotNull [] toBytes() {
        return content.getBytes(ISO_8859_1);
    }

    /**
     * Returns the value of the key or an empty text if there is none.
     */
    @NotNull
    String get(@NotNull final String key) {
        int[] range = findValue(key);
        return range == null ? "" : LegacyText.decode(content.substring(range[0], range[1]).getBytes(ISO_8859_1));
    }

    @NotNull
    ProjectFile with(@NotNull final String key, @NotNull final String value) {
        String newValue = value.trim();
        if (newValue.indexOf('\n') >= 0 || newValue.indexOf('\r') >= 0) {
            throw new IllegalArgumentException("Line breaks are not supported: " + newValue);
        }
        if (newValue.equals(get(key))) {
            return this;
        }
        String encoded = new String(LegacyText.encode(newValue), ISO_8859_1);
        int[] range = findValue(key);
        if (range != null) {
            return new ProjectFile(content.substring(0, range[0]) + encoded + content.substring(range[1]));
        }
        String lineEnd = lineEnd();
        boolean isLineComplete = content.isEmpty() || isLineEnd(content.length() - 1);
        return new ProjectFile(content + (isLineComplete ? "" : lineEnd) + key + "= " + encoded + lineEnd);
    }

    /**
     * Returns the start and the end of the value without surrounding spaces.
     */
    private int @Nullable [] findValue(final String key) {
        int[] result = null;
        int lineStart = 0;
        while (lineStart < content.length()) {
            int end = lineStart;
            while (end < content.length() && !isLineEnd(end)) {
                end++;
            }
            int separator = content.indexOf('=', lineStart);
            if (separator >= 0 && separator < end
                    && content.substring(lineStart, separator).trim().equalsIgnoreCase(key)) {
                int valueStart = separator + 1;
                int valueEnd = end;
                while (valueStart < valueEnd && content.charAt(valueStart) <= ' ') {
                    valueStart++;
                }
                while (valueStart < valueEnd && content.charAt(valueEnd - 1) <= ' ') {
                    valueEnd--;
                }
                result = new int[] {valueStart, valueEnd};
            }
            lineStart = end + 1;
        }
        return result;
    }

    private boolean isLineEnd(final int index) {
        return content.charAt(index) == '\n' || content.charAt(index) == '\r';
    }

    private String lineEnd() {
        for (int i = 0; i < content.length(); i++) {
            if (isLineEnd(i)) {
                return content.startsWith("\r\n", i) ? "\r\n" : content.substring(i, i + 1);
            }
        }
        return System.lineSeparator();
    }
}
