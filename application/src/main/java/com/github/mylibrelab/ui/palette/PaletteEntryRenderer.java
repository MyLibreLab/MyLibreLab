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

import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.ListCellRenderer;

import org.jetbrains.annotations.NotNull;

import com.github.mylibrelab.ui.ThemeColors;
import com.github.mylibrelab.ui.icons.AllIcons;
import com.github.mylibrelab.ui.icons.Icons;

/**
 * Paints the entries of a {@link PaletteList}.
 */
class PaletteEntryRenderer extends JLabel implements ListCellRenderer<PaletteEntry> {

    private static final int GRID_ICON = 36;
    private static final int ROW_ICON = 28;
    private static final int GAP = 4;
    private static final int ARC = 8;
    private static final int LINES = 2;
    private static final String ELLIPSIS = "\u2026";
    private static final float SMALL = 0.9f;

    private final transient Icon folder = Icons.resize(AllIcons.Legacy.FOLDER, 16);
    private PaletteEntry entry;
    private boolean rows;
    private boolean selected;
    private boolean hovered;

    static int getCellHeight(@NotNull final JComponent list, final boolean rows) {
        int line = list.getFontMetrics(list.getFont()).getHeight();
        return rows ? Math.max(ROW_ICON, 2 * line) + 2 * GAP : GRID_ICON + LINES * line + 3 * GAP;
    }

    @Override
    public Component getListCellRendererComponent(final JList<? extends PaletteEntry> list, final PaletteEntry value,
            final int index, final boolean isSelected, final boolean cellHasFocus) {
        entry = value;
        rows = ((PaletteList) list).isRows();
        selected = isSelected;
        hovered = ((PaletteList) list).getHovered() == index;
        setFont(list.getFont());
        setBackground(list.getBackground());
        setForeground(isSelected ? list.getSelectionForeground() : list.getForeground());
        // Not painted, it is the accessible name.
        setText(value.getName());
        List<String> path = new ArrayList<>(value.getCategoryNames());
        path.add(value.getName());
        setToolTipText(String.join(" \u203a ", path));
        setPreferredSize(new Dimension(list.getFixedCellWidth(), list.getFixedCellHeight()));
        if (isSelected) {
            setBackground(list.getSelectionBackground());
        }
        return this;
    }

    @Override
    protected void paintComponent(final Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Object hints = getToolkit().getDesktopProperty("awt.font.desktophints");
        if (hints instanceof Map) {
            g2.addRenderingHints((Map<?, ?>) hints);
        }
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        if (selected || hovered) {
            g2.setColor(selected ? getBackground() : ThemeColors.hover());
            g2.fillRoundRect(1, 1, getWidth() - 2, getHeight() - 2, ARC, ARC);
        }
        if (rows) {
            paintRow(g2);
        } else {
            paintCell(g2);
        }
        g2.dispose();
    }

    private void paintIcon(final Graphics2D g2, final int size, final int x, final int y) {
        new ElementIcon(entry.getIcon(), entry.getName(), size).paintIcon(this, g2, x, y);
        if (entry.isCategory()) {
            // The shape distinguishes categories from elements.
            folder.paintIcon(this, g2, x + size - folder.getIconWidth() + GAP, y + size - folder.getIconHeight() + GAP);
        }
    }

    private void paintCell(final Graphics2D g2) {
        paintIcon(g2, GRID_ICON, (getWidth() - GRID_ICON) / 2, GAP + 1);
        g2.setFont(getFont());
        g2.setColor(getForeground());
        FontMetrics metrics = g2.getFontMetrics();
        int y = GRID_ICON + 2 * GAP + metrics.getAscent();
        for (String line : wrap(entry.getName(), metrics, getWidth() - GAP, LINES)) {
            g2.drawString(line, (getWidth() - metrics.stringWidth(line)) / 2, y);
            y += metrics.getHeight();
        }
    }

    private void paintRow(final Graphics2D g2) {
        paintIcon(g2, ROW_ICON, GAP, (getHeight() - ROW_ICON) / 2);
        int x = ROW_ICON + 3 * GAP;
        int width = getWidth() - x - GAP;
        g2.setColor(getForeground());
        g2.setFont(getFont());
        FontMetrics metrics = g2.getFontMetrics();
        int y = (getHeight() - 2 * metrics.getHeight()) / 2 + metrics.getAscent();
        g2.drawString(shorten(entry.getName(), metrics, width), x, y);
        Font small = getFont().deriveFont(getFont().getSize2D() * SMALL);
        g2.setFont(small);
        if (!selected) {
            g2.setColor(ThemeColors.secondaryText(hovered ? ThemeColors.hover() : getBackground()));
        }
        g2.drawString(shorten(String.join(" \u203a ", entry.getCategoryNames()), g2.getFontMetrics(), width), x,
                y + metrics.getHeight());
    }

    /**
     * Breaks a text into lines, the last one ends with an ellipsis if there is not enough space.
     */
    @NotNull
    static List<String> wrap(@NotNull final String text, @NotNull final FontMetrics metrics, final int width,
            final int maxLines) {
        List<String> lines = new ArrayList<>();
        String line = "";
        String[] words = text.trim().split("\\s+");
        for (int i = 0; i < words.length; i++) {
            String longer = line.isEmpty() ? words[i] : line + " " + words[i];
            if (line.isEmpty() || metrics.stringWidth(longer) <= width) {
                line = longer;
            } else if (lines.size() == maxLines - 1) {
                StringBuilder rest = new StringBuilder(line);
                for (int j = i; j < words.length; j++) {
                    rest.append(' ').append(words[j]);
                }
                line = rest.toString();
                break;
            } else {
                lines.add(shorten(line, metrics, width));
                line = words[i];
            }
        }
        lines.add(shorten(line, metrics, width));
        return lines;
    }

    @NotNull
    static String shorten(@NotNull final String text, @NotNull final FontMetrics metrics, final int width) {
        if (metrics.stringWidth(text) <= width) {
            return text;
        }
        int length = text.length();
        while (length > 1 && metrics.stringWidth(text.substring(0, length) + ELLIPSIS) > width) {
            length--;
        }
        return text.substring(0, length).trim() + ELLIPSIS;
    }
}
