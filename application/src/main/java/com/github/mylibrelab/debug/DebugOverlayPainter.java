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

package com.github.mylibrelab.debug;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.Stroke;
import java.awt.geom.Path2D;

import VisualLogic.Draht;
import VisualLogic.Element;
import VisualLogic.PolyPoint;
import VisualLogic.VMObject;

/**
 * Paints live debugger overlays (breakpoint badges, active pause highlight, and floating wire
 * probe pills with mini sparklines) directly on top of a circuit {@link VMObject}.
 */
public final class DebugOverlayPainter {

    private static final Color BREAKPOINT_FILL = new Color(217, 48, 37);
    private static final Color BREAKPOINT_DISABLED = new Color(150, 150, 150);
    private static final Color BREAKPOINT_COND_MARK = new Color(255, 213, 79);
    private static final Color PAUSED_HALO = new Color(245, 158, 11);
    private static final Color PROBE_BG = new Color(24, 34, 48, 228);
    private static final Color PROBE_BORDER = new Color(56, 189, 248);
    private static final Color PROBE_TEXT = new Color(241, 245, 249);
    private static final Color SPARKLINE_COLOR = new Color(52, 211, 153);
    private static final Font PROBE_FONT = new Font(Font.MONOSPACED, Font.BOLD, 11);
    private static final int BADGE_DIAMETER = 12;
    private static final int SPARKLINE_WIDTH = 36;
    private static final int SPARKLINE_HEIGHT = 12;

    private DebugOverlayPainter() {}

