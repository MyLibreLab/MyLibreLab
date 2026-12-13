import VisualLogic.*;
import VisualLogic.variables.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.util.Locale;
import javax.swing.*;
import tools.*;

public class CHC102HmiPanel extends JVSMain implements PanelIF {
    private ExternalIF circuitElement;
    private HmiCanvas canvas;

    private String activeMode = "MANUAL";
    private boolean p30 = false;
    private boolean p31 = false;
    private double out34Pct = 30.0;
    private double out35Pct = 30.0;
    private double setupTempF = 78.0;
    private double currentTempF = 74.5;
    private double tempOffsetF = 0.0;
    private boolean heaterOn = false;
    private boolean connected = false;
    private String statusText = "Now Loading...";
    private int currentPage = 0; // 0 = Main Control, 1 = Setup / Diagnostics

    public void init() {
        initPins(0, 0, 0, 0);
        setSize(640, 410);
        initPinVisibility(false, false, false, false);
        element.jSetResizable(true);
        element.jSetInnerBorderVisibility(false);
        setName("CHC-102WR HMI");
    }

    public void xOnInit() {
        circuitElement = element.getCircuitElement();
        JPanel host = element.getFrontPanel();
        host.removeAll();
        host.setLayout(new BorderLayout());
        canvas = new HmiCanvas();
        host.add(canvas, BorderLayout.CENTER);
        element.setAlwaysOnTop(true);
        host.revalidate();
        host.repaint();
    }

    public void start() {
        circuitElement = element.getCircuitElement();
        pushAllOutputs();
    }

    private void pushPin(int idx, Object val) {
        if (circuitElement == null) {
            circuitElement = element.getCircuitElement();
        }
        if (circuitElement != null) {
            circuitElement.Change(idx, val);
        }
    }

    private void pushAllOutputs() {
        pushPin(0, new VSBoolean("MANUAL".equals(activeMode)));
        pushPin(1, new VSBoolean("RUN".equals(activeMode)));
        pushPin(2, new VSBoolean("RESET".equals(activeMode)));
        pushPin(3, new VSBoolean("TIMER".equals(activeMode)));
        pushPin(4, new VSBoolean(p30));
        pushPin(5, new VSBoolean(p31));
        pushPin(6, new VSDouble(out34Pct));
        pushPin(7, new VSDouble(out35Pct));
        pushPin(8, new VSDouble(setupTempF));
        pushPin(9, new VSDouble(tempOffsetF));
    }

    public void processPanel(int pinIndex, double value, Object obj) {
        switch (pinIndex) {
            case 10:
                currentTempF = value;
                break;
            case 11:
                heaterOn = value > 0.5;
                break;
            case 12:
                if (obj instanceof String && !((String) obj).isEmpty()) {
                    statusText = (String) obj;
                }
                break;
            case 13:
                connected = value > 0.5;
                break;
            default:
                break;
        }
        if (canvas != null) {
            SwingUtilities.invokeLater(canvas::repaint);
        }
    }

    /**
     * Pixel-faithful vector rendering of the Comfile CHC-102WR HMI Panel PC
     * ("COMFILE MAIN Control System V1.0") in a 640x410 logical coordinate space.
     */
    private class HmiCanvas extends JPanel {
        // Logical 640x410 hit-test rectangles
        private final Rectangle2D.Double rPrev = new Rectangle2D.Double(492, 46, 30, 32);
        private final Rectangle2D.Double rNext = new Rectangle2D.Double(534, 46, 30, 32);
        private final Rectangle2D.Double rManual = new Rectangle2D.Double(78, 128, 96, 52);
        private final Rectangle2D.Double rRun = new Rectangle2D.Double(182, 128, 96, 52);
        private final Rectangle2D.Double rReset = new Rectangle2D.Double(78, 188, 96, 52);
        private final Rectangle2D.Double rTimer = new Rectangle2D.Double(182, 188, 96, 52);
        private final Rectangle2D.Double rP30 = new Rectangle2D.Double(112, 266, 46, 26);
        private final Rectangle2D.Double rP31 = new Rectangle2D.Double(112, 298, 46, 26);
        private final Ellipse2D.Double rKnob34 = new Ellipse2D.Double(166, 264, 46, 46);
        private final Ellipse2D.Double rKnob35 = new Ellipse2D.Double(224, 264, 46, 46);
        private final Rectangle2D.Double rSetupUp = new Rectangle2D.Double(526, 108, 42, 34);
        private final Rectangle2D.Double rSetupDn = new Rectangle2D.Double(526, 146, 42, 34);
        private final Rectangle2D.Double rCurrUp = new Rectangle2D.Double(526, 212, 42, 34);
        private final Rectangle2D.Double rCurrDn = new Rectangle2D.Double(526, 250, 42, 34);
        private final Rectangle2D.Double rSetupBtn = new Rectangle2D.Double(500, 300, 74, 42);
        private final Rectangle2D.Double rBackBtn = new Rectangle2D.Double(480, 300, 94, 42);

