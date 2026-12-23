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
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.jetbrains.annotations.Nullable;
import org.tinylog.Logger;

/**
 * A SimulIDE started by MyLibreLab with a copy of a circuit.
 *
 * <p>
 * Elements with the same circuit share one SimulIDE. It ends when the last one closes it or when
 * MyLibreLab ends.
 */
final class Simulide implements SimulatedBoard {

    /** Set this system property to false to hide the window of SimulIDE. */
    static final String WINDOW = "mylibrelab.simulide.window";
    private static final long START_SECONDS = 90;
    private static final String CIRCUIT = "circuit";
    private static final long STOP_SECONDS = 5;
    private static final int KEPT_LINES = 20;
    private static final String BACKUP = "backup.sim2";
    private static final Map<File, Server> SERVERS = new HashMap<>();

    private final Server server;
    private boolean closed;

    private Simulide(final Server server) {
        this.server = server;
    }

    /**
     * Starts SimulIDE or uses the one which already runs for the circuit.
     *
     * @param settings what to simulate.
     * @param progress is told what is going on.
     * @return the simulator, to be closed by the caller.
     * @throws BoardException if it can't be started. The message contains the reason.
     */
    static Simulide open(final Simulator.Settings settings, final Consumer<String> progress) throws BoardException {
        File circuit = settings.plant();
        if (!circuit.isFile()) {
            throw new BoardException(BoardException.SIMULATOR, "The file " + circuit + " doesn't exist.");
        }
        File key;
        try {
            key = circuit.getCanonicalFile();
        } catch (IOException e) {
            throw new BoardException(BoardException.SIMULATOR, "The file " + circuit + " can't be read.");
        }
        File firmware = settings.firmware() == null ? null : settings.firmware().getAbsoluteFile();
        Server server;
        synchronized (SERVERS) {
            server = SERVERS.get(key);
            if (server != null && !java.util.Objects.equals(server.firmware, firmware)) {
                throw new BoardException(BoardException.SETTINGS, "Another element already simulates " + key.getName()
                        + " with another firmware. Use the same firmware in both.");
            }
            if (server == null || server.hasEnded()) {
                server = new Server(key, firmware);
                SERVERS.put(key, server);
            }
            server.users++;
        }
        Simulide simulator = new Simulide(server);
        try {
            server.start(settings.location(), progress);
            return simulator;
        } catch (BoardException e) {
            simulator.close();
            throw e;
        }
    }

    /**
     * Reads the signals of a circuit. SimulIDE is searched for but not started, because the circuit
     * and the file next to it contain everything.
     *
     * @param circuit the file.
     * @param location the folder or program of SimulIDE, or an empty string to search for it.
     */
    static BoardDescription readDescription(final File circuit, final String location) throws BoardException {
        if (!circuit.isFile()) {
            throw new BoardException(BoardException.SIMULATOR, "The file " + circuit + " doesn't exist.");
        }
        SimulideCircuit content = new SimulideCircuit(circuit);
        locator().find(location, content.getInstalledTypes());
        return SimulideProfile.load(circuit, content).getDescription();
    }

    private static SimulideLocator locator() {
        return new SimulideLocator(System.getenv(),
                Stream.of("mylibrelab.home", "user.dir").map(System::getProperty).filter(java.util.Objects::nonNull)
                        .map(File::new).collect(Collectors.toList()));
    }

    @Override
    public BoardConnection openLink() throws BoardException {
        return new SimulideConnection(server.link, server.profile);
    }

    @Override
    public Transport openUart(final int baud) throws IOException {
        server.link.set(Map.of("B", "B " + baud));
        return server.link.openPort();
    }

    /**
     * Returns the speed of the serial interface which the description of the signals tells.
     */
    @Override
    public int getBaud() {
        return server.profile.getBaud();
    }

    long getPid() {
        return server.process.pid();
    }

    @Override
    public void check() throws BoardException {
        if (server.hasEnded()) {
            throw server.failure("SimulIDE was closed or has ended");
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
            SERVERS.remove(server.circuit, server);
        }
        server.stop();
    }

    /**
     * The process. Only this one is ever stopped.
     */
    private static final class Server {
        private final File circuit;
        private final File firmware;
        private final Deque<String> output = new ArrayDeque<>();
        private final Thread cleaner = new Thread(this::stopNow, "Stop SimulIDE");
        private List<File> backups = List.of();
        private int users;
        // The objects are complete before they are assigned and are only read afterwards.
        @SuppressWarnings("java:S3077")
        private volatile Process process;
        private volatile boolean ready;
        private SimulideProfile profile;
        private SimulideLink link;
        private Path folder;
        private BoardException startFailure;

        Server(final File circuit, @Nullable final File firmware) {
            this.circuit = circuit;
            this.firmware = firmware;
        }

        boolean hasEnded() {
            Process current = process;
            return current != null && !current.isAlive();
        }

        synchronized void start(final String location, final Consumer<String> progress) throws BoardException {
            if (startFailure != null) {
                throw startFailure;
            }
            if (ready) {
                return;
            }
            progress.accept("Starting SimulIDE...");
            try {
                launch(location);
                ready = true;
            } catch (BoardException e) {
                // After a cancelled start another element may try it again.
                startFailure = Thread.currentThread().isInterrupted() ? null : e;
                throw e;
            }
        }

