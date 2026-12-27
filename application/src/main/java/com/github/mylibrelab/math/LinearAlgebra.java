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

/**
 * Pure-Java IEEE-754 dense linear algebra suite (LU with partial pivoting, linear system solve,
 * determinant, matrix inverse, Cholesky, Householder QR / least-squares, and Jacobi symmetric
 * eigen-decomposition).
 */
public final class LinearAlgebra {

    private static final double SINGULAR_TOL = 1e-14;

    private LinearAlgebra() {}

    public record LuResult(double[][] lu, int[] pivot, int pivotSign) {
        @Override
        public boolean equals(final Object o) {
            return o instanceof LuResult other
                    && pivotSign == other.pivotSign
                    && Arrays.equals(pivot, other.pivot)
                    && Arrays.deepEquals(lu, other.lu);
        }

        @Override
        public int hashCode() {
            return 31 * (31 * Arrays.deepHashCode(lu) + Arrays.hashCode(pivot)) + pivotSign;
        }

        @Override
        public String toString() {
            return "LuResult[n=" + lu.length + ", sign=" + pivotSign + "]";
        }
    }

    public record QrResult(double[][] q, double[][] r) {
        @Override
        public boolean equals(final Object o) {
            return o instanceof QrResult other
                    && Arrays.deepEquals(q, other.q)
                    && Arrays.deepEquals(r, other.r);
        }

        @Override
        public int hashCode() {
            return 31 * Arrays.deepHashCode(q) + Arrays.deepHashCode(r);
        }

        @Override
        public String toString() {
            return "QrResult[m=" + q.length + ", n=" + r[0].length + "]";
        }
    }

    public record EigenResult(double[] eigenvalues, double[][] eigenvectors) {
        @Override
        public boolean equals(final Object o) {
            return o instanceof EigenResult other
                    && Arrays.equals(eigenvalues, other.eigenvalues)
                    && Arrays.deepEquals(eigenvectors, other.eigenvectors);
        }

        @Override
        public int hashCode() {
            return 31 * Arrays.hashCode(eigenvalues) + Arrays.deepHashCode(eigenvectors);
        }

        @Override
        public String toString() {
            return "EigenResult[n=" + eigenvalues.length + "]";
        }
    }

    public static double[][] identity(final int n) {
        double[][] id = new double[n][n];
        for (int i = 0; i < n; i++) {
            id[i][i] = 1.0;
        }
        return id;
    }

    public static double[][] transpose(final double[][] a) {
        int m = a.length;
        int n = a[0].length;
        double[][] t = new double[n][m];
        for (int i = 0; i < m; i++) {
            for (int j = 0; j < n; j++) {
                t[j][i] = a[i][j];
            }
        }
        return t;
    }

    public static double[][] multiply(final double[][] a, final double[][] b) {
        int m = a.length;
        int k = a[0].length;
        int n = b[0].length;
        if (b.length != k) {
            throw new IllegalArgumentException("Incompatible matrix dimensions for multiplication");
        }
        double[][] c = new double[m][n];
        for (int i = 0; i < m; i++) {
            for (int p = 0; p < k; p++) {
                double aip = a[i][p];
                for (int j = 0; j < n; j++) {
                    c[i][j] += aip * b[p][j];
                }
            }
        }
        return c;
    }

    public static double[] matVec(final double[][] a, final double[] x) {
        int m = a.length;
        int n = a[0].length;
        if (x.length != n) {
            throw new IllegalArgumentException("Vector length mismatch");
        }
        double[] y = new double[m];
        for (int i = 0; i < m; i++) {
            double sum = 0.0;
            for (int j = 0; j < n; j++) {
                sum += a[i][j] * x[j];
            }
            y[i] = sum;
        }
        return y;
    }

    public static double dot(final double[] a, final double[] b) {
        double sum = 0.0;
        for (int i = 0; i < a.length; i++) {
            sum += a[i] * b[i];
        }
        return sum;
    }

    public static double norm2(final double[] v) {
        return Math.sqrt(dot(v, v));
    }

