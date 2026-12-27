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

package com.github.mylibrelab.ui.runtime;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.IOException;
import java.nio.file.Path;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.WindowConstants;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

import com.github.mylibrelab.analysis.DiagramDiffEngine;

/**
 * Interactive visual block-diagram diff viewer comparing any two {@code .vlogic} or
 * {@code .vlogic.json} diagrams with color-coded added/removed/modified rows.
 */
public final class DiagramDiffDialog extends JDialog {

    private final JTextField baseField;
    private final JTextField targetField;
    private final JLabel summaryLabel;
    private final DefaultTableModel model;

    public DiagramDiffDialog(final Frame owner, final String initialBasePath) {
        super(owner, "Visual Block-Diagram Diff", false);
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        setSize(840, 480);
        setLocationRelativeTo(owner);

        baseField = new JTextField(initialBasePath == null ? "" : initialBasePath, 34);
        targetField = new JTextField("", 34);
        summaryLabel = new JLabel("Select Base and Target .vlogic / .vlogic.json files, then click Compare.");

        JPanel top = new JPanel(new GridBagLayout());
        top.setBorder(BorderFactory.createEmptyBorder(10, 10, 6, 10));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(3, 4, 3, 4);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        addFileRow(top, gbc, 0, "Base Diagram:", baseField);
        addFileRow(top, gbc, 1, "Target Diagram:", targetField);

        JButton compareBtn = new JButton("Compare Diagrams");
        compareBtn.addActionListener(e -> runCompare());
        gbc.gridx = 0;
        gbc.gridy = 2;
        gbc.gridwidth = 2;
        gbc.weightx = 1.0;
        top.add(summaryLabel, gbc);
        gbc.gridx = 2;
        gbc.gridwidth = 1;
        gbc.weightx = 0.0;
        top.add(compareBtn, gbc);

        model = new DefaultTableModel(new Object[] {"Change", "Panel", "Entity", "ID", "Details"}, 0) {
            @Override
            public boolean isCellEditable(final int row, final int column) {
                return false;
            }
        };
        JTable table = new JTable(model);
        table.setFillsViewportHeight(true);
        table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(final JTable tbl, final Object val,
                    final boolean isSel, final boolean hasFocus, final int row, final int col) {
                Component c = super.getTableCellRendererComponent(tbl, val, isSel, hasFocus, row, col);
                if (!isSel) {
                    String kind = String.valueOf(tbl.getValueAt(row, 0));
                    if ("ADDED".equals(kind)) {
                        c.setBackground(new Color(225, 248, 232));
                        c.setForeground(new Color(12, 95, 45));
                    } else if ("REMOVED".equals(kind)) {
                        c.setBackground(new Color(253, 231, 233));
                        c.setForeground(new Color(145, 25, 35));
                    } else if ("MODIFIED".equals(kind)) {
                        c.setBackground(new Color(255, 245, 220));
                        c.setForeground(new Color(130, 80, 10));
                    } else {
                        c.setBackground(tbl.getBackground());
                        c.setForeground(tbl.getForeground());
                    }
                }
                return c;
            }
        });

        JButton closeBtn = new JButton("Close");
        closeBtn.addActionListener(e -> dispose());
        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        bottom.add(closeBtn);

        getContentPane().setLayout(new BorderLayout(6, 6));
        getContentPane().add(top, BorderLayout.NORTH);
        getContentPane().add(new JScrollPane(table), BorderLayout.CENTER);
        getContentPane().add(bottom, BorderLayout.SOUTH);
    }

    private void addFileRow(final JPanel panel, final GridBagConstraints gbc, final int row,
            final String label, final JTextField field) {
        gbc.gridwidth = 1;
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 0.0;
        panel.add(new JLabel(label), gbc);
        gbc.gridx = 1;
        gbc.weightx = 1.0;
        panel.add(field, gbc);
        JButton btn = new JButton("Browse...");
        btn.addActionListener(e -> {
            JFileChooser fc = new JFileChooser(field.getText());
            if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
                field.setText(fc.getSelectedFile().getAbsolutePath());
            }
        });
        gbc.gridx = 2;
        gbc.weightx = 0.0;
        panel.add(btn, gbc);
    }

    public void displayReport(final DiagramDiffEngine.DiffReport report) {
        model.setRowCount(0);
        for (DiagramDiffEngine.Change ch : report.changes()) {
            model.addRow(new Object[] {ch.kind().name(), ch.panel(), ch.entityType(), ch.id(), ch.summary()});
        }
        summaryLabel.setText(String.format("Diff: +%d added, -%d removed, ~%d modified (%s)",
                report.count(DiagramDiffEngine.Kind.ADDED),
                report.count(DiagramDiffEngine.Kind.REMOVED),
                report.count(DiagramDiffEngine.Kind.MODIFIED),
                report.isIdentical() ? "Identical" : report.changes().size() + " changes"));
    }

    private void runCompare() {
        try {
            Path base = Path.of(baseField.getText().trim());
            Path target = Path.of(targetField.getText().trim());
            displayReport(DiagramDiffEngine.diff(base, target));
        } catch (IOException | RuntimeException ex) {
            JOptionPane.showMessageDialog(this, "Diff failed: " + ex.getMessage(),
                    "Diagram Diff Error", JOptionPane.ERROR_MESSAGE);
        }
    }
}
