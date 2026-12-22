import VisualLogic.*;
import VisualLogic.variables.*;
import java.awt.*;
import java.io.*;
import com.github.mylibrelab.board.HilBridge;
import tools.*;

/** The CHC-102WR simulated by PyVSM. New diagrams should use the element Board. */
public class PyVSMHil extends JVSMain {
    private Image image;

    private final VSString host = new VSString("127.0.0.1");
    private final VSInteger port = new VSInteger(19102);
    private final VSInteger pollMs = new VSInteger(150);

    private VSBoolean inManual;
    private VSBoolean inRun;
    private VSBoolean inReset;
    private VSBoolean inTimer;
    private VSBoolean inP30;
    private VSBoolean inP31;
    private VSDouble inOut34;
    private VSDouble inOut35;
    private VSDouble inSetupTemp;
    private VSDouble inTempOffset;

    private static final String NO_CONNECTION = "Now Loading...";
    private static final int STATUS_TEXT = 2;

    private final HilBridge bridge = new HilBridge()
            .output(0, "temp_f", 74.5)
            .output(1, "heater_on", false)
            .output(STATUS_TEXT, "status_text", NO_CONNECTION)
            .connected(3)
            .output(4, "temp_v", 2.125)
            .output(5, "out34_v", 0.0)
            .output(6, "out35_v", 0.0)
            .input("mode", "string").input("p30", "bool").input("p31", "bool")
            .input("out34", "float").input("out35", "float")
            .input("setup_temp_f", "float").input("temp_offset_f", "float");

    public void onDispose() {
        stop();
        if (image != null) {
            image.flush();
            image = null;
        }
    }

    public void paint(java.awt.Graphics g) {
        if (image != null) {
            drawImageCentred(g, image);
        }
    }

    public void init() {
        initPins(0, 7, 0, 10);
        setSize(96, 130);
        initPinVisibility(false, true, false, true);
        image = element.jLoadImage(element.jGetSourcePath() + "icon.png");

        // Outputs (right side: 0..6)
        setPin(0, ExternalIF.C_DOUBLE, element.PIN_OUTPUT);
        setPin(1, ExternalIF.C_BOOLEAN, element.PIN_OUTPUT);
        setPin(2, ExternalIF.C_STRING, element.PIN_OUTPUT);
        setPin(3, ExternalIF.C_BOOLEAN, element.PIN_OUTPUT);
        setPin(4, ExternalIF.C_DOUBLE, element.PIN_OUTPUT);
        setPin(5, ExternalIF.C_DOUBLE, element.PIN_OUTPUT);
        setPin(6, ExternalIF.C_DOUBLE, element.PIN_OUTPUT);

        // Inputs (left side: 7..16)
        setPin(7, ExternalIF.C_BOOLEAN, element.PIN_INPUT);
        setPin(8, ExternalIF.C_BOOLEAN, element.PIN_INPUT);
        setPin(9, ExternalIF.C_BOOLEAN, element.PIN_INPUT);
        setPin(10, ExternalIF.C_BOOLEAN, element.PIN_INPUT);
        setPin(11, ExternalIF.C_BOOLEAN, element.PIN_INPUT);
        setPin(12, ExternalIF.C_BOOLEAN, element.PIN_INPUT);
        setPin(13, ExternalIF.C_DOUBLE, element.PIN_INPUT);
        setPin(14, ExternalIF.C_DOUBLE, element.PIN_INPUT);
        setPin(15, ExternalIF.C_DOUBLE, element.PIN_INPUT);
        setPin(16, ExternalIF.C_DOUBLE, element.PIN_INPUT);

        element.jSetPinDescription(0, "Current Temp (F)");
        element.jSetPinDescription(1, "Heater On");
        element.jSetPinDescription(2, "Status Text");
        element.jSetPinDescription(3, "Connected");
        element.jSetPinDescription(4, "TEMP_V (V)");
        element.jSetPinDescription(5, "OUT34_V (V)");
        element.jSetPinDescription(6, "OUT35_V (V)");

        element.jSetPinDescription(7, "Manual");
        element.jSetPinDescription(8, "Run");
        element.jSetPinDescription(9, "Reset");
        element.jSetPinDescription(10, "Timer");
        element.jSetPinDescription(11, "P3.0");
        element.jSetPinDescription(12, "P3.1");
        element.jSetPinDescription(13, "OUT 34 (%)");
        element.jSetPinDescription(14, "OUT 35 (%)");
        element.jSetPinDescription(15, "Setup Temp (F)");
        element.jSetPinDescription(16, "Temp Offset (F)");

        setName("PyVSM HIL Bridge");
    }

