/*
 * Copyright (C) 2026 MyLibreLab
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Image;

import VisualLogic.ExternalIF;
import VisualLogic.variables.VS1DDouble;
import VisualLogic.variables.VSBoolean;
import VisualLogic.variables.VSDouble;
import VisualLogic.variables.VSInteger;
import tools.JVSMain;

/**
 * LabVIEW-style For Loop structure with iteration count N, shift-register accumulator, and
 * auto-indexed output array.
 */
public class ForLoopStructure extends JVSMain {
    private static final int OUT_INDEX = 0;
    private static final int OUT_SHIFT = 1;
    private static final int OUT_ARRAY = 2;
    private static final int OUT_DONE = 3;
    private static final int IN_COUNT = 4;
    private static final int IN_INIT = 5;
    private static final int IN_STEP = 6;
    private static final int IN_TRIGGER = 7;

    private Image image;
    private final VSInteger defaultCount = new VSInteger(10);
    private final VSInteger outIndex = new VSInteger(0);
    private final VSDouble outShift = new VSDouble(0.0);
    private final VS1DDouble outArray = new VS1DDouble(0);
    private final VSBoolean outDone = new VSBoolean(false);
    private VSInteger inCount;
    private VSDouble inInit;
    private VSDouble inStep;
    private VSBoolean inTrigger;

    public void init() {
        setName("For Loop");
        image = element.jLoadImage(element.jGetSourcePath() + "icon.png");
        initPins(0, 4, 0, 4);
        initPinVisibility(false, true, false, true);
        setSize(72, 64);
        element.jInitPins();
        setPin(OUT_INDEX, ExternalIF.C_INTEGER, ExternalIF.PIN_OUTPUT);
        setPin(OUT_SHIFT, ExternalIF.C_DOUBLE, ExternalIF.PIN_OUTPUT);
        setPin(OUT_ARRAY, ExternalIF.C_ARRAY1D_DOUBLE, ExternalIF.PIN_OUTPUT);
        setPin(OUT_DONE, ExternalIF.C_BOOLEAN, ExternalIF.PIN_OUTPUT);
        setPin(IN_COUNT, ExternalIF.C_INTEGER, ExternalIF.PIN_INPUT);
        setPin(IN_INIT, ExternalIF.C_DOUBLE, ExternalIF.PIN_INPUT);
        setPin(IN_STEP, ExternalIF.C_DOUBLE, ExternalIF.PIN_INPUT);
        setPin(IN_TRIGGER, ExternalIF.C_BOOLEAN, ExternalIF.PIN_INPUT);
        element.jSetPinDescription(OUT_INDEX, "Last iteration index (i)");
        element.jSetPinDescription(OUT_SHIFT, "Shift register output");
        element.jSetPinDescription(OUT_ARRAY, "Auto-indexed 1D array");
        element.jSetPinDescription(OUT_DONE, "Loop finished flag");
        element.jSetPinDescription(IN_COUNT, "Iteration count (N)");
        element.jSetPinDescription(IN_INIT, "Shift register initial value");
        element.jSetPinDescription(IN_STEP, "Per-iteration increment");
        element.jSetPinDescription(IN_TRIGGER, "Execute trigger");
    }

    public void onDispose() {
        if (image != null) {
            image.flush();
            image = null;
        }
    }

    public void paint(Graphics g) {
        g.setColor(new Color(18, 58, 99));
        g.drawRect(2, 2, element.jGetWidth() - 5, element.jGetHeight() - 5);
        g.drawString("FOR N", 14, 24);
        g.drawString("i -> []", 14, 42);
    }

    public void initInputPins() {
        inCount = (VSInteger) element.getPinInputReference(IN_COUNT);
        inInit = (VSDouble) element.getPinInputReference(IN_INIT);
        inStep = (VSDouble) element.getPinInputReference(IN_STEP);
        inTrigger = (VSBoolean) element.getPinInputReference(IN_TRIGGER);
    }

    public void initOutputPins() {
        element.setPinOutputReference(OUT_INDEX, outIndex);
        element.setPinOutputReference(OUT_SHIFT, outShift);
        element.setPinOutputReference(OUT_ARRAY, outArray);
        element.setPinOutputReference(OUT_DONE, outDone);
    }

    public void setPropertyEditor() {
        element.jAddPEItem("Default N", defaultCount, 0, 100000);
    }

    public void process() {
        if (inTrigger != null && !inTrigger.getValue()) {
            return;
        }
        int n = Math.max(0, Math.min(100000, inCount != null ? inCount.getValue() : defaultCount.getValue()));
        double acc = inInit != null ? inInit.getValue() : 0.0;
        double step = inStep != null ? inStep.getValue() : 1.0;
        double[] indexed = new double[n];
        for (int i = 0; i < n; i++) {
            indexed[i] = acc;
            acc += step;
        }
        outIndex.setValue(Math.max(0, n - 1));
        outShift.setValue(acc);
        outArray.setValues(indexed);
        outDone.setValue(true);
        element.notifyPin(OUT_INDEX);
        element.notifyPin(OUT_SHIFT);
        element.notifyPin(OUT_ARRAY);
        element.notifyPin(OUT_DONE);
    }
}
