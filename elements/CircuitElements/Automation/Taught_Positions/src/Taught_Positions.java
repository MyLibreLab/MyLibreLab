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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import VisualLogic.ExternalIF;
import VisualLogic.variables.VSBoolean;
import VisualLogic.variables.VSDouble;
import VisualLogic.variables.VSInteger;
import VisualLogic.variables.VSString;
import tools.JVSMain;

/**
 * Teaches and repeats positions of several axes, for example of a robot arm.
 *
 * <p>
 * Usually the outputs follow the inputs, such as sliders. <i>Teach</i> stores the position of the outputs, <i>Play</i>
 * moves through the stored positions, all axes arriving at the same time, and pauses at each, so that a drive which lags
 * behind its target arrives as well. Every movement is limited to the largest speed,
 * so nothing jumps when playing begins or ends. The positions are saved with the diagram.
 */
public class Taught_Positions extends JVSMain {
    private static final int MOST_AXES = 12;
    private static final int PLAYING = 0;
    private static final int NUMBER = 1;
    private static final int FIRST_OUTPUT = 2;
    // left pins after the outputs
    private static final int TIME = 0;
    private static final int ON = 1;
    private static final int TEACH = 2;
    private static final int PLAY = 3;
    private static final int CLEAR = 4;
    private static final int FIRST_INPUT = 5;

    private Image image;
    private final VSInteger axes = new VSInteger(6);
    private final VSDouble speed = new VSDouble(45);
    private final VSBoolean repeat = new VSBoolean(false);
    private final VSString positions = new VSString("");
    private final VSDouble pause = new VSDouble(0.5);

    private final VSBoolean playing = new VSBoolean(false);
    private final VSInteger number = new VSInteger(0);
    private VSDouble[] outputs = new VSDouble[0];
    private VSDouble[] inputs = new VSDouble[0];
    private VSDouble time;
    private VSBoolean on;
    private final VSBoolean[] buttons = new VSBoolean[3];
    private final boolean[] pressed = new boolean[3];

    private List<double[]> list = new ArrayList<>();
    private double[] now = new double[0];
    private double lastTime;
    private double rested;
    private boolean moving;

