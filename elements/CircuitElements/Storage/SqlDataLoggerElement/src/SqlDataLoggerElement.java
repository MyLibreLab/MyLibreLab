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

import com.github.mylibrelab.storage.SqlDataLogger;
import com.github.mylibrelab.variables.VSError;

import VisualLogic.ExternalIF;
import VisualLogic.variables.VSBoolean;
import VisualLogic.variables.VSDouble;
import VisualLogic.variables.VSString;
import tools.JVSMain;

public class SqlDataLoggerElement extends JVSMain {
    private static final int OUT_ERROR = 0;
    private static final int IN_VALUE = 1;
    private static final int IN_JDBC_URL = 2;
    private static final int IN_TRIGGER = 3;

    private Image image;
    private final VSString channelName = new VSString("sensor_0");
    private final VSString unit = new VSString("V");
    private final VSError outError = new VSError();
    private VSDouble inValue;
    private VSString inJdbcUrl;
    private VSBoolean inTrigger;

    public void init() {
        setName("SQL Data Logger");
        image = element.jLoadImage(element.jGetSourcePath() + "icon.png");
        initPins(0, 1, 0, 3);
        initPinVisibility(false, true, false, true);
        setSize(60, 54);
        element.jInitPins();
        setPin(OUT_ERROR, ExternalIF.C_ERROR, ExternalIF.PIN_OUTPUT);
        setPin(IN_VALUE, ExternalIF.C_DOUBLE, ExternalIF.PIN_INPUT);
        setPin(IN_JDBC_URL, ExternalIF.C_STRING, ExternalIF.PIN_INPUT);
        setPin(IN_TRIGGER, ExternalIF.C_BOOLEAN, ExternalIF.PIN_INPUT);
        element.jSetPinDescription(OUT_ERROR, "Error out");
        element.jSetPinDescription(IN_VALUE, "Measurement value");
        element.jSetPinDescription(IN_JDBC_URL, "JDBC URL (e.g. jdbc:sqlite:bench.db)");
        element.jSetPinDescription(IN_TRIGGER, "Log trigger");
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
        inValue = (VSDouble) element.getPinInputReference(IN_VALUE);
        inJdbcUrl = (VSString) element.getPinInputReference(IN_JDBC_URL);
        inTrigger = (VSBoolean) element.getPinInputReference(IN_TRIGGER);
    }

    public void initOutputPins() {
        element.setPinOutputReference(OUT_ERROR, outError);
    }

    public void setPropertyEditor() {
        element.jAddPEItem("Channel", channelName, 0, 0);
        element.jAddPEItem("Unit", unit, 0, 0);
    }

    public void process() {
        if (inTrigger != null && !inTrigger.getValue()) {
            return;
        }
        if (inValue == null || inJdbcUrl == null || inJdbcUrl.getValue().isBlank()) {
            return;
        }
        try (SqlDataLogger logger = new SqlDataLogger(inJdbcUrl.getValue())) {
            logger.insert(System.currentTimeMillis() / 1000.0,
                    channelName.getValue(), inValue.getValue(), unit.getValue());
            outError.setOk();
        } catch (Exception ex) {
            outError.setError(1, "SqlDataLogger: " + ex.getMessage());
        }
        element.notifyPin(OUT_ERROR);
    }
}
