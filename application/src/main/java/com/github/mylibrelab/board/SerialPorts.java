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
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import jssc.SerialPortList;

/**
 * Knows which serial ports of this computer can't be a board. Notebooks for companies have a port
 * of
 * the Intel Management Engine (serial over LAN), often as COM3, which looks like the port of a
 * board.
 */
final class SerialPorts {

    private static final String DEVICES = "HKLM\\SYSTEM\\CurrentControlSet\\Enum\\PCI";
    private static final String TYPE = "REG_SZ";
    private static final long QUERY_SECONDS = 5;

    private SerialPorts() {}

    /** Returns the ports which can be a board. */
    static String[] boards() {
        String devices = devices();
        return Stream.of(SerialPortList.getPortNames()).filter(port -> management(devices, port).isEmpty())
                .toArray(String[]::new);
    }

    /**
     * Checks a port without opening it.
     *
     * @throws BoardException if the port belongs to the computer itself.
     */
    static void check(final String port) throws BoardException {
        String name = management(devices(), port.trim());
        if (!name.isEmpty()) {
            throw new BoardException(BoardException.SETTINGS, port + " is the port \"" + name
                    + "\" for the remote maintenance of this computer and not a board. Choose the port which "
                    + "appears when you connect the board");
        }
    }

    /**
     * Finds the name of a port for the remote maintenance.
     *
     * @param devices the output of {@code reg query}.
     * @return the name, empty for any other port.
     */
    static String management(final String devices, final String port) {
        String end = "(" + port.toUpperCase(Locale.ROOT) + ")";
        for (String line : devices.split("\\R")) {
            String text = line.trim();
            if (text.contains("Active Management Technology") && text.endsWith(end)) {
                return text.substring(text.indexOf(TYPE) + TYPE.length(), text.length() - end.length()).trim();
            }
        }
        return "";
    }

    /** Returns the names of the devices in this computer. They don't include devices at the USB. */
    private static String devices() {
        if (!System.getProperty("os.name").toLowerCase(Locale.ROOT).startsWith("windows")) {
            return "";
        }
        // The full path, so that no other program of this name is started.
        String reg = System.getenv().getOrDefault("SystemRoot", "C:\\Windows") + "\\System32\\reg.exe";
        try {
            Process process = new ProcessBuilder(reg, "query", DEVICES, "/s", "/v", "FriendlyName")
                    .redirectErrorStream(true).start();
            process.getOutputStream().close();
            String text = new String(process.getInputStream().readAllBytes(), StandardCharsets.ISO_8859_1);
            process.waitFor(QUERY_SECONDS, TimeUnit.SECONDS);
            return text;
        } catch (IOException e) {
            return "";
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return "";
        }
    }
}
