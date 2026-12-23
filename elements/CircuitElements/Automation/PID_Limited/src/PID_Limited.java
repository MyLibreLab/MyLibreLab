/*
 * Copyright (C) 2020 MyLibreLab
 * Based on MyOpenLab by Carmelo Salafia www.myopenlab.de
 * Copyright (C) 2004 Carmelo Salafia cswi@gmx.de
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 *
 */

import java.awt.Graphics;
import java.awt.Image;

import VisualLogic.ExternalIF;
import VisualLogic.variables.VSBoolean;
import VisualLogic.variables.VSDouble;
import tools.JVSMain;

/**
 * A PID controller for motors. It uses the time of the plant, so a slow simulation or a varying interval doesn't change
 * its gains. The output is limited, and the integral part doesn't grow while it is (anti-windup). The derivative part
 * uses the actual value only, so a step of the set point gives no jump.
 */
public class PID_Limited extends JVSMain {
    private static final int OUT = 0;
    private static final int TIME = 1;
    private static final int TARGET = 2;
    private static final int ACTUAL = 3;
    private static final int ON = 4;

    private Image image;
    private final VSDouble kp = new VSDouble(1);
    private final VSDouble ki = new VSDouble(0);
    private final VSDouble kd = new VSDouble(0);
    private final VSDouble minimum = new VSDouble(-10);
    private final VSDouble maximum = new VSDouble(10);
    private final VSDouble out = new VSDouble(0);
    private VSDouble time;
    private VSDouble target;
    private VSDouble actual;
    private VSBoolean on;

    private double lastTime;
    private double lastActual;
    private double integral;
    private double derivative;
    private boolean active;

    public void init() {
        setName("PID with limits");
        image = element.jLoadImage(element.jGetSourcePath() + "icon.png");
        initPins(0, 1, 0, 4);
        initPinVisibility(false, true, false, true);
        setSize(60, 60);
        element.jInitPins();
        setPin(OUT, ExternalIF.C_DOUBLE, ExternalIF.PIN_OUTPUT);
        setPin(TIME, ExternalIF.C_DOUBLE, ExternalIF.PIN_INPUT);
        setPin(TARGET, ExternalIF.C_DOUBLE, ExternalIF.PIN_INPUT);
        setPin(ACTUAL, ExternalIF.C_DOUBLE, ExternalIF.PIN_INPUT);
        setPin(ON, ExternalIF.C_BOOLEAN, ExternalIF.PIN_INPUT);
        element.jSetPinDescription(OUT, "Output, 0 while the controller is off");
        element.jSetPinDescription(TIME, "Time (s), for example the pin time of a Board. Each new value is a sample");
        element.jSetPinDescription(TARGET, "Set point");
        element.jSetPinDescription(ACTUAL, "Actual value");
        element.jSetPinDescription(ON, "On: false gives 0 and clears the integral part. On if it isn't connected");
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
        time = (VSDouble) element.getPinInputReference(TIME);
        target = (VSDouble) element.getPinInputReference(TARGET);
        actual = (VSDouble) element.getPinInputReference(ACTUAL);
        on = (VSBoolean) element.getPinInputReference(ON);
    }

    public void initOutputPins() {
        element.setPinOutputReference(OUT, out);
    }

    public void setPropertyEditor() {
        element.jAddPEItem("Kp", kp, -1e9, 1e9);
        element.jAddPEItem("Ki (1/s)", ki, -1e9, 1e9);
        element.jAddPEItem("Kd (s)", kd, -1e9, 1e9);
        element.jAddPEItem("Minimum", minimum, -1e9, 1e9);
        element.jAddPEItem("Maximum", maximum, -1e9, 1e9);
    }

    public void propertyChanged(Object o) {
        // the properties are read for each sample
    }

    public void start() {
        active = false;
        out.setValue(0);
        element.notifyPin(OUT);
    }

    public void process() {
        if (time == null || target == null || actual == null) {
            return;
        }
        boolean running = on == null || on.getValue();
        double value = running ? calculate(time.getValue(), target.getValue(), actual.getValue()) : 0;
        active = running;
        if (value != out.getValue()) {
            out.setValue(value);
            element.notifyPin(OUT);
        }
    }

    private double calculate(double now, double wanted, double measured) {
        double step = now - lastTime;
        if (!active || step < 0) { // switched on, or the plant was reset
            lastTime = now;
            lastActual = measured;
            integral = 0;
            derivative = 0;
            step = 0;
        }
        double error = wanted - measured;
        if (step > 0) {
            derivative = -kd.getValue() * (measured - lastActual) / step;
            double grown = integral + ki.getValue() * error * step;
            double sum = kp.getValue() * error + grown + derivative;
            // At a limit the integral part may only change in the direction which leaves the limit.
            if (sum >= minimum.getValue() && sum <= maximum.getValue()
                    || sum > maximum.getValue() && grown < integral || sum < minimum.getValue() && grown > integral) {
                integral = grown;
            }
            lastTime = now;
            lastActual = measured;
        }
        double sum = kp.getValue() * error + integral + derivative;
        return Math.max(minimum.getValue(), Math.min(maximum.getValue(), sum));
    }

    public void loadFromStream(java.io.FileInputStream fis) {
        kp.loadFromStream(fis);
        ki.loadFromStream(fis);
        kd.loadFromStream(fis);
        minimum.loadFromStream(fis);
        maximum.loadFromStream(fis);
    }

    public void saveToStream(java.io.FileOutputStream fos) {
        kp.saveToStream(fos);
        ki.saveToStream(fos);
        kd.saveToStream(fos);
        minimum.saveToStream(fos);
        maximum.saveToStream(fos);
    }
}
