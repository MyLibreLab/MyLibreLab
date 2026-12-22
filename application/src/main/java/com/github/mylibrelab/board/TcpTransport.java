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

import java.io.EOFException;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.Arrays;

/**
 * A serial port offered over the network, for example by PyVSM or ser2net.
 */
final class TcpTransport implements Transport {

    private static final int CONNECT_TIMEOUT = 3000;

    private final Socket socket = new Socket();
    private final byte[] buffer = new byte[4096];

    TcpTransport(final String host, final int port) throws IOException {
        try {
            socket.connect(new InetSocketAddress(host, port), CONNECT_TIMEOUT);
            socket.setTcpNoDelay(true);
        } catch (IOException e) {
            socket.close();
            throw new IOException("There is no connection to " + host + ":" + port + " (" + e.getMessage() + ")", e);
        }
    }

    @Override
    public void write(final byte[] data) throws IOException {
        socket.getOutputStream().write(data);
    }

    @Override
    public byte[] read(final int timeoutMillis) throws IOException {
        socket.setSoTimeout(Math.max(1, timeoutMillis));
        try {
            int count = socket.getInputStream().read(buffer);
            if (count < 0) {
                throw new EOFException("The other side closed the connection");
            }
            return Arrays.copyOf(buffer, count);
        } catch (SocketTimeoutException e) {
            return new byte[0];
        }
    }

    @Override
    public void close() throws IOException {
        socket.close();
    }
}
