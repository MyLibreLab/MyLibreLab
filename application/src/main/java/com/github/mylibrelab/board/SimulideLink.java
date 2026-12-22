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

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import org.tinylog.Logger;

/**
 * The connection to the bridge in a circuit of SimulIDE. The messages are described in the file
 * simulide-bridge.as.txt.
 *
 * <p>
 * SimulIDE connects to MyLibreLab, only from this computer and only with the right token. It
 * connects again if the circuit was switched off and on.
 */
final class SimulideLink implements Closeable {

    private static final long SECOND = 1_000_000_000L;
    /** The bridge sends 20 states per second, so silence means that the simulation is paused. */
    private static final long PAUSED = SECOND;
    private static final int HELLO_MILLIS = 2000;
    private static final int MAX_BYTES = 1 << 20;

    /**
     * The state of the circuit at a point in time.
     */
    static final class State {
        final double seconds;
        final double[] values;
        /** The speed of the simulation compared with real time, or NaN. */
        final double speed;
        final boolean paused;

        State(final double seconds, final double[] values, final double speed, final boolean paused) {
            this.seconds = seconds;
            this.values = values;
            this.speed = speed;
            this.paused = paused;
        }
    }

    private final ServerSocket server;
    private final String token = UUID.randomUUID().toString();
    private final List<Port> ports = new CopyOnWriteArrayList<>();
    private final Object lock = new Object();
    /** What must be sent again if the circuit starts again. */
    private final Map<String, String> settings = new LinkedHashMap<>();
    private Socket socket;
    private boolean closed;
    private long sent;
    private long acknowledged;
    private double seconds;
    private double[] values = new double[0];
    private double speed = Double.NaN;
    private long received;
    private double markSeconds;
    private long markTime;

    SimulideLink() throws IOException {
        server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
        Thread thread = new Thread(this::run, "SimulIDE");
        thread.setDaemon(true);
        thread.start();
    }

    int getPort() {
        return server.getLocalPort();
    }

    String getToken() {
        return token;
    }

    private void run() {
        while (!server.isClosed()) {
            try (Socket client = server.accept()) {
                serve(client);
            } catch (IOException e) {
                Logger.debug(e, "The connection with SimulIDE ended");
            }
        }
    }

