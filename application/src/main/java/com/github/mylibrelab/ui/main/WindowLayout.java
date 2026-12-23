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

package com.github.mylibrelab.ui.main;

import java.awt.Dimension;
import java.awt.Frame;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Restores the position of a window. The screen may be smaller than the last time or may not be
 * connected anymore.
 */
public final class WindowLayout {

    /** The smallest useful size of the main window. */
    public static final Dimension MINIMUM_SIZE = new Dimension(900, 600);

    private static final int VISIBLE_PART = 100;
    private static final double INITIAL_PART = 0.85;

    private WindowLayout() {
        throw new IllegalStateException("Utility class");
    }

    /**
     * Restores the position and size of a window.
     *
     * @param window the window.
     * @param bounds the last bounds or null if there are none.
     * @param maximized whether the window was maximized.
     */
    public static void restore(@NotNull final Frame window, @Nullable final Rectangle bounds,
            final boolean maximized) {
        List<Rectangle> screens = new ArrayList<>();
        for (GraphicsDevice device : GraphicsEnvironment.getLocalGraphicsEnvironment().getScreenDevices()) {
            screens.add(device.getDefaultConfiguration().getBounds());
        }
        window.setBounds(fit(bounds, screens));
        window.setExtendedState(maximized ? Frame.MAXIMIZED_BOTH : Frame.NORMAL);
    }

    /**
     * Moves a window onto a screen.
     *
     * @param wanted the wanted bounds or null for the center of the first screen.
     * @param screens the bounds of all screens.
     * @return the bounds which are visible.
     */
    @NotNull
    static Rectangle fit(@Nullable final Rectangle wanted, @NotNull final List<Rectangle> screens) {
        Rectangle first = screens.get(0);
        if (wanted == null || wanted.isEmpty()) {
            return center(new Dimension((int) (first.width * INITIAL_PART), (int) (first.height * INITIAL_PART)),
                    first);
        }
        for (Rectangle screen : screens) {
            // The title bar has to be reachable.
            Rectangle visible = screen.intersection(new Rectangle(wanted.x, wanted.y, wanted.width, 1));
            if (visible.width >= Math.min(VISIBLE_PART, wanted.width) && visible.height > 0) {
                return new Rectangle(wanted.x, wanted.y, Math.min(Math.max(wanted.width, MINIMUM_SIZE.width),
                        screen.width), Math.min(Math.max(wanted.height, MINIMUM_SIZE.height), screen.height));
            }
        }
        return center(wanted.getSize(), first);
    }

    private static Rectangle center(final Dimension size, final Rectangle screen) {
        int width = Math.min(Math.max(size.width, MINIMUM_SIZE.width), screen.width);
        int height = Math.min(Math.max(size.height, MINIMUM_SIZE.height), screen.height);
        return new Rectangle(screen.x + (screen.width - width) / 2, screen.y + (screen.height - height) / 2, width,
                height);
    }
}
