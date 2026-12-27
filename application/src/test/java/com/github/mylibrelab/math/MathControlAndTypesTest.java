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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.github.mylibrelab.variables.VSCluster;
import com.github.mylibrelab.variables.VSComplex;
import com.github.mylibrelab.variables.VSEnum;

import VisualLogic.ExternalIF;
import VisualLogic.VSDataType;

class MathControlAndTypesTest {

    @Test
    void complexClusterAndEnumWireTypesWorkAndRegisterInVSDataType() {
        VSComplex a = new VSComplex(3.0, 4.0);
        VSComplex b = new VSComplex(1.0, -2.0);
        assertEquals(5.0, a.magnitude(), 1e-12);
        assertEquals(new VSComplex(11.0, -2.0), a.multiply(b));
        VSComplex q = a.divide(b);
        assertEquals(a.getReal(), q.multiply(b).getReal(), 1e-12);
        assertEquals(a.getImag(), q.multiply(b).getImag(), 1e-12);
        assertEquals(ExternalIF.C_COMPLEX, VSDataType.getDataType(a));

        VSCluster cluster = new VSCluster()
                .put("tempC", 24.5)
                .put("status", "OK")
                .put("armed", true);
        assertEquals(24.5, cluster.getDouble("tempC", 0.0), 1e-12);
        assertEquals("OK", cluster.getString("status", ""));
        assertTrue(cluster.getBoolean("armed", false));
        assertEquals(ExternalIF.C_CLUSTER, VSDataType.getDataType(cluster));

        VSEnum state = new VSEnum(List.of("IDLE", "MEASURE", "LOG"), 0);
        assertEquals("IDLE", state.getLabel());
        state.next();
        assertEquals("MEASURE", state.getLabel());
        assertTrue(state.setByLabel("LOG"));
        assertEquals(2, state.getIndex());
        assertEquals(ExternalIF.C_ENUM, VSDataType.getDataType(state));
    }

