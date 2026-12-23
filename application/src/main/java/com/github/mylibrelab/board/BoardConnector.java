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
import java.util.function.Consumer;

import org.jetbrains.annotations.Nullable;

/**
 * Opens the connection chosen by the user, again if it was lost.
 */
public class BoardConnector implements Closeable {

    /** The speed of StandardFirmata. */
    private static final int FIRMATA_BAUD = 57600;

    private final BoardAddress address;
    private final BoardDescription description;
    private final Simulator.Settings settings;
    private SimulatedBoard simulator;

    /**
     * Creates a connector.
     *
     * @param address the board.
     * @param description the saved description or list of pins, used if the board can't describe
     *        itself.
     * @param settings what to simulate, null if the address isn't a simulator.
     */
    public BoardConnector(final BoardAddress address, final BoardDescription description,
            @Nullable final Simulator.Settings settings) {
        this.address = address;
        this.description = description;
        this.settings = settings;
    }

    /**
     * Opens the connection.
     *
     * @param progress is told what is going on.
     * @return the connection.
     * @throws IOException if there is nobody at the address. It can be tried again.
     * @throws BoardException if the board can't be used.
     */
    public BoardConnection open(final Consumer<String> progress) throws IOException, BoardException {
        if (address.isSimulator()) {
            if (simulator == null) {
                simulator = SimulideCircuit.isCircuit(settings.plant()) ? Simulide.open(settings, progress)
                        : Simulator.open(settings, progress);
            }
            simulator.check();
        }
        progress.accept("Connecting...");
        if (address.getProtocol() == BoardAddress.Protocol.LINK) {
            BoardConnection connection = address.isSimulator() ? simulator.openLink()
                    : new LinkConnection(address.getTarget(), address.getPort());
            try {
                description.checkUnits(connection.getDescription());
            } catch (BoardException e) {
                connection.close();
                throw e;
            }
            return connection;
        }
        Transport transport = openTransport();
        if (address.getProtocol() == BoardAddress.Protocol.FIRMATA) {
            return new FirmataConnection(transport, description, address.isSerial());
        }
        try {
            return new UartConnection(transport, description);
        } catch (BoardException e) {
            transport.close();
            throw e;
        }
    }

    private Transport openTransport() throws IOException, BoardException {
        if (address.isSimulator()) {
            return simulator.openUart(address.getProtocol() == BoardAddress.Protocol.FIRMATA ? FIRMATA_BAUD
                    : simulator.getBaud());
        }
        if (address.isSerial()) {
            SerialPorts.check(address.getTarget());
            return new SerialTransport(address.getTarget(), address.getBaud());
        }
        return new TcpTransport(address.getTarget(), address.getPort());
    }

    /**
     * Explains why a connection was lost.
     *
     * @throws BoardException if the simulator has ended.
     */
    void check() throws BoardException {
        if (simulator != null) {
            simulator.check();
        }
    }

    @Override
    public void close() {
        if (simulator != null) {
            simulator.close();
            simulator = null;
        }
    }

    /**
     * Connects to a server with the old protocol if it doesn't know Board Link. This is for the
     * elements
     * of the CHC-102WR and CHA-102WR, whose signals are known without a description.
     *
     * @param host the address of PyVSM.
     * @param port the port.
     * @param signals the signals of the machine.
     * @return the connector.
     */
    public static BoardConnector withLegacyProtocol(final String host, final int port, final BoardDescription signals) {
        return new BoardConnector(null, signals, null) {
            @Override
            public BoardConnection open(final Consumer<String> progress) throws IOException, BoardException {
                try {
                    return new LinkConnection(host, port);
                } catch (BoardException e) {
                    if (!BoardException.VERSION_MISMATCH.equals(e.getCode())) {
                        throw e;
                    }
                    return new LegacyConnection(host, port, signals);
                }
            }
        };
    }
}
