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

import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.github.mylibrelab.undo.DiagramLayoutCommand;

import VisualLogic.Draht;
import VisualLogic.Element;
import VisualLogic.PolyPoint;
import VisualLogic.VMObject;

/**
 * Multi-element alignment, equal-gap distribution, and orthogonal wire cleanup operations, all
 * integrated with {@link DiagramLayoutCommand} for single-step undo/redo.
 */
public final class DiagramAligner {

    public static final int DEFAULT_WIRE_SNAP_PX = 8;

    public enum Alignment {
        LEFT,
        CENTER_X,
        RIGHT,
        TOP,
        CENTER_Y,
        BOTTOM
    }

    public enum Distribution {
        HORIZONTAL,
        VERTICAL
    }

    private DiagramAligner() {}

    /** Aligns all selected elements in {@code vm} when at least two elements are selected. */
    public static boolean alignSelected(final VMObject vm, final Alignment alignment) {
        if (vm == null || alignment == null) {
            return false;
        }
        List<Element> selected = collectSelectedElements(vm);
        if (selected.size() < 2) {
            return false;
        }
        DiagramLayoutCommand.Snapshot before = DiagramLayoutCommand.capture(vm);
        List<Rectangle> bounds = toBounds(selected);
        List<Point> targets = computeAlignedLocations(bounds, alignment);
        applyElementLocations(selected, targets);
        return commitLayoutChange(vm, before, "Align " + alignment.name().toLowerCase());
    }

    /** Distributes three or more selected elements with equal gaps between the outermost two. */
    public static boolean distributeSelected(final VMObject vm, final Distribution distribution) {
        if (vm == null || distribution == null) {
            return false;
        }
        List<Element> selected = collectSelectedElements(vm);
        if (selected.size() < 3) {
            return false;
        }
        DiagramLayoutCommand.Snapshot before = DiagramLayoutCommand.capture(vm);
        List<Rectangle> bounds = toBounds(selected);
        List<Point> targets = computeDistributedLocations(bounds, distribution);
        applyElementLocations(selected, targets);
        return commitLayoutChange(vm, before, "Distribute " + distribution.name().toLowerCase());
    }

    /**
     * Straightens near-orthogonal interior wire segments (within {@value #DEFAULT_WIRE_SNAP_PX} px)
     * across selected wires, or all wires when none are selected, while preserving pin endpoints.
     */
    public static boolean cleanUpWires(final VMObject vm) {
        if (vm == null || vm.getDrahtCount() == 0) {
            return false;
        }
        DiagramLayoutCommand.Snapshot before = DiagramLayoutCommand.capture(vm);
        boolean anySelected = hasAnySelectedWirePoint(vm);
        for (int i = 0; i < vm.getDrahtCount(); i++) {
            Draht wire = vm.getDraht(i);
            if (!anySelected || isWireSelected(wire)) {
                straightenWire(wire, DEFAULT_WIRE_SNAP_PX);
            }
        }
        return commitLayoutChange(vm, before, "Clean up wires");
    }

    /** Pure alignment coordinate calculation for unit testing and canvas execution. */
    public static List<Point> computeAlignedLocations(final List<Rectangle> rects, final Alignment alignment) {
        List<Point> result = new ArrayList<>(rects.size());
        if (rects.size() < 2) {
            for (Rectangle r : rects) {
                result.add(new Point(r.x, r.y));
            }
            return result;
        }
        int anchor = computeAnchor(rects, alignment);
        for (Rectangle r : rects) {
            result.add(alignedPoint(r, alignment, anchor));
        }
        return result;
    }

    /** Pure equal-gap distribution coordinate calculation for unit testing and canvas execution. */
    public static List<Point> computeDistributedLocations(final List<Rectangle> rects,
            final Distribution distribution) {
        List<Point> result = new ArrayList<>(rects.size());
        for (Rectangle r : rects) {
            result.add(new Point(r.x, r.y));
        }
        if (rects.size() < 3) {
            return result;
        }
        List<Integer> order = sortedIndices(rects, distribution);
        boolean horizontal = distribution == Distribution.HORIZONTAL;
        Rectangle first = rects.get(order.get(0));
        Rectangle last = rects.get(order.get(order.size() - 1));
        int spanStart = horizontal ? first.x : first.y;
        int spanEnd = horizontal ? (last.x + last.width) : (last.y + last.height);
        int totalSize = 0;
        for (int idx : order) {
            totalSize += horizontal ? rects.get(idx).width : rects.get(idx).height;
        }
        double gap = (spanEnd - spanStart - totalSize) / (double) (order.size() - 1);
        double cursor = spanStart;
        for (int idx : order) {
            Rectangle r = rects.get(idx);
            if (horizontal) {
                result.set(idx, new Point((int) Math.round(cursor), r.y));
                cursor += r.width + gap;
            } else {
                result.set(idx, new Point(r.x, (int) Math.round(cursor)));
                cursor += r.height + gap;
            }
        }
        return result;
    }

