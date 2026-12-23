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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Rectangle;
import java.util.List;

import org.junit.jupiter.api.Test;

class WindowLayoutTest {

    private static final Rectangle LAPTOP = new Rectangle(0, 0, 1280, 720);
    private static final Rectangle LARGE = new Rectangle(1280, 0, 3840, 2160);

    @Test
    void keepsVisibleWindows() {
        Rectangle window = new Rectangle(1400, 100, 1500, 1000);
        assertEquals(window, WindowLayout.fit(window, List.of(LAPTOP, LARGE)));
    }

    @Test
    void movesWindowsOfMissingScreens() {
        Rectangle window = WindowLayout.fit(new Rectangle(1400, 100, 1500, 1000), List.of(LAPTOP));
        assertEquals(LAPTOP, window);
    }

    @Test
    void titleBarIsReachable() {
        assertTrue(LAPTOP.contains(WindowLayout.fit(new Rectangle(100, -300, 1000, 650), List.of(LAPTOP))));
        assertTrue(LAPTOP.contains(WindowLayout.fit(new Rectangle(1250, 10, 1000, 650), List.of(LAPTOP))));
    }

    @Test
    void hasUsefulSizeAtFirstStart() {
        Rectangle window = WindowLayout.fit(null, List.of(LAPTOP));
        assertTrue(LAPTOP.contains(window));
        assertTrue(window.width >= 1000 && window.height >= 600);
        assertTrue(WindowLayout.fit(new Rectangle(0, 0, 10, 10), List.of(LAPTOP)).width >= 900);
    }
}
