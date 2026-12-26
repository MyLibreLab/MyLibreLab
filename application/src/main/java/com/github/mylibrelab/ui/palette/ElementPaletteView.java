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
import java.awt.datatransfer.Transferable;
import java.awt.dnd.DragSource;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingUtilities;
import javax.swing.TransferHandler;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import com.github.mylibrelab.resources.Resources;
import com.github.mylibrelab.ui.ThemeColors;
import com.github.mylibrelab.ui.UIUtil;
import com.github.mylibrelab.ui.icons.AllIcons;
import com.github.mylibrelab.ui.icons.Icons;
import com.github.mylibrelab.ui.listeners.DocumentChangeListener;

/**
 * The palette with a search field and below it either the open category or the results of the
 * search.
 */
public class ElementPaletteView extends JPanel {

    private static final int GAP = 6;
    private static final int ICON_SIZE = 16;

    private final transient ElementPaletteModule model;
    private final JTextField search = createSearchField(Resources.getString("palette.search"));
    private final JButton back = createButton();
    private final JButton manage = createButton();
    private final JLabel title = new JLabel();
    private final PaletteList list = new PaletteList();
    private transient PaletteEntry shownRoot;
    private transient PaletteSearch paletteSearch;
    private transient MouseEvent dragStart;

    /**
     * @param model the elements.
     */
    public ElementPaletteView(@NotNull final ElementPaletteModule model) {
        super(new BorderLayout());
        this.model = model;

        Icons.install(back, AllIcons.Legacy.BACK, ICON_SIZE);
        back.setToolTipText(Resources.getString("palette.back"));
        back.getAccessibleContext().setAccessibleName(back.getToolTipText());
        back.addActionListener(e -> goBack());
        Icons.install(manage, AllIcons.Actions.Settings, ICON_SIZE);
        manage.setToolTipText(Resources.getString("palette.manage"));
        manage.getAccessibleContext().setAccessibleName(manage.getToolTipText());
        manage.addActionListener(e -> model.getHandler().manage(model.getOpenCategory()));

        JPanel path = new JPanel(new BorderLayout(GAP, 0));
        path.add(back, BorderLayout.WEST);
        path.add(title, BorderLayout.CENTER);
        path.add(manage, BorderLayout.EAST);
        JPanel head = new JPanel(new BorderLayout(0, GAP));
        head.setBorder(BorderFactory.createEmptyBorder(GAP, GAP, GAP, GAP));
        head.add(search, BorderLayout.NORTH);
        head.add(path, BorderLayout.SOUTH);
        add(head, BorderLayout.NORTH);

        JScrollPane scrollPane = new JScrollPane(list, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scrollPane.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, ThemeColors.border()));
        add(scrollPane, BorderLayout.CENTER);

