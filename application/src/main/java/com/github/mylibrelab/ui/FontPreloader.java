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

import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

/**
 * Loads the fonts of the elements in the background. Java loads a font as soon as a text is drawn
 * with it for the first
 * time. This took more than half a second and blocked the user interface while the first element
 * was painted.
 */
public final class FontPreloader {

    /** The fonts which most elements use. */
    private static final String[] NAMES = {"Courier", Font.DIALOG, "Arial", Font.SANS_SERIF, Font.MONOSPACED};
    private static final int SIZE = 12;

    private FontPreloader() {
        throw new IllegalStateException("Utility class");
    }

    /**
     * Starts loading and returns immediately.
     */
    public static void start() {
        Thread thread = new Thread(FontPreloader::load, "font-preloader");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        thread.start();
    }

    private static void load() {
        Graphics2D g = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB).createGraphics();
        for (String name : NAMES) {
            for (int style : new int[] {Font.PLAIN, Font.BOLD}) {
                g.setFont(new Font(name, style, SIZE));
                g.drawString("0", 0, SIZE);
            }
        }
        g.dispose();
    }
}
