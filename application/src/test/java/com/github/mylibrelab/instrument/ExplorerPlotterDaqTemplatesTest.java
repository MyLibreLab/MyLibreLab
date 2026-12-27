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

package com.github.mylibrelab.instrument;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.github.mylibrelab.model.DiagramDocument;
import com.github.mylibrelab.model.DiagramJsonCodec;
import com.github.mylibrelab.model.VLogicBinaryCodec;
import com.github.mylibrelab.project.ProjectTemplates;
import com.github.mylibrelab.storage.TdmsCodec;
import com.github.mylibrelab.ui.instrument.InstrumentExplorerDialog;
import com.github.mylibrelab.ui.plot.ScientificPlotPanel;
import com.github.mylibrelab.variables.VSWaveform;

class ExplorerPlotterDaqTemplatesTest {

    @TempDir
    Path tempDir;

    @Test
    void audioDaqSynthesizesWaveformsAndRoundTripsPcm16() {
        VSWaveform sine = AudioDaq.synthesize(AudioDaq.WaveShape.SINE, 1000.0, 0.8, 44_100.0, 441);
        assertEquals(441, sine.getLength());
        assertEquals(1.0 / 44_100.0, sine.getDt(), 1e-12);

        byte[] pcm = AudioDaq.encodePcm16(sine.getSamples());
        assertEquals(441 * 2, pcm.length);
        double[] decoded = AudioDaq.decodePcm16(pcm);
        for (int i = 0; i < sine.getLength(); i++) {
            assertEquals(sine.getSamples()[i], decoded[i], 1e-4);
        }

        VSWaveform chirp = AudioDaq.synthesize(AudioDaq.WaveShape.CHIRP, 200.0, 0.5, 8000.0, 200);
        assertEquals(200, chirp.getLength());
        assertNotNull(InstrumentExplorerDialog.discoverSerialPorts());
    }

    @Test
    void scientificPlotPanelComputesDualCursorsAndExportsCsvTdmsAndPng() throws IOException {
        ScientificPlotPanel panel = new ScientificPlotPanel();
        double[] x = {0.0, 0.25, 0.5, 0.75, 1.0};
        double[] y = {0.0, 1.0, 2.0, 3.0, 4.0};
        panel.addTrace("Ramp", x, y);
        panel.setCursorFractions(0.25, 0.75);

        ScientificPlotPanel.CursorReadout r = panel.computeCursorReadout();
        assertEquals(0.25, r.x1(), 1e-12);
        assertEquals(0.75, r.x2(), 1e-12);
        assertEquals(0.5, r.deltaX(), 1e-12);
        assertEquals(2.0, r.deltaY(), 1e-12);
        assertEquals(2.0, r.inverseDeltaX(), 1e-12);

        Path csv = tempDir.resolve("plot.csv");
        Path tdms = tempDir.resolve("plot.tdms");
        Path png = tempDir.resolve("plot.png");
        panel.exportCsv(csv);
        panel.exportTdms(tdms);
        panel.exportPng(png, 640, 360);

        assertTrue(Files.readString(csv).contains("Ramp,0.5,2.0"));
        TdmsCodec.Document loaded = TdmsCodec.read(tdms);
        assertNotNull(loaded.findChannel("Plot", "Ramp"));
        assertTrue(Files.size(png) > 500);
    }

    @Test
    void projectTemplatesScaffoldValidBinaryAndJsonProjects() throws IOException {
        for (ProjectTemplates.TemplateKind kind : ProjectTemplates.TemplateKind.values()) {
            Path dir = tempDir.resolve(kind.name());
            ProjectTemplates.ScaffoldResult res = ProjectTemplates.createProject(dir, "Demo_" + kind.name(), kind);
            assertTrue(Files.isRegularFile(res.mainVm()));
            assertTrue(Files.isRegularFile(res.mainJson()));
            assertTrue(Files.isRegularFile(res.readme()));
            assertTrue(Files.isRegularFile(dir.resolve("project.myopenlab")));

            DiagramDocument binDoc = VLogicBinaryCodec.read(res.mainVm());
            DiagramDocument jsonDoc = DiagramJsonCodec.read(res.mainJson());
            assertEquals(binDoc, jsonDoc);
            assertTrue(binDoc.variables().size() >= 2);
        }
    }
}
