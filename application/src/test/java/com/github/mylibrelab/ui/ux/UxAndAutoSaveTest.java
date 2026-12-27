/*
 * Copyright (C) 2026 MyLibreLab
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

package com.github.mylibrelab.ui.ux;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Point;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.github.mylibrelab.model.DiagramDocument;
import com.github.mylibrelab.model.DiagramPanel;

class UxAndAutoSaveTest {

    @TempDir
    Path tempDir;

    @Test
    void commandPaletteFuzzyFilterRanksPrefixSubstringAndSubsequence() {
        List<CommandPaletteDialog.CommandEntry> commands = List.of(
                new CommandPaletteDialog.CommandEntry("Debug", "Toggle Breakpoint", "F9", () -> {
                }),
                new CommandPaletteDialog.CommandEntry("View", "Fit to Window", "Ctrl+0", () -> {
                }),
                new CommandPaletteDialog.CommandEntry("File", "Export as JSON", "", () -> {
                }),
                new CommandPaletteDialog.CommandEntry("Edit", "Clean Up Wires", "Ctrl+Shift+U", () -> {
                }));

        List<CommandPaletteDialog.CommandEntry> exactPrefix = CommandPaletteDialog.filterCommands(commands, "fit");
        assertTrue(exactPrefix.size() >= 1);
        assertEquals("Fit to Window", exactPrefix.get(0).title());

        List<CommandPaletteDialog.CommandEntry> fuzzy = CommandPaletteDialog.filterCommands(commands, "tbp");
        assertEquals(1, fuzzy.size());
        assertEquals("Toggle Breakpoint", fuzzy.get(0).title());

        assertEquals(4, CommandPaletteDialog.filterCommands(commands, "").size());
    }

    @Test
    void minimapProjectionMapsWorldAndMiniCoordinatesConsistently() {
        CanvasMinimapDialog.Projection proj = CanvasMinimapDialog.computeProjection(320, 240, 1600, 1200);
        assertTrue(proj.scale() > 0.0 && proj.scale() < 1.0);
        int mx = proj.toMiniX(800);
        int my = proj.toMiniY(600);
        Point back = proj.toWorld(mx, my);
        assertEquals(800, back.x, 8);
        assertEquals(600, back.y, 8);
    }

    @Test
    void autoSaveManagerPersistsRecoversAndPrunesAtomicJsonSnapshots() throws IOException {
        AutoSaveManager manager = new AutoSaveManager(tempDir.resolve("autosave"));
        DiagramDocument doc = emptyDoc("MotorBench");

        Path saved1 = manager.saveSnapshot("MotorBench", doc);
        assertTrue(manager.listRecoverableSnapshots().contains(saved1));
        assertEquals(doc, manager.loadSnapshot(saved1));

        manager.saveSnapshot("SecondBench", emptyDoc("SecondBench"));
        manager.saveSnapshot("ThirdBench", emptyDoc("ThirdBench"));
        assertEquals(3, manager.listRecoverableSnapshots().size());

        int pruned = manager.pruneOldSnapshots(1);
        assertEquals(2, pruned);
        assertEquals(1, manager.listRecoverableSnapshots().size());

        assertTrue(manager.clearSnapshot("ThirdBench") || manager.clearSnapshot("MotorBench")
                || manager.clearSnapshot("SecondBench"));
        assertFalse(manager.listRecoverableSnapshots().size() > 1);
    }

    private static DiagramDocument emptyDoc(final String title) {
        DiagramPanel.RgbColor bg = new DiagramPanel.RgbColor(255, 255, 255);
        DiagramPanel empty = new DiagramPanel(800, 600, bg, List.of(), List.of(), List.of());
        return new DiagramDocument(
                DiagramDocument.CURRENT_SCHEMA_VERSION,
                new DiagramDocument.Metadata("3.13", "", 0, title, "", ""),
                new DiagramDocument.WindowConfig("Circuit", "Front", 50, 50,
                        new DiagramDocument.WindowFlags(true, false, false),
                        new DiagramDocument.WindowPosition(0, 0, 0)),
                new DiagramDocument.AuthorInfo(title, "1.0", "", "", ""),
                List.of(), empty, empty);
    }
}
