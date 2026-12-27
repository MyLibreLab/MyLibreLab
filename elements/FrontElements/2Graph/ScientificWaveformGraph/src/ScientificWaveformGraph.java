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

import VisualLogic.ExternalIF;
import VisualLogic.variables.VSBoolean;
import VisualLogic.variables.VSObject;
import tools.JVSMain;

public class ScientificWaveformGraph extends JVSMain {
    private static final int IN_CH1 = 0;
    private static final int IN_CH2 = 1;
    private static final int IN_LOGY = 2;

    private ExternalIF panelElement;
    private Image image;
    private VSObject inCh1;
    private VSObject inCh2;
    private VSBoolean inLogY;

    public void init() {
        setName("Scientific Waveform Graph");
        image = element.jLoadImage(element.jGetSourcePath() + "icon.png");
        initPins(0, 0, 0, 3);
        initPinVisibility(false, false, false, true);
        setSize(60, 48);
        element.jInitPins();
        setPin(IN_CH1, ExternalIF.C_VARIANT, ExternalIF.PIN_INPUT);
        setPin(IN_CH2, ExternalIF.C_VARIANT, ExternalIF.PIN_INPUT);
        setPin(IN_LOGY, ExternalIF.C_BOOLEAN, ExternalIF.PIN_INPUT);
        element.jSetPinDescription(IN_CH1, "Channel 1 (VSWaveform or 1D double array)");
        element.jSetPinDescription(IN_CH2, "Channel 2 (optional VSWaveform or 1D double array)");
        element.jSetPinDescription(IN_LOGY, "Enable Log-Y axis");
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
        inCh1 = (VSObject) element.getPinInputReference(IN_CH1);
        inCh2 = (VSObject) element.getPinInputReference(IN_CH2);
        inLogY = (VSBoolean) element.getPinInputReference(IN_LOGY);
    }

    public void initOutputPins() {
    }

    public void start() {
        panelElement = element.getPanelElement();
    }

    public void process() {
        if (panelElement == null) {
            panelElement = element.getPanelElement();
        }
        if (panelElement == null) {
            return;
        }
        if (inLogY != null) {
            panelElement.jProcessPanel(2, inLogY.getValue() ? 1.0 : 0.0, inLogY);
        }
        if (inCh1 != null) {
            panelElement.jProcessPanel(0, 0.0, inCh1);
        }
        if (inCh2 != null) {
            panelElement.jProcessPanel(1, 0.0, inCh2);
        }
    }
}
