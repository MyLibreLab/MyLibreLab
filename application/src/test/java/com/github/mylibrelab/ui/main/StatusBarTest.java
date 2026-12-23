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

package com.github.mylibrelab.ui.main;

import static org.junit.jupiter.api.Assertions.assertEquals;

import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;

class StatusBarTest {

    @Test
    void keepsItsHeightInAllStates() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            StatusBar bar = new StatusBar();
            int height = bar.getPreferredSize().height;
            for (StatusBar.State state : StatusBar.State.values()) {
                bar.setState(state);
                bar.setHint("");
                assertEquals(height, bar.getPreferredSize().height, state.name());
                bar.setHint("Hint");
                assertEquals(height, bar.getPreferredSize().height, state.name());
                assertEquals(state, bar.getState());
            }
        });
    }
}
