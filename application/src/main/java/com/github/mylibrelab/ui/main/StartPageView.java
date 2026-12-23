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

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.nio.file.Path;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ScrollPaneConstants;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

import org.jetbrains.annotations.NotNull;

import com.github.mylibrelab.resources.ProjectLinks;
import com.github.mylibrelab.resources.Resources;
import com.github.mylibrelab.ui.ThemeColors;
import com.github.mylibrelab.ui.UIStyle;
import com.github.mylibrelab.ui.icons.AllIcons;
import com.github.mylibrelab.ui.icons.Icons;

/**
 * The start page with the first steps, the last opened files and examples.
 */
public class StartPageView extends JPanel {

    private static final int GAP = 8;
    private static final int LARGE_GAP = 24;
    private static final int ICON_SIZE = 20;
    private static final int LOGO_SIZE = 40;
    private static final int COLUMN_WIDTH = 230;
    private static final int MAXIMUM_WIDTH = 1000;
    private static final int MAXIMUM_RECENT_FILES = 6;
    private static final float TITLE = 1.7f;
    private static final float HEADING = 1.2f;

    private final transient StartPageModule model;
    private final JPanel recent = column();
    private final JPanel topics = new JPanel(new GridLayout(0, 1, LARGE_GAP, LARGE_GAP)) {
        @Override
        public Dimension getMaximumSize() {
            return new Dimension(MAXIMUM_WIDTH, getPreferredSize().height);
        }
    };

