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
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;

/**
 * Simple UDP datagram transport for low-latency telemetry and instrument discovery.
 */
public final class UdpChannel implements AutoCloseable {

    private final DatagramSocket socket;

    public UdpChannel() throws IOException {
        this.socket = new DatagramSocket();
    }

    public UdpChannel(final int localPort) throws IOException {
        this.socket = new DatagramSocket(localPort);
    }

    public int getLocalPort() {
        return socket.getLocalPort();
    }

    public void sendText(final String host, final int port, final String text) throws IOException {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        DatagramPacket pkt = new DatagramPacket(bytes, bytes.length, InetAddress.getByName(host), port);
        socket.send(pkt);
    }

    public String receiveText(final int maxBytes, final int timeoutMs) throws IOException {
        socket.setSoTimeout(Math.max(10, timeoutMs));
        byte[] buf = new byte[Math.max(64, maxBytes)];
        DatagramPacket pkt = new DatagramPacket(buf, buf.length);
        try {
            socket.receive(pkt);
            return new String(pkt.getData(), pkt.getOffset(), pkt.getLength(), StandardCharsets.UTF_8);
        } catch (SocketTimeoutException ex) {
            throw new InstrumentTransport.InstrumentException(
                    InstrumentTransport.InstrumentException.CODE_TIMEOUT,
                    "UDP receive timed out after " + timeoutMs + " ms", ex);
        }
    }

    @Override
    public void close() {
        socket.close();
    }
}
