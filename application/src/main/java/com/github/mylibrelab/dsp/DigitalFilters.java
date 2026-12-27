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
import java.util.List;

/**
 * Analytical IIR (Butterworth, Chebyshev Type I, biquad notch/bandpass) and windowed-sinc FIR
 * digital filter design and execution, including zero-phase forward-backward ({@code filtfilt})
 * filtering.
 */
public final class DigitalFilters {

    private DigitalFilters() {}

    /**
     * Normalized second-order IIR section (a0 = 1) evaluated in Direct Form II Transposed.
     */
    public record BiquadCoefficients(double b0, double b1, double b2, double a1, double a2) {}

    /**
     * Stateful cascade of second-order IIR sections.
     */
    public static final class IirFilter {
        private final List<BiquadCoefficients> sections;
        private final double[] z1;
        private final double[] z2;

        public IirFilter(final List<BiquadCoefficients> sections) {
            this.sections = List.copyOf(sections);
            this.z1 = new double[this.sections.size()];
            this.z2 = new double[this.sections.size()];
        }

        public List<BiquadCoefficients> getSections() {
            return sections;
        }

        public void reset() {
            java.util.Arrays.fill(z1, 0.0);
            java.util.Arrays.fill(z2, 0.0);
        }

        public double processSample(final double input) {
            double x = input;
            for (int i = 0; i < sections.size(); i++) {
                BiquadCoefficients c = sections.get(i);
                double y = c.b0() * x + z1[i];
                z1[i] = c.b1() * x - c.a1() * y + z2[i];
                z2[i] = c.b2() * x - c.a2() * y;
                x = y;
            }
            return x;
        }

        public double[] processBlock(final double[] input) {
            double[] out = new double[input.length];
            for (int i = 0; i < input.length; i++) {
                out[i] = processSample(input[i]);
            }
            return out;
        }

        /**
         * Zero-phase forward-backward filtering ({@code filtfilt}) with odd-reflected edge padding
         * to minimize startup transients.
         */
        public double[] filterZeroPhase(final double[] input) {
            if (input.length <= 1) {
                return input.clone();
            }
            int pad = Math.min(input.length - 1, Math.max(6, 3 * sections.size() * 2));
            double[] padded = reflectPad(input, pad);
            reset();
            double[] fwd = processBlock(padded);
            reverseInPlace(fwd);
            reset();
            double[] bwd = processBlock(fwd);
            reverseInPlace(bwd);
            double[] result = new double[input.length];
            System.arraycopy(bwd, pad, result, 0, input.length);
            return result;
        }

        /**
         * Evaluates the analytical magnitude response {@code |H(e^{j*2*pi*f/fs})|} at frequency
         * {@code freqHz}.
         */
        public double magnitudeResponse(final double freqHz, final double sampleRateHz) {
            double w = 2.0 * Math.PI * freqHz / sampleRateHz;
            double cos1 = Math.cos(w);
            double sin1 = Math.sin(w);
            double cos2 = Math.cos(2.0 * w);
            double sin2 = Math.sin(2.0 * w);
            double mag = 1.0;
            for (BiquadCoefficients c : sections) {
                double numRe = c.b0() + c.b1() * cos1 + c.b2() * cos2;
                double numIm = -c.b1() * sin1 - c.b2() * sin2;
                double denRe = 1.0 + c.a1() * cos1 + c.a2() * cos2;
                double denIm = -c.a1() * sin1 - c.a2() * sin2;
                mag *= Math.hypot(numRe, numIm) / Math.hypot(denRe, denIm);
            }
            return mag;
        }

        private static double[] reflectPad(final double[] x, final int pad) {
            double[] out = new double[x.length + 2 * pad];
            for (int i = 0; i < pad; i++) {
                out[i] = 2.0 * x[0] - x[pad - i];
                out[pad + x.length + i] = 2.0 * x[x.length - 1] - x[x.length - 2 - i];
            }
            System.arraycopy(x, 0, out, pad, x.length);
            return out;
        }

        private static void reverseInPlace(final double[] arr) {
            for (int i = 0, j = arr.length - 1; i < j; i++, j--) {
                double t = arr[i];
                arr[i] = arr[j];
                arr[j] = t;
            }
        }
    }

