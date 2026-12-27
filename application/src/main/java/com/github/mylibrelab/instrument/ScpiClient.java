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

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;

import jssc.SerialPort;
import jssc.SerialPortException;
import jssc.SerialPortTimeoutException;

/**
 * SCPI / IEEE-488.2 instrument client supporting {@code tcpip://host:port} raw sockets and
 * {@code serial://PORT?baud=115200} RS-232/USB-CDC links.
 */
public final class ScpiClient implements AutoCloseable {

    private final InstrumentTransport transport;
    private final int defaultTimeoutMs;

    public ScpiClient(final InstrumentTransport transport, final int defaultTimeoutMs) {
        this.transport = transport;
        this.defaultTimeoutMs = Math.max(50, defaultTimeoutMs);
    }

    public static ScpiClient open(final String uri, final int timeoutMs) throws IOException {
        InstrumentTransport.Endpoint ep = InstrumentTransport.Endpoint.parse(uri);
        if ("tcpip".equals(ep.scheme()) || "tcp".equals(ep.scheme())) {
            return new ScpiClient(new TcpTransport(uri, ep.host(), ep.port(), timeoutMs), timeoutMs);
        }
        if ("serial".equals(ep.scheme())) {
            return new ScpiClient(new SerialTransport(uri, ep.host(), ep.baudRate()), timeoutMs);
        }
        throw new InstrumentTransport.InstrumentException(
                InstrumentTransport.InstrumentException.CODE_PROTOCOL,
                "Unsupported instrument URI scheme: " + ep.scheme());
    }

    public String getUri() {
        return transport.getUri();
    }

    public boolean isOpen() {
        return transport.isOpen();
    }

    public void write(final String command) throws IOException {
        transport.writeLine(command);
    }

    public String query(final String command) throws IOException {
        return transport.query(command, defaultTimeoutMs);
    }

    public String identify() throws IOException {
        return query("*IDN?");
    }

    public void reset() throws IOException {
        write("*RST");
    }

    public boolean waitForOperationComplete() throws IOException {
        return "1".equals(query("*OPC?").trim());
    }

    public double queryDouble(final String command) throws IOException {
        String resp = query(command).trim();
        try {
            return Double.parseDouble(resp);
        } catch (NumberFormatException ex) {
            throw new InstrumentTransport.InstrumentException(
                    InstrumentTransport.InstrumentException.CODE_PROTOCOL,
                    "Expected numeric SCPI response, got: " + resp, ex);
        }
    }

    public double[] queryDoubleArray(final String command) throws IOException {
        String resp = query(command).trim();
        if (resp.isEmpty()) {
            return new double[0];
        }
        String[] parts = resp.split(",");
        double[] values = new double[parts.length];
        for (int i = 0; i < parts.length; i++) {
            try {
                values[i] = Double.parseDouble(parts[i].trim());
            } catch (NumberFormatException ex) {
                throw new InstrumentTransport.InstrumentException(
                        InstrumentTransport.InstrumentException.CODE_PROTOCOL,
                        "Non-numeric element in SCPI list at index " + i + ": " + parts[i], ex);
            }
        }
        return values;
    }

    @Override
    public void close() throws IOException {
        transport.close();
    }

    private static final class TcpTransport implements InstrumentTransport {
        private final String uri;
        private final Socket socket;
        private final BufferedInputStream in;
        private final OutputStream out;

        TcpTransport(final String uri, final String host, final int port, final int connectTimeoutMs)
                throws IOException {
            this.uri = uri;
            this.socket = new Socket();
            try {
                this.socket.connect(new InetSocketAddress(host, port), Math.max(50, connectTimeoutMs));
                this.socket.setTcpNoDelay(true);
                this.in = new BufferedInputStream(socket.getInputStream());
                this.out = socket.getOutputStream();
            } catch (IOException ex) {
                this.socket.close();
                throw new InstrumentException(InstrumentException.CODE_CONNECT,
                        "Failed to connect to " + host + ":" + port + ": " + ex.getMessage(), ex);
            }
        }

        @Override
        public String getUri() {
            return uri;
        }

        @Override
        public boolean isOpen() {
            return !socket.isClosed() && socket.isConnected();
        }

        @Override
        public void write(final byte[] data) throws IOException {
            out.write(data);
            out.flush();
        }

        @Override
        public String readLine(final int timeoutMs) throws IOException {
            socket.setSoTimeout(Math.max(10, timeoutMs));
            ByteArrayOutputStream buf = new ByteArrayOutputStream(128);
            try {
                int b;
                while ((b = in.read()) != -1) {
                    if (b == '\n') {
                        break;
                    }
                    if (b != '\r') {
                        buf.write(b);
                    }
                }
            } catch (SocketTimeoutException ex) {
                throw new InstrumentException(InstrumentException.CODE_TIMEOUT,
                        "Timed out reading from " + uri + " after " + timeoutMs + " ms", ex);
            }
            return buf.toString(StandardCharsets.UTF_8);
        }

        @Override
        public void close() throws IOException {
            socket.close();
        }
    }

    private static final class SerialTransport implements InstrumentTransport {
        private final String uri;
        private final SerialPort port;

        SerialTransport(final String uri, final String portName, final int baudRate) throws IOException {
            this.uri = uri;
            this.port = new SerialPort(portName);
            try {
                this.port.openPort();
                this.port.setParams(baudRate, SerialPort.DATABITS_8, SerialPort.STOPBITS_1, SerialPort.PARITY_NONE);
            } catch (SerialPortException ex) {
                throw new InstrumentException(InstrumentException.CODE_CONNECT,
                        "Failed to open serial port " + portName + ": " + ex.getMessage(), ex);
            }
        }

        @Override
        public String getUri() {
            return uri;
        }

        @Override
        public boolean isOpen() {
            return port.isOpened();
        }

        @Override
        public void write(final byte[] data) throws IOException {
            try {
                port.writeBytes(data);
            } catch (SerialPortException ex) {
                throw new InstrumentException(InstrumentException.CODE_PROTOCOL, ex.getMessage(), ex);
            }
        }

        @Override
        public String readLine(final int timeoutMs) throws IOException {
            ByteArrayOutputStream buf = new ByteArrayOutputStream(128);
            long deadline = System.nanoTime() + timeoutMs * 1_000_000L;
            try {
                while (true) {
                    int remainingMs = (int) Math.max(1L, (deadline - System.nanoTime()) / 1_000_000L);
                    byte[] one = port.readBytes(1, remainingMs);
                    if (one[0] == '\n') {
                        break;
                    }
                    if (one[0] != '\r') {
                        buf.write(one[0]);
                    }
                }
                return buf.toString(StandardCharsets.UTF_8);
            } catch (SerialPortTimeoutException ex) {
                throw new InstrumentException(InstrumentException.CODE_TIMEOUT,
                        "Serial read timeout on " + uri, ex);
            } catch (SerialPortException ex) {
                throw new InstrumentException(InstrumentException.CODE_PROTOCOL, ex.getMessage(), ex);
            }
        }

        @Override
        public void close() throws IOException {
            try {
                if (port.isOpened()) {
                    port.closePort();
                }
            } catch (SerialPortException ex) {
                throw new InstrumentException(InstrumentException.CODE_PROTOCOL, ex.getMessage(), ex);
            }
        }
    }
}
