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

import org.junit.jupiter.api.Test;

class SerialPortsTest {

    private static final String DEVICES = String.join("\r\n", "",
            "HKEY_LOCAL_MACHINE\\SYSTEM\\...\\3&11583659&0&B3",
            "    FriendlyName    REG_SZ    Intel(R) Active Management Technology - SOL (COM3)", "",
            "HKEY_LOCAL_MACHINE\\SYSTEM\\...\\3&11583659&0&A0", "    FriendlyName    REG_SZ    PCI Serial Port (COM1)",
            "");

    @Test
    void thePortForTheMaintenanceOfTheComputerIsNoBoard() {
        assertEquals("Intel(R) Active Management Technology - SOL", SerialPorts.management(DEVICES, "COM3"));
        assertEquals("Intel(R) Active Management Technology - SOL", SerialPorts.management(DEVICES, "com3"));
    }

    @Test
    void otherPortsAreAccepted() {
        for (String port : new String[] {"COM1", "COM30", "COM5", "/dev/ttyACM0"}) {
            assertEquals("", SerialPorts.management(DEVICES, port));
        }
        assertEquals("", SerialPorts.management("", "COM3"));
    }

    /** Asks this computer for the names of its devices. No port is opened. */
    @Test
    void anUnknownPortIsAccepted() {
        assertDoesNotThrow(() -> SerialPorts.check("COM250"));
    }
}
