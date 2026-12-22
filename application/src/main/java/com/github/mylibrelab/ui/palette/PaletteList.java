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

import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;

import javax.swing.JComponent;
import javax.swing.JList;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;

import org.jetbrains.annotations.NotNull;

import com.github.mylibrelab.ui.ThemeColors;
import com.github.mylibrelab.ui.UIUtil;

/**
 * Shows elements and categories, either as a grid of pictures with names or as rows with the name
 * and the category.
 */
class PaletteList extends JList<PaletteEntry> {

    private static final int MIN_CELL_WIDTH = 84;
    private static final int MARGIN = 12;

    private String emptyText = "";
    private int hovered = -1;
    private boolean rows;

    PaletteList() {
        setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        setCellRenderer(new PaletteEntryRenderer());
        setRows(false);
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mouseMoved(final MouseEvent e) {
                setHovered(indexAt(e.getPoint()));
            }

            @Override
            public void mouseExited(final MouseEvent e) {
                setHovered(-1);
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(final ComponentEvent e) {
                updateCellSize();
            }
        });
    }

    /**
     * @param rows whether to show rows instead of a grid.
     */
    final void setRows(final boolean rows) {
        this.rows = rows;
        setLayoutOrientation(rows ? VERTICAL : HORIZONTAL_WRAP);
        setVisibleRowCount(rows ? 8 : -1);
        updateCellSize();
    }

    boolean isRows() {
        return rows;
    }

    private void updateCellSize() {
        int width = Math.max(MIN_CELL_WIDTH, getWidth());
        setFixedCellHeight(PaletteEntryRenderer.getCellHeight(this, rows));
        setFixedCellWidth(rows ? width : width / Math.max(1, width / MIN_CELL_WIDTH));
    }

    @Override
    public void updateUI() {
        super.updateUI();
        if (getCellRenderer() != null) {
            updateCellSize();
        }
    }

    void setEntries(@NotNull final List<PaletteEntry> entries, @NotNull final String emptyText) {
        this.emptyText = emptyText;
        setListData(entries.toArray(new PaletteEntry[0]));
        setHovered(-1);
        repaint();
    }

    private void setHovered(final int index) {
        if (hovered != index) {
            repaintCell(hovered);
            hovered = index;
            repaintCell(hovered);
        }
    }

    private void repaintCell(final int index) {
        Rectangle bounds = index < 0 ? null : getCellBounds(index, index);
        if (bounds != null) {
            repaint(bounds);
        }
    }

    int getHovered() {
        return hovered;
    }

    /** In contrast to {@link #locationToIndex} the area below the last entry does not belong to it. */
    int indexAt(@NotNull final Point point) {
        int index = locationToIndex(point);
        return index >= 0 && getCellBounds(index, index).contains(point) ? index : -1;
    }

    /**
     * Lets the user choose an entry with the keyboard while the focus is in the text field.
     *
     * @param field the text field for the search.
     * @param choose is called for the return key.
     */
    void connect(@NotNull final JTextField field, @NotNull final ActionListener choose) {
        bind(field, KeyEvent.VK_DOWN, e -> move(rows ? 1 : getColumns()));
        bind(field, KeyEvent.VK_UP, e -> move(rows ? -1 : -getColumns()));
        bind(field, KeyEvent.VK_PAGE_DOWN, e -> move(getPage()));
        bind(field, KeyEvent.VK_PAGE_UP, e -> move(-getPage()));
        field.addActionListener(choose);
        bind(this, KeyEvent.VK_ENTER, choose);
    }

    private static void bind(final JComponent component, final int key, final ActionListener action) {
        UIUtil.bindAction(component, WHEN_FOCUSED, "palette-" + key, KeyStroke.getKeyStroke(key, 0),
                (ActionEvent e) -> action.actionPerformed(e));
    }

    private int getColumns() {
        return Math.max(1, getWidth() / Math.max(1, getFixedCellWidth()));
    }

    private int getPage() {
        return Math.max(1, getVisibleRect().height / getFixedCellHeight() - 1) * (rows ? 1 : getColumns());
    }

    private void move(final int offset) {
        int count = getModel().getSize();
        if (count > 0) {
            int index = getSelectedIndex() < 0 ? 0 : getSelectedIndex() + offset;
            index = Math.max(0, Math.min(count - 1, index));
            setSelectedIndex(index);
            ensureIndexIsVisible(index);
        }
    }

    @Override
    protected void paintComponent(final Graphics g) {
        super.paintComponent(g);
        if (getModel().getSize() == 0 && !emptyText.isEmpty()) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setColor(ThemeColors.secondaryText(getBackground()));
            g2.setFont(getFont());
            Object hints = java.awt.Toolkit.getDefaultToolkit().getDesktopProperty("awt.font.desktophints");
            if (hints instanceof java.util.Map) {
                g2.addRenderingHints((java.util.Map<?, ?>) hints);
            }
            FontMetrics metrics = g2.getFontMetrics();
            int y = MARGIN + metrics.getAscent();
            for (String line : PaletteEntryRenderer.wrap(emptyText, metrics, getWidth() - 2 * MARGIN, 8)) {
                g2.drawString(line, MARGIN, y);
                y += metrics.getHeight();
            }
            g2.dispose();
        }
    }
}
