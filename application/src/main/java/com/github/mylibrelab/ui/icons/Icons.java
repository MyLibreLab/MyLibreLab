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

package com.github.mylibrelab.ui.icons;

import java.awt.*;
import java.util.Objects;

import javax.swing.*;

import org.jetbrains.annotations.NotNull;

import com.github.weisj.darklaf.icons.DerivableIcon;
import com.github.weisj.darklaf.icons.IconLoader;

public class Icons {

    private static final int DEFAULT_SIZE = 16;
    private static final IconLoader LOADER = IconLoader.get(AllIcons.class);
    private static final IconLoader INTERNAL_LOADER = IconLoader.get(IconLoader.class);

    private Icons() {
        throw new IllegalStateException("Utility class");
    }

    @NotNull
    public static Icon load(final String path) {
        return load(path, true);
    }

    @NotNull
    public static Icon load(final String path, final boolean themed) {
        return load(path, DEFAULT_SIZE, DEFAULT_SIZE, themed);
    }

    @NotNull
    public static Icon load(final String path, final int w, final int h, final boolean themed) {
        return load(LOADER, path, w, h, themed);
    }

    @NotNull
    public static Icon load(final IconLoader loader, final String path, final int w, final int h,
            final boolean themed) {
        return Objects.requireNonNull(loader.getIcon(path, w, h, themed));
    }

    @NotNull
    public static Icon internal(final String path) {
        return internal(path, DEFAULT_SIZE, DEFAULT_SIZE);
    }

    @NotNull
    public static Icon internal(final String path, final int w, final int h) {
        return load(INTERNAL_LOADER, path, w, h, true);
    }

    /**
     * Scales an icon.
     *
     * @param icon the icon, has to be created by this class.
     * @param size the new width and height.
     * @return an icon with the given size.
     */
    @NotNull
    public static Icon resize(@NotNull final Icon icon, final int size) {
        return ((DerivableIcon<?>) icon).derive(size, size);
    }

    /**
     * Sets the icon of a button. Swing only creates an icon for the disabled state from raster images.
     *
     * @param button the button.
     * @param icon the icon, has to be created by this class.
     * @param size the width and height of the icon.
     */
    public static void install(@NotNull final AbstractButton button, @NotNull final Icon icon, final int size) {
        Icon resized = resize(icon, size);
        button.setIcon(resized);
        button.setDisabledIcon(new DisabledIcon(resized));
    }

    private static final class DisabledIcon implements Icon {

        private static final float OPACITY = 0.35f;
        private final Icon icon;

        private DisabledIcon(final Icon icon) {
            this.icon = icon;
        }

        @Override
        public void paintIcon(final Component c, final Graphics g, final int x, final int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setComposite(AlphaComposite.SrcOver.derive(OPACITY));
            icon.paintIcon(c, g2, x, y);
            g2.dispose();
        }

        @Override
        public int getIconWidth() {
            return icon.getIconWidth();
        }

        @Override
        public int getIconHeight() {
            return icon.getIconHeight();
        }
    }
}
