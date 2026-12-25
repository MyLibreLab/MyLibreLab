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

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Image;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.github.mylibrelab.board.BoardAddress;
import com.github.mylibrelab.board.BoardClient;
import com.github.mylibrelab.board.BoardDescription;
import com.github.mylibrelab.board.BoardDialog;
import com.github.mylibrelab.board.BoardElement;
import com.github.mylibrelab.board.BoardException;
import com.github.mylibrelab.board.BoardSettings;
import com.github.mylibrelab.board.Signal;

import VisualLogic.ElementActionEvent;
import VisualLogic.ExternalIF;
import VisualLogic.VMObject;
import VisualLogic.variables.*;
import tools.JVSMain;

/**
 * A real or simulated board. The pins follow from the description of the board, so a new board needs no code.
 */
public class Board extends JVSMain implements BoardElement {
    // The first pins of each side are always there.
    private static final int CONNECTED = 0;
    private static final int STATUS = 1;
    private static final int TIME = 2;
    private static final int RUN = 0;
    private static final int RESET = 1;
    private static final int PIN_DISTANCE = 12;
    private static final long PUBLISH_NANOS = 5_000_000L;
    /** New values are published after this time even if the diagram hasn't processed the last ones. */
    private static final long LONGEST_WAIT_NANOS = 100_000_000L;

    private Image image;
    private final VSPropertyDialog setup = new VSPropertyDialog();
    private final VSString connection = new VSString("simulator");
    private final VSFile plant = new VSFile("");
    private final VSFile firmware = new VSFile("");
    private final VSString pyvsm = new VSString("");
    private final VSString pins = new VSString("");
    private final VSString description = new VSString("");
    private final VSInteger interval = new VSInteger(20);

    private List<Signal> outputs = new ArrayList<>();
    private List<Signal> inputs = new ArrayList<>();
    private VSObject[] outputValues = new VSObject[0];
    private VSObject[] inputValues = new VSObject[0];
    private Object[] sent = new Object[0];
    private final VSBoolean connected = new VSBoolean(false);
    private final VSString status = new VSString("");
    private final VSDouble time = new VSDouble(0);
    private VSBoolean run;
    private VSBoolean reset;
    private boolean lastReset;

    private BoardClient client;
    private String note = "";
    private String reported = "";
    private long lastPublished;
    private boolean checked;
    /** Outputs which were published since the start, because a display doesn't know a value which never changes. */
    private final BitSet published = new BitSet();

    public void init() {
        setName("Board");
        image = element.jLoadImage(element.jGetSourcePath() + "icon.png");
        createPins(new ArrayList<Signal>());
    }

    public void onDispose() {
        stop();
        if (image != null) {
            image.flush();
            image = null;
        }
    }

    // ------------------------------------------------------------------ pins
    private void createPins(List<Signal> signals) {
        outputs = new ArrayList<>();
        inputs = new ArrayList<>();
        for (Signal signal : signals) {
            (signal.isInput() ? inputs : outputs).add(signal);
        }
        int right = FIRST_OUTPUT + outputs.size();
        int left = FIRST_INPUT + inputs.size();
        initPinVisibility(false, true, false, true);
        initPins(0, right, 0, left);
        setPin(CONNECTED, ExternalIF.C_BOOLEAN, ExternalIF.PIN_OUTPUT);
        setPin(STATUS, ExternalIF.C_STRING, ExternalIF.PIN_OUTPUT);
        setPin(TIME, ExternalIF.C_DOUBLE, ExternalIF.PIN_OUTPUT);
        element.jSetPinDescription(CONNECTED, "Connected");
        element.jSetPinDescription(STATUS, "Status");
        element.jSetPinDescription(TIME, "Time (s): simulated time, or time since connecting to a real board");
        for (int i = 0; i < outputs.size(); i++) {
            setPin(FIRST_OUTPUT + i, dataType(outputs.get(i)), ExternalIF.PIN_OUTPUT);
            element.jSetPinDescription(FIRST_OUTPUT + i, outputs.get(i).getLabel());
        }
        setPin(right + RUN, ExternalIF.C_BOOLEAN, ExternalIF.PIN_INPUT);
        setPin(right + RESET, ExternalIF.C_BOOLEAN, ExternalIF.PIN_INPUT);
        element.jSetPinDescription(right + RUN, "Run: false pauses the simulator");
        element.jSetPinDescription(right + RESET, "Reset the simulated board");
        for (int i = 0; i < inputs.size(); i++) {
            setPin(right + FIRST_INPUT + i, dataType(inputs.get(i)), ExternalIF.PIN_INPUT);
            element.jSetPinDescription(right + FIRST_INPUT + i, inputs.get(i).getLabel());
        }
        setSize(130, Math.max(60, 10 + PIN_DISTANCE * Math.max(left, right)));
    }

