import VisualLogic.*;
import VisualLogic.variables.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.util.Locale;
import javax.swing.*;
import tools.*;

public class CHA102HmiPanel extends JVSMain implements PanelIF {
    private static final double BASE_W = 640.0;
    private static final double BASE_H = 410.0;

    private ExternalIF circuitElement;
    private HmiCanvas canvas;

    // Interactive state matching Comfile CHA-102WR Status Screen reference
    private boolean running = false;
    private boolean modeHigh = true;
    private double timeLimitPct = 8.0;
    private double highLimitPct = 5.1;
    private int inputsMask = 0;
    private int inputsMaskFb = 0;
    private int outputsMask = 0;
    private int okCount = 4000;
    private int ngCount = 4000;
    private int totalCount = 3645;
    private double processPct = 2.0;
    private boolean alarm = false;
    private boolean connected = false;
    // 0=Status Screen, 1=Product Description, 2=Preferences, 3=Alarm, 4=External Devices
    private int activePage = 0;

    public void init() {
        initPins(0, 0, 0, 0);
        setSize(640, 410);
        initPinVisibility(false, false, false, false);
        element.jSetResizable(true);
        element.jSetInnerBorderVisibility(false);
        setName("CHA-102WR HMI");
    }

    public void xOnInit() {
        circuitElement = element.getCircuitElement();
        JPanel host = element.getFrontPanel();
        host.setLayout(new BorderLayout());
        canvas = new HmiCanvas();
        host.add(canvas, BorderLayout.CENTER);
        host.revalidate();
        element.setAlwaysOnTop(true);
    }

    public void start() {
        circuitElement = element.getCircuitElement();
        emitAllOutputs();
        if (canvas != null) canvas.repaint();
    }

    private void emitBool(int pin, boolean v) {
        if (circuitElement == null) circuitElement = element.getCircuitElement();
        if (circuitElement != null) circuitElement.Change(pin, new VSBoolean(v));
    }

    private void emitDouble(int pin, double v) {
        if (circuitElement == null) circuitElement = element.getCircuitElement();
        if (circuitElement != null) circuitElement.Change(pin, new VSDouble(v));
    }

    private void emitInt(int pin, int v) {
        if (circuitElement == null) circuitElement = element.getCircuitElement();
        if (circuitElement != null) circuitElement.Change(pin, new VSInteger(v));
    }

    private void emitAllOutputs() {
        emitBool(0, running);
        emitBool(1, modeHigh);
        emitDouble(2, timeLimitPct);
        emitDouble(3, highLimitPct);
        emitInt(4, inputsMask);
    }

    public void processPanel(int pinIndex, double value, Object obj) {
        switch (pinIndex) {
            case 0: if (obj instanceof Integer) inputsMaskFb = ((Integer) obj).intValue(); break;
            case 1: if (obj instanceof Integer) outputsMask = ((Integer) obj).intValue(); break;
            case 2: if (obj instanceof Integer) okCount = ((Integer) obj).intValue(); break;
            case 3: if (obj instanceof Integer) ngCount = ((Integer) obj).intValue(); break;
            case 4: if (obj instanceof Integer) totalCount = ((Integer) obj).intValue(); break;
            case 5: processPct = value; break;
            case 6: alarm = value > 0.5; break;
            case 7: connected = value > 0.5; break;
            default: break;
        }
        if (canvas != null) {
            SwingUtilities.invokeLater(() -> canvas.repaint());
        }
    }

    private class HmiCanvas extends JPanel {
        // Hit regions in 640x410 base coordinates
        private final Rectangle2D.Double rHighLamp = new Rectangle2D.Double(104, 114, 48, 48);
        private final Rectangle2D.Double rLowLamp = new Rectangle2D.Double(104, 174, 48, 48);
        private final Rectangle2D.Double rRotary = new Rectangle2D.Double(166, 132, 92, 92);

