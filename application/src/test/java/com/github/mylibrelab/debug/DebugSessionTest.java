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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import VisualLogic.variables.VS1DDouble;
import VisualLogic.variables.VSBoolean;
import VisualLogic.variables.VSByte;
import VisualLogic.variables.VSDouble;
import VisualLogic.variables.VSInteger;
import VisualLogic.variables.VSString;

class DebugSessionTest {

    @Test
    void inactiveSessionIsFastPathNoOp() {
        DebugSession session = new DebugSession();
        WireKey wire = WireKey.ofRoot(1, 0, 2, 0);

        assertFalse(session.hasActiveDebugHooks());
        assertFalse(session.onWirePropagate(wire, 2, "Gain", new VSDouble(42.0)));
        assertNull(session.getActiveHit());
    }

    @Test
    void unconditionalElementBreakpointPausesAndResumesCleanly() {
        DebugSession session = new DebugSession();
        WireKey wire = WireKey.ofRoot(1, 0, 2, 0);

        assertTrue(session.toggleElementBreakpoint(0, 2));
        assertTrue(session.hasActiveDebugHooks());

        assertTrue(session.onWirePropagate(wire, 2, "PID", new VSDouble(3.25)));
        DebugSession.HitInfo hit = session.getActiveHit();
        assertNotNull(hit);
        assertEquals(1L, hit.hitCount());
        assertTrue(hit.formatStatusMessage().contains("PID"));
        assertTrue(hit.formatStatusMessage().contains("3.25"));

        // Resume/Step skips re-triggering the exact paused hop once
        session.onResumeOrStep();
        assertNull(session.getActiveHit());
        assertFalse(session.onWirePropagate(wire, 2, "PID", new VSDouble(3.25)));

        // Next propagation hits the breakpoint again
        assertTrue(session.onWirePropagate(wire, 2, "PID", new VSDouble(4.5)));
        assertEquals(2L, session.getActiveHit().hitCount());

        // Stop clears active hit while preserving placed breakpoint
        session.onStop();
        assertNull(session.getActiveHit());
        assertNotNull(session.getElementBreakpoint(0, 2));
    }

    @Test
    void conditionalBreakpointsEvaluateNumericStringBooleanAndChanged() {
        DebugSession session = new DebugSession();
        WireKey numericWire = WireKey.ofRoot(1, 0, 2, 0);
        WireKey textWire = WireKey.ofRoot(3, 0, 4, 0);
        WireKey changeWire = WireKey.ofRoot(5, 0, 6, 0);

        session.setWireBreakpoint(numericWire, "> 3.3");
        assertFalse(session.onWirePropagate(numericWire, 2, "DAC", new VSDouble(3.3)));
        assertTrue(session.onWirePropagate(numericWire, 2, "DAC", new VSDouble(3.31)));
        session.onResumeOrStep();

        session.setWireBreakpoint(textWire, "contains err");
        assertFalse(session.onWirePropagate(textWire, 4, "Log", new VSString("OK: 200")));
        assertTrue(session.onWirePropagate(textWire, 4, "Log", new VSString("FATAL ERROR 503")));
        session.onResumeOrStep();

        session.setWireBreakpoint(changeWire, "changed");
        assertFalse(session.onWirePropagate(changeWire, 6, "Gate", new VSBoolean(false)));
        assertFalse(session.onWirePropagate(changeWire, 6, "Gate", new VSBoolean(false)));
        assertTrue(session.onWirePropagate(changeWire, 6, "Gate", new VSBoolean(true)));
        session.onResumeOrStep();

        session.setElementBreakpoint(0, 8, "== 42");
        assertFalse(session.onWirePropagate(WireKey.ofRoot(7, 0, 8, 0), 8, "Cmp", new VSInteger(41)));
        assertTrue(session.onWirePropagate(WireKey.ofRoot(7, 0, 8, 0), 8, "Cmp", new VSInteger(42)));
    }

    @Test
    void liveProbeCapturesBoundedHistoryAndSubVmScopesStayIsolated() {
        DebugSession session = new DebugSession();
        WireKey rootWire = WireKey.ofRoot(1, 0, 2, 0);
        WireKey subVmWire = new WireKey(999, 1, 0, 2, 0);

        session.attachProbe(rootWire);
        session.attachProbe(subVmWire);

        for (int i = 0; i < 100; i++) {
            assertFalse(session.onWirePropagate(rootWire, 2, "Filter", new VSDouble(i * 0.5)));
        }
        assertFalse(session.onWirePropagate(subVmWire, 2, "SubFilter", new VSString("sub-ok")));

        ProbeReading rootReading = session.getProbeReading(rootWire);
        assertNotNull(rootReading);
        assertEquals(100L, rootReading.updateCount());
        assertEquals(ProbeReading.HISTORY_CAPACITY, rootReading.getRecentValues().size());
        assertEquals(ProbeReading.HISTORY_CAPACITY, rootReading.getRecentNumericValues().length);
        assertEquals(0.0, rootReading.getMinValue(), 1e-9);
        assertEquals(49.5, rootReading.getMaxValue(), 1e-9);
        assertEquals("49.5", rootReading.formattedValue());

        ProbeReading subReading = session.getProbeReading(subVmWire);
        assertNotNull(subReading);
        assertEquals(1L, subReading.updateCount());
        assertEquals("\"sub-ok\"", subReading.formattedValue());

        session.onStart();
        assertEquals(0L, session.getProbeReading(rootWire).updateCount());
        assertTrue(session.hasProbe(rootWire));
    }

    @Test
    void valueFormatterHandlesScalarsBytesAndArrays() {
        assertEquals("0xFF (255)", VSValueFormatter.format(new VSByte((byte) 0xFF)).display());
        assertEquals("true", VSValueFormatter.format(new VSBoolean(true)).display());
        assertEquals("null", VSValueFormatter.format(null).display());

        VS1DDouble arr = new VS1DDouble(5);
        arr.setValues(new double[] {1.0, 2.5, 3.0, 4.0, 5.0});
        VSValueFormatter.FormattedValue formatted = VSValueFormatter.format(arr);
        assertEquals("double[]", formatted.typeName());
        assertEquals("double[5] [1, 2.5, 3, ...]", formatted.display());
    }
}
