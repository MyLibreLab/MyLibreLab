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

import com.github.mylibrelab.variables.VSComplex;

/**
 * Control-systems analysis and PID auto-tuning suite: continuous transfer functions, Bode
 * magnitude/phase responses, time-domain step responses with overshoot/rise/settling metrics, and
 * Ziegler-Nichols / Cohen-Coon PID tuning rules.
 */
public final class ControlSystems {

    private ControlSystems() {}

    public record PidGains(double kp, double ki, double kd) {}

    public record BodeResult(double[] frequenciesHz, double[] magnitudeDb, double[] phaseDeg) {
        @Override
        public boolean equals(final Object o) {
            return o instanceof BodeResult other
                    && Arrays.equals(frequenciesHz, other.frequenciesHz)
                    && Arrays.equals(magnitudeDb, other.magnitudeDb)
                    && Arrays.equals(phaseDeg, other.phaseDeg);
        }

        @Override
        public int hashCode() {
            return 31 * (31 * Arrays.hashCode(frequenciesHz) + Arrays.hashCode(magnitudeDb))
                    + Arrays.hashCode(phaseDeg);
        }

        @Override
        public String toString() {
            return "BodeResult[points=" + frequenciesHz.length + "]";
        }
    }

    public record StepResult(
            double[] t,
            double[] y,
            double steadyState,
            double overshootPercent,
            double riseTimeSec) {

        @Override
        public boolean equals(final Object o) {
            return o instanceof StepResult other
                    && Double.compare(steadyState, other.steadyState) == 0
                    && Double.compare(overshootPercent, other.overshootPercent) == 0
                    && Double.compare(riseTimeSec, other.riseTimeSec) == 0
                    && Arrays.equals(t, other.t)
                    && Arrays.equals(y, other.y);
        }

        @Override
        public int hashCode() {
            return 31 * Arrays.hashCode(t) + Arrays.hashCode(y);
        }

        @Override
        public String toString() {
            return "StepResult[n=" + t.length + ", ss=" + steadyState + ", os%=" + overshootPercent + "]";
        }
    }

    public record TransferFunction(double[] num, double[] den) {
        public TransferFunction {
            if (den == null || den.length == 0 || den[0] == 0.0) {
                throw new IllegalArgumentException("Denominator polynomial must have a non-zero leading term");
            }
            num = num == null ? new double[] {0.0} : num.clone();
            den = den.clone();
        }

        public VSComplex evalAt(final VSComplex s) {
            VSComplex nVal = evalPoly(num, s);
            VSComplex dVal = evalPoly(den, s);
            return nVal.divide(dVal);
        }

        public BodeResult bode(final double[] frequenciesHz) {
            double[] magDb = new double[frequenciesHz.length];
            double[] phaseDeg = new double[frequenciesHz.length];
            for (int i = 0; i < frequenciesHz.length; i++) {
                double omega = 2.0 * Math.PI * frequenciesHz[i];
                VSComplex resp = evalAt(new VSComplex(0.0, omega));
                double mag = Math.max(1e-30, resp.magnitude());
                magDb[i] = 20.0 * Math.log10(mag);
                phaseDeg[i] = resp.phaseDeg();
            }
            return new BodeResult(frequenciesHz.clone(), magDb, phaseDeg);
        }

        /**
         * Computes the unit step response via controllable canonical form and RK4 integration.
         */
        public StepResult stepResponse(final double tEnd, final int steps) {
            int n = den.length - 1;
            CanonicalForm cf = buildCanonicalForm(num, den);
            if (n == 0) {
                return constantStepResponse(cf.feedthrough, tEnd, steps);
            }
            OdeSolvers.OdeSolution sol = integrateUnitStep(cf.a, n, tEnd, steps);
            return buildStepMetrics(sol, cf, num[num.length - 1] / den[den.length - 1]);
        }

        private static final class CanonicalForm {
            final double[] a;
            final double[] c;
            final double feedthrough;

            CanonicalForm(final double[] a, final double[] c, final double feedthrough) {
                this.a = a;
                this.c = c;
                this.feedthrough = feedthrough;
            }
        }

        private static CanonicalForm buildCanonicalForm(final double[] num, final double[] den) {
            int n = den.length - 1;
            double a0 = den[0];
            double[] a = new double[n];
            for (int i = 0; i < n; i++) {
                a[i] = den[n - i] / a0;
            }
            double[] bPadded = new double[n + 1];
            int offset = (n + 1) - num.length;
            for (int i = 0; i < num.length; i++) {
                if (i + offset >= 0) {
                    bPadded[i + offset] = num[i] / a0;
                }
            }
            double feedthrough = bPadded[0];
            double[] c = new double[n];
            for (int i = 0; i < n; i++) {
                c[i] = bPadded[n - i] - feedthrough * a[i];
            }
            return new CanonicalForm(a, c, feedthrough);
        }

