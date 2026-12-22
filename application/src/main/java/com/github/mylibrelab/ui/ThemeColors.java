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

package com.github.mylibrelab.ui;

import java.awt.Color;

import javax.swing.UIManager;

import org.jetbrains.annotations.NotNull;

/**
 * The colours of the program, all of them are derived from the current theme. Texts have a contrast
 * of at least 4.5 as
 * recommended by WCAG 2.1 (AA). This is not true for all colours of the themes themselves.
 */
public final class ThemeColors {

    /** The least contrast of a text. */
    public static final double TEXT_CONTRAST = 4.5;

    private static final float STEP = 0.05f;

    private ThemeColors() {
        throw new IllegalStateException("Utility class");
    }

    private static Color get(final String key, final Color fallback) {
        Color color = UIManager.getColor(key);
        return color == null ? fallback : color;
    }

    /** Whether the theme has light texts on dark panels. */
    public static boolean isDark() {
        return contrast(background(), Color.WHITE) > contrast(background(), Color.BLACK);
    }

    /** The background of windows, toolbars and panels. */
    @NotNull
    public static Color background() {
        return get("Panel.background", Color.WHITE);
    }

    @NotNull
    public static Color text() {
        return get("Label.foreground", Color.BLACK);
    }

    /** Less important texts such as explanations. */
    @NotNull
    public static Color secondaryText(@NotNull final Color background) {
        return readable(get("textForegroundSecondary", text()), background);
    }

    /** Lines between areas. */
    @NotNull
    public static Color border() {
        return get("border", Color.GRAY);
    }

    @NotNull
    public static Color hover() {
        return get("hoverHighlight", get("Panel.background", Color.LIGHT_GRAY));
    }

    /** Links and the current choice. */
    @NotNull
    public static Color accent(@NotNull final Color background) {
        return readable(get("palette.blue", Color.BLUE), background);
    }

    /** The VM is running. */
    @NotNull
    public static Color success(@NotNull final Color background) {
        return readable(get("palette.green", Color.GREEN), background);
    }

    @NotNull
    public static Color warning(@NotNull final Color background) {
        return readable(get("palette.orange", Color.ORANGE), background);
    }

    @NotNull
    public static Color error(@NotNull final Color background) {
        return readable(get("palette.red", Color.RED), background);
    }

    /**
     * Makes a colour darker or lighter until a text in this colour can be read.
     *
     * @param color the colour of the text.
     * @param background the colour behind the text.
     * @return the nearest colour with enough contrast.
     */
    @NotNull
    public static Color readable(@NotNull final Color color, @NotNull final Color background) {
        return readable(color, background, TEXT_CONTRAST);
    }

    /**
     * Makes a colour darker or lighter until it stands out.
     *
     * @param color the colour.
     * @param background the colour behind it.
     * @param contrast the least contrast.
     * @return the nearest colour with enough contrast.
     */
    @NotNull
    public static Color readable(@NotNull final Color color, @NotNull final Color background, final double contrast) {
        Color end = contrast(Color.BLACK, background) > contrast(Color.WHITE, background) ? Color.BLACK : Color.WHITE;
        Color result = color;
        for (float part = STEP; contrast(result, background) < contrast && part <= 1; part += STEP) {
            result = mix(color, end, part);
        }
        return result;
    }

    /**
     * Mixes two colours.
     *
     * @param part the part of the second colour from 0 to 1.
     */
    @NotNull
    public static Color mix(@NotNull final Color first, @NotNull final Color second, final float part) {
        return new Color(Math.round(first.getRed() + (second.getRed() - first.getRed()) * part),
                Math.round(first.getGreen() + (second.getGreen() - first.getGreen()) * part),
                Math.round(first.getBlue() + (second.getBlue() - first.getBlue()) * part));
    }

    /**
     * Returns the contrast of two colours as defined by WCAG 2.1.
     *
     * @return a value from 1 to 21.
     */
    public static double contrast(@NotNull final Color first, @NotNull final Color second) {
        double a = luminance(first);
        double b = luminance(second);
        return (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05);
    }

    private static double luminance(final Color color) {
        return 0.2126 * linear(color.getRed()) + 0.7152 * linear(color.getGreen()) + 0.0722 * linear(color.getBlue());
    }

    private static double linear(final int component) {
        double value = component / 255.0;
        return value <= 0.04045 ? value / 12.92 : Math.pow((value + 0.055) / 1.055, 2.4);
    }
}
