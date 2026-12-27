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

package com.github.mylibrelab.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.github.mylibrelab.analysis.DiagramAnalyzer;
import com.github.mylibrelab.model.DiagramDocument;
import com.github.mylibrelab.model.DiagramNode;
import com.github.mylibrelab.model.DiagramPanel;
import com.github.mylibrelab.model.DiagramPoint;
import com.github.mylibrelab.model.DiagramWire;
import com.github.mylibrelab.model.VLogicBinaryCodec;

class RuntimeAndAnalyzerTest {

    @TempDir
    Path tempDir;

    @Test
    void ringQueueListSupportsHighThroughputFifoAndInstantWakeup() throws InterruptedException {
        RingQueueList<Integer> queue = new RingQueueList<>(16);
        int n = 50_000;
        for (int i = 0; i < n; i++) {
            queue.add(i);
        }
        assertEquals(n, queue.size());
        assertEquals(0, queue.get(0));
        assertEquals(n - 1, queue.get(n - 1));
        for (int i = 0; i < n; i++) {
            assertEquals(i, queue.remove(0));
        }
        assertTrue(queue.isEmpty());

        // Verify wrap-around and instant condition wakeup
        CountDownLatch waiting = new CountDownLatch(1);
        AtomicLong wakeNanos = new AtomicLong();
        Thread consumer = new Thread(() -> {
            waiting.countDown();
            try {
                if (queue.awaitNotEmpty(500)) {
                    wakeNanos.set(System.nanoTime());
                }
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
        });
        consumer.start();
        assertTrue(waiting.await(1, TimeUnit.SECONDS));
        long spinDeadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(500);
        while (consumer.getState() != Thread.State.TIMED_WAITING && System.nanoTime() < spinDeadline) {
            Thread.onSpinWait();
        }
        long sendNanos = System.nanoTime();
        queue.add(42);
        consumer.join(1000);
        assertEquals(42, queue.pollFirst());
        assertTrue(wakeNanos.get() >= sendNanos);
        assertTrue((wakeNanos.get() - sendNanos) < TimeUnit.MILLISECONDS.toNanos(100));
    }

    @Test
    void executionProfilerAggregatesHotspotsAndExportsCsv() throws IOException {
        ExecutionProfiler profiler = new ExecutionProfiler();
        assertFalse(profiler.isEnabled());
        profiler.sampleExecution(1, "IgnoredWhenOff", 500_000L);
        assertEquals(0L, profiler.snapshot().totalEvents());

        profiler.setEnabled(true);
        profiler.sampleQueueDepth(12);
        profiler.sampleExecution(10, "FastGate", 2_000L);
        profiler.sampleExecution(10, "FastGate", 4_000L);
        profiler.sampleExecution(20, "SlowFilter", 94_000L);

        ExecutionProfiler.ProfilerSnapshot snap = profiler.snapshot();
        assertTrue(snap.enabled());
        assertEquals(3L, snap.totalEvents());
        assertEquals(12, snap.peakQueueDepth());
        assertEquals(2, snap.elements().size());
        assertEquals(20, snap.elements().get(0).elementId());
        assertEquals(94.0, snap.elements().get(0).sharePercent(), 0.1);
        assertEquals(3.0, snap.elements().get(1).avgMicros(), 0.01);

        Path csv = tempDir.resolve("profile.csv");
        profiler.exportCsv(csv);
        String content = Files.readString(csv);
        assertTrue(content.contains("SlowFilter"));
        assertTrue(content.contains("FastGate"));

        profiler.reset();
        assertEquals(0L, profiler.snapshot().totalEvents());
    }

    @Test
    void diagramAnalyzerDetectsUndelayedCyclesBrokenWiresAndCleanDiagrams() {
        DiagramNode n1 = stubNode(1, "Adder", "/CircuitElements/Numerik/Add");
        DiagramNode n2 = stubNode(2, "Multiplier", "/CircuitElements/Numerik/Mul");
        DiagramNode n3 = stubNode(3, "OrphanOld (old)", "/CircuitElements/Numerik/Old");
        DiagramWire w1 = stubWire(100, 1, 2);
        DiagramWire w2 = stubWire(101, 2, 1);
        DiagramWire wBroken = stubWire(102, 1, 999);

        DiagramDocument badDoc = stubDoc(List.of(n1, n2, n3), List.of(w1, w2, wBroken));
        DiagramAnalyzer.AnalysisReport badReport = DiagramAnalyzer.analyze(badDoc);

        assertEquals(1, badReport.cycleCount());
        assertEquals(1, badReport.errorCount());
        assertTrue(badReport.findings().stream().anyMatch(f -> "MLL001".equals(f.ruleId())));
        assertTrue(badReport.findings().stream().anyMatch(f -> "MLL003".equals(f.ruleId())));
        assertTrue(badReport.findings().stream().anyMatch(f -> "MLL004".equals(f.ruleId())));
        assertTrue(badReport.findings().stream().anyMatch(f -> "MLL005".equals(f.ruleId())));
        assertTrue(badReport.toJson().contains("MLL003"));

        // Adding a Delay element into the cycle clears MLL003
        DiagramNode delay = stubNode(2, "Delay", "/CircuitElements/CounterTimer/Delay");
        DiagramDocument pacedDoc = stubDoc(List.of(n1, delay), List.of(w1, w2));
        DiagramAnalyzer.AnalysisReport pacedReport = DiagramAnalyzer.analyze(pacedDoc);
        assertEquals(1, pacedReport.cycleCount());
        assertEquals(0, pacedReport.errorCount());
        assertFalse(pacedReport.findings().stream().anyMatch(f -> "MLL003".equals(f.ruleId())));
    }

    @Test
    void diagramAnalyzerRunsOnBundledVLogicFixtures() throws IOException {
        Path ha = Path.of("..", "elements", "CircuitElements", "Boolean", "HA.vlogic");
        if (Files.isRegularFile(ha)) {
            DiagramDocument doc = VLogicBinaryCodec.read(ha);
            DiagramAnalyzer.AnalysisReport report = DiagramAnalyzer.analyze(doc);
            assertEquals(0, report.errorCount(), report.toTextSummary());
            assertTrue(report.totalNodes() > 0);
        }
    }

    private static DiagramNode stubNode(final int id, final String caption, final String path) {
        DiagramNode.PinSide none = new DiagramNode.PinSide(false, 0);
        return new DiagramNode(
                new DiagramNode.Identity(id, 0, path, "Main", path, path, ""),
                new DiagramNode.Links(-1, -1, -1),
                new DiagramNode.PinLayout(none, none, none, none),
                new DiagramNode.Bounds(10, 10, 40, 40),
                new DiagramNode.Display(caption, true, true, caption, "", true),
                "");
    }

    private static DiagramWire stubWire(final int id, final int srcId, final int dstId) {
        return new DiagramWire(id, srcId, 0, dstId, 0,
                List.of(new DiagramPoint(0, 0), new DiagramPoint(10, 10)));
    }

    private static DiagramDocument stubDoc(final List<DiagramNode> nodes, final List<DiagramWire> wires) {
        DiagramPanel.RgbColor bg = new DiagramPanel.RgbColor(255, 255, 255);
        DiagramPanel circuit =
                new DiagramPanel(800, 600, bg, List.of(), new ArrayList<>(nodes), new ArrayList<>(wires));
        DiagramPanel front = new DiagramPanel(800, 600, bg, List.of(), List.of(), List.of());
        return new DiagramDocument(
                DiagramDocument.CURRENT_SCHEMA_VERSION,
                new DiagramDocument.Metadata("3.13", "", 0, "Test", "", ""),
                new DiagramDocument.WindowConfig("Circuit", "Front", 50, 50,
                        new DiagramDocument.WindowFlags(true, false, false),
                        new DiagramDocument.WindowPosition(0, 0, 0)),
                new DiagramDocument.AuthorInfo("Test", "1.0", "", "", ""),
                List.of(), circuit, front);
    }
}
