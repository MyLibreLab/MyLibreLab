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
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.WindowConstants;

import com.github.mylibrelab.project.ProjectTemplates;

/**
 * Interactive wizard for creating a new MyLibreLab project from production architecture templates
 * (State Machine, DAQ Logger, SCPI Test Bench, PID Control Loop).
 */
public final class ProjectTemplateDialog extends JDialog {

    private final JList<ProjectTemplates.TemplateKind> templateList;
    private final JTextArea descriptionArea;
    private final JTextField nameField;
    private final JTextField directoryField;
    private final transient Consumer<Path> onOpenMainVm;

    public ProjectTemplateDialog(final Frame owner, final Consumer<Path> onOpenMainVm) {
        super(owner, "New Project from Template", false);
        this.onOpenMainVm = onOpenMainVm;
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        setSize(680, 420);
        setLocationRelativeTo(owner);

        templateList = new JList<>(ProjectTemplates.TemplateKind.values());
        templateList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        templateList.setSelectedIndex(0);
        templateList.setCellRenderer((list, value, index, isSelected, cellHasFocus) -> {
            JLabel lbl = (JLabel) new DefaultListCellRenderer()
                    .getListCellRendererComponent(list, value.displayName(), index, isSelected, cellHasFocus);
            lbl.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
            return lbl;
        });

        descriptionArea = new JTextArea(4, 30);
        descriptionArea.setEditable(false);
        descriptionArea.setLineWrap(true);
        descriptionArea.setWrapStyleWord(true);
        descriptionArea.setBorder(BorderFactory.createTitledBorder("Architecture Summary"));

        nameField = new JTextField("MyEngineeringProject", 24);
        Path defaultBase = Path.of(System.getProperty("user.home"), "MyLibreLab", "Projects");
        directoryField = new JTextField(defaultBase.toString(), 28);

        templateList.addListSelectionListener(e -> updateDescription());
        updateDescription();

        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 4, 4, 4);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.gridx = 0;
        gbc.gridy = 0;
        form.add(new JLabel("Project Name:"), gbc);
        gbc.gridx = 1;
        gbc.weightx = 1.0;
        form.add(nameField, gbc);

        gbc.gridx = 0;
        gbc.gridy = 1;
        gbc.weightx = 0.0;
        form.add(new JLabel("Parent Folder:"), gbc);
        gbc.gridx = 1;
        gbc.weightx = 1.0;
        form.add(directoryField, gbc);
        JButton browseBtn = new JButton("Browse...");
        browseBtn.addActionListener(e -> chooseDirectory());
        gbc.gridx = 2;
        gbc.weightx = 0.0;
        form.add(browseBtn, gbc);

        JPanel right = new JPanel(new BorderLayout(8, 8));
        right.add(descriptionArea, BorderLayout.CENTER);
        right.add(form, BorderLayout.SOUTH);

        JPanel center = new JPanel(new BorderLayout(10, 10));
        center.setBorder(BorderFactory.createEmptyBorder(10, 10, 4, 10));
        JScrollPane listScroll = new JScrollPane(templateList);
        listScroll.setBorder(BorderFactory.createTitledBorder("Templates"));
        center.add(listScroll, BorderLayout.WEST);
        center.add(right, BorderLayout.CENTER);

        JButton createBtn = new JButton("Create Project");
        createBtn.addActionListener(e -> createProject());
        JButton cancelBtn = new JButton("Cancel");
        cancelBtn.addActionListener(e -> dispose());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(cancelBtn);
        buttons.add(createBtn);

        getContentPane().setLayout(new BorderLayout());
        getContentPane().add(center, BorderLayout.CENTER);
        getContentPane().add(buttons, BorderLayout.SOUTH);
    }

    private void updateDescription() {
        ProjectTemplates.TemplateKind kind = templateList.getSelectedValue();
        if (kind != null) {
            descriptionArea.setText(kind.displayName() + "\n\n" + kind.description()
                    + "\n\nGenerates Main.vlogic, Git-diffable Main.vlogic.json, project.myopenlab, and README.md.");
        }
    }

    private void chooseDirectory() {
        JFileChooser fc = new JFileChooser(directoryField.getText());
        fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            directoryField.setText(fc.getSelectedFile().getAbsolutePath());
        }
    }

    public ProjectTemplates.ScaffoldResult createSelectedProject() throws IOException {
        ProjectTemplates.TemplateKind kind = templateList.getSelectedValue();
        if (kind == null) {
            kind = ProjectTemplates.TemplateKind.STATE_MACHINE;
        }
        String name = nameField.getText().trim();
        if (name.isEmpty()) {
            name = "MyLibreLabProject";
        }
        Path target = Path.of(directoryField.getText().trim()).resolve(name);
        return ProjectTemplates.createProject(target, name, kind);
    }

    private void createProject() {
        try {
            ProjectTemplates.ScaffoldResult res = createSelectedProject();
            if (onOpenMainVm != null) {
                onOpenMainVm.accept(res.mainVm());
            }
            JOptionPane.showMessageDialog(this,
                    "Created project at:\n" + res.projectDir(),
                    "Project Created",
                    JOptionPane.INFORMATION_MESSAGE);
            dispose();
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this,
                    "Failed to create project: " + ex.getMessage(),
                    "Error",
                    JOptionPane.ERROR_MESSAGE);
        }
    }
}
