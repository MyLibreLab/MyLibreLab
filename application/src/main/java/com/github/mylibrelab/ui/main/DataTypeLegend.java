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
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Window;
import java.awt.event.KeyEvent;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.KeyStroke;
import javax.swing.WindowConstants;

import org.jetbrains.annotations.NotNull;

import com.github.mylibrelab.resources.Resources;
import com.github.mylibrelab.ui.UIUtil;

import VisualLogic.ExternalIF;
import VisualLogic.VSDataType;

/**
 * Explains the colours and lines of the wires.
 */
public final class DataTypeLegend extends JPanel {

    private static final int GAP = 6;
    private static final int LINE_WIDTH = 70;
    private static final int LINE_HEIGHT = 20;
    private static final int COLUMNS = 2;
    private static final int[] TYPES = {ExternalIF.C_BOOLEAN, ExternalIF.C_INTEGER, ExternalIF.C_DOUBLE,
            ExternalIF.C_STRING, ExternalIF.C_BYTE, ExternalIF.C_COLOR, ExternalIF.C_IMAGE, ExternalIF.C_FONT,
            ExternalIF.C_CANVAS, ExternalIF.C_GROUP, ExternalIF.C_OBJECT, ExternalIF.C_FLOWINFO,
            ExternalIF.C_WAVEFORM, ExternalIF.C_ERROR, ExternalIF.C_COMPLEX, ExternalIF.C_CLUSTER,
            ExternalIF.C_ENUM, ExternalIF.C_VARIANT,
            ExternalIF.C_ARRAY1D_BOOLEAN, ExternalIF.C_ARRAY1D_INTEGER, ExternalIF.C_ARRAY1D_DOUBLE,
            ExternalIF.C_ARRAY1D_STRING, ExternalIF.C_ARRAY1D_BYTE, ExternalIF.C_ARRAY2D_BOOLEAN,
            ExternalIF.C_ARRAY2D_INTEGER, ExternalIF.C_ARRAY2D_DOUBLE, ExternalIF.C_ARRAY2D_STRING,
            ExternalIF.C_ARRAY2D_BYTE};

    DataTypeLegend() {
        super(new GridLayout(0, COLUMNS, 3 * GAP, GAP));
        setBorder(BorderFactory.createEmptyBorder(2 * GAP, 2 * GAP, 2 * GAP, 2 * GAP));
        for (int type : TYPES) {
            JPanel row = new JPanel(new BorderLayout(GAP, 0));
            row.add(new Line(type), BorderLayout.WEST);
            row.add(new JLabel(getName(type) + " (" + VSDataType.getDataTypeShortCut(type) + ")"),
                    BorderLayout.CENTER);
            add(row);
        }
    }

    /**
     * Returns the readable name of a data type of a pin.
     */
    @NotNull
    public static String getName(final int type) {
        for (int known : TYPES) {
            if (known == type) {
                return Resources.getString("dataType." + VSDataType.getDataTypeShortCut(type));
            }
        }
        return VSDataType.getDataTypeShortCut(type);
    }

    /**
     * Shows the legend. It can stay open while the user edits a panel.
     */
    public static void show(@NotNull final Window owner) {
        JDialog dialog = new JDialog(owner, Resources.getString("dataType.title"));
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        dialog.add(new JScrollPane(new DataTypeLegend()));
        UIUtil.bindAction(dialog.getRootPane(), JComponent.WHEN_IN_FOCUSED_WINDOW, "close",
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), e -> dialog.dispose());
        dialog.pack();
        dialog.setLocationRelativeTo(owner);
        dialog.setVisible(true);
    }

    /** A part of a wire on the background of the circuit panel. */
    private static final class Line extends JComponent {

        private final int type;

        private Line(final int type) {
            this.type = type;
            setPreferredSize(new Dimension(LINE_WIDTH, LINE_HEIGHT));
        }

        @Override
        protected void paintComponent(final Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setColor(Color.WHITE);
            g2.fillRect(0, 0, getWidth(), getHeight());
            VSDataType.setColorStrokeFromDataType(g2, type);
            g2.drawLine(GAP, getHeight() / 2, getWidth() - GAP, getHeight() / 2);
            g2.dispose();
        }
    }
}
