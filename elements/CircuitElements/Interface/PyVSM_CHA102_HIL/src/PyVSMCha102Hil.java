import VisualLogic.*;
import VisualLogic.variables.*;
import java.awt.*;
import java.io.*;
import com.github.mylibrelab.board.HilBridge;
import tools.*;

/** The CHA-102WR simulated by PyVSM. New diagrams should use the element Board. */
public class PyVSMCha102Hil extends JVSMain {
    private Image image;

    private final VSString host = new VSString("127.0.0.1");
    private final VSInteger port = new VSInteger(19104);
    private final VSInteger pollMs = new VSInteger(120);

    // 8 Outputs to CHA102_HMI (pins 0..7)
    private final HilBridge bridge = new HilBridge()
            .output(0, "inputs_mask", 0)
            .output(1, "outputs_mask", 0x10)
            .output(2, "ok_count", 4000)
            .output(3, "ng_count", 4000)
            .output(4, "total_count", 3645)
            .output(5, "process_pct", 2.0)
            .output(6, "alarm", false)
            .connected(7)
            .input("running", "bool").input("mode_high", "bool")
            .input("time_limit_pct", "float").input("high_limit_pct", "float")
            .input("inputs_mask", "int").input("ack_alarm", "bool");

    // 6 Inputs from CHA102_HMI (pins 8..13)
    private VSBoolean inRunning;
    private VSBoolean inModeHigh;
    private VSDouble inTimeLimit;
    private VSDouble inHighLimit;
    private VSInteger inInputsMask;
    private VSBoolean inResetAck;

    private boolean desiredRunning;
    private boolean desiredModeHigh;
    private double desiredTimeLimit;
    private double desiredHighLimit;
    private int desiredInputsMask;

    public void paint(Graphics g) {
        if (image != null) {
            drawImageCentred(g, image);
        }
    }

    public void init() {
        initPins(0, 8, 0, 6);
        setSize(86, 120);
        initPinVisibility(false, true, false, true);
        image = element.jLoadImage(element.jGetSourcePath() + "icon.png");

        setPin(0, ExternalIF.C_INTEGER, element.PIN_OUTPUT);
        setPin(1, ExternalIF.C_INTEGER, element.PIN_OUTPUT);
        setPin(2, ExternalIF.C_INTEGER, element.PIN_OUTPUT);
        setPin(3, ExternalIF.C_INTEGER, element.PIN_OUTPUT);
        setPin(4, ExternalIF.C_INTEGER, element.PIN_OUTPUT);
        setPin(5, ExternalIF.C_DOUBLE, element.PIN_OUTPUT);
        setPin(6, ExternalIF.C_BOOLEAN, element.PIN_OUTPUT);
        setPin(7, ExternalIF.C_BOOLEAN, element.PIN_OUTPUT);

        setPin(8, ExternalIF.C_BOOLEAN, element.PIN_INPUT);
        setPin(9, ExternalIF.C_BOOLEAN, element.PIN_INPUT);
        setPin(10, ExternalIF.C_DOUBLE, element.PIN_INPUT);
        setPin(11, ExternalIF.C_DOUBLE, element.PIN_INPUT);
        setPin(12, ExternalIF.C_INTEGER, element.PIN_INPUT);
        setPin(13, ExternalIF.C_BOOLEAN, element.PIN_INPUT);

        element.jSetPinDescription(0, "Inputs FB");
        element.jSetPinDescription(1, "Outputs Mask");
        element.jSetPinDescription(2, "OK Count");
        element.jSetPinDescription(3, "NG Count");
        element.jSetPinDescription(4, "Total Count");
        element.jSetPinDescription(5, "Process (%)");
        element.jSetPinDescription(6, "Alarm");
        element.jSetPinDescription(7, "Connected");

        element.jSetPinDescription(8, "Running");
        element.jSetPinDescription(9, "Mode High");
        element.jSetPinDescription(10, "Time Limit (%)");
        element.jSetPinDescription(11, "High Limit (%)");
        element.jSetPinDescription(12, "Inputs Mask");
        element.jSetPinDescription(13, "Reset/Ack");

        setName("PyVSM CHA-102WR HIL");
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
        inRunning = (VSBoolean) element.getPinInputReference(8);
        inModeHigh = (VSBoolean) element.getPinInputReference(9);
        inTimeLimit = (VSDouble) element.getPinInputReference(10);
        inHighLimit = (VSDouble) element.getPinInputReference(11);
        inInputsMask = (VSInteger) element.getPinInputReference(12);
        inResetAck = (VSBoolean) element.getPinInputReference(13);
    }

    public void initOutputPins() {
        bridge.initOutputPins(element);
    }

    public void start() {
        desiredRunning = false;
        desiredModeHigh = true;
        desiredTimeLimit = 8.0;
        desiredHighLimit = 5.1;
        desiredInputsMask = 0;
        bridge.start(element, host.getValue(), port.getValue(), Math.max(40, pollMs.getValue()));
        bridge.write("running", desiredRunning);
        bridge.write("mode_high", desiredModeHigh);
        bridge.write("time_limit_pct", desiredTimeLimit);
        bridge.write("high_limit_pct", desiredHighLimit);
        bridge.write("inputs_mask", desiredInputsMask);
        bridge.open();
    }

    public void stop() {
        bridge.stop();
    }

    public void process() {
        boolean run = inRunning != null && inRunning.getValue();
        boolean high = inModeHigh == null || inModeHigh.getValue();
        double tl = inTimeLimit != null ? inTimeLimit.getValue() : 8.0;
        double hl = inHighLimit != null ? inHighLimit.getValue() : 5.1;
        int inM = inInputsMask != null ? (inInputsMask.getValue() & 0x7F) : 0;

        if (run != desiredRunning) {
            desiredRunning = run;
            bridge.write("running", run);
        }
        if (high != desiredModeHigh) {
            desiredModeHigh = high;
            bridge.write("mode_high", high);
        }
        if (Math.abs(tl - desiredTimeLimit) > 0.01) {
            desiredTimeLimit = tl;
            bridge.write("time_limit_pct", tl);
        }
        if (Math.abs(hl - desiredHighLimit) > 0.01) {
            desiredHighLimit = hl;
            bridge.write("high_limit_pct", hl);
        }
        if (inM != desiredInputsMask) {
            desiredInputsMask = inM;
            bridge.write("inputs_mask", inM);
        }
        if (inResetAck != null && inResetAck.getValue()) {
            bridge.write("ack_alarm", true);
            bridge.write("ack_alarm", false);
        }
    }

    public void processClock() {
        bridge.processClock(element);
    }
}