    /**
     * @param model the content.
     */
    public StartPageView(@NotNull final StartPageModule model) {
        super(new BorderLayout());
        this.model = model;

        Page page = new Page();
        page.setBorder(BorderFactory.createEmptyBorder(LARGE_GAP, LARGE_GAP, LARGE_GAP, LARGE_GAP));
        page.add(createTitle());
        page.add(createActions());
        page.add(heading("start.recent"));
        page.add(recent);
        page.add(heading("start.examples"));
        page.add(topics);
        page.add(heading("start.help"));
        page.add(createLinks());
        for (Component c : page.getComponents()) {
            ((JComponent) c).setAlignmentX(LEFT_ALIGNMENT);
        }

        JScrollPane scrollPane = new JScrollPane(page, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        scrollPane.getVerticalScrollBar().setUnitIncrement(ICON_SIZE);
        add(scrollPane, BorderLayout.CENTER);

        ExampleTopic.load().forEach(topic -> topics.add(createTopic(topic)));
        updateRecentFiles();
        model.setListener(() -> SwingUtilities.invokeLater(this::updateRecentFiles));
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(final ComponentEvent e) {
                int width = Math.min(MAXIMUM_WIDTH, getWidth() - 2 * LARGE_GAP);
                ((GridLayout) topics.getLayout()).setColumns(Math.max(1, width / COLUMN_WIDTH));
                ((GridLayout) topics.getLayout()).setRows(0);
                topics.revalidate();
            }
        });
    }

    private static JPanel column() {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        return panel;
    }

    private static JComponent createTitle() {
        JLabel title = new JLabel(Resources.getString("start.title"), Icons.resize(AllIcons.LOGO, LOGO_SIZE),
                SwingConstants.LEADING);
        title.setIconTextGap(2 * GAP);
        UIStyle.withTransformedFont(title, f -> f.deriveFont(Font.BOLD, f.getSize2D() * TITLE));
        title.setBorder(BorderFactory.createEmptyBorder(0, 0, LARGE_GAP / 2, 0));
        return title;
    }

    private static JComponent heading(final String key) {
        JLabel label = new JLabel(Resources.getString(key));
        UIStyle.withTransformedFont(label, f -> f.deriveFont(Font.BOLD, f.getSize2D() * HEADING));
        label.setBorder(BorderFactory.createEmptyBorder(LARGE_GAP, 0, GAP, 0));
        return label;
    }

    private JComponent createActions() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEADING, 0, 0));
        StartPageModule.Handler handler = model.getHandler();
        panel.add(action("start.newProject", AllIcons.Legacy.NEW_DOCUMENT, handler::createProject));
        panel.add(Box.createHorizontalStrut(GAP));
        panel.add(action("start.openProject", AllIcons.Legacy.OPEN, handler::openProject));
        return panel;
    }

    private static JButton action(final String key, final Icon icon, final Runnable action) {
        JButton button = new JButton(Resources.getString(key));
        Icons.install(button, icon, ICON_SIZE);
        button.setMargin(new Insets(GAP, 2 * GAP, GAP, 2 * GAP));
        button.setIconTextGap(GAP);
        button.addActionListener(e -> action.run());
        return button;
    }

    private JComponent createLinks() {
        JPanel panel = column();
        StartPageModule.Handler handler = model.getHandler();
        panel.add(link(Resources.getString("start.documentation"), null,
                () -> handler.openLink(ProjectLinks.USER_DOCUMENTATION)));
        panel.add(link(Resources.getString("start.homepage"), null, () -> handler.openLink(ProjectLinks.HOMEPAGE)));
        panel.add(link(Resources.getString("start.tutorials"), null, () -> handler.openLink(ProjectLinks.TUTORIALS)));
        panel.add(link(Resources.getString("start.forum"), null, () -> handler.openLink(ProjectLinks.FORUM)));
        return panel;
    }

    private JComponent createTopic(final ExampleTopic topic) {
        JPanel panel = column();
        JLabel title = UIStyle.withBoldFont(new JLabel(topic.getName()));
        title.setBorder(BorderFactory.createEmptyBorder(0, 0, GAP / 2, 0));
        panel.add(title);
        for (ExampleTopic.Example example : topic.getExamples()) {
            JButton link = link(example.getName(), null, () -> model.getHandler().openFile(model.getFile(example)));
            link.setEnabled(model.exists(example));
            panel.add(link);
        }
        return panel;
    }

    private void updateRecentFiles() {
        recent.removeAll();
        List<Path> files = model.getRecentFiles();
        if (files.isEmpty()) {
            JLabel empty = new JLabel(Resources.getString("start.noRecent"));
            UIStyle.withDynamic(empty, l -> l.setForeground(ThemeColors.secondaryText(ThemeColors.background())));
            recent.add(empty);
        }
        for (Path file : files.subList(0, Math.min(MAXIMUM_RECENT_FILES, files.size()))) {
            String name = file.getFileName().toString().replaceFirst("(?i)\\.vlogic$", "");
            recent.add(link(name, String.valueOf(file.getParent()), () -> model.getHandler().openFile(file)));
        }
        recent.revalidate();
        recent.repaint();
    }

    /** A button which looks like a link. In contrast to a label it is reachable with the keyboard. */
    private static JButton link(final String text, final String details, final Runnable action) {
        JButton button = new JButton();
        UIStyle.withDynamic(button, b -> {
            String color = html(ThemeColors.accent(ThemeColors.background()));
            String gray = html(ThemeColors.secondaryText(ThemeColors.background()));
            b.setText("<html><nobr><font color=" + color + ">" + escape(text) + "</font>"
                    + (details == null ? "" : " &nbsp;<font color=" + gray + ">" + escape(details) + "</font>")
                    + "</nobr></html>");
        });
        button.getAccessibleContext().setAccessibleName(text);
        button.setToolTipText(details);
        button.putClientProperty("JButton.variant", "borderless");
        button.setHorizontalAlignment(SwingConstants.LEADING);
        button.setMargin(new Insets(1, GAP / 2, 1, GAP / 2));
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setAlignmentX(LEFT_ALIGNMENT);
        button.addActionListener(e -> action.run());
        return button;
    }

    private static String html(final java.awt.Color color) {
        return String.format("#%06x", color.getRGB() & 0xffffff);
    }

    private static String escape(final String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;");
    }

    /** Uses the width of the window instead of a horizontal scroll bar. */
    private static final class Page extends JPanel implements Scrollable {

        private Page() {
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(final Rectangle visible, final int orientation, final int direction) {
            return ICON_SIZE;
        }

        @Override
        public int getScrollableBlockIncrement(final Rectangle visible, final int orientation, final int direction) {
            return visible.height - ICON_SIZE;
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }
}