    public void init() {
        setName("Taught positions");
        image = element.jLoadImage(element.jGetSourcePath() + "icon.png");
        createPins();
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

    private int left(int pin) {
        return FIRST_OUTPUT + axes.getValue() + pin;
    }

    private void createPins() {
        int n = axes.getValue();
        initPins(0, FIRST_OUTPUT + n, 0, FIRST_INPUT + n);
        initPinVisibility(false, true, false, true);
        setSize(70, 12 * (FIRST_INPUT + n) + 10);
        element.jInitPins();
        output(PLAYING, ExternalIF.C_BOOLEAN, "Playing");
        output(NUMBER, ExternalIF.C_INTEGER, "Number: of the position while playing, else how many are stored");
        input(TIME, ExternalIF.C_DOUBLE, "Time (s), for example the pin time of a Board");
        input(ON, ExternalIF.C_BOOLEAN, "On: false ends playing. On if it isn't connected");
        input(TEACH, ExternalIF.C_BOOLEAN, "Teach: true stores the position");
        input(PLAY, ExternalIF.C_BOOLEAN, "Play: true starts from the first position, or stops");
        input(CLEAR, ExternalIF.C_BOOLEAN, "Clear: true forgets all positions");
        for (int i = 0; i < n; i++) {
            output(FIRST_OUTPUT + i, ExternalIF.C_DOUBLE, "Target " + (i + 1));
            input(FIRST_INPUT + i, ExternalIF.C_DOUBLE, "Set point " + (i + 1));
        }
    }

    private void output(int pin, int type, String text) {
        setPin(pin, type, ExternalIF.PIN_OUTPUT);
        element.jSetPinDescription(pin, text);
    }

    private void input(int pin, int type, String text) {
        setPin(left(pin), type, ExternalIF.PIN_INPUT);
        element.jSetPinDescription(left(pin), text);
    }

    public void initInputPins() {
        time = (VSDouble) element.getPinInputReference(left(TIME));
        on = (VSBoolean) element.getPinInputReference(left(ON));
        for (int i = 0; i < buttons.length; i++) {
            buttons[i] = (VSBoolean) element.getPinInputReference(left(TEACH + i));
        }
        inputs = new VSDouble[axes.getValue()];
        for (int i = 0; i < inputs.length; i++) {
            inputs[i] = (VSDouble) element.getPinInputReference(left(FIRST_INPUT + i));
        }
    }

    public void initOutputPins() {
        element.setPinOutputReference(PLAYING, playing);
        element.setPinOutputReference(NUMBER, number);
        outputs = new VSDouble[axes.getValue()];
        for (int i = 0; i < outputs.length; i++) {
            outputs[i] = new VSDouble(0);
            element.setPinOutputReference(FIRST_OUTPUT + i, outputs[i]);
        }
    }

    public void setPropertyEditor() {
        element.jAddPEItem("Axes", axes, 1, MOST_AXES);
        element.jAddPEItem("Largest speed (1/s)", speed, 0.001, 1e6);
        element.jAddPEItem("Repeat", repeat, 0, 0);
        element.jAddPEItem("Positions", positions, 0, 0);
        element.jAddPEItem("Pause at a position (s)", pause, 0, 3600);
    }

    public void propertyChanged(Object o) {
        if (o == axes) {
            createPins();
        }
        if (o == positions) {
            read();
        }
    }

    /** One position per part between semicolons, its axes separated by spaces. */
    private void read() {
        List<double[]> result = new ArrayList<>();
        list = new ArrayList<>(); // positions with another number of axes must not remain
        try {
            for (String text : positions.getValue().split(";")) {
                if (!text.isBlank()) {
                    double[] position = Arrays.stream(text.trim().split("\\s+")).mapToDouble(Double::parseDouble).toArray();
                    if (position.length != axes.getValue()) {
                        throw new NumberFormatException(position.length + " instead of " + axes.getValue() + " numbers");
                    }
                    result.add(position);
                }
            }
            list = result;
        } catch (NumberFormatException e) {
            element.jShowMessage("Taught positions: " + e.getMessage());
        }
    }

    private void write() {
        StringBuilder text = new StringBuilder();
        for (double[] position : list) {
            for (int i = 0; i < position.length; i++) {
                text.append(i == 0 ? "" : " ").append(Math.round(position[i] * 1000) / 1000.0);
            }
            text.append("; ");
        }
        positions.setValue(text.toString().trim());
    }

    public void start() {
        read();
        now = new double[axes.getValue()];
        for (int i = 0; i < now.length; i++) {
            now[i] = inputs[i] == null || !Double.isFinite(inputs[i].getValue()) ? 0 : inputs[i].getValue();
        }
        moving = false;
        lastTime = Double.NaN;
        Arrays.fill(pressed, true); // a button which is held during the start does nothing
        publish(list.size());
    }

    public void process() {
        boolean allowed = on == null || on.getValue();
        for (int i = 0; i < buttons.length; i++) {
            boolean down = buttons[i] != null && buttons[i].getValue();
            if (down && !pressed[i]) {
                press(TEACH + i, allowed);
            }
            pressed[i] = down;
        }
        if (moving && !allowed) {
            stopPlaying();
        }
        double step = time == null ? 0 : time.getValue() - lastTime;
        if (time != null) {
            lastTime = time.getValue();
        }
        if (step > 0) {
            move(step);
        }
    }

    private void press(int button, boolean allowed) {
        if (button == PLAY) {
            if (moving) {
                stopPlaying();
            } else if (allowed && !list.isEmpty()) {
                moving = true;
                rested = 0;
                publish(1);
            }
        } else if (!moving) {
            if (button == TEACH) {
                list.add(now.clone());
            } else {
                list.clear();
            }
            write();
            publish(list.size());
        }
    }

    private void stopPlaying() {
        moving = false;
        publish(list.size());
    }

    /** Moves all axes on a straight line in the space of the axes, the slowest one with the largest speed. */
    private void move(double step) {
        double most = step * speed.getValue();
        double[] goal = now.clone();
        if (moving) {
            goal = list.get(number.getValue() - 1).clone();
        } else {
            for (int i = 0; i < goal.length; i++) {
                goal[i] = inputs[i] == null ? now[i] : inputs[i].getValue();
            }
        }
        double farthest = 0;
        for (int i = 0; i < goal.length; i++) {
            if (!Double.isFinite(goal[i])) {
                goal[i] = now[i]; // an axis without a valid set point waits
            }
            farthest = Math.max(farthest, Math.abs(goal[i] - now[i]));
        }
        double part = farthest <= most ? 1 : most / farthest;
        for (int i = 0; i < goal.length; i++) {
            double value = part == 1 ? goal[i] : now[i] + (goal[i] - now[i]) * part;
            if (value != outputs[i].getValue()) {
                outputs[i].setValue(value);
                element.notifyPin(FIRST_OUTPUT + i);
            }
            now[i] = value;
        }
        if (moving && part == 1 && farthest == 0) {
            rested += step;
        }
        if (moving && part == 1 && rested >= pause.getValue() - 1e-9) {
            rested = 0;
            if (number.getValue() < list.size()) {
                publish(number.getValue() + 1);
            } else if (repeat.getValue()) {
                publish(1);
            } else {
                stopPlaying();
            }
        }
    }

    private void publish(int count) {
        number.setValue(count);
        playing.setValue(moving);
        element.notifyPin(NUMBER);
        element.notifyPin(PLAYING);
    }

    public void loadFromStream(java.io.FileInputStream fis) {
        axes.loadFromStream(fis);
        speed.loadFromStream(fis);
        repeat.loadFromStream(fis);
        positions.loadFromStream(fis);
        pause.loadFromStream(fis);
        createPins();
        read();
    }

    public void saveToStream(java.io.FileOutputStream fos) {
        axes.saveToStream(fos);
        speed.saveToStream(fos);
        repeat.saveToStream(fos);
        positions.saveToStream(fos);
        pause.saveToStream(fos);
    }
}