    private void serve(final Socket client) throws IOException {
        client.setTcpNoDelay(true);
        client.setSoTimeout(HELLO_MILLIS);
        BufferedReader reader =
                new BufferedReader(new InputStreamReader(client.getInputStream(), StandardCharsets.UTF_8));
        if (!("H 1 " + token).equals(reader.readLine())) {
            Logger.warn("Another program tried to connect instead of SimulIDE");
            return;
        }
        client.setSoTimeout(0);
        synchronized (lock) {
            socket = client;
            restore();
        }
        try {
            for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                receive(line);
            }
        } finally {
            synchronized (lock) {
                socket = null;
                values = new double[0];
                lock.notifyAll();
            }
        }
    }

    private void receive(final String line) throws IOException {
        if ("R".equals(line)) {
            synchronized (lock) {
                restore();
            }
            return;
        }
        String[] parts = line.split(" ", -1);
        if (!"S".equals(parts[0]) || parts.length < 4) {
            throw new IOException("Unknown message from SimulIDE: " + line);
        }
        try {
            String[] items = parts[3].isEmpty() ? new String[0] : parts[3].split(";");
            double[] numbers = new double[items.length];
            for (int i = 0; i < items.length; i++) {
                numbers[i] = Double.parseDouble(items[i]);
            }
            synchronized (lock) {
                received = System.nanoTime();
                seconds = Double.parseDouble(parts[1]) / 1e12;
                acknowledged = Long.parseLong(parts[2]);
                values = numbers;
                measureSpeed();
                lock.notifyAll();
            }
        } catch (NumberFormatException e) {
            throw new IOException("Unknown message from SimulIDE: " + line, e);
        }
        if (parts.length > 4 && !parts[4].isEmpty()) {
            byte[] data = java.util.HexFormat.of().parseHex(parts[4]);
            ports.forEach(port -> port.add(data));
        }
    }

    private void measureSpeed() {
        if (seconds < markSeconds || markTime == 0) {
            markSeconds = seconds;
            markTime = received;
        } else if (received - markTime >= SECOND) {
            speed = (seconds - markSeconds) * SECOND / (received - markTime);
            markSeconds = seconds;
            markTime = received;
        }
    }

    private void restore() throws IOException {
        StringBuilder text = new StringBuilder();
        settings.values().forEach(command -> text.append(command).append('\n'));
        write(text.append("Q ").append(sent).append('\n').toString());
    }

    private void write(final String text) throws IOException {
        if (socket == null) {
            throw new EOFException("The circuit in SimulIDE isn't connected");
        }
        socket.getOutputStream().write(text.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Waits for the bridge.
     *
     * @return true if the circuit runs.
     */
    boolean awaitStart(final long millis) throws InterruptedException {
        long end = System.nanoTime() + millis * 1_000_000;
        synchronized (lock) {
            while (values.length == 0 || socket == null) {
                long left = (end - System.nanoTime()) / 1_000_000;
                if (left <= 0) {
                    return false;
                }
                lock.wait(left);
            }
            return true;
        }
    }

    /**
     * Sends commands which are repeated when the circuit starts again.
     *
     * @param commands the commands. A later command with the same key replaces an earlier one.
     */
    void set(final Map<String, String> commands) throws IOException {
        synchronized (lock) {
            settings.putAll(commands);
            send(String.join("\n", commands.values()));
        }
    }

    /** Keeps commands until the circuit starts. */
    void prepare(final Map<String, String> commands) {
        synchronized (lock) {
            settings.putAll(commands);
        }
    }

    /** Sends commands only once and returns when the circuit has got them. */
    void send(final String commands) throws IOException {
        long number;
        synchronized (lock) {
            number = ++sent;
            write(commands + "\nQ " + number + "\n");
        }
        await(number);
    }

    /** A short press of a button must not end before the circuit has seen it. */
    private void await(final long number) throws IOException {
        synchronized (lock) {
            try {
                while (acknowledged < number && socket != null && !isPaused()) {
                    lock.wait(100);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("Waiting for SimulIDE was interrupted", e);
            }
        }
    }

    private boolean isPaused() {
        return System.nanoTime() - received > PAUSED;
    }

    State getState() throws IOException {
        synchronized (lock) {
            if (socket == null) {
                throw new EOFException("The circuit in SimulIDE was switched off");
            }
            return new State(seconds, values, speed, isPaused());
        }
    }

    /**
     * Opens the serial interface of the board.
     */
    Transport openPort() {
        Port port = new Port();
        ports.add(port);
        return port;
    }

    @Override
    public void close() {
        synchronized (lock) {
            closed = true;
            lock.notifyAll();
            for (Closeable item : new Closeable[] {server, socket}) {
                try {
                    if (item != null) {
                        item.close();
                    }
                } catch (IOException e) {
                    Logger.debug(e, "The connection with SimulIDE was closed already");
                }
            }
        }
    }

    /**
     * The serial interface. Every user gets all bytes of the board.
     */
    private final class Port implements Transport {
        private final ByteArrayOutputStream pending = new ByteArrayOutputStream();

        void add(final byte[] data) {
            synchronized (pending) {
                if (pending.size() < MAX_BYTES) {
                    pending.writeBytes(data);
                }
                pending.notifyAll();
            }
        }

        @Override
        public void write(final byte[] data) throws IOException {
            if (data.length > 0) {
                send("T " + java.util.HexFormat.of().formatHex(data));
            }
        }

        @Override
        public byte[] read(final int timeoutMillis) throws IOException {
            synchronized (pending) {
                long end = System.nanoTime() + timeoutMillis * 1_000_000L;
                try {
                    long left = timeoutMillis;
                    while (pending.size() == 0 && left > 0) {
                        pending.wait(left);
                        left = (end - System.nanoTime()) / 1_000_000;
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IOException("Reading was interrupted", e);
                }
                byte[] data = pending.toByteArray();
                pending.reset();
                if (data.length == 0) {
                    checkOpen();
                }
                return data;
            }
        }

        private void checkOpen() throws IOException {
            synchronized (lock) {
                if (closed || socket == null) {
                    throw new EOFException("The circuit in SimulIDE was switched off");
                }
            }
        }

        @Override
        public void close() {
            ports.remove(this);
        }
    }
}
