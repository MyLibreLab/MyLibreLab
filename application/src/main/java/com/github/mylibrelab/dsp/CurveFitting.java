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
 * Least-squares linear, polynomial, and nonlinear exponential curve fitting with goodness-of-fit
 * metrics ({@code R^2} and RMSE).
 */
public final class CurveFitting {

    private CurveFitting() {}

    /**
     * Polynomial fit {@code y = c[0] + c[1]*x + c[2]*x^2 + ... + c[d]*x^d}.
     */
    public record PolynomialFit(double[] coefficients, double rSquared, double rmse) {
        public PolynomialFit {
            coefficients = coefficients.clone();
        }

        public double[] getCoefficients() {
            return coefficients.clone();
        }

        public double getRSquared() {
            return rSquared;
        }

        public double getRmse() {
            return rmse;
        }

        public double evaluate(final double x) {
            double result = 0.0;
            for (int i = coefficients.length - 1; i >= 0; i--) {
                result = result * x + coefficients[i];
            }
            return result;
        }

        @Override
        public boolean equals(final Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof PolynomialFit)) {
                return false;
            }
            PolynomialFit other = (PolynomialFit) o;
            return Double.compare(rSquared, other.rSquared) == 0
                    && Double.compare(rmse, other.rmse) == 0
                    && java.util.Arrays.equals(coefficients, other.coefficients);
        }

        @Override
        public int hashCode() {
            int result = java.util.Objects.hash(rSquared, rmse);
            return 31 * result + java.util.Arrays.hashCode(coefficients);
        }

        @Override
        public String toString() {
            return "PolynomialFit[coefficients=" + java.util.Arrays.toString(coefficients)
                    + ", rSquared=" + rSquared + ", rmse=" + rmse + "]";
        }
    }

    /**
     * Exponential fit {@code y = amplitude * exp(rate * x)}.
     */
    public record ExponentialFit(double amplitude, double rate, double rSquared, double rmse) {
        public double evaluate(final double x) {
            return amplitude * Math.exp(rate * x);
        }
    }

    public static PolynomialFit fitLinear(final double[] x, final double[] y) {
        return fitPolynomial(x, y, 1);
    }

    /**
     * Fits a degree-{@code degree} polynomial to {@code (x, y)} by solving the normal equations
     * with partial pivoting.
     */
    public static PolynomialFit fitPolynomial(final double[] x, final double[] y, final int degree) {
        if (x.length != y.length || x.length <= degree || degree < 0) {
            throw new IllegalArgumentException(
                    "Need equal arrays with length > degree (" + x.length + " vs degree " + degree + ")");
        }
        int m = degree + 1;
        double[][] a = new double[m][m];
        double[] b = new double[m];
        double[] powers = new double[2 * degree + 1];

        for (int i = 0; i < x.length; i++) {
            double xi = x[i];
            double p = 1.0;
            for (int k = 0; k < powers.length; k++) {
                powers[k] += p;
                p *= xi;
            }
            double py = y[i];
            for (int row = 0; row < m; row++) {
                b[row] += py;
                py *= xi;
            }
        }
        for (int row = 0; row < m; row++) {
            for (int col = 0; col < m; col++) {
                a[row][col] = powers[row + col];
            }
        }
        double[] coeffs = solveLinearSystem(a, b);
        double[] predicted = new double[x.length];
        PolynomialFit provisional = new PolynomialFit(coeffs, 0.0, 0.0);
        for (int i = 0; i < x.length; i++) {
            predicted[i] = provisional.evaluate(x[i]);
        }
        FitError err = computeError(y, predicted);
        return new PolynomialFit(coeffs, err.rSquared(), err.rmse());
    }

    /**
     * Fits {@code y = amplitude * exp(rate * x)} using log-linear initialization followed by
     * Gauss-Newton nonlinear least-squares refinement.
     */
    public static ExponentialFit fitExponential(final double[] x, final double[] y) {
        if (x.length != y.length || x.length < 2) {
            throw new IllegalArgumentException("Need equal arrays with at least 2 points");
        }
        double[] logX = new double[x.length];
        double[] logY = new double[x.length];
        int valid = 0;
        for (int i = 0; i < x.length; i++) {
            if (y[i] > 0.0) {
                logX[valid] = x[i];
                logY[valid] = Math.log(y[i]);
                valid++;
            }
        }
        if (valid < 2) {
            throw new IllegalArgumentException("Exponential fit requires at least 2 positive y values");
        }
        PolynomialFit init = fitLinear(
                java.util.Arrays.copyOf(logX, valid),
                java.util.Arrays.copyOf(logY, valid));
        double amp = Math.exp(init.getCoefficients()[0]);
        double rate = init.getCoefficients()[1];

        boolean converged = false;
        for (int iter = 0; iter < 25 && !converged; iter++) {
            double[] step = gaussNewtonExpStep(x, y, amp, rate);
            if (step.length < 2) {
                converged = true;
            } else {
                amp += step[0];
                rate += step[1];
                converged = Math.hypot(step[0], step[1]) < 1e-12;
            }
        }
        double[] predicted = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            predicted[i] = amp * Math.exp(rate * x[i]);
        }
        FitError err = computeError(y, predicted);
        return new ExponentialFit(amp, rate, err.rSquared(), err.rmse());
    }

    private static double[] gaussNewtonExpStep(final double[] x, final double[] y,
            final double amp, final double rate) {
        double j00 = 0.0;
        double j01 = 0.0;
        double j11 = 0.0;
        double r0 = 0.0;
        double r1 = 0.0;
        for (int i = 0; i < x.length; i++) {
            double e = Math.exp(rate * x[i]);
            double residual = y[i] - amp * e;
            double da = e;
            double dr = amp * x[i] * e;
            j00 += da * da;
            j01 += da * dr;
            j11 += dr * dr;
            r0 += da * residual;
            r1 += dr * residual;
        }
        double det = j00 * j11 - j01 * j01;
        if (Math.abs(det) < 1e-18) {
            return new double[0];
        }
        return new double[] {(j11 * r0 - j01 * r1) / det, (-j01 * r0 + j00 * r1) / det};
    }

    private record FitError(double rSquared, double rmse) {}

    private static FitError computeError(final double[] y, final double[] predicted) {
        double mean = 0.0;
        for (double v : y) {
            mean += v;
        }
        mean /= y.length;
        double ssRes = 0.0;
        double ssTot = 0.0;
        for (int i = 0; i < y.length; i++) {
            double d = y[i] - predicted[i];
            ssRes += d * d;
            double t = y[i] - mean;
            ssTot += t * t;
        }
        double r2 = ssTot > 0.0 ? 1.0 - (ssRes / ssTot) : 1.0;
        return new FitError(r2, Math.sqrt(ssRes / y.length));
    }

    static double[] solveLinearSystem(final double[][] matrix, final double[] rhs) {
        int n = rhs.length;
        double[][] a = new double[n][n + 1];
        for (int i = 0; i < n; i++) {
            System.arraycopy(matrix[i], 0, a[i], 0, n);
            a[i][n] = rhs[i];
        }
        for (int col = 0; col < n; col++) {
            int pivot = findPivotRow(a, col, n);
            double[] tmp = a[col];
            a[col] = a[pivot];
            a[pivot] = tmp;
            double diag = a[col][col];
            if (Math.abs(diag) < 1e-15) {
                throw new IllegalArgumentException("Singular normal matrix in curve fitting");
            }
            for (int row = col + 1; row < n; row++) {
                double factor = a[row][col] / diag;
                for (int k = col; k <= n; k++) {
                    a[row][k] -= factor * a[col][k];
                }
            }
        }
        double[] sol = new double[n];
        for (int row = n - 1; row >= 0; row--) {
            double sum = a[row][n];
            for (int col = row + 1; col < n; col++) {
                sum -= a[row][col] * sol[col];
            }
            sol[row] = sum / a[row][row];
        }
        return sol;
    }

    private static int findPivotRow(final double[][] a, final int col, final int n) {
        int best = col;
        double bestVal = Math.abs(a[col][col]);
        for (int row = col + 1; row < n; row++) {
            double val = Math.abs(a[row][col]);
            if (val > bestVal) {
                bestVal = val;
                best = row;
            }
        }
        return best;
    }
}
