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

import java.util.Locale;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Where a board is and which protocol it speaks.
 *
 * <p>
 * {@code simulator}, {@code simulator:firmata} and {@code simulator:uart} start PyVSM or
 * SimulIDE, depending on the plant.
 * {@code link://host:port} is a running PyVSM. {@code firmata://COM5?baud=57600} and
 * {@code uart://COM5?baud=38400} are real boards; {@code host:port} instead of a serial port is a
 * network connection.
 */
public final class BoardAddress {

    /** The protocol of a connection. */
    public enum Protocol {
        /** Board Link, spoken by PyVSM. */
        LINK,
        /** StandardFirmata or a compatible firmware. */
        FIRMATA,
        /** The text lines of an own firmware. */
        UART
    }

    private static final Pattern URL = Pattern.compile("(link|firmata|uart)://([^?]+)(?:\\?baud=(\\d{1,8}))?");
    private static final Pattern NETWORK = Pattern.compile("([^/:]+):(\\d{1,5})");
    private static final int DEFAULT_BAUD = 57600;

    private final String text;
    private final Protocol protocol;
    private final String target;
    private final int port;
    private final int baud;

    private BoardAddress(final String text, final Protocol protocol, final String target, final int port,
            final int baud) {
        this.text = text;
        this.protocol = protocol;
        this.target = target;
        this.port = port;
        this.baud = baud;
    }

    /**
     * Reads an address.
     *
     * @param value the text entered by the user.
     * @return the address.
     * @throws BoardException if it isn't valid.
     */
    public static BoardAddress parse(final String value) throws BoardException {
        String text = value.trim();
        switch (text.toLowerCase(Locale.ROOT)) {
            case "simulator":
                return new BoardAddress(text, Protocol.LINK, "", 0, 0);
            case "simulator:firmata":
                return new BoardAddress(text, Protocol.FIRMATA, "", 0, 0);
            case "simulator:uart":
                return new BoardAddress(text, Protocol.UART, "", 0, 0);
            default:
                break;
        }
        Matcher url = URL.matcher(text);
        if (url.matches()) {
            Protocol protocol = Protocol.valueOf(url.group(1).toUpperCase(Locale.ROOT));
            Matcher network = NETWORK.matcher(url.group(2));
            if (network.matches()) {
                int port = Integer.parseInt(network.group(2));
                if (port > 0 && port < 65536) {
                    return new BoardAddress(text, protocol, network.group(1), port, 0);
                }
            } else if (protocol != Protocol.LINK && !url.group(2).contains(":")) {
                int baud = url.group(3) == null ? DEFAULT_BAUD : Integer.parseInt(url.group(3));
                return new BoardAddress(text, protocol, url.group(2), 0, baud);
            }
        }
        throw new BoardException(BoardException.SETTINGS, "\"" + text + "\" isn't a connection. Use simulator, "
                + "simulator:firmata, simulator:uart, link://127.0.0.1:19102, firmata://COM5?baud=57600 or uart://COM5?baud=38400.");
    }

    public Protocol getProtocol() {
        return protocol;
    }

    /**
     * Returns true if a simulator must be started for this address.
     */
    public boolean isSimulator() {
        return target.isEmpty();
    }

    /**
     * Returns true for a serial port, i.e. for real hardware.
     */
    public boolean isSerial() {
        return !isSimulator() && port == 0;
    }

    /**
     * Returns the host or the name of the serial port.
     */
    public String getTarget() {
        return target;
    }

    public int getPort() {
        return port;
    }

    public int getBaud() {
        return baud;
    }

    @Override
    public boolean equals(final Object other) {
        return other instanceof BoardAddress && ((BoardAddress) other).text.equals(text);
    }

    @Override
    public int hashCode() {
        return Objects.hash(text);
    }

    @Override
    public String toString() {
        return text;
    }
}
