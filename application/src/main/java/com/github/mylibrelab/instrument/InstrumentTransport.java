/*
 * Copyright (C) 2026 MyLibreLab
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

package com.github.mylibrelab.instrument;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;

/**
 * Unified off-EDT instrument transport contract supporting {@code tcpip://} and {@code serial://}
 * endpoints without proprietary VISA dependencies.
 */
public interface InstrumentTransport extends AutoCloseable {

    String getUri();

    boolean isOpen();

    void write(byte[] data) throws IOException;

    default void writeLine(final String command) throws IOException {
        String payload = command.endsWith("\n") ? command : command + "\n";
        write(payload.getBytes(StandardCharsets.UTF_8));
    }

    String readLine(int timeoutMs) throws IOException;

    default String query(final String command, final int timeoutMs) throws IOException {
        writeLine(command);
        return readLine(timeoutMs);
    }

    @Override
    void close() throws IOException;

    /**
     * Structured instrument communication error carrying a numeric error code suitable for
     * {@code VSError} propagation.
     */
    class InstrumentException extends IOException {
        public static final int CODE_TIMEOUT = -1073807339;
        public static final int CODE_CONNECT = -1073807343;
        public static final int CODE_PROTOCOL = -1073807298;

        private final int errorCode;

        public InstrumentException(final int errorCode, final String message) {
            super(message);
            this.errorCode = errorCode;
        }

        public InstrumentException(final int errorCode, final String message, final Throwable cause) {
            super(message, cause);
            this.errorCode = errorCode;
        }

        public int getErrorCode() {
            return errorCode;
        }
    }

    /**
     * Parsed instrument URI ({@code tcpip://host:port} or {@code serial://COM3?baud=115200}).
     */
    record Endpoint(String scheme, String host, int port, int baudRate) {
        public static Endpoint parse(final String rawUri) {
            URI uri = URI.create(rawUri.trim());
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(java.util.Locale.ROOT);
            String host = uri.getHost() != null ? uri.getHost() : uri.getSchemeSpecificPart();
            if (host != null && host.startsWith("//")) {
                host = host.substring(2);
            }
            int qIdx = host != null ? host.indexOf('?') : -1;
            if (qIdx >= 0) {
                host = host.substring(0, qIdx);
            }
            int port = uri.getPort() > 0 ? uri.getPort() : 5025;
            int baud = parseBaud(uri.getQuery());
            return new Endpoint(scheme, host == null ? "" : host, port, baud);
        }

        private static int parseBaud(final String query) {
            if (query == null || query.isEmpty()) {
                return 9600;
            }
            for (String part : query.split("&")) {
                String[] kv = part.split("=", 2);
                if (kv.length == 2 && "baud".equalsIgnoreCase(kv[0])) {
                    return Integer.parseInt(kv[1].trim());
                }
            }
            return 9600;
        }
    }
}
