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
import VisualLogic.variables.VSDouble;
import tools.JVSMain;

/**
 * Computes Ziegler-Nichols PID gains (Kp, Ki, Kd) from ultimate gain Ku and ultimate period Tu.
 */
public class PidAutoTunerElement extends JVSMain {
    private static final int OUT_KP = 0;
    private static final int OUT_KI = 1;
    private static final int OUT_KD = 2;
    private static final int IN_KU = 3;
    private static final int IN_TU = 4;

    private Image image;
    private VSDouble inKu;
    private VSDouble inTu;
    private final VSDouble outKp = new VSDouble(0.0);
    private final VSDouble outKi = new VSDouble(0.0);
    private final VSDouble outKd = new VSDouble(0.0);

    public void init() {
        setName("PID Auto-Tuner");
        image = element.jLoadImage(element.jGetSourcePath() + "icon.png");
        initPins(0, 3, 0, 2);
        initPinVisibility(false, true, false, true);
        setSize(58, 54);
        element.jInitPins();
        setPin(OUT_KP, ExternalIF.C_DOUBLE, ExternalIF.PIN_OUTPUT);
        setPin(OUT_KI, ExternalIF.C_DOUBLE, ExternalIF.PIN_OUTPUT);
        setPin(OUT_KD, ExternalIF.C_DOUBLE, ExternalIF.PIN_OUTPUT);
        setPin(IN_KU, ExternalIF.C_DOUBLE, ExternalIF.PIN_INPUT);
        setPin(IN_TU, ExternalIF.C_DOUBLE, ExternalIF.PIN_INPUT);
        element.jSetPinDescription(OUT_KP, "Proportional gain Kp");
        element.jSetPinDescription(OUT_KI, "Integral gain Ki");
        element.jSetPinDescription(OUT_KD, "Derivative gain Kd");
        element.jSetPinDescription(IN_KU, "Ultimate gain Ku");
        element.jSetPinDescription(IN_TU, "Ultimate oscillation period Tu [s]");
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
        inKu = (VSDouble) element.getPinInputReference(IN_KU);
        inTu = (VSDouble) element.getPinInputReference(IN_TU);
    }

    public void initOutputPins() {
        element.setPinOutputReference(OUT_KP, outKp);
        element.setPinOutputReference(OUT_KI, outKi);
        element.setPinOutputReference(OUT_KD, outKd);
    }

    public void process() {
        if (inKu == null || inTu == null || inTu.getValue() <= 0.0) {
            return;
        }
        ControlSystems.PidGains gains = ControlSystems.tuneZieglerNicholsUltimate(inKu.getValue(), inTu.getValue());
        outKp.setValue(gains.kp());
        outKi.setValue(gains.ki());
        outKd.setValue(gains.kd());
        element.notifyPin(OUT_KP);
        element.notifyPin(OUT_KI);
        element.notifyPin(OUT_KD);
    }
}
