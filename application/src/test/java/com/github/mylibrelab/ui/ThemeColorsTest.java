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

package com.github.mylibrelab.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.util.List;

import javax.swing.UIManager;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.github.weisj.darklaf.LafManager;
import com.github.weisj.darklaf.theme.DarculaTheme;
import com.github.weisj.darklaf.theme.IntelliJTheme;

class ThemeColorsTest {

    @Test
    void contrastOfWcag() {
        assertEquals(21, ThemeColors.contrast(Color.BLACK, Color.WHITE), 0.01);
        assertEquals(1, ThemeColors.contrast(Color.RED, Color.RED), 0.01);
        assertEquals(4.54, ThemeColors.contrast(new Color(0x767676), Color.WHITE), 0.01);
    }

    @Test
    void readableColorsAreKept() {
        assertEquals(Color.BLACK, ThemeColors.readable(Color.BLACK, Color.WHITE));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void textsAreReadable(final boolean dark) {
        LafManager.install(dark ? new DarculaTheme() : new IntelliJTheme());
        for (Color background : List.of(ThemeColors.background(), UIManager.getColor("List.background"))) {
            for (Color text : List.of(ThemeColors.text(), ThemeColors.secondaryText(background),
                    ThemeColors.accent(background), ThemeColors.success(background), ThemeColors.warning(background),
                    ThemeColors.error(background))) {
                assertTrue(ThemeColors.contrast(text, background) >= ThemeColors.TEXT_CONTRAST,
                        text + " on " + background);
            }
        }
    }
}
