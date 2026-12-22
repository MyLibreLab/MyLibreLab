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

/**
 * A board or simulator which refuses a request or can't be used. The message is meant for the user.
 */
public class BoardException extends Exception {

    /** The server speaks another version of the protocol. */
    public static final String VERSION_MISMATCH = "version_mismatch";
    /** The simulator can't be started or has ended. */
    public static final String SIMULATOR = "simulator";
    /** The settings of the element are wrong. */
    public static final String SETTINGS = "settings";
    /** The board doesn't answer. */
    public static final String NO_ANSWER = "no_answer";
    /** The connection doesn't offer this function. */
    public static final String UNSUPPORTED = "unsupported";

    private static final long serialVersionUID = 1L;

    private final String code;

    public BoardException(final String code, final String message) {
        super(message);
        this.code = code;
    }

    /**
     * Returns the reason for programs, either one of the constants or an error code of Board Link.
     */
    public String getCode() {
        return code;
    }

    /**
     * Returns true if another attempt with the same settings can't succeed.
     */
    public boolean isPermanent() {
        return VERSION_MISMATCH.equals(code) || SIMULATOR.equals(code) || SETTINGS.equals(code);
    }
}
