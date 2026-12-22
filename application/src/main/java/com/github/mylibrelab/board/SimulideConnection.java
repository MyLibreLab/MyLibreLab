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
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

/**
 * A connection to the signals of a circuit in SimulIDE.
 */
final class SimulideConnection implements BoardConnection {

    private final SimulideLink link;
    private final SimulideProfile profile;
    private final Transport port;
    /** The lines of the firmware have the same meaning as for a real board. */
    @Nullable
    private final UartConnection uart;

    SimulideConnection(final SimulideLink link, final SimulideProfile profile) throws BoardException {
        this.link = link;
        this.profile = profile;
        port = link.openPort();
        boolean used = profile.getDescription().getSignals().stream().anyMatch(signal -> signal.getUart() != null);
        uart = used ? new UartConnection(port, profile.getDescription()) : null;
    }

    @Override
    public BoardDescription getDescription() {
        return profile.getDescription();
    }

    @Override
    public State exchange(final Map<String, Object> inputs) throws IOException, BoardException {
        Map<String, String> commands = new LinkedHashMap<>();
        inputs.forEach((name, value) -> profile.write(name, value, commands));
        if (!commands.isEmpty()) {
            link.set(commands);
        }
        SimulideLink.State state = link.getState();
        Map<String, Object> values = new LinkedHashMap<>();
        if (uart != null && (!state.paused || !inputs.isEmpty())) {
            values.putAll(uart.exchange(inputs).getValues());
        }
        values.putAll(profile.read(state.values));
        return new State(values, state.seconds, note(state));
    }

    private static String note(final SimulideLink.State state) {
        if (state.paused) {
            return "paused";
        }
        return Double.isNaN(state.speed) ? "" : String.format(Locale.ROOT, "%.0f %% of real time", state.speed * 100);
    }

    @Override
    public void control(final Action action) throws IOException, BoardException {
        if (action == Action.RESET) {
            link.send("L " + profile.getResetPin());
        } else if (action == Action.PAUSE || link.getState().paused) {
            throw new BoardException(BoardException.UNSUPPORTED,
                    "SimulIDE can only be paused and continued in its own window.");
        }
    }

    @Override
    public void close() throws IOException {
        port.close();
    }
}
