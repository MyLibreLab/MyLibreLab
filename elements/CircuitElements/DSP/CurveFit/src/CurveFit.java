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

import com.github.mylibrelab.dsp.CurveFitting;

import VisualLogic.ExternalIF;
import VisualLogic.variables.VS1DDouble;
import VisualLogic.variables.VSDouble;
import VisualLogic.variables.VSInteger;
import tools.JVSMain;

/**
 * Least-squares polynomial regression element outputting coefficients, R^2, and RMSE.
 */
public class CurveFit extends JVSMain {
    private static final int OUT_COEFFS = 0;
    private static final int OUT_R2 = 1;
    private static final int OUT_RMSE = 2;
    private static final int IN_X = 3;
    private static final int IN_Y = 4;

    private Image image;
    private final VSInteger degree = new VSInteger(2);
    private final VS1DDouble outCoeffs = new VS1DDouble(0);
    private final VSDouble outR2 = new VSDouble(0.0);
    private final VSDouble outRmse = new VSDouble(0.0);

    private VS1DDouble inX;
    private VS1DDouble inY;

    public void init() {
        setName("Polynomial Curve Fit");
        image = element.jLoadImage(element.jGetSourcePath() + "icon.png");
        initPins(0, 3, 0, 2);
        initPinVisibility(false, true, false, true);
        setSize(60, 54);
        element.jInitPins();
        setPin(OUT_COEFFS, ExternalIF.C_ARRAY1D_DOUBLE, ExternalIF.PIN_OUTPUT);
        setPin(OUT_R2, ExternalIF.C_DOUBLE, ExternalIF.PIN_OUTPUT);
        setPin(OUT_RMSE, ExternalIF.C_DOUBLE, ExternalIF.PIN_OUTPUT);
        setPin(IN_X, ExternalIF.C_ARRAY1D_DOUBLE, ExternalIF.PIN_INPUT);
        setPin(IN_Y, ExternalIF.C_ARRAY1D_DOUBLE, ExternalIF.PIN_INPUT);
        element.jSetPinDescription(OUT_COEFFS, "Polynomial coefficients [c0, c1, ..., cd]");
        element.jSetPinDescription(OUT_R2, "Coefficient of determination (R^2)");
        element.jSetPinDescription(OUT_RMSE, "Root mean square error");
        element.jSetPinDescription(IN_X, "X coordinates");
        element.jSetPinDescription(IN_Y, "Y observations");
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
        inX = (VS1DDouble) element.getPinInputReference(IN_X);
        inY = (VS1DDouble) element.getPinInputReference(IN_Y);
    }

    public void initOutputPins() {
        element.setPinOutputReference(OUT_COEFFS, outCoeffs);
        element.setPinOutputReference(OUT_R2, outR2);
        element.setPinOutputReference(OUT_RMSE, outRmse);
    }

    public void setPropertyEditor() {
        element.jAddPEItem("Degree", degree, 1, 8);
    }

    public void process() {
        if (inX == null || inY == null) {
            return;
        }
        double[] x = inX.getValues();
        double[] y = inY.getValues();
        int deg = Math.max(1, Math.min(8, degree.getValue()));
        if (x == null || y == null || x.length != y.length || x.length <= deg) {
            return;
        }
        CurveFitting.PolynomialFit fit = CurveFitting.fitPolynomial(x, y, deg);
        outCoeffs.setValues(fit.getCoefficients());
        outR2.setValue(fit.getRSquared());
        outRmse.setValue(fit.getRmse());
        element.notifyPin(OUT_COEFFS);
        element.notifyPin(OUT_R2);
        element.notifyPin(OUT_RMSE);
    }
}