        private final Rectangle2D.Double rTimeUp = new Rectangle2D.Double(396, 255, 36, 40);
        private final Rectangle2D.Double rTimeDn = new Rectangle2D.Double(436, 255, 36, 40);
        private final Rectangle2D.Double rHighUp = new Rectangle2D.Double(396, 315, 36, 40);
        private final Rectangle2D.Double rHighDn = new Rectangle2D.Double(436, 315, 36, 40);

        private final Rectangle2D.Double rBtnProduct = new Rectangle2D.Double(484, 83, 94, 37);
        private final Rectangle2D.Double rBtnPrefs = new Rectangle2D.Double(484, 126, 94, 37);
        private final Rectangle2D.Double rBtnAlarm = new Rectangle2D.Double(484, 169, 94, 37);
        private final Rectangle2D.Double rBtnExt = new Rectangle2D.Double(484, 212, 94, 37);
        private final Rectangle2D.Double rBtnStart = new Rectangle2D.Double(484, 260, 94, 46);
        private final Rectangle2D.Double rBtnStop = new Rectangle2D.Double(484, 312, 94, 46);

        private final Rectangle2D.Double rBackBtn = new Rectangle2D.Double(470, 316, 100, 38);
        private final Rectangle2D.Double rSubResetBtn = new Rectangle2D.Double(80, 316, 160, 38);

