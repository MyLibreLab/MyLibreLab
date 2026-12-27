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

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import com.github.mylibrelab.debug.VSValueFormatter.FormattedValue;

import VisualLogic.variables.VSObject;

/**
 * Thread-safe live debugging coordinator for a {@link VisualLogic.Basis}.
 */
public final class DebugSession {

    private static final String WIRE_KEY_PARAM = "wireKey";

    /**
     * Details about the currently paused breakpoint hit.
     */
    public record HitInfo(Breakpoint breakpoint, String elementName, String valueSummary, long hitCount) {
        public String formatStatusMessage() {
            String target = formatTarget();
            String cond = breakpoint.isConditional() ? " [" + breakpoint.getConditionText() + "]" : "";
            return "Paused at breakpoint on " + target + cond + " (value=" + valueSummary
                    + ", hit #" + hitCount + ") - F7 Step, F8 Resume";
        }

        private String formatTarget() {
            if (breakpoint.isWireBreakpoint()) {
                return "wire " + breakpoint.getWireKey();
            }
            if (elementName != null && !elementName.isEmpty()) {
                return elementName + " (#" + breakpoint.getElementId() + ")";
            }
            return "element #" + breakpoint.getElementId();
        }
    }

    private final Map<Long, Breakpoint> elementBreakpoints = new ConcurrentHashMap<>();
    private final Map<WireKey, Breakpoint> wireBreakpoints = new ConcurrentHashMap<>();
    private final Map<WireKey, ProbeReading.Buffer> probes = new ConcurrentHashMap<>();
    private final AtomicBoolean skipNextBreak = new AtomicBoolean(false);
    private final AtomicReference<HitInfo> activeHit = new AtomicReference<>();
    private final AtomicReference<Runnable> changeListener = new AtomicReference<>();

    public void setChangeListener(final Runnable listener) {
        this.changeListener.set(listener);
    }

    /**
     * Fast-path guard checked by the execution loop before formatting or inspecting wire values.
     */
    public boolean hasActiveDebugHooks() {
        return !elementBreakpoints.isEmpty() || !wireBreakpoints.isEmpty() || !probes.isEmpty();
    }

    public static long elementKey(final int scopeId, final int elementId) {
        return ((long) scopeId << 32) | (elementId & 0xFFFFFFFFL);
    }

    public boolean toggleElementBreakpoint(final int scopeId, final int elementId) {
        long key = elementKey(scopeId, elementId);
        if (elementBreakpoints.remove(key) != null) {
            clearHitIfElement(scopeId, elementId);
            notifyChanged();
            return false;
        }
        elementBreakpoints.put(key, Breakpoint.forElement(scopeId, elementId, null));
        notifyChanged();
        return true;
    }

    public Breakpoint setElementBreakpoint(final int scopeId, final int elementId, final String condition) {
        Breakpoint bp = Breakpoint.forElement(scopeId, elementId, condition);
        elementBreakpoints.put(elementKey(scopeId, elementId), bp);
        notifyChanged();
        return bp;
    }

    public void removeElementBreakpoint(final int scopeId, final int elementId) {
        if (elementBreakpoints.remove(elementKey(scopeId, elementId)) != null) {
            clearHitIfElement(scopeId, elementId);
            notifyChanged();
        }
    }

    public Breakpoint getElementBreakpoint(final int scopeId, final int elementId) {
        return elementBreakpoints.get(elementKey(scopeId, elementId));
    }

    public Collection<Breakpoint> getElementBreakpoints() {
        return Collections.unmodifiableCollection(elementBreakpoints.values());
    }

    public boolean toggleWireBreakpoint(final WireKey wireKey) {
        Objects.requireNonNull(wireKey, WIRE_KEY_PARAM);
        if (wireBreakpoints.remove(wireKey) != null) {
            clearHitIfWire(wireKey);
            notifyChanged();
            return false;
        }
        wireBreakpoints.put(wireKey, Breakpoint.forWire(wireKey, null));
        notifyChanged();
        return true;
    }

    public Breakpoint setWireBreakpoint(final WireKey wireKey, final String condition) {
        Objects.requireNonNull(wireKey, WIRE_KEY_PARAM);
        Breakpoint bp = Breakpoint.forWire(wireKey, condition);
        wireBreakpoints.put(wireKey, bp);
        notifyChanged();
        return bp;
    }

