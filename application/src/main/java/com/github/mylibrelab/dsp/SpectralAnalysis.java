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

import java.util.Arrays;

/**
 * High-throughput radix-2 FFT/IFFT, single-sided amplitude spectrum, and Welch Power Spectral
 * Density (PSD) estimation.
 */
public final class SpectralAnalysis {

    private SpectralAnalysis() {}

    /**
     * Single-sided frequency spectrum or PSD result.
     */
    public record Spectrum(double[] frequenciesHz, double[] values) {
        public Spectrum {
            frequenciesHz = frequenciesHz.clone();
            values = values.clone();
        }

        public double[] getFrequenciesHz() {
            return frequenciesHz.clone();
        }

        public double[] getValues() {
            return values.clone();
        }

        public int size() {
            return frequenciesHz.length;
        }

        public double peakFrequencyHz() {
            if (values.length == 0) {
                return Double.NaN;
            }
            int best = 0;
            for (int i = 1; i < values.length; i++) {
                if (values[i] > values[best]) {
                    best = i;
                }
            }
            return frequenciesHz[best];
        }

        @Override
        public boolean equals(final Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof Spectrum)) {
                return false;
            }
            Spectrum other = (Spectrum) o;
            return Arrays.equals(frequenciesHz, other.frequenciesHz) && Arrays.equals(values, other.values);
        }

        @Override
        public int hashCode() {
            return 31 * Arrays.hashCode(frequenciesHz) + Arrays.hashCode(values);
        }

        @Override
        public String toString() {
            return "Spectrum[size=" + frequenciesHz.length + "]";
        }
    }

    /**
     * In-place iterative radix-2 Cooley-Tukey FFT. Array lengths must be equal and a power of two.
     */
    public static void fft(final double[] real, final double[] imag) {
        transform(real, imag, false);
    }

    /**
     * In-place iterative radix-2 inverse FFT (scaled by {@code 1/N}).
     */
    public static void ifft(final double[] real, final double[] imag) {
        transform(real, imag, true);
        int n = real.length;
        for (int i = 0; i < n; i++) {
            real[i] /= n;
            imag[i] /= n;
        }
    }

    public static int nextPowerOfTwo(final int n) {
        if (n <= 1) {
            return 1;
        }
        return Integer.highestOneBit(n - 1) << 1;
    }

    /**
     * Computes the single-sided amplitude spectrum (in peak amplitude units) with the chosen window.
     */
    public static Spectrum amplitudeSpectrum(final double[] signal, final double sampleRateHz,
            final WindowFunctions.Type windowType) {
        if (signal.length == 0 || sampleRateHz <= 0.0) {
            return new Spectrum(new double[0], new double[0]);
        }
        double[] window = WindowFunctions.generate(windowType, signal.length);
        double cg = WindowFunctions.coherentGain(window);
        int nfft = nextPowerOfTwo(signal.length);
        double[] re = new double[nfft];
        double[] im = new double[nfft];
        for (int i = 0; i < signal.length; i++) {
            re[i] = signal[i] * window[i];
        }
        fft(re, im);

        int bins = nfft / 2 + 1;
        double[] freqs = new double[bins];
        double[] mags = new double[bins];
        double scale = 1.0 / (signal.length * cg);
        for (int k = 0; k < bins; k++) {
            freqs[k] = k * sampleRateHz / nfft;
            double mag = Math.hypot(re[k], im[k]) * scale;
            if (k > 0 && k < nfft / 2) {
                mag *= 2.0;
            }
            mags[k] = mag;
        }
        return new Spectrum(freqs, mags);
    }

    /**
     * Computes Welch's averaged periodogram Power Spectral Density (units^2 / Hz).
     */
    public static Spectrum welchPsd(final double[] signal, final double sampleRateHz,
            final int segmentLength, final int overlap, final WindowFunctions.Type windowType) {
        if (signal.length == 0 || sampleRateHz <= 0.0) {
            return new Spectrum(new double[0], new double[0]);
        }
        int segLen = Math.max(4, Math.min(segmentLength, signal.length));
        int step = Math.max(1, segLen - Math.max(0, Math.min(overlap, segLen - 1)));
        int nfft = nextPowerOfTwo(segLen);
        double[] window = WindowFunctions.generate(windowType, segLen);
        double winPower = WindowFunctions.sumOfSquares(window);

        int bins = nfft / 2 + 1;
        double[] psd = new double[bins];
        double[] re = new double[nfft];
        double[] im = new double[nfft];
        int segments = 0;

        for (int start = 0; start + segLen <= signal.length; start += step) {
            Arrays.fill(re, 0.0);
            Arrays.fill(im, 0.0);
            double mean = segmentMean(signal, start, segLen);
            for (int i = 0; i < segLen; i++) {
                re[i] = (signal[start + i] - mean) * window[i];
            }
            fft(re, im);
            for (int k = 0; k < bins; k++) {
                double p = re[k] * re[k] + im[k] * im[k];
                psd[k] += p;
            }
            segments++;
        }

        double[] freqs = new double[bins];
        double norm = segments * sampleRateHz * winPower;
        for (int k = 0; k < bins; k++) {
            freqs[k] = k * sampleRateHz / nfft;
            double val = norm > 0.0 ? psd[k] / norm : 0.0;
            if (k > 0 && k < nfft / 2) {
                val *= 2.0;
            }
            psd[k] = val;
        }
        return new Spectrum(freqs, psd);
    }

    private static double segmentMean(final double[] signal, final int start, final int len) {
        double sum = 0.0;
        for (int i = 0; i < len; i++) {
            sum += signal[start + i];
        }
        return sum / len;
    }

    private static void transform(final double[] real, final double[] imag, final boolean inverse) {
        int n = real.length;
        if (n != imag.length || n == 0 || (n & (n - 1)) != 0) {
            throw new IllegalArgumentException("FFT requires equal power-of-two arrays, got " + n);
        }
        bitReversePermute(real, imag);
        double sign = inverse ? 2.0 * Math.PI : -2.0 * Math.PI;
        for (int size = 2; size <= n; size <<= 1) {
            int half = size >>> 1;
            double angle = sign / size;
            double wStepRe = Math.cos(angle);
            double wStepIm = Math.sin(angle);
            for (int start = 0; start < n; start += size) {
                butterflyBlock(real, imag, start, half, wStepRe, wStepIm);
            }
        }
    }

    private static void bitReversePermute(final double[] real, final double[] imag) {
        int n = real.length;
        int j = 0;
        for (int i = 1; i < n; i++) {
            int bit = n >>> 1;
            while ((j & bit) != 0) {
                j ^= bit;
                bit >>>= 1;
            }
            j ^= bit;
            if (i < j) {
                double tr = real[i];
                real[i] = real[j];
                real[j] = tr;
                double ti = imag[i];
                imag[i] = imag[j];
                imag[j] = ti;
            }
        }
    }

    private static void butterflyBlock(final double[] real, final double[] imag, final int start,
            final int half, final double wStepRe, final double wStepIm) {
        double wRe = 1.0;
        double wIm = 0.0;
        for (int k = 0; k < half; k++) {
            int even = start + k;
            int odd = even + half;
            double tRe = wRe * real[odd] - wIm * imag[odd];
            double tIm = wRe * imag[odd] + wIm * real[odd];
            real[odd] = real[even] - tRe;
            imag[odd] = imag[even] - tIm;
            real[even] += tRe;
            imag[even] += tIm;
            double nextWRe = wRe * wStepRe - wIm * wStepIm;
            wIm = wRe * wStepIm + wIm * wStepRe;
            wRe = nextWRe;
        }
    }
}