    @Test
    void linearAlgebraSolvesSystemsQrCholeskyAndEigenvalues() {
        double[][] a = {
                {4.0, 1.0, 1.0},
                {1.0, 3.0, 0.0},
                {1.0, 0.0, 2.0}
        };
        double[] b = {6.0, 4.0, 3.0};
        double[] x = LinearAlgebra.solve(a, b);
        assertArrayEquals(new double[] {1.0, 1.0, 1.0}, x, 1e-11);
        assertEquals(19.0, LinearAlgebra.determinant(a), 1e-11);

        double[][] inv = LinearAlgebra.inverse(a);
        double[][] prod = LinearAlgebra.multiply(a, inv);
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                assertEquals(i == j ? 1.0 : 0.0, prod[i][j], 1e-11);
            }
        }

        double[][] chol = LinearAlgebra.cholesky(a);
        double[][] recon = LinearAlgebra.multiply(chol, LinearAlgebra.transpose(chol));
        for (int i = 0; i < 3; i++) {
            assertArrayEquals(a[i], recon[i], 1e-11);
        }

        // Overdetermined least-squares y = 2*t + 1
        double[][] design = {{1.0, 0.0}, {1.0, 1.0}, {1.0, 2.0}, {1.0, 3.0}};
        double[] obs = {1.0, 3.0, 5.0, 7.0};
        assertArrayEquals(new double[] {1.0, 2.0}, LinearAlgebra.leastSquares(design, obs), 1e-11);

        LinearAlgebra.EigenResult eig = LinearAlgebra.symmetricEigenvalues(a);
        double[] evals = eig.eigenvalues().clone();
        Arrays.sort(evals);
        // Trace(A) = 9, Det(A) = 19
        assertEquals(9.0, evals[0] + evals[1] + evals[2], 1e-10);
        assertEquals(19.0, evals[0] * evals[1] * evals[2], 1e-10);
    }

    @Test
    void odeSolversMatchAnalyticalHarmonicOscillatorAndExponential() {
        // dy/dt = -2y, y(0) = 1 => y(1) = exp(-2)
        OdeSolvers.OdeSolution sol = OdeSolvers.rk45DormandPrince(
                (t, y) -> new double[] {-2.0 * y[0]}, 0.0, new double[] {1.0}, 1.0, 1e-9, 1e-9, 5000);
        double lastY = sol.y()[sol.y().length - 1][0];
        assertEquals(Math.exp(-2.0), lastY, 1e-7);

        // Harmonic oscillator y'' + y = 0, y(0)=1, y'(0)=0 => y(pi) = -1
        OdeSolvers.OdeSolution osc = OdeSolvers.rk4(
                (t, y) -> new double[] {y[1], -y[0]}, 0.0, new double[] {1.0, 0.0}, Math.PI, 400);
        assertEquals(-1.0, osc.y()[osc.y().length - 1][0], 1e-6);
    }

    @Test
    void controlSystemsBodeStepResponseAndPidTuningAreAccurate() {
        // First-order low-pass G(s) = 1 / (s + 1), cutoff at omega = 1 rad/s (f = 1/(2*pi))
        ControlSystems.TransferFunction lpf = new ControlSystems.TransferFunction(
                new double[] {1.0}, new double[] {1.0, 1.0});
        double fc = 1.0 / (2.0 * Math.PI);
        ControlSystems.BodeResult bode = lpf.bode(new double[] {fc * 0.01, fc, fc * 100.0});
        assertEquals(0.0, bode.magnitudeDb()[0], 0.05);
        assertEquals(-3.0103, bode.magnitudeDb()[1], 0.05);
        assertEquals(-45.0, bode.phaseDeg()[1], 0.05);

        // Underdamped 2nd-order system wn=4, zeta=0.25 => G(s) = 16 / (s^2 + 2s + 16)
        // Analytical overshoot = exp(-pi*0.25 / sqrt(1 - 0.0625)) * 100 = 44.43%
        ControlSystems.TransferFunction underdamped = new ControlSystems.TransferFunction(
                new double[] {16.0}, new double[] {1.0, 2.0, 16.0});
        ControlSystems.StepResult step = underdamped.stepResponse(6.0, 1200);
        assertEquals(1.0, step.steadyState(), 1e-9);
        assertEquals(44.43, step.overshootPercent(), 0.5);
        assertTrue(step.riseTimeSec() > 0.2 && step.riseTimeSec() < 0.5);

        ControlSystems.PidGains zn = ControlSystems.tuneZieglerNicholsUltimate(10.0, 2.0);
        assertEquals(6.0, zn.kp(), 1e-9);
        assertEquals(6.0, zn.ki(), 1e-9);
        assertEquals(1.5, zn.kd(), 1e-9);
    }

    @Test
    void numericalOptimizationFindsRootsAndMinima() {
        double root = NumericalOptimization.brentRoot(x -> x * x - 2.0, 1.0, 2.0, 1e-12, 100);
        assertEquals(Math.sqrt(2.0), root, 1e-11);

        double minX = NumericalOptimization.brentMinimize(x -> (x - 3.5) * (x - 3.5) + 1.0, 0.0, 10.0, 1e-9, 100);
        assertEquals(3.5, minX, 1e-7);

        // 2D Rosenbrock function f(x,y) = (1-x)^2 + 100*(y-x^2)^2 => min at (1, 1)
        NumericalOptimization.OptResult opt = NumericalOptimization.nelderMead(
                p -> Math.pow(1.0 - p[0], 2) + 100.0 * Math.pow(p[1] - p[0] * p[0], 2),
                new double[] {-1.2, 1.0}, 0.5, 1e-10, 2000);
        assertTrue(opt.converged());
        assertEquals(1.0, opt.x()[0], 1e-3);
        assertEquals(1.0, opt.x()[1], 1e-3);
    }
}