        private void launch(final String location) throws BoardException {
            SimulideCircuit content = new SimulideCircuit(circuit);
            SimulideLocator locator = locator();
            SimulideLocator.Installation found = locator.find(location, content.getInstalledTypes());
            backups = locator.settingsFolders().stream().map(settings -> new File(settings, BACKUP))
                    .collect(Collectors.toList());
            for (File backup : backups) {
                deleteBackup(backup);
                if (backup.exists()) {
                    throw new BoardException(BoardException.SIMULATOR, "SimulIDE has kept a circuit after a crash and "
                            + "asks for it before it does anything else. Start SimulIDE once and answer its question.");
                }
            }
            profile = SimulideProfile.load(circuit, content);
            try {
                link = new SimulideLink();
                folder = createFolder();
                content.write(Files.createDirectory(folder.resolve(CIRCUIT)), firmware,
                        new SimulideCircuit.Link(link.getPort(), link.getToken(), profile.getBaud()));
                Map<String, String> commands = new LinkedHashMap<>();
                profile.getPulses().forEach(number -> commands.put("W " + number, "W " + number));
                profile.writeInitial(commands);
                link.prepare(commands);
                Runtime.getRuntime().addShutdownHook(cleaner);
                process = startProcess(found);
            } catch (IOException e) {
                throw new BoardException(BoardException.SIMULATOR, "SimulIDE can't be started: " + e.getMessage());
            }
            waitUntilReady();
        }

        private Process startProcess(final SimulideLocator.Installation found) throws IOException {
            List<String> command = new ArrayList<>(List.of(found.program.getPath()));
            if ("false".equals(System.getProperty(WINDOW))) {
                command.add("-nogui");
            }
            command.addAll(List.of("-test", folder.resolve(CIRCUIT).toString()));
            Logger.info("Starting {} in {}", command, found.directory);
            ProcessBuilder builder = new ProcessBuilder(command).directory(found.directory).redirectErrorStream(true);
            // The program for Linux unpacks itself, because many systems lack the library for mounting it.
            builder.environment().put("APPIMAGE_EXTRACT_AND_RUN", "1");
            builder.environment().put("TMPDIR", folder.toString());
            Process started = builder.start();
            Thread reader = new Thread(() -> read(started.getInputStream()), "SimulIDE output");
            reader.setDaemon(true);
            reader.start();
            return started;
        }

        /** SimulIDE for Windows only understands ASCII in its arguments. */
        private static Path createFolder() throws IOException, BoardException {
            for (String base : new String[] {System.getProperty("java.io.tmpdir"), System.getenv("PUBLIC")}) {
                if (base != null && StandardCharsets.US_ASCII.newEncoder().canEncode(base)
                        && new File(base).isDirectory()) {
                    return Files.createTempDirectory(Path.of(base), "mylibrelab-simulide");
                }
            }
            throw new BoardException(BoardException.SIMULATOR, "SimulIDE needs a folder for temporary files whose name "
                    + "has only ASCII letters. Set the variable TEMP to such a folder.");
        }

        private void waitUntilReady() throws BoardException {
            long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(START_SECONDS);
            try {
                while (System.nanoTime() < end) {
                    if (link.awaitStart(200)) {
                        return;
                    }
                    if (!process.isAlive()) {
                        throw failure("SimulIDE can't simulate " + circuit.getName() + ", it ended with the code "
                                + process.exitValue());
                    }
                }
                throw failure("The circuit in SimulIDE didn't start within " + START_SECONDS
                        + " seconds. Open " + circuit.getName() + " in SimulIDE and look at its messages");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw failure("Starting SimulIDE was cancelled");
            }
        }

        BoardException failure(final String text) {
            synchronized (output) {
                String reason = "";
                for (String line : output) {
                    if (line.contains("rror") || line.contains("not found") || line.contains("could not")) {
                        reason = line.trim();
                    }
                }
                return new BoardException(BoardException.SIMULATOR,
                        reason.isEmpty() ? text + "." : text + ": " + reason);
            }
        }

        private void read(final InputStream stream) {
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                    Logger.debug("SimulIDE: {}", line);
                    synchronized (output) {
                        output.add(line);
                        if (output.size() > KEPT_LINES) {
                            output.remove();
                        }
                    }
                }
            } catch (IOException e) {
                Logger.debug(e, "The output of SimulIDE ended");
            }
        }

        /**
         * Ends the process and doesn't wait for it.
         */
        void stop() {
            if (link != null) {
                link.close();
            }
            Process current = process;
            if (current == null) {
                finish();
                return;
            }
            destroy(current);
            current.onExit().thenRun(this::finish);
        }

        /** An AppImage starts the program as another process. */
        private static void destroy(final Process process) {
            process.descendants().forEach(ProcessHandle::destroy);
            process.destroy();
        }

        /** The hook stays until the process has ended, so MyLibreLab can end at any time. */
        private void finish() {
            cleanUp();
            try {
                Runtime.getRuntime().removeShutdownHook(cleaner);
            } catch (IllegalStateException e) {
                Logger.debug(e, "MyLibreLab is ending");
            }
        }

        private void stopNow() {
            Process current = process;
            if (current != null) {
                destroy(current);
                try {
                    current.waitFor(STOP_SECONDS, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            cleanUp();
        }

        private void cleanUp() {
            deleteFolder();
            backups.forEach(Server::deleteBackup);
        }

        /** SimulIDE would ask what to do with the copy of the circuit at its next start. */
        private static void deleteBackup(final File backup) {
            try {
                if (backup.isFile()
                        && Files.readString(backup.toPath()).contains("CircId=\"" + SimulideCircuit.BRIDGE_ID)) {
                    Files.delete(backup.toPath());
                }
            } catch (IOException e) {
                Logger.debug(e, "{} can't be deleted", backup);
            }
        }

        private synchronized void deleteFolder() {
            if (folder == null || !Files.exists(folder)) {
                return;
            }
            try (Stream<Path> files = Files.walk(folder)) {
                for (Path path : files.sorted(Comparator.reverseOrder()).collect(Collectors.toList())) {
                    Files.delete(path);
                }
            } catch (IOException e) {
                Logger.debug(e, "{} can't be deleted", folder);
            }
        }
    }
}
