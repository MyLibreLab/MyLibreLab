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

import com.github.mylibrelab.instrument.MqttLightClient;

import VisualLogic.ExternalIF;
import VisualLogic.variables.VSBoolean;
import VisualLogic.variables.VSInteger;
import VisualLogic.variables.VSString;
import tools.JVSMain;

/**
 * Publishes string payloads to an MQTT v3.1.1 broker on rising trigger.
 */
public class MqttPublishElement extends JVSMain {
    private static final int OUT_ERROR = 0;
    private static final int IN_TRIGGER = 1;
    private static final int IN_TOPIC = 2;
    private static final int IN_PAYLOAD = 3;

    private Image image;
    private final VSString host = new VSString("127.0.0.1");
    private final VSInteger port = new VSInteger(1883);
    private final VSString clientId = new VSString("mylibrelab-pub");
    private final VSInteger timeoutMs = new VSInteger(2000);
    private final VSString outError = new VSString("");

    private VSBoolean inTrigger;
    private VSString inTopic;
    private VSString inPayload;
    private boolean lastTrigger;

    public void init() {
        setName("MQTT Publish");
        image = element.jLoadImage(element.jGetSourcePath() + "icon.png");
        initPins(0, 1, 0, 3);
        initPinVisibility(false, true, false, true);
        setSize(60, 54);
        element.jInitPins();
        setPin(OUT_ERROR, ExternalIF.C_STRING, ExternalIF.PIN_OUTPUT);
        setPin(IN_TRIGGER, ExternalIF.C_BOOLEAN, ExternalIF.PIN_INPUT);
        setPin(IN_TOPIC, ExternalIF.C_STRING, ExternalIF.PIN_INPUT);
        setPin(IN_PAYLOAD, ExternalIF.C_STRING, ExternalIF.PIN_INPUT);
        element.jSetPinDescription(OUT_ERROR, "Empty on success, error message on failure");
        element.jSetPinDescription(IN_TRIGGER, "Rising-edge publish trigger");
        element.jSetPinDescription(IN_TOPIC, "MQTT topic");
        element.jSetPinDescription(IN_PAYLOAD, "Message payload");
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
        inTopic = (VSString) element.getPinInputReference(IN_TOPIC);
        inPayload = (VSString) element.getPinInputReference(IN_PAYLOAD);
    }

    public void initOutputPins() {
        element.setPinOutputReference(OUT_ERROR, outError);
    }

    public void setPropertyEditor() {
        element.jAddPEItem("Broker Host", host, 0, 0);
        element.jAddPEItem("Broker Port", port, 1, 65535);
        element.jAddPEItem("Client ID", clientId, 0, 0);
        element.jAddPEItem("Timeout (ms)", timeoutMs, 50, 60000);
    }

    public void start() {
        lastTrigger = false;
    }

    public void process() {
        boolean trig = inTrigger != null && inTrigger.getValue();
        if (!trig || lastTrigger || inTopic == null || inTopic.getValue().isBlank()) {
            lastTrigger = trig;
            return;
        }
        lastTrigger = true;
        String payload = inPayload != null ? inPayload.getValue() : "";
        try (MqttLightClient client = new MqttLightClient(
                host.getValue(), port.getValue(), clientId.getValue(), timeoutMs.getValue())) {
            client.publish(inTopic.getValue(), payload);
            outError.setValue("");
        } catch (IOException ex) {
            outError.setValue(ex.getMessage());
        }
        element.notifyPin(OUT_ERROR);
    }
}
