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

package com.github.mylibrelab.ui.canvas;

import java.awt.AWTEvent;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.DoubleConsumer;

import javax.swing.JComponent;
import javax.swing.JLayer;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;
import javax.swing.plaf.LayerUI;

import VisualLogic.BasisPanel;
import VisualLogic.Draht;
import VisualLogic.Element;
import VisualLogic.PolyPoint;
import VisualLogic.VMObject;

/**
 * Adds smooth vector zoom (25% to 400%), fit-to-window, cursor-anchored Ctrl+Wheel zoom, and
 * middle-mouse panning around a {@link BasisPanel} inside a {@link JScrollPane}.
 *
 * <p>
 * At 100% zoom, Swing mouse events pass directly to the underlying {@link BasisPanel} without any
 * interception overhead. At other zoom factors, an event overlay inverse-transforms screen
 * coordinates into model coordinates before dispatching to the target component inside the panel.
 */
public final class CanvasViewport {

    public static final double MIN_ZOOM = 0.25;
    public static final double MAX_ZOOM = 4.0;
    public static final double FIT_MAX_ZOOM = 2.0;
    public static final int FIT_MARGIN_PX = 32;

    private static final double[] ZOOM_STEPS =
            {0.25, 0.33, 0.50, 0.67, 0.75, 0.85, 1.0, 1.25, 1.50, 2.0, 2.50, 3.0, 4.0};
    private static final double EPSILON = 1e-4;

    private final BasisPanel basisPanel;
    private final JScrollPane scrollPane;
    private final ZoomSurface surface;
    private final JLayer<ZoomSurface> layer;
    private final List<DoubleConsumer> zoomListeners = new CopyOnWriteArrayList<>();

    private double zoom = 1.0;

    /** Computed zoom and scroll position for fitting a diagram inside a viewport. */
    public static final class FitTransform {
        public final double zoom;
        public final Point viewPosition;

        public FitTransform(final double zoom, final Point viewPosition) {
            this.zoom = zoom;
            this.viewPosition = viewPosition;
        }
    }

    public CanvasViewport(final BasisPanel basisPanel, final JScrollPane scrollPane) {
        this.basisPanel = Objects.requireNonNull(basisPanel, "basisPanel");
        this.scrollPane = Objects.requireNonNull(scrollPane, "scrollPane");
        this.surface = new ZoomSurface();
        this.layer = new JLayer<>(surface, new PanZoomLayerUI());
        scrollPane.setViewportView(layer);
    }

    public JComponent getComponent() {
        return layer;
    }

    public BasisPanel getBasisPanel() {
        return basisPanel;
    }

    public JScrollPane getScrollPane() {
        return scrollPane;
    }

    public double getZoom() {
        return zoom;
    }

    public int getZoomPercent() {
        return (int) Math.round(zoom * 100.0);
    }

    public void addZoomListener(final DoubleConsumer listener) {
        zoomListeners.add(Objects.requireNonNull(listener, "listener"));
    }

    public void zoomIn() {
        setZoomAtViewportCenter(computeNextZoomStep(zoom));
    }

    public void zoomOut() {
        setZoomAtViewportCenter(computePreviousZoomStep(zoom));
    }

    public void resetZoom() {
        setZoomAtViewportCenter(1.0);
    }

    public void setZoom(final double factor) {
        setZoomAtViewportCenter(factor);
    }

    /**
     * Scales the canvas so all elements and wires fit comfortably inside the visible scroll pane.
     */
    public void fitToWindow() {
        Rectangle bounds = computeContentBounds(basisPanel.vmObject);
        Dimension viewportSize = scrollPane.getViewport().getExtentSize();
        FitTransform fit = computeFitTransform(bounds, viewportSize);
        applyZoom(fit.zoom, fit.viewPosition);
    }

    /** Zooms while keeping the model point currently at {@code viewportAnchor} fixed on screen. */
    public void setZoomAt(final double targetZoom, final Point viewportAnchor) {
        double clamped = clampZoom(targetZoom);
        if (Math.abs(clamped - zoom) < EPSILON) {
            return;
        }
        JViewport viewport = scrollPane.getViewport();
        Point oldView = viewport.getViewPosition();
        double modelX = (oldView.x + viewportAnchor.x) / zoom;
        double modelY = (oldView.y + viewportAnchor.y) / zoom;
        int newViewX = Math.max(0, (int) Math.round(modelX * clamped - viewportAnchor.x));
        int newViewY = Math.max(0, (int) Math.round(modelY * clamped - viewportAnchor.y));
        applyZoom(clamped, new Point(newViewX, newViewY));
    }