    public List<Signal> getSignals() {
        List<Signal> signals = new ArrayList<>(outputs);
        signals.addAll(inputs);
        return signals;
    }

    private static int dataType(Signal signal) {
        switch (signal.getType()) {
            case BOOL:
                return ExternalIF.C_BOOLEAN;
            case INT:
                return ExternalIF.C_INTEGER;
            case FLOAT:
                return ExternalIF.C_DOUBLE;
            case BYTES:
                return ExternalIF.C_ARRAY1D_BYTE;
            default:
                return ExternalIF.C_STRING;
        }
    }

    private static VSObject createValue(Signal signal) {
        Object initial = signal.getInitial();
        switch (signal.getType()) {
            case BOOL:
                return new VSBoolean(Boolean.TRUE.equals(initial));
            case INT:
                return new VSInteger(initial == null ? 0 : (Integer) initial);
            case FLOAT:
                return new VSDouble(initial == null ? 0 : (Double) initial);
            case BYTES:
                return new VS1DByte(0);
            default:
                return new VSString(initial == null ? "" : (String) initial);
        }
    }

    private static Object read(VSObject value) {
        if (value instanceof VSBoolean) {
            return ((VSBoolean) value).getValue();
        }
        if (value instanceof VSInteger) {
            return ((VSInteger) value).getValue();
        }
        if (value instanceof VSDouble) {
            return ((VSDouble) value).getValue();
        }
        if (value instanceof VS1DByte) {
            return ((VS1DByte) value).getValues().clone();
        }
        return value instanceof VSString ? ((VSString) value).getValue() : null;
    }

    public void initOutputPins() {
        element.setPinOutputReference(CONNECTED, connected);
        element.setPinOutputReference(STATUS, status);
        element.setPinOutputReference(TIME, time);
        outputValues = new VSObject[outputs.size()];
        for (int i = 0; i < outputValues.length; i++) {
            outputValues[i] = createValue(outputs.get(i));
            element.setPinOutputReference(FIRST_OUTPUT + i, outputValues[i]);
        }
    }

    public void initInputPins() {
        int right = FIRST_OUTPUT + outputs.size();
        run = (VSBoolean) element.getPinInputReference(right + RUN);
        reset = (VSBoolean) element.getPinInputReference(right + RESET);
        inputValues = new VSObject[inputs.size()];
        for (int i = 0; i < inputValues.length; i++) {
            inputValues[i] = (VSObject) element.getPinInputReference(right + FIRST_INPUT + i);
        }
        sent = new Object[inputs.size()];
    }

    // -------------------------------------------------------------- settings
    private BoardSettings getSettings() {
        BoardSettings settings = new BoardSettings();
        settings.connection = connection.getValue();
        settings.plant = plant.getValue();
        settings.firmware = firmware.getValue();
        settings.pyvsm = pyvsm.getValue();
        settings.pins = pins.getValue();
        settings.description = description.getValue();
        String file = element.jGetProjectPath();
        settings.folder = file == null || file.isEmpty() ? new File("").getAbsoluteFile() : new File(file).getAbsoluteFile().getParentFile();
        return settings;
    }

