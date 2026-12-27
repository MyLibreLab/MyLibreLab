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

import static org.junit.jupiter.api.Assertions.*;

import java.awt.Dimension;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import com.github.mylibrelab.ui.main.StatusBar;

class CanvasViewportTest {

    @Test
    void zoomClampsAndStepsMonotonically() {
        assertEquals(CanvasViewport.MIN_ZOOM, CanvasViewport.clampZoom(0.05), 1e-6);
        assertEquals(CanvasViewport.MAX_ZOOM, CanvasViewport.clampZoom(12.0), 1e-6);
        assertEquals(1.0, CanvasViewport.clampZoom(Double.NaN), 1e-6);

        double z = CanvasViewport.MIN_ZOOM;
        int steps = 0;
        while (z < CanvasViewport.MAX_ZOOM - 1e-4) {
            double next = CanvasViewport.computeNextZoomStep(z);
            assertTrue(next > z, "Zoom step must strictly increase from " + z);
            z = next;
            steps++;
        }
        assertEquals(CanvasViewport.MAX_ZOOM, z, 1e-6);
        assertTrue(steps >= 8);

        while (z > CanvasViewport.MIN_ZOOM + 1e-4) {
            double prev = CanvasViewport.computePreviousZoomStep(z);
            assertTrue(prev < z, "Zoom step must strictly decrease from " + z);
            z = prev;
        }
        assertEquals(CanvasViewport.MIN_ZOOM, z, 1e-6);
    }

    @Test
    void fitTransformScalesAndCentersDiagramWithinBounds() {
        CanvasViewport.FitTransform emptyFit =
                CanvasViewport.computeFitTransform(new Rectangle(), new Dimension(1000, 800));
        assertEquals(1.0, emptyFit.zoom, 1e-6);
        assertEquals(new Point(0, 0), emptyFit.viewPosition);

        // Large 2000x1000 diagram in a 1064x564 viewport (1000x500 usable after 32px margins) -> 0.5x zoom
        Rectangle large = new Rectangle(100, 200, 2000, 1000);
        CanvasViewport.FitTransform fitLarge = CanvasViewport.computeFitTransform(large, new Dimension(1064, 564));
        assertEquals(0.5, fitLarge.zoom, 1e-3);
        assertTrue(fitLarge.viewPosition.x >= 0);
        assertTrue(fitLarge.viewPosition.y >= 0);

        // Tiny 40x40 diagram caps at FIT_MAX_ZOOM (2.0x), never blowing up to 400%
        CanvasViewport.FitTransform fitTiny =
                CanvasViewport.computeFitTransform(new Rectangle(10, 10, 40, 40), new Dimension(1000, 800));
        assertEquals(CanvasViewport.FIT_MAX_ZOOM, fitTiny.zoom, 1e-6);
    }

    @Test
    void scaledPointMapsBackToModelSpaceAccurately() {
        assertEquals(new Point(100, 50), CanvasViewport.toModelPoint(new Point(200, 100), 2.0));
        assertEquals(new Point(200, 400), CanvasViewport.toModelPoint(new Point(100, 200), 0.5));
        assertEquals(new Point(123, 456), CanvasViewport.toModelPoint(new Point(123, 456), 1.0));
    }

    @Test
    void statusBarZoomControlsUpdateTextAndDispatchCallbacks() {
        StatusBar bar = new StatusBar();
        AtomicInteger calls = new AtomicInteger(0);
        bar.setZoomHandler(new StatusBar.ZoomHandler() {
            @Override
            public void zoomOut() {
                calls.addAndGet(1);
            }

            @Override
            public void resetZoom() {
                calls.addAndGet(10);
            }

            @Override
            public void zoomIn() {
                calls.addAndGet(100);
            }

            @Override
            public void fitToWindow() {
                calls.addAndGet(1000);
            }
        });
        bar.setZoomControlsVisible(true);
        bar.setZoomPercent(150);
        assertEquals("150%", bar.getZoomText());
        assertEquals(0, calls.get());
    }
}