    public static double clampZoom(final double factor) {
        if (!Double.isFinite(factor)) {
            return 1.0;
        }
        return Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, factor));
    }

    public static double computeNextZoomStep(final double current) {
        for (double step : ZOOM_STEPS) {
            if (step > current + EPSILON) {
                return step;
            }
        }
        return MAX_ZOOM;
    }

    public static double computePreviousZoomStep(final double current) {
        for (int i = ZOOM_STEPS.length - 1; i >= 0; i--) {
            if (ZOOM_STEPS[i] < current - EPSILON) {
                return ZOOM_STEPS[i];
            }
        }
        return MIN_ZOOM;
    }

    /**
     * Computes the zoom factor and scroll origin that centers {@code contentBounds} in the viewport.
     */
    public static FitTransform computeFitTransform(final Rectangle contentBounds, final Dimension viewportSize) {
        if (contentBounds == null || contentBounds.isEmpty() || viewportSize == null
                || viewportSize.width <= 2 * FIT_MARGIN_PX || viewportSize.height <= 2 * FIT_MARGIN_PX) {
            return new FitTransform(1.0, new Point(0, 0));
        }
        double availW = viewportSize.width - 2.0 * FIT_MARGIN_PX;
        double availH = viewportSize.height - 2.0 * FIT_MARGIN_PX;
        double scale = Math.min(availW / contentBounds.width, availH / contentBounds.height);
        double clamped = Math.max(MIN_ZOOM, Math.min(FIT_MAX_ZOOM, scale));

        double centerX = contentBounds.getCenterX() * clamped;
        double centerY = contentBounds.getCenterY() * clamped;
        int vx = Math.max(0, (int) Math.round(centerX - viewportSize.width / 2.0));
        int vy = Math.max(0, (int) Math.round(centerY - viewportSize.height / 2.0));
        return new FitTransform(clamped, new Point(vx, vy));
    }

    /** Converts a coordinate in scaled screen space back into unscaled diagram model space. */
    public static Point toModelPoint(final Point scaledPoint, final double zoomFactor) {
        return new Point((int) Math.round(scaledPoint.x / zoomFactor), (int) Math.round(scaledPoint.y / zoomFactor));
    }

    private static Rectangle computeContentBounds(final VMObject vm) {
        if (vm == null) {
            return new Rectangle();
        }
        Rectangle union = null;
        for (int i = 0; i < vm.getElementCount(); i++) {
            Element el = vm.getElement(i);
            Rectangle r = new Rectangle(el.getX(), el.getY(), el.getWidth(), el.getHeight());
            union = union == null ? r : union.union(r);
        }
        for (int i = 0; i < vm.getDrahtCount(); i++) {
            Draht wire = vm.getDraht(i);
            for (int j = 0; j < wire.getPolySize(); j++) {
                PolyPoint pt = wire.getPoint(j);
                Rectangle r = new Rectangle(pt.getX(), pt.getY(), 1, 1);
                union = union == null ? r : union.union(r);
            }
        }
        return union == null ? new Rectangle() : union;
    }

    private void setZoomAtViewportCenter(final double targetZoom) {
        Dimension extent = scrollPane.getViewport().getExtentSize();
        setZoomAt(targetZoom, new Point(extent.width / 2, extent.height / 2));
    }

    private void applyZoom(final double targetZoom, final Point newViewPosition) {
        this.zoom = clampZoom(targetZoom);
        surface.updateScaledGeometry();
        scrollPane.getViewport().setViewPosition(clampViewPosition(newViewPosition));
        surface.revalidate();
        layer.repaint();
        for (DoubleConsumer listener : zoomListeners) {
            listener.accept(this.zoom);
        }
    }

    private Point clampViewPosition(final Point requested) {
        Dimension viewSize = surface.getPreferredSize();
        Dimension extent = scrollPane.getViewport().getExtentSize();
        int maxX = Math.max(0, viewSize.width - extent.width);
        int maxY = Math.max(0, viewSize.height - extent.height);
        return new Point(Math.max(0, Math.min(maxX, requested.x)), Math.max(0, Math.min(maxY, requested.y)));
    }

    private final class ZoomSurface extends JPanel {

        private final EventOverlay overlay = new EventOverlay();

        ZoomSurface() {
            super(null);
            setOpaque(false);
            Dimension baseSize = basisPanel.getPreferredSize();
            basisPanel.setBounds(0, 0, baseSize.width, baseSize.height);
            overlay.setVisible(false);
            // Overlay is added first so it sits above basisPanel in Swing Z-order when visible.
            add(overlay);
            add(basisPanel);
            updateScaledGeometry();
        }

        void updateScaledGeometry() {
            Dimension baseSize = basisPanel.getPreferredSize();
            basisPanel.setBounds(0, 0, baseSize.width, baseSize.height);
            int scaledW = Math.max(1, (int) Math.ceil(baseSize.width * zoom));
            int scaledH = Math.max(1, (int) Math.ceil(baseSize.height * zoom));
            setPreferredSize(new Dimension(scaledW, scaledH));
            overlay.setBounds(0, 0, scaledW, scaledH);
            overlay.setVisible(Math.abs(zoom - 1.0) >= EPSILON);
        }

        @Override
        public void paint(final Graphics g) {
            if (Math.abs(zoom - 1.0) < EPSILON) {
                super.paint(g);
                return;
            }
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g2.scale(zoom, zoom);
                basisPanel.paint(g2);
            } finally {
                g2.dispose();
            }
        }
    }

    /**
     * Transparent overlay active only when {@code zoom != 1.0}, mapping scaled mouse events into
     * model coordinates and preserving drag targets across press/drag/release sequences.
     */
    private final class EventOverlay extends JComponent {

        private Component dragTarget;

        EventOverlay() {
            setOpaque(false);
            MouseAdapter forwarder = new MouseAdapter() {
                @Override
                public void mousePressed(final MouseEvent e) {
                    forward(e, true, false);
                }

                @Override
                public void mouseReleased(final MouseEvent e) {
                    forward(e, false, true);
                }

                @Override
                public void mouseClicked(final MouseEvent e) {
                    forward(e, false, false);
                }

                @Override
                public void mouseDragged(final MouseEvent e) {
                    forward(e, false, false);
                }

                @Override
                public void mouseMoved(final MouseEvent e) {
                    forward(e, false, false);
                }
            };
            addMouseListener(forwarder);
            addMouseMotionListener(forwarder);
        }

        private void forward(final MouseEvent e, final boolean isPress, final boolean isRelease) {
            Point modelPt = toModelPoint(e.getPoint(), zoom);
            Component target = resolveTarget(modelPt, isPress, isRelease);
            if (target == null) {
                return;
            }
            Point local = SwingUtilities.convertPoint(basisPanel, modelPt, target);
            MouseEvent scaled = new MouseEvent(target, e.getID(), e.getWhen(), e.getModifiersEx(), local.x, local.y,
                    e.getXOnScreen(), e.getYOnScreen(), e.getClickCount(), e.isPopupTrigger(), e.getButton());
            target.dispatchEvent(scaled);
            layer.repaint();
        }

        private Component resolveTarget(final Point modelPt, final boolean isPress, final boolean isRelease) {
            if (isPress) {
                dragTarget = SwingUtilities.getDeepestComponentAt(basisPanel, modelPt.x, modelPt.y);
                return dragTarget;
            }
            if (isRelease) {
                Component t = dragTarget != null ? dragTarget
                        : SwingUtilities.getDeepestComponentAt(basisPanel, modelPt.x, modelPt.y);
                dragTarget = null;
                return t;
            }
            if (dragTarget != null) {
                return dragTarget;
            }
            return SwingUtilities.getDeepestComponentAt(basisPanel, modelPt.x, modelPt.y);
        }
    }

    /** Handles Ctrl+Wheel zoom and Middle-Mouse panning at all zoom levels (including 100%). */
    private final class PanZoomLayerUI extends LayerUI<ZoomSurface> {

        private Point panStartScreen;
        private Point panStartView;
        private boolean panning;

        @Override
        public void installUI(final JComponent c) {
            super.installUI(c);
            if (c instanceof JLayer) {
                ((JLayer<?>) c).setLayerEventMask(
                        AWTEvent.MOUSE_EVENT_MASK | AWTEvent.MOUSE_MOTION_EVENT_MASK | AWTEvent.MOUSE_WHEEL_EVENT_MASK);
            }
        }

        @Override
        public void uninstallUI(final JComponent c) {
            if (c instanceof JLayer) {
                ((JLayer<?>) c).setLayerEventMask(0);
            }
            super.uninstallUI(c);
        }

        @Override
        protected void processMouseWheelEvent(final MouseWheelEvent e, final JLayer<? extends ZoomSurface> l) {
            if (!e.isControlDown()) {
                return;
            }
            Point anchor = SwingUtilities.convertPoint(e.getComponent(), e.getPoint(), scrollPane.getViewport());
            double next = e.getWheelRotation() < 0 ? computeNextZoomStep(zoom) : computePreviousZoomStep(zoom);
            setZoomAt(next, anchor);
            e.consume();
        }

        @Override
        protected void processMouseEvent(final MouseEvent e, final JLayer<? extends ZoomSurface> l) {
            if (e.getID() == MouseEvent.MOUSE_PRESSED && SwingUtilities.isMiddleMouseButton(e)) {
                panning = true;
                panStartScreen = e.getLocationOnScreen();
                panStartView = scrollPane.getViewport().getViewPosition();
                l.setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
                e.consume();
            } else if (e.getID() == MouseEvent.MOUSE_RELEASED && panning) {
                panning = false;
                panStartScreen = null;
                panStartView = null;
                l.setCursor(Cursor.getDefaultCursor());
                e.consume();
            }
        }

        @Override
        protected void processMouseMotionEvent(final MouseEvent e, final JLayer<? extends ZoomSurface> l) {
            if (panning && e.getID() == MouseEvent.MOUSE_DRAGGED && panStartScreen != null && panStartView != null) {
                Point now = e.getLocationOnScreen();
                int dx = now.x - panStartScreen.x;
                int dy = now.y - panStartScreen.y;
                scrollPane.getViewport()
                        .setViewPosition(clampViewPosition(new Point(panStartView.x - dx, panStartView.y - dy)));
                e.consume();
            }
        }
    }
}
