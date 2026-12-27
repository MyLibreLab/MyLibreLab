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

package com.github.mylibrelab.analysis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.github.mylibrelab.model.DiagramDocument;
import com.github.mylibrelab.model.DiagramNode;
import com.github.mylibrelab.model.DiagramPanel;
import com.github.mylibrelab.model.DiagramVariable;
import com.github.mylibrelab.project.ProjectTemplates;
import com.github.mylibrelab.ui.runtime.LiveProbeWatchDialog;

class P2StructuresDiffTest {

    @Test
    void diffIdenticalAndModifiedDiagrams(@TempDir final Path tmp) throws Exception {
        ProjectTemplates.ScaffoldResult res = ProjectTemplates.createProject(
                tmp.resolve("proj"), "DiffDemo", ProjectTemplates.TemplateKind.STATE_MACHINE);
        DiagramDiffEngine.DiffReport same = DiagramDiffEngine.diff(res.mainVm(), res.mainJson());
        assertTrue(same.isIdentical());
        assertEquals(0, same.changes().size());

        DiagramDocument base = DiagramDiffEngine.loadDiagram(res.mainJson());
        DiagramNode added = new DiagramNode(
                new DiagramNode.Identity(99, 1, "/CircuitElements/Structures/ForLoopStructure",
                        "ForLoopStructure", "", "", ""),
                new DiagramNode.Links(99, -1, -1),
                new DiagramNode.PinLayout(
                        new DiagramNode.PinSide(false, 0),
                        new DiagramNode.PinSide(true, 3),
                        new DiagramNode.PinSide(false, 0),
                        new DiagramNode.PinSide(true, 3)),
                new DiagramNode.Bounds(120, 80, 72, 60),
                new DiagramNode.Display("For Loop", true, false, "", "", false),
                "");
        DiagramPanel updatedCircuit = new DiagramPanel(
                base.circuit().width(),
                base.circuit().height(),
                base.circuit().background(),
                base.circuit().properties(),
                List.of(added),
                base.circuit().wires());
        DiagramDocument target = new DiagramDocument(
                base.schemaVersion(),
                base.metadata(),
                base.windowConfig(),
                base.author(),
                List.of(new DiagramVariable("newVar", 2, 0, 0)),
                updatedCircuit,
                base.front());

        DiagramDiffEngine.DiffReport diff = DiagramDiffEngine.diff(base, target);
        assertFalse(diff.isIdentical());
        assertTrue(diff.count(DiagramDiffEngine.Kind.ADDED) >= 2);
        assertTrue(diff.toJson().contains("\"added\""));
        assertTrue(diff.toTextSummary().contains("ADDED"));
    }

    @Test
    void sparklineRendererProducesBoundedAscii() {
        String spark = LiveProbeWatchDialog.renderSparkline(List.of(0.0, 0.5, 1.0, 0.25), 0.0, 1.0);
        assertEquals(4, spark.length());
        assertEquals(' ', spark.charAt(0));
        assertEquals('@', spark.charAt(2));
    }

    @Test
    void structureElementsExistInElementsTree() {
        Path root = Path.of("..", "elements", "CircuitElements", "Structures");
        assertTrue(Files.isRegularFile(root.resolve("ForLoopStructure/definition.def")));
        assertTrue(Files.isRegularFile(root.resolve("WhileLoopStructure/definition.def")));
        assertTrue(Files.isRegularFile(root.resolve("CaseStructure/definition.def")));
    }
}