    /**
     * Designs an N-th order Butterworth lowpass IIR filter via pre-warped bilinear transform.
     */
    public static IirFilter butterworthLowpass(final int order, final double cutoffHz, final double sampleRateHz) {
        validateCutoff(order, cutoffHz, sampleRateHz);
        double k = Math.tan(Math.PI * cutoffHz / sampleRateHz);
        return buildPrototypeCascade(order, k, 0.0, false);
    }

    /**
     * Designs an N-th order Butterworth highpass IIR filter via pre-warped bilinear transform.
     */
    public static IirFilter butterworthHighpass(final int order, final double cutoffHz, final double sampleRateHz) {
        validateCutoff(order, cutoffHz, sampleRateHz);
        double k = Math.tan(Math.PI * cutoffHz / sampleRateHz);
        return buildPrototypeCascade(order, k, 0.0, true);
    }

    /**
     * Designs an N-th order Chebyshev Type I lowpass IIR filter with {@code rippleDb} passband
     * ripple.
     */
    public static IirFilter chebyshev1Lowpass(final int order, final double rippleDb,
            final double cutoffHz, final double sampleRateHz) {
        validateCutoff(order, cutoffHz, sampleRateHz);
        if (rippleDb <= 0.0) {
            throw new IllegalArgumentException("rippleDb must be positive: " + rippleDb);
        }
        double k = Math.tan(Math.PI * cutoffHz / sampleRateHz);
        return buildPrototypeCascade(order, k, rippleDb, false);
    }

    /**
     * Designs a 2nd-order constant-skirt-gain bandpass biquad centered at {@code centerHz} with
     * quality factor {@code q}.
     */
    public static IirFilter bandpassBiquad(final double centerHz, final double q, final double sampleRateHz) {
        validateCutoff(2, centerHz, sampleRateHz);
        if (q <= 0.0) {
            throw new IllegalArgumentException("Q must be positive: " + q);
        }
        double w0 = 2.0 * Math.PI * centerHz / sampleRateHz;
        double alpha = Math.sin(w0) / (2.0 * q);
        double cosW0 = Math.cos(w0);
        double a0 = 1.0 + alpha;
        BiquadCoefficients sec = new BiquadCoefficients(
                alpha / a0, 0.0, -alpha / a0,
                (-2.0 * cosW0) / a0, (1.0 - alpha) / a0);
        return new IirFilter(List.of(sec));
    }

    /**
     * Designs a 2nd-order notch (bandstop) biquad removing {@code notchHz} with quality factor
     * {@code q}.
     */
    public static IirFilter notchBiquad(final double notchHz, final double q, final double sampleRateHz) {
        validateCutoff(2, notchHz, sampleRateHz);
        if (q <= 0.0) {
            throw new IllegalArgumentException("Q must be positive: " + q);
        }
        double w0 = 2.0 * Math.PI * notchHz / sampleRateHz;
        double alpha = Math.sin(w0) / (2.0 * q);
        double cosW0 = Math.cos(w0);
        double a0 = 1.0 + alpha;
        BiquadCoefficients sec = new BiquadCoefficients(
                1.0 / a0, (-2.0 * cosW0) / a0, 1.0 / a0,
                (-2.0 * cosW0) / a0, (1.0 - alpha) / a0);
        return new IirFilter(List.of(sec));
    }

    /**
     * Designs a linear-phase windowed-sinc FIR lowpass kernel with {@code numTaps} taps (forced
     * odd if even).
     */
    public static double[] firLowpass(final int numTaps, final double cutoffHz, final double sampleRateHz,
            final WindowFunctions.Type windowType) {
        validateCutoff(1, cutoffHz, sampleRateHz);
        int taps = numTaps % 2 == 0 ? numTaps + 1 : Math.max(3, numTaps);
        double fc = cutoffHz / sampleRateHz;
        double[] win = WindowFunctions.generate(windowType, taps);
        double[] h = new double[taps];
        int half = (taps - 1) / 2;
        double sum = 0.0;
        for (int n = 0; n < taps; n++) {
            int m = n - half;
            double sinc = m == 0 ? 2.0 * fc : Math.sin(2.0 * Math.PI * fc * m) / (Math.PI * m);
            h[n] = sinc * win[n];
            sum += h[n];
        }
        for (int n = 0; n < taps; n++) {
            h[n] /= sum;
        }
        return h;
    }

