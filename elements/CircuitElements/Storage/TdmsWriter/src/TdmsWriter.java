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
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import com.github.mylibrelab.storage.TdmsCodec;
import com.github.mylibrelab.variables.VSError;
import com.github.mylibrelab.variables.VSWaveform;

import VisualLogic.ExternalIF;
import VisualLogic.variables.VS1DDouble;
import VisualLogic.variables.VSBoolean;
import VisualLogic.variables.VSObject;
import VisualLogic.variables.VSString;
import tools.JVSMain;

public class TdmsWriter extends JVSMain {
    private static final int OUT_ERROR = 0;
    private static final int IN_SIGNAL = 1;
    private static final int IN_PATH = 2;
    private static final int IN_TRIGGER = 3;

    private Image image;
    private final VSString groupName = new VSString("Measurement");
    private final VSString channelName = new VSString("CH1");
    private final VSError outError = new VSError();
    private VSObject inSignal;
    private VSString inPath;
    private VSBoolean inTrigger;

    public void init() {
        setName("NI TDMS Writer");
        image = element.jLoadImage(element.jGetSourcePath() + "icon.png");
        initPins(0, 1, 0, 3);
        initPinVisibility(false, true, false, true);
        setSize(60, 54);
        element.jInitPins();
        setPin(OUT_ERROR, ExternalIF.C_ERROR, ExternalIF.PIN_OUTPUT);
        setPin(IN_SIGNAL, ExternalIF.C_VARIANT, ExternalIF.PIN_INPUT);
        setPin(IN_PATH, ExternalIF.C_STRING, ExternalIF.PIN_INPUT);
        setPin(IN_TRIGGER, ExternalIF.C_BOOLEAN, ExternalIF.PIN_INPUT);
        element.jSetPinDescription(OUT_ERROR, "Error out");
        element.jSetPinDescription(IN_SIGNAL, "VSWaveform or 1D double array");
        element.jSetPinDescription(IN_PATH, "Output .tdms file path");
        element.jSetPinDescription(IN_TRIGGER, "Write trigger (true)");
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
        inSignal = (VSObject) element.getPinInputReference(IN_SIGNAL);
        inPath = (VSString) element.getPinInputReference(IN_PATH);
        inTrigger = (VSBoolean) element.getPinInputReference(IN_TRIGGER);
    }

    public void initOutputPins() {
        element.setPinOutputReference(OUT_ERROR, outError);
    }

    public void setPropertyEditor() {
        element.jAddPEItem("Group Name", groupName, 0, 0);
        element.jAddPEItem("Channel Name", channelName, 0, 0);
    }

    public void process() {
        if (inTrigger != null && !inTrigger.getValue()) {
            return;
        }
        if (inSignal == null || inPath == null || inPath.getValue().isBlank()) {
            return;
        }
        double[] samples;
        if (inSignal instanceof VSWaveform) {
            samples = ((VSWaveform) inSignal).getSamples();
        } else if (inSignal instanceof VS1DDouble) {
            samples = ((VS1DDouble) inSignal).getValues();
        } else {
            return;
        }
        try {
            TdmsCodec.Channel ch = new TdmsCodec.Channel(
                    groupName.getValue(), channelName.getValue(), Map.of(), samples);
            TdmsCodec.write(new TdmsCodec.Document(Map.of("generator", "MyLibreLab"), List.of(ch)),
                    Path.of(inPath.getValue()));
            outError.setOk();
        } catch (Exception ex) {
            outError.setError(1, "TdmsWriter: " + ex.getMessage());
        }
        element.notifyPin(OUT_ERROR);
    }
}
