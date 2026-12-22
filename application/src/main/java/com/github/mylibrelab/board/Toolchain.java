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

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import org.jetbrains.annotations.Nullable;

/**
 * The programs which compile a C source for a controller and write it to a board. They are
 * installed
 * by the user.
 */
abstract class Toolchain {

    private static final long TIMEOUT_SECONDS = 120;
    private final List<String> folders = new ArrayList<>();
    private final String hint;

    /**
     * Creates a toolchain.
     *
     * @param environment the environment variables, for the PATH.
     * @param usualFolders where to search after the PATH.
     * @param hint what to install if a program is missing.
     */
    Toolchain(final Map<String, String> environment, final List<String> usualFolders, final String hint) {
        this.hint = hint;
        for (Map.Entry<String, String> entry : environment.entrySet()) {
            if ("PATH".equalsIgnoreCase(entry.getKey())) {
                folders.addAll(List.of(entry.getValue().split(Pattern.quote(File.pathSeparator))));
            }
        }
        folders.addAll(usualFolders);
    }

    String find(final String program) throws BoardException {
        for (String folder : folders) {
            for (String name : new String[] {program + ".exe", program}) {
                File file = new File(folder, name);
                if (!folder.isBlank() && file.isFile() && file.canExecute()) {
                    return file.getPath();
                }
            }
        }
        throw new BoardException(BoardException.SETTINGS,
                "The program " + program + " isn't on the PATH. " + hint);
    }

    /**
     * Compiles a program.
     *
     * @param source the C source.
     * @param folder where program.c, program.hex and other files are written.
     * @return the HEX file.
     * @throws IOException if a file can't be written.
     * @throws BoardException if the compiler is missing or reports an error.
     */
    abstract File compile(String source, File folder) throws IOException, BoardException;

    /** Returns true if {@link #flashCommand(File, String)} is supported. */
    abstract boolean canFlash();

    /**
     * Returns the command which writes a program to a board. There is no default port, because the
     * wrong one could overwrite the program of another device.
     *
     * @param hex the program.
     * @param port the serial port chosen by the user.
     * @return the command.
     * @throws BoardException if it isn't supported, a program is missing or no port is given.
     */
    abstract List<String> flashCommand(File hex, String port) throws BoardException;

    /**
     * Runs a command.
     *
     * @param command the program and its arguments.
     * @param folder the working directory or null.
     * @return the output.
     * @throws IOException if it can't be started.
     * @throws BoardException if it fails. The message contains its output.
     */
    static String run(final List<String> command, @Nullable final File folder) throws IOException, BoardException {
        return run(command, folder, null);
    }

    /**
     * Runs a command which needs other programs.
     *
     * @param command the program and its arguments.
     * @param folder the working directory or null.
     * @param programs a folder to put in front of the PATH or null.
     * @return the output.
     * @throws IOException if it can't be started.
     * @throws BoardException if it fails. The message contains its output.
     */
    static String run(final List<String> command, @Nullable final File folder, @Nullable final String programs)
            throws IOException, BoardException {
        ProcessBuilder builder = new ProcessBuilder(command).directory(folder).redirectErrorStream(true);
        if (programs != null) {
            // The name of the variable is "Path" on Windows, and this map distinguishes the two.
            String name = builder.environment().keySet().stream().filter("PATH"::equalsIgnoreCase).findFirst()
                    .orElse("PATH");
            builder.environment().merge(name, programs, (old, own) -> own + File.pathSeparator + old);
        }
        Process process = builder.start();
        try {
            process.getOutputStream().close();
            CompletableFuture<String> text = CompletableFuture.supplyAsync(() -> read(process.getInputStream()));
            if (!process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                throw new BoardException(BoardException.NO_ANSWER, command.get(0) + " didn't end.");
            }
            String output = text.join();
            if (process.exitValue() != 0) {
                throw new BoardException(BoardException.SETTINGS,
                        new File(command.get(0)).getName() + " failed:\n" + output.trim());
            }
            return output;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted", e);
        } finally {
            process.destroy();
        }
    }

    private static String read(final InputStream stream) {
        try {
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return e.toString();
        }
    }
}
