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
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.Timer;
import javax.swing.WindowConstants;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

import com.github.mylibrelab.debug.DebugSession;
import com.github.mylibrelab.debug.ProbeReading;

import VisualLogic.Basis;

/**
 * Real-time floating Wire Probe Watch & Breakpoint Inspector displaying live wire values, types,
 * min/max statistics, ASCII sparklines, and red error-wire highlighting at 10 Hz.
 */
public final class LiveProbeWatchDialog extends JDialog {

    private static final String SPARK_BARS = " .:-=+*#%@";

    private final transient Supplier<Basis> basisSupplier;
    private final DefaultTableModel model;
    private final JLabel statusLabel;
    private final Timer refreshTimer;

    public LiveProbeWatchDialog(final Frame owner, final Supplier<Basis> basisSupplier) {
        super(owner, "Live Wire Probe Watch", false);
        this.basisSupplier = basisSupplier;
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        setSize(820, 380);
        setLocationRelativeTo(owner);

        statusLabel = new JLabel("Probes: 0 | Breakpoints: 0");
        JButton clearBtn = new JButton("Clear All Probes & Breakpoints");
        clearBtn.addActionListener(e -> {
            Basis b = basisSupplier.get();
            if (b != null) {
                b.getDebugSession().clearAll();
                refresh();
            }
        });
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.add(clearBtn);
        top.add(statusLabel);

        model = new DefaultTableModel(
                new Object[] {"Wire", "Type", "Value", "Updates", "Min / Max", "Sparkline"}, 0) {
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
                    String type = String.valueOf(tbl.getValueAt(row, 1));
                    String text = String.valueOf(tbl.getValueAt(row, 2));
                    if (type.toLowerCase(Locale.ROOT).contains("error")
                            && text.toLowerCase(Locale.ROOT).contains("error")) {
                        c.setBackground(new Color(253, 228, 230));
                        c.setForeground(new Color(155, 20, 30));
                    } else {
                        c.setBackground(tbl.getBackground());
                        c.setForeground(tbl.getForeground());
                    }
                }
                return c;
            }
        });

        getContentPane().setLayout(new BorderLayout());
        getContentPane().add(top, BorderLayout.NORTH);
        getContentPane().add(new JScrollPane(table), BorderLayout.CENTER);

        refreshTimer = new Timer(100, e -> refresh());
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowOpened(final WindowEvent e) {
                refresh();
                refreshTimer.start();
            }

            @Override
            public void windowClosing(final WindowEvent e) {
                refreshTimer.stop();
            }

            @Override
            public void windowClosed(final WindowEvent e) {
                refreshTimer.stop();
            }
        });
    }

    public static String renderSparkline(final List<Double> values, final double min, final double max) {
        if (values == null || values.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder(values.size());
        double span = max - min;
        int levels = SPARK_BARS.length() - 1;
        for (Double d : values) {
            if (d == null || !Double.isFinite(d)) {
                sb.append(' ');
            } else if (span <= 1e-12) {
                sb.append(SPARK_BARS.charAt(levels / 2));
            } else {
                int idx = (int) Math.round((d - min) / span * levels);
                idx = Math.max(0, Math.min(levels, idx));
                sb.append(SPARK_BARS.charAt(idx));
            }
        }
        return sb.toString();
    }

    public void refresh() {
        Basis basis = basisSupplier.get();
        if (basis == null) {
            model.setRowCount(0);
            statusLabel.setText("No active VM");
            return;
        }
        DebugSession session = basis.getDebugSession();
        List<ProbeReading> probes = session.getAllProbeReadings();
        int bpCount = session.getElementBreakpoints().size() + session.getWireBreakpoints().size();
        statusLabel.setText(String.format(Locale.ROOT, "Probes: %d | Breakpoints: %d", probes.size(), bpCount));
        model.setRowCount(0);
        for (ProbeReading pr : probes) {
            String minMax = pr.history().recentNumbers().isEmpty() ? "-"
                    : String.format(Locale.ROOT, "%.4g / %.4g", pr.getMinValue(), pr.getMaxValue());
            String spark = renderSparkline(pr.history().recentNumbers(), pr.getMinValue(), pr.getMaxValue());
            model.addRow(new Object[] {
                    pr.wireKey().toString(),
                    pr.typeName(),
                    pr.formattedValue(),
                    pr.updateCount(),
                    minMax,
                    spark
            });
        }
    }
}
