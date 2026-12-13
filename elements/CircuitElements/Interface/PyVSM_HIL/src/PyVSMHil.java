import VisualLogic.*;
import VisualLogic.variables.*;
import java.awt.*;
import java.io.*;
import java.net.*;
import org.json.JSONObject;
import tools.*;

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

    private final VSDouble outCurrentTemp = new VSDouble(74.5);
    private final VSBoolean outHeaterOn = new VSBoolean(false);
    private final VSString outStatusText = new VSString("Now Loading...");
    private final VSBoolean outConnected = new VSBoolean(false);
    private final VSDouble outTempV = new VSDouble(2.125);
    private final VSDouble outOut34V = new VSDouble(0.0);
    private final VSDouble outOut35V = new VSDouble(0.0);

    private volatile boolean running = false;
    private volatile boolean dirty = true;
    private volatile String pendingMode = "MANUAL";
    private volatile boolean pendingP30 = false;
    private volatile boolean pendingP31 = false;
    private volatile double pendingOut34 = 30.0;
    private volatile double pendingOut35 = 30.0;
    private volatile double pendingSetupTemp = 78.0;
    private volatile double pendingTempOffset = 0.0;
    private Thread worker;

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
        element.setPinOutputReference(0, outCurrentTemp);
        element.setPinOutputReference(1, outHeaterOn);
        element.setPinOutputReference(2, outStatusText);
        element.setPinOutputReference(3, outConnected);
        element.setPinOutputReference(4, outTempV);
        element.setPinOutputReference(5, outOut34V);
        element.setPinOutputReference(6, outOut35V);
    }

    public void process() {
        boolean any = false;
        if (inManual.isChanged() && inManual.getValue()) { pendingMode = "MANUAL"; any = true; }
        if (inRun.isChanged() && inRun.getValue()) { pendingMode = "RUN"; any = true; }
        if (inReset.isChanged() && inReset.getValue()) { pendingMode = "RESET"; any = true; }
        if (inTimer.isChanged() && inTimer.getValue()) { pendingMode = "TIMER"; any = true; }
        if (inP30.isChanged()) { pendingP30 = inP30.getValue(); any = true; }
        if (inP31.isChanged()) { pendingP31 = inP31.getValue(); any = true; }
        if (inOut34.isChanged()) { pendingOut34 = inOut34.getValue(); any = true; }
        if (inOut35.isChanged()) { pendingOut35 = inOut35.getValue(); any = true; }
        if (inSetupTemp.isChanged()) { pendingSetupTemp = inSetupTemp.getValue(); any = true; }
        if (inTempOffset.isChanged()) { pendingTempOffset = inTempOffset.getValue(); any = true; }
        if (any) {
            dirty = true;
        }
    }

    public void start() {
        running = true;
        dirty = true;
        worker = new Thread(this::pollLoop, "PyVSM-HIL-Bridge");
        worker.setDaemon(true);
        worker.start();
    }

    public void stop() {
        running = false;
        if (worker != null) {
            worker.interrupt();
            worker = null;
        }
    }

    private void pollLoop() {
        while (running) {
            try (Socket sock = new Socket()) {
                sock.connect(new InetSocketAddress(host.getValue(), port.getValue()), 1500);
                sock.setSoTimeout(3000);
                BufferedReader in = new BufferedReader(new InputStreamReader(sock.getInputStream(), "UTF-8"));
                BufferedWriter out = new BufferedWriter(new OutputStreamWriter(sock.getOutputStream(), "UTF-8"));
                publishConnected(true);
                while (running && !sock.isClosed()) {
                    JSONObject req = new JSONObject();
                    if (dirty) {
                        dirty = false;
                        req.put("cmd", "update");
                        req.put("mode", pendingMode);
                        req.put("p30", pendingP30);
                        req.put("p31", pendingP31);
                        req.put("out34", pendingOut34);
                        req.put("out35", pendingOut35);
                        req.put("setup_temp_f", pendingSetupTemp);
                        req.put("temp_offset_f", pendingTempOffset);
                    } else {
                        req.put("cmd", "state");
                    }
                    out.write(req.toString());
                    out.write('\n');
                    out.flush();
                    String respLine = in.readLine();
                    if (respLine == null) {
                        break;
                    }
                    applyTelemetry(new JSONObject(respLine));
                    Thread.sleep(Math.max(20, pollMs.getValue()));
                }
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                break;
            } catch (Exception ex) {
                publishConnected(false);
                try {
                    Thread.sleep(500);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
        publishConnected(false);
    }

    private void publishConnected(boolean conn) {
        if (outConnected.getValue() != conn) {
            outConnected.setValue(conn);
            outConnected.setChanged(true);
            element.notifyPin(3);
            if (!conn) {
                outStatusText.setValue("Now Loading...");
                outStatusText.setChanged(true);
                element.notifyPin(2);
            }
        }
    }

    private void applyTelemetry(JSONObject obj) {
        if (!obj.optBoolean("ok", false)) return;
        double tempF = obj.optDouble("temp_f", outCurrentTemp.getValue());
        boolean heat = obj.optBoolean("heater_on", false);
        String status = obj.optString("status_text", "Now Loading...");
        double tv = obj.optDouble("temp_v", 0.0);
        double o34v = obj.optDouble("out34_v", 0.0);
        double o35v = obj.optDouble("out35_v", 0.0);

        outCurrentTemp.setValue(tempF); outCurrentTemp.setChanged(true); element.notifyPin(0);
        outHeaterOn.setValue(heat); outHeaterOn.setChanged(true); element.notifyPin(1);
        outStatusText.setValue(status); outStatusText.setChanged(true); element.notifyPin(2);
        outTempV.setValue(tv); outTempV.setChanged(true); element.notifyPin(4);
        outOut34V.setValue(o34v); outOut34V.setChanged(true); element.notifyPin(5);
        outOut35V.setValue(o35v); outOut35V.setChanged(true); element.notifyPin(6);
    }
}
