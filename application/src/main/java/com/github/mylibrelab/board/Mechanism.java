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
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import org.jetbrains.annotations.Nullable;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * A mechanism exported by FreeCAD NX-Style, with or without a simulated board which controls it.
 *
 * <p>
 * The exported file contains its own server for Board Link. It needs Python, but no FreeCAD. A
 * wiring file names the mechanism, the schematic of PyVSM and the wires between them. Then the
 * mechanism controls the simulated time of the board, so both have the same.
 */
final class Mechanism {

    static final String EXTENSION = "fmu";
    private static final String WIRING = ".wiring.json";
    private static final String KEY_FIRMWARE = "firmware";
    /** NX-Style looks for a running mechanism there. Another port is used if it is taken. */
    private static final int PORT = 19110;

    private Mechanism() {}

    static boolean isMechanism(final File plant) {
        return plant.getName().toLowerCase(Locale.ROOT).endsWith("." + EXTENSION) || isWiring(plant);
    }

    private static boolean isWiring(final File plant) {
        return plant.getName().toLowerCase(Locale.ROOT).endsWith(WIRING);
    }

    /**
     * Prepares the start of a mechanism. The board of a wiring file is started here.
     *
     * @param plant the mechanism or the wiring file.
     * @param firmware the firmware for the board instead of the one in the wiring file, or null.
     * @param location Python for a mechanism and PyVSM for a wiring file, or an empty string to search.
     * @param progress is told what is going on.
     * @return the program.
     * @throws BoardException if something is missing.
     */
    static Simulator.Program program(final File plant, @Nullable final File firmware, final String location,
            final Consumer<String> progress) throws BoardException {
        if (!isWiring(plant)) {
            if (firmware != null) {
                throw new BoardException(BoardException.SETTINGS, "The mechanism " + plant.getName()
                        + " has no board, so it can't use a firmware. Choose a wiring file (*" + WIRING
                        + ") or remove the firmware.");
            }
            progress.accept("Starting the mechanism...");
            return new Simulator.Program("The mechanism", command(plant, location), null, null);
        }
        JSONObject wiring;
        try {
            wiring = new JSONObject(Files.readString(plant.toPath(), StandardCharsets.UTF_8));
        } catch (IOException | JSONException e) {
            throw new BoardException(BoardException.SETTINGS,
                    plant.getName() + " isn't a wiring file: " + e.getMessage());
        }
        List<String> command = command(file(plant, wiring, "mechanism"), "");
        File used = firmware == null && wiring.has(KEY_FIRMWARE) ? file(plant, wiring, KEY_FIRMWARE) : firmware;
        Simulator board =
                Simulator.openAlone(new Simulator.Settings(file(plant, wiring, "board"), used, location), progress);
        command.addAll(List.of("--wiring", plant.getPath(), "--board", board.getHost() + ":" + board.getPort()));
        progress.accept("Starting the mechanism...");
        return new Simulator.Program("The mechanism", command, null, board);
    }

    private static File file(final File wiring, final JSONObject json, final String key) throws BoardException {
        String name = json.optString(key);
        File file = new File(name).isAbsolute() ? new File(name) : new File(wiring.getParentFile(), name);
        if (name.isBlank() || !file.isFile()) {
            throw new BoardException(BoardException.SETTINGS, "The " + key + " in " + wiring.getName()
                    + (name.isBlank() ? " is missing." : " doesn't exist: " + file));
        }
        return file;
    }

    /** Python runs the file itself. Options after its name are for the server in it. */
    private static List<String> command(final File mechanism, final String location) throws BoardException {
        File python = location.isBlank() ? PyVsmLocator.pythonOnPath(System.getenv()) : new File(location.trim());
        if (python == null || !python.isFile()) {
            throw new BoardException(BoardException.SIMULATOR, "A mechanism needs Python 3.9 or newer, but "
                    + (python == null ? "there is no python on the PATH." : python + " is no program.")
                    + " Choose the program of Python with the property \"Simulator\".");
        }
        return new ArrayList<>(List.of(python.getPath(), "-I", mechanism.getPath(), "--port", String.valueOf(PORT),
                "--or-free", "--exit-with-stdin"));
    }
}