    /**
     * Direct causal FIR convolution.
     */
    public static double[] applyFir(final double[] signal, final double[] kernel) {
        double[] out = new double[signal.length];
        for (int n = 0; n < signal.length; n++) {
            double acc = 0.0;
            int maxK = Math.min(n, kernel.length - 1);
            for (int k = 0; k <= maxK; k++) {
                acc += kernel[k] * signal[n - k];
            }
            out[n] = acc;
        }
        return out;
    }

    private static IirFilter buildPrototypeCascade(final int order, final double k,
            final double rippleDb, final boolean highpass) {
        List<BiquadCoefficients> sections = new ArrayList<>();
        double eps = rippleDb > 0.0 ? Math.sqrt(Math.pow(10.0, rippleDb / 10.0) - 1.0) : 0.0;
        double sinhMu = rippleDb > 0.0 ? Math.sinh(asinh(1.0 / eps) / order) : 1.0;
        double coshMu = rippleDb > 0.0 ? Math.cosh(asinh(1.0 / eps) / order) : 1.0;

        int pairs = order / 2;
        for (int i = 0; i < pairs; i++) {
            double theta = Math.PI * (2.0 * i + 1.0) / (2.0 * order);
            double sigma = -Math.sin(theta) * (rippleDb > 0.0 ? sinhMu : 1.0);
            double omega = Math.cos(theta) * (rippleDb > 0.0 ? coshMu : 1.0);
            double pMagSq = sigma * sigma + omega * omega;
            double pReal = -2.0 * sigma;
            sections.add(bilinearSecondOrder(k, pReal, pMagSq, highpass));
        }
        if (order % 2 == 1) {
            double pole = rippleDb > 0.0 ? sinhMu : 1.0;
            sections.add(bilinearFirstOrder(k, pole, highpass));
        }
        if (rippleDb > 0.0 && order % 2 == 0) {
            double gainScale = 1.0 / Math.sqrt(1.0 + eps * eps);
            BiquadCoefficients first = sections.get(0);
            sections.set(0, new BiquadCoefficients(
                    first.b0() * gainScale, first.b1() * gainScale, first.b2() * gainScale,
                    first.a1(), first.a2()));
        }
        return new IirFilter(sections);
    }

    private static BiquadCoefficients bilinearSecondOrder(final double k, final double pReal,
            final double pMagSq, final boolean highpass) {
        double k2 = k * k;
        if (!highpass) {
            double a0 = 1.0 + pReal * k + pMagSq * k2;
            double gain = pMagSq * k2 / a0;
            return new BiquadCoefficients(
                    gain, 2.0 * gain, gain,
                    2.0 * (pMagSq * k2 - 1.0) / a0,
                    (1.0 - pReal * k + pMagSq * k2) / a0);
        }
        double a0 = pMagSq + pReal * k + k2;
        double gain = 1.0 / a0;
        return new BiquadCoefficients(
                gain, -2.0 * gain, gain,
                2.0 * (k2 - pMagSq) / a0,
                (pMagSq - pReal * k + k2) / a0);
    }

    private static BiquadCoefficients bilinearFirstOrder(final double k, final double pole, final boolean highpass) {
        if (!highpass) {
            double a0 = 1.0 + pole * k;
            double b = pole * k / a0;
            return new BiquadCoefficients(b, b, 0.0, (pole * k - 1.0) / a0, 0.0);
        }
        double a0 = pole + k;
        double b = 1.0 / a0;
        return new BiquadCoefficients(b, -b, 0.0, (k - pole) / a0, 0.0);
    }

    private static void validateCutoff(final int order, final double cutoffHz, final double sampleRateHz) {
        if (order < 1 || order > 12) {
            throw new IllegalArgumentException("Filter order must be in [1, 12]: " + order);
        }
        if (sampleRateHz <= 0.0 || cutoffHz <= 0.0 || cutoffHz >= 0.5 * sampleRateHz) {
            throw new IllegalArgumentException("Cutoff " + cutoffHz + " Hz must be in (0, fs/2)");
        }
    }

    private static double asinh(final double x) {
        return Math.log(x + Math.sqrt(x * x + 1.0));
    }
}