        initList();
        search.getDocument().addDocumentListener((DocumentChangeListener) e -> update());
        UIUtil.bindAction(search, WHEN_FOCUSED, "palette-clear", KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                e -> search.setText(""));
        model.addListener(this::update);
        update();
    }

    private static JButton createButton() {
        JButton button = new JButton();
        button.putClientProperty("JButton.variant", "borderlessRectangular");
        button.putClientProperty("JButton.square", true);
        return button;
    }

    @NotNull
    static JTextField createSearchField(@NotNull final String hint) {
        JTextField field = new JTextField();
        field.putClientProperty("JTextField.variant", "search");
        field.putClientProperty("JTextField.showClear", true);
        field.putClientProperty("JTextComponent.defaultText", hint);
        field.getAccessibleContext().setAccessibleName(hint);
        return field;
    }

    private void initList() {
        list.getAccessibleContext().setAccessibleName(Resources.getString("palette.title"));
        list.connect(search, e -> choose(list.getSelectedValue()));
        UIUtil.bindAction(list, WHEN_FOCUSED, "palette-back", KeyStroke.getKeyStroke(KeyEvent.VK_BACK_SPACE, 0),
                e -> goBack());
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mousePressed(final MouseEvent e) {
                dragStart = SwingUtilities.isLeftMouseButton(e) ? e : null;
                showPopup(e);
            }

            @Override
            public void mouseDragged(final MouseEvent e) {
                drag(e);
            }

            @Override
            public void mouseReleased(final MouseEvent e) {
                dragStart = null;
                showPopup(e);
            }

            @Override
            public void mouseClicked(final MouseEvent e) {
                click(e);
            }
        };
        list.addMouseListener(mouse);
        list.addMouseMotionListener(mouse);
        list.setTransferHandler(new TransferHandler() {
            @Override
            public int getSourceActions(final JComponent c) {
                return COPY;
            }

            @Override
            protected Transferable createTransferable(final JComponent c) {
                PaletteEntry entry = list.getSelectedValue();
                return entry == null || entry.isCategory() ? null : new PaletteTransferable(entry);
            }
        });
    }

    /**
     * Starts to drag the pressed element as soon as the mouse is far enough away. This is not left to
     * JList#setDragEnabled, because the list of Darklaf then needs a class of SwingX, which is not part
     * of the program, and throws an error for each press of the mouse button.
     */
    private void drag(final MouseEvent e) {
        if (dragStart == null || Math.max(Math.abs(e.getX() - dragStart.getX()),
                Math.abs(e.getY() - dragStart.getY())) <= DragSource.getDragThreshold()) {
            return;
        }
        MouseEvent start = dragStart;
        dragStart = null;
        int index = list.indexAt(start.getPoint());
        if (index >= 0 && !list.getModel().getElementAt(index).isCategory()) {
            // The selection may have followed the mouse to the next entry.
            list.setSelectedIndex(index);
            list.getTransferHandler().exportAsDrag(list, start, TransferHandler.COPY);
        }
    }

    private void click(final MouseEvent e) {
        int index = list.indexAt(e.getPoint());
        if (index < 0 || !SwingUtilities.isLeftMouseButton(e)) {
            return;
        }
        PaletteEntry entry = list.getModel().getElementAt(index);
        if (entry.isCategory()) {
            choose(entry);
        } else if (e.getClickCount() == 1) {
            model.getHandler().startAdding(entry);
        } else if (e.getClickCount() == 2) {
            model.getHandler().insert(entry);
        }
    }

    private void showPopup(final MouseEvent e) {
        int index = list.indexAt(e.getPoint());
        if (!e.isPopupTrigger() || !model.hasPanel()) {
            return;
        }
        PaletteEntry entry = index < 0 ? null : list.getModel().getElementAt(index);
        list.setSelectedIndex(index);
        JPopupMenu menu = new JPopupMenu();
        if (entry != null) {
            menu.add(item(entry.isCategory() ? "palette.open" : "palette.insert", () -> choose(entry)));
            if (list.isRows() && !entry.isCategory()) {
                menu.add(item("palette.showCategory", () -> open(entry.getParent())));
            }
            menu.addSeparator();
        }
        PaletteEntry parent = entry == null ? model.getOpenCategory() : entry.getParent();
        PaletteEntry category = entry != null && entry.isCategory() ? entry : parent;
        menu.add(item("palette.manage", () -> model.getHandler().manage(category)));
        menu.add(item("palette.reload", model::reload));
        menu.show(list, e.getX(), e.getY());
    }

    private static JMenuItem item(final String key, final Runnable action) {
        JMenuItem item = new JMenuItem(Resources.getString(key));
        item.addActionListener(e -> action.run());
        return item;
    }

    /** Opens a category or adds an element. */
    private void choose(@Nullable final PaletteEntry entry) {
        if (entry != null && entry.isCategory()) {
            open(entry);
        } else if (entry != null) {
            model.getHandler().insert(entry);
        }
    }

    private void open(final PaletteEntry category) {
        model.open(category);
        search.setText("");
        list.requestFocusInWindow();
    }

    private void goBack() {
        PaletteEntry category = model.getOpenCategory();
        if (!search.getText().isBlank()) {
            search.setText("");
        } else if (category != null && category != model.getRoot() && category.getParent() != null) {
            model.open(category.getParent());
        }
    }

    /**
     * Lets the user type what to search.
     */
    public void focusSearch() {
        search.requestFocusInWindow();
        search.selectAll();
    }

    private void update() {
        PaletteEntry root = model.getRoot();
        if (root != shownRoot) {
            shownRoot = root;
            paletteSearch = null;
        }
        String query = search.getText().trim();
        boolean searching = !query.isEmpty() && root != null;
        if (root == null) {
            showNothing();
        } else if (searching) {
            showResults(root, query);
        } else {
            showCategory(root, model.getOpenCategory());
        }
        back.setEnabled(searching || model.getOpenCategory() != root);
        manage.setEnabled(root != null);
        search.setEnabled(root != null);
        list.scrollRectToVisible(new java.awt.Rectangle(0, 0, 1, 1));
    }

    private void showNothing() {
        boolean loading = model.hasPanel();
        showEntries(loading ? getRootName() : " ", false, Collections.emptyList(),
                Resources.getString(loading ? "palette.loading" : "palette.noPanel"));
    }

    private void showResults(final PaletteEntry root, final String query) {
        if (paletteSearch == null) {
            paletteSearch = new PaletteSearch(root);
        }
        List<PaletteEntry> found = paletteSearch.find(query);
        showEntries(Resources.getString("palette.results").replace("{0}", Integer.toString(found.size())), true, found,
                found.isEmpty() ? model.getNothingFoundText(query) : "");
        if (!found.isEmpty()) {
            list.setSelectedIndex(0);
        }
    }

    private void showCategory(final PaletteEntry root, final PaletteEntry category) {
        String name = category == root ? getRootName()
                : category.getCategoryNames().stream().map(n -> n + " \u203a ").collect(Collectors.joining())
                        + category.getName();
        showEntries(name, false, category.getChildren(), Resources.getString("palette.emptyCategory"));
    }

    private String getRootName() {
        return Resources.getString(model.isFrontPanel() ? "palette.frontElements" : "palette.circuitElements");
    }

    private void showEntries(final String name, final boolean rows, final List<PaletteEntry> entries,
            final String empty) {
        title.setText(name);
        title.setToolTipText(name);
        if (list.isRows() != rows) {
            list.setRows(rows);
        }
        list.setEntries(entries, empty);
    }
}
