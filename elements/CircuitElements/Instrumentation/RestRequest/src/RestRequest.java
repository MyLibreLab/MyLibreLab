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
import java.util.Collections;

import com.github.mylibrelab.instrument.RestClient;

import VisualLogic.ExternalIF;
import VisualLogic.variables.VSBoolean;
import VisualLogic.variables.VSInteger;
import VisualLogic.variables.VSString;
import tools.JVSMain;

/**
 * Full HTTP/REST client element supporting GET, POST, PUT, and DELETE requests.
 */
public class RestRequest extends JVSMain {
    private static final int OUT_BODY = 0;
    private static final int OUT_STATUS = 1;
    private static final int IN_TRIGGER = 2;
    private static final int IN_URL = 3;
    private static final int IN_BODY = 4;

    private Image image;
    private final VSString method = new VSString("GET");
    private final VSString contentType = new VSString("application/json");
    private final VSInteger timeoutMs = new VSInteger(5000);
    private final RestClient client = new RestClient();

    private final VSString outBody = new VSString("");
    private final VSInteger outStatus = new VSInteger(0);

    private VSBoolean inTrigger;
    private VSString inUrl;
    private VSString inBody;
    private boolean lastTrigger;

    public void init() {
        setName("HTTP / REST Request");
        image = element.jLoadImage(element.jGetSourcePath() + "icon.png");
        initPins(0, 2, 0, 3);
        initPinVisibility(false, true, false, true);
        setSize(60, 54);
        element.jInitPins();
        setPin(OUT_BODY, ExternalIF.C_STRING, ExternalIF.PIN_OUTPUT);
        setPin(OUT_STATUS, ExternalIF.C_INTEGER, ExternalIF.PIN_OUTPUT);
        setPin(IN_TRIGGER, ExternalIF.C_BOOLEAN, ExternalIF.PIN_INPUT);
        setPin(IN_URL, ExternalIF.C_STRING, ExternalIF.PIN_INPUT);
        setPin(IN_BODY, ExternalIF.C_STRING, ExternalIF.PIN_INPUT);
        element.jSetPinDescription(OUT_BODY, "HTTP response body");
        element.jSetPinDescription(OUT_STATUS, "HTTP status code (-1 on network error)");
        element.jSetPinDescription(IN_TRIGGER, "Rising-edge trigger");
        element.jSetPinDescription(IN_URL, "Request URL");
        element.jSetPinDescription(IN_BODY, "Optional request payload for POST/PUT");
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
        inUrl = (VSString) element.getPinInputReference(IN_URL);
        inBody = (VSString) element.getPinInputReference(IN_BODY);
    }

    public void initOutputPins() {
        element.setPinOutputReference(OUT_BODY, outBody);
        element.setPinOutputReference(OUT_STATUS, outStatus);
    }

    public void setPropertyEditor() {
        element.jAddPEItem("HTTP Method", method, 0, 0);
        element.jAddPEItem("Content-Type", contentType, 0, 0);
        element.jAddPEItem("Timeout (ms)", timeoutMs, 50, 60000);
    }

    public void start() {
        lastTrigger = false;
    }

    public void process() {
        boolean trig = inTrigger != null && inTrigger.getValue();
        if (!trig || lastTrigger || inUrl == null || inUrl.getValue().isBlank()) {
            lastTrigger = trig;
            return;
        }
        lastTrigger = true;
        String payload = inBody != null ? inBody.getValue() : null;
        try {
            RestClient.Response resp = client.request(
                    method.getValue(), inUrl.getValue(), payload,
                    contentType.getValue(), Collections.emptyMap(), timeoutMs.getValue());
            outStatus.setValue(resp.statusCode());
            outBody.setValue(resp.body());
        } catch (IOException | InterruptedException ex) {
            if (ex instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            outStatus.setValue(-1);
            outBody.setValue(ex.getMessage());
        }
        element.notifyPin(OUT_STATUS);
        element.notifyPin(OUT_BODY);
    }
}
