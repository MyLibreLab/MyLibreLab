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

/**
 * Standard spectral window functions with coherent gain and power normalization utilities.
 */
public final class WindowFunctions {

    public enum Type {
        RECTANGULAR,
        HANN,
        HAMMING,
        BLACKMAN,
        BLACKMAN_HARRIS,
        FLAT_TOP,
        KAISER
    }

    private WindowFunctions() {}

    public static double[] generate(final Type type, final int length) {
        return generate(type, length, 8.6);
    }

    public static double[] generate(final Type type, final int length, final double kaiserBeta) {
        if (length <= 0) {
            return new double[0];
        }
        double[] w = new double[length];
        if (length == 1) {
            w[0] = 1.0;
            return w;
        }
        double denom = length - 1.0;
        double i0Beta = type == Type.KAISER ? besselI0(kaiserBeta) : 1.0;
        for (int n = 0; n < length; n++) {
            double frac = n / denom;
            w[n] = evaluateWindow(type, frac, kaiserBeta, i0Beta);
        }
        return w;
    }

    public static double[] apply(final double[] signal, final Type type) {
        double[] w = generate(type, signal.length);
        double[] out = new double[signal.length];
        for (int i = 0; i < signal.length; i++) {
            out[i] = signal[i] * w[i];
        }
        return out;
    }

    public static double sumOfSquares(final double[] window) {
        double sum = 0.0;
        for (double v : window) {
            sum += v * v;
        }
        return sum;
    }

    public static double coherentGain(final double[] window) {
        if (window.length == 0) {
            return 0.0;
        }
        double sum = 0.0;
        for (double v : window) {
            sum += v;
        }
        return sum / window.length;
    }

    private static double evaluateWindow(final Type type, final double frac,
            final double kaiserBeta, final double i0Beta) {
        double twoPi = 2.0 * Math.PI * frac;
        switch (type) {
            case RECTANGULAR:
                return 1.0;
            case HANN:
                return 0.5 * (1.0 - Math.cos(twoPi));
            case HAMMING:
                return 0.54 - 0.46 * Math.cos(twoPi);
            case BLACKMAN:
                return 0.42 - 0.5 * Math.cos(twoPi) + 0.08 * Math.cos(2.0 * twoPi);
            case BLACKMAN_HARRIS:
                return 0.35875 - 0.48829 * Math.cos(twoPi)
                        + 0.14128 * Math.cos(2.0 * twoPi)
                        - 0.01168 * Math.cos(3.0 * twoPi);
            case FLAT_TOP:
                return 0.21557895 - 0.41663158 * Math.cos(twoPi)
                        + 0.277263158 * Math.cos(2.0 * twoPi)
                        - 0.083578947 * Math.cos(3.0 * twoPi)
                        + 0.006947368 * Math.cos(4.0 * twoPi);
            case KAISER:
                double x = 2.0 * frac - 1.0;
                double arg = kaiserBeta * Math.sqrt(Math.max(0.0, 1.0 - x * x));
                return besselI0(arg) / i0Beta;
            default:
                return 1.0;
        }
    }

    static double besselI0(final double x) {
        double sum = 1.0;
        double term = 1.0;
        double halfX = 0.5 * x;
        for (int k = 1; k <= 30; k++) {
            term *= (halfX / k) * (halfX / k);
            sum += term;
            if (term < 1e-15 * sum) {
                break;
            }
        }
        return sum;
    }
}
