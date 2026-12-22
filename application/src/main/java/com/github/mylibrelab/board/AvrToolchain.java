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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;

/**
 * The compiler and the programmer for AVR controllers.
 */
final class AvrToolchain extends Toolchain {

    AvrToolchain(final Map<String, String> environment) {
        super(environment, List.of(), "Install the AVR toolchain (avr-gcc, avr-libc and avrdude).");
    }

    /** Also writes program.elf. */
    @Override
    File compile(final String source, final File folder) throws IOException, BoardException {
        String compiler = find("avr-gcc");
        String converter = find("avr-objcopy");
        Files.createDirectories(folder.toPath());
        File code = new File(folder, "program.c");
        File elf = new File(folder, "program.elf");
        File hex = new File(folder, "program.hex");
        Files.writeString(code.toPath(), source, StandardCharsets.US_ASCII);
        run(List.of(compiler, "-mmcu=atmega328p", "-DF_CPU=16000000UL", "-Os", "-std=gnu11", "-Wall", "-Wextra",
                "-Werror", code.getPath(), "-o", elf.getPath(), "-lm"), null);
        run(List.of(converter, "-O", "ihex", "-R", ".eeprom", elf.getPath(), hex.getPath()), null);
        return hex;
    }

    @Override
    boolean canFlash() {
        return true;
    }

    /** The command is for an Arduino Uno. */
    @Override
    List<String> flashCommand(final File hex, final String port) throws BoardException {
        if (port == null || port.isBlank()) {
            throw new BoardException(BoardException.SETTINGS, "Choose the port of the board.");
        }
        return List.of(find("avrdude"), "-p", "m328p", "-c", "arduino", "-P", port.trim(), "-b", "115200", "-D", "-U",
                "flash:w:" + hex.getName() + ":i");
    }
}
