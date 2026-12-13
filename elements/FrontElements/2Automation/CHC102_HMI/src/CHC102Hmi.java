import VisualLogic.*;
import VisualLogic.variables.*;
import java.awt.*;
import tools.*;

public class CHC102Hmi extends JVSMain {
    private Image image;
    private ExternalIF panelElement;

    private final VSBoolean outManual = new VSBoolean(false);
    private final VSBoolean outRun = new VSBoolean(false);
    private final VSBoolean outReset = new VSBoolean(false);
    private final VSBoolean outTimer = new VSBoolean(false);
    private final VSBoolean outP30 = new VSBoolean(false);
    private final VSBoolean outP31 = new VSBoolean(false);
    private final VSDouble outOut34 = new VSDouble(30.0);
    private final VSDouble outOut35 = new VSDouble(30.0);
    private final VSDouble outSetupTemp = new VSDouble(78.0);
    private final VSDouble outTempOffset = new VSDouble(0.0);

    private VSDouble inCurrentTemp;
    private VSBoolean inHeaterOn;
    private VSString inStatusText;
    private VSBoolean inConnected;

    public void onDispose() {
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
        initPins(0, 10, 0, 4);
        setSize(86, 130);
        initPinVisibility(false, true, false, true);
        image = element.jLoadImage(element.jGetSourcePath() + "icon.png");

        setPin(0, ExternalIF.C_BOOLEAN, element.PIN_OUTPUT);
        setPin(1, ExternalIF.C_BOOLEAN, element.PIN_OUTPUT);
        setPin(2, ExternalIF.C_BOOLEAN, element.PIN_OUTPUT);
        setPin(3, ExternalIF.C_BOOLEAN, element.PIN_OUTPUT);
        setPin(4, ExternalIF.C_BOOLEAN, element.PIN_OUTPUT);
        setPin(5, ExternalIF.C_BOOLEAN, element.PIN_OUTPUT);
        setPin(6, ExternalIF.C_DOUBLE, element.PIN_OUTPUT);
        setPin(7, ExternalIF.C_DOUBLE, element.PIN_OUTPUT);
        setPin(8, ExternalIF.C_DOUBLE, element.PIN_OUTPUT);
        setPin(9, ExternalIF.C_DOUBLE, element.PIN_OUTPUT);

        setPin(10, ExternalIF.C_DOUBLE, element.PIN_INPUT);
        setPin(11, ExternalIF.C_BOOLEAN, element.PIN_INPUT);
        setPin(12, ExternalIF.C_STRING, element.PIN_INPUT);
        setPin(13, ExternalIF.C_BOOLEAN, element.PIN_INPUT);

        element.jSetPinDescription(0, "Manual");
        element.jSetPinDescription(1, "Run");
        element.jSetPinDescription(2, "Reset");
        element.jSetPinDescription(3, "Timer");
        element.jSetPinDescription(4, "P3.0");
        element.jSetPinDescription(5, "P3.1");
        element.jSetPinDescription(6, "OUT 34 (%)");
        element.jSetPinDescription(7, "OUT 35 (%)");
        element.jSetPinDescription(8, "Setup Temp (F)");
        element.jSetPinDescription(9, "Temp Offset (F)");
        element.jSetPinDescription(10, "Current Temp (F)");
        element.jSetPinDescription(11, "Heater On");
        element.jSetPinDescription(12, "Status Text");
        element.jSetPinDescription(13, "Connected");

        setName("CHC-102WR HMI");
    }

    public void initInputPins() {
        inCurrentTemp = (VSDouble) element.getPinInputReference(10);
        inHeaterOn = (VSBoolean) element.getPinInputReference(11);
        inStatusText = (VSString) element.getPinInputReference(12);
        inConnected = (VSBoolean) element.getPinInputReference(13);

        if (inCurrentTemp == null) inCurrentTemp = new VSDouble(74.5);
        if (inHeaterOn == null) inHeaterOn = new VSBoolean(false);
        if (inStatusText == null) inStatusText = new VSString("Now Loading...");
        if (inConnected == null) inConnected = new VSBoolean(false);
    }

    public void initOutputPins() {
        element.setPinOutputReference(0, outManual);
        element.setPinOutputReference(1, outRun);
        element.setPinOutputReference(2, outReset);
        element.setPinOutputReference(3, outTimer);
        element.setPinOutputReference(4, outP30);
        element.setPinOutputReference(5, outP31);
        element.setPinOutputReference(6, outOut34);
        element.setPinOutputReference(7, outOut35);
        element.setPinOutputReference(8, outSetupTemp);
        element.setPinOutputReference(9, outTempOffset);
    }

    public void start() {
        panelElement = element.getPanelElement();
        for (int i = 0; i <= 9; i++) {
            element.notifyPin(i);
        }
    }

    public void changePin(int pinIndex, Object value) {
        if (value == null) return;
        switch (pinIndex) {
            case 0: outManual.setValue(((VSBoolean) value).getValue()); outManual.setChanged(true); element.notifyPin(0); break;
            case 1: outRun.setValue(((VSBoolean) value).getValue()); outRun.setChanged(true); element.notifyPin(1); break;
            case 2: outReset.setValue(((VSBoolean) value).getValue()); outReset.setChanged(true); element.notifyPin(2); break;
            case 3: outTimer.setValue(((VSBoolean) value).getValue()); outTimer.setChanged(true); element.notifyPin(3); break;
            case 4: outP30.setValue(((VSBoolean) value).getValue()); outP30.setChanged(true); element.notifyPin(4); break;
            case 5: outP31.setValue(((VSBoolean) value).getValue()); outP31.setChanged(true); element.notifyPin(5); break;
            case 6: outOut34.setValue(((VSDouble) value).getValue()); outOut34.setChanged(true); element.notifyPin(6); break;
            case 7: outOut35.setValue(((VSDouble) value).getValue()); outOut35.setChanged(true); element.notifyPin(7); break;
            case 8: outSetupTemp.setValue(((VSDouble) value).getValue()); outSetupTemp.setChanged(true); element.notifyPin(8); break;
            case 9: outTempOffset.setValue(((VSDouble) value).getValue()); outTempOffset.setChanged(true); element.notifyPin(9); break;
            default: break;
        }
    }

    public void process() {
        if (panelElement == null) {
            panelElement = element.getPanelElement();
        }
        if (panelElement == null) return;
        if (inCurrentTemp != null && inCurrentTemp.isChanged()) {
            panelElement.jProcessPanel(10, inCurrentTemp.getValue(), this);
        }
        if (inHeaterOn != null && inHeaterOn.isChanged()) {
            panelElement.jProcessPanel(11, inHeaterOn.getValue() ? 1.0 : 0.0, this);
        }
        if (inStatusText != null && inStatusText.isChanged()) {
            panelElement.jProcessPanel(12, 0.0, inStatusText.getValue());
        }
        if (inConnected != null && inConnected.isChanged()) {
            panelElement.jProcessPanel(13, inConnected.getValue() ? 1.0 : 0.0, this);
        }
    }
}