        private int draggingKnob = 0; // 0 = none, 34 = OUT34, 35 = OUT35
        private int dragStartY = 0;
        private double dragStartPct = 0;

        HmiCanvas() {
            setOpaque(true);
            setBackground(Color.WHITE);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    Point2D.Double pt = toLogical(e.getPoint());
                    if (currentPage == 0 && rKnob34.contains(pt)) {
                        draggingKnob = 34;
                        dragStartY = e.getY();
                        dragStartPct = out34Pct;
                        return;
                    }
                    if (currentPage == 0 && rKnob35.contains(pt)) {
                        draggingKnob = 35;
                        dragStartY = e.getY();
                        dragStartPct = out35Pct;
                        return;
                    }
                    handleClick(pt);
                }

                @Override
                public void mouseReleased(MouseEvent e) {
                    if (draggingKnob != 0) {
                        if (Math.abs(e.getY() - dragStartY) < 4) {
                            // Single click steps dial by +15% wrapping 0..100
                            if (draggingKnob == 34) {
                                out34Pct = (out34Pct >= 95.0) ? 10.0 : Math.min(100.0, out34Pct + 15.0);
                                pushPin(6, new VSDouble(out34Pct));
                            } else {
                                out35Pct = (out35Pct >= 95.0) ? 10.0 : Math.min(100.0, out35Pct + 15.0);
                                pushPin(7, new VSDouble(out35Pct));
                            }
                            repaint();
                        }
                        draggingKnob = 0;
                    }
                }
            });
            addMouseMotionListener(new MouseMotionAdapter() {
                @Override
                public void mouseDragged(MouseEvent e) {
                    if (draggingKnob == 0) return;
                    double delta = (dragStartY - e.getY()) * 0.8;
                    double next = Math.max(0.0, Math.min(100.0, Math.round(dragStartPct + delta)));
                    if (draggingKnob == 34) {
                        out34Pct = next;
                        pushPin(6, new VSDouble(out34Pct));
                    } else {
                        out35Pct = next;
                        pushPin(7, new VSDouble(out35Pct));
                    }
                    repaint();
                }
            });
        }

        private Point2D.Double toLogical(Point p) {
            double sx = getWidth() / 640.0;
            double sy = getHeight() / 410.0;
            return new Point2D.Double(p.x / Math.max(0.01, sx), p.y / Math.max(0.01, sy));
        }

        private void handleClick(Point2D.Double pt) {
            if (rPrev.contains(pt) || rNext.contains(pt)) {
                currentPage = 1 - currentPage;
                repaint();
                return;
            }
            if (currentPage == 1) {
                if (rBackBtn.contains(pt)) {
                    currentPage = 0;
                    repaint();
                }
                return;
            }
            if (rManual.contains(pt)) {
                activeMode = "MANUAL";
                if (!connected) statusText = "Manual Mode";
                pushAllOutputs();
            } else if (rRun.contains(pt)) {
                activeMode = "RUN";
                if (!connected) statusText = "Running - Heating";
                pushAllOutputs();
            } else if (rReset.contains(pt)) {
                activeMode = "RESET";
                setupTempF = 78.0;
                tempOffsetF = 0.0;
                out34Pct = 30.0;
                out35Pct = 30.0;
                p30 = false;
                p31 = false;
                if (!connected) statusText = "Reset Complete";
                pushAllOutputs();
            } else if (rTimer.contains(pt)) {
                activeMode = "TIMER";
                if (!connected) statusText = "Timer Active";
                pushAllOutputs();
            } else if (rP30.contains(pt)) {
                p30 = !p30;
                pushPin(4, new VSBoolean(p30));
            } else if (rP31.contains(pt)) {
                p31 = !p31;
                pushPin(5, new VSBoolean(p31));
            } else if (rSetupUp.contains(pt)) {
                setupTempF = Math.min(130.0, Math.round((setupTempF + 0.5) * 10.0) / 10.0);
                pushPin(8, new VSDouble(setupTempF));
            } else if (rSetupDn.contains(pt)) {
                setupTempF = Math.max(32.0, Math.round((setupTempF - 0.5) * 10.0) / 10.0);
                pushPin(8, new VSDouble(setupTempF));
            } else if (rCurrUp.contains(pt)) {
                tempOffsetF = Math.min(50.0, Math.round((tempOffsetF + 0.5) * 10.0) / 10.0);
                if (!connected) currentTempF = Math.round((currentTempF + 0.5) * 10.0) / 10.0;
                pushPin(9, new VSDouble(tempOffsetF));
            } else if (rCurrDn.contains(pt)) {
                tempOffsetF = Math.max(-50.0, Math.round((tempOffsetF - 0.5) * 10.0) / 10.0);
                if (!connected) currentTempF = Math.round((currentTempF - 0.5) * 10.0) / 10.0;
                pushPin(9, new VSDouble(tempOffsetF));
            } else if (rSetupBtn.contains(pt)) {
                currentPage = 1;
            }
            repaint();
        }

        @Override
        protected void paintComponent(Graphics gRaw) {
            super.paintComponent(gRaw);
            Graphics2D g = (Graphics2D) gRaw.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.scale(getWidth() / 640.0, getHeight() / 410.0);

            // 1. Water-resistant silver-grey bezel
            RoundRectangle2D bezel = new RoundRectangle2D.Double(6, 6, 628, 398, 22, 22);
            g.setPaint(new GradientPaint(0, 6, new Color(180, 185, 190), 0, 404, new Color(162, 168, 174)));
            g.fill(bezel);
            g.setColor(new Color(128, 134, 140));
            g.setStroke(new BasicStroke(2f));
            g.draw(bezel);

            // Green power LED on bottom-left bezel
            g.setColor(new Color(45, 225, 45));
            g.fillOval(26, 336, 7, 10);

            // 2. Inner black screen frame & light-grey HMI background
            g.setColor(new Color(24, 24, 24));
            g.fillRect(50, 36, 540, 338);
            g.setColor(new Color(230, 232, 236));
            g.fillRect(56, 42, 528, 326);

            // 3. Top Header Bar
            g.setColor(new Color(18, 18, 18));
            g.setFont(new Font("SansSerif", Font.PLAIN, 18));
            g.drawString("COMFILE MAIN Control System V1.0", 72, 70);
            drawChevron(g, 506, 62, true);
            drawChevron(g, 550, 62, false);

            if (currentPage == 0) {
                paintMainPage(g);
            } else {
                paintSetupPage(g);
            }
            g.dispose();
        }

        private void paintMainPage(Graphics2D g) {
            // Left Card: SYSTEM
            drawCard(g, 66, 86, 220, 266);
            drawToolIcon(g, 80, 96);
            g.setColor(new Color(20, 20, 20));
            g.setFont(new Font("SansSerif", Font.PLAIN, 18));
            g.drawString("SYSTEM", 112, 117);

            drawGlossyButton(g, rManual, "Manual", new Color(84, 197, 184), new Color(36, 159, 147), "MANUAL".equals(activeMode));
            drawGlossyButton(g, rRun, "Run", new Color(113, 152, 196), new Color(64, 102, 149), "RUN".equals(activeMode));
            drawGlossyButton(g, rReset, "Reset", new Color(113, 152, 196), new Color(64, 102, 149), "RESET".equals(activeMode));
            drawGlossyButton(g, rTimer, "Timer", new Color(84, 197, 184), new Color(36, 159, 147), "TIMER".equals(activeMode));

            // Inset grey I/O sub-panel
            g.setColor(new Color(224, 226, 229));
            g.fill(new RoundRectangle2D.Double(74, 252, 204, 92, 8, 8));

            g.setColor(new Color(30, 30, 30));
            g.setFont(new Font("SansSerif", Font.PLAIN, 12));
            g.drawString("P 3", 82, 284);
            g.drawString("P 3", 82, 316);
            drawSlideToggle(g, rP30, p30);
            drawSlideToggle(g, rP31, p31);

            drawRotaryKnob(g, rKnob34, out34Pct, new Color(0, 178, 214), "OUT 34");
            drawRotaryKnob(g, rKnob35, out35Pct, new Color(214, 38, 38), "OUT 35");

            // Right Top Card: Setup Temp.
            drawCard(g, 296, 86, 280, 98);
            g.setColor(new Color(20, 20, 20));
            g.setFont(new Font("SansSerif", Font.PLAIN, 18));
            g.drawString("Setup Temp.", 310, 112);
            drawTempValue(g, 466, 162, setupTempF);
            drawTriangleButton(g, rSetupUp, true);
            drawTriangleButton(g, rSetupDn, false);

            // Right Middle Card: Current Temp.
            drawCard(g, 296, 192, 280, 98);
            g.setColor(new Color(20, 20, 20));
            g.setFont(new Font("SansSerif", Font.PLAIN, 18));
            g.drawString("Current Temp.", 310, 218);
            drawTempValue(g, 466, 268, currentTempF);
            drawTriangleButton(g, rCurrUp, true);
            drawTriangleButton(g, rCurrDn, false);

            // Bottom Right Status Card + Setup Button
            drawCard(g, 296, 298, 196, 46);
            drawStatusLamp(g, 310, 308, 26);
            g.setColor(new Color(25, 25, 25));
            int fontSize = 16;
            Font statusFont = new Font("SansSerif", Font.PLAIN, fontSize);
            g.setFont(statusFont);
            while (fontSize > 11 && g.getFontMetrics().stringWidth(statusText) > 142) {
                fontSize--;
                statusFont = new Font("SansSerif", Font.PLAIN, fontSize);
                g.setFont(statusFont);
            }
            g.drawString(statusText, 344, 326);

            drawGlossyButton(g, rSetupBtn, "Setup", new Color(90, 146, 204), new Color(47, 97, 158), false);
        }

        private void paintSetupPage(Graphics2D g) {
            drawCard(g, 66, 86, 510, 266);
            g.setColor(new Color(20, 20, 20));
            g.setFont(new Font("SansSerif", Font.BOLD, 18));
            g.drawString("System Setup & PyVSM Hardware Diagnostics", 86, 116);
            g.setFont(new Font("Monospaced", Font.PLAIN, 14));
            int y = 148;
            String[] lines = new String[] {
                String.format(Locale.US, "HIL Link Status : %s", connected ? "CONNECTED (PyVSM ATmega328P + ngspice)" : "STANDALONE / WAITING"),
                String.format(Locale.US, "Active Mode     : %s", activeMode),
                String.format(Locale.US, "Setup Temp.     : %.1f degF", setupTempF),
                String.format(Locale.US, "Current Temp.   : %.1f degF (Offset: %+.1f degF)", currentTempF, tempOffsetF),
                String.format(Locale.US, "Heater Output   : %s (ATmega328P PB0)", heaterOn ? "ON (5.0V)" : "OFF (0.0V)"),
                String.format(Locale.US, "OUT 34 / OUT 35 : %.0f%% / %.0f%% (PB1 / PB2)", out34Pct, out35Pct),
                String.format(Locale.US, "Inputs P3.0/P3.1: %s / %s (PD2 / PD3)", p30 ? "HIGH" : "LOW", p31 ? "HIGH" : "LOW"),
                String.format(Locale.US, "Status Banner   : %s", statusText),
            };
            for (String line : lines) {
                g.drawString(line, 86, y);
                y += 22;
            }
            drawGlossyButton(g, rBackBtn, "Back", new Color(84, 197, 184), new Color(36, 159, 147), false);
        }

        private void drawCard(Graphics2D g, double x, double y, double w, double h) {
            g.setColor(new Color(248, 249, 250));
            g.fill(new RoundRectangle2D.Double(x, y, w, h, 8, 8));
            g.setColor(new Color(214, 218, 223));
            g.setStroke(new BasicStroke(1f));
            g.draw(new RoundRectangle2D.Double(x, y, w, h, 8, 8));
        }

        private void drawChevron(Graphics2D g, int cx, int cy, boolean left) {
            Path2D.Double p = new Path2D.Double();
            if (left) {
                p.moveTo(cx - 8, cy);
                p.lineTo(cx + 8, cy - 12);
                p.lineTo(cx + 3, cy);
                p.lineTo(cx + 8, cy + 12);
            } else {
                p.moveTo(cx + 8, cy);
                p.lineTo(cx - 8, cy - 12);
                p.lineTo(cx - 3, cy);
                p.lineTo(cx - 8, cy + 12);
            }
            p.closePath();
            g.setColor(new Color(28, 90, 142));
            g.fill(p);
        }

        private void drawToolIcon(Graphics2D g, int x, int y) {
            g.setColor(new Color(38, 104, 156));
            // Stylized wrench (left) + screwdriver (right)
            g.fillRoundRect(x + 2, y + 8, 5, 16, 2, 2);
            g.fillOval(x, y + 1, 9, 9);
            g.setColor(new Color(248, 249, 250));
            g.fillRect(x + 3, y + 1, 3, 5);
            g.setColor(new Color(38, 104, 156));
            g.fillRect(x + 15, y + 4, 4, 20);
            g.fillRoundRect(x + 13, y + 2, 8, 5, 2, 2);
        }

        private void drawGlossyButton(Graphics2D g, Rectangle2D.Double r, String label, Color top, Color bot, boolean active) {
            Color t = active ? top.brighter() : top;
            Color b = active ? bot.darker() : bot;
            g.setPaint(new GradientPaint((float) r.x, (float) r.y, t, (float) r.x, (float) (r.y + r.height), b));
            g.fill(new RoundRectangle2D.Double(r.x, r.y, r.width, r.height, 6, 6));
            // Top glossy bevel highlight
            g.setPaint(new GradientPaint((float) r.x, (float) r.y, new Color(255, 255, 255, 110),
                    (float) r.x, (float) (r.y + r.height * 0.45), new Color(255, 255, 255, 15)));
            g.fill(new RoundRectangle2D.Double(r.x + 2, r.y + 2, r.width - 4, r.height * 0.45, 5, 5));
            g.setColor(active ? new Color(20, 48, 72) : new Color(40, 68, 98));
            g.setStroke(new BasicStroke(active ? 2.2f : 1.3f));
            g.draw(new RoundRectangle2D.Double(r.x, r.y, r.width, r.height, 6, 6));
            if (active) {
                g.setColor(new Color(255, 255, 255, 165));
                g.setStroke(new BasicStroke(1.2f));
                g.draw(new RoundRectangle2D.Double(r.x + 2, r.y + 2, r.width - 4, r.height - 4, 4, 4));
            }
            g.setColor(Color.WHITE);
            g.setFont(new Font("SansSerif", Font.PLAIN, 17));
            FontMetrics fm = g.getFontMetrics();
            int tx = (int) (r.x + (r.width - fm.stringWidth(label)) / 2.0);
            int ty = (int) (r.y + (r.height + fm.getAscent() - fm.getDescent()) / 2.0);
            g.drawString(label, tx, ty);
        }

        private void drawSlideToggle(Graphics2D g, Rectangle2D.Double r, boolean on) {
            g.setColor(on ? new Color(64, 184, 170) : new Color(242, 244, 246));
            g.fill(new RoundRectangle2D.Double(r.x, r.y, r.width, r.height, r.height, r.height));
            g.setColor(new Color(190, 195, 200));
            g.setStroke(new BasicStroke(1.2f));
            g.draw(new RoundRectangle2D.Double(r.x, r.y, r.width, r.height, r.height, r.height));
            double d = r.height - 4;
            double kx = on ? (r.x + r.width - d - 2) : (r.x + 2);
            g.setColor(new Color(252, 253, 254));
            g.fill(new Ellipse2D.Double(kx, r.y + 2, d, d));
            g.setColor(new Color(175, 180, 186));
            g.draw(new Ellipse2D.Double(kx, r.y + 2, d, d));
        }

        private void drawRotaryKnob(Graphics2D g, Ellipse2D.Double r, double pct, Color needleColor, String label) {
            // Outer metallic ring
            g.setPaint(new GradientPaint((float) r.x, (float) r.y, new Color(160, 165, 170),
                    (float) (r.x + r.width), (float) (r.y + r.height), new Color(110, 114, 120)));
            g.fill(r);
            // Inner brushed dial face
            Ellipse2D.Double inner = new Ellipse2D.Double(r.x + 4, r.y + 4, r.width - 8, r.height - 8);
            g.setPaint(new GradientPaint((float) inner.x, (float) inner.y, new Color(242, 244, 246),
                    (float) (inner.x + inner.width), (float) (inner.y + inner.height), new Color(195, 200, 206)));
            g.fill(inner);
            g.setColor(new Color(145, 150, 155));
            g.setStroke(new BasicStroke(1f));
            g.draw(inner);

            // Pointer line: 0% -> -225 deg (7:30), 30% -> -144 deg (~10:30 matching photo), 100% -> +45 deg (4:30)
            double cx = r.getCenterX();
            double cy = r.getCenterY();
            double angleRad = Math.toRadians(-225.0 + (pct / 100.0) * 270.0);
            double x1 = cx + Math.cos(angleRad) * 5.0;
            double y1 = cy + Math.sin(angleRad) * 5.0;
            double x2 = cx + Math.cos(angleRad) * (r.width * 0.40);
            double y2 = cy + Math.sin(angleRad) * (r.height * 0.40);
            g.setColor(needleColor);
            g.setStroke(new BasicStroke(3.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(new Line2D.Double(x1, y1, x2, y2));

            // Center ridge shadow
            g.setColor(new Color(135, 140, 145, 130));
            g.setStroke(new BasicStroke(1.2f));
            g.draw(new Line2D.Double(cx - 10, cy - 10, cx + 12, cy + 12));

            g.setColor(new Color(28, 28, 28));
            g.setFont(new Font("SansSerif", Font.PLAIN, 12));
            FontMetrics fm = g.getFontMetrics();
            g.drawString(label, (int) (cx - fm.stringWidth(label) / 2.0), (int) (r.y + r.height + 16));
        }

        private void drawTempValue(Graphics2D g, int rightX, int baselineY, double val) {
            String txt = String.format(Locale.US, "%.1f", val);
            g.setColor(new Color(155, 0, 0));
            g.setFont(new Font("SansSerif", Font.BOLD, 38));
            FontMetrics fm = g.getFontMetrics();
            g.drawString(txt, rightX - fm.stringWidth(txt), baselineY);
            g.setColor(new Color(55, 55, 55));
            g.setFont(new Font("SansSerif", Font.PLAIN, 28));
            g.drawString("\u00B0F", rightX + 8, baselineY - 4);
        }

        private void drawTriangleButton(Graphics2D g, Rectangle2D.Double r, boolean up) {
            Path2D.Double tri = new Path2D.Double();
            double cx = r.getCenterX();
            if (up) {
                tri.moveTo(cx, r.y + 2);
                tri.lineTo(r.x + r.width - 2, r.y + r.height - 2);
                tri.lineTo(r.x + 2, r.y + r.height - 2);
                tri.closePath();
                g.setPaint(new GradientPaint((float) cx, (float) r.y, new Color(115, 178, 205),
                        (float) cx, (float) (r.y + r.height), new Color(36, 98, 136)));
            } else {
                tri.moveTo(r.x + 2, r.y + 2);
                tri.lineTo(r.x + r.width - 2, r.y + 2);
                tri.lineTo(cx, r.y + r.height - 2);
                tri.closePath();
                g.setPaint(new GradientPaint((float) cx, (float) r.y, new Color(108, 198, 186),
                        (float) cx, (float) (r.y + r.height), new Color(40, 138, 128)));
            }
            g.fill(tri);
            g.setColor(new Color(150, 165, 175));
            g.setStroke(new BasicStroke(1.6f));
            g.draw(tri);
        }

        private void drawStatusLamp(Graphics2D g, int x, int y, int d) {
            g.setColor(new Color(190, 195, 200));
            g.fillOval(x - 2, y - 2, d + 4, d + 4);
            Color core;
            Color hi;
            if (!connected) {
                core = new Color(28, 30, 34);
                hi = new Color(95, 98, 105);
            } else if (heaterOn) {
                core = new Color(220, 75, 25);
                hi = new Color(255, 190, 110);
            } else {
                core = new Color(34, 165, 74);
                hi = new Color(145, 240, 170);
            }
            g.setPaint(new RadialGradientPaint(new Point2D.Float(x + d * 0.35f, y + d * 0.35f), d * 0.65f,
                    new float[] {0f, 1f}, new Color[] {hi, core}));
            g.fillOval(x, y, d, d);
        }
    }
}
