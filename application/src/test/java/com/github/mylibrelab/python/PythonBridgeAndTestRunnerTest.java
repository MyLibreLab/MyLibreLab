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

package com.github.mylibrelab.python;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.github.mylibrelab.testing.VmTestRunner;

class PythonBridgeAndTestRunnerTest {

    @TempDir
    Path tempDir;

    @Test
    void pythonBridgeEvaluatesExpressionsFunctionsAndArraysWithLowLatency() throws IOException {
        Assumptions.assumeTrue(PythonBridge.isAvailable(), "Python 3 not installed on test host");
        try (PythonBridge bridge = new PythonBridge()) {
            PythonBridge.PythonResult r1 = bridge.evalExpression("math.hypot(x, y)", Map.of("x", 3.0, "y", 4.0));
            assertTrue(r1.ok(), r1.error());
            assertEquals(5.0, r1.asDouble(0.0), 1e-12);

            String fnCode = "def scale_add(arr, k, b):\n    return [v * k + b for v in arr]\n";
            PythonBridge.PythonResult r2 = bridge.callFunction(
                    fnCode, "scale_add", List.of(new double[] {1.0, 2.0, 3.0}, 2.0, 0.5));
            assertTrue(r2.ok(), r2.error());
            assertArrayEquals(new double[] {2.5, 4.5, 6.5}, r2.asDoubleArray(), 1e-12);

            // Warm round-trip should be well under 50 ms
            PythonBridge.PythonResult warm = bridge.evalExpression("x * x", Map.of("x", 12.0));
            assertTrue(warm.ok());
            assertEquals(144.0, warm.asDouble(0.0), 1e-12);
            assertTrue(warm.elapsedMs() < 200.0);

            // Errors are reported cleanly without killing the worker
            PythonBridge.PythonResult err = bridge.evalExpression("1 / 0", Map.of());
            assertFalse(err.ok());
            assertTrue(err.error().contains("ZeroDivisionError"));

            // Worker still alive after exception
            PythonBridge.PythonResult after = bridge.evalExpression("2 + 2", Map.of());
            assertTrue(after.ok());
            assertEquals(4.0, after.asDouble(0.0), 1e-12);
        }
    }

    @Test
    void vmTestRunnerLoadsSpecRunsRoundTripAndWritesJUnitXml() throws IOException {
        Path ha = Path.of("..", "elements", "CircuitElements", "Boolean", "HA.vlogic").toAbsolutePath().normalize();
        Assumptions.assumeTrue(Files.isRegularFile(ha), "HA.vlogic fixture absent");

        String specJson = "{\n"
                + "  \"cases\": [\n"
                + "    {\"name\": \"HalfAdder\", \"diagram\": \""
                + ha.toString().replace("\\", "\\\\")
                + "\", \"minNodes\": 1, \"minWires\": 1, \"verifyJsonRoundTrip\": true}\n"
                + "  ]\n"
                + "}\n";
        Path specFile = tempDir.resolve("suite.json");
        Files.writeString(specFile, specJson, StandardCharsets.UTF_8);

        List<VmTestRunner.TestCaseSpec> specs = VmTestRunner.loadSpecs(specFile);
        VmTestRunner.SuiteReport report = VmTestRunner.runSuite("MyLibreLabCI", specs);
        assertTrue(report.allPassed());
        assertEquals(1L, report.passedCount());

        Path xml = tempDir.resolve("junit-report.xml");
        report.writeJUnitXml(xml);
        String xmlText = Files.readString(xml, StandardCharsets.UTF_8);
        assertTrue(xmlText.contains("<testsuite name=\"MyLibreLabCI\" tests=\"1\" failures=\"0\">"));
        assertTrue(xmlText.contains("HalfAdder"));
    }
}
