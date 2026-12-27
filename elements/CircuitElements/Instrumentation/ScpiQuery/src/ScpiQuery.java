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

import com.github.mylibrelab.instrument.InstrumentTransport;
import com.github.mylibrelab.instrument.ScpiClient;

import VisualLogic.ExternalIF;
import VisualLogic.variables.VSBoolean;
import VisualLogic.variables.VSInteger;
import VisualLogic.variables.VSString;
import tools.JVSMain;

/**
 * Sends a SCPI query over tcpip:// or serial:// on rising trigger and outputs the response string
 * plus structured error message.
 */
public class ScpiQuery extends JVSMain {
    private static final int OUT_RESPONSE = 0;
    private static final int OUT_ERROR = 1;
    private static final int IN_TRIGGER = 2;
    private static final int IN_URI = 3;
    private static final int IN_COMMAND = 4;

    private Image image;
    private final VSString defaultUri = new VSString("tcpip://127.0.0.1:5025");
    private final VSString defaultCmd = new VSString("*IDN?");
    private final VSInteger timeoutMs = new VSInteger(1000);

    private final VSString outResponse = new VSString("");
    private final VSString outError = new VSString("");

    private VSBoolean inTrigger;
    private VSString inUri;
    private VSString inCommand;
    private boolean lastTrigger;

    public void init() {
        setName("SCPI Query");
        image = element.jLoadImage(element.jGetSourcePath() + "icon.png");
        initPins(0, 2, 0, 3);
        initPinVisibility(false, true, false, true);
        setSize(60, 54);
        element.jInitPins();
        setPin(OUT_RESPONSE, ExternalIF.C_STRING, ExternalIF.PIN_OUTPUT);
        setPin(OUT_ERROR, ExternalIF.C_STRING, ExternalIF.PIN_OUTPUT);
        setPin(IN_TRIGGER, ExternalIF.C_BOOLEAN, ExternalIF.PIN_INPUT);
        setPin(IN_URI, ExternalIF.C_STRING, ExternalIF.PIN_INPUT);
        setPin(IN_COMMAND, ExternalIF.C_STRING, ExternalIF.PIN_INPUT);
        element.jSetPinDescription(OUT_RESPONSE, "Instrument response line");
        element.jSetPinDescription(OUT_ERROR, "Empty on success, error details on failure");
        element.jSetPinDescription(IN_TRIGGER, "Rising-edge trigger");
        element.jSetPinDescription(IN_URI, "Instrument URI (tcpip://host:port or serial://PORT?baud=115200)");
        element.jSetPinDescription(IN_COMMAND, "SCPI command string (e.g. *IDN?)");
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
        inUri = (VSString) element.getPinInputReference(IN_URI);
        inCommand = (VSString) element.getPinInputReference(IN_COMMAND);
    }

    public void initOutputPins() {
        element.setPinOutputReference(OUT_RESPONSE, outResponse);
        element.setPinOutputReference(OUT_ERROR, outError);
    }

    public void setPropertyEditor() {
        element.jAddPEItem("Instrument URI", defaultUri, 0, 0);
        element.jAddPEItem("SCPI Command", defaultCmd, 0, 0);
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
        String uri = (inUri != null && !inUri.getValue().isBlank()) ? inUri.getValue() : defaultUri.getValue();
        String cmd = (inCommand != null && !inCommand.getValue().isBlank()) ? inCommand.getValue() : defaultCmd.getValue();
        try (ScpiClient client = ScpiClient.open(uri, timeoutMs.getValue())) {
            String resp = client.query(cmd);
            outResponse.setValue(resp);
            outError.setValue("");
        } catch (InstrumentTransport.InstrumentException ex) {
            outError.setValue("ERR(" + ex.getErrorCode() + "): " + ex.getMessage());
        } catch (IOException ex) {
            outError.setValue(ex.getMessage());
        }
        element.notifyPin(OUT_RESPONSE);
        element.notifyPin(OUT_ERROR);
    }
}
