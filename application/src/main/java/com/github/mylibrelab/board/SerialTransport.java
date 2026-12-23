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

import java.io.IOException;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;

import jssc.SerialPort;
import jssc.SerialPortException;

/**
 * A serial port of this computer.
 */
final class SerialTransport implements Transport {

    private final SerialPort port;

    SerialTransport(final String name, final int baud) throws IOException {
        port = new SerialPort(name);
        try {
            port.openPort();
            if (!port.setParams(baud, SerialPort.DATABITS_8, SerialPort.STOPBITS_1, SerialPort.PARITY_NONE)
                    && !isVirtual(name)) {
                port.closePort();
                throw new IOException("The port " + name + " doesn't support " + baud + " baud");
            }
        } catch (SerialPortException e) {
            throw new IOException("The port " + name + " can't be used: " + e.getExceptionType(), e);
        }
    }

    /**
     * Returns true for a pseudo terminal of Linux or macOS, for example one side of {@code socat}. It
     * has no baud rate and no control lines, therefore jSSC reports an error after setting it up.
     */
    private static boolean isVirtual(final String name) {
        try {
            return Path.of(name).toRealPath().toString().matches("/dev/(pts/\\d+|ttys\\d+)");
        } catch (IOException | InvalidPathException e) {
            return false;
        }
    }

    @Override
    public void write(final byte[] data) throws IOException {
        try {
            if (!port.writeBytes(data)) {
                throw new IOException("Writing to " + port.getPortName() + " failed");
            }
        } catch (SerialPortException e) {
            throw new IOException(e);
        }
    }

    @Override
    public byte[] read(final int timeoutMillis) throws IOException {
        long end = System.nanoTime() + timeoutMillis * 1_000_000L;
        try {
            do {
                byte[] data = port.readBytes();
                if (data != null) {
                    return data;
                }
                Thread.sleep(1);
            } while (System.nanoTime() < end);
            return new byte[0];
        } catch (SerialPortException e) {
            throw new IOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Reading was interrupted", e);
        }
    }

    @Override
    public void close() throws IOException {
        try {
            port.closePort();
        } catch (SerialPortException e) {
            throw new IOException(e);
        }
    }
}
