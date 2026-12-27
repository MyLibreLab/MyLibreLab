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

import com.github.mylibrelab.variables.VSError;

import VisualLogic.ExternalIF;
import VisualLogic.variables.VSBoolean;
import VisualLogic.variables.VSDouble;
import VisualLogic.variables.VSInteger;
import VisualLogic.variables.VSObject;
import tools.JVSMain;

/**
 * LabVIEW-style Case Structure accepting a Boolean, Integer, or VSError selector and routing
 * Case True/No-Error vs. Case False/Error values while propagating VSError cleanly.
 */
public class CaseStructure extends JVSMain {
    private static final int OUT_VALUE = 0;
    private static final int OUT_ERROR = 1;
    private static final int IN_SELECTOR = 2;
    private static final int IN_TRUE_VAL = 3;
    private static final int IN_FALSE_VAL = 4;

    private final VSDouble outValue = new VSDouble(0.0);
    private final VSError outError = new VSError();
    private VSObject inSelector;
    private VSDouble inTrueVal;
    private VSDouble inFalseVal;

    public void init() {
        setName("Case Structure");
        initPins(0, 2, 0, 3);
        initPinVisibility(false, true, false, true);
        setSize(72, 60);
        element.jInitPins();
        setPin(OUT_VALUE, ExternalIF.C_DOUBLE, ExternalIF.PIN_OUTPUT);
        setPin(OUT_ERROR, ExternalIF.C_ERROR, ExternalIF.PIN_OUTPUT);
        setPin(IN_SELECTOR, ExternalIF.C_VARIANT, ExternalIF.PIN_INPUT);
        setPin(IN_TRUE_VAL, ExternalIF.C_DOUBLE, ExternalIF.PIN_INPUT);
        setPin(IN_FALSE_VAL, ExternalIF.C_DOUBLE, ExternalIF.PIN_INPUT);
        element.jSetPinDescription(OUT_VALUE, "Selected case output");
        element.jSetPinDescription(OUT_ERROR, "Propagated VSError");
        element.jSetPinDescription(IN_SELECTOR, "Boolean, Integer (!=0), or VSError selector");
        element.jSetPinDescription(IN_TRUE_VAL, "Value when True / No-Error");
        element.jSetPinDescription(IN_FALSE_VAL, "Value when False / Error");
    }

    public void paint(Graphics g) {
        g.setColor(new Color(184, 110, 24));
        g.drawRect(2, 2, element.jGetWidth() - 5, element.jGetHeight() - 5);
        g.drawString("CASE", 16, 24);
        g.drawString("T / F", 16, 42);
    }

    public void initInputPins() {
        inSelector = (VSObject) element.getPinInputReference(IN_SELECTOR);
        inTrueVal = (VSDouble) element.getPinInputReference(IN_TRUE_VAL);
        inFalseVal = (VSDouble) element.getPinInputReference(IN_FALSE_VAL);
    }

    public void initOutputPins() {
        element.setPinOutputReference(OUT_VALUE, outValue);
        element.setPinOutputReference(OUT_ERROR, outError);
    }

    public void process() {
        boolean selectTrue = true;
        if (inSelector instanceof VSBoolean) {
            selectTrue = ((VSBoolean) inSelector).getValue();
            outError.setOk();
        } else if (inSelector instanceof VSInteger) {
            selectTrue = ((VSInteger) inSelector).getValue() != 0;
            outError.setOk();
        } else if (inSelector instanceof VSError) {
            VSError err = (VSError) inSelector;
            selectTrue = !err.isError();
            if (err.isError()) {
                outError.setError(err.getCode(), err.getSource());
            } else {
                outError.setOk();
            }
        }
        double val = selectTrue
                ? (inTrueVal != null ? inTrueVal.getValue() : 0.0)
                : (inFalseVal != null ? inFalseVal.getValue() : 0.0);
        outValue.setValue(val);
        element.notifyPin(OUT_VALUE);
        element.notifyPin(OUT_ERROR);
    }
}
