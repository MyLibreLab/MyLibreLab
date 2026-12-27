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
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.IOException;
import java.nio.file.Path;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.WindowConstants;

import com.github.mylibrelab.distribution.StandalonePackager;

/**
 * One-click GUI wizard wrapping {@link StandalonePackager} to compile any MyLibreLab project into a
 * self-contained cross-platform standalone distribution (with optional portable runtime and ZIP).
 */
public final class StandaloneBuilderDialog extends JDialog {

    private final JTextField projectDirField;
    private final JTextField mainVmField;
    private final JTextField outputDirField;
    private final JCheckBox bundleRuntimeBox;
    private final JCheckBox createZipBox;
    private final JTextArea logArea;
    private final String elementPath;

    public StandaloneBuilderDialog(final Frame owner, final String initialProjectDir, final String elementPath) {
        super(owner, "Build Standalone Executable", false);
        this.elementPath = elementPath;
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        setSize(680, 400);
        setLocationRelativeTo(owner);

        projectDirField = new JTextField(initialProjectDir == null ? "" : initialProjectDir, 30);
        mainVmField = new JTextField("Main.vlogic", 20);
        Path defaultOut = Path.of(System.getProperty("user.home"), "MyLibreLab", "Distributions", "MyApp");
        outputDirField = new JTextField(defaultOut.toString(), 30);
        bundleRuntimeBox = new JCheckBox("Bundle portable MyLibreLab runtime (zero-install)", true);
        createZipBox = new JCheckBox("Also package distribution as .zip archive", true);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(BorderFactory.createEmptyBorder(12, 12, 8, 12));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 4, 4, 4);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        addDirRow(form, gbc, 0, "Project Folder:", projectDirField);
        gbc.gridx = 0;
        gbc.gridy = 1;
        gbc.weightx = 0.0;
        form.add(new JLabel("Startup VM:"), gbc);
        gbc.gridx = 1;
        gbc.weightx = 1.0;
        form.add(mainVmField, gbc);
        addDirRow(form, gbc, 2, "Output Folder:", outputDirField);

        gbc.gridx = 0;
        gbc.gridy = 3;
        gbc.gridwidth = 3;
        form.add(bundleRuntimeBox, gbc);
        gbc.gridy = 4;
        form.add(createZipBox, gbc);

        logArea = new JTextArea(6, 40);
        logArea.setEditable(false);
        logArea.setText("Ready. Generates start.bat, start.sh, and Front-Panel-only executable marker.");

        JButton buildBtn = new JButton("Build Standalone");
        buildBtn.addActionListener(e -> runBuild());
        JButton closeBtn = new JButton("Close");
        closeBtn.addActionListener(e -> dispose());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(closeBtn);
        buttons.add(buildBtn);

        getContentPane().setLayout(new BorderLayout(6, 6));
        getContentPane().add(form, BorderLayout.NORTH);
        getContentPane().add(new JScrollPane(logArea), BorderLayout.CENTER);
        getContentPane().add(buttons, BorderLayout.SOUTH);
    }

    private void addDirRow(final JPanel form, final GridBagConstraints gbc, final int row,
            final String label, final JTextField field) {
        gbc.gridwidth = 1;
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 0.0;
        form.add(new JLabel(label), gbc);
        gbc.gridx = 1;
        gbc.weightx = 1.0;
        form.add(field, gbc);
        JButton btn = new JButton("Browse...");
        btn.addActionListener(e -> {
            JFileChooser fc = new JFileChooser(field.getText());
            fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
            if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
                field.setText(fc.getSelectedFile().getAbsolutePath());
            }
        });
        gbc.gridx = 2;
        gbc.weightx = 0.0;
        form.add(btn, gbc);
    }

    private void runBuild() {
        try {
            Path projectDir = Path.of(projectDirField.getText().trim());
            Path outputDir = Path.of(outputDirField.getText().trim());
            String mainVm = mainVmField.getText().trim();
            Path home = StandalonePackager.detectMyLibreLabHome(elementPath);
            StandalonePackager.PackageResult res = StandalonePackager.build(
                    projectDir, outputDir, mainVm, home, bundleRuntimeBox.isSelected());
            StringBuilder sb = new StringBuilder();
            sb.append("Standalone build succeeded!\n");
            sb.append("Output: ").append(res.outputDir()).append('\n');
            sb.append("Copied files: ").append(res.copiedFiles()).append('\n');
            sb.append("Windows launcher: ").append(res.windowsLauncher()).append('\n');
            sb.append("Unix launcher: ").append(res.unixLauncher()).append('\n');
            sb.append("Bundled runtime: ").append(res.bundledRuntime()).append('\n');
            if (createZipBox.isSelected()) {
                Path zip = outputDir.resolveSibling(outputDir.getFileName() + ".zip");
                StandalonePackager.packToZip(outputDir, zip);
                sb.append("ZIP archive: ").append(zip).append('\n');
            }
            logArea.setText(sb.toString());
        } catch (IOException ex) {
            logArea.setText("Build failed: " + ex.getMessage());
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Standalone Build Error", JOptionPane.ERROR_MESSAGE);
        }
    }
}
