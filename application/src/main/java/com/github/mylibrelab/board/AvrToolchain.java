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
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * The compiler and the programmer for AVR controllers. They are installed by the user.
 */
final class AvrToolchain {

    private static final long TIMEOUT_SECONDS = 120;
    private final String path;

    AvrToolchain(final Map<String, String> environment) {
        String found = "";
        for (Map.Entry<String, String> entry : environment.entrySet()) {
            if ("PATH".equalsIgnoreCase(entry.getKey())) {
                found = entry.getValue();
            }
        }
        path = found;
    }

    private String find(final String program) throws BoardException {
        for (String folder : path.split(java.util.regex.Pattern.quote(File.pathSeparator))) {
            for (String name : new String[] {program + ".exe", program}) {
                File file = new File(folder, name);
                if (!folder.isBlank() && file.isFile() && file.canExecute()) {
                    return file.getPath();
                }
            }
        }
        throw new BoardException(BoardException.SETTINGS, "The program " + program
                + " isn't on the PATH. Install the AVR toolchain (avr-gcc, avr-libc and avrdude).");
    }

    /**
     * Compiles a program.
     *
     * @param source the C source.
     * @param folder where program.c, program.elf and program.hex are written.
     * @return the HEX file.
     * @throws IOException if a file can't be written.
     * @throws BoardException if the compiler is missing or reports an error.
     */
    File compile(final String source, final File folder) throws IOException, BoardException {
        String compiler = find("avr-gcc");
        String converter = find("avr-objcopy");
        Files.createDirectories(folder.toPath());
        File code = new File(folder, "program.c");
        File elf = new File(folder, "program.elf");
        File hex = new File(folder, "program.hex");
        Files.writeString(code.toPath(), source, StandardCharsets.US_ASCII);
        run(List.of(compiler, "-mmcu=atmega328p", "-DF_CPU=16000000UL", "-Os", "-std=gnu11", "-Wall", "-Wextra",
                "-Werror", code.getPath(), "-o", elf.getPath(), "-lm"));
        run(List.of(converter, "-O", "ihex", "-R", ".eeprom", elf.getPath(), hex.getPath()));
        return hex;
    }

    /**
     * Returns the command which writes a program to an Arduino Uno. There is no default port, because
     * the
     * wrong one could overwrite the program of another device.
     *
     * @param hex the program.
     * @param port the serial port chosen by the user.
     * @return the command.
     * @throws BoardException if avrdude is missing or no port is given.
     */
    List<String> flashCommand(final File hex, final String port) throws BoardException {
        if (port == null || port.isBlank()) {
            throw new BoardException(BoardException.SETTINGS, "Choose the port of the board.");
        }
        return new ArrayList<>(
                Arrays.asList(find("avrdude"), "-p", "m328p", "-c", "arduino", "-P", port.trim(), "-b", "115200",
                        "-D", "-U", "flash:w:" + hex.getName() + ":i"));
    }

    /**
     * Runs a command.
     *
     * @param command the program and its arguments.
     * @param folder the working directory or null.
     * @return the output.
     * @throws IOException if it can't be started.
     * @throws BoardException if it fails. The message contains its output.
     */
    static String run(final List<String> command, final File folder) throws IOException, BoardException {
        Process process = new ProcessBuilder(command).directory(folder).redirectErrorStream(true).start();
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

    private static void run(final List<String> command) throws IOException, BoardException {
        run(command, null);
    }
}
