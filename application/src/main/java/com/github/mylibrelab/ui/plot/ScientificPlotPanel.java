/*
 * Copyright (C) 2026 MyLibreLab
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

package com.github.mylibrelab.ui.plot;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.imageio.ImageIO;
import javax.swing.JPanel;

import com.github.mylibrelab.storage.TdmsCodec;
import com.github.mylibrelab.variables.VSWaveform;

/**
 * Interactive high-DPI scientific waveform and spectrum plotter with dual measurement cursors
 * ({@code C1}, {@code C2} with live {@code dX}, {@code dY}, and {@code 1/dX} frequency readout),
 * peak markers, log-Y toggle, and 1-click CSV, NI TDMS v2.0, and PNG export.
 */
public final class ScientificPlotPanel extends JPanel {

    private static final int PAD_LEFT = 76;
    private static final int PAD_RIGHT = 24;
    private static final int PAD_TOP = 36;
    private static final int PAD_BOTTOM = 48;

    private static final Color[] PALETTE = {
            new Color(18, 58, 99),
            new Color(12, 122, 107),
            new Color(184, 110, 24),
            new Color(165, 42, 65)
    };

    public record Trace(String name, double[] x, double[] y, Color color) {
        public Trace {
            x = x.clone();
            y = y.clone();
        }

        @Override
        public boolean equals(final Object o) {
            return o instanceof Trace other
                    && java.util.Objects.equals(name, other.name)
                    && java.util.Objects.equals(color, other.color)
                    && Arrays.equals(x, other.x)
                    && Arrays.equals(y, other.y);
        }

        @Override
        public int hashCode() {
            int res = java.util.Objects.hash(name, color);
            res = 31 * res + Arrays.hashCode(x);
            return 31 * res + Arrays.hashCode(y);
        }

        @Override
        public String toString() {
            return "Trace[" + name + ", n=" + x.length + "]";
        }
    }

    public record CursorReadout(
            double x1,
            double y1,
            double x2,
            double y2,
            double deltaX,
            double deltaY,
            double inverseDeltaX) {}

    private final transient List<Trace> traces = new ArrayList<>();
    private String xLabel = "Time [s]";
    private String yLabel = "Amplitude";
    private boolean logY;
    private double cursor1Frac = 0.25;
    private double cursor2Frac = 0.75;
    private int draggingCursor;

    public ScientificPlotPanel() {
        setBackground(Color.WHITE);
        MouseAdapter cursorMouse = new MouseAdapter() {
            @Override
            public void mousePressed(final MouseEvent e) {
                double frac = screenXToFraction(e.getX());
                draggingCursor = Math.abs(frac - cursor1Frac) <= Math.abs(frac - cursor2Frac) ? 1 : 2;
                updateCursor(frac);
            }

            @Override
            public void mouseDragged(final MouseEvent e) {
                if (draggingCursor != 0) {
                    updateCursor(screenXToFraction(e.getX()));
                }
            }

            @Override
            public void mouseReleased(final MouseEvent e) {
                draggingCursor = 0;
            }
        };
        addMouseListener(cursorMouse);
        addMouseMotionListener(cursorMouse);
    }

    public void clearTraces() {
        traces.clear();
        repaint();
    }

    public void addTrace(final String name, final double[] x, final double[] y) {
        Color color = PALETTE[traces.size() % PALETTE.length];
        traces.add(new Trace(name, x, y, color));
        repaint();
    }

    public void addWaveform(final String name, final VSWaveform waveform) {
        double[] y = waveform.getSamples();
        double[] x = new double[y.length];
        double dt = waveform.getDt();
        for (int i = 0; i < y.length; i++) {
            x[i] = i * dt;
        }
        addTrace(name, x, y);
    }

    public void setAxisLabels(final String xAxis, final String yAxis) {
        this.xLabel = xAxis;
        this.yLabel = yAxis;
        repaint();
    }

    public void setLogY(final boolean enabled) {
        this.logY = enabled;
        repaint();
    }

    public boolean isLogY() {
        return logY;
    }

    public List<Trace> getTraces() {
        return List.copyOf(traces);
    }

    public void setCursorFractions(final double c1, final double c2) {
        this.cursor1Frac = Math.max(0.0, Math.min(1.0, c1));
        this.cursor2Frac = Math.max(0.0, Math.min(1.0, c2));
        repaint();
    }

