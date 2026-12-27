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

package com.github.mylibrelab.math;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Numerical ordinary differential equation solvers (fixed-step RK4 and adaptive Dormand-Prince
 * RK45) for physical plant simulation and control design.
 */
public final class OdeSolvers {

    private OdeSolvers() {}

    @FunctionalInterface
    public interface OdeFunction {
        double[] eval(double t, double[] y);
    }

    public record OdeSolution(double[] t, double[][] y) {
        @Override
        public boolean equals(final Object o) {
            return o instanceof OdeSolution other
                    && Arrays.equals(t, other.t)
                    && Arrays.deepEquals(y, other.y);
        }

        @Override
        public int hashCode() {
            return 31 * Arrays.hashCode(t) + Arrays.deepHashCode(y);
        }

        @Override
        public String toString() {
            return "OdeSolution[steps=" + t.length + ", dim=" + (y.length > 0 ? y[0].length : 0) + "]";
        }
    }

    public static OdeSolution rk4(final OdeFunction f, final double t0, final double[] y0,
            final double tEnd, final int steps) {
        if (steps < 1) {
            throw new IllegalArgumentException("steps must be >= 1");
        }
        int dim = y0.length;
        double h = (tEnd - t0) / steps;
        double[] ts = new double[steps + 1];
        double[][] ys = new double[steps + 1][dim];
        ts[0] = t0;
        ys[0] = y0.clone();

        for (int i = 0; i < steps; i++) {
            double t = ts[i];
            double[] y = ys[i];
            double[] k1 = f.eval(t, y);
            double[] k2 = f.eval(t + 0.5 * h, linearComb(y, k1, 0.5 * h));
            double[] k3 = f.eval(t + 0.5 * h, linearComb(y, k2, 0.5 * h));
            double[] k4 = f.eval(t + h, linearComb(y, k3, h));

            double[] next = new double[dim];
            for (int d = 0; d < dim; d++) {
                next[d] = y[d] + (h / 6.0) * (k1[d] + 2.0 * k2[d] + 2.0 * k3[d] + k4[d]);
            }
            ts[i + 1] = t0 + (i + 1) * h;
            ys[i + 1] = next;
        }
        return new OdeSolution(ts, ys);
    }

    /**
     * Adaptive Dormand-Prince RK45 solver with 5th-order propagation and 4th-order error control.
     */
    public static OdeSolution rk45DormandPrince(final OdeFunction f, final double t0, final double[] y0,
            final double tEnd, final double absTol, final double relTol, final int maxSteps) {
        int dim = y0.length;
        List<Double> tList = new ArrayList<>();
        List<double[]> yList = new ArrayList<>();
        double t = t0;
        double[] y = y0.clone();
        tList.add(t);
        yList.add(y.clone());

        double h = Math.min((tEnd - t0) / 10.0, 0.05);
        int step = 0;
        while (t < tEnd && step < maxSteps) {
            if (t + h > tEnd) {
                h = tEnd - t;
            }
            DpStep dp = evaluateDormandPrince(f, t, y, h, dim);
            double errRatio = computeErrorRatio(y, dp.y5, dp.err, absTol, relTol);
            if (errRatio <= 1.0) {
                t += h;
                y = dp.y5;
                tList.add(t);
                yList.add(y.clone());
                step++;
            }
            double factor = errRatio == 0.0 ? 2.0 : 0.9 * Math.pow(errRatio, -0.2);
            h *= Math.max(0.2, Math.min(2.5, factor));
        }

        double[] ts = new double[tList.size()];
        double[][] ys = new double[yList.size()][];
        for (int i = 0; i < ts.length; i++) {
            ts[i] = tList.get(i);
            ys[i] = yList.get(i);
        }
        return new OdeSolution(ts, ys);
    }

    private static final class DpStep {
        final double[] y5;
        final double[] err;

        DpStep(final double[] y5, final double[] err) {
            this.y5 = y5;
            this.err = err;
        }
    }

    private static DpStep evaluateDormandPrince(final OdeFunction f, final double t,
            final double[] y, final double h, final int dim) {
        double[] k1 = f.eval(t, y);
        double[] k2 = f.eval(t + h / 5.0, linearComb(y, k1, h / 5.0));

        double[] y3 = new double[dim];
        for (int i = 0; i < dim; i++) {
            y3[i] = y[i] + h * (3.0 / 40.0 * k1[i] + 9.0 / 40.0 * k2[i]);
        }
        double[] k3 = f.eval(t + 3.0 * h / 10.0, y3);

        double[] y4 = new double[dim];
        for (int i = 0; i < dim; i++) {
            y4[i] = y[i] + h * (44.0 / 45.0 * k1[i] - 56.0 / 15.0 * k2[i] + 32.0 / 9.0 * k3[i]);
        }
        double[] k4 = f.eval(t + 4.0 * h / 5.0, y4);

        double[] y5Stage = new double[dim];
        for (int i = 0; i < dim; i++) {
            y5Stage[i] = y[i] + h * (19372.0 / 6561.0 * k1[i] - 25360.0 / 2187.0 * k2[i]
                    + 64448.0 / 6561.0 * k3[i] - 212.0 / 729.0 * k4[i]);
        }
        double[] k5 = f.eval(t + 8.0 * h / 9.0, y5Stage);

        double[] y6Stage = new double[dim];
        for (int i = 0; i < dim; i++) {
            y6Stage[i] = y[i] + h * (9017.0 / 3168.0 * k1[i] - 355.0 / 33.0 * k2[i]
                    + 46732.0 / 5247.0 * k3[i] + 49.0 / 176.0 * k4[i] - 5103.0 / 18656.0 * k5[i]);
        }
        double[] k6 = f.eval(t + h, y6Stage);

        double[] y5 = new double[dim];
        for (int i = 0; i < dim; i++) {
            y5[i] = y[i] + h * (35.0 / 384.0 * k1[i] + 500.0 / 1113.0 * k3[i]
                    + 125.0 / 192.0 * k4[i] - 2187.0 / 6784.0 * k5[i] + 11.0 / 84.0 * k6[i]);
        }
        double[] k7 = f.eval(t + h, y5);

        double[] err = new double[dim];
        for (int i = 0; i < dim; i++) {
            double y4th = y[i] + h * (5179.0 / 57600.0 * k1[i] + 7571.0 / 16695.0 * k3[i]
                    + 393.0 / 640.0 * k4[i] - 92097.0 / 339200.0 * k5[i]
                    + 187.0 / 2100.0 * k6[i] + 1.0 / 40.0 * k7[i]);
            err[i] = Math.abs(y5[i] - y4th);
        }
        return new DpStep(y5, err);
    }

    private static double computeErrorRatio(final double[] y, final double[] y5,
            final double[] err, final double absTol, final double relTol) {
        double maxRatio = 0.0;
        for (int i = 0; i < y.length; i++) {
            double scale = absTol + relTol * Math.max(Math.abs(y[i]), Math.abs(y5[i]));
            maxRatio = Math.max(maxRatio, err[i] / scale);
        }
        return maxRatio;
    }

    private static double[] linearComb(final double[] a, final double[] b, final double scale) {
        double[] out = new double[a.length];
        for (int i = 0; i < a.length; i++) {
            out[i] = a[i] + scale * b[i];
        }
        return out;
    }
}