        private static StepResult constantStepResponse(final double value, final double tEnd, final int steps) {
            double[] t = new double[steps + 1];
            double[] y = new double[steps + 1];
            for (int i = 0; i <= steps; i++) {
                t[i] = tEnd * i / steps;
                y[i] = value;
            }
            return new StepResult(t, y, value, 0.0, 0.0);
        }

        private static OdeSolvers.OdeSolution integrateUnitStep(final double[] a, final int n,
                final double tEnd, final int steps) {
            return OdeSolvers.rk4((t, x) -> {
                double[] dx = new double[n];
                System.arraycopy(x, 1, dx, 0, n - 1);
                double sum = 1.0;
                for (int i = 0; i < n; i++) {
                    sum -= a[i] * x[i];
                }
                dx[n - 1] = sum;
                return dx;
            }, 0.0, new double[n], tEnd, steps);
        }

        private static StepResult buildStepMetrics(final OdeSolvers.OdeSolution sol,
                final CanonicalForm cf, final double steadyState) {
            double[] t = sol.t();
            double[] y = new double[t.length];
            double peak = Double.NEGATIVE_INFINITY;
            for (int k = 0; k < t.length; k++) {
                double out = cf.feedthrough + LinearAlgebra.dot(cf.c, sol.y()[k]);
                y[k] = out;
                if (out > peak) {
                    peak = out;
                }
            }
            double overshoot = Math.abs(steadyState) > 1e-12 && peak > steadyState
                    ? ((peak - steadyState) / Math.abs(steadyState)) * 100.0
                    : 0.0;
            return new StepResult(t, y, steadyState, overshoot, computeRiseTime(t, y, steadyState));
        }

        private static double computeRiseTime(final double[] t, final double[] y, final double ss) {
            if (ss <= 0.0) {
                return 0.0;
            }
            double t10 = -1.0;
            double t90 = -1.0;
            for (int i = 0; i < t.length; i++) {
                if (t10 < 0.0 && y[i] >= 0.1 * ss) {
                    t10 = t[i];
                }
                if (t90 < 0.0 && y[i] >= 0.9 * ss) {
                    t90 = t[i];
                }
            }
            return (t10 >= 0.0 && t90 >= t10) ? (t90 - t10) : 0.0;
        }

        private static VSComplex evalPoly(final double[] coeffs, final VSComplex s) {
            VSComplex acc = new VSComplex(0.0, 0.0);
            for (double c : coeffs) {
                acc = acc.multiply(s).add(new VSComplex(c, 0.0));
            }
            return acc;
        }

        @Override
        public boolean equals(final Object o) {
            return o instanceof TransferFunction other
                    && Arrays.equals(num, other.num)
                    && Arrays.equals(den, other.den);
        }

        @Override
        public int hashCode() {
            return 31 * Arrays.hashCode(num) + Arrays.hashCode(den);
        }

        @Override
        public String toString() {
            return "TransferFunction[num=" + Arrays.toString(num) + ", den=" + Arrays.toString(den) + "]";
        }
    }

    /** Classic Ziegler-Nichols closed-loop PID tuning from ultimate gain Ku and period Tu. */
    public static PidGains tuneZieglerNicholsUltimate(final double ku, final double tu) {
        double kp = 0.6 * ku;
        double ti = 0.5 * tu;
        double td = 0.125 * tu;
        return new PidGains(kp, kp / ti, kp * td);
    }

    /** Ziegler-Nichols open-loop PID tuning from FOPDT gain K, dead time L, and time constant T. */
    public static PidGains tuneZieglerNicholsStep(final double k, final double deadTimeL, final double timeConstT) {
        double kp = 1.2 * timeConstT / (k * deadTimeL);
        double ti = 2.0 * deadTimeL;
        double td = 0.5 * deadTimeL;
        return new PidGains(kp, kp / ti, kp * td);
    }

    /** Cohen-Coon PID tuning for lag-dominant FOPDT processes. */
    public static PidGains tuneCohenCoon(final double k, final double deadTimeL, final double timeConstT) {
        double ratio = deadTimeL / timeConstT;
        double kp = (1.0 / (k * ratio)) * (4.0 / 3.0 + ratio / 4.0);
        double ti = deadTimeL * (32.0 + 6.0 * ratio) / (13.0 + 8.0 * ratio);
        double td = deadTimeL * 4.0 / (11.0 + 2.0 * ratio);
        return new PidGains(kp, kp / ti, kp * td);
    }
}
