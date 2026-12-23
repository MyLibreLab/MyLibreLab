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

package Peditor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import VisualLogic.variables.VSDouble;
import VisualLogic.variables.VSInteger;

class ValueEditorTest {

    @Test
    void theValueIsLimitedToTheRange() {
        VSInteger value = new VSInteger(5);
        IntegerEditor editor = new IntegerEditor(null, value, 0, 10);
        assertEquals("5", editor.getText());
        editor.setText("42");
        editor.changed();
        assertEquals(10, value.getValue());
        editor.setText(" -3 ");
        editor.changed();
        assertEquals(0, value.getValue());
    }

    @Test
    void aCommaIsAcceptedAsDecimalSeparator() {
        VSDouble value = new VSDouble(0);
        DoubleEditor editor = new DoubleEditor(null, value, -100, 100);
        editor.setText("1,5");
        editor.changed();
        assertEquals(1.5, value.getValue());
    }

    @Test
    void theToolTipNamesTheRange() {
        String text = new IntegerEditor(null, new VSInteger(1), 0, 255).getToolTipText();
        assertTrue(text.contains("0") && text.contains("255"), text);
    }
}
