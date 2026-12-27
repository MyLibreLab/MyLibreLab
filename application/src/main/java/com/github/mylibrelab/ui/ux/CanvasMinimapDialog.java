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

package com.github.mylibrelab.ui.ux;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Frame;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.Supplier;

import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JViewport;
import javax.swing.Timer;

import VisualLogic.Basis;
import VisualLogic.Draht;
import VisualLogic.Element;
import VisualLogic.PolyPoint;
import VisualLogic.VMObject;

/**
 * Bird's-eye Navigation Minimap ({@code Ctrl+Shift+N}) mirroring LabVIEW's Navigation Window,
 * rendering all diagram elements and wires with click-and-drag viewport panning.
 */
public final class CanvasMinimapDialog extends JDialog {

    private static final int PADDING = 10;

    public record Projection(double scale, int offsetX, int offsetY, int worldWidth, int worldHeight) {
        public int toMiniX(final int worldX) {
            return offsetX + (int) Math.round(worldX * scale);
        }

        public int toMiniY(final int worldY) {
            return offsetY + (int) Math.round(worldY * scale);
        }

        public Point toWorld(final int miniX, final int miniY) {
            int wx = (int) Math.round((miniX - offsetX) / Math.max(1e-6, scale));
            int wy = (int) Math.round((miniY - offsetY) / Math.max(1e-6, scale));
            return new Point(Math.max(0, Math.min(worldWidth, wx)), Math.max(0, Math.min(worldHeight, wy)));
        }
    }

    private final Timer refreshTimer;

    public CanvasMinimapDialog(final Frame owner, final Supplier<Basis> basisSupplier,
            final Supplier<JScrollPane> scrollPaneSupplier) {
        super(owner, "Navigation Minimap", false);
        MinimapCanvas canvas = new MinimapCanvas(basisSupplier, scrollPaneSupplier);
        setContentPane(canvas);
        setSize(320, 240);
        setLocationRelativeTo(owner);

        refreshTimer = new Timer(250, e -> canvas.repaint());
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowOpened(final java.awt.event.WindowEvent e) {
                refreshTimer.start();
            }

            @Override
            public void windowClosing(final java.awt.event.WindowEvent e) {
                refreshTimer.stop();
            }
        });
    }

    public static Projection computeProjection(final int canvasW, final int canvasH,
            final int worldW, final int worldH) {
        int safeWorldW = Math.max(100, worldW);
        int safeWorldH = Math.max(100, worldH);
        int availW = Math.max(20, canvasW - 2 * PADDING);
        int availH = Math.max(20, canvasH - 2 * PADDING);
        double scale = Math.min((double) availW / safeWorldW, (double) availH / safeWorldH);
        int drawnW = (int) Math.round(safeWorldW * scale);
        int drawnH = (int) Math.round(safeWorldH * scale);
        int offX = (canvasW - drawnW) / 2;
        int offY = (canvasH - drawnH) / 2;
        return new Projection(scale, offX, offY, safeWorldW, safeWorldH);
    }

    private static final class MinimapCanvas extends JPanel {
        private final transient Supplier<Basis> basisSupplier;
        private final transient Supplier<JScrollPane> scrollPaneSupplier;

        MinimapCanvas(final Supplier<Basis> basisSupplier, final Supplier<JScrollPane> scrollPaneSupplier) {
            this.basisSupplier = basisSupplier;
            this.scrollPaneSupplier = scrollPaneSupplier;
            setBackground(new Color(245, 247, 250));
            MouseAdapter dragHandler = new MouseAdapter() {
                @Override
                public void mousePressed(final MouseEvent e) {
                    panTo(e.getX(), e.getY());
                }

                @Override
                public void mouseDragged(final MouseEvent e) {
                    panTo(e.getX(), e.getY());
                }
            };
            addMouseListener(dragHandler);
            addMouseMotionListener(dragHandler);
        }

        private void panTo(final int miniX, final int miniY) {
            Basis basis = basisSupplier.get();
            JScrollPane scrollPane = scrollPaneSupplier.get();
            if (basis == null || scrollPane == null) {
                return;
            }
            VMObject vm = basis.getCircuitBasis();
            if (vm == null) {
                return;
            }
            Projection proj = computeProjection(getWidth(), getHeight(), vm.getWidth(), vm.getHeight());
            Point worldPt = proj.toWorld(miniX, miniY);
            JViewport vp = scrollPane.getViewport();
            Dimension extent = vp.getExtentSize();
            Dimension viewSize = vp.getViewSize();
            int targetX = Math.max(0, Math.min(Math.max(0, viewSize.width - extent.width),
                    worldPt.x - extent.width / 2));
            int targetY = Math.max(0, Math.min(Math.max(0, viewSize.height - extent.height),
                    worldPt.y - extent.height / 2));
            vp.setViewPosition(new Point(targetX, targetY));
            repaint();
        }

        @Override
        protected void paintComponent(final Graphics g) {
            super.paintComponent(g);
            Basis basis = basisSupplier.get();
            if (basis == null || basis.getCircuitBasis() == null) {
                return;
            }
            VMObject vm = basis.getCircuitBasis();
            Projection proj = computeProjection(getWidth(), getHeight(), vm.getWidth(), vm.getHeight());
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            g2.setColor(Color.WHITE);
            g2.fillRect(proj.offsetX(), proj.offsetY(),
                    (int) Math.round(proj.worldWidth() * proj.scale()),
                    (int) Math.round(proj.worldHeight() * proj.scale()));
            g2.setColor(new Color(195, 205, 215));
            g2.drawRect(proj.offsetX(), proj.offsetY(),
                    (int) Math.round(proj.worldWidth() * proj.scale()),
                    (int) Math.round(proj.worldHeight() * proj.scale()));

            // Wires
            g2.setColor(new Color(110, 130, 150));
            for (Draht wire : vm.drahtLst) {
                for (int i = 0; i < wire.getPolySize() - 1; i++) {
                    PolyPoint a = wire.getPoint(i);
                    PolyPoint b = wire.getPoint(i + 1);
                    g2.drawLine(proj.toMiniX(a.getX()), proj.toMiniY(a.getY()),
                            proj.toMiniX(b.getX()), proj.toMiniY(b.getY()));
                }
            }

            // Elements
            for (Element el : vm.getElementList()) {
                int x = proj.toMiniX(el.getX());
                int y = proj.toMiniY(el.getY());
                int w = Math.max(3, (int) Math.round(el.getWidth() * proj.scale()));
                int h = Math.max(3, (int) Math.round(el.getHeight() * proj.scale()));
                g2.setColor(el.isSelected() ? new Color(33, 120, 214) : new Color(75, 95, 118));
                g2.fillRect(x, y, w, h);
            }

            // Viewport indicator rectangle
            JScrollPane scrollPane = scrollPaneSupplier.get();
            if (scrollPane != null) {
                Rectangle viewRect = scrollPane.getViewport().getViewRect();
                int vx = proj.toMiniX(viewRect.x);
                int vy = proj.toMiniY(viewRect.y);
                int vw = Math.max(8, (int) Math.round(viewRect.width * proj.scale()));
                int vh = Math.max(8, (int) Math.round(viewRect.height * proj.scale()));
                g2.setColor(new Color(33, 120, 214, 45));
                g2.fillRect(vx, vy, vw, vh);
                g2.setColor(new Color(20, 90, 180));
                g2.setStroke(new BasicStroke(1.5f));
                g2.drawRect(vx, vy, vw, vh);
            }
            g2.dispose();
        }
    }
}
