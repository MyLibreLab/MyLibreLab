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
import java.nio.file.Path;
import java.util.Locale;
import java.util.function.Supplier;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JToggleButton;
import javax.swing.Timer;
import javax.swing.table.DefaultTableModel;

import com.github.mylibrelab.runtime.ExecutionProfiler;

import VisualLogic.Basis;

/**
 * Live Performance Profiler dialog showing per-element execution latency, call counts, CPU share,
 * wire throughput, and CSV export.
 */
public final class ProfilerDialog extends JDialog {

    private static final String LABEL_ENABLE = "Enable Profiling";
    private static final String LABEL_ACTIVE = "Profiling Active";
    private static final String[] COLUMNS =
            {"ID", "Element", "Calls", "Total (ms)", "Avg (us)", "Min (us)", "Max (us)", "Share (%)"};

    private final transient Supplier<Basis> basisSupplier;
    private final DefaultTableModel model;
    private final JLabel summaryLabel;
    private final JToggleButton toggleBtn;
    private final Timer refreshTimer;

    public ProfilerDialog(final Frame owner, final Supplier<Basis> basisSupplier) {
        super(owner, "Performance Profiler", false);
        this.basisSupplier = basisSupplier;
        this.model = new DefaultTableModel(COLUMNS, 0) {
            @Override
            public boolean isCellEditable(final int row, final int column) {
                return false;
            }
        };

        JTable table = new JTable(model);
        table.setAutoCreateRowSorter(true);

        summaryLabel = new JLabel("Profiler idle");
        toggleBtn = new JToggleButton(LABEL_ENABLE);
        toggleBtn.addActionListener(e -> {
            ExecutionProfiler profiler = activeProfiler();
            if (profiler != null) {
                profiler.setEnabled(toggleBtn.isSelected());
                toggleBtn.setText(toggleBtn.isSelected() ? LABEL_ACTIVE : LABEL_ENABLE);
                refreshTable();
            }
        });

        JButton resetBtn = new JButton("Reset");
        resetBtn.addActionListener(e -> {
            ExecutionProfiler profiler = activeProfiler();
            if (profiler != null) {
                profiler.reset();
                refreshTable();
            }
        });

        JButton exportBtn = new JButton("Export CSV...");
        exportBtn.addActionListener(e -> exportCsv());

        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT));
        toolbar.add(toggleBtn);
        toolbar.add(resetBtn);
        toolbar.add(exportBtn);
        toolbar.add(summaryLabel);

        setLayout(new BorderLayout(8, 8));
        add(toolbar, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        setSize(760, 420);
        setLocationRelativeTo(owner);

        refreshTimer = new Timer(500, e -> refreshTable());
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowOpened(final java.awt.event.WindowEvent e) {
                refreshTimer.start();
                refreshTable();
            }

            @Override
            public void windowClosing(final java.awt.event.WindowEvent e) {
                refreshTimer.stop();
            }
        });
    }

    private ExecutionProfiler activeProfiler() {
        Basis basis = basisSupplier.get();
        return basis == null ? null : basis.getExecutionProfiler();
    }

    private void refreshTable() {
        ExecutionProfiler profiler = activeProfiler();
        if (profiler == null) {
            summaryLabel.setText("No active VM");
            model.setRowCount(0);
            return;
        }
        toggleBtn.setSelected(profiler.isEnabled());
        toggleBtn.setText(profiler.isEnabled() ? LABEL_ACTIVE : LABEL_ENABLE);

        ExecutionProfiler.ProfilerSnapshot snap = profiler.snapshot();
        summaryLabel.setText(String.format(Locale.ROOT,
                "Events: %d | Throughput: %.1f ev/s | Peak Queue: %d",
                snap.totalEvents(), snap.eventsPerSecond(), snap.peakQueueDepth()));

        model.setRowCount(0);
        for (ExecutionProfiler.ElementProfile p : snap.elements()) {
            model.addRow(new Object[] {
                    p.elementId(),
                    p.elementName(),
                    p.invocations(),
                    String.format(Locale.ROOT, "%.3f", p.totalMillis()),
                    String.format(Locale.ROOT, "%.2f", p.avgMicros()),
                    String.format(Locale.ROOT, "%.2f", p.minMicros()),
                    String.format(Locale.ROOT, "%.2f", p.maxMicros()),
                    String.format(Locale.ROOT, "%.1f", p.sharePercent())
            });
        }
    }

    private void exportCsv() {
        ExecutionProfiler profiler = activeProfiler();
        if (profiler == null) {
            return;
        }
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Export Profiler CSV");
        if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            Path path = chooser.getSelectedFile().toPath();
            try {
                profiler.exportCsv(path);
            } catch (IOException ex) {
                JOptionPane.showMessageDialog(this, "Export failed: " + ex.getMessage(),
                        "Performance Profiler", JOptionPane.ERROR_MESSAGE);
            }
        }
    }
}
