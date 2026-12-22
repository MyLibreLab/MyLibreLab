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

import java.awt.Color;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import javax.swing.JComponent;

import org.jetbrains.annotations.NotNull;

import com.github.mylibrelab.ui.ThemeColors;

import VisualLogic.VMObject;

/**
 * The colours of the circuit panel in the editor.
 * <p>
 * The elements draw themselves with black lines, therefore the panel can not become dark. In the
 * dark themes it is light gray instead of white. This only concerns the screen: files, printed
 * circuits, pictures and front panels do not depend on the theme.
 */
public final class CanvasColors {

    /** The least contrast between a wire and the panel. */
    public static final double WIRE_CONTRAST = 3;

    static final Color SOFT = new Color(208, 208, 208);

    private static final Color GRID = new Color(230, 230, 230);
    private static final Color SOFT_GRID = new Color(188, 188, 188);

    private static final Map<Color, Color> SOFT_WIRES = new ConcurrentHashMap<>();

    private CanvasColors() {
        throw new IllegalStateException("Utility class");
    }

    /**
     * Whether the panel is painted in gray.
     *
     * @param panel the panel.
     * @param painted the component which is being painted, the panel itself or a part of it.
     */
    public static boolean isSoft(@NotNull final VMObject panel, @NotNull final JComponent painted) {
        return panel.owner != null && panel.owner.getCircuitBasis() == panel && !painted.isPaintingForPrint()
                && ThemeColors.isDark();
    }

    /** The background of a circuit panel. */
    @NotNull
    public static Color background(@NotNull final VMObject panel) {
        return isSoft(panel, panel) ? SOFT : panel.getBackground();
    }

    /** The lines of the grid of a circuit panel. */
    @NotNull
    public static Color grid(@NotNull final VMObject panel) {
        return isSoft(panel, panel) ? SOFT_GRID : GRID;
    }

    /**
     * The colour of a wire or pin. It is darker if the panel is gray.
     *
     * @param color the colour on a white panel.
     */
    @NotNull
    public static Color wire(@NotNull final Color color, @NotNull final VMObject panel,
            @NotNull final JComponent painted) {
        return isSoft(panel, painted) ? softWire(color) : color;
    }

    @NotNull
    static Color softWire(@NotNull final Color color) {
        return SOFT_WIRES.computeIfAbsent(color, c -> ThemeColors.readable(c, SOFT, WIRE_CONTRAST));
    }
}