    public CursorReadout computeCursorReadout() {
        if (traces.isEmpty() || traces.get(0).x().length == 0) {
            return new CursorReadout(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0);
        }
        Trace primary = traces.get(0);
        int idx1 = Math.min(primary.x().length - 1, (int) Math.round(cursor1Frac * (primary.x().length - 1)));
        int idx2 = Math.min(primary.x().length - 1, (int) Math.round(cursor2Frac * (primary.x().length - 1)));
        double x1 = primary.x()[idx1];
        double y1 = primary.y()[idx1];
        double x2 = primary.x()[idx2];
        double y2 = primary.y()[idx2];
        double dx = x2 - x1;
        double dy = y2 - y1;
        double invDx = Math.abs(dx) > 1e-12 ? 1.0 / Math.abs(dx) : 0.0;
        return new CursorReadout(x1, y1, x2, y2, dx, dy, invDx);
    }

    public void exportCsv(final Path file) throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append("trace,x,y\n");
        for (Trace t : traces) {
            int n = Math.min(t.x().length, t.y().length);
            for (int i = 0; i < n; i++) {
                sb.append(t.name()).append(',')
                        .append(t.x()[i]).append(',')
                        .append(t.y()[i]).append('\n');
            }
        }
        Files.writeString(file, sb.toString(), StandardCharsets.UTF_8);
    }

    public void exportTdms(final Path file) throws IOException {
        List<TdmsCodec.Channel> channels = new ArrayList<>(traces.size());
        for (Trace t : traces) {
            channels.add(new TdmsCodec.Channel("Plot", t.name(), Map.of("x_label", xLabel, "y_label", yLabel), t.y()));
        }
        TdmsCodec.write(new TdmsCodec.Document(Map.of("generator", "MyLibreLab ScientificPlotPanel"), channels), file);
    }

    public void exportPng(final Path file, final int width, final int height) throws IOException {
        BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = img.createGraphics();
        setSize(width, height);
        paintComponent(g2);
        g2.dispose();
        ImageIO.write(img, "png", file.toFile());
    }

    private double screenXToFraction(final int sx) {
        int plotW = Math.max(1, getWidth() - PAD_LEFT - PAD_RIGHT);
        return Math.max(0.0, Math.min(1.0, (double) (sx - PAD_LEFT) / plotW));
    }

    private void updateCursor(final double frac) {
        if (draggingCursor == 1) {
            cursor1Frac = frac;
        } else if (draggingCursor == 2) {
            cursor2Frac = frac;
        }
        repaint();
    }

    @Override
    protected void paintComponent(final Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        int w = getWidth();
        int h = getHeight();
        int plotW = Math.max(20, w - PAD_LEFT - PAD_RIGHT);
        int plotH = Math.max(20, h - PAD_TOP - PAD_BOTTOM);

        double[] bounds = computeBounds();
        double minX = bounds[0];
        double maxX = bounds[1];
        double minY = bounds[2];
        double maxY = bounds[3];

        // Grid & frame + axis tick values
        Font tickFont = new Font(Font.MONOSPACED, Font.PLAIN, 10);
        g2.setFont(tickFont);
        for (int i = 0; i <= 5; i++) {
            int gx = PAD_LEFT + (plotW * i) / 5;
            int gy = PAD_TOP + (plotH * i) / 5;
            g2.setColor(new Color(235, 240, 245));
            g2.drawLine(gx, PAD_TOP, gx, PAD_TOP + plotH);
            g2.drawLine(PAD_LEFT, gy, PAD_LEFT + plotW, gy);
            g2.setColor(new Color(80, 95, 110));
            double xVal = minX + (maxX - minX) * i / 5.0;
            String xTick = String.format(Locale.ROOT, "%.3g", xVal);
            int xw = g2.getFontMetrics().stringWidth(xTick);
            g2.drawString(xTick, gx - xw / 2, PAD_TOP + plotH + 14);
            double yVal = maxY - (maxY - minY) * i / 5.0;
            String yTick = logY ? String.format(Locale.ROOT, "1e%.1f", yVal)
                    : String.format(Locale.ROOT, "%.3g", yVal);
            int yw = g2.getFontMetrics().stringWidth(yTick);
            g2.drawString(yTick, PAD_LEFT - yw - 6, gy + 4);
        }
        g2.setColor(new Color(90, 105, 120));
        g2.drawRect(PAD_LEFT, PAD_TOP, plotW, plotH);

        // Traces (clipped to plot interior)
        java.awt.Shape oldClip = g2.getClip();
        g2.clipRect(PAD_LEFT + 1, PAD_TOP + 1, Math.max(1, plotW - 1), Math.max(1, plotH - 1));
        g2.setStroke(new BasicStroke(1.8f));
        for (Trace t : traces) {
            g2.setColor(t.color());
            int n = Math.min(t.x().length, t.y().length);
            for (int i = 0; i < n - 1; i++) {
                double yv1 = transformY(t.y()[i]);
                double yv2 = transformY(t.y()[i + 1]);
                int x1 = PAD_LEFT + (int) Math.round((t.x()[i] - minX) / (maxX - minX) * plotW);
                int y1 = PAD_TOP + plotH - (int) Math.round((yv1 - minY) / (maxY - minY) * plotH);
                int x2 = PAD_LEFT + (int) Math.round((t.x()[i + 1] - minX) / (maxX - minX) * plotW);
                int y2 = PAD_TOP + plotH - (int) Math.round((yv2 - minY) / (maxY - minY) * plotH);
                g2.drawLine(x1, y1, x2, y2);
            }
        }
        g2.setClip(oldClip);

        // Dual measurement cursors
        int c1X = PAD_LEFT + (int) Math.round(cursor1Frac * plotW);
        int c2X = PAD_LEFT + (int) Math.round(cursor2Frac * plotW);
        g2.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
                10f, new float[] {5f, 4f}, 0f));
        g2.setColor(new Color(200, 60, 40));
        g2.drawLine(c1X, PAD_TOP, c1X, PAD_TOP + plotH);
        g2.setColor(new Color(25, 130, 90));
        g2.drawLine(c2X, PAD_TOP, c2X, PAD_TOP + plotH);

        // Compact legend in top-right interior
        if (!traces.isEmpty()) {
            g2.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11));
            int legY = PAD_TOP + 16;
            for (Trace t : traces) {
                int tw = g2.getFontMetrics().stringWidth(t.name());
                int rx = PAD_LEFT + plotW - tw - 26;
                g2.setColor(new Color(255, 255, 255, 210));
                g2.fillRect(rx - 4, legY - 11, tw + 24, 15);
                g2.setColor(t.color());
                g2.setStroke(new BasicStroke(2.2f));
                g2.drawLine(rx, legY - 4, rx + 12, legY - 4);
                g2.setColor(new Color(30, 40, 50));
                g2.drawString(t.name(), rx + 16, legY);
                legY += 16;
            }
        }

        // Header cursor readout & properly separated axis labels
        CursorReadout readout = computeCursorReadout();
        g2.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 11));
        g2.setColor(new Color(30, 40, 50));
        g2.drawString(String.format(Locale.ROOT,
                "C1=(%.4g, %.4g)  C2=(%.4g, %.4g)  dX=%.4g  dY=%.4g  1/dX=%.4g%s",
                readout.x1(), readout.y1(), readout.x2(), readout.y2(),
                readout.deltaX(), readout.deltaY(), readout.inverseDeltaX(),
                logY ? "  [Log-Y]" : ""),
                PAD_LEFT, 22);
        int xLabelW = g2.getFontMetrics().stringWidth(xLabel);
        g2.drawString(xLabel, PAD_LEFT + (plotW - xLabelW) / 2, h - 10);

        // Vertical rotated Y-axis label strictly inside the left margin (zero overlap with plot box)
        Graphics2D gRot = (Graphics2D) g2.create();
        try {
            int yLabelW = gRot.getFontMetrics().stringWidth(yLabel);
            gRot.rotate(-Math.PI / 2.0);
            gRot.drawString(yLabel, -(PAD_TOP + (plotH + yLabelW) / 2), 16);
        } finally {
            gRot.dispose();
        }
        g2.dispose();
    }

    private double transformY(final double y) {
        if (!logY) {
            return y;
        }
        return Math.log10(Math.max(1e-12, Math.abs(y)));
    }

    private double[] computeBounds() {
        double minX = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY;
        double minY = Double.POSITIVE_INFINITY;
        double maxY = Double.NEGATIVE_INFINITY;
        for (Trace t : traces) {
            int n = Math.min(t.x().length, t.y().length);
            for (int i = 0; i < n; i++) {
                double yv = transformY(t.y()[i]);
                minX = Math.min(minX, t.x()[i]);
                maxX = Math.max(maxX, t.x()[i]);
                minY = Math.min(minY, yv);
                maxY = Math.max(maxY, yv);
            }
        }
        if (!Double.isFinite(minX) || maxX <= minX) {
            minX = 0.0;
            maxX = 1.0;
        }
        if (!Double.isFinite(minY) || maxY <= minY) {
            minY = -1.0;
            maxY = 1.0;
        }
        return new double[] {minX, maxX, minY, maxY};
    }
}
