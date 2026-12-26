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
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import org.jetbrains.annotations.Nullable;
import org.json.JSONException;
import org.json.JSONObject;
import org.tinylog.Logger;

/**
 * A PyVSM server or the server of a mechanism started by MyLibreLab.
 *
 * <p>
 * Elements with the same plant share one server, but the board of a mechanism has its own. It ends
 * when the last one closes it, and also when MyLibreLab ends without closing it, because these
 * programs watch their standard input.
 */
public final class Simulator implements SimulatedBoard {

    private static final long START_SECONDS = 90;
    private static final long STOP_SECONDS = 10;
    private static final int KEPT_LINES = 30;
    private static final Map<File, Server> SERVERS = new HashMap<>();

    /**
     * What to simulate.
     *
     * @param plant the schematic of PyVSM, the circuit of SimulIDE or a mechanism.
     * @param firmware a HEX or ELF file to use instead of the one in the schematic, or null.
     * @param location the folder or program of the simulator, or an empty string to search for it.
     */
    public record Settings(File plant, @Nullable File firmware, String location) {}

    /**
     * The program to start.
     *
     * @param name the name for messages, at the start of a sentence.
     * @param command the program and its arguments. It prints a line of JSON when it is ready.
     * @param directory the working directory or null.
     * @param board the simulated board which belongs to a mechanism, or null. It ends with the program.
     */
    record Program(String name, List<String> command, @Nullable File directory, @Nullable Simulator board) {}

    private final Server server;
    private boolean closed;

    private Simulator(final Server server) {
        this.server = server;
    }

    /**
     * Starts the server or uses the one which is already running for the plant.
     *
     * @param settings what to simulate.
     * @param progress is told what is going on.
     * @return the simulator, to be closed by the caller.
     * @throws BoardException if it can't be started. The message contains the reason.
     */
    public static Simulator open(final Settings settings, final Consumer<String> progress) throws BoardException {
        for (File file : new File[] {settings.plant(), settings.firmware()}) {
            if (file != null && !file.isFile()) {
                throw new BoardException(BoardException.SIMULATOR, "The file " + file + " doesn't exist.");
            }
        }
        File key;
        try {
            key = settings.plant().getCanonicalFile();
        } catch (IOException e) {
            throw new BoardException(BoardException.SIMULATOR, "The file " + settings.plant() + " can't be read.");
        }
        Server server;
        synchronized (SERVERS) {
            server = SERVERS.get(key);
            if (server != null && !server.sameFirmware(settings.firmware())) {
                throw new BoardException(BoardException.SETTINGS, "Another element already simulates " + key.getName()
                        + " with another firmware. Use the same firmware in both.");
            }
            if (server == null || server.hasEnded()) {
                server = new Server(key, settings.firmware());
                SERVERS.put(key, server);
            }
            server.users++;
        }
        return start(server, settings, progress);
    }

    /**
     * Starts a server which isn't shared. A mechanism controls the time of its board, so nobody else
     * may do it.
     */
    static Simulator openAlone(final Settings settings, final Consumer<String> progress) throws BoardException {
        Server server = new Server(settings.plant(), settings.firmware());
        server.users = 1;
        return start(server, settings, progress);
    }

    private static Simulator start(final Server server, final Settings settings, final Consumer<String> progress)
            throws BoardException {
        Simulator simulator = new Simulator(server);
        try {
            server.start(settings.location(), progress);
            return simulator;
        } catch (BoardException e) {
            simulator.close();
            throw e;
        }
    }

    public String getHost() {
        return server.ready.getString("host");
    }

    public int getPort() {
        return server.ready.getInt("port");
    }

    /**
     * Returns the port of the UART as a stream of bytes.
     *
     * @throws BoardException if there is none, because the plant is a mechanism without a board.
     */
    public int getUartPort() throws BoardException {
        Simulator board = server.program.board();
        if (board != null) {
            return board.getUartPort();
        }
        if (server.ready.isNull("uart_port")) {
            throw new BoardException(BoardException.SETTINGS, "The mechanism " + server.plant.getName()
                    + " has no board, so there is no serial interface. Use the connection \"simulator\".");
        }
        return server.ready.getInt("uart_port");
    }

    @Override
    public BoardConnection openLink() throws IOException, BoardException {
        return new LinkConnection(getHost(), getPort());
    }

    /** PyVSM passes the bytes on, so the speed doesn't matter. */
    @Override
    public Transport openUart(final int baud) throws IOException, BoardException {
        return new TcpTransport(getHost(), getUartPort());
    }

    @Override
    public int getBaud() {
        return 0;
    }

    long getPid() {
        return server.process.pid();
    }

    /**
     * Checks that the simulator still runs.
     *
     * @throws BoardException if it has ended. The message contains its last output.
     */
    @Override
    public void check() throws BoardException {
        if (server.program.board() != null) {
            server.program.board().check();
        }
        if (server.hasEnded()) {
            throw server.failure(server.program.name() + " has ended");
        }
    }

    @Override
    public void close() {
        synchronized (SERVERS) {
            if (closed) {
                return;
            }
            closed = true;
            server.users--;
            if (server.users > 0) {
                return;
            }
            SERVERS.remove(server.plant, server);
        }
        server.stop();
    }

