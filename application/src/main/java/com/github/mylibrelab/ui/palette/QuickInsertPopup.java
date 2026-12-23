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

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Point;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingUtilities;

import org.jetbrains.annotations.NotNull;

import com.github.mylibrelab.resources.Resources;
import com.github.mylibrelab.ui.listeners.DocumentChangeListener;

/**
 * Inserts an element with the keyboard only: type a part of the name and press the return key.
 */
public final class QuickInsertPopup extends JPopupMenu {

    private static final int WIDTH = 320;
    private static final int HEIGHT = 300;
    private static final int GAP = 6;

    private final JTextField search = ElementPaletteView.createSearchField(Resources.getString("palette.search"));
    private final PaletteList list = new PaletteList();
    private final transient ElementPaletteModule module;
    private final transient Consumer<PaletteEntry> insert;

    private QuickInsertPopup(final ElementPaletteModule module, final PaletteEntry root,
            final Consumer<PaletteEntry> insert) {
        this.module = module;
        this.insert = insert;
        PaletteSearch paletteSearch = new PaletteSearch(root);
        list.setRows(true);
        list.connect(search, e -> choose());
        list.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(final MouseEvent e) {
                if (list.indexAt(e.getPoint()) >= 0) {
                    choose();
                }
            }
        });
        search.getDocument().addDocumentListener((DocumentChangeListener) e -> update(paletteSearch));

        JScrollPane scrollPane = new JScrollPane(list, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        JPanel content = new JPanel(new BorderLayout(0, GAP));
        content.setBorder(BorderFactory.createEmptyBorder(GAP, GAP, GAP, GAP));
        content.setPreferredSize(new Dimension(WIDTH, HEIGHT));
        content.add(search, BorderLayout.NORTH);
        content.add(scrollPane, BorderLayout.CENTER);
        add(content);
        update(paletteSearch);
    }

    /**
     * Opens the popup.
     *
     * @param module the elements.
     * @param invoker the component below the popup.
     * @param position the position of the popup in the component.
     * @param insert receives the chosen element.
     * @return the popup or null if there are no elements yet.
     */
    public static QuickInsertPopup show(@NotNull final ElementPaletteModule module, @NotNull final Component invoker,
            @NotNull final Point position, @NotNull final Consumer<PaletteEntry> insert) {
        PaletteEntry root = module.getRoot();
        if (root == null) {
            return null;
        }
        QuickInsertPopup popup = new QuickInsertPopup(module, root, insert);
        popup.show(invoker, position.x, position.y);
        SwingUtilities.invokeLater(popup.search::requestFocusInWindow);
        return popup;
    }

    private void update(final PaletteSearch paletteSearch) {
        String query = search.getText().trim();
        List<PaletteEntry> entries = paletteSearch.find(query);
        String empty = entries.isEmpty() ? module.getNothingFoundText(query) : "";
        list.setEntries(entries, query.isEmpty() ? Resources.getString("palette.quickInsertHint") : empty);
        if (!entries.isEmpty()) {
            list.setSelectedIndex(0);
            list.ensureIndexIsVisible(0);
        }
    }

    private void choose() {
        PaletteEntry entry = list.getSelectedValue();
        if (entry != null) {
            setVisible(false);
            insert.accept(entry);
        }
    }
}
