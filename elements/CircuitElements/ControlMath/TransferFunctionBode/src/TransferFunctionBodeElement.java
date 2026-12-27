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

import com.github.mylibrelab.math.ControlSystems;

import VisualLogic.ExternalIF;
import VisualLogic.variables.VS1DDouble;
import tools.JVSMain;

/**
 * Evaluates Bode magnitude (dB) and phase (deg) of a continuous transfer function G(s) = N(s)/D(s).
 */
public class TransferFunctionBodeElement extends JVSMain {
    private static final int OUT_MAG_DB = 0;
    private static final int OUT_PHASE_DEG = 1;
    private static final int IN_NUM = 2;
    private static final int IN_DEN = 3;
    private static final int IN_FREQS = 4;

    private Image image;
    private VS1DDouble inNum;
    private VS1DDouble inDen;
    private VS1DDouble inFreqs;
    private final VS1DDouble outMagDb = new VS1DDouble(1);
    private final VS1DDouble outPhaseDeg = new VS1DDouble(1);

    public void init() {
        setName("Transfer Function Bode");
        image = element.jLoadImage(element.jGetSourcePath() + "icon.png");
        initPins(0, 2, 0, 3);
        initPinVisibility(false, true, false, true);
        setSize(60, 56);
        element.jInitPins();
        setPin(OUT_MAG_DB, ExternalIF.C_ARRAY1D_DOUBLE, ExternalIF.PIN_OUTPUT);
        setPin(OUT_PHASE_DEG, ExternalIF.C_ARRAY1D_DOUBLE, ExternalIF.PIN_OUTPUT);
        setPin(IN_NUM, ExternalIF.C_ARRAY1D_DOUBLE, ExternalIF.PIN_INPUT);
        setPin(IN_DEN, ExternalIF.C_ARRAY1D_DOUBLE, ExternalIF.PIN_INPUT);
        setPin(IN_FREQS, ExternalIF.C_ARRAY1D_DOUBLE, ExternalIF.PIN_INPUT);
        element.jSetPinDescription(OUT_MAG_DB, "Magnitude [dB]");
        element.jSetPinDescription(OUT_PHASE_DEG, "Phase [deg]");
        element.jSetPinDescription(IN_NUM, "Numerator polynomial (descending s)");
        element.jSetPinDescription(IN_DEN, "Denominator polynomial (descending s)");
        element.jSetPinDescription(IN_FREQS, "Frequencies [Hz]");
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
        inNum = (VS1DDouble) element.getPinInputReference(IN_NUM);
        inDen = (VS1DDouble) element.getPinInputReference(IN_DEN);
        inFreqs = (VS1DDouble) element.getPinInputReference(IN_FREQS);
    }

    public void initOutputPins() {
        element.setPinOutputReference(OUT_MAG_DB, outMagDb);
        element.setPinOutputReference(OUT_PHASE_DEG, outPhaseDeg);
    }

    public void process() {
        if (inNum == null || inDen == null || inFreqs == null) {
            return;
        }
        double[] num = inNum.getValues();
        double[] den = inDen.getValues();
        double[] freqs = inFreqs.getValues();
        if (den.length == 0 || den[0] == 0.0 || freqs.length == 0) {
            return;
        }
        ControlSystems.TransferFunction tf = new ControlSystems.TransferFunction(num, den);
        ControlSystems.BodeResult bode = tf.bode(freqs);
        outMagDb.setValues(bode.magnitudeDb());
        outPhaseDeg.setValues(bode.phaseDeg());
        element.notifyPin(OUT_MAG_DB);
        element.notifyPin(OUT_PHASE_DEG);
    }
}
