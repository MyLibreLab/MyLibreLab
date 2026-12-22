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

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

import org.jetbrains.annotations.NotNull;

/**
 * The files of projects and elements do not declare their encoding. They have always been written
 * using the default
 * charset, which depends on the operating system and on the version of Java.
 */
public final class LegacyText {

    private LegacyText() {}

    @NotNull
    public static String decode(final byte @NotNull [] bytes) {
        try {
            return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
        } catch (final CharacterCodingException e) {
            return new String(bytes, singleByteCharset());
        }
    }

    /**
     * Encodes the text such that it can be read by {@link #decode(byte[])} and, if the default
     * charset supports all characters, by older versions of the application.
     */
    static byte @NotNull [] encode(@NotNull final String text) {
        byte[] bytes = text.getBytes(Charset.defaultCharset());
        return decode(bytes).equals(text) ? bytes : text.getBytes(StandardCharsets.UTF_8);
    }

    private static Charset singleByteCharset() {
        Charset charset = Charset.defaultCharset();
        if (StandardCharsets.UTF_8.equals(charset)) {
            // Since Java 18 the default does not depend on the operating system.
            String nativeEncoding = System.getProperty("native.encoding", "");
            if (!nativeEncoding.isEmpty() && Charset.isSupported(nativeEncoding)) {
                charset = Charset.forName(nativeEncoding);
            }
        }
        return StandardCharsets.UTF_8.equals(charset) ? Charset.forName("windows-1252") : charset;
    }
}
