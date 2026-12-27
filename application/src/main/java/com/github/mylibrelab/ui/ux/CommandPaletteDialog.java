/*
 * Copyright (C) 2026 MyLibreLab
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

package com.github.mylibrelab.ui.ux;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Font;
import java.awt.Frame;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/**
 * Keyboard-first fuzzy Command Palette ({@code Ctrl+Shift+P}) giving instant access to editor,
 * debugging, zoom, alignment, JSON export, analyzer, and profiler commands.
 */
public final class CommandPaletteDialog extends JDialog {

    public record CommandEntry(String category, String title, String shortcut, Runnable action) {
        public String searchableText() {
            return (category + " " + title + " " + shortcut).toLowerCase(Locale.ROOT);
        }
    }

    private record ScoredCommand(CommandEntry entry, int score) {}

    private final transient List<CommandEntry> allCommands;
    private final DefaultListModel<CommandEntry> listModel = new DefaultListModel<>();
    private final JList<CommandEntry> list = new JList<>(listModel);
    private final JTextField searchField = new JTextField();

    public CommandPaletteDialog(final Frame owner, final List<CommandEntry> commands) {
        super(owner, "Command Palette", true);
        this.allCommands = List.copyOf(commands);

        searchField.setFont(searchField.getFont().deriveFont(Font.PLAIN, 14f));
        searchField.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));

        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setCellRenderer(new CommandRenderer());
        list.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(final MouseEvent e) {
                if (e.getClickCount() == 2) {
                    runSelected();
                }
            }
        });

        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(final DocumentEvent e) {
                refreshList();
            }

            @Override
            public void removeUpdate(final DocumentEvent e) {
                refreshList();
            }

            @Override
            public void changedUpdate(final DocumentEvent e) {
                refreshList();
            }
        });

        searchField.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(final KeyEvent e) {
                handleKey(e);
            }
        });

        JPanel root = new JPanel(new BorderLayout(0, 4));
        root.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        root.add(searchField, BorderLayout.NORTH);
        root.add(new JScrollPane(list), BorderLayout.CENTER);
        setContentPane(root);
        setSize(560, 380);
        setLocationRelativeTo(owner);
        refreshList();
    }

    /**
     * Ranks commands against a fuzzy query (prefix > substring > subsequence match).
     */
    public static List<CommandEntry> filterCommands(final List<CommandEntry> commands, final String query) {
        if (query == null || query.isBlank()) {
            return List.copyOf(commands);
        }
        String needle = query.trim().toLowerCase(Locale.ROOT);
        List<ScoredCommand> scored = new ArrayList<>();
        for (CommandEntry entry : commands) {
            int score = scoreMatch(entry, needle);
            if (score > 0) {
                scored.add(new ScoredCommand(entry, score));
            }
        }
        scored.sort(Comparator.comparingInt(ScoredCommand::score).reversed()
                .thenComparing(sc -> sc.entry().title()));
        List<CommandEntry> result = new ArrayList<>(scored.size());
        for (ScoredCommand sc : scored) {
            result.add(sc.entry());
        }
        return result;
    }

    private static int scoreMatch(final CommandEntry entry, final String needle) {
        String title = entry.title().toLowerCase(Locale.ROOT);
        String combined = entry.searchableText();
        if (title.startsWith(needle)) {
            return 1000 - title.length();
        }
        int idx = title.indexOf(needle);
        if (idx >= 0) {
            return 700 - idx;
        }
        int fullIdx = combined.indexOf(needle);
        if (fullIdx >= 0) {
            return 500 - fullIdx;
        }
        int pos = 0;
        for (int i = 0; i < combined.length() && pos < needle.length(); i++) {
            if (combined.charAt(i) == needle.charAt(pos)) {
                pos++;
            }
        }
        return pos == needle.length() ? 200 : 0;
    }

    private void refreshList() {
        listModel.clear();
        for (CommandEntry entry : filterCommands(allCommands, searchField.getText())) {
            listModel.addElement(entry);
        }
        if (!listModel.isEmpty()) {
            list.setSelectedIndex(0);
        }
    }

    private void handleKey(final KeyEvent e) {
        int code = e.getKeyCode();
        if (code == KeyEvent.VK_ESCAPE) {
            dispose();
        } else if (code == KeyEvent.VK_ENTER) {
            runSelected();
        } else if (code == KeyEvent.VK_DOWN && !listModel.isEmpty()) {
            int next = Math.min(listModel.size() - 1, list.getSelectedIndex() + 1);
            list.setSelectedIndex(next);
            list.ensureIndexIsVisible(next);
            e.consume();
        } else if (code == KeyEvent.VK_UP && !listModel.isEmpty()) {
            int prev = Math.max(0, list.getSelectedIndex() - 1);
            list.setSelectedIndex(prev);
            list.ensureIndexIsVisible(prev);
            e.consume();
        }
    }

    private void runSelected() {
        CommandEntry selected = list.getSelectedValue();
        dispose();
        if (selected != null && selected.action() != null) {
            selected.action().run();
        }
    }

    private static final class CommandRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(final JList<?> l, final Object value,
                final int index, final boolean isSelected, final boolean cellHasFocus) {
            JLabel label = (JLabel) super.getListCellRendererComponent(l, value, index, isSelected, cellHasFocus);
            if (value instanceof CommandEntry entry) {
                String shortcutPart = entry.shortcut() == null || entry.shortcut().isBlank()
                        ? ""
                        : ("   [" + entry.shortcut() + "]");
                label.setText(entry.category() + ": " + entry.title() + shortcutPart);
                label.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
            }
            return label;
        }
    }
}
