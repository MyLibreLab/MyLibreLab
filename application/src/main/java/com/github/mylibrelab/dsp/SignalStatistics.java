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

package com.github.mylibrelab.dsp;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Descriptive signal statistics, histograms, and local peak detection for waveforms and arrays.
 */
public final class SignalStatistics {

    private SignalStatistics() {}

    public record Summary(
            int count,
            double min,
            double max,
            double mean,
            double rms,
            double stdDev,
            double median) {

        public double peakToPeak() {
            return max - min;
        }
    }

    public record Histogram(double[] binEdges, int[] counts) {
        public Histogram {
            binEdges = binEdges.clone();
            counts = counts.clone();
        }

        public double[] getBinEdges() {
            return binEdges.clone();
        }

        public int[] getCounts() {
            return counts.clone();
        }

        @Override
        public boolean equals(final Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof Histogram)) {
                return false;
            }
            Histogram other = (Histogram) o;
            return Arrays.equals(binEdges, other.binEdges) && Arrays.equals(counts, other.counts);
        }

        @Override
        public int hashCode() {
            return 31 * Arrays.hashCode(binEdges) + Arrays.hashCode(counts);
        }

        @Override
        public String toString() {
            return "Histogram[binEdges=" + Arrays.toString(binEdges) + ", counts=" + Arrays.toString(counts) + "]";
        }
    }

    public record Peak(int index, double value) {}

    public static Summary summarize(final double[] samples) {
        if (samples == null || samples.length == 0) {
            return new Summary(0, Double.NaN, Double.NaN, Double.NaN, Double.NaN, Double.NaN, Double.NaN);
        }
        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;
        double sum = 0.0;
        double sumSq = 0.0;
        for (double v : samples) {
            if (v < min) {
                min = v;
            }
            if (v > max) {
                max = v;
            }
            sum += v;
            sumSq += v * v;
        }
        int n = samples.length;
        double mean = sum / n;
        double rms = Math.sqrt(sumSq / n);
        double varSum = 0.0;
        for (double v : samples) {
            double d = v - mean;
            varSum += d * d;
        }
        double stdDev = n > 1 ? Math.sqrt(varSum / (n - 1)) : 0.0;
        double[] sorted = samples.clone();
        Arrays.sort(sorted);
        double median = (n % 2 == 1)
                ? sorted[n / 2]
                : 0.5 * (sorted[n / 2 - 1] + sorted[n / 2]);
        return new Summary(n, min, max, mean, rms, stdDev, median);
    }

    public static Histogram histogram(final double[] samples, final int binCount) {
        if (samples == null || samples.length == 0 || binCount <= 0) {
            return new Histogram(new double[0], new int[0]);
        }
        Summary s = summarize(samples);
        double min = s.min();
        double max = s.max();
        if (max <= min) {
            max = min + 1.0;
        }
        double[] edges = new double[binCount + 1];
        double width = (max - min) / binCount;
        for (int i = 0; i <= binCount; i++) {
            edges[i] = min + i * width;
        }
        int[] counts = new int[binCount];
        for (double v : samples) {
            int bin = (int) ((v - min) / width);
            if (bin >= binCount) {
                bin = binCount - 1;
            } else if (bin < 0) {
                bin = 0;
            }
            counts[bin]++;
        }
        return new Histogram(edges, counts);
    }

    public static List<Peak> findPeaks(final double[] samples, final double minHeight, final int minDistance) {
        List<Peak> peaks = new ArrayList<>();
        if (samples == null || samples.length < 3) {
            return peaks;
        }
        int dist = Math.max(1, minDistance);
        for (int i = 1; i < samples.length - 1; i++) {
            double val = samples[i];
            if (val >= minHeight && val > samples[i - 1] && val >= samples[i + 1]) {
                acceptPeak(peaks, i, val, dist);
            }
        }
        return peaks;
    }

    private static void acceptPeak(final List<Peak> peaks, final int idx, final double val, final int minDistance) {
        if (!peaks.isEmpty()) {
            Peak prev = peaks.get(peaks.size() - 1);
            if (idx - prev.index() < minDistance) {
                if (val > prev.value()) {
                    peaks.set(peaks.size() - 1, new Peak(idx, val));
                }
                return;
            }
        }
        peaks.add(new Peak(idx, val));
    }
}
