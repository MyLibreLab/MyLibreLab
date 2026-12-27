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

import com.github.mylibrelab.storage.TdmsCodec;
import com.github.mylibrelab.variables.VSError;
import com.github.mylibrelab.variables.VSWaveform;

import VisualLogic.ExternalIF;
import VisualLogic.variables.VS1DDouble;
import VisualLogic.variables.VSBoolean;
import VisualLogic.variables.VSString;
import tools.JVSMain;

public class TdmsReader extends JVSMain {
    private static final int OUT_WAVEFORM = 0;
    private static final int OUT_ARRAY = 1;
    private static final int OUT_ERROR = 2;
    private static final int IN_PATH = 3;
    private static final int IN_TRIGGER = 4;

    private Image image;
    private final VSString groupName = new VSString("Measurement");
    private final VSString channelName = new VSString("CH1");
    private final VSWaveform outWaveform = new VSWaveform();
    private final VS1DDouble outArray = new VS1DDouble(0);
    private final VSError outError = new VSError();
    private VSString inPath;
    private VSBoolean inTrigger;

    public void init() {
        setName("NI TDMS Reader");
        image = element.jLoadImage(element.jGetSourcePath() + "icon.png");
        initPins(0, 3, 0, 2);
        initPinVisibility(false, true, false, true);
        setSize(60, 54);
        element.jInitPins();
        setPin(OUT_WAVEFORM, ExternalIF.C_WAVEFORM, ExternalIF.PIN_OUTPUT);
        setPin(OUT_ARRAY, ExternalIF.C_ARRAY1D_DOUBLE, ExternalIF.PIN_OUTPUT);
        setPin(OUT_ERROR, ExternalIF.C_ERROR, ExternalIF.PIN_OUTPUT);
        setPin(IN_PATH, ExternalIF.C_STRING, ExternalIF.PIN_INPUT);
        setPin(IN_TRIGGER, ExternalIF.C_BOOLEAN, ExternalIF.PIN_INPUT);
        element.jSetPinDescription(OUT_WAVEFORM, "Waveform out");
        element.jSetPinDescription(OUT_ARRAY, "Samples 1D array");
        element.jSetPinDescription(OUT_ERROR, "Error out");
        element.jSetPinDescription(IN_PATH, "Input .tdms file path");
        element.jSetPinDescription(IN_TRIGGER, "Read trigger");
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
        inPath = (VSString) element.getPinInputReference(IN_PATH);
        inTrigger = (VSBoolean) element.getPinInputReference(IN_TRIGGER);
    }

    public void initOutputPins() {
        element.setPinOutputReference(OUT_WAVEFORM, outWaveform);
        element.setPinOutputReference(OUT_ARRAY, outArray);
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
        if (inPath == null || inPath.getValue().isBlank()) {
            return;
        }
        try {
            TdmsCodec.Document doc = TdmsCodec.read(Path.of(inPath.getValue()));
            TdmsCodec.Channel ch = doc.findChannel(groupName.getValue(), channelName.getValue());
            if (ch == null && !doc.channels().isEmpty()) {
                ch = doc.channels().get(0);
            }
            if (ch != null) {
                double[] samples = ch.getSamples();
                outWaveform.setWaveform(0.0, 0.001, samples, null);
                outArray.setValues(samples);
                element.notifyPin(OUT_WAVEFORM);
                element.notifyPin(OUT_ARRAY);
            }
            outError.setOk();
        } catch (Exception ex) {
            outError.setError(1, "TdmsReader: " + ex.getMessage());
        }
        element.notifyPin(OUT_ERROR);
    }
}