    public void setPropertyEditor() {
        setup.setText("...");
        plant.clearExtensions();
        plant.addExtension("json");
        plant.addExtension("sim1");
        plant.addExtension("sim2");
        plant.addExtension("fmu");
        plant.setDescription("PyVSM, SimulIDE or FreeCAD NX-Style");
        firmware.clearExtensions();
        firmware.addExtension("hex");
        firmware.addExtension("elf");
        firmware.setDescription("Firmware");
        element.jAddPEItem("Board Setup", setup, 0, 0);
        element.jAddPEItem("Connection", connection, 0, 0);
        element.jAddPEItem("Plant (Simulator)", plant, 0, 0);
        element.jAddPEItem("Firmware (Simulator)", firmware, 0, 0);
        element.jAddPEItem("Simulator", pyvsm, 0, 0);
        element.jAddPEItem("Pins", pins, 0, 0);
        element.jAddPEItem("Interval (ms)", interval, 1, 5000);
        String[][] texts = {
                {"Board einrichten", "Verbindung", "Schaltung (Simulator)", "Firmware (Simulator)", "Simulator", "Pins", "Intervall (ms)"},
                {"Configurar placa", "Conexion", "Circuito (simulador)", "Firmware (simulador)", "Simulador", "Pines", "Intervalo (ms)"}};
        for (int i = 0; i < texts[0].length; i++) {
            element.jSetPEItemLocale(6 + i, "de_DE", texts[0][i]);
            element.jSetPEItemLocale(6 + i, "es_ES", texts[1][i]);
        }
    }

    public void propertyChanged(Object o) {
        if (o == plant || o == firmware) {
            VSFile file = (VSFile) o;
            if (!file.getValue().isEmpty()) {
                file.setValue(BoardSettings.relativize(getSettings().folder, new File(file.getValue())));
            }
        }
        if (o == connection || o == pins) {
            updatePins();
        }
    }

    /** Creates the pins again if the settings are valid. The wires keep their signals. */
    private void updatePins() {
        try {
            BoardDescription latest = getSettings().getSignals();
            Set<Signal> used = usedSignals();
            BoardDescription merged = BoardDescription.ofSignals(getSignals()).update(latest, used);
            createPins(merged.getSignals());
            element.jRepaint();
        } catch (BoardException e) {
            element.jShowMessage(e.getMessage());
        }
    }

    private Set<Signal> usedSignals() {
        Set<Signal> used = new HashSet<>();
        for (int i = 0; i < outputs.size(); i++) {
            if (element.hasPinWire(FIRST_OUTPUT + i)) {
                used.add(outputs.get(i));
            }
        }
        for (int i = 0; i < inputs.size(); i++) {
            if (element.hasPinWire(FIRST_OUTPUT + outputs.size() + FIRST_INPUT + i)) {
                used.add(inputs.get(i));
            }
        }
        return used;
    }

    public void openPropertyDialog() {
        BoardSettings settings = getSettings();
        if (BoardDialog.show(element.jGetFrame(), settings, element.getElementOwner())) {
            connection.setValue(settings.connection);
            plant.setValue(settings.plant);
            firmware.setValue(settings.firmware);
            pyvsm.setValue(settings.pyvsm);
            pins.setValue(settings.pins);
            description.setValue(settings.description);
            updatePins();
        }
    }

    public void loadFromStream(FileInputStream fis) {
        connection.loadFromStream(fis);
        plant.loadFromStream(fis);
        firmware.loadFromStream(fis);
        pyvsm.loadFromStream(fis);
        pins.loadFromStream(fis);
        description.loadFromStream(fis);
        interval.loadFromStream(fis);
        try {
            createPins(BoardDescription.parse(description.getValue()).getSignals());
        } catch (BoardException e) {
            element.jShowMessage(e.getMessage());
        }
    }

    public void saveToStream(FileOutputStream fos) {
        connection.saveToStream(fos);
        plant.saveToStream(fos);
        firmware.saveToStream(fos);
        pyvsm.saveToStream(fos);
        pins.saveToStream(fos);
        // The wires refer to the pins by number, therefore the pins are saved as they are now.
        try {
            description.setValue(BoardDescription.parse(description.getValue()).withSignals(getSignals()).toText());
        } catch (BoardException e) {
            element.jShowMessage(e.getMessage());
        }
        description.saveToStream(fos);
        interval.saveToStream(fos);
    }

