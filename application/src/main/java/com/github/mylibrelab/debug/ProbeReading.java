/*
 * Copyright (C) 2020 MyLibreLab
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

package com.github.mylibrelab.debug;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Immutable snapshot of a live wire probe, including a bounded history ring buffer for sparkline
 * rendering and recent-value inspection.
 */
public record ProbeReading(
        WireKey wireKey,
        String formattedValue,
        String typeName,
        long updateCount,
        long lastUpdateNanos,
        History history) {

    public static final int HISTORY_CAPACITY = 64;

    /**
     * Bounded history window and min/max statistics for a probe.
     */
    public record History(List<String> recentValues, List<Double> recentNumbers, double minValue, double maxValue) {
        public History {
            recentValues = List.copyOf(recentValues);
            recentNumbers = List.copyOf(recentNumbers);
        }
    }

    public boolean hasSamples() {
        return updateCount > 0;
    }

    public double getMinValue() {
        return history.minValue();
    }

    public double getMaxValue() {
        return history.maxValue();
    }

    public List<String> getRecentValues() {
        return history.recentValues();
    }

    public double[] getRecentNumericValues() {
        List<Double> nums = history.recentNumbers();
        double[] out = new double[nums.size()];
        for (int i = 0; i < nums.size(); i++) {
            out[i] = nums.get(i);
        }
        return out;
    }

    /**
     * Thread-safe mutable ring buffer backing a single wire probe.
     */
    static final class Buffer {
        private final WireKey wireKey;
        private final String[] valueRing = new String[HISTORY_CAPACITY];
        private final double[] numericRing = new double[HISTORY_CAPACITY];
        private int head = 0;
        private int count = 0;
        private int numericCount = 0;
        private int numericHead = 0;
        private long updateCount = 0;
        private long lastUpdateNanos = 0;
        private String lastDisplay = "(waiting)";
        private String lastType = "";
        private double minValue = Double.POSITIVE_INFINITY;
        private double maxValue = Double.NEGATIVE_INFINITY;

        Buffer(final WireKey wireKey) {
            this.wireKey = wireKey;
        }

        synchronized void addSample(final VSValueFormatter.FormattedValue formatted, final long nowNanos) {
            lastDisplay = formatted.display();
            lastType = formatted.typeName();
            lastUpdateNanos = nowNanos;
            updateCount++;
            valueRing[head] = lastDisplay;
            head = (head + 1) % HISTORY_CAPACITY;
            if (count < HISTORY_CAPACITY) {
                count++;
            }
            if (formatted.hasNumericValue()) {
                double n = formatted.numericValue();
                if (Double.isFinite(n)) {
                    numericRing[numericHead] = n;
                    numericHead = (numericHead + 1) % HISTORY_CAPACITY;
                    if (numericCount < HISTORY_CAPACITY) {
                        numericCount++;
                    }
                    if (n < minValue) {
                        minValue = n;
                    }
                    if (n > maxValue) {
                        maxValue = n;
                    }
                }
            }
        }

        synchronized void reset() {
            head = 0;
            count = 0;
            numericCount = 0;
            numericHead = 0;
            updateCount = 0;
            lastUpdateNanos = 0;
            lastDisplay = "(waiting)";
            lastType = "";
            minValue = Double.POSITIVE_INFINITY;
            maxValue = Double.NEGATIVE_INFINITY;
            Arrays.fill(valueRing, null);
        }

        synchronized ProbeReading snapshot() {
            String[] orderedValues = new String[count];
            int start = (head - count + HISTORY_CAPACITY) % HISTORY_CAPACITY;
            for (int i = 0; i < count; i++) {
                orderedValues[i] = valueRing[(start + i) % HISTORY_CAPACITY];
            }
            List<Double> orderedNums = new ArrayList<>(numericCount);
            int numStart = (numericHead - numericCount + HISTORY_CAPACITY) % HISTORY_CAPACITY;
            for (int i = 0; i < numericCount; i++) {
                orderedNums.add(numericRing[(numStart + i) % HISTORY_CAPACITY]);
            }
            double min = numericCount > 0 ? minValue : Double.NaN;
            double max = numericCount > 0 ? maxValue : Double.NaN;
            return new ProbeReading(wireKey, lastDisplay, lastType, updateCount, lastUpdateNanos,
                    new History(Arrays.asList(orderedValues), orderedNums, min, max));
        }
    }
}
