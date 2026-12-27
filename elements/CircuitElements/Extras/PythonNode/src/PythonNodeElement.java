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
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

import com.github.mylibrelab.python.PythonBridge;

import VisualLogic.ExternalIF;
import VisualLogic.variables.VSBoolean;
import VisualLogic.variables.VSDouble;
import VisualLogic.variables.VSString;
import tools.JVSMain;

/**
 * Evaluates a Python 3 expression over numeric inputs using a persistent warm Python worker.
 */
public class PythonNodeElement extends JVSMain {
    private static final int OUT_DOUBLE = 0;
    private static final int OUT_STRING = 1;
    private static final int OUT_ERROR = 2;
    private static final int IN_TRIGGER = 3;
    private static final int IN_X = 4;
    private static final int IN_Y = 5;

    private Image image;
    private final VSString expression = new VSString("math.hypot(x, y)");
    private final VSString pythonExe = new VSString("");
    private final VSDouble outDouble = new VSDouble(0.0);
    private final VSString outString = new VSString("");
    private final VSString outError = new VSString("");

    private VSBoolean inTrigger;
    private VSDouble inX;
    private VSDouble inY;
    private PythonBridge bridge;
    private boolean lastTrigger;

    public void init() {
        setName("Python Node");
        image = element.jLoadImage(element.jGetSourcePath() + "icon.png");
        initPins(0, 3, 0, 3);
        initPinVisibility(false, true, false, true);
        setSize(60, 56);
        element.jInitPins();
        setPin(OUT_DOUBLE, ExternalIF.C_DOUBLE, ExternalIF.PIN_OUTPUT);
        setPin(OUT_STRING, ExternalIF.C_STRING, ExternalIF.PIN_OUTPUT);
        setPin(OUT_ERROR, ExternalIF.C_STRING, ExternalIF.PIN_OUTPUT);
        setPin(IN_TRIGGER, ExternalIF.C_BOOLEAN, ExternalIF.PIN_INPUT);
        setPin(IN_X, ExternalIF.C_DOUBLE, ExternalIF.PIN_INPUT);
        setPin(IN_Y, ExternalIF.C_DOUBLE, ExternalIF.PIN_INPUT);
        element.jSetPinDescription(OUT_DOUBLE, "Numeric result");
        element.jSetPinDescription(OUT_STRING, "String result");
        element.jSetPinDescription(OUT_ERROR, "Error message (empty on success)");
        element.jSetPinDescription(IN_TRIGGER, "Rising-edge evaluation trigger");
        element.jSetPinDescription(IN_X, "Input variable x");
        element.jSetPinDescription(IN_Y, "Input variable y");
    }

    public void onDispose() {
        if (bridge != null) {
            bridge.close();
            bridge = null;
        }
        if (image != null) {
            image.flush();
            image = null;
        }
    }

    public void paint(Graphics g) {
        drawImageCentred(g, image);
    }

    public void initInputPins() {
        inTrigger = (VSBoolean) element.getPinInputReference(IN_TRIGGER);
        inX = (VSDouble) element.getPinInputReference(IN_X);
        inY = (VSDouble) element.getPinInputReference(IN_Y);
    }

    public void initOutputPins() {
        element.setPinOutputReference(OUT_DOUBLE, outDouble);
        element.setPinOutputReference(OUT_STRING, outString);
        element.setPinOutputReference(OUT_ERROR, outError);
    }

    public void setPropertyEditor() {
        element.jAddPEItem("Expression", expression, 0, 0);
        element.jAddPEItem("Python Executable (blank=auto)", pythonExe, 0, 0);
    }

    public void start() {
        lastTrigger = false;
    }

    public void stop() {
        if (bridge != null) {
            bridge.close();
            bridge = null;
        }
    }

    public void process() {
        boolean trig = inTrigger != null && inTrigger.getValue();
        if (!trig || lastTrigger) {
            lastTrigger = trig;
            return;
        }
        lastTrigger = true;
        try {
            if (bridge == null) {
                String exe = pythonExe.getValue();
                bridge = (exe == null || exe.isBlank()) ? new PythonBridge() : new PythonBridge(exe);
            }
            Map<String, Object> inputs = new LinkedHashMap<>();
            inputs.put("x", inX != null ? inX.getValue() : 0.0);
            inputs.put("y", inY != null ? inY.getValue() : 0.0);
            PythonBridge.PythonResult res = bridge.evalExpression(expression.getValue(), inputs);
            if (res.ok()) {
                outDouble.setValue(res.asDouble(0.0));
                outString.setValue(res.value() == null ? "" : res.value().toString());
                outError.setValue("");
            } else {
                outError.setValue(res.error());
            }
        } catch (IOException ex) {
            outError.setValue(ex.getMessage());
        }
        element.notifyPin(OUT_DOUBLE);
        element.notifyPin(OUT_STRING);
        element.notifyPin(OUT_ERROR);
    }
}
