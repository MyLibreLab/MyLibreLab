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

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * Pure-JDK industrial protocol codecs & clients covering CAN 2.0A/B (SocketCAN 16-byte & SLCAN
 * ASCII), USBTMC bulk framing, OPC-UA NodeId/HEL framing, and RFC 6455 WebSocket instrumentation.
 */
public final class IndustrialProtocols {

    private static final int CAN_EXTENDED_FLAG = 0x80000000;

    private IndustrialProtocols() {}

    // ---------------- CAN 2.0A / 2.0B (SocketCAN + SLCAN) ----------------

    public record CanFrame(int canId, boolean extended, byte[] data) {
        public CanFrame {
            if (data == null || data.length > 8) {
                throw new IllegalArgumentException("CAN 2.0 payload length must be 0..8 bytes");
            }
            data = data.clone();
        }

        public byte[] encodeSocketCan() {
            ByteBuffer bb = ByteBuffer.allocate(16).order(ByteOrder.LITTLE_ENDIAN);
            int rawId = extended ? (canId | CAN_EXTENDED_FLAG) : (canId & 0x7FF);
            bb.putInt(rawId);
            bb.put((byte) data.length);
            bb.put((byte) 0);
            bb.put((byte) 0);
            bb.put((byte) 0);
            bb.put(data);
            return bb.array();
        }

        public static CanFrame decodeSocketCan(final byte[] frame16) {
            if (frame16 == null || frame16.length < 16) {
                throw new IllegalArgumentException("SocketCAN frame must be 16 bytes");
            }
            ByteBuffer bb = ByteBuffer.wrap(frame16).order(ByteOrder.LITTLE_ENDIAN);
            int rawId = bb.getInt();
            boolean ext = (rawId & CAN_EXTENDED_FLAG) != 0;
            int id = ext ? (rawId & 0x1FFFFFFF) : (rawId & 0x7FF);
            int dlc = Math.min(8, Byte.toUnsignedInt(bb.get()));
            bb.position(8);
            byte[] payload = new byte[dlc];
            bb.get(payload);
            return new CanFrame(id, ext, payload);
        }

        public String toSlcan() {
            StringBuilder sb = new StringBuilder();
            if (extended) {
                sb.append(String.format(Locale.ROOT, "T%08X%d", canId & 0x1FFFFFFF, data.length));
            } else {
                sb.append(String.format(Locale.ROOT, "t%03X%d", canId & 0x7FF, data.length));
            }
            for (byte b : data) {
                sb.append(String.format(Locale.ROOT, "%02X", b & 0xFF));
            }
            return sb.toString();
        }

        @Override
        public boolean equals(final Object o) {
            return o instanceof CanFrame other
                    && canId == other.canId
                    && extended == other.extended
                    && Arrays.equals(data, other.data);
        }

        @Override
        public int hashCode() {
            int h = Integer.hashCode(canId);
            h = 31 * h + Boolean.hashCode(extended);
            return 31 * h + Arrays.hashCode(data);
        }

        @Override
        public String toString() {
            return toSlcan();
        }
    }

    // ---------------- USBTMC Bulk Framing (USB Test & Measurement Class) ----------------

    public static byte[] encodeUsbtmcDevDepMsgOut(final int bTag, final byte[] payload, final boolean eom) {
        int len = payload == null ? 0 : payload.length;
        int padded = (len + 3) & ~3;
        ByteBuffer bb = ByteBuffer.allocate(12 + padded).order(ByteOrder.LITTLE_ENDIAN);
        bb.put((byte) 1); // DEV_DEP_MSG_OUT
        bb.put((byte) (bTag & 0xFF));
        bb.put((byte) ((~bTag) & 0xFF));
        bb.put((byte) 0);
        bb.putInt(len);
        bb.put((byte) (eom ? 1 : 0));
        bb.put((byte) 0);
        bb.put((byte) 0);
        bb.put((byte) 0);
        if (payload != null) {
            bb.put(payload);
        }
        return bb.array();
    }

