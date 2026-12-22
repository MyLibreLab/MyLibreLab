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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The compiler SDCC with gputils for the PIC18F452.
 */
final class PicToolchain extends Toolchain {

    private static final String HEADER = "pic18fregs.h";
    private static final Pattern REGISTERS =
            Pattern.compile("(?m)^\\s*\\.registers\\s+udata\\s+0x(\\p{XDigit}+)\\s+data\\s+0x(\\p{XDigit}+)");
    private static final List<String> USUAL_FOLDERS = List.of("C:\\msys64\\ucrt64\\bin", "C:\\msys64\\mingw64\\bin",
            "C:\\Program Files\\SDCC\\bin", "/usr/local/bin", "/opt/homebrew/bin");

    PicToolchain(final Map<String, String> environment) {
        this(environment, USUAL_FOLDERS);
    }

    PicToolchain(final Map<String, String> environment, final List<String> usualFolders) {
        super(environment, usualFolders,
                "Install SDCC with the files for PIC controllers, and gputils (gpasm and gplink).");
    }

    /**
     * The warnings of SDCC aren't errors, because it warns about comparisons of constants, and a
     * diagram
     * may contain them.
     */
    @Override
    File compile(final String source, final File folder) throws IOException, BoardException {
        String compiler = find("sdcc");
        String assembler = find("gpasm");
        find("gplink");
        Files.createDirectories(folder.toPath());
        Files.writeString(new File(folder, "program.c").toPath(), source, StandardCharsets.US_ASCII);
        File hex = new File(folder, "program.hex");
        // An old file must not be taken for the result.
        Files.deleteIfExists(hex.toPath());
        // SDCC starts gpasm and gplink itself. It runs in the folder, because it writes several files
        // there.
        // Without --nogcse it needs minutes for a diagram with 200 elements instead of seconds.
        String output;
        try {
            output = run(List.of(compiler, "-mpic16", "-p18f452", "--std=c11", "--use-non-free",
                    "--pstack-model=small", "--nogcse", "-Wl-m", "program.c"), folder, new File(assembler).getParent());
        } catch (BoardException e) {
            if (exceedsMemory(e.getMessage())) {
                throw tooLarge();
            }
            throw e.getMessage().contains(HEADER)
                    ? new BoardException(BoardException.SETTINGS, "This SDCC has no files for PIC controllers ("
                            + HEADER
                            + "). Some Linux distributions leave them out. Use the SDCC from sdcc.sourceforge.net or MSYS2.")
                    : e;
        }
        if (exceedsMemory(output)) {
            Files.deleteIfExists(hex.toPath());
            throw tooLarge();
        }
        if (!hex.isFile()) {
            throw new BoardException(BoardException.SETTINGS, "SDCC didn't write " + hex + ":\n" + output.trim());
        }
        File map = new File(folder, "program.map");
        if (!fitsIntoRegisters(Files.readString(map.toPath(), StandardCharsets.ISO_8859_1))) {
            Files.delete(hex.toPath());
            throw tooLarge();
        }
        Files.write(hex.toPath(), splitOddRecords(Files.readAllLines(hex.toPath(), StandardCharsets.US_ASCII)),
                StandardCharsets.US_ASCII);
        for (String type : new String[] {"asm", "cod", "lst", "map", "o"}) {
            Files.deleteIfExists(new File(folder, "program." + type).toPath());
        }
        return hex;
    }

    /** Recognises the messages of gplink for the data memory and of gpasm for the program memory. */
    static boolean exceedsMemory(final String output) {
        return output.contains("has no definition that matches the type of section")
                || output.contains("Address exceeds maximum range for this processor");
    }

    private static BoardException tooLarge() {
        return new BoardException(BoardException.UNSUPPORTED,
                "The diagram is too large for the PIC18F452. Remove elements, first of all Delay elements, "
                        + "which need the most memory.");
    }

    /**
     * Reads the map of the linker. SDCC and gplink don't complain if the local variables need more than
     * the
     * 128 fast registers. Such a program overwrites the ports.
     */
    static boolean fitsIntoRegisters(final String map) {
        Matcher section = REGISTERS.matcher(map);
        return !section.find()
                || Integer.parseInt(section.group(1), 16) + Integer.parseInt(section.group(2), 16) <= 0x80;
    }

    /**
     * Splits each record of a HEX file which begins at an odd address into its first byte and the rest.
     * The configuration of this controller begins at such an address. The simulator gpsim, which is
     * used
     * by PyVSM, reads it wrongly then and resets the controller by its watchdog after 2.3 seconds.
     */
    static List<String> splitOddRecords(final List<String> hex) {
        List<String> result = new ArrayList<>();
        for (String line : hex) {
            byte[] bytes =
                    line.matches(":([0-9A-Fa-f]{2}){5,}") ? HexFormat.of().parseHex(line.substring(1)) : new byte[0];
            // The bytes are: length, two for the address, type, data, checksum.
            if (bytes.length < 7 || bytes[3] != 0 || (bytes[2] & 1) == 0) {
                result.add(line);
                continue;
            }
            int address = (bytes[1] & 0xFF) << 8 | bytes[2] & 0xFF;
            result.add(toRecord(address, Arrays.copyOfRange(bytes, 4, 5)));
            result.add(toRecord(address + 1, Arrays.copyOfRange(bytes, 5, bytes.length - 1)));
        }
        return result;
    }

    private static String toRecord(final int address, final byte[] data) {
        byte[] bytes = new byte[data.length + 5];
        bytes[0] = (byte) data.length;
        bytes[1] = (byte) (address >> 8);
        bytes[2] = (byte) address;
        System.arraycopy(data, 0, bytes, 4, data.length);
        int sum = 0;
        for (byte value : bytes) {
            sum += value;
        }
        bytes[bytes.length - 1] = (byte) -sum;
        return ":" + HexFormat.of().withUpperCase().formatHex(bytes);
    }

    @Override
    boolean canFlash() {
        return false;
    }

    @Override
    List<String> flashCommand(final File hex, final String port) throws BoardException {
        throw new BoardException(BoardException.UNSUPPORTED,
                "MyLibreLab can't write to a PIC. Write " + hex + " with the software of your programmer.");
    }
}
