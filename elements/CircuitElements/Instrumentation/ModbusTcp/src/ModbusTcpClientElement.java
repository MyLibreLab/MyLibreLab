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

import com.github.mylibrelab.instrument.ModbusTcpClient;

import VisualLogic.ExternalIF;
import VisualLogic.variables.VS1DInteger;
import VisualLogic.variables.VSBoolean;
import VisualLogic.variables.VSInteger;
import VisualLogic.variables.VSString;
import tools.JVSMain;

/**
 * Reads holding registers over Modbus-TCP (FC03) on rising trigger.
 */
public class ModbusTcpClientElement extends JVSMain {
    private static final int OUT_REGISTERS = 0;
    private static final int OUT_ERROR = 1;
    private static final int IN_TRIGGER = 2;
    private static final int IN_ADDRESS = 3;

    private Image image;
    private final VSString host = new VSString("127.0.0.1");
    private final VSInteger port = new VSInteger(502);
    private final VSInteger unitId = new VSInteger(1);
    private final VSInteger count = new VSInteger(4);
    private final VSInteger timeoutMs = new VSInteger(1000);

    private final VS1DInteger outRegs = new VS1DInteger(0);
    private final VSString outError = new VSString("");

    private VSBoolean inTrigger;
    private VSInteger inAddress;
    private boolean lastTrigger;

    public void init() {
        setName("Modbus-TCP Read");
        image = element.jLoadImage(element.jGetSourcePath() + "icon.png");
        initPins(0, 2, 0, 2);
        initPinVisibility(false, true, false, true);
        setSize(60, 54);
        element.jInitPins();
        setPin(OUT_REGISTERS, ExternalIF.C_ARRAY1D_INTEGER, ExternalIF.PIN_OUTPUT);
        setPin(OUT_ERROR, ExternalIF.C_STRING, ExternalIF.PIN_OUTPUT);
        setPin(IN_TRIGGER, ExternalIF.C_BOOLEAN, ExternalIF.PIN_INPUT);
        setPin(IN_ADDRESS, ExternalIF.C_INTEGER, ExternalIF.PIN_INPUT);
        element.jSetPinDescription(OUT_REGISTERS, "Holding register values");
        element.jSetPinDescription(OUT_ERROR, "Empty on success, error text on failure");
        element.jSetPinDescription(IN_TRIGGER, "Rising-edge trigger");
        element.jSetPinDescription(IN_ADDRESS, "Start register address");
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
        inAddress = (VSInteger) element.getPinInputReference(IN_ADDRESS);
    }

    public void initOutputPins() {
        element.setPinOutputReference(OUT_REGISTERS, outRegs);
        element.setPinOutputReference(OUT_ERROR, outError);
    }

    public void setPropertyEditor() {
        element.jAddPEItem("Host", host, 0, 0);
        element.jAddPEItem("Port", port, 1, 65535);
        element.jAddPEItem("Unit ID", unitId, 0, 255);
        element.jAddPEItem("Count", count, 1, 125);
        element.jAddPEItem("Timeout (ms)", timeoutMs, 50, 60000);
    }

    public void start() {
        lastTrigger = false;
    }

    public void process() {
        boolean trig = inTrigger != null && inTrigger.getValue();
        if (!trig || lastTrigger) {
            lastTrigger = trig;
            return;
        }
        lastTrigger = true;
        int addr = inAddress != null ? inAddress.getValue() : 0;
        try (ModbusTcpClient client = new ModbusTcpClient(host.getValue(), port.getValue(), timeoutMs.getValue())) {
            int[] regs = client.readHoldingRegisters(unitId.getValue(), addr, count.getValue());
            outRegs.setValues(regs);
            outError.setValue("");
        } catch (IOException ex) {
            outError.setValue(ex.getMessage());
        }
        element.notifyPin(OUT_REGISTERS);
        element.notifyPin(OUT_ERROR);
    }
}