    public void setPropertyEditor() {
        element.jAddPEItem("Host", host, 0, 0);
        element.jAddPEItem("Port", port, 1, 65535);
        element.jAddPEItem("Poll Interval (ms)", pollMs, 20, 5000);
    }

    public void loadFromStream(FileInputStream fis) {
        host.loadFromStream(fis);
        port.loadFromStream(fis);
        pollMs.loadFromStream(fis);
    }

    public void saveToStream(FileOutputStream fos) {
        host.saveToStream(fos);
        port.saveToStream(fos);
        pollMs.saveToStream(fos);
    }

    public void initInputPins() {
        inManual = (VSBoolean) element.getPinInputReference(7);
        inRun = (VSBoolean) element.getPinInputReference(8);
        inReset = (VSBoolean) element.getPinInputReference(9);
        inTimer = (VSBoolean) element.getPinInputReference(10);
        inP30 = (VSBoolean) element.getPinInputReference(11);
        inP31 = (VSBoolean) element.getPinInputReference(12);
        inOut34 = (VSDouble) element.getPinInputReference(13);
        inOut35 = (VSDouble) element.getPinInputReference(14);
        inSetupTemp = (VSDouble) element.getPinInputReference(15);
        inTempOffset = (VSDouble) element.getPinInputReference(16);

        if (inManual == null) inManual = new VSBoolean(false);
        if (inRun == null) inRun = new VSBoolean(false);
        if (inReset == null) inReset = new VSBoolean(false);
        if (inTimer == null) inTimer = new VSBoolean(false);
        if (inP30 == null) inP30 = new VSBoolean(false);
        if (inP31 == null) inP31 = new VSBoolean(false);
        if (inOut34 == null) inOut34 = new VSDouble(30.0);
        if (inOut35 == null) inOut35 = new VSDouble(30.0);
        if (inSetupTemp == null) inSetupTemp = new VSDouble(78.0);
        if (inTempOffset == null) inTempOffset = new VSDouble(0.0);
    }

    public void initOutputPins() {
        bridge.initOutputPins(element);
    }

    public void process() {
        if (inManual.isChanged() && inManual.getValue()) bridge.write("mode", "MANUAL");
        if (inRun.isChanged() && inRun.getValue()) bridge.write("mode", "RUN");
        if (inReset.isChanged() && inReset.getValue()) bridge.write("mode", "RESET");
        if (inTimer.isChanged() && inTimer.getValue()) bridge.write("mode", "TIMER");
        if (inP30.isChanged()) bridge.write("p30", inP30.getValue());
        if (inP31.isChanged()) bridge.write("p31", inP31.getValue());
        if (inOut34.isChanged()) bridge.write("out34", inOut34.getValue());
        if (inOut35.isChanged()) bridge.write("out35", inOut35.getValue());
        if (inSetupTemp.isChanged()) bridge.write("setup_temp_f", inSetupTemp.getValue());
        if (inTempOffset.isChanged()) bridge.write("temp_offset_f", inTempOffset.getValue());
    }

    public void start() {
        bridge.start(element, host.getValue(), port.getValue(), pollMs.getValue());
        bridge.write("mode", "MANUAL");
        bridge.write("p30", false);
        bridge.write("p31", false);
        bridge.write("out34", 30.0);
        bridge.write("out35", 30.0);
        bridge.write("setup_temp_f", 78.0);
        bridge.write("temp_offset_f", 0.0);
        bridge.open();
    }

    public void stop() {
        bridge.stop();
    }

    public void processClock() {
        boolean before = bridge.isConnected();
        bridge.processClock(element);
        if (before && !bridge.isConnected()) {
            ((VSString) bridge.getOutput(STATUS_TEXT)).setValue(NO_CONNECTION);
            element.notifyPin(STATUS_TEXT);
        }
    }
}
