import VisualLogic.*;
import VisualLogic.variables.*;
import java.awt.*;
import tools.*;

public class CHA102Hmi extends JVSMain {
    private Image image;
    private ExternalIF panelElement;

    // 6 Outputs to PyVSM_CHA102_HIL (pins 0..5)
    private final VSBoolean outRunning = new VSBoolean(false);
    private final VSBoolean outModeHigh = new VSBoolean(true);
    private final VSDouble outTimeLimit = new VSDouble(8.0);
    private final VSDouble outHighLimit = new VSDouble(5.1);
    private final VSInteger outInputsMask = new VSInteger(0);
    private final VSBoolean outResetAck = new VSBoolean(false);

    // 8 Inputs from PyVSM_CHA102_HIL (pins 6..13)
    private VSInteger inInputsMaskFb;
    private VSInteger inOutputsMask;
    private VSInteger inOkCount;
    private VSInteger inNgCount;
    private VSInteger inTotalCount;
    private VSDouble inProcessPct;
    private VSBoolean inAlarm;
    private VSBoolean inConnected;

    private int lastInMaskFb = -1;
    private int lastOutMask = -1;
    private int lastOk = -1;
    private int lastNg = -1;
    private int lastTotal = -1;
    private double lastProc = Double.NaN;
    private boolean lastAlarm = false;
    private boolean lastConn = false;

    public void paint(Graphics g) {
        if (image != null) {
            drawImageCentred(g, image);
        }
    }

    public void init() {
        initPins(0, 6, 0, 8);
        setSize(86, 120);
        initPinVisibility(false, true, false, true);
        image = element.jLoadImage(element.jGetSourcePath() + "icon.png");

        setPin(0, ExternalIF.C_BOOLEAN, element.PIN_OUTPUT);
        setPin(1, ExternalIF.C_BOOLEAN, element.PIN_OUTPUT);
        setPin(2, ExternalIF.C_DOUBLE, element.PIN_OUTPUT);
        setPin(3, ExternalIF.C_DOUBLE, element.PIN_OUTPUT);
        setPin(4, ExternalIF.C_INTEGER, element.PIN_OUTPUT);
        setPin(5, ExternalIF.C_BOOLEAN, element.PIN_OUTPUT);

        setPin(6, ExternalIF.C_INTEGER, element.PIN_INPUT);
        setPin(7, ExternalIF.C_INTEGER, element.PIN_INPUT);
        setPin(8, ExternalIF.C_INTEGER, element.PIN_INPUT);
        setPin(9, ExternalIF.C_INTEGER, element.PIN_INPUT);
        setPin(10, ExternalIF.C_INTEGER, element.PIN_INPUT);
        setPin(11, ExternalIF.C_DOUBLE, element.PIN_INPUT);
        setPin(12, ExternalIF.C_BOOLEAN, element.PIN_INPUT);
        setPin(13, ExternalIF.C_BOOLEAN, element.PIN_INPUT);

        element.jSetPinDescription(0, "Running");
        element.jSetPinDescription(1, "Mode High");
        element.jSetPinDescription(2, "Time Limit (%)");
        element.jSetPinDescription(3, "High Limit (%)");
        element.jSetPinDescription(4, "Inputs Mask");
        element.jSetPinDescription(5, "Reset/Ack");

        element.jSetPinDescription(6, "Inputs FB");
        element.jSetPinDescription(7, "Outputs Mask");
        element.jSetPinDescription(8, "OK Count");
        element.jSetPinDescription(9, "NG Count");
        element.jSetPinDescription(10, "Total Count");
        element.jSetPinDescription(11, "Process (%)");
        element.jSetPinDescription(12, "Alarm");
        element.jSetPinDescription(13, "Connected");

        setName("CHA-102WR HMI");
    }

    public void initInputPins() {
        inInputsMaskFb = (VSInteger) element.getPinInputReference(6);
        inOutputsMask = (VSInteger) element.getPinInputReference(7);
        inOkCount = (VSInteger) element.getPinInputReference(8);
        inNgCount = (VSInteger) element.getPinInputReference(9);
        inTotalCount = (VSInteger) element.getPinInputReference(10);
        inProcessPct = (VSDouble) element.getPinInputReference(11);
        inAlarm = (VSBoolean) element.getPinInputReference(12);
        inConnected = (VSBoolean) element.getPinInputReference(13);

        if (inInputsMaskFb == null) inInputsMaskFb = new VSInteger(0);
        if (inOutputsMask == null) inOutputsMask = new VSInteger(0x10);
        if (inOkCount == null) inOkCount = new VSInteger(4000);
        if (inNgCount == null) inNgCount = new VSInteger(4000);
        if (inTotalCount == null) inTotalCount = new VSInteger(3645);
        if (inProcessPct == null) inProcessPct = new VSDouble(2.0);
        if (inAlarm == null) inAlarm = new VSBoolean(false);
        if (inConnected == null) inConnected = new VSBoolean(false);
    }