    // --------------------------------------------------------------- running
    public void start() {
        connected.setValue(false);
        time.setValue(0);
        note = "";
        reported = "";
        checked = false;
        published.clear();
        lastReset = reset != null && reset.getValue();
        element.jNotifyMeForClock();
        try {
            BoardSettings settings = getSettings();
            client = new BoardClient(settings.createConnector(), interval.getValue());
            if (run != null || reset != null) {
                if (BoardAddress.parse(settings.connection).getProtocol() == BoardAddress.Protocol.LINK) {
                    client.setRunning(run == null || run.getValue());
                } else {
                    note = "; Run and Reset need the connection simulator";
                }
            }
            process();
            client.start();
        } catch (BoardException e) {
            client = null;
            report(e.getMessage());
        }
    }

    public void stop() {
        if (client != null) {
            client.close();
            client = null;
        }
    }

    public void process() {
        if (client == null) {
            return;
        }
        if (run != null) {
            client.setRunning(run.getValue());
        }
        boolean resetNow = reset != null && reset.getValue();
        if (resetNow && !lastReset) {
            client.reset();
        }
        lastReset = resetNow;
        for (int i = 0; i < inputs.size(); i++) {
            // Texts and bytes are sent for each event, see elementActionPerformed.
            Signal.Type type = inputs.get(i).getType();
            if (type != Signal.Type.BYTES && type != Signal.Type.STRING) {
                write(i, false);
            }
        }
    }

    public void elementActionPerformed(ElementActionEvent evt) {
        int index = evt.getSourcePinIndex() - FIRST_OUTPUT - outputs.size() - FIRST_INPUT;
        if (client != null && index >= 0 && index < inputs.size()) {
            Signal.Type type = inputs.get(index).getType();
            if (type == Signal.Type.BYTES || type == Signal.Type.STRING) {
                write(index, true);
            }
        }
    }

    private void write(int index, boolean always) {
        Object value = read(inputValues[index]);
        if (value == null || !always && value.equals(sent[index])) {
            return;
        }
        sent[index] = value;
        Signal signal = inputs.get(index);
        try {
            client.write(signal.getName(), signal.convert(value));
        } catch (BoardException e) {
            // A drive must not go on with its last command if the diagram calculates nonsense.
            if (signal.getSafe() != null) {
                client.write(signal.getName(), signal.getSafe());
            }
            report(e.getMessage());
        }
    }

    /** The only place which changes pins while the diagram runs, because the event list belongs to the VM. */
    public void processClock() {
        long now = System.nanoTime();
        if (client == null || now - lastPublished < PUBLISH_NANOS) {
            return;
        }
        VMObject vm = element.getElementOwner();
        if (vm != null && vm.hasPendingEvents() && now - lastPublished < LONGEST_WAIT_NANOS) {
            return;
        }
        lastPublished = now;
        BoardClient.Snapshot state = client.poll();
        for (int i = 0; i < outputs.size(); i++) {
            publish(FIRST_OUTPUT + i, outputValues[i], state.getValues().get(outputs.get(i).getName()));
        }
        publish(TIME, time, state.getSeconds());
        publish(STATUS, status, state.getStatus() + note);
        if (state.isConnected() != connected.getValue()) {
            connected.setValue(state.isConnected());
            element.notifyPin(CONNECTED);
            element.jRepaint();
        }
        if (state.isConnected() && !checked) {
            checked = true;
            checkSignals(state.getDescription());
        }
        if (state.hasFailed()) {
            report(state.getStatus());
        }
    }

