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

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.HexFormat;
import java.util.Map;

import org.junit.jupiter.api.Test;

class FirmataConnectionTest {

    private static final HexFormat HEX = HexFormat.of();

    /**
     * A board with the pins 0 (digital, pullup), 1 (digital, pwm with 8 bits) and 2 (analog channel 0).
     */
    private static final class FakeBoard implements Transport {
        final StringBuilder sent = new StringBuilder();
        final ByteArrayOutputStream pending = new ByteArrayOutputStream();
        boolean closed;

        void send(final String hex) {
            pending.writeBytes(HEX.parseHex(hex));
        }

        @Override
        public void write(final byte[] data) {
            String text = HEX.formatHex(data);
            sent.append(text).append(' ');
            if ("f9".equals(text)) {
                send("f90205");
            } else if (text.startsWith("f06bf7")) {
                send("f06c" + "00010b01" + "7f" + "000101010308" + "7f" + "00010101020a" + "7f" + "f7");
                send("f06a7f7f00f7");
            }
        }

        @Override
        public byte[] read(final int timeoutMillis) {
            byte[] data = pending.toByteArray();
            pending.reset();
            return data;
        }

        @Override
        public void close() {
            closed = true;
        }
    }

    private static final String PINS = "button: D0 pullup; heat: D1 pwm; knob: A0 analog";

    @Test
    void valuesAreTranslated() throws Exception {
        FakeBoard board = new FakeBoard();
        FirmataConnection connection = new FirmataConnection(board, BoardDescription.ofPins(PINS), false);
        assertTrue(board.sent.toString().contains("f4000b"), "pullup");
        assertTrue(board.sent.toString().contains("f40103"), "pwm");
        assertTrue(board.sent.toString().contains("c001"), "analog report of channel 0");
        assertTrue(board.sent.toString().contains("d001"), "digital report of port 0");
        board.sent.setLength(0);
        assertTrue(connection.exchange(Map.of("heat", 0.5)).getValues().isEmpty(), "nothing was received yet");
        assertEquals("f06f010001f7 ", board.sent.toString());
        board.send("900100");
        board.send("e07f07");
        Map<String, Object> values = connection.exchange(Map.of()).getValues();
        assertEquals(Map.of("button", true, "knob", 1023), values);
        board.send("900000e0");
        assertEquals(false, connection.exchange(Map.of()).getValues().get("button"));
        board.send("0000");
        assertEquals(0, connection.exchange(Map.of()).getValues().get("knob"), "a message in two parts");
        board.sent.setLength(0);
        connection.close();
        assertEquals("f06f010000f7 ", board.sent.toString(), "outputs are switched off");
        assertTrue(board.closed);
    }

    @Test
    void aRestartOfTheBoardIsNoticed() throws Exception {
        FakeBoard board = new FakeBoard();
        try (FirmataConnection connection = new FirmataConnection(board, BoardDescription.ofPins(PINS), false)) {
            board.send("f90205");
            assertThrows(IOException.class, () -> connection.exchange(Map.of()));
        }
    }

    @Test
    void impossibleModesAreExplained() throws BoardException {
        for (String pin : new String[] {"x: D0 pwm", "x: D1 analog", "x: A5 analog", "x: D77 output",
                "x: FOO output"}) {
            FakeBoard board = new FakeBoard();
            BoardDescription pins = BoardDescription.ofPins(pin);
            BoardException e = assertThrows(BoardException.class, () -> new FirmataConnection(board, pins, false));
            assertTrue(e.isPermanent() && board.closed, e.getMessage());
        }
    }
}
