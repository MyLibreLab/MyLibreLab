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

import java.io.Closeable;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.jetbrains.annotations.Nullable;
import org.tinylog.Logger;

/**
 * Exchanges values with a board in the background.
 *
 * <p>
 * A diagram writes values and polls the latest state in its own thread and never waits for the
 * board.
 * A lost connection is opened again, and the values written so far are sent again.
 */
public final class BoardClient implements Closeable {

    private static final long RETRY_MILLIS = 1000;
    private static final int MAX_BATCHES = 1000;
    private static final int MAX_BYTES = 1 << 20;

    /**
     * What is known about the board.
     */
    public static final class Snapshot {
        private final boolean connected;
        private final boolean failed;
        private final String status;
        private final double seconds;
        private final Map<String, Object> values;
        private final BoardDescription description;

        private Snapshot(final boolean connected, final boolean failed, final String status, final double seconds,
                final Map<String, Object> values, @Nullable final BoardDescription description) {
            this.connected = connected;
            this.failed = failed;
            this.status = status;
            this.seconds = seconds;
            this.values = values;
            this.description = description;
        }

        public boolean isConnected() {
            return connected;
        }

        /**
         * Returns true if the client has given up, because another attempt can't succeed.
         */
        public boolean hasFailed() {
            return failed;
        }

        /**
         * Returns a text for the user.
         */
        public String getStatus() {
            return status;
        }

        public double getSeconds() {
            return seconds;
        }

        /**
         * Returns the latest outputs of the board. They are kept if the connection is lost. Byte arrays
         * contain
         * the bytes since the last call.
         */
        public Map<String, Object> getValues() {
            return values;
        }

        /**
         * Returns the description sent by the board or null before the first connection.
         */
        @Nullable
        public BoardDescription getDescription() {
            return description;
        }
    }

    private final BoardConnector connector;
    private final long pollMillis;
    private final Thread thread = new Thread(this::run, "Board connection");

    private final Object lock = new Object();
    private final Map<String, Object> current = new LinkedHashMap<>();
    private final Deque<Map<String, Object>> batches = new ArrayDeque<>();
    private final Map<String, Object> values = new HashMap<>();
    private boolean running = true;
    private boolean paused;
    private boolean pauseKnown;
    private boolean reset;
    private boolean connected;
    private boolean failed;
    private List<Signal> unavailable = List.of();
    private String status = "";
    private double seconds;
    private BoardDescription description;
    private long lastPoll;
    private volatile boolean closed;

    /**
     * Creates a client.
     *
     * @param connector the board. The client closes it.
     * @param pollMillis the time between two exchanges.
     */
    public BoardClient(final BoardConnector connector, final long pollMillis) {
        this.connector = connector;
        this.pollMillis = pollMillis;
        thread.setDaemon(true);
    }

    public void start() {
        lastPoll = System.nanoTime();
        thread.start();
    }

    /**
     * Writes a value. It is sent with the next exchange.
     *
     * @param name the input of the board.
     * @param value the value, already converted by the signal.
     */
    public void write(final String name, final Object value) {
        synchronized (lock) {
            if (!(value instanceof byte[])) {
                current.put(name, value);
            }
            if (!connected) {
                return; // everything in current is sent after connecting
            }
            // A number is replaced by a later one, but a short press of a button must not get lost.
            if (batches.isEmpty() || !(value instanceof Number) && batches.getLast().containsKey(name)
                    && batches.size() < MAX_BATCHES) {
                batches.add(new LinkedHashMap<>());
            }
            batches.getLast().put(name, value);
        }
    }

    /**
     * Lets the simulation run or pauses it.
     */
    public void setRunning(final boolean value) {
        synchronized (lock) {
            running = value;
            pauseKnown = true;
        }
    }

    /**
     * Restarts the simulated board.
     */
    public void reset() {
        synchronized (lock) {
            reset = true;
        }
    }

    /**
     * Returns the current state.
     */
    public Snapshot poll() {
        synchronized (lock) {
            lastPoll = System.nanoTime();
            Map<String, Object> copy = new HashMap<>(values);
            values.values().removeIf(byte[].class::isInstance);
            return new Snapshot(connected, failed, status, seconds, Collections.unmodifiableMap(copy), description);
        }
    }

    /**
     * Returns the signals of the description which can't be used with the current connection.
     */
    public List<Signal> getUnavailable() {
        synchronized (lock) {
            return unavailable;
        }
    }

    /**
     * Ends the connection without waiting for it.
     */
    @Override
    public void close() {
        closed = true;
        thread.interrupt();
    }

    /**
     * Waits until the connection is closed.
     */
    boolean awaitEnd(final long millis) throws InterruptedException {
        thread.join(millis);
        return !thread.isAlive();
    }

