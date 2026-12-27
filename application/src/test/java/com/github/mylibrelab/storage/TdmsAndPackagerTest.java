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

package com.github.mylibrelab.storage;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipFile;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.github.mylibrelab.distribution.StandalonePackager;
import com.github.mylibrelab.project.Project;

class TdmsAndPackagerTest {

    private static final String GROUP_ANALOG = "Analog";
    private static final String CH_VOLTAGE = "Voltage";

    @TempDir
    Path tempDir;

    @Test
    void tdmsCodecMatchesNiV20SpecAndSupportsMultiSegmentAppend() throws IOException {
        Path tdmsFile = tempDir.resolve("bench-run.tdms");
        TdmsCodec.Channel ch1 = new TdmsCodec.Channel(GROUP_ANALOG, CH_VOLTAGE,
                Map.of("unit_string", "V", "wf_increment", 0.001),
                new double[] {1.0, 2.0, 3.0});
        TdmsCodec.Channel ch2 = new TdmsCodec.Channel(GROUP_ANALOG, "Current",
                Map.of("unit_string", "A"),
                new double[] {0.1, 0.2, 0.3});
        TdmsCodec.Document first = new TdmsCodec.Document(
                Map.of("title", "BenchTest", "run_id", 7, "calibrated", true),
                List.of(ch1, ch2));

        TdmsCodec.write(first, tdmsFile);

        // Verify raw NI TDMS v2.0 28-byte lead-in header
        byte[] raw = Files.readAllBytes(tdmsFile);
        assertEquals("TDSm", new String(raw, 0, 4, StandardCharsets.US_ASCII));
        ByteBuffer hdr = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN);
        assertEquals(TdmsCodec.TDMS_VERSION_2_0, hdr.getInt(8));

        // Append a second streaming segment for Voltage
        TdmsCodec.Channel ch1Part2 = new TdmsCodec.Channel(GROUP_ANALOG, CH_VOLTAGE,
                Map.of(), new double[] {4.0, 5.0});
        TdmsCodec.appendSegment(new TdmsCodec.Document(Map.of(), List.of(ch1Part2)), tdmsFile);

        TdmsCodec.Document loaded = TdmsCodec.read(tdmsFile);
        assertEquals("BenchTest", loaded.rootProperties().get("title"));
        assertEquals(7, loaded.rootProperties().get("run_id"));
        assertEquals(Boolean.TRUE, loaded.rootProperties().get("calibrated"));

        TdmsCodec.Channel loadedVoltage = loaded.findChannel(GROUP_ANALOG, CH_VOLTAGE);
        assertNotNull(loadedVoltage);
        assertEquals("V", loadedVoltage.getProperties().get("unit_string"));
        assertArrayEquals(new double[] {1.0, 2.0, 3.0, 4.0, 5.0}, loadedVoltage.getSamples(), 1e-12);

        TdmsCodec.Channel loadedCurrent = loaded.findChannel(GROUP_ANALOG, "Current");
        assertNotNull(loadedCurrent);
        assertArrayEquals(new double[] {0.1, 0.2, 0.3}, loadedCurrent.getSamples(), 1e-12);
    }

    @Test
    void standalonePackagerBundlesProjectSubFoldersRuntimeAndZip() throws IOException {
        Path projectDir = tempDir.resolve("my-project");
        Files.createDirectories(projectDir.resolve("subvms"));
        Files.writeString(projectDir.resolve("Main.vlogic"), "mock-main", StandardCharsets.UTF_8);
        Files.writeString(projectDir.resolve("subvms/Helper.vlogic"), "mock-sub", StandardCharsets.UTF_8);

        Path mockHome = tempDir.resolve("mll-home");
        Files.createDirectories(mockHome.resolve("runtime/bin"));
        Files.createDirectories(mockHome.resolve("lib"));
        Files.createDirectories(mockHome.resolve("elements"));
        Files.writeString(mockHome.resolve("runtime/bin/java"), "mock-java", StandardCharsets.UTF_8);
        Files.writeString(mockHome.resolve("lib/app.jar"), "mock-jar", StandardCharsets.UTF_8);
        Files.writeString(mockHome.resolve("elements/empty.vlogic"), "mock-elem", StandardCharsets.UTF_8);

        Path distDir = tempDir.resolve("dist-out");
        StandalonePackager.PackageResult result = StandalonePackager.build(
                projectDir, distDir, "Main.vlogic", mockHome, true);

        assertTrue(result.bundledRuntime());
        assertEquals(2, result.copiedFiles());
        assertTrue(Files.isRegularFile(result.windowsLauncher()));
        assertTrue(Files.isRegularFile(result.unixLauncher()));
        assertTrue(Files.isRegularFile(distDir.resolve("project/subvms/Helper.vlogic")));
        assertTrue(Files.isRegularFile(distDir.resolve("project").resolve(Project.EXECUTABLE_FILE_NAME)));
        assertTrue(Files.readString(result.windowsLauncher()).contains("com.github.mylibrelab.MyLibreLab"));
        assertTrue(Files.readString(result.unixLauncher()).contains("runtime=true"));

        Path zipFile = tempDir.resolve("standalone.zip");
        StandalonePackager.packToZip(distDir, zipFile);
        try (ZipFile zf = new ZipFile(zipFile.toFile())) {
            assertNotNull(zf.getEntry("start.bat"));
            assertNotNull(zf.getEntry("start.sh"));
            assertNotNull(zf.getEntry("project/subvms/Helper.vlogic"));
            assertNotNull(zf.getEntry("runtime/bin/java"));
        }
    }
}
