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

import java.io.Closeable;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * A connection to a real or simulated board. It is used by one thread at a time.
 */
public interface BoardConnection extends Closeable {

    /** The commands for a simulation. */
    enum Action {
        RUN,
        PAUSE,
        RESET
    }

    /**
     * The values of the board at a point in time.
     */
    final class State {
        private final Map<String, Object> values;
        private final double seconds;
        private final String note;

        State(final Map<String, Object> values, final double seconds, final String note) {
            this.values = Collections.unmodifiableMap(values);
            this.seconds = seconds;
            this.note = note;
        }

        /**
         * Returns the outputs of the board which are known.
         */
        public Map<String, Object> getValues() {
            return values;
        }

        /**
         * Returns the simulated time or, for a real board, the time since the connection was opened.
         */
        public double getSeconds() {
            return seconds;
        }

        /**
         * Returns the speed or the state of the board for the user, or an empty string.
         */
        public String getNote() {
            return note;
        }
    }

    BoardDescription getDescription();

    /**
     * Writes values and reads the current ones.
     *
     * @param inputs the values to write, already converted by their signals.
     * @return the state of the board.
     * @throws IOException if the connection is lost.
     * @throws BoardException if the board refuses a value or has failed. The connection can still be
     *         used.
     */
    State exchange(Map<String, Object> inputs) throws IOException, BoardException;

    /**
     * Controls the simulation.
     *
     * @param action the command.
     * @throws IOException if the connection is lost.
     * @throws BoardException if it isn't a simulation or the simulation has failed.
     */
    default void control(final Action action) throws IOException, BoardException {
        throw new BoardException(BoardException.UNSUPPORTED, "Run and reset need a connection to the simulator.");
    }

    /**
     * Returns the signals which exist in the description but can't be reached with this connection,
     * such
     * as a simulated switch if a real board is used.
     */
    default List<Signal> getUnavailable() {
        return Collections.emptyList();
    }
}