    public Breakpoint getWireBreakpoint(final WireKey wireKey) {
        return wireBreakpoints.get(wireKey);
    }

    public Collection<Breakpoint> getWireBreakpoints() {
        return Collections.unmodifiableCollection(wireBreakpoints.values());
    }

    public boolean toggleProbe(final WireKey wireKey) {
        Objects.requireNonNull(wireKey, WIRE_KEY_PARAM);
        if (probes.remove(wireKey) != null) {
            notifyChanged();
            return false;
        }
        probes.put(wireKey, new ProbeReading.Buffer(wireKey));
        notifyChanged();
        return true;
    }

    public void attachProbe(final WireKey wireKey) {
        Objects.requireNonNull(wireKey, WIRE_KEY_PARAM);
        probes.computeIfAbsent(wireKey, ProbeReading.Buffer::new);
        notifyChanged();
    }

    public void removeProbe(final WireKey wireKey) {
        if (probes.remove(wireKey) != null) {
            notifyChanged();
        }
    }

    public boolean hasProbe(final WireKey wireKey) {
        return probes.containsKey(wireKey);
    }

    public ProbeReading getProbeReading(final WireKey wireKey) {
        ProbeReading.Buffer buf = probes.get(wireKey);
        return buf == null ? null : buf.snapshot();
    }

    public List<ProbeReading> getAllProbeReadings() {
        List<ProbeReading> result = new ArrayList<>(probes.size());
        for (ProbeReading.Buffer buf : probes.values()) {
            result.add(buf.snapshot());
        }
        return result;
    }

    public HitInfo getActiveHit() {
        return activeHit.get();
    }

    public void onStart() {
        activeHit.set(null);
        skipNextBreak.set(false);
        for (Breakpoint bp : elementBreakpoints.values()) {
            bp.resetRunState();
        }
        for (Breakpoint bp : wireBreakpoints.values()) {
            bp.resetRunState();
        }
        for (ProbeReading.Buffer buf : probes.values()) {
            buf.reset();
        }
        notifyChanged();
    }

    public void onResumeOrStep() {
        if (activeHit.getAndSet(null) != null) {
            skipNextBreak.set(true);
            notifyChanged();
        }
    }

    public void onStop() {
        activeHit.set(null);
        skipNextBreak.set(false);
        notifyChanged();
    }

    public void clearAll() {
        elementBreakpoints.clear();
        wireBreakpoints.clear();
        probes.clear();
        activeHit.set(null);
        skipNextBreak.set(false);
        notifyChanged();
    }

    public boolean onWirePropagate(final WireKey wireKey, final int destElementId,
            final String destElementName, final VSObject payload) {
        if (!hasActiveDebugHooks()) {
            return false;
        }
        FormattedValue formatted = VSValueFormatter.format(payload);
        ProbeReading.Buffer probe = probes.get(wireKey);
        if (probe != null) {
            probe.addSample(formatted, System.nanoTime());
        }
        if (skipNextBreak.compareAndSet(true, false)) {
            return false;
        }
        Breakpoint wireBp = wireBreakpoints.get(wireKey);
        if (wireBp != null && wireBp.evaluate(formatted)) {
            activeHit.set(new HitInfo(wireBp, destElementName, formatted.display(), wireBp.getHitCount()));
            notifyChanged();
            return true;
        }
        Breakpoint elemBp = elementBreakpoints.get(elementKey(wireKey.scopeId(), destElementId));
        if (elemBp != null && elemBp.evaluate(formatted)) {
            activeHit.set(new HitInfo(elemBp, destElementName, formatted.display(), elemBp.getHitCount()));
            notifyChanged();
            return true;
        }
        return false;
    }

    private void clearHitIfElement(final int scopeId, final int elementId) {
        HitInfo hit = activeHit.get();
        if (hit != null && !hit.breakpoint().isWireBreakpoint()
                && hit.breakpoint().getScopeId() == scopeId
                && hit.breakpoint().getElementId() == elementId) {
            activeHit.compareAndSet(hit, null);
        }
    }

    private void clearHitIfWire(final WireKey key) {
        HitInfo hit = activeHit.get();
        if (hit != null && key.equals(hit.breakpoint().getWireKey())) {
            activeHit.compareAndSet(hit, null);
        }
    }

    private void notifyChanged() {
        Runnable listener = changeListener.get();
        if (listener != null) {
            listener.run();
        }
    }
}