    public void initOutputPins() {
        element.setPinOutputReference(0, outRunning);
        element.setPinOutputReference(1, outModeHigh);
        element.setPinOutputReference(2, outTimeLimit);
        element.setPinOutputReference(3, outHighLimit);
        element.setPinOutputReference(4, outInputsMask);
        element.setPinOutputReference(5, outResetAck);
    }

    public void start() {
        panelElement = element.getPanelElement();
        outRunning.setValue(false);
        outModeHigh.setValue(true);
        outTimeLimit.setValue(8.0);
        outHighLimit.setValue(5.1);
        outInputsMask.setValue(0);
        outResetAck.setValue(false);
        for (int i = 0; i < 6; i++) {
            element.notifyPin(i);
        }
        lastInMaskFb = -1;
        lastOutMask = -1;
        lastOk = -1;
        lastNg = -1;
        lastTotal = -1;
        lastProc = Double.NaN;
    }

    public void changePin(int pinIndex, Object value) {
        if (value == null) return;
        switch (pinIndex) {
            case 0: outRunning.setValue(((VSBoolean) value).getValue()); outRunning.setChanged(true); element.notifyPin(0); break;
            case 1: outModeHigh.setValue(((VSBoolean) value).getValue()); outModeHigh.setChanged(true); element.notifyPin(1); break;
            case 2: outTimeLimit.setValue(((VSDouble) value).getValue()); outTimeLimit.setChanged(true); element.notifyPin(2); break;
            case 3: outHighLimit.setValue(((VSDouble) value).getValue()); outHighLimit.setChanged(true); element.notifyPin(3); break;
            case 4: outInputsMask.setValue(((VSInteger) value).getValue()); outInputsMask.setChanged(true); element.notifyPin(4); break;
            case 5: outResetAck.setValue(((VSBoolean) value).getValue()); outResetAck.setChanged(true); element.notifyPin(5); break;
            default: break;
        }
    }

    public void process() {
        if (panelElement == null) {
            panelElement = element.getPanelElement();
        }
        if (panelElement == null) return;

        int inFb = inInputsMaskFb != null ? inInputsMaskFb.getValue() : 0;
        int outM = inOutputsMask != null ? inOutputsMask.getValue() : 0;
        int ok = inOkCount != null ? inOkCount.getValue() : 4000;
        int ng = inNgCount != null ? inNgCount.getValue() : 4000;
        int tot = inTotalCount != null ? inTotalCount.getValue() : 3645;
        double proc = inProcessPct != null ? inProcessPct.getValue() : 2.0;
        boolean al = inAlarm != null && inAlarm.getValue();
        boolean conn = inConnected != null && inConnected.getValue();

        if (inFb != lastInMaskFb) { lastInMaskFb = inFb; panelElement.jProcessPanel(0, 0.0, Integer.valueOf(inFb)); }
        if (outM != lastOutMask) { lastOutMask = outM; panelElement.jProcessPanel(1, 0.0, Integer.valueOf(outM)); }
        if (ok != lastOk) { lastOk = ok; panelElement.jProcessPanel(2, 0.0, Integer.valueOf(ok)); }
        if (ng != lastNg) { lastNg = ng; panelElement.jProcessPanel(3, 0.0, Integer.valueOf(ng)); }
        if (tot != lastTotal) { lastTotal = tot; panelElement.jProcessPanel(4, 0.0, Integer.valueOf(tot)); }
        if (Double.isNaN(lastProc) || Math.abs(proc - lastProc) >= 0.05) { lastProc = proc; panelElement.jProcessPanel(5, proc, null); }
        if (al != lastAlarm) { lastAlarm = al; panelElement.jProcessPanel(6, al ? 1.0 : 0.0, null); }
        if (conn != lastConn) { lastConn = conn; panelElement.jProcessPanel(7, conn ? 1.0 : 0.0, null); }
    }
}
