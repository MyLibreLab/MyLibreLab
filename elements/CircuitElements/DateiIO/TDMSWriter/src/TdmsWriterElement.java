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
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import com.github.mylibrelab.storage.TdmsCodec;

import VisualLogic.ExternalIF;
import VisualLogic.variables.VS1DDouble;
import VisualLogic.variables.VSBoolean;
import VisualLogic.variables.VSString;
import tools.JVSMain;

/**
 * Appends 1D double channel segments into an NI TDMS v2.0 file compatible with LabVIEW/DIAdem/npTDMS.
 */
public class TdmsWriterElement extends JVSMain {
    private static final int OUT_ERROR = 0;
    private static final int IN_TRIGGER = 1;
    private static final int IN_PATH = 2;
    private static final int IN_DATA = 3;

    private Image image;
    private final VSString groupName = new VSString("DAQ");
    private final VSString channelName = new VSString("Channel0");
    private final VSString unitName = new VSString("V");
    private final VSString outError = new VSString("");

    private VSBoolean inTrigger;
    private VSString inPath;
    private VS1DDouble inData;
    private boolean lastTrigger;

    public void init() {
        setName("TDMS v2.0 Writer");
        image = element.jLoadImage(element.jGetSourcePath() + "icon.png");
        initPins(0, 1, 0, 3);
        initPinVisibility(false, true, false, true);
        setSize(60, 54);
        element.jInitPins();
        setPin(OUT_ERROR, ExternalIF.C_STRING, ExternalIF.PIN_OUTPUT);
        setPin(IN_TRIGGER, ExternalIF.C_BOOLEAN, ExternalIF.PIN_INPUT);
        setPin(IN_PATH, ExternalIF.C_STRING, ExternalIF.PIN_INPUT);
        setPin(IN_DATA, ExternalIF.C_ARRAY1D_DOUBLE, ExternalIF.PIN_INPUT);
        element.jSetPinDescription(OUT_ERROR, "Empty on success, error message on failure");
        element.jSetPinDescription(IN_TRIGGER, "Rising-edge write trigger");
        element.jSetPinDescription(IN_PATH, "Destination .tdms file path");
        element.jSetPinDescription(IN_DATA, "1D double channel samples");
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
        inTrigger = (VSBoolean) element.getPinInputReference(IN_TRIGGER);
        inPath = (VSString) element.getPinInputReference(IN_PATH);
        inData = (VS1DDouble) element.getPinInputReference(IN_DATA);
    }

    public void initOutputPins() {
        element.setPinOutputReference(OUT_ERROR, outError);
    }

    public void setPropertyEditor() {
        element.jAddPEItem("Group", groupName, 0, 0);
        element.jAddPEItem("Channel", channelName, 0, 0);
        element.jAddPEItem("Unit", unitName, 0, 0);
    }

    public void start() {
        lastTrigger = false;
    }

    public void process() {
        boolean trig = inTrigger != null && inTrigger.getValue();
        if (!trig || lastTrigger || inPath == null || inPath.getValue().isBlank() || inData == null) {
            lastTrigger = trig;
            return;
        }
        lastTrigger = true;
        try {
            Map<String, Object> chProps = new LinkedHashMap<>();
            chProps.put("unit_string", unitName.getValue());
            TdmsCodec.Channel ch = new TdmsCodec.Channel(
                    groupName.getValue(), channelName.getValue(), chProps, inData.getValues());
            TdmsCodec.Document seg = new TdmsCodec.Document(
                    Collections.singletonMap("author", "MyLibreLab"),
                    Collections.singletonList(ch));
            TdmsCodec.appendSegment(seg, Path.of(inPath.getValue()));
            outError.setValue("");
        } catch (IOException ex) {
            outError.setValue(ex.getMessage());
        }
        element.notifyPin(OUT_ERROR);
    }
}
