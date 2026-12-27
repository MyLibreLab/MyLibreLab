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

import java.awt.Point;
import java.awt.Rectangle;
import java.util.List;

import org.junit.jupiter.api.Test;

class DiagramAlignerTest {

    @Test
    void alignsSelectedRectanglesAcrossAllSixModes() {
        List<Rectangle> rects = List.of(
                new Rectangle(20, 10, 40, 20),
                new Rectangle(100, 50, 60, 40),
                new Rectangle(60, 110, 20, 30));

        // Left -> x = 20
        List<Point> left = DiagramAligner.computeAlignedLocations(rects, DiagramAligner.Alignment.LEFT);
        assertEquals(List.of(new Point(20, 10), new Point(20, 50), new Point(20, 110)), left);

        // Right -> max right = 160 -> x = 120, 100, 140
        List<Point> right = DiagramAligner.computeAlignedLocations(rects, DiagramAligner.Alignment.RIGHT);
        assertEquals(List.of(new Point(120, 10), new Point(100, 50), new Point(140, 110)), right);

        // Center X -> (20 + 160) / 2 = 90 -> x = 70, 60, 80
        List<Point> centerX = DiagramAligner.computeAlignedLocations(rects, DiagramAligner.Alignment.CENTER_X);
        assertEquals(List.of(new Point(70, 10), new Point(60, 50), new Point(80, 110)), centerX);

        // Top -> y = 10
        List<Point> top = DiagramAligner.computeAlignedLocations(rects, DiagramAligner.Alignment.TOP);
        assertEquals(List.of(new Point(20, 10), new Point(100, 10), new Point(60, 10)), top);

        // Bottom -> max bottom = 140 -> y = 120, 100, 110
        List<Point> bottom = DiagramAligner.computeAlignedLocations(rects, DiagramAligner.Alignment.BOTTOM);
        assertEquals(List.of(new Point(20, 120), new Point(100, 100), new Point(60, 110)), bottom);

        // Center Y -> (10 + 140) / 2 = 75 -> y = 65, 55, 60
        List<Point> centerY = DiagramAligner.computeAlignedLocations(rects, DiagramAligner.Alignment.CENTER_Y);
        assertEquals(List.of(new Point(20, 65), new Point(100, 55), new Point(60, 60)), centerY);
    }

    @Test
    void distributesThreeElementsWithEqualGaps() {
        // Outermost span: x=0..160, widths 20+20+20=60, remaining gap=100 -> 50px gap each -> x=0, 70, 140
        List<Rectangle> horiz = List.of(
                new Rectangle(0, 10, 20, 20),
                new Rectangle(140, 10, 20, 20),
                new Rectangle(30, 10, 20, 20));
        List<Point> dh = DiagramAligner.computeDistributedLocations(horiz, DiagramAligner.Distribution.HORIZONTAL);
        assertEquals(new Point(0, 10), dh.get(0));
        assertEquals(new Point(140, 10), dh.get(1));
        assertEquals(new Point(70, 10), dh.get(2));

        // Vertical span: y=10..130, heights 20+20+20=60, remaining gap=60 -> 30px gap each -> y=10, 60, 110
        List<Rectangle> vert = List.of(
                new Rectangle(5, 10, 30, 20),
                new Rectangle(5, 25, 30, 20),
                new Rectangle(5, 110, 30, 20));
        List<Point> dv = DiagramAligner.computeDistributedLocations(vert, DiagramAligner.Distribution.VERTICAL);
        assertEquals(new Point(5, 10), dv.get(0));
        assertEquals(new Point(5, 60), dv.get(1));
        assertEquals(new Point(5, 110), dv.get(2));
    }

    @Test
    void snapsNearOrthogonalWireSegmentsWhilePreservingPinEndpoints() {
        // Start pin (10, 50), slightly crooked interior points (100, 54) and (103, 150), fixed end pin
        // (200, 147)
        int[] xs = {10, 100, 103, 200};
        int[] ys = {50, 54, 150, 147};
        int[][] snapped = DiagramAligner.snapOrthogonalPolyline(xs, ys, 8);

        // Pin endpoints remain untouched
        assertEquals(10, snapped[0][0]);
        assertEquals(50, snapped[1][0]);
        assertEquals(200, snapped[0][3]);
        assertEquals(147, snapped[1][3]);

        // Interior segments snapped cleanly to horizontal/vertical
        assertEquals(50, snapped[1][1]);
        assertEquals(100, snapped[0][2]);
        assertEquals(147, snapped[1][2]);
    }
}
