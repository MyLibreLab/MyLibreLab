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

package com.github.mylibrelab.ui.palette;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.swing.SwingUtilities;

import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

class ElementPaletteModuleTest {

    private static final ElementPaletteModule.Handler NOTHING = new ElementPaletteModule.Handler() {
        @Override
        public void startAdding(@NotNull final PaletteEntry element) {
            // Not needed here.
        }

        @Override
        public void insert(@NotNull final PaletteEntry element) {
            // Not needed here.
        }

        @Override
        public void manage(@NotNull final PaletteEntry category) {
            // Not needed here.
        }
    };

    @Test
    void elementsAreNotReadOnTheUiThread() throws Exception {
        CountDownLatch loaded = new CountDownLatch(1);
        AtomicBoolean notifiedOnUiThread = new AtomicBoolean();
        ElementPaletteModule module = new ElementPaletteModule("../elements", NOTHING);
        SwingUtilities.invokeAndWait(() -> {
            module.show(PaletteCatalog.CIRCUIT);
            module.addListener(() -> {
                if (module.getRoot() != null) {
                    notifiedOnUiThread.set(SwingUtilities.isEventDispatchThread());
                    loaded.countDown();
                }
            });
            module.preload();
            // The result is handed over later by another event.
            assertNull(module.getRoot());
        });
        assertTrue(loaded.await(60, TimeUnit.SECONDS));
        assertTrue(notifiedOnUiThread.get());
        SwingUtilities.invokeAndWait(() -> assertNotNull(module.getRoot()));
    }

    @Test
    void remembersTheOpenCategoryOfEachPanel() throws Exception {
        CountDownLatch loaded = new CountDownLatch(2);
        ElementPaletteModule module = new ElementPaletteModule("../elements", NOTHING);
        SwingUtilities.invokeAndWait(() -> {
            module.addListener(loaded::countDown);
            module.preload();
        });
        assertTrue(loaded.await(60, TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(() -> {
            module.show(PaletteCatalog.CIRCUIT);
            PaletteEntry category = module.getRoot().getChildren().stream().filter(PaletteEntry::isCategory).findFirst()
                    .orElseThrow();
            module.open(category);
            module.show(PaletteCatalog.FRONT);
            assertEquals(module.getRoot(), module.getOpenCategory());
            module.show(PaletteCatalog.CIRCUIT + "/");
            assertEquals(category, module.getOpenCategory());
        });
    }
}
