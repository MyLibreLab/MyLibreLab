import VisualLogic.*;
import VisualLogic.variables.*;
import java.awt.*;
import java.io.*;
import java.net.*;
import org.json.JSONObject;
import tools.*;

public class PyVSMCha102Hil extends JVSMain {
    private Image image;

    private final VSString host = new VSString("127.0.0.1");
    private final VSInteger port = new VSInteger(19104);
    private final VSInteger pollMs = new VSInteger(120);

    // 8 Outputs to CHA102_HMI (pins 0..7)
    private final VSInteger outInputsFb = new VSInteger(0);
    private final VSInteger outOutputsMask = new VSInteger(0x10);
    private final VSInteger outOkCount = new VSInteger(4000);
    private final VSInteger outNgCount = new VSInteger(4000);
    private final VSInteger outTotalCount = new VSInteger(3645);
    private final VSDouble outProcessPct = new VSDouble(2.0);
    private final VSBoolean outAlarm = new VSBoolean(false);
    private final VSBoolean outConnected = new VSBoolean(false);

    // 6 Inputs from CHA102_HMI (pins 8..13)
    private VSBoolean inRunning;
    private VSBoolean inModeHigh;
    private VSDouble inTimeLimit;
    private VSDouble inHighLimit;
    private VSInteger inInputsMask;
    private VSBoolean inResetAck;

    private volatile boolean runningWorker = false;
    private Thread workerThread;
    private volatile boolean dirty = true;
    private volatile boolean pendingResetAck = false;
    private volatile boolean desiredRunning = false;
    private volatile boolean desiredModeHigh = true;
    private volatile double desiredTimeLimit = 8.0;
    private volatile double desiredHighLimit = 5.1;
    private volatile int desiredInputsMask = 0;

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
        element.setPinOutputReference(0, outInputsFb);
        element.setPinOutputReference(1, outOutputsMask);
        element.setPinOutputReference(2, outOkCount);
        element.setPinOutputReference(3, outNgCount);
        element.setPinOutputReference(4, outTotalCount);
        element.setPinOutputReference(5, outProcessPct);
        element.setPinOutputReference(6, outAlarm);
        element.setPinOutputReference(7, outConnected);
    }

    public void start() {
        dirty = true;
        pendingResetAck = false;
        runningWorker = true;
        workerThread = new Thread(this::ioLoop, "PyVSM-CHA102-HIL-Client");
        workerThread.setDaemon(true);
        workerThread.start();
    }

    public void stop() {
        runningWorker = false;
        if (workerThread != null) {
            workerThread.interrupt();
        }
    }

    public void process() {
        boolean run = inRunning != null && inRunning.getValue();
        boolean high = inModeHigh == null || inModeHigh.getValue();
        double tl = inTimeLimit != null ? inTimeLimit.getValue() : 8.0;
        double hl = inHighLimit != null ? inHighLimit.getValue() : 5.1;
        int inM = inInputsMask != null ? (inInputsMask.getValue() & 0x7F) : 0;
        boolean rst = inResetAck != null && inResetAck.getValue();

        if (run != desiredRunning || high != desiredModeHigh
                || Math.abs(tl - desiredTimeLimit) > 0.01
                || Math.abs(hl - desiredHighLimit) > 0.01
                || inM != desiredInputsMask || rst) {
            desiredRunning = run;
            desiredModeHigh = high;
            desiredTimeLimit = tl;
            desiredHighLimit = hl;
            desiredInputsMask = inM;
            if (rst) {
                pendingResetAck = true;
            }
            dirty = true;
        }
    }

    private void ioLoop() {
        while (runningWorker) {
            Socket sock = null;
            try {
                sock = new Socket();
                sock.connect(new InetSocketAddress(host.getValue(), port.getValue()), 1500);
                sock.setSoTimeout(2500);
                BufferedWriter out = new BufferedWriter(new OutputStreamWriter(sock.getOutputStream(), "UTF-8"));
                BufferedReader in = new BufferedReader(new InputStreamReader(sock.getInputStream(), "UTF-8"));

                while (runningWorker && !sock.isClosed()) {
                    JSONObject req = new JSONObject();
                    if (dirty) {
                        dirty = false;
                        req.put("cmd", "update");
                        req.put("running", desiredRunning);
                        req.put("mode_high", desiredModeHigh);
                        req.put("time_limit_pct", desiredTimeLimit);
                        req.put("high_limit_pct", desiredHighLimit);
                        req.put("inputs_mask", desiredInputsMask);
                        if (pendingResetAck) {
                            pendingResetAck = false;
                            req.put("ack_alarm", true);
                        }
                    } else {
                        req.put("cmd", "state");
                    }
                    out.write(req.toString());
                    out.write("\n");
                    out.flush();

                    String line = in.readLine();
                    if (line == null) break;
                    JSONObject st = new JSONObject(line);
                    if (st.optBoolean("ok", false)) {
                        outInputsFb.setValue(st.optInt("inputs_mask", 0));
                        outOutputsMask.setValue(st.optInt("outputs_mask", 0));
                        outOkCount.setValue(st.optInt("ok_count", 4000));
                        outNgCount.setValue(st.optInt("ng_count", 4000));
                        outTotalCount.setValue(st.optInt("total_count", 3645));
                        outProcessPct.setValue(st.optDouble("process_pct", 2.0));
                        outAlarm.setValue(st.optBoolean("alarm", false));
                        outConnected.setValue(true);
                        for (int i = 0; i < 8; i++) {
                            element.notifyPin(i);
                        }
                    }
                    Thread.sleep(Math.max(40, pollMs.getValue()));
                }
            } catch (InterruptedException ie) {
                break;
            } catch (Exception ex) {
                outConnected.setValue(false);
                element.notifyPin(7);
                try {
                    Thread.sleep(500);
                } catch (InterruptedException ie2) {
                    break;
                }
            } finally {
                if (sock != null) {
                    try { sock.close(); } catch (IOException ignored) {}
                }
            }
        }
    }
}
