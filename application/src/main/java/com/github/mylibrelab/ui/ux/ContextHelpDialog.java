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
import java.awt.Font;
import java.awt.Frame;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import javax.swing.BorderFactory;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.Timer;
import javax.swing.table.DefaultTableModel;

import com.github.mylibrelab.ui.main.DataTypeLegend;

import VisualLogic.Basis;
import VisualLogic.Element;
import VisualLogic.ExternalIF;
import VisualLogic.JPin;
import VisualLogic.VMObject;
import VisualLogic.VSDataType;

/**
 * Live Context Help window ({@code Ctrl+H}) matching LabVIEW's Context Help inspector, displaying
 * the selected element's name, path, and complete pin-out with data type names and descriptions.
 */
public final class ContextHelpDialog extends JDialog {

    private static final String[] COLUMNS = {"#", "Direction", "Data Type", "Description"};

    public record PinInfo(int index, String direction, String dataType, String description) {}

    public record ElementHelp(String title, String path, List<PinInfo> pins) {
        public ElementHelp {
            pins = List.copyOf(pins);
        }
    }

    private final transient Supplier<Basis> basisSupplier;
    private final JLabel titleLabel = new JLabel("Select an element to inspect its pins");
    private final JLabel pathLabel = new JLabel(" ");
    private final DefaultTableModel model;
    private final Timer refreshTimer;
    private int lastElementId = Integer.MIN_VALUE;

    public ContextHelpDialog(final Frame owner, final Supplier<Basis> basisSupplier) {
        super(owner, "Context Help (Ctrl+H)", false);
        this.basisSupplier = basisSupplier;
        this.model = new DefaultTableModel(COLUMNS, 0) {
            @Override
            public boolean isCellEditable(final int row, final int column) {
                return false;
            }
        };

        titleLabel.setFont(titleLabel.getFont().deriveFont(Font.BOLD, 14f));
        JPanel header = new JPanel(new BorderLayout(4, 4));
        header.setBorder(BorderFactory.createEmptyBorder(8, 10, 6, 10));
        header.add(titleLabel, BorderLayout.NORTH);
        header.add(pathLabel, BorderLayout.SOUTH);

        JTable table = new JTable(model);
        table.setRowHeight(22);

        setLayout(new BorderLayout(6, 6));
        add(header, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        setSize(460, 320);
        setLocationRelativeTo(owner);

        refreshTimer = new Timer(250, e -> refreshSelected());
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowOpened(final java.awt.event.WindowEvent e) {
                refreshTimer.start();
                refreshSelected();
            }

            @Override
            public void windowClosing(final java.awt.event.WindowEvent e) {
                refreshTimer.stop();
            }
        });
    }

    public static ElementHelp inspectElement(final Element element) {
        String title = element.getNameLocalized();
        if (title == null || title.isBlank()) {
            title = element.getInternName();
        }
        String path = element.mainPath == null ? "" : element.mainPath;
        int count = element.getPinCount();
        List<PinInfo> pins = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            JPin pin = element.getPin(i);
            if (pin == null) {
                continue;
            }
            String dir = directionLabel(pin.pinIO);
            String typeLabel = DataTypeLegend.getName(pin.dataType)
                    + " (" + VSDataType.getDataTypeShortCut(pin.dataType) + ")";
            String desc = pin.getDescription() == null ? "" : pin.getDescription();
            pins.add(new PinInfo(i, dir, typeLabel, desc));
        }
        return new ElementHelp(title, path, pins);
    }

    private static String directionLabel(final byte pinIo) {
        if (pinIo == ExternalIF.PIN_INPUT) {
            return "IN";
        }
        if (pinIo == ExternalIF.PIN_OUTPUT) {
            return "OUT";
        }
        if (pinIo == ExternalIF.PIN_INPUT_OUTPUT) {
            return "IN/OUT";
        }
        return "-";
    }

    private void refreshSelected() {
        Basis basis = basisSupplier.get();
        if (basis == null) {
            return;
        }
        Element selected = findSelected(basis.getCircuitBasis());
        if (selected == null) {
            selected = findSelected(basis.getFrontBasis());
        }
        if (selected == null) {
            if (lastElementId != -1) {
                lastElementId = -1;
                titleLabel.setText("Select an element to inspect its pins");
                pathLabel.setText(" ");
                model.setRowCount(0);
            }
            return;
        }
        if (selected.getID() == lastElementId) {
            return;
        }
        lastElementId = selected.getID();
        ElementHelp help = inspectElement(selected);
        titleLabel.setText(help.title());
        pathLabel.setText(help.path());
        model.setRowCount(0);
        for (PinInfo pin : help.pins()) {
            model.addRow(new Object[] {pin.index(), pin.direction(), pin.dataType(), pin.description()});
        }
    }

    private static Element findSelected(final VMObject vm) {
        if (vm == null) {
            return null;
        }
        return vm.getSelectedElement();
    }
}
