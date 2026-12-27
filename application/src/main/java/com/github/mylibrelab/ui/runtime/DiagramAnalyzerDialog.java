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
import java.awt.FlowLayout;
import java.awt.Frame;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;

import com.github.mylibrelab.analysis.DiagramAnalyzer;
import com.github.mylibrelab.model.DiagramDocument;
import com.github.mylibrelab.model.VLogicBinaryCodec;

import SimpleFileSystem.FileSystemOutput;
import VisualLogic.Basis;
import VisualLogic.Element;
import VisualLogic.VMObject;

/**
 * Interactive Diagram / VI Analyzer dialog that inspects the active VM without mutating it,
 * reporting errors, undelayed feedback cycles, disconnected nodes, and legacy elements.
 */
public final class DiagramAnalyzerDialog extends JDialog {

    private static final String DIALOG_TITLE = "Diagram Analyzer";
    private static final String[] COLUMNS = {"Severity", "Rule", "Panel", "ID", "Element", "Message"};

    private DiagramAnalyzerDialog(final Frame owner, final Basis basis,
            final DiagramAnalyzer.AnalysisReport report) {
        super(owner, DIALOG_TITLE, false);

        DefaultTableModel model = new DefaultTableModel(COLUMNS, 0) {
            @Override
            public boolean isCellEditable(final int row, final int column) {
                return false;
            }
        };
        for (DiagramAnalyzer.AnalysisFinding f : report.findings()) {
            model.addRow(new Object[] {
                    f.severity().name(), f.ruleId(), f.panel(), f.elementId(), f.elementName(), f.message()
            });
        }

        JTable table = new JTable(model);
        table.setAutoCreateRowSorter(true);
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                int viewRow = table.getSelectedRow();
                if (viewRow >= 0) {
                    int modelRow = table.convertRowIndexToModel(viewRow);
                    selectElement(basis,
                            String.valueOf(model.getValueAt(modelRow, 2)),
                            (Integer) model.getValueAt(modelRow, 3));
                }
            }
        });

        String summary = String.format("%d elements, %d wires, %d cycle(s) | %d error(s), %d warning(s), %d info",
                report.totalNodes(), report.totalWires(), report.cycleCount(),
                report.errorCount(), report.warningCount(), report.infoCount());
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.add(new JLabel(summary));

        JButton closeBtn = new JButton("Close");
        closeBtn.addActionListener(e -> dispose());
        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        bottom.add(closeBtn);

        setLayout(new BorderLayout(8, 8));
        add(top, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);
        setSize(820, 420);
        setLocationRelativeTo(owner);
    }

    public static void showForBasis(final Frame owner, final Basis basis) {
        if (basis == null) {
            JOptionPane.showMessageDialog(owner, "No active VM to analyze.",
                    DIALOG_TITLE, JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        try {
            Path dir = Path.of(System.getProperty("user.home"), "VisualLogic");
            Files.createDirectories(dir);
            Path tmp = Files.createTempFile(dir, "mll-analyze-", ".vlogic");
            try {
                try (FileSystemOutput fso = new FileSystemOutput(tmp.toString())) {
                    basis.saveToStream(fso, false);
                }
                DiagramDocument doc = VLogicBinaryCodec.read(tmp);
                DiagramAnalyzer.AnalysisReport report = DiagramAnalyzer.analyze(doc);
                new DiagramAnalyzerDialog(owner, basis, report).setVisible(true);
            } finally {
                Files.deleteIfExists(tmp);
            }
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(owner, "Diagram analysis failed: " + ex.getMessage(),
                    DIALOG_TITLE, JOptionPane.ERROR_MESSAGE);
        }
    }

    private static void selectElement(final Basis basis, final String panelName, final int elementId) {
        if (basis == null || elementId < 0) {
            return;
        }
        VMObject target = "Front".equalsIgnoreCase(panelName) ? basis.getFrontBasis() : basis.getCircuitBasis();
        if (target == null) {
            return;
        }
        Element el = target.getElementWithID(elementId);
        if (el != null) {
            target.disableAllElements();
            el.setSelected(true);
            target.repaint();
        }
    }
}
