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
import java.awt.CardLayout;
import java.awt.Dimension;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;

import org.jetbrains.annotations.NotNull;

import com.github.mylibrelab.resources.Resources;

/**
 * Arranges the areas of the main window: the elements and projects at the left, the VMs or the
 * start page in the
 * center and the properties and the documentation of the selected element at the right.
 */
public class MainWindowPanel extends JPanel {

    private static final String START = "start";
    private static final String VMS = "vms";
    private static final int MINIMUM_SIDE_WIDTH = 200;
    private static final int MINIMUM_CENTER_WIDTH = 300;
    private static final double PROPERTIES_PART = 0.6;

    private final JTabbedPane left = new JTabbedPane();
    private final CardLayout cards = new CardLayout();
    private final JPanel center = new JPanel(cards);
    private final JSplitPane inspector;
    private final JSplitPane centerAndInspector;
    private final JSplitPane leftAndRest;
    private final JComponent palette;
    private final JComponent projects;
    private final StatusBar statusBar = new StatusBar();
    private int inspectorWidth;
    private boolean vmsVisible;

    /**
     * @param palette the elements.
     * @param projects the tree with the projects.
     * @param startPage is shown as long as no VM is open.
     * @param vms the open VMs.
     * @param properties the properties of the selected element.
     * @param documentation the documentation of the selected element.
     */
    public MainWindowPanel(@NotNull final JComponent palette, @NotNull final JComponent projects,
            @NotNull final JComponent startPage, @NotNull final JComponent vms, @NotNull final JComponent properties,
            @NotNull final JComponent documentation) {
        super(new BorderLayout());
        this.palette = palette;
        this.projects = projects;

        left.addTab(Resources.getString("main.elements"), palette);
        left.addTab(Resources.getString("main.projects"), projects);
        left.setMinimumSize(new Dimension(MINIMUM_SIDE_WIDTH, 0));

        center.add(startPage, START);
        center.add(vms, VMS);
        center.setMinimumSize(new Dimension(MINIMUM_CENTER_WIDTH, 0));

        inspector = split(JSplitPane.VERTICAL_SPLIT, properties, documentation, PROPERTIES_PART);
        inspector.setMinimumSize(new Dimension(MINIMUM_SIDE_WIDTH, 0));
        centerAndInspector = split(JSplitPane.HORIZONTAL_SPLIT, center, inspector, 1);
        leftAndRest = split(JSplitPane.HORIZONTAL_SPLIT, left, centerAndInspector, 0);
        add(leftAndRest, BorderLayout.CENTER);
        add(statusBar, BorderLayout.SOUTH);
        showInspector(false);
        left.setSelectedComponent(projects);
    }

    private static JSplitPane split(final int orientation, final JComponent first, final JComponent second,
            final double weight) {
        JSplitPane pane = new JSplitPane(orientation, true, first, second);
        pane.setResizeWeight(weight);
        pane.setBorder(BorderFactory.createEmptyBorder());
        return pane;
    }

    /**
     * Shows either the open VMs or the start page.
     *
     * @param visible whether there is an open VM.
     */
    public void setVMsVisible(final boolean visible) {
        if (vmsVisible == visible) {
            return;
        }
        if (vmsVisible) {
            inspectorWidth = getInspectorWidth();
        }
        vmsVisible = visible;
        cards.show(center, visible ? VMS : START);
        showInspector(visible);
        left.setSelectedComponent(visible ? palette : projects);
        if (visible) {
            setInspectorWidth(inspectorWidth);
        }
        revalidate();
    }

    @NotNull
    public StatusBar getStatusBar() {
        return statusBar;
    }

    private void showInspector(final boolean visible) {
        inspector.setVisible(visible);
        centerAndInspector.setDividerSize(visible ? leftAndRest.getDividerSize() : 0);
    }

    /** Shows the tab with the elements. */
    public void showPalette() {
        left.setSelectedComponent(palette);
    }

    /** Shows the tab with the projects. */
    public void showProjects() {
        left.setSelectedComponent(projects);
    }

    public int getLeftWidth() {
        return leftAndRest.getDividerLocation();
    }

    public void setLeftWidth(final int width) {
        leftAndRest.setDividerLocation(Math.max(MINIMUM_SIDE_WIDTH, width));
    }

    public int getInspectorWidth() {
        return inspector.isVisible() && inspector.getWidth() > 0 ? inspector.getWidth() : inspectorWidth;
    }

    /**
     * @param width the width of the area at the right.
     */
    public void setInspectorWidth(final int width) {
        inspectorWidth = Math.max(MINIMUM_SIDE_WIDTH, width);
        inspector.setPreferredSize(new Dimension(inspectorWidth, inspector.getPreferredSize().height));
        centerAndInspector.setDividerLocation(-1);
        if (centerAndInspector.getWidth() > 0) {
            centerAndInspector.setDividerLocation(
                    centerAndInspector.getWidth() - inspectorWidth - centerAndInspector.getDividerSize());
        }
    }
}
