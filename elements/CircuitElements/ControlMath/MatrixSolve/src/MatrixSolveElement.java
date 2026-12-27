/*
 * Copyright (C) 2026 MyLibreLab
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

import java.awt.Graphics;
import java.awt.Image;

import com.github.mylibrelab.math.LinearAlgebra;

import VisualLogic.ExternalIF;
import VisualLogic.variables.VS1DDouble;
import VisualLogic.variables.VS2DDouble;
import tools.JVSMain;

/**
 * Solves a square linear system A*x = b via LU decomposition with partial pivoting.
 */
public class MatrixSolveElement extends JVSMain {
    private static final int OUT_X = 0;
    private static final int IN_A = 1;
    private static final int IN_B = 2;

    private Image image;
    private VS2DDouble inA;
    private VS1DDouble inB;
    private final VS1DDouble outX = new VS1DDouble(1);

    public void init() {
        setName("Linear System Solver (Ax=b)");
        image = element.jLoadImage(element.jGetSourcePath() + "icon.png");
        initPins(0, 1, 0, 2);
        initPinVisibility(false, true, false, true);
        setSize(58, 50);
        element.jInitPins();
        setPin(OUT_X, ExternalIF.C_ARRAY1D_DOUBLE, ExternalIF.PIN_OUTPUT);
        setPin(IN_A, ExternalIF.C_ARRAY2D_DOUBLE, ExternalIF.PIN_INPUT);
        setPin(IN_B, ExternalIF.C_ARRAY1D_DOUBLE, ExternalIF.PIN_INPUT);
        element.jSetPinDescription(OUT_X, "Solution vector x");
        element.jSetPinDescription(IN_A, "Coefficient matrix A (NxN)");
        element.jSetPinDescription(IN_B, "Right-hand side vector b (N)");
    }

    public void onDispose() {
        if (image != null) {
            image.flush();
            image = null;
        }
    }

    public void paint(Graphics g) {
        drawImageCentred(g, image);
    }

    public void initInputPins() {
        inA = (VS2DDouble) element.getPinInputReference(IN_A);
        inB = (VS1DDouble) element.getPinInputReference(IN_B);
    }

    public void initOutputPins() {
        element.setPinOutputReference(OUT_X, outX);
    }

    public void process() {
        if (inA == null || inB == null) {
            return;
        }
        int rows = inA.getRows();
        int cols = inA.getColumns();
        double[] b = inB.getValues();
        if (rows == 0 || rows != cols || b.length != rows) {
            return;
        }
        double[][] a = new double[rows][cols];
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                a[r][c] = inA.getValue(c, r);
            }
        }
        try {
            double[] x = LinearAlgebra.solve(a, b);
            outX.setValues(x);
            element.notifyPin(OUT_X);
        } catch (IllegalArgumentException ignored) {
            // Singular matrix: preserve previous output
        }
    }
}
