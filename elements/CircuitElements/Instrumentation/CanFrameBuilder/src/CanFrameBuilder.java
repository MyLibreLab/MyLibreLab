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

import com.github.mylibrelab.instrument.IndustrialProtocols;

import VisualLogic.ExternalIF;
import VisualLogic.variables.VS1DByte;
import VisualLogic.variables.VSBoolean;
import VisualLogic.variables.VSInteger;
import VisualLogic.variables.VSString;
import tools.JVSMain;

public class CanFrameBuilder extends JVSMain {
    private static final int OUT_SOCKETCAN = 0;
    private static final int OUT_SLCAN = 1;
    private static final int IN_CAN_ID = 2;
    private static final int IN_DATA = 3;
    private static final int IN_EXTENDED = 4;

    private Image image;
    private final VS1DByte outSocketCan = new VS1DByte(16);
    private final VSString outSlcan = new VSString("");
    private VSInteger inCanId;
    private VS1DByte inData;
    private VSBoolean inExtended;

    public void init() {
        setName("CAN Frame Codec");
        image = element.jLoadImage(element.jGetSourcePath() + "icon.png");
        initPins(0, 2, 0, 3);
        initPinVisibility(false, true, false, true);
        setSize(60, 54);
        element.jInitPins();
        setPin(OUT_SOCKETCAN, ExternalIF.C_ARRAY1D_BYTE, ExternalIF.PIN_OUTPUT);
        setPin(OUT_SLCAN, ExternalIF.C_STRING, ExternalIF.PIN_OUTPUT);
        setPin(IN_CAN_ID, ExternalIF.C_INTEGER, ExternalIF.PIN_INPUT);
        setPin(IN_DATA, ExternalIF.C_ARRAY1D_BYTE, ExternalIF.PIN_INPUT);
        setPin(IN_EXTENDED, ExternalIF.C_BOOLEAN, ExternalIF.PIN_INPUT);
        element.jSetPinDescription(OUT_SOCKETCAN, "16-byte SocketCAN frame");
        element.jSetPinDescription(OUT_SLCAN, "SLCAN ASCII frame");
        element.jSetPinDescription(IN_CAN_ID, "CAN Arbitration ID");
        element.jSetPinDescription(IN_DATA, "Payload bytes (0..8)");
        element.jSetPinDescription(IN_EXTENDED, "Extended 29-bit ID");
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
        inCanId = (VSInteger) element.getPinInputReference(IN_CAN_ID);
        inData = (VS1DByte) element.getPinInputReference(IN_DATA);
        inExtended = (VSBoolean) element.getPinInputReference(IN_EXTENDED);
    }

    public void initOutputPins() {
        element.setPinOutputReference(OUT_SOCKETCAN, outSocketCan);
        element.setPinOutputReference(OUT_SLCAN, outSlcan);
    }

    public void process() {
        int id = inCanId != null ? inCanId.getValue() : 0x100;
        boolean ext = inExtended != null && inExtended.getValue();
        byte[] raw = inData != null && inData.getValues() != null ? inData.getValues() : new byte[0];
        if (raw.length > 8) {
            byte[] trimmed = new byte[8];
            System.arraycopy(raw, 0, trimmed, 0, 8);
            raw = trimmed;
        }
        IndustrialProtocols.CanFrame frame = new IndustrialProtocols.CanFrame(id, ext, raw);
        outSocketCan.setValues(frame.encodeSocketCan());
        outSlcan.setValue(frame.toSlcan());
        element.notifyPin(OUT_SOCKETCAN);
        element.notifyPin(OUT_SLCAN);
    }
}
