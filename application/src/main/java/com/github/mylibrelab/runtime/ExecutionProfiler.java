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

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Low-overhead live execution profiler for MyLibreLab virtual machines.
 *
 * <p>
 * When disabled, {@link #isEnabled()} is a single volatile boolean read with negligible
 * runtime cost. When enabled, captures nanosecond per-element execution latency, call counts,
 * CPU share, event throughput, and queue high-water mark.
 */
public final class ExecutionProfiler {

    private volatile boolean enabled;
    private final AtomicLong startNanos = new AtomicLong(System.nanoTime());
    private final AtomicLong totalEvents = new AtomicLong();
    private final AtomicInteger peakQueueDepth = new AtomicInteger();
    private final ConcurrentHashMap<Integer, ElementCounter> counters = new ConcurrentHashMap<>();

    public record ElementProfile(
            int elementId,
            String elementName,
            long invocations,
            long totalNanos,
            long minNanos,
            long maxNanos,
            double sharePercent) {

        public double totalMillis() {
            return totalNanos / 1_000_000.0;
        }

        public double avgMicros() {
            return invocations == 0 ? 0.0 : (totalNanos / 1_000.0) / invocations;
        }

        public double minMicros() {
            return invocations == 0 ? 0.0 : minNanos / 1_000.0;
        }

        public double maxMicros() {
            return invocations == 0 ? 0.0 : maxNanos / 1_000.0;
        }
    }

    public record ProfilerSnapshot(
            boolean enabled,
            long elapsedNanos,
            long totalEvents,
            int peakQueueDepth,
            List<ElementProfile> elements) {

        public ProfilerSnapshot {
            elements = List.copyOf(elements);
        }

        public double eventsPerSecond() {
            if (elapsedNanos <= 0L) {
                return 0.0;
            }
            return totalEvents / (elapsedNanos / 1_000_000_000.0);
        }
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(final boolean active) {
        if (active && !this.enabled) {
            startNanos.set(System.nanoTime());
        }
        this.enabled = active;
    }

    public void reset() {
        counters.clear();
        totalEvents.set(0L);
        peakQueueDepth.set(0);
        startNanos.set(System.nanoTime());
    }

    public void sampleQueueDepth(final int depth) {
        if (!enabled) {
            return;
        }
        peakQueueDepth.accumulateAndGet(depth, Math::max);
    }

    public void sampleExecution(final int elementId, final String elementName, final long durationNanos) {
        if (!enabled) {
            return;
        }
        totalEvents.incrementAndGet();
        String safeName = (elementName == null || elementName.isBlank()) ? ("Element#" + elementId) : elementName;
        ElementCounter counter = counters.computeIfAbsent(elementId, id -> new ElementCounter(id, safeName));
        counter.addSample(Math.max(0L, durationNanos));
    }

    public ProfilerSnapshot snapshot() {
        long elapsed = Math.max(1L, System.nanoTime() - startNanos.get());
        List<ElementCounter.Values> raw = new ArrayList<>(counters.size());
        long sumNanos = 0L;
        for (ElementCounter c : counters.values()) {
            ElementCounter.Values v = c.read();
            raw.add(v);
            sumNanos += v.totalNanos;
        }
        List<ElementProfile> profiles = new ArrayList<>(raw.size());
        for (ElementCounter.Values v : raw) {
            double share = sumNanos > 0L ? (100.0 * v.totalNanos) / sumNanos : 0.0;
            profiles.add(new ElementProfile(
                    v.elementId, v.elementName, v.invocations, v.totalNanos, v.minNanos, v.maxNanos, share));
        }
        profiles.sort(Comparator.comparingLong(ElementProfile::totalNanos).reversed());
        return new ProfilerSnapshot(enabled, elapsed, totalEvents.get(), peakQueueDepth.get(), profiles);
    }

    public void exportCsv(final Path destination) throws IOException {
        ProfilerSnapshot snap = snapshot();
        StringBuilder sb = new StringBuilder();
        sb.append("element_id,element_name,invocations,total_ms,avg_us,min_us,max_us,share_percent\n");
        for (ElementProfile p : snap.elements()) {
            sb.append(p.elementId()).append(',')
                    .append(escapeCsv(p.elementName())).append(',')
                    .append(p.invocations()).append(',')
                    .append(String.format(Locale.ROOT, "%.4f", p.totalMillis())).append(',')
                    .append(String.format(Locale.ROOT, "%.3f", p.avgMicros())).append(',')
                    .append(String.format(Locale.ROOT, "%.3f", p.minMicros())).append(',')
                    .append(String.format(Locale.ROOT, "%.3f", p.maxMicros())).append(',')
                    .append(String.format(Locale.ROOT, "%.2f", p.sharePercent())).append('\n');
        }
        Path parent = destination.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Files.writeString(destination, sb.toString(), StandardCharsets.UTF_8);
    }

    private static String escapeCsv(final String value) {
        if (value.indexOf(',') >= 0 || value.indexOf('"') >= 0 || value.indexOf('\n') >= 0) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }

    private static final class ElementCounter {
        final int elementId;
        final String elementName;
        long invocations;
        long totalNanos;
        long minNanos = Long.MAX_VALUE;
        long maxNanos;

        ElementCounter(final int elementId, final String elementName) {
            this.elementId = elementId;
            this.elementName = elementName;
        }

        synchronized void addSample(final long nanos) {
            invocations++;
            totalNanos += nanos;
            if (nanos < minNanos) {
                minNanos = nanos;
            }
            if (nanos > maxNanos) {
                maxNanos = nanos;
            }
        }

        synchronized Values read() {
            return new Values(
                    elementId,
                    elementName,
                    invocations,
                    totalNanos,
                    invocations == 0 ? 0L : minNanos,
                    maxNanos);
        }

        record Values(
                int elementId,
                String elementName,
                long invocations,
                long totalNanos,
                long minNanos,
                long maxNanos) {}
    }
}
