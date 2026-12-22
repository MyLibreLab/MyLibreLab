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

package com.github.mylibrelab.ui.palette;

import java.awt.Color;
import java.awt.Component;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.imageio.ImageIO;
import javax.swing.Icon;
import javax.swing.SwingUtilities;

import org.jetbrains.annotations.NotNull;
import org.tinylog.Logger;

import com.github.mylibrelab.ui.ThemeColors;

/**
 * The picture of an element. The files are read in the background. They are made for a white
 * background, hence the icon
 * is always painted on a white tile.
 */
final class ElementIcon implements Icon {

    private static final int ARC = 6;
    private static final int PADDING = 2;
    private static final Map<File, Optional<Image>> IMAGES = new HashMap<>();
    private static final Set<File> MISSING = new HashSet<>();
    private static final ExecutorService LOADER = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "Element icons");
        thread.setDaemon(true);
        return thread;
    });

    private final File file;
    private final String name;
    private final int size;

    /**
     * @param file the picture.
     * @param name the name of the element, a part of it is shown if the file does not exist.
     * @param size the width and height.
     */
    ElementIcon(@NotNull final File file, @NotNull final String name, final int size) {
        this.file = file;
        this.name = name;
        this.size = size;
    }

    @Override
    public void paintIcon(final Component c, final Graphics g, final int x, final int y) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g2.setColor(Color.WHITE);
        g2.fillRoundRect(x, y, size, size, ARC, ARC);
        g2.setColor(ThemeColors.border());
        g2.drawRoundRect(x, y, size - 1, size - 1, ARC, ARC);
        Image image = getImage(c);
        if (image != null) {
            int available = size - 2 * PADDING;
            double scale = Math.min(1, Math.min((double) available / image.getWidth(null),
                    (double) available / image.getHeight(null)));
            int width = (int) Math.round(image.getWidth(null) * scale);
            int height = (int) Math.round(image.getHeight(null) * scale);
            g2.drawImage(image, x + (size - width) / 2, y + (size - height) / 2, width, height, null);
        } else if (MISSING.contains(file)) {
            g2.setColor(Color.DARK_GRAY);
            g2.setFont(c.getFont().deriveFont(size / 3f));
            String text = name.substring(0, Math.min(3, name.length()));
            FontMetrics metrics = g2.getFontMetrics();
            g2.drawString(text, x + (size - metrics.stringWidth(text)) / 2,
                    y + (size - metrics.getHeight()) / 2 + metrics.getAscent());
        }
        g2.dispose();
    }

    /** Returns null as long as the image is being read or if there is none. */
    private Image getImage(final Component observer) {
        Optional<Image> image = IMAGES.get(file);
        if (image == null) {
            IMAGES.put(file, Optional.empty());
            Component list = observer.getParent() == null ? observer : observer.getParent().getParent();
            LOADER.execute(() -> load(list == null ? observer : list));
            return null;
        }
        return image.orElse(null);
    }

    private void load(final Component observer) {
        try {
            Image image = file.isFile() ? ImageIO.read(file) : null;
            SwingUtilities.invokeLater(() -> {
                if (image == null) {
                    MISSING.add(file);
                } else {
                    IMAGES.put(file, Optional.of(image));
                }
                observer.repaint();
            });
        } catch (final IOException | RuntimeException e) {
            // Damaged files lead to all kinds of exceptions.
            Logger.warn(e, "Can not read {}", file);
        }
    }

    @Override
    public int getIconWidth() {
        return size;
    }

    @Override
    public int getIconHeight() {
        return size;
    }
}
