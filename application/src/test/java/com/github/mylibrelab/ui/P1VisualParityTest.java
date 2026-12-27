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

package com.github.mylibrelab.ui;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.github.mylibrelab.distribution.StandalonePackager;
import com.github.mylibrelab.project.ProjectTemplates;

class P1VisualParityTest {

    @Test
    void templatesAndStandalonePackagingEndToEnd(@TempDir final Path tmp) throws Exception {
        Path projDir = tmp.resolve("pid-bench");
        ProjectTemplates.ScaffoldResult res = ProjectTemplates.createProject(
                projDir, "PIDBench", ProjectTemplates.TemplateKind.PID_CONTROL_LOOP);
        assertTrue(Files.isRegularFile(res.mainVm()));
        assertTrue(Files.isRegularFile(res.mainJson()));

        Path distDir = tmp.resolve("dist");
        StandalonePackager.PackageResult pkg = StandalonePackager.build(
                projDir, distDir, "Main.vlogic", null, false);
        assertTrue(Files.isRegularFile(pkg.windowsLauncher()));
        assertTrue(Files.isRegularFile(pkg.unixLauncher()));
        Path zip = tmp.resolve("dist.zip");
        StandalonePackager.packToZip(distDir, zip);
        assertTrue(Files.size(zip) > 100);
    }

    @Test
    void newVisualElementsPresentInElementsTree() {
        Path elementsRoot = Path.of("..", "elements");
        assertTrue(Files
                .isRegularFile(elementsRoot.resolve("FrontElements/2Graph/ScientificWaveformGraph/definition.def")));
        assertTrue(Files
                .isRegularFile(elementsRoot.resolve("FrontElements/2Graph/ScientificSpectrumAnalyzer/definition.def")));
        assertTrue(Files.isRegularFile(elementsRoot.resolve("CircuitElements/Storage/TdmsWriter/definition.def")));
        assertTrue(Files.isRegularFile(elementsRoot.resolve("CircuitElements/Storage/TdmsReader/definition.def")));
        assertTrue(Files
                .isRegularFile(elementsRoot.resolve("CircuitElements/Storage/SqlDataLoggerElement/definition.def")));
        assertTrue(Files.isRegularFile(elementsRoot.resolve("CircuitElements/DAQ/AudioDaqSynth/definition.def")));
    }
}