    public static LuResult luDecompose(final double[][] a) {
        int n = a.length;
        double[][] lu = copyMatrix(a);
        int[] piv = new int[n];
        for (int i = 0; i < n; i++) {
            piv[i] = i;
        }
        int sign = 1;
        for (int k = 0; k < n; k++) {
            int p = findPivotRow(lu, k);
            if (Math.abs(lu[p][k]) < SINGULAR_TOL) {
                throw new IllegalArgumentException("Matrix is singular or nearly singular");
            }
            if (p != k) {
                swapRows(lu, piv, k, p);
                sign = -sign;
            }
            eliminateBelow(lu, k);
        }
        return new LuResult(lu, piv, sign);
    }

    private static int findPivotRow(final double[][] lu, final int k) {
        int p = k;
        double maxVal = Math.abs(lu[k][k]);
        for (int i = k + 1; i < lu.length; i++) {
            double cand = Math.abs(lu[i][k]);
            if (cand > maxVal) {
                maxVal = cand;
                p = i;
            }
        }
        return p;
    }

    private static void swapRows(final double[][] lu, final int[] piv, final int k, final int p) {
        double[] tmpRow = lu[k];
        lu[k] = lu[p];
        lu[p] = tmpRow;
        int tmpPiv = piv[k];
        piv[k] = piv[p];
        piv[p] = tmpPiv;
    }

    private static void eliminateBelow(final double[][] lu, final int k) {
        int n = lu.length;
        double diag = lu[k][k];
        for (int i = k + 1; i < n; i++) {
            lu[i][k] /= diag;
            double factor = lu[i][k];
            for (int j = k + 1; j < n; j++) {
                lu[i][j] -= factor * lu[k][j];
            }
        }
    }

    public static double[] solve(final double[][] a, final double[] b) {
        LuResult res = luDecompose(a);
        return solveFromLu(res, b);
    }

    public static double determinant(final double[][] a) {
        LuResult res = luDecompose(a);
        double det = res.pivotSign();
        for (int i = 0; i < res.lu().length; i++) {
            det *= res.lu()[i][i];
        }
        return det;
    }

    public static double[][] inverse(final double[][] a) {
        int n = a.length;
        LuResult res = luDecompose(a);
        double[][] inv = new double[n][n];
        double[] e = new double[n];
        for (int col = 0; col < n; col++) {
            Arrays.fill(e, 0.0);
            e[col] = 1.0;
            double[] x = solveFromLu(res, e);
            for (int row = 0; row < n; row++) {
                inv[row][col] = x[row];
            }
        }
        return inv;
    }

