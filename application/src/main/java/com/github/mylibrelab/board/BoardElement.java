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

import java.util.List;

/**
 * An element of a diagram which stands for a board. The Board element implements it, so the diagram
 * can
 * be translated into a program for the board.
 */
public interface BoardElement {

    /** The number of outputs of the element before those of the signals: connected, status and time. */
    int FIRST_OUTPUT = 3;
    /** The number of inputs of the element before those of the signals: run and reset. */
    int FIRST_INPUT = 2;

    /**
     * Returns the signals in the order of the pins, outputs of the element first.
     */
    List<Signal> getSignals();
}
