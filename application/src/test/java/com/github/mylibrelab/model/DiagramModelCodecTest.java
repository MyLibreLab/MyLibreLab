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

package com.github.mylibrelab.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DiagramModelCodecTest {

    @TempDir
    Path tempDir;

    @Test
    void shippedVLogicFilesRoundTripLosslesslyThroughJson() throws IOException {
        Path elementsRoot = Path.of("..", "elements");
        List<Path> samples = List.of(
                elementsRoot.resolve("empty.vlogic"),
                elementsRoot.resolve("CircuitElements/Boolean/Arithm/HA/HA.vlogic"),
                elementsRoot.resolve("CircuitElements/Boolean/Arithm/VA/VA.vlogic"),
                elementsRoot.resolve("CircuitElements/Boolean/Clocked_JK_FF/Clocked_JK_FF.vlogic"));

        int verified = 0;
        for (Path sample : samples) {
            assertTrue(Files.isRegularFile(sample), "Missing sample .vlogic: " + sample);
            DiagramDocument original = VLogicBinaryCodec.read(sample);
            Path jsonFile = tempDir.resolve(sample.getFileName() + ".json");
            Path rebuiltVlogic = tempDir.resolve("rebuilt-" + sample.getFileName());

            DiagramJsonCodec.write(original, jsonFile);
            String jsonText = Files.readString(jsonFile);
            assertFalse(jsonText.contains("\r\n"), "Canonical JSON must use LF line endings");

            DiagramDocument fromJson = DiagramJsonCodec.read(jsonFile);
            assertEquals(original, fromJson, "JSON round-trip mismatch for " + sample.getFileName());

            VLogicBinaryCodec.write(fromJson, rebuiltVlogic);
            DiagramDocument reloaded = VLogicBinaryCodec.read(rebuiltVlogic);
            assertEquals(original.circuit(), reloaded.circuit());
            assertEquals(original.front(), reloaded.front());
            assertEquals(original.variables(), reloaded.variables());
            assertEquals(original.author(), reloaded.author());
            verified++;
        }
        assertEquals(samples.size(), verified);
    }

    @Test
    void jsonOutputIsDeterministicAndGitDiffFriendly() throws IOException {
        Path ha = Path.of("..", "elements/CircuitElements/Boolean/Arithm/HA/HA.vlogic");
        DiagramDocument doc = VLogicBinaryCodec.read(ha);
        assertFalse(doc.circuit().nodes().isEmpty(), "HA.vlogic should contain circuit nodes");
        assertFalse(doc.circuit().wires().isEmpty(), "HA.vlogic should contain circuit wires");

        String json1 = DiagramJsonCodec.toJson(doc);
        String json2 = DiagramJsonCodec.toJson(DiagramJsonCodec.fromJson(json1));
        assertEquals(json1, json2, "Repeated JSON serialization must be byte-identical");

        // Moving one node should change only its x coordinate line in the JSON diff
        DiagramNode first = doc.circuit().nodes().get(0);
        DiagramNode shifted = new DiagramNode(
                first.identity(), first.links(), first.pins(),
                new DiagramNode.Bounds(first.bounds().x() + 10, first.bounds().y(),
                        first.bounds().width(), first.bounds().height()),
                first.display(), first.payloadBase64());
        List<DiagramNode> updatedNodes = new java.util.ArrayList<>(doc.circuit().nodes());
        updatedNodes.set(0, shifted);
        DiagramPanel updatedCircuit = new DiagramPanel(doc.circuit().width(), doc.circuit().height(),
                doc.circuit().background(), doc.circuit().properties(), updatedNodes, doc.circuit().wires());
        DiagramDocument updated = new DiagramDocument(doc.schemaVersion(), doc.metadata(), doc.windowConfig(),
                doc.author(), doc.variables(), updatedCircuit, doc.front());

        String[] linesBefore = json1.split("\n");
        String[] linesAfter = DiagramJsonCodec.toJson(updated).split("\n");
        assertEquals(linesBefore.length, linesAfter.length);
        int changedLines = 0;
        for (int i = 0; i < linesBefore.length; i++) {
            if (!linesBefore[i].equals(linesAfter[i])) {
                changedLines++;
            }
        }
        assertEquals(1, changedLines, "Moving one node's X coordinate must change exactly 1 JSON line");
    }

    @Test
    void diagramModelPackageIsIndependentOfSwingAndVisualLogic() throws IOException {
        Path modelDir = Path.of("src", "main", "java", "com", "github", "mylibrelab", "model");
        try (Stream<Path> files = Files.list(modelDir)) {
            List<Path> sources = files.filter(p -> p.toString().endsWith(".java")).toList();
            assertFalse(sources.isEmpty());
            for (Path file : sources) {
                String text = Files.readString(file);
                for (String forbidden : new String[] {"java.awt", "javax.swing", "VisualLogic.", "mylibrelab.ui"}) {
                    assertFalse(text.contains(forbidden), file + " must not depend on " + forbidden);
                }
            }
        }
    }
}