    private void publish(int pin, VSObject target, Object value) {
        boolean known = published.get(pin) && value != null && value.equals(read(target));
        if (value == null || known || value instanceof byte[] && ((byte[]) value).length == 0) {
            return;
        }
        if (target instanceof VSBoolean && value instanceof Boolean) {
            ((VSBoolean) target).setValue((Boolean) value);
        } else if (target instanceof VSInteger && value instanceof Integer) {
            ((VSInteger) target).setValue((Integer) value);
        } else if (target instanceof VSDouble && value instanceof Double) {
            ((VSDouble) target).setValue((Double) value);
        } else if (target instanceof VSString && value instanceof String) {
            ((VSString) target).setValue((String) value);
        } else if (target instanceof VS1DByte && value instanceof byte[]) {
            ((VS1DByte) target).setValues(Arrays.copyOf((byte[]) value, ((byte[]) value).length));
        } else {
            return; // the type has changed, checkSignals reports it
        }
        published.set(pin);
        target.setChanged(true);
        element.notifyPin(pin);
    }

    /** Tells the user about connected signals which the board doesn't have. */
    private void checkSignals(BoardDescription latest) {
        if (!savedFingerprint().equals(latest.getFingerprint())) {
            note += "; the mechanism has changed since its signals were read";
        }
        List<String> missing = new ArrayList<>();
        for (Signal signal : usedSignals()) {
            Signal found = latest.find(signal.getName(), signal.isInput());
            if (found == null || found.getType() != signal.getType()) {
                missing.add(signal.getName());
            }
        }
        for (Signal signal : client.getUnavailable()) {
            if (usedSignals().stream().anyMatch(s -> s.getName().equals(signal.getName()) && s.isInput() == signal.isInput())) {
                missing.add(signal.getName());
            }
        }
        if (!missing.isEmpty()) {
            note += "; not available with this connection: " + String.join(", ", missing);
            report("Not available with the connection " + connection.getValue() + ": " + String.join(", ", missing));
        }
    }

    private String savedFingerprint() {
        try {
            return BoardDescription.parse(description.getValue()).getFingerprint();
        } catch (BoardException e) {
            return "";
        }
    }

    private void report(String text) {
        if (!text.equals(reported)) {
            reported = text;
            if (client == null) {
                status.setValue(text);
                element.notifyPin(STATUS);
            }
            element.jShowMessage(text);
        }
    }

    // --------------------------------------------------------------- drawing
    public void paint(Graphics g) {
        java.awt.Rectangle bounds = element.jGetBounds();
        g.setColor(Color.WHITE);
        g.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);
        g.setColor(Color.DARK_GRAY);
        g.drawRect(bounds.x, bounds.y, bounds.width - 1, bounds.height - 1);
        if (image != null) {
            g.drawImage(image, bounds.x + bounds.width / 2 - 8, bounds.y + 3, 16, 16, null);
        }
        g.setColor(client == null ? Color.LIGHT_GRAY : connected.getValue() ? new Color(0, 150, 0) : Color.RED);
        g.fillOval(bounds.x + bounds.width / 2 + 12, bounds.y + 7, 8, 8);
        g.setColor(Color.BLACK);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 8));
        for (int i = 0; i < FIRST_OUTPUT + outputs.size(); i++) {
            String text = i == CONNECTED ? "connected" : i == STATUS ? "status" : i == TIME ? "time" : outputs.get(i - FIRST_OUTPUT).getName();
            drawLabel(g, bounds, text, i, FIRST_OUTPUT + outputs.size(), true);
        }
        for (int i = 0; i < FIRST_INPUT + inputs.size(); i++) {
            String text = i == RUN ? "run" : i == RESET ? "reset" : inputs.get(i - FIRST_INPUT).getName();
            drawLabel(g, bounds, text, i, FIRST_INPUT + inputs.size(), false);
        }
    }

    /** The pins of a side are spread evenly over its height. */
    private static void drawLabel(Graphics g, java.awt.Rectangle bounds, String text, int index, int count, boolean right) {
        FontMetrics metrics = g.getFontMetrics();
        String shown = text;
        while (metrics.stringWidth(shown) > bounds.width / 2 - 6 && shown.length() > 2) {
            shown = shown.substring(0, shown.length() - 1);
        }
        int y = bounds.y + bounds.height * (2 * index + 1) / (2 * count) + metrics.getAscent() / 2;
        g.drawString(shown, right ? bounds.x + bounds.width - 3 - metrics.stringWidth(shown) : bounds.x + 3, y);
    }
}
