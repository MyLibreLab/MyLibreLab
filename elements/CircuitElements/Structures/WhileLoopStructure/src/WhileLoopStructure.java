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

import VisualLogic.ExternalIF;
import VisualLogic.variables.VSBoolean;
import VisualLogic.variables.VSDouble;
import VisualLogic.variables.VSInteger;
import tools.JVSMain;

/**
 * LabVIEW-style While Loop structure with stateful iteration counter, stop terminal, and shift
 * register.
 */
public class WhileLoopStructure extends JVSMain {
    private static final int OUT_ITER = 0;
    private static final int OUT_SHIFT = 1;
    private static final int OUT_RUNNING = 2;
    private static final int IN_STOP = 3;
    private static final int IN_SHIFT_NEXT = 4;
    private static final int IN_RESET = 5;

    private final VSInteger maxIterations = new VSInteger(10000);
    private final VSInteger outIter = new VSInteger(0);
    private final VSDouble outShift = new VSDouble(0.0);
    private final VSBoolean outRunning = new VSBoolean(true);
    private VSBoolean inStop;
    private VSDouble inShiftNext;
    private VSBoolean inReset;
    private int iter;
    private boolean halted;

    public void init() {
        setName("While Loop");
        initPins(0, 3, 0, 3);
        initPinVisibility(false, true, false, true);
        setSize(72, 60);
        element.jInitPins();
        setPin(OUT_ITER, ExternalIF.C_INTEGER, ExternalIF.PIN_OUTPUT);
        setPin(OUT_SHIFT, ExternalIF.C_DOUBLE, ExternalIF.PIN_OUTPUT);
        setPin(OUT_RUNNING, ExternalIF.C_BOOLEAN, ExternalIF.PIN_OUTPUT);
        setPin(IN_STOP, ExternalIF.C_BOOLEAN, ExternalIF.PIN_INPUT);
        setPin(IN_SHIFT_NEXT, ExternalIF.C_DOUBLE, ExternalIF.PIN_INPUT);
        setPin(IN_RESET, ExternalIF.C_BOOLEAN, ExternalIF.PIN_INPUT);
        element.jSetPinDescription(OUT_ITER, "Iteration terminal (i)");
        element.jSetPinDescription(OUT_SHIFT, "Shift register value");
        element.jSetPinDescription(OUT_RUNNING, "True while loop active");
        element.jSetPinDescription(IN_STOP, "Stop if true terminal");
        element.jSetPinDescription(IN_SHIFT_NEXT, "Next shift register value");
        element.jSetPinDescription(IN_RESET, "Reset iteration counter");
    }

    public void paint(Graphics g) {
        g.setColor(new Color(12, 122, 107));
        g.drawRect(2, 2, element.jGetWidth() - 5, element.jGetHeight() - 5);
        g.drawString("WHILE", 14, 24);
        g.drawString("i / stop", 14, 42);
    }

    public void start() {
        iter = 0;
        halted = false;
    }

    public void initInputPins() {
        inStop = (VSBoolean) element.getPinInputReference(IN_STOP);
        inShiftNext = (VSDouble) element.getPinInputReference(IN_SHIFT_NEXT);
        inReset = (VSBoolean) element.getPinInputReference(IN_RESET);
    }

    public void initOutputPins() {
        element.setPinOutputReference(OUT_ITER, outIter);
        element.setPinOutputReference(OUT_SHIFT, outShift);
        element.setPinOutputReference(OUT_RUNNING, outRunning);
    }

    public void setPropertyEditor() {
        element.jAddPEItem("Max Iterations", maxIterations, 1, 1000000);
    }

    public void process() {
        if (inReset != null && inReset.getValue()) {
            iter = 0;
            halted = false;
        }
        if (halted) {
            return;
        }
        if ((inStop != null && inStop.getValue()) || iter >= maxIterations.getValue()) {
            halted = true;
            outRunning.setValue(false);
            element.notifyPin(OUT_RUNNING);
            return;
        }
        if (inShiftNext != null) {
            outShift.setValue(inShiftNext.getValue());
        }
        outIter.setValue(iter++);
        outRunning.setValue(true);
        element.notifyPin(OUT_ITER);
        element.notifyPin(OUT_SHIFT);
        element.notifyPin(OUT_RUNNING);
    }
}
