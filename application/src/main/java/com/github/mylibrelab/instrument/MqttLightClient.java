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

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Lightweight zero-dependency MQTT v3.1.1 client supporting CONNECT, PUBLISH (QoS 0), SUBSCRIBE,
 * incoming PUBLISH reception, PINGREQ, and DISCONNECT.
 */
public final class MqttLightClient implements AutoCloseable {

    private static final int PKT_CONNECT = 0x10;
    private static final int PKT_CONNACK = 0x20;
    private static final int PKT_PUBLISH = 0x30;
    private static final int PKT_SUBSCRIBE = 0x82;
    private static final int PKT_SUBACK = 0x90;
    private static final int PKT_PINGREQ = 0xC0;
    private static final int PKT_DISCONNECT = 0xE0;

    private final Socket socket;
    private final DataInputStream in;
    private final DataOutputStream out;
    private final AtomicInteger packetId = new AtomicInteger(1);

    public record Message(String topic, String payload) {}

    public MqttLightClient(final String host, final int port, final String clientId, final int timeoutMs)
            throws IOException {
        this.socket = new Socket();
        this.socket.connect(new InetSocketAddress(host, port), Math.max(50, timeoutMs));
        this.socket.setSoTimeout(Math.max(50, timeoutMs));
        this.socket.setTcpNoDelay(true);
        this.in = new DataInputStream(socket.getInputStream());
        this.out = new DataOutputStream(socket.getOutputStream());
        connect(clientId);
    }

    private void connect(final String clientId) throws IOException {
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        writeMqttString(body, "MQTT");
        body.write(4); // MQTT 3.1.1
        body.write(0x02); // Clean Session
        body.write(0);
        body.write(60); // Keep Alive 60s
        writeMqttString(body, clientId == null || clientId.isBlank() ? "mylibrelab" : clientId);
        writePacket(PKT_CONNECT, body.toByteArray());

        int header = in.readUnsignedByte();
        int remLen = readRemainingLength();
        byte[] ack = new byte[remLen];
        in.readFully(ack);
        if ((header & 0xF0) != PKT_CONNACK || ack.length < 2 || ack[1] != 0) {
            throw new InstrumentTransport.InstrumentException(
                    InstrumentTransport.InstrumentException.CODE_CONNECT,
                    "MQTT CONNACK rejected with code " + (ack.length >= 2 ? ack[1] : -1));
        }
    }

    public synchronized void publish(final String topic, final String payload) throws IOException {
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        writeMqttString(body, topic);
        body.write(payload.getBytes(StandardCharsets.UTF_8));
        writePacket(PKT_PUBLISH, body.toByteArray());
    }

    public synchronized void subscribe(final String topicFilter) throws IOException {
        int id = packetId.getAndIncrement() & 0xFFFF;
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        body.write((id >>> 8) & 0xFF);
        body.write(id & 0xFF);
        writeMqttString(body, topicFilter);
        body.write(0); // QoS 0
        writePacket(PKT_SUBSCRIBE, body.toByteArray());

        int header = in.readUnsignedByte();
        int remLen = readRemainingLength();
        byte[] ack = new byte[remLen];
        in.readFully(ack);
        if ((header & 0xF0) != PKT_SUBACK) {
            throw new InstrumentTransport.InstrumentException(
                    InstrumentTransport.InstrumentException.CODE_PROTOCOL,
                    "Expected MQTT SUBACK, got 0x" + Integer.toHexString(header));
        }
    }

    public synchronized Message pollMessage(final int timeoutMs) throws IOException {
        socket.setSoTimeout(Math.max(10, timeoutMs));
        try {
            int header = in.readUnsignedByte();
            int remLen = readRemainingLength();
            byte[] body = new byte[remLen];
            in.readFully(body);
            if ((header & 0xF0) != PKT_PUBLISH || body.length < 2) {
                return null;
            }
            int topicLen = ((body[0] & 0xFF) << 8) | (body[1] & 0xFF);
            int qos = (header >>> 1) & 0x03;
            int payloadOffset = 2 + topicLen + (qos > 0 ? 2 : 0);
            String topic = new String(body, 2, topicLen, StandardCharsets.UTF_8);
            String payload = payloadOffset <= body.length
                    ? new String(body, payloadOffset, body.length - payloadOffset, StandardCharsets.UTF_8)
                    : "";
            return new Message(topic, payload);
        } catch (SocketTimeoutException ignored) {
            return null;
        }
    }

    public synchronized void ping() throws IOException {
        writePacket(PKT_PINGREQ, new byte[0]);
    }

    @Override
    public synchronized void close() throws IOException {
        try {
            if (!socket.isClosed()) {
                writePacket(PKT_DISCONNECT, new byte[0]);
            }
        } catch (IOException ignored) {
            // Best-effort disconnect before closing socket.
        } finally {
            socket.close();
        }
    }

    private void writePacket(final int headerByte, final byte[] payload) throws IOException {
        out.writeByte(headerByte);
        int len = payload.length;
        do {
            int digit = len & 0x7F;
            len >>>= 7;
            if (len > 0) {
                digit |= 0x80;
            }
            out.writeByte(digit);
        } while (len > 0);
        out.write(payload);
        out.flush();
    }

    private int readRemainingLength() throws IOException {
        int multiplier = 1;
        int value = 0;
        int encoded;
        do {
            encoded = in.readUnsignedByte();
            value += (encoded & 0x7F) * multiplier;
            multiplier *= 128;
        } while ((encoded & 0x80) != 0);
        return value;
    }

    private static void writeMqttString(final ByteArrayOutputStream out, final String s) throws IOException {
        byte[] bytes = s.getBytes(StandardCharsets.UTF_8);
        out.write((bytes.length >>> 8) & 0xFF);
        out.write(bytes.length & 0xFF);
        out.write(bytes);
    }
}
