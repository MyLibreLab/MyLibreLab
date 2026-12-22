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

/**
 * A board in a simulator which was started by MyLibreLab.
 */
interface SimulatedBoard extends Closeable {

    /**
     * Connects to the signals of the board, see the connection {@code simulator}.
     */
    BoardConnection openLink() throws IOException, BoardException;

    /**
     * Connects to the serial interface of the board.
     *
     * @param baud the speed, used by simulators which simulate every bit.
     */
    Transport openUart(int baud) throws IOException, BoardException;

    /**
     * Returns the speed of the serial interface for the lines of the firmware.
     */
    int getBaud();

    /**
     * Checks that the simulator still runs.
     *
     * @throws BoardException if it has ended. The message contains the reason if it is known.
     */
    void check() throws BoardException;

    @Override
    void close();
}
