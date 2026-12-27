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

package com.github.mylibrelab.testing;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.json.JSONArray;
import org.json.JSONObject;

import com.github.mylibrelab.model.DiagramDocument;
import com.github.mylibrelab.model.DiagramJsonCodec;
import com.github.mylibrelab.model.VLogicBinaryCodec;

/**
 * Automated headless VM test runner for CI pipelines: validates {@code .vlogic} and
 * {@code .vlogic.json} diagrams against declarative structural and lossless round-trip assertions,
 * exporting standard JUnit XML reports.
 */
public final class VmTestRunner {

    private VmTestRunner() {}

    public record TestCaseSpec(
            String name,
            Path diagramPath,
            int minNodes,
            int minWires,
            boolean verifyJsonRoundTrip) {}

    public record TestCaseResult(
            String name,
            boolean passed,
            long durationMillis,
            String message) {}

    public record SuiteReport(String suiteName, List<TestCaseResult> results) {
        public SuiteReport {
            results = List.copyOf(results);
        }

        public long passedCount() {
            return results.stream().filter(TestCaseResult::passed).count();
        }

        public long failedCount() {
            return results.stream().filter(r -> !r.passed()).count();
        }

        public boolean allPassed() {
            return failedCount() == 0;
        }

        public void writeJUnitXml(final Path destination) throws IOException {
            StringBuilder xml = new StringBuilder();
            xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
            xml.append("<testsuite name=\"").append(escapeXml(suiteName))
                    .append("\" tests=\"").append(results.size())
                    .append("\" failures=\"").append(failedCount()).append("\">\n");
            for (TestCaseResult r : results) {
                xml.append("  <testcase name=\"").append(escapeXml(r.name()))
                        .append("\" time=\"")
                        .append(String.format(Locale.ROOT, "%.3f", r.durationMillis() / 1000.0))
                        .append("\">");
                if (!r.passed()) {
                    xml.append("<failure message=\"").append(escapeXml(r.message())).append("\"/>");
                }
                xml.append("</testcase>\n");
            }
            xml.append("</testsuite>\n");
            Path parent = destination.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.writeString(destination, xml.toString(), StandardCharsets.UTF_8);
        }
    }

    public static List<TestCaseSpec> loadSpecs(final Path specJsonFile) throws IOException {
        Path baseDir = specJsonFile.toAbsolutePath().getParent();
        JSONObject root = new JSONObject(Files.readString(specJsonFile, StandardCharsets.UTF_8));
        JSONArray cases = root.getJSONArray("cases");
        List<TestCaseSpec> specs = new ArrayList<>(cases.length());
        for (int i = 0; i < cases.length(); i++) {
            JSONObject c = cases.getJSONObject(i);
            Path diagPath = Path.of(c.getString("diagram"));
            if (!diagPath.isAbsolute() && baseDir != null) {
                diagPath = baseDir.resolve(diagPath).normalize();
            }
            specs.add(new TestCaseSpec(
                    c.getString("name"),
                    diagPath,
                    c.optInt("minNodes", 0),
                    c.optInt("minWires", 0),
                    c.optBoolean("verifyJsonRoundTrip", true)));
        }
        return specs;
    }

    public static SuiteReport runSuite(final String suiteName, final List<TestCaseSpec> specs) {
        List<TestCaseResult> results = new ArrayList<>(specs.size());
        for (TestCaseSpec spec : specs) {
            results.add(runCase(spec));
        }
        return new SuiteReport(suiteName, results);
    }

    private static TestCaseResult runCase(final TestCaseSpec spec) {
        long start = System.nanoTime();
        try {
            if (!Files.isRegularFile(spec.diagramPath())) {
                return fail(spec.name(), start, "Diagram file not found: " + spec.diagramPath());
            }
            boolean isJson = spec.diagramPath().toString().toLowerCase(Locale.ROOT).endsWith(".json");
            DiagramDocument doc = isJson
                    ? DiagramJsonCodec.read(spec.diagramPath())
                    : VLogicBinaryCodec.read(spec.diagramPath());
            int nodes = (doc.circuit() == null ? 0 : doc.circuit().nodes().size())
                    + (doc.front() == null ? 0 : doc.front().nodes().size());
            int wires = (doc.circuit() == null ? 0 : doc.circuit().wires().size())
                    + (doc.front() == null ? 0 : doc.front().wires().size());
            if (nodes < spec.minNodes()) {
                return fail(spec.name(), start, "Expected at least " + spec.minNodes() + " nodes, found " + nodes);
            }
            if (wires < spec.minWires()) {
                return fail(spec.name(), start, "Expected at least " + spec.minWires() + " wires, found " + wires);
            }
            if (spec.verifyJsonRoundTrip()) {
                String json = DiagramJsonCodec.toJson(doc);
                DiagramDocument rehydrated = DiagramJsonCodec.fromJson(json);
                if (!doc.equals(rehydrated)) {
                    return fail(spec.name(), start, "JSON round-trip equality failed");
                }
            }
            long ms = (System.nanoTime() - start) / 1_000_000L;
            return new TestCaseResult(spec.name(), true, ms, "OK (" + nodes + " nodes, " + wires + " wires)");
        } catch (IOException | RuntimeException ex) {
            return fail(spec.name(), start, ex.getClass().getSimpleName() + ": " + ex.getMessage());
        }
    }

    private static TestCaseResult fail(final String name, final long startNanos, final String reason) {
        return new TestCaseResult(name, false, (System.nanoTime() - startNanos) / 1_000_000L, reason);
    }

    private static String escapeXml(final String s) {
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}
