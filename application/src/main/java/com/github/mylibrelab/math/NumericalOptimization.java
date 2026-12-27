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

import java.util.Arrays;
import java.util.function.DoubleUnaryOperator;
import java.util.function.ToDoubleFunction;

/**
 * Numerical root-finding and derivative-free optimization (Brent 1D root/minimum and
 * multidimensional Nelder-Mead simplex optimizer).
 */
public final class NumericalOptimization {

    private static final double GOLDEN_RATIO_COMP = 0.3819660112501051;

    private NumericalOptimization() {}

    public record OptResult(double[] x, double fx, int iterations, boolean converged) {
        @Override
        public boolean equals(final Object o) {
            return o instanceof OptResult other
                    && iterations == other.iterations
                    && converged == other.converged
                    && Double.compare(fx, other.fx) == 0
                    && Arrays.equals(x, other.x);
        }

        @Override
        public int hashCode() {
            return 31 * (31 * Arrays.hashCode(x) + Double.hashCode(fx)) + iterations;
        }

        @Override
        public String toString() {
            return "OptResult[fx=" + fx + ", iter=" + iterations + ", converged=" + converged + "]";
        }
    }

    /**
     * Finds a root of {@code f} on bracket {@code [aIn, bIn]} where {@code f(aIn) * f(bIn) <= 0}.
     */
    public static double brentRoot(final DoubleUnaryOperator f, final double aIn, final double bIn,
            final double tol, final int maxIter) {
        BrentRootState s = new BrentRootState(aIn, bIn, f.applyAsDouble(aIn), f.applyAsDouble(bIn));
        if (s.fa * s.fb > 0.0) {
            throw new IllegalArgumentException("Root is not bracketed on [" + aIn + ", " + bIn + "]");
        }
        for (int iter = 0; iter < maxIter; iter++) {
            s.normalizeBracket();
            double tol1 = 2.0 * 2.22e-16 * Math.abs(s.b) + 0.5 * tol;
            double xm = 0.5 * (s.c - s.b);
            if (Math.abs(xm) <= tol1 || s.fb == 0.0) {
                return s.b;
            }
            s.advance(f, tol1, xm);
        }
        return s.b;
    }

    /**
     * Finds a local minimum of {@code f} on {@code [ax, bx]} using Brent's 1D method.
     */
    public static double brentMinimize(final DoubleUnaryOperator f, final double ax, final double bx,
            final double tol, final int maxIter) {
        BrentMinState s = new BrentMinState(Math.min(ax, bx), Math.max(ax, bx), f);
        for (int iter = 0; iter < maxIter; iter++) {
            double xm = 0.5 * (s.a + s.b);
            double tol1 = tol * Math.abs(s.x) + 1e-10;
            double tol2 = 2.0 * tol1;
            if (Math.abs(s.x - xm) <= tol2 - 0.5 * (s.b - s.a)) {
                return s.x;
            }
            double step = s.computeStep(xm, tol1, tol2);
            double u = Math.abs(step) >= tol1 ? s.x + step : s.x + Math.copySign(tol1, step);
            s.update(u, f.applyAsDouble(u));
        }
        return s.x;
    }

    /**
     * Multidimensional derivative-free Nelder-Mead simplex minimizer.
     */
    public static OptResult nelderMead(final ToDoubleFunction<double[]> f, final double[] x0,
            final double stepSize, final double tol, final int maxIter) {
        int n = x0.length;
        double[][] simplex = initSimplex(x0, stepSize);
        double[] values = new double[n + 1];
        for (int i = 0; i <= n; i++) {
            values[i] = f.applyAsDouble(simplex[i]);
        }

        int iter = 0;
        boolean converged = false;
        while (iter < maxIter) {
            sortSimplex(simplex, values);
            if (Math.abs(values[n] - values[0]) < tol) {
                converged = true;
                break;
            }
            nelderMeadStep(f, simplex, values, n);
            iter++;
        }
        sortSimplex(simplex, values);
        return new OptResult(simplex[0].clone(), values[0], iter, converged);
    }

    private static double[][] initSimplex(final double[] x0, final double stepSize) {
        int n = x0.length;
        double[][] simplex = new double[n + 1][n];
        simplex[0] = x0.clone();
        for (int i = 0; i < n; i++) {
            simplex[i + 1] = x0.clone();
            simplex[i + 1][i] += stepSize;
        }
        return simplex;
    }

    private static void nelderMeadStep(final ToDoubleFunction<double[]> f,
            final double[][] simplex, final double[] values, final int n) {
        double[] centroid = computeCentroid(simplex, n);
        double[] xr = reflectOrScale(centroid, simplex[n], 1.0);
        double fr = f.applyAsDouble(xr);

        if (fr < values[0]) {
            double[] xe = reflectOrScale(centroid, xr, -2.0);
            double fe = f.applyAsDouble(xe);
            replaceWorst(simplex, values, n, fe < fr ? xe : xr, Math.min(fe, fr));
        } else if (fr < values[n - 1]) {
            replaceWorst(simplex, values, n, xr, fr);
        } else {
            double[] xc = reflectOrScale(centroid, simplex[n], -0.5);
            double fc = f.applyAsDouble(xc);
            if (fc < values[n]) {
                replaceWorst(simplex, values, n, xc, fc);
            } else {
                shrinkSimplex(f, simplex, values);
            }
        }
    }

    private static void replaceWorst(final double[][] simplex, final double[] values,
            final int n, final double[] pt, final double val) {
        simplex[n] = pt;
        values[n] = val;
    }