    private void run() {
        try {
            while (!closed && !failed) {
                connect();
                Thread.sleep(RETRY_MILLIS);
            }
        } catch (BoardException e) {
            lost(e.getMessage());
            fail();
        } catch (InterruptedException e) {
            Logger.debug("The connection to the board was closed");
            Thread.currentThread().interrupt();
        } catch (RuntimeException e) {
            Logger.error(e, "The connection to the board failed");
            lost("Internal error: " + e);
            fail();
        } finally {
            connector.close();
            synchronized (lock) {
                connected = false;
            }
        }
    }

    /** Works with a connection until it is lost. */
    private void connect() throws InterruptedException, BoardException {
        try (BoardConnection connection = connector.open(this::setStatus)) {
            exchange(connection);
        } catch (IOException e) {
            lost(e.getMessage());
            if (!closed) {
                connector.check();
            }
        } catch (BoardException e) {
            lost(e.getMessage());
            if (e.isPermanent()) {
                throw e;
            }
        }
    }

    private void fail() {
        synchronized (lock) {
            failed = true;
        }
    }

    private void setStatus(final String text) {
        synchronized (lock) {
            status = text;
        }
    }

    private void lost(final String text) {
        synchronized (lock) {
            connected = false;
            status = text == null ? "The connection is lost" : text;
            batches.clear();
        }
    }

    private void exchange(final BoardConnection connection) throws IOException, InterruptedException {
        synchronized (lock) {
            connected = true;
            description = connection.getDescription();
            unavailable = connection.getUnavailable();
            batches.clear();
            batches.add(new LinkedHashMap<>(current));
            paused = false;
            status = "Connected";
        }
        double watchdog = connection.getDescription().getWatchdogSeconds();
        long period = watchdog > 0 ? Math.min(pollMillis, (long) (watchdog * 1000 / 3)) : pollMillis;
        while (!closed) {
            long start = System.nanoTime();
            if (watchdog > 0 && isDiagramSilent(start, watchdog)) {
                // Nobody would react to the drives, so the watchdog of the server has to switch them off.
                setStatus("The diagram doesn't respond");
                Thread.sleep(period);
                continue;
            }
            Map<String, Object> batch;
            boolean more;
            synchronized (lock) {
                batch = batches.isEmpty() ? Map.of() : batches.remove();
                more = !batches.isEmpty();
            }
            try {
                control(connection);
                accept(connection.exchange(prepare(batch, connection.getDescription())));
            } catch (BoardException e) {
                setStatus(e.getMessage());
            }
            long rest = period - TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
            if (!more && rest > 0) {
                Thread.sleep(rest);
            }
        }
    }

    private boolean isDiagramSilent(final long now, final double seconds) {
        synchronized (lock) {
            return now - lastPoll > seconds * 1e9;
        }
    }

    /**
     * Drops values for signals which the board doesn't have (any more), because it would refuse all of
     * them.
     */
    private static Map<String, Object> prepare(final Map<String, Object> batch, final BoardDescription description)
            throws BoardException {
        Map<String, Object> result = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : batch.entrySet()) {
            Signal signal = description.find(entry.getKey(), true);
            if (signal != null) {
                result.put(entry.getKey(), signal.convert(entry.getValue()));
            }
        }
        return result;
    }

    private void control(final BoardConnection connection) throws IOException, BoardException {
        boolean doReset;
        boolean doPause;
        synchronized (lock) {
            doReset = reset;
            reset = false;
            doPause = pauseKnown && paused == running;
            paused = pauseKnown && !running;
        }
        if (doReset) {
            connection.control(BoardConnection.Action.RESET);
            synchronized (lock) {
                batches.addFirst(new LinkedHashMap<>(current)); // the reset has restored the initial inputs
                if (!paused) {
                    doPause = true; // a failed simulation is paused after the reset
                }
            }
        }
        if (doPause) {
            connection.control(paused ? BoardConnection.Action.PAUSE : BoardConnection.Action.RUN);
        }
    }

    private void accept(final BoardConnection.State state) {
        synchronized (lock) {
            for (Map.Entry<String, Object> entry : state.getValues().entrySet()) {
                Object old = values.get(entry.getKey());
                Object value = entry.getValue();
                if (value instanceof byte[] && old instanceof byte[] && ((byte[]) old).length < MAX_BYTES) {
                    byte[] joined =
                            java.util.Arrays.copyOf((byte[]) old, ((byte[]) old).length + ((byte[]) value).length);
                    System.arraycopy(value, 0, joined, ((byte[]) old).length, ((byte[]) value).length);
                    value = joined;
                }
                values.put(entry.getKey(), value);
            }
            seconds = state.getSeconds();
            status = state.getNote().isEmpty() ? "Connected" : "Connected, " + state.getNote();
        }
    }
}
