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
import VisualLogic.variables.VSString;
import tools.JVSMain;

public class OpcUaHelloBuilder extends JVSMain {
    private static final int OUT_HELLO_BYTES = 0;
    private static final int OUT_NODE_ID = 1;
    private static final int IN_ENDPOINT = 2;
    private static final int IN_NODE_SPEC = 3;

    private Image image;
    private final VS1DByte outHello = new VS1DByte(0);
    private final VSString outNodeId = new VSString("");
    private VSString inEndpoint;
    private VSString inNodeSpec;

    public void init() {
        setName("OPC-UA Builder");
        image = element.jLoadImage(element.jGetSourcePath() + "icon.png");
        initPins(0, 2, 0, 2);
        initPinVisibility(false, true, false, true);
        setSize(60, 54);
        element.jInitPins();
        setPin(OUT_HELLO_BYTES, ExternalIF.C_ARRAY1D_BYTE, ExternalIF.PIN_OUTPUT);
        setPin(OUT_NODE_ID, ExternalIF.C_STRING, ExternalIF.PIN_OUTPUT);
        setPin(IN_ENDPOINT, ExternalIF.C_STRING, ExternalIF.PIN_INPUT);
        setPin(IN_NODE_SPEC, ExternalIF.C_STRING, ExternalIF.PIN_INPUT);
        element.jSetPinDescription(OUT_HELLO_BYTES, "OPC-UA Binary HEL packet");
        element.jSetPinDescription(OUT_NODE_ID, "Canonical OPC-UA NodeId");
        element.jSetPinDescription(IN_ENDPOINT, "OPC-UA Endpoint URL");
        element.jSetPinDescription(IN_NODE_SPEC, "NodeId (e.g. ns=2;s=Temp)");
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
        inEndpoint = (VSString) element.getPinInputReference(IN_ENDPOINT);
        inNodeSpec = (VSString) element.getPinInputReference(IN_NODE_SPEC);
    }

    public void initOutputPins() {
        element.setPinOutputReference(OUT_HELLO_BYTES, outHello);
        element.setPinOutputReference(OUT_NODE_ID, outNodeId);
    }

    public void process() {
        String endpoint = inEndpoint != null && !inEndpoint.getValue().isBlank()
                ? inEndpoint.getValue()
                : "opc.tcp://127.0.0.1:4840";
        outHello.setValues(IndustrialProtocols.buildOpcUaHello(endpoint));
        if (inNodeSpec != null && !inNodeSpec.getValue().isBlank()) {
            outNodeId.setValue(IndustrialProtocols.OpcUaNodeId.parse(inNodeSpec.getValue()).format());
        }
        element.notifyPin(OUT_HELLO_BYTES);
        element.notifyPin(OUT_NODE_ID);
    }
}
