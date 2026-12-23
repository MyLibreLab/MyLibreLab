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
import java.util.Arrays;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import org.jetbrains.annotations.Nullable;

/**
 * The settings of a board in a diagram. They are plain values which the element and its dialog
 * exchange; they are checked when they are used.
 */
@SuppressWarnings("java:S1104")
public final class BoardSettings {

    /** The connection, see {@link BoardAddress}. */
    public String connection = "simulator";
    /** The schematic of PyVSM or SimulIDE, relative to the folder of the diagram if possible. */
    public String plant = "";
    /** A HEX or ELF file to simulate instead of the one in the schematic, or empty. */
    public String firmware = "";
    /** The folder or program of the simulator, or empty to search for it. */
    public String pyvsm = "";
    /** The pins for Firmata and for programs created from the diagram. */
    public String pins = "";
    /** The saved description of the signals. */
    public String description = "";
    /** The folder of the diagram. */
    public File folder = new File("");

    /**
     * Returns true if the diagram uses the pins of the board itself, i.e. the board has no program of
     * its own.
     */
    public boolean usesPins() throws BoardException {
        return BoardAddress.parse(connection).getProtocol() == BoardAddress.Protocol.FIRMATA;
    }

    boolean isPinConnection() {
        try {
            return usesPins();
        } catch (BoardException e) {
            return false;
        }
    }

    /**
     * Returns the signals which the element offers.
     *
     * @throws BoardException if the settings are wrong.
     */
    public BoardDescription getSignals() throws BoardException {
        return usesPins() ? BoardDescription.ofPins(pins) : BoardDescription.parse(description);
    }

    /**
     * Creates the connector for these settings.
     *
     * @throws BoardException if the settings are wrong.
     */
    public BoardConnector createConnector() throws BoardException {
        BoardAddress address = BoardAddress.parse(connection);
        if (usesPins()) {
            for (Signal signal : getSignals().getSignals()) {
                if (PicTarget.isPin(signal.getPin())) {
                    throw new BoardException(BoardException.SETTINGS,
                            "The pin " + signal.getPin()
                                    + " belongs to a PIC. There is no StandardFirmata for PICs, so the "
                                    + "diagram can't use its pins directly. Create a program from the diagram instead.");
                }
            }
        }
        if (!address.isSimulator()) {
            return new BoardConnector(address, getSignals(), null);
        }
        if (plant.isBlank()) {
            throw new BoardException(BoardException.SETTINGS, "Choose the plant file of the simulator.");
        }
        return new BoardConnector(address, getSignals(),
                new Simulator.Settings(resolve(plant), firmware.isBlank() ? null : resolve(firmware), pyvsm));
    }

    /**
     * Connects to the board and asks for its signals.
     *
     * @param progress is told what is going on.
     * @return the description. If the pins are used by the diagram it consists of these pins.
     * @throws IOException if there is no connection.
     * @throws BoardException if the settings are wrong or the board can't describe itself.
     */
    public BoardDescription readDescription(final Consumer<String> progress) throws IOException, BoardException {
        BoardAddress address = BoardAddress.parse(connection);
        BoardSettings used = new BoardSettings();
        used.connection = connection;
        used.plant = plant;
        used.firmware = firmware;
        used.pyvsm = pyvsm;
        used.pins = pins;
        used.folder = folder;
        if (address.getProtocol() == BoardAddress.Protocol.UART) {
            if (!address.isSimulator()) {
                throw new BoardException(BoardException.SETTINGS,
                        "A board with its own firmware can't describe its signals. "
                                + "Read them from the simulator first, then change the connection.");
            }
            // The lines of the firmware are part of the description sent by the simulator.
            used.connection = "simulator";
        }
        if (address.isSimulator() && !used.usesPins() && SimulideCircuit.isCircuit(resolve(plant))) {
            return Simulide.readDescription(resolve(plant), pyvsm);
        }
        try (BoardConnector connector = used.createConnector(); BoardConnection board = connector.open(progress)) {
            return board.getDescription();
        }
    }

    /**
     * Returns a list of pins with another separator and without empty entries.
     */
    static String joinPins(final String pins, final String separator) {
        return Arrays.stream(pins.split("[;\\r\\n]")).map(String::strip).filter(pin -> !pin.isEmpty())
                .collect(Collectors.joining(separator));
    }

    private File resolve(final String name) {
        File file = new File(name.trim());
        return file.isAbsolute() ? file : new File(folder, name.trim());
    }

    /**
     * Returns the name of a file as it is saved: relative if it is inside of the folder of the diagram.
     */
    public static String relativize(@Nullable final File folder, final File file) {
        if (folder != null) {
            java.nio.file.Path base = folder.getAbsoluteFile().toPath().normalize();
            java.nio.file.Path path = file.getAbsoluteFile().toPath().normalize();
            if (path.startsWith(base)) {
                return base.relativize(path).toString().replace(File.separatorChar, '/');
            }
        }
        return file.getAbsolutePath();
    }
}
