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
import java.awt.Desktop;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.net.URI;
import java.util.function.Supplier;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.WindowConstants;

import com.github.mylibrelab.web.WebFrontPanelServer;

import VisualLogic.Basis;

/**
 * Interactive dialog for starting/stopping MyLibreLab's built-in Live Web Front-Panel Server.
 */
public final class WebFrontPanelDialog extends JDialog {

    private final transient Supplier<Basis> basisSupplier;
    private final JSpinner portSpinner;
    private final JTextField urlField;
    private final JLabel statusLabel;
    private final JButton toggleBtn;
    private final JButton openBtn;
    private transient WebFrontPanelServer activeServer;

    public WebFrontPanelDialog(final Frame owner, final Supplier<Basis> basisSupplier) {
        super(owner, "Live Web Front-Panel Server", false);
        this.basisSupplier = basisSupplier;
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        setSize(560, 210);
        setLocationRelativeTo(owner);

        portSpinner = new JSpinner(new SpinnerNumberModel(8088, 0, 65535, 1));
        urlField = new JTextField("http://127.0.0.1:8088/", 28);
        urlField.setEditable(false);
        statusLabel = new JLabel("Server stopped. Zero-license browser dashboard & REST telemetry API.");
        toggleBtn = new JButton("Start Web Server");
        openBtn = new JButton("Open in Browser");
        openBtn.setEnabled(false);

        toggleBtn.addActionListener(e -> toggleServer());
        openBtn.addActionListener(e -> openBrowser());

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.setBorder(BorderFactory.createEmptyBorder(10, 10, 4, 10));
        top.add(new JLabel("Loopback Port (0=auto):"));
        top.add(portSpinner);
        top.add(toggleBtn);
        top.add(openBtn);

        JPanel center = new JPanel(new BorderLayout(6, 6));
        center.setBorder(BorderFactory.createEmptyBorder(4, 12, 10, 12));
        center.add(urlField, BorderLayout.NORTH);
        center.add(statusLabel, BorderLayout.CENTER);

        getContentPane().setLayout(new BorderLayout());
        getContentPane().add(top, BorderLayout.NORTH);
        getContentPane().add(center, BorderLayout.CENTER);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(final WindowEvent e) {
                stopServer();
            }

            @Override
            public void windowClosed(final WindowEvent e) {
                stopServer();
            }
        });
    }

    private void toggleServer() {
        if (activeServer != null) {
            stopServer();
            return;
        }
        try {
            int port = ((Number) portSpinner.getValue()).intValue();
            activeServer = new WebFrontPanelServer(port, basisSupplier, null);
            activeServer.start();
            urlField.setText(activeServer.getUrl());
            statusLabel.setText(WebFrontPanelServer.describeStatus(activeServer));
            toggleBtn.setText("Stop Web Server");
            openBtn.setEnabled(true);
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, "Failed to start web server: " + ex.getMessage(),
                    "Web Front-Panel Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void stopServer() {
        if (activeServer != null) {
            activeServer.close();
            activeServer = null;
        }
        toggleBtn.setText("Start Web Server");
        openBtn.setEnabled(false);
        statusLabel.setText("Server stopped.");
    }

    private void openBrowser() {
        if (activeServer == null) {
            return;
        }
        try {
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().browse(URI.create(activeServer.getUrl()));
            }
        } catch (IOException ex) {
            statusLabel.setText("Open manually: " + activeServer.getUrl());
        }
    }
}
