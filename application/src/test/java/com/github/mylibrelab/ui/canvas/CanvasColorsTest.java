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

import static org.junit.jupiter.api.Assertions.*;

import java.awt.Color;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.github.mylibrelab.ui.ThemeColors;

import VisualLogic.ExternalIF;
import VisualLogic.VSDataType;

class CanvasColorsTest {

    @ParameterizedTest
    @ValueSource(ints = {ExternalIF.C_BOOLEAN, ExternalIF.C_INTEGER, ExternalIF.C_DOUBLE, ExternalIF.C_STRING,
            ExternalIF.C_BYTE, ExternalIF.C_GROUP, ExternalIF.C_COLOR, ExternalIF.C_IMAGE, ExternalIF.C_CANVAS,
            ExternalIF.C_FONT, ExternalIF.C_FLOWINFO, ExternalIF.C_VARIANT})
    void wiresAreVisibleOnWhiteAndGray(final int type) {
        Color color = VSDataType.getCoorFromDataType(type);
        assertTrue(ThemeColors.contrast(color, Color.WHITE) >= CanvasColors.WIRE_CONTRAST);
        assertTrue(
                ThemeColors.contrast(CanvasColors.softWire(color), CanvasColors.SOFT) >= CanvasColors.WIRE_CONTRAST);
    }

    @Test
    void linesOfElementsAreEasyToSeeOnGray() {
        assertTrue(ThemeColors.contrast(Color.BLACK, CanvasColors.SOFT) >= 12);
        assertEquals(Color.BLACK, CanvasColors.softWire(Color.BLACK));
        assertEquals(Color.BLUE, CanvasColors.softWire(Color.BLUE));
    }
}