    /**
     * Paints all active breakpoints and live probes belonging to {@code vm}.
     */
    public static void paint(final Graphics g, final VMObject vm, final DebugSession session) {
        if (g == null || vm == null || session == null || !session.hasActiveDebugHooks()) {
            return;
        }
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int scopeId = WireKey.scopeOf(vm);
            DebugSession.HitInfo activeHit = session.getActiveHit();
            paintElementBreakpoints(g2, vm, session, scopeId, activeHit);
            paintWireOverlays(g2, vm, session, activeHit);
        } finally {
            g2.dispose();
        }
    }

    private static void paintElementBreakpoints(final Graphics2D g2, final VMObject vm,
            final DebugSession session, final int scopeId, final DebugSession.HitInfo activeHit) {
        int count = vm.getElementCount();
        for (int i = 0; i < count; i++) {
            Element el = vm.getElement(i);
            Breakpoint bp = el == null ? null : session.getElementBreakpoint(scopeId, el.getID());
            if (bp != null) {
                boolean pausedHere = isPausedOnElement(activeHit, scopeId, el.getID());
                if (pausedHere) {
                    paintPausedElementHalo(g2, el);
                }
                paintBreakpointBadge(g2, el.getX() + 2, el.getY() + 2, bp, pausedHere);
            }
        }
    }

    private static boolean isPausedOnElement(final DebugSession.HitInfo activeHit,
            final int scopeId, final int elementId) {
        return activeHit != null
                && !activeHit.breakpoint().isWireBreakpoint()
                && activeHit.breakpoint().getScopeId() == scopeId
                && activeHit.breakpoint().getElementId() == elementId;
    }

    private static void paintWireOverlays(final Graphics2D g2, final VMObject vm,
            final DebugSession session, final DebugSession.HitInfo activeHit) {
        int count = vm.getDrahtCount();
        for (int i = 0; i < count; i++) {
            Draht draht = vm.getDraht(i);
            if (draht != null) {
                paintSingleWireOverlay(g2, vm, draht, session, activeHit);
            }
        }
    }

    private static void paintSingleWireOverlay(final Graphics2D g2, final VMObject vm, final Draht draht,
            final DebugSession session, final DebugSession.HitInfo activeHit) {
        WireKey key = WireKey.of(draht);
        Breakpoint bp = session.getWireBreakpoint(key);
        ProbeReading reading = session.getProbeReading(key);
        if (bp == null && reading == null) {
            return;
        }
        Point anchor = wireMidpoint(draht);
        if (anchor == null) {
            return;
        }
        if (bp != null) {
            boolean pausedHere = activeHit != null && key.equals(activeHit.breakpoint().getWireKey());
            paintBreakpointBadge(g2, anchor.x, anchor.y, bp, pausedHere);
        }
        if (reading != null) {
            paintProbePill(g2, vm, anchor, reading);
        }
    }

    private static void paintPausedElementHalo(final Graphics2D g2, final Element el) {
        Stroke prev = g2.getStroke();
        g2.setColor(PAUSED_HALO);
        g2.setStroke(new BasicStroke(2.5f));
        g2.drawRoundRect(el.getX() - 3, el.getY() - 3, el.getWidth() + 6, el.getHeight() + 6, 8, 8);
        g2.setStroke(prev);
    }

    private static void paintBreakpointBadge(final Graphics2D g2, final int cx, final int cy,
            final Breakpoint bp, final boolean pausedHere) {
        int r = BADGE_DIAMETER / 2;
        if (pausedHere) {
            g2.setColor(PAUSED_HALO);
            g2.fillOval(cx - r - 3, cy - r - 3, BADGE_DIAMETER + 6, BADGE_DIAMETER + 6);
        }
        g2.setColor(bp.isEnabled() ? BREAKPOINT_FILL : BREAKPOINT_DISABLED);
        g2.fillOval(cx - r, cy - r, BADGE_DIAMETER, BADGE_DIAMETER);
        g2.setColor(Color.WHITE);
        g2.setStroke(new BasicStroke(1.5f));
        g2.drawOval(cx - r, cy - r, BADGE_DIAMETER, BADGE_DIAMETER);
        if (bp.isConditional()) {
            g2.setColor(BREAKPOINT_COND_MARK);
            g2.fillOval(cx - 2, cy - 2, 4, 4);
        }
    }

    private static void paintProbePill(final Graphics2D g2, final VMObject vm, final Point anchor,
            final ProbeReading reading) {
        g2.setFont(PROBE_FONT);
        FontMetrics fm = g2.getFontMetrics();
        String text = reading.formattedValue();
        double[] spark = reading.getRecentNumericValues();
        boolean drawSpark = spark.length >= 2;
        int padX = 7;
        int padY = 3;
        int textW = fm.stringWidth(text);
        int pillW = padX * 2 + textW + (drawSpark ? SPARKLINE_WIDTH + 6 : 0);
        int pillH = Math.max(fm.getHeight() + padY * 2, SPARKLINE_HEIGHT + padY * 2);

        int x = Math.max(4, Math.min(anchor.x - pillW / 2, Math.max(4, vm.getWidth() - pillW - 4)));
        int y = anchor.y - pillH - 8;
        if (y < 4) {
            y = anchor.y + 8;
        }

        g2.setColor(PROBE_BORDER);
        g2.fillOval(anchor.x - 3, anchor.y - 3, 6, 6);

        g2.setColor(PROBE_BG);
        g2.fillRoundRect(x, y, pillW, pillH, 8, 8);
        g2.setColor(PROBE_BORDER);
        g2.setStroke(new BasicStroke(1.2f));
        g2.drawRoundRect(x, y, pillW, pillH, 8, 8);

        g2.setColor(PROBE_TEXT);
        int baseline = y + (pillH - fm.getHeight()) / 2 + fm.getAscent();
        g2.drawString(text, x + padX, baseline);

        if (drawSpark) {
            paintSparkline(g2, x + padX + textW + 6, y + (pillH - SPARKLINE_HEIGHT) / 2, spark);
        }
    }

    private static void paintSparkline(final Graphics2D g2, final int x, final int y, final double[] values) {
        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;
        for (double v : values) {
            if (v < min) {
                min = v;
            }
            if (v > max) {
                max = v;
            }
        }
        double span = max - min;
        Path2D path = new Path2D.Double();
        for (int i = 0; i < values.length; i++) {
            double px = x + ((double) i / (values.length - 1)) * SPARKLINE_WIDTH;
            double norm = span > 0 ? (values[i] - min) / span : 0.5;
            double py = y + SPARKLINE_HEIGHT - norm * SPARKLINE_HEIGHT;
            if (i == 0) {
                path.moveTo(px, py);
            } else {
                path.lineTo(px, py);
            }
        }
        g2.setColor(SPARKLINE_COLOR);
        g2.setStroke(new BasicStroke(1.2f));
        g2.draw(path);
    }

    static Point wireMidpoint(final Draht draht) {
        int size = draht.getPolySize();
        if (size <= 0) {
            return null;
        }
        if (size == 1) {
            PolyPoint p = draht.getPoint(0);
            return new Point(p.getX(), p.getY());
        }
        int bestIdx = 0;
        double bestLen = -1;
        for (int i = 0; i < size - 1; i++) {
            PolyPoint a = draht.getPoint(i);
            PolyPoint b = draht.getPoint(i + 1);
            double len = Math.hypot((double) b.getX() - a.getX(), (double) b.getY() - a.getY());
            if (len > bestLen) {
                bestLen = len;
                bestIdx = i;
            }
        }
        PolyPoint a = draht.getPoint(bestIdx);
        PolyPoint b = draht.getPoint(bestIdx + 1);
        return new Point((a.getX() + b.getX()) / 2, (a.getY() + b.getY()) / 2);
    }
}