    /**
     * The process. Only this one is ever stopped.
     */
    private static final class Server {
        private final File plant;
        private final File firmware;
        private final Deque<String> errors = new ArrayDeque<>();
        private int users;
        // These objects are complete before they are assigned and are only read afterwards.
        @SuppressWarnings("java:S3077")
        private volatile Process process;
        @SuppressWarnings("java:S3077")
        private volatile JSONObject ready;
        @SuppressWarnings("java:S3077")
        private volatile Program program;
        private BoardException startFailure;

        Server(final File plant, @Nullable final File firmware) {
            this.plant = plant;
            this.firmware = firmware == null ? null : firmware.getAbsoluteFile();
        }

        boolean sameFirmware(@Nullable final File other) {
            return firmware == null ? other == null : other != null && firmware.equals(other.getAbsoluteFile());
        }

        boolean hasEnded() {
            Process current = process;
            return current != null && !current.isAlive();
        }

        synchronized void start(final String location, final Consumer<String> progress) throws BoardException {
            if (startFailure != null) {
                throw startFailure;
            }
            if (ready != null) {
                return;
            }
            try {
                program = Mechanism.isMechanism(plant) ? Mechanism.program(plant, firmware, location, progress)
                        : pyVsm(location, progress);
                launch();
            } catch (BoardException e) {
                // After a cancelled start another element may try it again.
                startFailure = Thread.currentThread().isInterrupted() ? null : e;
                throw e;
            }
        }

        private Program pyVsm(final String location, final Consumer<String> progress) throws BoardException {
            progress.accept("Starting PyVSM...");
            List<File> bases = new ArrayList<>();
            for (String property : new String[] {"mylibrelab.home", "user.dir"}) {
                if (System.getProperty(property) != null) {
                    bases.add(new File(System.getProperty(property)));
                }
            }
            PyVsmLocator.Command found = new PyVsmLocator(System.getenv(), bases).find(location);
            List<String> command = new ArrayList<>(found.arguments);
            command.addAll(
                    List.of(plant.getPath(), "--hil-server", "--port", "0", "--http-port", "0", "--uart-port", "0",
                            "--exit-with-stdin"));
            if (firmware != null) {
                command.addAll(List.of("--firmware", firmware.getPath()));
            }
            return new Program("PyVSM", command, found.directory, null);
        }

        private void launch() throws BoardException {
            Logger.info("Starting {}", program.command());
            BlockingQueue<String> output = new LinkedBlockingQueue<>();
            try {
                process = new ProcessBuilder(program.command()).directory(program.directory()).start();
            } catch (IOException e) {
                throw new BoardException(BoardException.SIMULATOR,
                        program.name() + " can't be started: " + e.getMessage());
            }
            read(process.getInputStream(), output::add);
            read(process.getErrorStream(), this::addError);
            waitUntilReady(output);
        }

        private void waitUntilReady(final BlockingQueue<String> output) throws BoardException {
            long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(START_SECONDS);
            try {
                while (System.nanoTime() < end) {
                    String line = output.poll(100, TimeUnit.MILLISECONDS);
                    if (line == null && !process.isAlive()) {
                        process.waitFor(1, TimeUnit.SECONDS);
                        throw failure(program.name() + " can't simulate " + plant.getName());
                    }
                    if (line != null && line.startsWith("{")) {
                        JSONObject event = new JSONObject(line);
                        if ("ready".equals(event.optString("event"))) {
                            ready = event;
                            return;
                        }
                    }
                }
                stop();
                throw failure(program.name() + " wasn't ready after " + START_SECONDS + " seconds");
            } catch (JSONException e) {
                stop();
                throw failure(program.name() + " gave an unknown answer");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                stop();
                throw failure("Starting the simulator was cancelled");
            }
        }

        private void addError(final String line) {
            synchronized (errors) {
                errors.add(line);
                if (errors.size() > KEPT_LINES) {
                    errors.remove();
                }
            }
        }

        BoardException failure(final String text) {
            synchronized (errors) {
                String reason = "";
                for (String line : errors) {
                    if (line.contains("unrecognized arguments")) {
                        return new BoardException(BoardException.SIMULATOR, Mechanism.isMechanism(plant)
                                ? "The mechanism was exported by an older NX-Style. Export it again."
                                : "This PyVSM is too old. Version 0.2 or newer is needed.");
                    }
                    if (!line.isBlank()) {
                        reason = line.trim();
                    }
                }
                return new BoardException(BoardException.SIMULATOR,
                        reason.isEmpty() ? text + "." : text + ": " + reason);
            }
        }

        /**
         * Asks the process to end and doesn't wait for it.
         */
        void stop() {
            Program started = program;
            if (started != null && started.board() != null) {
                started.board().close();
            }
            Process current = process;
            if (current == null) {
                return;
            }
            try {
                current.getOutputStream().close();
            } catch (IOException e) {
                Logger.debug(e, "The input of the simulator was closed already");
            }
            current.onExit().orTimeout(STOP_SECONDS, TimeUnit.SECONDS).exceptionally(e -> {
                current.descendants().forEach(ProcessHandle::destroy);
                current.destroy();
                return current;
            });
        }

        private static void read(final InputStream stream, final Consumer<String> consumer) {
            Thread thread = new Thread(() -> {
                try (BufferedReader reader =
                        new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                    for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                        consumer.accept(line);
                    }
                } catch (IOException e) {
                    Logger.debug(e, "The output of the simulator ended");
                }
            }, "Simulator output");
            thread.setDaemon(true);
            thread.start();
        }
    }
}