        HmiCanvas() {
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                public void mousePressed(MouseEvent e) {
                    Point2D p = toBase(e.getPoint());
                    handleClick(p);
                }
            });
        }

        private Point2D toBase(Point pt) {
            double sx = getWidth() / BASE_W;
            double sy = getHeight() / BASE_H;
            return new Point2D.Double(pt.x / Math.max(sx, 1e-6), pt.y / Math.max(sy, 1e-6));
        }

        private void handleClick(Point2D p) {
            if (activePage != 0) {
                if (rBackBtn.contains(p)) {
                    activePage = 0;
                    repaint();
                    return;
                }
                if ((activePage == 2 || activePage == 3) && rSubResetBtn.contains(p)) {
                    emitBool(5, true);
                    alarm = false;
                    repaint();
                    return;
                }
                // Clicking top bar returns to Status Screen
                if (p.getY() >= 34 && p.getY() <= 72) {
                    activePage = 0;
                    repaint();
                }
                return;
            }

            if (rBtnProduct.contains(p)) { activePage = 1; repaint(); return; }
            if (rBtnPrefs.contains(p)) { activePage = 2; repaint(); return; }
            if (rBtnAlarm.contains(p)) { activePage = 3; repaint(); return; }
            if (rBtnExt.contains(p)) { activePage = 4; repaint(); return; }

            if (rBtnStart.contains(p)) {
                running = true;
                emitBool(0, true);
                repaint();
                return;
            }
            if (rBtnStop.contains(p)) {
                running = false;
                emitBool(0, false);
                repaint();
                return;
            }
            if (rHighLamp.contains(p)) {
                modeHigh = true;
                emitBool(1, true);
                repaint();
                return;
            }
            if (rLowLamp.contains(p)) {
                modeHigh = false;
                emitBool(1, false);
                repaint();
                return;
            }
            if (rRotary.contains(p)) {
                modeHigh = !modeHigh;
                emitBool(1, modeHigh);
                repaint();
                return;
            }

            // Controller Inputs 1..7 clickable ring indicators
            for (int i = 0; i < 7; i++) {
                double cx = 290 + i * 27.5;
                double cy = 127;
                if (p.distance(cx, cy) <= 13.0) {
                    inputsMask ^= (1 << i);
                    emitInt(4, inputsMask);
                    repaint();
                    return;
                }
            }

            if (rTimeUp.contains(p)) {
                timeLimitPct = Math.min(99.9, Math.round((timeLimitPct + 0.5) * 10.0) / 10.0);
                emitDouble(2, timeLimitPct);
                repaint();
            } else if (rTimeDn.contains(p)) {
                timeLimitPct = Math.max(0.0, Math.round((timeLimitPct - 0.5) * 10.0) / 10.0);
                emitDouble(2, timeLimitPct);
                repaint();
            } else if (rHighUp.contains(p)) {
                highLimitPct = Math.min(99.9, Math.round((highLimitPct + 0.5) * 10.0) / 10.0);
                emitDouble(3, highLimitPct);
                repaint();
            } else if (rHighDn.contains(p)) {
                highLimitPct = Math.max(0.0, Math.round((highLimitPct - 0.5) * 10.0) / 10.0);
                emitDouble(3, highLimitPct);
                repaint();
            }
        }

        protected void paintComponent(Graphics g0) {
            super.paintComponent(g0);
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.scale(getWidth() / BASE_W, getHeight() / BASE_H);

            paintChassis(g);
            paintHeaderBar(g);
            if (activePage == 0) {
                paintStatusScreen(g);
            } else {
                paintSubPage(g);
            }
            g.dispose();
        }

        private void paintChassis(Graphics2D g) {
            // Outer Comfile CHA-102WR silver-grey housing
            RoundRectangle2D outer = new RoundRectangle2D.Double(4, 4, BASE_W - 8, BASE_H - 8, 16, 16);
            g.setPaint(new GradientPaint(0, 0, new Color(184, 189, 194), 0, (float) BASE_H, new Color(168, 174, 180)));
            g.fill(outer);
            g.setColor(new Color(118, 124, 131));
            g.setStroke(new BasicStroke(2.0f));
            g.draw(outer);

            // Green chassis power LED (bottom-left bezel)
            g.setColor(new Color(38, 224, 38));
            g.fill(new Ellipse2D.Double(22, 344, 6.5, 9.5));

            // Black inner LCD bezel
            g.setColor(new Color(14, 14, 16));
            g.fillRect(44, 30, 552, 348);

            // Dark grey inner screen background
            g.setColor(new Color(62, 65, 69));
            g.fillRect(50, 36, 540, 336);
        }

        private void paintHeaderBar(Graphics2D g) {
            // Glossy vivid blue top header bar
            g.setPaint(new GradientPaint(50, 36, new Color(46, 136, 224), 50, 70, new Color(18, 86, 164)));
            g.fillRect(50, 36, 540, 34);
            g.setPaint(new GradientPaint(50, 36, new Color(255, 255, 255, 70), 50, 51, new Color(255, 255, 255, 0)));
            g.fillRect(50, 36, 540, 15);

            // Orange/gold circular icon left of title
            g.setPaint(new RadialGradientPaint(new Point2D.Double(65, 50), 9f,
                new float[]{0f, 1f}, new Color[]{new Color(255, 214, 102), new Color(216, 118, 18)}));
            g.fill(new Ellipse2D.Double(58, 45, 16, 16));
            g.setColor(new Color(255, 255, 255, 220));
            g.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.drawArc(61, 48, 10, 10, 30, 220);

            String[] titles = {"Status Screen", "Product Description", "Preferences", "Alarm Diagnostics", "External Devices (PyVSM HIL)"};
            g.setColor(Color.WHITE);
            g.setFont(new Font("SansSerif", Font.PLAIN, 18));
            g.drawString(titles[Math.max(0, Math.min(titles.length - 1, activePage))], 82, 59);

            g.setFont(new Font("SansSerif", Font.PLAIN, 12));
            g.drawString("2016-01-01 PM 13:06", 458, 58);
        }

        private void paintStatusScreen(Graphics2D g) {
            // Main light silver-grey rounded container panel
            RoundRectangle2D inner = new RoundRectangle2D.Double(56, 76, 528, 290, 12, 12);
            g.setColor(new Color(218, 220, 222));
            g.fill(inner);
            g.setColor(new Color(145, 148, 152));
            g.setStroke(new BasicStroke(1.2f));
            g.draw(inner);

            // 1. Top-Left Card: Mode Select Switch
            drawHeaderCard(g, 62, 83, 206, 149, "Mode Select Switch");
            g.setColor(new Color(24, 24, 24));
            g.setFont(new Font("SansSerif", Font.PLAIN, 13));
            g.drawString("High", 70, 143);
            g.drawString("Low", 70, 203);

            drawPilotDome(g, 128, 138, 23, new Color(255, 76, 76), new Color(176, 12, 18), modeHigh);
            drawPilotDome(g, 128, 198, 23, new Color(112, 255, 245), new Color(14, 152, 162), !modeHigh);
            drawRotarySelector(g, 212, 178, 43, modeHigh);

            // 2. Top-Center Top Card: Controller Inputs
            drawHeaderCard(g, 274, 83, 202, 71, "Controller Inputs");
            int combinedIn = (inputsMask | inputsMaskFb) & 0x7F;
            for (int i = 0; i < 7; i++) {
                double cx = 291 + i * 28.0;
                boolean on = (combinedIn & (1 << i)) != 0;
                drawRingLed(g, cx, 127, 9.5, new Color(188, 16, 32), new Color(255, 66, 72), on, String.valueOf(i + 1));
            }

            // 3. Top-Center Bottom Card: Controller Outputs
            drawHeaderCard(g, 274, 159, 202, 73, "Controller Outputs");
            for (int i = 0; i < 7; i++) {
                double cx = 291 + i * 28.0;
                boolean on = (outputsMask & (1 << i)) != 0;
                drawRingLed(g, cx, 203, 9.5, new Color(18, 42, 206), new Color(68, 126, 255), on, String.valueOf(i + 1));
            }

            // 4. Bottom-Left Counters: OK, NG, TOTAL
            g.setColor(new Color(18, 18, 18));
            g.setFont(new Font("SansSerif", Font.PLAIN, 18));
            g.drawString("O K", 70, 265);
            g.drawString("N G", 70, 305);
            g.drawString("TOTAL", 70, 347);

            boolean okOn = running ? ((outputsMask & 0x02) != 0) : true;
            boolean ngOn = running ? ((outputsMask & 0x04) != 0) : true;
            drawPilotDome(g, 132, 258, 13, new Color(255, 78, 96), new Color(182, 16, 34), okOn);
            drawPilotDome(g, 132, 298, 13, new Color(102, 242, 118), new Color(26, 146, 44), ngOn);

            drawNavyCounterBox(g, 154, 244, 114, 28, "U:" + okCount);
            drawNavyCounterBox(g, 154, 284, 114, 28, "U:" + ngCount);
            drawNavyCounterBox(g, 154, 325, 114, 28, String.valueOf(totalCount));

            // 5. Bottom-Center Limits: Time Limit [%] and High Limit [%]
            g.setColor(new Color(20, 20, 20));
            g.setFont(new Font("SansSerif", Font.BOLD, 10));
            g.drawString("Time Limit [%]", 280, 252);
            drawLcdBox(g, 276, 255, 114, 40, String.format(Locale.US, "%.1f %%", timeLimitPct));
            drawTriangleBtn(g, rTimeUp, true);
            drawTriangleBtn(g, rTimeDn, false);

            g.setColor(new Color(20, 20, 20));
            g.setFont(new Font("SansSerif", Font.BOLD, 10));
            g.drawString("High Limit [%]", 280, 311);
            drawLcdBox(g, 276, 315, 114, 40, String.format(Locale.US, "%.1f %%", highLimitPct));
            drawTriangleBtn(g, rHighUp, true);
            drawTriangleBtn(g, rHighDn, false);

            // 6. Right Navigation & Control Column
            drawNavButton(g, rBtnProduct, new String[]{"Product", "Description"}, new Color(118, 150, 182), new Color(64, 96, 128), false);
            drawNavButton(g, rBtnPrefs, new String[]{"Preferences"}, new Color(118, 150, 182), new Color(64, 96, 128), false);
            drawNavButton(g, rBtnAlarm, new String[]{"Alarm"},
                alarm ? new Color(224, 92, 92) : new Color(118, 150, 182),
                alarm ? new Color(164, 28, 34) : new Color(64, 96, 128), alarm);
            drawNavButton(g, rBtnExt, new String[]{"External", "Devices"}, new Color(118, 150, 182), new Color(64, 96, 128), false);

            drawNavButton(g, rBtnStart, new String[]{"Start"}, new Color(255, 48, 62), new Color(196, 6, 20), running);
            drawNavButton(g, rBtnStop, new String[]{"Stop"}, new Color(76, 106, 252), new Color(24, 44, 186), !running);
        }

        private void paintSubPage(Graphics2D g) {
            RoundRectangle2D inner = new RoundRectangle2D.Double(56, 76, 528, 290, 12, 12);
            g.setColor(new Color(244, 246, 249));
            g.fill(inner);
            g.setColor(new Color(140, 146, 154));
            g.setStroke(new BasicStroke(1.2f));
            g.draw(inner);

            g.setColor(new Color(20, 42, 72));
            g.setFont(new Font("SansSerif", Font.BOLD, 16));
            String heading;
            String[] lines;
            if (activePage == 1) {
                heading = "CHA-102WR 10.2\" Water-Resistant HMI Panel PC";
                lines = new String[]{
                    "Display         : 10.2\" 800x480 TFT-LCD, IP65 front bezel",
                    "Controller MCU  : ATmega328P @ 16 MHz (real libsimavr)",
                    "Analog Plant    : PB0 -> D1 + 3.3k -> PROC_V (100uF, 0.5V base)",
                    "Sensor Channel  : PC0 / ADC0 (0..5.0V -> 0.0..20.0% load)",
                    "Digital I/O     : 7 Controller Inputs + 7 Controller Outputs",
                    "Bridge Protocol : Localhost TCP JSON-lines (127.0.0.1:19104)"
                };
            } else if (activePage == 2) {
                heading = "System Preferences & Counter Control";
                lines = new String[]{
                    String.format(Locale.US, "Mode Select     : %s", modeHigh ? "HIGH" : "LOW"),
                    String.format(Locale.US, "Time Limit [%%]  : %.1f %%", timeLimitPct),
                    String.format(Locale.US, "High Limit [%%]  : %.1f %%", highLimitPct),
                    String.format(Locale.US, "Counters        : OK=%d  NG=%d  TOTAL=%d", okCount, ngCount, totalCount),
                    "Reset Action    : Click 'Reset Counters' below to zero counts"
                };
            } else if (activePage == 3) {
                heading = "Alarm Status & Limit Supervision";
                lines = new String[]{
                    String.format(Locale.US, "Alarm State     : %s", alarm ? "ACTIVE - HIGH LIMIT EXCEEDED" : "NORMAL (No Active Alarm)"),
                    String.format(Locale.US, "Live Process    : %.1f %% (High Limit: %.1f %%)", processPct, highLimitPct),
                    String.format(Locale.US, "Alarm Output    : OUT 4 (ATmega328P PB3) = %s", ((outputsMask & 0x08) != 0) ? "HIGH" : "LOW"),
                    String.format(Locale.US, "Reject Count    : NG = %d / TOTAL = %d", ngCount, totalCount),
                    "Action          : Click 'Ack / Reset' to clear alarm latch"
                };
            } else {
                heading = "External Devices & PyVSM HIL Live Telemetry";
                int combinedIn = (inputsMask | inputsMaskFb) & 0x7F;
                lines = new String[]{
                    String.format(Locale.US, "HIL Link Status : %s", connected ? "CONNECTED (PyVSM ATmega328P + ngspice)" : "STANDALONE / WAITING"),
                    String.format(Locale.US, "Cycle State     : %s  |  Mode: %s", running ? "RUNNING" : "STOPPED", modeHigh ? "HIGH" : "LOW"),
                    String.format(Locale.US, "Process ADC0    : %.1f %%  (Time Limit %.1f%% / High %.1f%%)", processPct, timeLimitPct, highLimitPct),
                    String.format(Locale.US, "Controller IN   : 0x%02X  (7-bit mask IN 1..7)", combinedIn),
                    String.format(Locale.US, "Controller OUT  : 0x%02X  (PB0..PB5 + PC1)", outputsMask & 0x7F),
                    String.format(Locale.US, "Counters        : OK=%d  |  NG=%d  |  TOTAL=%d", okCount, ngCount, totalCount),
                    String.format(Locale.US, "Alarm Latch     : %s", alarm ? "ACTIVE (OUT 4 HIGH)" : "CLEAR")
                };
            }

            g.drawString(heading, 78, 108);
            g.setColor(new Color(30, 35, 42));
            g.setFont(new Font("Monospaced", Font.PLAIN, 13));
            int y = 140;
            for (String line : lines) {
                g.drawString(line, 78, y);
                y += 24;
            }

            if (activePage == 2 || activePage == 3) {
                drawNavButton(g, rSubResetBtn, new String[]{activePage == 3 ? "Ack / Reset" : "Reset Counters"},
                    new Color(224, 96, 82), new Color(168, 36, 28), false);
            }
            drawNavButton(g, rBackBtn, new String[]{"Back"}, new Color(118, 150, 182), new Color(64, 96, 128), false);
        }

        private void drawHeaderCard(Graphics2D g, double x, double y, double w, double h, String title) {
            RoundRectangle2D card = new RoundRectangle2D.Double(x, y, w, h, 8, 8);
            g.setColor(Color.WHITE);
            g.fill(card);
            g.setColor(new Color(186, 192, 198));
            g.setStroke(new BasicStroke(1.0f));
            g.draw(card);

            // Clipped slate-blue top header strip
            java.awt.Shape oldClip = g.getClip();
            g.clip(card);
            g.setPaint(new GradientPaint((float) x, (float) y, new Color(62, 102, 134),
                (float) x, (float) (y + 24), new Color(44, 80, 110)));
            g.fillRect((int) x, (int) y, (int) w + 1, 25);
            g.setClip(oldClip);

            g.setColor(Color.WHITE);
            g.setFont(new Font("SansSerif", Font.PLAIN, 13));
            g.drawString(title, (float) (x + 8), (float) (y + 17));
        }

        private void drawPilotDome(Graphics2D g, double cx, double cy, double r, Color bright, Color dark, boolean lit) {
            // Outer metallic bezel ring
            g.setPaint(new GradientPaint((float) (cx - r), (float) (cy - r), new Color(195, 198, 202),
                (float) (cx + r), (float) (cy + r), new Color(56, 58, 62)));
            g.fill(new Ellipse2D.Double(cx - r, cy - r, 2 * r, 2 * r));

            double innerR = r * 0.78;
            Color cCenter = lit ? Color.WHITE : bright;
            Color cMid = lit ? bright : new Color(dark.getRed() / 2 + 40, dark.getGreen() / 2 + 40, dark.getBlue() / 2 + 40);
            Color cEdge = lit ? dark : dark.darker();
            g.setPaint(new RadialGradientPaint(
                new Point2D.Double(cx - innerR * 0.15, cy - innerR * 0.18), (float) innerR,
                new float[]{0.0f, 0.42f, 1.0f}, new Color[]{cCenter, cMid, cEdge}));
            g.fill(new Ellipse2D.Double(cx - innerR, cy - innerR, 2 * innerR, 2 * innerR));

            // Crisp top specular highlight
            g.setColor(new Color(255, 255, 255, lit ? 165 : 90));
            g.fill(new Ellipse2D.Double(cx - innerR * 0.48, cy - innerR * 0.65, innerR * 0.85, innerR * 0.45));
        }

        private void drawRotarySelector(Graphics2D g, double cx, double cy, double r, boolean highPos) {
            // Outer recessed ring
            g.setPaint(new GradientPaint((float) (cx - r), (float) (cy - r), new Color(142, 146, 150),
                (float) (cx + r), (float) (cy + r), new Color(216, 218, 222)));
            g.fill(new Ellipse2D.Double(cx - r, cy - r, 2 * r, 2 * r));

            double r2 = r * 0.84;
            g.setPaint(new GradientPaint((float) (cx - r2), (float) (cy - r2), new Color(224, 226, 228),
                (float) (cx + r2), (float) (cy + r2), new Color(172, 175, 179)));
            g.fill(new Ellipse2D.Double(cx - r2, cy - r2, 2 * r2, 2 * r2));
            g.setColor(new Color(115, 118, 122));
            g.setStroke(new BasicStroke(1.2f));
            g.draw(new Ellipse2D.Double(cx - r2, cy - r2, 2 * r2, 2 * r2));

            // Angled raised selector bar with red pointer tip
            Graphics2D rg = (Graphics2D) g.create();
            rg.translate(cx, cy);
            rg.rotate(Math.toRadians(highPos ? -45.0 : 45.0));
            RoundRectangle2D bar = new RoundRectangle2D.Double(-r2 + 3, -8.5, 2 * r2 - 6, 17, 6, 6);
            rg.setPaint(new GradientPaint(0, -9, new Color(246, 248, 250), 0, 9, new Color(172, 176, 180)));
            rg.fill(bar);
            rg.setColor(new Color(122, 126, 130));
            rg.setStroke(new BasicStroke(1.0f));
            rg.draw(bar);

            // Red pointer tip on right (upper-right in High, lower-right in Low)
            rg.setColor(new Color(214, 18, 28));
            rg.fill(new RoundRectangle2D.Double(r2 - 22, -3.5, 16, 7, 2, 2));
            rg.dispose();
        }

        private void drawRingLed(Graphics2D g, double cx, double cy, double r, Color ringCol, Color litCol, boolean on, String num) {
            g.setColor(ringCol);
            g.fill(new Ellipse2D.Double(cx - r, cy - r, 2 * r, 2 * r));
            double inner = r * 0.56;
            if (on) {
                g.setPaint(new RadialGradientPaint(new Point2D.Double(cx - 1.5, cy - 1.5), (float) r,
                    new float[]{0f, 0.55f, 1f}, new Color[]{Color.WHITE, litCol, ringCol}));
                g.fill(new Ellipse2D.Double(cx - r + 1, cy - r + 1, 2 * (r - 1), 2 * (r - 1)));
            } else {
                g.setColor(Color.WHITE);
                g.fill(new Ellipse2D.Double(cx - inner, cy - inner, 2 * inner, 2 * inner));
            }
            g.setColor(new Color(24, 24, 24));
            g.setFont(new Font("SansSerif", Font.PLAIN, 11));
            FontMetrics fm = g.getFontMetrics();
            g.drawString(num, (float) (cx - fm.stringWidth(num) / 2.0), (float) (cy + r + 12));
        }

        private void drawNavyCounterBox(Graphics2D g, double x, double y, double w, double h, String text) {
            RoundRectangle2D box = new RoundRectangle2D.Double(x, y, w, h, 3, 3);
            g.setColor(new Color(22, 34, 102));
            g.fill(box);
            g.setColor(new Color(14, 22, 68));
            g.setStroke(new BasicStroke(1.0f));
            g.draw(box);

            g.setColor(Color.WHITE);
            g.setFont(new Font("SansSerif", Font.PLAIN, 16));
            FontMetrics fm = g.getFontMetrics();
            g.drawString(text, (float) (x + (w - fm.stringWidth(text)) / 2.0), (float) (y + (h + fm.getAscent() - fm.getDescent()) / 2.0));
        }

        private void drawLcdBox(Graphics2D g, double x, double y, double w, double h, String text) {
            g.setColor(new Color(8, 8, 8));
            g.fillRect((int) x, (int) y, (int) w, (int) h);
            g.setColor(new Color(70, 72, 76));
            g.setStroke(new BasicStroke(1.2f));
            g.drawRect((int) x, (int) y, (int) w, (int) h);

            g.setColor(new Color(234, 238, 52));
            g.setFont(new Font("SansSerif", Font.PLAIN, 22));
            FontMetrics fm = g.getFontMetrics();
            g.drawString(text, (float) (x + (w - fm.stringWidth(text)) / 2.0), (float) (y + (h + fm.getAscent() - fm.getDescent()) / 2.0));
        }

        private void drawTriangleBtn(Graphics2D g, Rectangle2D.Double r, boolean up) {
            Path2D.Double tri = new Path2D.Double();
            if (up) {
                tri.moveTo(r.getCenterX(), r.y + 3);
                tri.lineTo(r.x + r.width - 2, r.y + r.height - 3);
                tri.lineTo(r.x + 2, r.y + r.height - 3);
            } else {
                tri.moveTo(r.x + 2, r.y + 3);
                tri.lineTo(r.x + r.width - 2, r.y + 3);
                tri.lineTo(r.getCenterX(), r.y + r.height - 3);
            }
            tri.closePath();

            Color top = up ? new Color(244, 62, 74) : new Color(52, 92, 248);
            Color bot = up ? new Color(156, 12, 24) : new Color(18, 32, 168);
            g.setPaint(new GradientPaint((float) r.x, (float) r.y, top, (float) r.x, (float) (r.y + r.height), bot));
            g.fill(tri);
            g.setColor(new Color(255, 255, 255, 210));
            g.setStroke(new BasicStroke(1.6f));
            g.draw(tri);
        }

        private void drawNavButton(Graphics2D g, Rectangle2D.Double r, String[] lines, Color top, Color bot, boolean active) {
            RoundRectangle2D shape = new RoundRectangle2D.Double(r.x, r.y, r.width, r.height, 7, 7);
            g.setPaint(new GradientPaint((float) r.x, (float) r.y, top, (float) r.x, (float) (r.y + r.height), bot));
            g.fill(shape);

            // Top glossy bevel highlight
            g.setPaint(new GradientPaint((float) r.x, (float) r.y, new Color(255, 255, 255, 115),
                (float) r.x, (float) (r.y + r.height * 0.45), new Color(255, 255, 255, 10)));
            g.fill(new RoundRectangle2D.Double(r.x + 2, r.y + 2, r.width - 4, r.height * 0.45, 5, 5));

            g.setColor(active ? new Color(22, 34, 64) : new Color(46, 58, 72));
            g.setStroke(new BasicStroke(active ? 2.2f : 1.2f));
            g.draw(shape);
            if (active) {
                g.setColor(new Color(255, 255, 255, 175));
                g.setStroke(new BasicStroke(1.0f));
                g.draw(new RoundRectangle2D.Double(r.x + 2, r.y + 2, r.width - 4, r.height - 4, 5, 5));
            }

            g.setColor(Color.WHITE);
            g.setFont(new Font("SansSerif", Font.PLAIN, lines.length > 1 ? 12 : 13));
            FontMetrics fm = g.getFontMetrics();
            if (lines.length == 1) {
                g.drawString(lines[0],
                    (float) (r.x + (r.width - fm.stringWidth(lines[0])) / 2.0),
                    (float) (r.y + (r.height + fm.getAscent() - fm.getDescent()) / 2.0));
            } else {
                double lineH = fm.getHeight() - 2;
                double startY = r.y + (r.height - lineH * lines.length) / 2.0 + fm.getAscent() - 1;
                for (int i = 0; i < lines.length; i++) {
                    g.drawString(lines[i],
                        (float) (r.x + (r.width - fm.stringWidth(lines[i])) / 2.0),
                        (float) (startY + i * lineH));
                }
            }
        }
    }
}
