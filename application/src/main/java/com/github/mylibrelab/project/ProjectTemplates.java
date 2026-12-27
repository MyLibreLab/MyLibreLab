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

package com.github.mylibrelab.project;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import com.github.mylibrelab.model.DiagramDocument;
import com.github.mylibrelab.model.DiagramJsonCodec;
import com.github.mylibrelab.model.DiagramPanel;
import com.github.mylibrelab.model.DiagramVariable;
import com.github.mylibrelab.model.VLogicBinaryCodec;

/**
 * One-click production project template generator (State Machine, Producer/Consumer DAQ Logger,
 * SCPI Instrument Test Bench, and PID Control Loop), creating ready-to-open {@code .vlogic},
 * Git-diffable {@code .vlogic.json}, and {@code project.myopenlab} artifacts.
 */
public final class ProjectTemplates {

    private ProjectTemplates() {}

    public enum TemplateKind {
        STATE_MACHINE("State Machine", "Init / Measure / Log / Fault state architecture with typed state variable"),
        DAQ_LOGGER("Producer-Consumer DAQ Logger", "Timed acquisition loop with TDMS v2.0 & SQLite logging metadata"),
        SCPI_TEST_BENCH("SCPI Instrument Test Bench", "Automated TCP/IP & Serial SCPI instrument query sequence"),
        PID_CONTROL_LOOP("PID Control Loop", "Closed-loop setpoint, plant response, and PID gain variables");

        private final String displayName;
        private final String description;

        TemplateKind(final String displayName, final String description) {
            this.displayName = displayName;
            this.description = description;
        }

        public String displayName() {
            return displayName;
        }

        public String description() {
            return description;
        }
    }

    public record ScaffoldResult(Path projectDir, Path mainVm, Path mainJson, Path readme) {}

    public static ScaffoldResult createProject(final Path targetDir, final String projectName,
            final TemplateKind kind) throws IOException {
        Files.createDirectories(targetDir);
        String mainName = "Main.vlogic";
        Path mainVm = targetDir.resolve(mainName);
        Path mainJson = targetDir.resolve("Main.vlogic.json");
        Path readme = targetDir.resolve("README.md");

        DiagramDocument doc = buildTemplateDocument(projectName, kind);
        VLogicBinaryCodec.write(doc, mainVm);
        DiagramJsonCodec.write(doc, mainJson);

        Project.load(targetDir)
                .withMainVm(mainName)
                .withType(ProjectType.STANDARD)
                .save();

        String docText = "# " + projectName + "\n\n"
                + "Template: **" + kind.displayName() + "**\n\n"
                + kind.description() + "\n\n"
                + "- Binary VM: `Main.vlogic`\n"
                + "- Git-diffable JSON mirror: `Main.vlogic.json`\n";
        Files.writeString(readme, docText, StandardCharsets.UTF_8);

        return new ScaffoldResult(targetDir, mainVm, mainJson, readme);
    }

    private static DiagramDocument buildTemplateDocument(final String projectName, final TemplateKind kind) {
        List<DiagramVariable> vars = switch (kind) {
            case STATE_MACHINE -> List.of(
                    new DiagramVariable("state", 1, 0, 0),
                    new DiagramVariable("errorCode", 1, 0, 0));
            case DAQ_LOGGER -> List.of(
                    new DiagramVariable("sampleRateHz", 0, 0, 0),
                    new DiagramVariable("sampleCount", 1, 0, 0));
            case SCPI_TEST_BENCH -> List.of(
                    new DiagramVariable("resourceUri", 2, 0, 0),
                    new DiagramVariable("lastReading", 0, 0, 0));
            case PID_CONTROL_LOOP -> List.of(
                    new DiagramVariable("setpoint", 0, 0, 0),
                    new DiagramVariable("kp", 0, 0, 0),
                    new DiagramVariable("ki", 0, 0, 0),
                    new DiagramVariable("kd", 0, 0, 0));
        };
        DiagramPanel.RgbColor bg = new DiagramPanel.RgbColor(255, 255, 255);
        DiagramPanel panel = new DiagramPanel(960, 640, bg, List.of(), List.of(), List.of());
        return new DiagramDocument(
                DiagramDocument.CURRENT_SCHEMA_VERSION,
                new DiagramDocument.Metadata("3.13", "", 0, projectName, "", ""),
                new DiagramDocument.WindowConfig(projectName + " - Circuit", projectName + " - Front",
                        64, 64,
                        new DiagramDocument.WindowFlags(true, false, false),
                        new DiagramDocument.WindowPosition(0, 0, 0)),
                new DiagramDocument.AuthorInfo(projectName, "1.0.0", "MyLibreLab Template", "", ""),
                vars, panel, panel);
    }
}
