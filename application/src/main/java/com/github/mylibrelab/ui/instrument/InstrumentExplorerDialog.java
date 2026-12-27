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

package com.github.mylibrelab.ui.instrument;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Frame;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingWorker;

import com.github.mylibrelab.instrument.AudioDaq;
import com.github.mylibrelab.instrument.ModbusTcpClient;
import com.github.mylibrelab.instrument.RestClient;
import com.github.mylibrelab.instrument.ScpiClient;
import com.github.mylibrelab.ui.plot.ScientificPlotPanel;

import jssc.SerialPortList;

/**
 * Built-in open-source Instrument Explorer (equivalent to NI MAX): discovers local serial ports,
 * provides an interactive SCPI TCP/IP & Serial console, Modbus TCP register inspector, REST API
 * tester, and live Audio DAQ dual-cursor waveform scope.
 */
public final class InstrumentExplorerDialog extends JDialog {

    private static final String ERROR_PREFIX = "[ERROR] ";
    private final JTextArea consoleArea = new JTextArea();

    public InstrumentExplorerDialog(final Frame owner) {
        super(owner, "Instrument Explorer", false);
        consoleArea.setEditable(false);
        consoleArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("SCPI & Serial", buildScpiTab());
        tabs.addTab("Modbus TCP", buildModbusTab());
        tabs.addTab("HTTP / REST", buildRestTab());
        tabs.addTab("Waveform Scope (Audio DAQ)", buildScopeTab());

        setLayout(new BorderLayout(6, 6));
        add(tabs, BorderLayout.NORTH);
        add(new JScrollPane(consoleArea), BorderLayout.CENTER);
        setSize(820, 560);
        setLocationRelativeTo(owner);
    }

    public static List<String> discoverSerialPorts() {
        try {
            String[] ports = SerialPortList.getPortNames();
            return ports == null ? List.of() : Arrays.asList(ports);
        } catch (UnsatisfiedLinkError | RuntimeException ex) {
            return List.of();
        }
    }

    private JPanel buildScpiTab() {
        JTextField resourceField = new JTextField("tcpip://127.0.0.1:5025", 22);
        JTextField cmdField = new JTextField("*IDN?", 18);
        JButton scanBtn = new JButton("Scan Serial Ports");
        JButton queryBtn = new JButton("Query");

        scanBtn.addActionListener(e -> {
            List<String> ports = discoverSerialPorts();
            appendLog("Serial ports detected (" + ports.size() + "): " + ports);
        });
        queryBtn.addActionListener(e -> runAsync(() -> {
            String res = resourceField.getText().trim();
            String cmd = cmdField.getText().trim();
            long t0 = System.nanoTime();
            try (ScpiClient client = ScpiClient.open(res, 2000)) {
                String reply = client.query(cmd);
                double ms = (System.nanoTime() - t0) / 1_000_000.0;
                return String.format(Locale.ROOT, "[SCPI %.1f ms] %s >> %s%n  << %s", ms, res, cmd, reply);
            }
        }));

        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        panel.add(new JLabel("Resource:"));
        panel.add(resourceField);
        panel.add(new JLabel("Command:"));
        panel.add(cmdField);
        panel.add(queryBtn);
        panel.add(scanBtn);
        return panel;
    }

    private JPanel buildModbusTab() {
        JTextField hostField = new JTextField("127.0.0.1", 12);
        JTextField portField = new JTextField("502", 5);
        JTextField addrField = new JTextField("0", 5);
        JTextField countField = new JTextField("4", 4);
        JButton readBtn = new JButton("Read Holding Regs (FC03)");

        readBtn.addActionListener(e -> runAsync(() -> {
            String host = hostField.getText().trim();
            int port = Integer.parseInt(portField.getText().trim());
            int addr = Integer.parseInt(addrField.getText().trim());
            int count = Integer.parseInt(countField.getText().trim());
            try (ModbusTcpClient client = new ModbusTcpClient(host, port, 2000)) {
                int[] regs = client.readHoldingRegisters(1, addr, count);
                return "[Modbus TCP] " + host + ":" + port + " @" + addr + " -> " + Arrays.toString(regs);
            }
        }));

        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        panel.add(new JLabel("Host:"));
        panel.add(hostField);
        panel.add(new JLabel("Port:"));
        panel.add(portField);
        panel.add(new JLabel("Addr:"));
        panel.add(addrField);
        panel.add(new JLabel("Count:"));
        panel.add(countField);
        panel.add(readBtn);
        return panel;
    }

    private JPanel buildRestTab() {
        JTextField urlField = new JTextField("http://127.0.0.1:8080/health", 36);
        JButton getBtn = new JButton("HTTP GET");
        getBtn.addActionListener(e -> runAsync(() -> {
            String url = urlField.getText().trim();
            RestClient.Response resp = new RestClient().get(url, Map.of(), 5000);
            return "[REST " + resp.statusCode() + "] " + url + "\n" + resp.body();
        }));

        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        panel.add(new JLabel("URL:"));
        panel.add(urlField);
        panel.add(getBtn);
        return panel;
    }

    private JPanel buildScopeTab() {
        ScientificPlotPanel plot = new ScientificPlotPanel();
        plot.setPreferredSize(new java.awt.Dimension(760, 220));
        plot.addWaveform("1 kHz Test Sine",
                AudioDaq.synthesize(AudioDaq.WaveShape.SINE, 1000.0, 1.0, AudioDaq.DEFAULT_SAMPLE_RATE, 512));

        JButton chirpBtn = new JButton("Synthesize Chirp");
        chirpBtn.addActionListener(e -> {
            plot.clearTraces();
            plot.addWaveform("Chirp 400-1600 Hz",
                    AudioDaq.synthesize(AudioDaq.WaveShape.CHIRP, 400.0, 1.0, AudioDaq.DEFAULT_SAMPLE_RATE, 1024));
            appendLog("[Audio DAQ] Synthesized 1024-sample sweep waveform");
        });

        JPanel panel = new JPanel(new BorderLayout(4, 4));
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT));
        controls.add(chirpBtn);
        panel.add(controls, BorderLayout.NORTH);
        panel.add(plot, BorderLayout.CENTER);
        return panel;
    }

    private void runAsync(final IoSupplier task) {
        new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() {
                try {
                    return task.get();
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    return ERROR_PREFIX + "Interrupted: " + ex.getMessage();
                } catch (IOException | RuntimeException ex) {
                    return ERROR_PREFIX + ex.getClass().getSimpleName() + ": " + ex.getMessage();
                }
            }

            @Override
            protected void done() {
                try {
                    appendLog(get());
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    appendLog(ERROR_PREFIX + ex.getMessage());
                } catch (Exception ex) {
                    appendLog(ERROR_PREFIX + ex.getMessage());
                }
            }
        }.execute();
    }

    private void appendLog(final String line) {
        consoleArea.append(line + "\n");
        consoleArea.setCaretPosition(consoleArea.getDocument().getLength());
    }

    @FunctionalInterface
    private interface IoSupplier {
        String get() throws IOException, InterruptedException;
    }
}
