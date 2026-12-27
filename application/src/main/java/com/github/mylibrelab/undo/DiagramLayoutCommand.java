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

package com.github.mylibrelab.undo;

import java.awt.Rectangle;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import VisualLogic.Basis;
import VisualLogic.Draht;
import VisualLogic.Element;
import VisualLogic.PolyPoint;
import VisualLogic.VMObject;

/**
 * Incremental {@link EditCommand} recording element bounds and wire polyline coordinate deltas on a
 * single {@link VMObject} (circuit or front panel).
 *
 * <p>
 * Targets are resolved dynamically by element ID and wire index against the owning {@link Basis} so
 * this command stays valid even if an earlier full snapshot is reloaded.
 */
public final class DiagramLayoutCommand implements EditCommand {

    private final Basis basis;
    private final boolean frontPanel;
    private final String description;
    private final Map<Integer, Rectangle> beforeElements;
    private final Map<Integer, Rectangle> afterElements;
    private final Map<Integer, WirePoints> beforeWires;
    private final Map<Integer, WirePoints> afterWires;

    /** Immutable pre-edit coordinate snapshot of a {@link VMObject}. */
    public static final class Snapshot {
        final Map<Integer, Rectangle> elements;
        final Map<Integer, WirePoints> wires;

        private Snapshot(final Map<Integer, Rectangle> elements, final Map<Integer, WirePoints> wires) {
            this.elements = elements;
            this.wires = wires;
        }
    }

    private static final class WirePoints {
        final int[] x;
        final int[] y;

        WirePoints(final int[] x, final int[] y) {
            this.x = x;
            this.y = y;
        }

        boolean sameAs(final WirePoints other) {
            return other != null && Arrays.equals(x, other.x) && Arrays.equals(y, other.y);
        }
    }

    private DiagramLayoutCommand(final Basis basis, final boolean frontPanel, final String description,
            final Map<Integer, Rectangle> beforeElements, final Map<Integer, Rectangle> afterElements,
            final Map<Integer, WirePoints> beforeWires, final Map<Integer, WirePoints> afterWires) {
        this.basis = Objects.requireNonNull(basis, "basis");
        this.frontPanel = frontPanel;
        this.description = description == null ? "" : description;
        this.beforeElements = beforeElements;
        this.afterElements = afterElements;
        this.beforeWires = beforeWires;
        this.afterWires = afterWires;
    }

    /** Captures current element bounds and wire polyline coordinates before a layout gesture. */
    public static Snapshot capture(final VMObject vm) {
        Map<Integer, Rectangle> elements = new LinkedHashMap<>();
        for (int i = 0; i < vm.getElementCount(); i++) {
            Element el = vm.getElement(i);
            elements.put(el.getID(), new Rectangle(el.getX(), el.getY(), el.getWidth(), el.getHeight()));
        }
        Map<Integer, WirePoints> wires = new LinkedHashMap<>();
        for (int i = 0; i < vm.getDrahtCount(); i++) {
            wires.put(i, captureWire(vm.getDraht(i)));
        }
        return new Snapshot(elements, wires);
    }

    /**
     * Computes the minimal delta between {@code before} and the current state of {@code vm}.
     *
     * @return empty if no element bounds or wire points changed.
     */
    public static Optional<DiagramLayoutCommand> diff(final VMObject vm, final Snapshot before,
            final String description) {
        if (vm == null || vm.owner == null || before == null) {
            return Optional.empty();
        }
        Snapshot after = capture(vm);
        Map<Integer, Rectangle> bElem = new LinkedHashMap<>();
        Map<Integer, Rectangle> aElem = new LinkedHashMap<>();
        for (Map.Entry<Integer, Rectangle> entry : before.elements.entrySet()) {
            Rectangle post = after.elements.get(entry.getKey());
            if (post != null && !entry.getValue().equals(post)) {
                bElem.put(entry.getKey(), new Rectangle(entry.getValue()));
                aElem.put(entry.getKey(), new Rectangle(post));
            }
        }
        Map<Integer, WirePoints> bWire = new LinkedHashMap<>();
        Map<Integer, WirePoints> aWire = new LinkedHashMap<>();
        for (Map.Entry<Integer, WirePoints> entry : before.wires.entrySet()) {
            WirePoints post = after.wires.get(entry.getKey());
            if (post != null && !entry.getValue().sameAs(post)) {
                bWire.put(entry.getKey(), entry.getValue());
                aWire.put(entry.getKey(), post);
            }
        }
        if (bElem.isEmpty() && bWire.isEmpty()) {
            return Optional.empty();
        }
        boolean isFront = vm == vm.owner.getFrontBasis();
        return Optional.of(new DiagramLayoutCommand(vm.owner, isFront, description, bElem, aElem, bWire, aWire));
    }

    @Override
    public void undo() {
        apply(beforeElements, beforeWires);
    }

    @Override
    public void redo() {
        apply(afterElements, afterWires);
    }

    @Override
    public String getDescription() {
        return description;
    }

    public int getChangedElementCount() {
        return beforeElements.size();
    }

    public int getChangedWireCount() {
        return beforeWires.size();
    }

    private void apply(final Map<Integer, Rectangle> elementBounds, final Map<Integer, WirePoints> wirePoints) {
        VMObject vm = frontPanel ? basis.getFrontBasis() : basis.getCircuitBasis();
        if (vm == null) {
            return;
        }
        Element firstSelected = applyElements(vm, elementBounds);
        applyWires(vm, wirePoints);
        if (!frontPanel) {
            vm.reorderWireFrames();
        }
        if (firstSelected != null) {
            firstSelected.processPropertyEditor();
        }
        vm.repaint();
    }

    private static Element applyElements(final VMObject vm, final Map<Integer, Rectangle> elementBounds) {
        Element firstSelected = null;
        for (Map.Entry<Integer, Rectangle> entry : elementBounds.entrySet()) {
            Element el = vm.getElementWithID(entry.getKey());
            if (el == null) {
                continue;
            }
            Rectangle r = entry.getValue();
            el.setLocation(r.x, r.y);
            if (el.getWidth() != r.width || el.getHeight() != r.height) {
                el.setSize(r.width, r.height);
            }
            if (firstSelected == null && el.isSelected()) {
                firstSelected = el;
            }
        }
        return firstSelected;
    }

    private static void applyWires(final VMObject vm, final Map<Integer, WirePoints> wirePoints) {
        for (Map.Entry<Integer, WirePoints> entry : wirePoints.entrySet()) {
            int wireIdx = entry.getKey();
            if (wireIdx < 0 || wireIdx >= vm.getDrahtCount()) {
                continue;
            }
            Draht draht = vm.getDraht(wireIdx);
            WirePoints pts = entry.getValue();
            int count = Math.min(draht.getPolySize(), pts.x.length);
            for (int i = 0; i < count; i++) {
                draht.setPoint(i, pts.x[i], pts.y[i]);
            }
        }
    }

    private static WirePoints captureWire(final Draht draht) {
        int n = draht.getPolySize();
        int[] xs = new int[n];
        int[] ys = new int[n];
        for (int i = 0; i < n; i++) {
            PolyPoint p = draht.getPoint(i);
            xs[i] = p.getX();
            ys[i] = p.getY();
        }
        return new WirePoints(xs, ys);
    }
}
