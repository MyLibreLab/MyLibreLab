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
package com.github.mylibrelab.ui.canvas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.github.mylibrelab.resources.Resources;

import VisualLogic.Draht;
import VisualLogic.ExternalIF;
import VisualLogic.JPin;

class PinConnectionTest {

    private static JPin pin(final byte direction, final int type) {
        JPin pin = new JPin(null, 0, 1);
        pin.pinIO = direction;
        pin.dataType = type;
        return pin;
    }

    @Test
    void aWireEndsAtAFreeInputOfTheSameType() {
        assertNull(PinConnection.getEndProblem(ExternalIF.C_DOUBLE, pin(JPin.PIN_INPUT, ExternalIF.C_DOUBLE)));
        assertTrue(PinConnection.canEndAt(ExternalIF.C_DOUBLE, pin(JPin.PIN_INPUT_OUTPUT, ExternalIF.C_DOUBLE)));
    }

    @Test
    void anyTypeFitsToEveryType() {
        assertTrue(PinConnection.canEndAt(ExternalIF.C_VARIANT, pin(JPin.PIN_INPUT, ExternalIF.C_DOUBLE)));
        assertTrue(PinConnection.canEndAt(ExternalIF.C_DOUBLE, pin(JPin.PIN_INPUT, ExternalIF.C_VARIANT)));
    }

    @Test
    void theReasonNamesBothTypes() {
        assertEquals("Double does not fit to Boolean",
                PinConnection.getEndProblem(ExternalIF.C_DOUBLE, pin(JPin.PIN_INPUT, ExternalIF.C_BOOLEAN)));
    }

    @Test
    void aWireDoesNotEndAtAnOutputOrAUsedInput() {
        JPin used = pin(JPin.PIN_INPUT, ExternalIF.C_DOUBLE);
        used.draht = new Draht(0, null, 0, 0, 0, 0);
        assertEquals(Resources.getString("connect.inputUsed"), PinConnection.getEndProblem(ExternalIF.C_DOUBLE, used));
        assertEquals(Resources.getString("connect.endsAtInput"),
                PinConnection.getEndProblem(ExternalIF.C_DOUBLE, pin(JPin.PIN_OUTPUT, ExternalIF.C_DOUBLE)));
        assertFalse(PinConnection.canEndAt(ExternalIF.C_DOUBLE, used));
    }

    @Test
    void aWireStartsAtAFreeOutput() {
        assertNull(PinConnection.getStartProblem(pin(JPin.PIN_OUTPUT, ExternalIF.C_DOUBLE)));
        assertEquals(Resources.getString("connect.startsAtOutput"),
                PinConnection.getStartProblem(pin(JPin.PIN_INPUT, ExternalIF.C_DOUBLE)));
    }
}