    /**
     * Snaps near-orthogonal interior wire segments onto exact horizontal/vertical lines while
     * keeping the start and end pin coordinates unchanged.
     */
    public static int[][] snapOrthogonalPolyline(final int[] xs, final int[] ys, final int snapTolerancePx) {
        int n = xs.length;
        int[] nx = xs.clone();
        int[] ny = ys.clone();
        if (n < 3) {
            return new int[][] {nx, ny};
        }
        for (int i = 1; i < n - 1; i++) {
            int dxPrev = Math.abs(nx[i] - nx[i - 1]);
            int dyPrev = Math.abs(ny[i] - ny[i - 1]);
            if (dxPrev <= snapTolerancePx && dxPrev <= dyPrev) {
                nx[i] = nx[i - 1];
            } else if (dyPrev <= snapTolerancePx) {
                ny[i] = ny[i - 1];
            }
        }
        // Align the penultimate point with the fixed end pin when nearly orthogonal.
        int last = n - 1;
        int dxEnd = Math.abs(nx[last] - nx[last - 1]);
        int dyEnd = Math.abs(ny[last] - ny[last - 1]);
        if (dxEnd <= snapTolerancePx && dxEnd <= dyEnd) {
            nx[last - 1] = nx[last];
        } else if (dyEnd <= snapTolerancePx) {
            ny[last - 1] = ny[last];
        }
        return new int[][] {nx, ny};
    }

    private static int computeAnchor(final List<Rectangle> rects, final Alignment alignment) {
        int minX = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int minY = Integer.MAX_VALUE;
        int maxY = Integer.MIN_VALUE;
        for (Rectangle r : rects) {
            minX = Math.min(minX, r.x);
            maxX = Math.max(maxX, r.x + r.width);
            minY = Math.min(minY, r.y);
            maxY = Math.max(maxY, r.y + r.height);
        }
        switch (alignment) {
            case LEFT:
                return minX;
            case CENTER_X:
                return (minX + maxX) / 2;
            case RIGHT:
                return maxX;
            case TOP:
                return minY;
            case CENTER_Y:
                return (minY + maxY) / 2;
            case BOTTOM:
                return maxY;
            default:
                return minX;
        }
    }

    private static Point alignedPoint(final Rectangle r, final Alignment alignment, final int anchor) {
        switch (alignment) {
            case LEFT:
                return new Point(anchor, r.y);
            case CENTER_X:
                return new Point(anchor - r.width / 2, r.y);
            case RIGHT:
                return new Point(anchor - r.width, r.y);
            case TOP:
                return new Point(r.x, anchor);
            case CENTER_Y:
                return new Point(r.x, anchor - r.height / 2);
            case BOTTOM:
                return new Point(r.x, anchor - r.height);
            default:
                return new Point(r.x, r.y);
        }
    }

    private static List<Integer> sortedIndices(final List<Rectangle> rects, final Distribution distribution) {
        List<Integer> indices = new ArrayList<>(rects.size());
        for (int i = 0; i < rects.size(); i++) {
            indices.add(i);
        }
        Comparator<Integer> cmp = distribution == Distribution.HORIZONTAL
                ? Comparator.comparingInt(i -> rects.get(i).x)
                : Comparator.comparingInt(i -> rects.get(i).y);
        indices.sort(cmp);
        return indices;
    }

    private static List<Element> collectSelectedElements(final VMObject vm) {
        List<Element> selected = new ArrayList<>();
        for (int i = 0; i < vm.getElementCount(); i++) {
            Element el = vm.getElement(i);
            if (el.isSelected() && !"###NODE###".equalsIgnoreCase(el.getInternName())) {
                selected.add(el);
            }
        }
        return selected;
    }

    private static List<Rectangle> toBounds(final List<Element> elements) {
        List<Rectangle> bounds = new ArrayList<>(elements.size());
        for (Element el : elements) {
            bounds.add(new Rectangle(el.getX(), el.getY(), el.getWidth(), el.getHeight()));
        }
        return bounds;
    }

    private static void applyElementLocations(final List<Element> elements, final List<Point> targets) {
        for (int i = 0; i < elements.size(); i++) {
            Point p = targets.get(i);
            elements.get(i).setLocation(p.x, p.y);
        }
    }

    private static boolean hasAnySelectedWirePoint(final VMObject vm) {
        for (int i = 0; i < vm.getDrahtCount(); i++) {
            if (isWireSelected(vm.getDraht(i))) {
                return true;
            }
        }
        return false;
    }

    private static boolean isWireSelected(final Draht wire) {
        for (int i = 0; i < wire.getPolySize(); i++) {
            if (wire.getPoint(i).isSelected()) {
                return true;
            }
        }
        return false;
    }

    private static void straightenWire(final Draht wire, final int snapTolerancePx) {
        int n = wire.getPolySize();
        if (n < 3) {
            return;
        }
        int[] xs = new int[n];
        int[] ys = new int[n];
        for (int i = 0; i < n; i++) {
            PolyPoint pt = wire.getPoint(i);
            xs[i] = pt.getX();
            ys[i] = pt.getY();
        }
        int[][] snapped = snapOrthogonalPolyline(xs, ys, snapTolerancePx);
        for (int i = 1; i < n - 1; i++) {
            wire.setPoint(i, snapped[0][i], snapped[1][i]);
        }
    }

    private static boolean commitLayoutChange(final VMObject vm, final DiagramLayoutCommand.Snapshot before,
            final String description) {
        if (vm == vm.owner.getCircuitBasis()) {
            vm.reorderWireFrames();
        }
        vm.repaint();
        var cmd = DiagramLayoutCommand.diff(vm, before, description);
        if (cmd.isEmpty()) {
            return false;
        }
        vm.owner.recordUndoCommand(cmd.get());
        return true;
    }
}