    private static void sortSimplex(final double[][] simplex, final double[] values) {
        int m = values.length;
        for (int i = 1; i < m; i++) {
            double vKey = values[i];
            double[] sKey = simplex[i];
            int j = i - 1;
            while (j >= 0 && values[j] > vKey) {
                values[j + 1] = values[j];
                simplex[j + 1] = simplex[j];
                j--;
            }
            values[j + 1] = vKey;
            simplex[j + 1] = sKey;
        }
    }

    private static double[] computeCentroid(final double[][] simplex, final int n) {
        double[] c = new double[n];
        for (int i = 0; i < n; i++) {
            for (int d = 0; d < n; d++) {
                c[d] += simplex[i][d];
            }
        }
        for (int d = 0; d < n; d++) {
            c[d] /= n;
        }
        return c;
    }

    private static double[] reflectOrScale(final double[] centroid, final double[] point, final double alpha) {
        double[] out = new double[centroid.length];
        for (int i = 0; i < centroid.length; i++) {
            out[i] = centroid[i] + alpha * (centroid[i] - point[i]);
        }
        return out;
    }

    private static void shrinkSimplex(final ToDoubleFunction<double[]> f,
            final double[][] simplex, final double[] values) {
        int n = simplex[0].length;
        for (int i = 1; i < simplex.length; i++) {
            for (int d = 0; d < n; d++) {
                simplex[i][d] = simplex[0][d] + 0.5 * (simplex[i][d] - simplex[0][d]);
            }
            values[i] = f.applyAsDouble(simplex[i]);
        }
    }

    private static final class BrentRootState {
        double a;
        double b;
        double c;
        double fa;
        double fb;
        double fc;
        double d;
        double e;

        BrentRootState(final double a, final double b, final double fa, final double fb) {
            this.a = a;
            this.b = b;
            this.c = a;
            this.fa = fa;
            this.fb = fb;
            this.fc = fa;
            this.d = b - a;
            this.e = this.d;
        }

        void normalizeBracket() {
            if ((fb > 0.0 && fc > 0.0) || (fb < 0.0 && fc < 0.0)) {
                c = a;
                fc = fa;
                d = b - a;
                e = d;
            }
            if (Math.abs(fc) < Math.abs(fb)) {
                a = b;
                b = c;
                c = a;
                fa = fb;
                fb = fc;
                fc = fa;
            }
        }

        void advance(final DoubleUnaryOperator f, final double tol1, final double xm) {
            if (Math.abs(e) >= tol1 && Math.abs(fa) > Math.abs(fb)) {
                tryInverseInterpolation(tol1, xm);
            } else {
                d = xm;
                e = d;
            }
            a = b;
            fa = fb;
            b += Math.abs(d) > tol1 ? d : Math.copySign(tol1, xm);
            fb = f.applyAsDouble(b);
        }

        private void tryInverseInterpolation(final double tol1, final double xm) {
            double s = fb / fa;
            double p;
            double q;
            if (a == c) {
                p = 2.0 * xm * s;
                q = 1.0 - s;
            } else {
                q = fa / fc;
                double r = fb / fc;
                p = s * (2.0 * xm * q * (q - r) - (b - a) * (r - 1.0));
                q = (q - 1.0) * (r - 1.0) * (s - 1.0);
            }
            if (p > 0.0) {
                q = -q;
            }
            p = Math.abs(p);
            if (2.0 * p < Math.min(3.0 * xm * q - Math.abs(tol1 * q), Math.abs(e * q))) {
                e = d;
                d = p / q;
            } else {
                d = xm;
                e = d;
            }
        }
    }

    private static final class BrentMinState {
        double a;
        double b;
        double x;
        double w;
        double v;
        double fx;
        double fw;
        double fv;
        double d;
        double e;

        BrentMinState(final double a, final double b, final DoubleUnaryOperator f) {
            this.a = a;
            this.b = b;
            this.x = a + GOLDEN_RATIO_COMP * (b - a);
            this.w = this.x;
            this.v = this.x;
            this.fx = f.applyAsDouble(this.x);
            this.fw = this.fx;
            this.fv = this.fx;
        }

        double computeStep(final double xm, final double tol1, final double tol2) {
            if (Math.abs(e) <= tol1) {
                e = x >= xm ? a - x : b - x;
                d = GOLDEN_RATIO_COMP * e;
                return d;
            }
            double r = (x - w) * (fx - fv);
            double q = (x - v) * (fx - fw);
            double p = (x - v) * q - (x - w) * r;
            q = 2.0 * (q - r);
            if (q > 0.0) {
                p = -p;
            }
            q = Math.abs(q);
            double etemp = e;
            e = d;
            if (Math.abs(p) >= Math.abs(0.5 * q * etemp) || p <= q * (a - x) || p >= q * (b - x)) {
                e = x >= xm ? a - x : b - x;
                d = GOLDEN_RATIO_COMP * e;
            } else {
                d = p / q;
                double uTmp = x + d;
                if (uTmp - a < tol2 || b - uTmp < tol2) {
                    d = Math.copySign(tol1, xm - x);
                }
            }
            return d;
        }

        void update(final double u, final double fu) {
            if (fu <= fx) {
                if (u >= x) {
                    a = x;
                } else {
                    b = x;
                }
                v = w;
                fv = fw;
                w = x;
                fw = fx;
                x = u;
                fx = fu;
                return;
            }
            if (u < x) {
                a = u;
            } else {
                b = u;
            }
            if (fu <= fw || w == x) {
                v = w;
                fv = fw;
                w = u;
                fw = fu;
            } else if (fu <= fv || v == x || v == w) {
                v = u;
                fv = fu;
            }
        }
    }
}
