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
package com.github.mylibrelab.ui.canvas;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import com.github.mylibrelab.resources.Resources;
import com.github.mylibrelab.ui.main.DataTypeLegend;

import VisualLogic.Element;
import VisualLogic.ExternalIF;
import VisualLogic.JPin;
import VisualLogic.VMObject;
import VisualLogic.VSDataType;

/**
 * Decides which pins can be connected by a wire and explains why others can not.
 */
public final class PinConnection {

    private static final int RING = 14;
    private static final float RING_WIDTH = 2f;
    private static final int HALO_WIDTH = 5;

    private PinConnection() {
        throw new IllegalStateException("Utility class");
    }

    /**
     * Whether a wire of one data type can end at a pin with the other type.
     */
    public static boolean isCompatible(final int sourceType, final int targetType) {
        return sourceType == targetType || sourceType == ExternalIF.C_VARIANT || targetType == ExternalIF.C_VARIANT;
    }

    /**
     * Whether a wire of the given data type can end at the pin.
     */
    public static boolean canEndAt(final int sourceType, @NotNull final JPin target) {
        return getEndProblem(sourceType, target) == null;
    }

    /**
     * Returns the reason why a wire can not end at a pin.
     *
     * @param sourceType the data type of the pin at which the wire starts.
     * @param target the pin.
     * @return the reason or null if the pins can be connected.
     */
    @Nullable
    public static String getEndProblem(final int sourceType, @NotNull final JPin target) {
        if (target.pinIO != JPin.PIN_INPUT && target.pinIO != JPin.PIN_INPUT_OUTPUT) {
            return Resources.getString("connect.endsAtInput");
        } else if (!isCompatible(sourceType, target.dataType)) {
            return Resources.getString("connect.wrongType").replace("{0}", DataTypeLegend.getName(sourceType))
                    .replace("{1}", DataTypeLegend.getName(target.dataType));
        } else if (target.draht != null) {
            return Resources.getString("connect.inputUsed");
        }
        return null;
    }

    /**
     * Returns the reason why no wire can start at a pin.
     *
     * @return the reason or null if a wire can start here.
     */
    @Nullable
    public static String getStartProblem(@NotNull final JPin source) {
        if (source.pinIO != JPin.PIN_OUTPUT && source.pinIO != JPin.PIN_INPUT_OUTPUT) {
            return Resources.getString("connect.startsAtOutput");
        } else if (source.draht != null) {
            return Resources.getString("connect.outputUsed");
        }
        return null;
    }

    /**
     * Marks all pins at which a wire can end.
     */
    public static void paintTargets(@NotNull final Graphics g, @NotNull final VMObject panel,
            @NotNull final JPin source) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        for (int i = 0; i < panel.getElementCount(); i++) {
            Element element = panel.getElement(i);
            for (int j = 0; j < element.getPinCount(); j++) {
                JPin pin = element.getPin(j);
                if (pin != null && pin != source && canEndAt(source.dataType, pin)) {
                    paintRing(g2, panel.getMittenPunktOfPin(pin), VSDataType.getCoorFromDataType(pin.dataType));
                }
            }
        }
        g2.dispose();
    }

    private static void paintRing(final Graphics2D g, final Point center, final Color color) {
        int x = center.x - RING / 2;
        int y = center.y - RING / 2;
        g.setColor(Color.WHITE);
        g.setStroke(new BasicStroke(HALO_WIDTH));
        g.drawOval(x, y, RING, RING);
        g.setColor(color);
        g.setStroke(new BasicStroke(RING_WIDTH));
        g.drawOval(x, y, RING, RING);
    }
}