    public static int decodeUsbtmcPayloadLength(final byte[] packet) {
        if (packet == null || packet.length < 12) {
            throw new IllegalArgumentException("USBTMC header requires at least 12 bytes");
        }
        ByteBuffer bb = ByteBuffer.wrap(packet).order(ByteOrder.LITTLE_ENDIAN);
        return bb.getInt(4);
    }

    // ---------------- OPC-UA NodeId & Binary HEL Message ----------------

    public record OpcUaNodeId(int namespaceIndex, char identifierType, String identifier) {
        public static OpcUaNodeId parse(final String text) {
            if (text == null || text.isBlank()) {
                throw new IllegalArgumentException("Empty OPC-UA NodeId");
            }
            int ns = 0;
            String rest = text.trim();
            if (rest.startsWith("ns=")) {
                int semi = rest.indexOf(';');
                if (semi < 0) {
                    throw new IllegalArgumentException("Missing ';' in NodeId: " + text);
                }
                ns = Integer.parseInt(rest.substring(3, semi));
                rest = rest.substring(semi + 1);
            }
            if (rest.length() < 3 || rest.charAt(1) != '=') {
                throw new IllegalArgumentException("Invalid NodeId identifier: " + text);
            }
            return new OpcUaNodeId(ns, rest.charAt(0), rest.substring(2));
        }

        public String format() {
            return "ns=" + namespaceIndex + ";" + identifierType + "=" + identifier;
        }
    }

    public static byte[] buildOpcUaHello(final String endpointUrl) {
        byte[] urlBytes = endpointUrl.getBytes(StandardCharsets.UTF_8);
        int totalSize = 32 + urlBytes.length;
        ByteBuffer bb = ByteBuffer.allocate(totalSize).order(ByteOrder.LITTLE_ENDIAN);
        bb.put((byte) 'H').put((byte) 'E').put((byte) 'L').put((byte) 'F');
        bb.putInt(totalSize);
        bb.putInt(0); // ProtocolVersion
        bb.putInt(65536); // ReceiveBufferSize
        bb.putInt(65536); // SendBufferSize
        bb.putInt(0); // MaxMessageSize (unlimited)
        bb.putInt(0); // MaxChunkCount
        bb.putInt(urlBytes.length);
        bb.put(urlBytes);
        return bb.array();
    }

    // ---------------- RFC 6455 WebSocket Instrument Client ----------------

    public static final class WebSocketSession implements AutoCloseable {
        private final WebSocket ws;
        private final BlockingQueue<String> inbox = new LinkedBlockingQueue<>();

        private WebSocketSession(final URI uri, final Duration timeout) {
            HttpClient client = HttpClient.newBuilder().connectTimeout(timeout).build();
            StringBuilder partial = new StringBuilder();
            WebSocket.Listener listener = new WebSocket.Listener() {
                @Override
                public CompletionStage<?> onText(final WebSocket socket, final CharSequence data, final boolean last) {
                    partial.append(data);
                    if (last) {
                        inbox.add(partial.toString());
                        partial.setLength(0);
                    }
                    socket.request(1);
                    return CompletableFuture.completedFuture(null);
                }
            };
            this.ws = client.newWebSocketBuilder()
                    .connectTimeout(timeout)
                    .buildAsync(uri, listener)
                    .join();
        }

        public static WebSocketSession connect(final String wsUri, final int timeoutMs) {
            return new WebSocketSession(URI.create(wsUri), Duration.ofMillis(Math.max(100, timeoutMs)));
        }

        public void sendText(final String text) {
            ws.sendText(text, true).join();
        }

        public String pollText(final long timeoutMs) throws InterruptedException {
            return inbox.poll(timeoutMs, TimeUnit.MILLISECONDS);
        }

        @Override
        public void close() {
            ws.sendClose(WebSocket.NORMAL_CLOSURE, "bye").join();
        }
    }
}
