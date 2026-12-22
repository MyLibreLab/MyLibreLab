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
 * A stream of bytes to a board.
 */
interface Transport extends Closeable {

    void write(byte[] data) throws IOException;

    /**
     * Reads the bytes which have arrived.
     *
     * @param timeoutMillis how long to wait for the first byte.
     * @return the bytes, empty after the timeout.
     * @throws IOException if the connection is lost.
     */
    byte[] read(int timeoutMillis) throws IOException;
}