    public static double[][] cholesky(final double[][] a) {
        int n = a.length;
        double[][] l = new double[n][n];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j <= i; j++) {
                double sum = a[i][j];
                for (int k = 0; k < j; k++) {
                    sum -= l[i][k] * l[j][k];
                }
                if (i == j) {
                    if (sum <= 0.0) {
                        throw new IllegalArgumentException("Matrix is not symmetric positive definite");
                    }
                    l[i][j] = Math.sqrt(sum);
                } else {
                    l[i][j] = sum / l[j][j];
                }
            }
        }
        return l;
    }

    public static QrResult qrDecompose(final double[][] a) {
        int m = a.length;
        int n = a[0].length;
        double[][] r = copyMatrix(a);
        double[][] q = identity(m);

        int steps = Math.min(m, n);
        for (int k = 0; k < steps; k++) {
            applyHouseholderColumn(q, r, k);
        }
        return new QrResult(q, r);
    }

    private static void applyHouseholderColumn(final double[][] q, final double[][] r, final int k) {
        int m = r.length;
        double norm = 0.0;
        for (int i = k; i < m; i++) {
            norm += r[i][k] * r[i][k];
        }
        norm = Math.sqrt(norm);
        if (norm < SINGULAR_TOL) {
            return;
        }
        double alpha = r[k][k] >= 0.0 ? -norm : norm;
        double[] v = new double[m - k];
        v[0] = r[k][k] - alpha;
        for (int i = k + 1; i < m; i++) {
            v[i - k] = r[i][k];
        }
        double vNormSq = dot(v, v);
        if (vNormSq >= SINGULAR_TOL) {
            applyHouseholderLeft(r, v, vNormSq, k);
            applyHouseholderRight(q, v, vNormSq, k);
        }
    }

    public static double[] leastSquares(final double[][] a, final double[] b) {
        QrResult qr = qrDecompose(a);
        int m = a.length;
        int n = a[0].length;
        double[] qtb = new double[n];
        for (int j = 0; j < n; j++) {
            double sum = 0.0;
            for (int i = 0; i < m; i++) {
                sum += qr.q()[i][j] * b[i];
            }
            qtb[j] = sum;
        }
        double[] x = new double[n];
        for (int i = n - 1; i >= 0; i--) {
            double sum = qtb[i];
            for (int j = i + 1; j < n; j++) {
                sum -= qr.r()[i][j] * x[j];
            }
            x[i] = sum / qr.r()[i][i];
        }
        return x;
    }

    public static EigenResult symmetricEigenvalues(final double[][] a) {
        int n = a.length;
        double[][] d = copyMatrix(a);
        double[][] v = identity(n);
        int maxSweeps = 100 * n * n;
        for (int iter = 0; iter < maxSweeps; iter++) {
            int p = 0;
            int q = 1;
            double maxOff = 0.0;
            for (int i = 0; i < n; i++) {
                for (int j = i + 1; j < n; j++) {
                    double val = Math.abs(d[i][j]);
                    if (val > maxOff) {
                        maxOff = val;
                        p = i;
                        q = j;
                    }
                }
            }
            if (maxOff < 1e-12) {
                break;
            }
            jacobiRotate(d, v, p, q);
        }
        double[] evals = new double[n];
        Arrays.setAll(evals, i -> d[i][i]);
        return new EigenResult(evals, v);
    }

    private static void jacobiRotate(final double[][] d, final double[][] v, final int p, final int q) {
        int n = d.length;
        double tau = (d[q][q] - d[p][p]) / (2.0 * d[p][q]);
        double t = tau >= 0.0
                ? 1.0 / (tau + Math.hypot(1.0, tau))
                : -1.0 / (-tau + Math.hypot(1.0, tau));
        double c = 1.0 / Math.hypot(1.0, t);
        double s = t * c;

        double app = d[p][p];
        double aqq = d[q][q];
        double apq = d[p][q];
        d[p][p] = c * c * app - 2.0 * s * c * apq + s * s * aqq;
        d[q][q] = s * s * app + 2.0 * s * c * apq + c * c * aqq;
        d[p][q] = 0.0;
        d[q][p] = 0.0;

        for (int k = 0; k < n; k++) {
            if (k != p && k != q) {
                double dkp = d[k][p];
                double dkq = d[k][q];
                d[k][p] = c * dkp - s * dkq;
                d[p][k] = d[k][p];
                d[k][q] = s * dkp + c * dkq;
                d[q][k] = d[k][q];
            }
            double vkp = v[k][p];
            double vkq = v[k][q];
            v[k][p] = c * vkp - s * vkq;
            v[k][q] = s * vkp + c * vkq;
        }
    }

    private static void applyHouseholderLeft(final double[][] r, final double[] v,
            final double vNormSq, final int k) {
        int m = r.length;
        int n = r[0].length;
        for (int j = k; j < n; j++) {
            double dot = 0.0;
            for (int i = k; i < m; i++) {
                dot += v[i - k] * r[i][j];
            }
            double scale = 2.0 * dot / vNormSq;
            for (int i = k; i < m; i++) {
                r[i][j] -= scale * v[i - k];
            }
        }
    }

    private static void applyHouseholderRight(final double[][] q, final double[] v,
            final double vNormSq, final int k) {
        int m = q.length;
        for (int i = 0; i < m; i++) {
            double dot = 0.0;
            for (int j = k; j < m; j++) {
                dot += q[i][j] * v[j - k];
            }
            double scale = 2.0 * dot / vNormSq;
            for (int j = k; j < m; j++) {
                q[i][j] -= scale * v[j - k];
            }
        }
    }

    private static double[] solveFromLu(final LuResult res, final double[] b) {
        double[][] lu = res.lu();
        int[] piv = res.pivot();
        int n = lu.length;
        double[] x = new double[n];
        for (int i = 0; i < n; i++) {
            x[i] = b[piv[i]];
        }
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < i; j++) {
                x[i] -= lu[i][j] * x[j];
            }
        }
        for (int i = n - 1; i >= 0; i--) {
            for (int j = i + 1; j < n; j++) {
                x[i] -= lu[i][j] * x[j];
            }
            x[i] /= lu[i][i];
        }
        return x;
    }

    private static double[][] copyMatrix(final double[][] a) {
        double[][] copy = new double[a.length][];
        for (int i = 0; i < a.length; i++) {
            copy[i] = a[i].clone();
        }
        return copy;
    }
}
