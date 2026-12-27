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

package com.github.mylibrelab.benchmark;

import java.util.Locale;

import com.github.mylibrelab.dsp.DigitalFilters;
import com.github.mylibrelab.dsp.SpectralAnalysis;
import com.github.mylibrelab.dsp.WindowFunctions;
import com.github.mylibrelab.runtime.RingQueueList;

/**
 * Built-in reproducible performance benchmark harness measuring DSP waveform throughput, Welch
 * PSD latency, and O(1) execution queue throughput on the live MyLibreLab runtime.
 */
public final class PerformanceBenchmark {

    private PerformanceBenchmark() {}

    public record BenchmarkReport(
            int sampleCount,
            double butterworthMs,
            double butterworthMegaSamplesPerSec,
            double welchPsdMs,
            double ringQueueMopsPerSec) {

        public String toJson() {
            return String.format(Locale.ROOT,
                    """
                    {
                      "sampleCount": %d,
                      "butterworthMs": %.3f,
                      "butterworthMegaSamplesPerSec": %.3f,
                      "welchPsdMs": %.3f,
                      "ringQueueMopsPerSec": %.3f
                    }""",
                    sampleCount, butterworthMs, butterworthMegaSamplesPerSec, welchPsdMs, ringQueueMopsPerSec);
        }

        public String toTextSummary() {
            return String.format(Locale.ROOT,
                    "MyLibreLab Benchmark (%d samples): Butterworth=%.2f ms (%.2f MS/s), "
                            + "WelchPSD(4096)=%.2f ms, RingQueue=%.2f Mops/s",
                    sampleCount, butterworthMs, butterworthMegaSamplesPerSec, welchPsdMs, ringQueueMopsPerSec);
        }
    }

    public static BenchmarkReport run(final int sampleCount) {
        int n = Math.max(4096, sampleCount);
        double[] sig = new double[n];
        for (int i = 0; i < n; i++) {
            sig[i] = Math.sin(2.0 * Math.PI * 100.0 * i / 10_000.0)
                    + 0.3 * Math.cos(2.0 * Math.PI * 1200.0 * i / 10_000.0);
        }

        // Warmup + timed 4th-order Butterworth IIR filter
        DigitalFilters.IirFilter iir = DigitalFilters.butterworthLowpass(4, 500.0, 10_000.0);
        iir.processBlock(sig);
        iir.reset();
        long t0 = System.nanoTime();
        iir.processBlock(sig);
        double bwMs = (System.nanoTime() - t0) / 1_000_000.0;
        double bwMsps = (n / 1_000_000.0) / Math.max(1e-6, bwMs / 1000.0);

        // Timed 4096-point Welch PSD
        double[] psdBuf = new double[4096];
        System.arraycopy(sig, 0, psdBuf, 0, 4096);
        long t1 = System.nanoTime();
        SpectralAnalysis.welchPsd(psdBuf, 10_000.0, 512, 256, WindowFunctions.Type.HANN);
        double psdMs = (System.nanoTime() - t1) / 1_000_000.0;

        // Timed O(1) RingQueueList push/pop
        int ops = 100_000;
        RingQueueList<Integer> q = new RingQueueList<>();
        long checksum = 0;
        long t2 = System.nanoTime();
        for (int i = 0; i < ops; i++) {
            q.add(i);
            checksum += q.remove(0);
        }
        if (checksum < 0) {
            throw new IllegalStateException("Unexpected negative checksum");
        }
        double qSec = Math.max(1e-6, (System.nanoTime() - t2) / 1_000_000_000.0);
        double mops = (ops / 1_000_000.0) / qSec;

        return new BenchmarkReport(n, bwMs, bwMsps, psdMs, mops);
    }
}
