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

package com.github.mylibrelab.board;

import java.awt.BorderLayout;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.io.File;
import java.util.List;
import java.util.function.Consumer;

import javax.swing.*;

import com.github.mylibrelab.resources.Resources;

import jssc.SerialPortList;

/**
 * Shows the program created from a diagram, compiles it and writes it to a board.
 */
final class ProgramDialog extends JDialog {

    private static final long serialVersionUID = 1L;

    private final transient AvrToolchain toolchain = new AvrToolchain(System.getenv());
    private final JTextArea message = new JTextArea(5, 60);
    private final JButton simulate = new JButton(Resources.getString("board.program.simulate"));
    private final JButton flash = new JButton(Resources.getString("board.program.flash"));
    private transient File hex;

    private ProgramDialog(final Dialog owner, final String source, final File folder,
            final Consumer<File> useInSimulator) {
        super(owner, Resources.getString("board.program.title"), true);
        JTextArea code = new JTextArea(source);
        code.setEditable(false);
        code.setFont(new Font(Font.MONOSPACED, Font.PLAIN, code.getFont().getSize()));
        code.setCaretPosition(0);
        JScrollPane pane = new JScrollPane(code);
        pane.setPreferredSize(new Dimension(760, 420));
        message.setEditable(false);
        message.setLineWrap(true);

        JButton compile = new JButton(Resources.getString("board.program.compile"));
        compile.addActionListener(e -> {
            message.setText("...");
            BoardDialog.run(progress -> toolchain.compile(source, folder).getPath(), message, this::compiled, () -> {
            });
        });
        simulate.setEnabled(false);
        simulate.addActionListener(e -> {
            useInSimulator.accept(hex);
            dispose();
        });
        flash.setEnabled(false);
        flash.addActionListener(e -> flash());
        JButton close = new JButton(Resources.getString("board.program.close"));
        close.addActionListener(e -> dispose());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.TRAILING));
        for (JButton button : List.of(compile, simulate, flash, close)) {
            buttons.add(button);
        }
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(new JScrollPane(message), BorderLayout.CENTER);
        bottom.add(buttons, BorderLayout.SOUTH);
        setLayout(new BorderLayout());
        add(pane, BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        pack();
        setLocationRelativeTo(owner);
    }

    static void show(final Dialog owner, final String source, final File folder, final Consumer<File> useInSimulator) {
        new ProgramDialog(owner, source, folder, useInSimulator).setVisible(true);
    }

    private void compiled(final String file) {
        hex = new File(file);
        message.setText(Resources.getString("board.program.compiled") + " " + file);
        simulate.setEnabled(true);
        flash.setEnabled(true);
    }

    /**
     * Asks for the port and a confirmation. Nothing is selected in advance, because the program of the
     * chosen device is overwritten.
     */
    private void flash() {
        JComboBox<String> ports = new JComboBox<>(SerialPortList.getPortNames());
        ports.setEditable(true);
        ports.setSelectedItem("");
        JPanel panel = new JPanel(new BorderLayout(0, 8));
        panel.add(new JLabel(Resources.getString("board.program.port")), BorderLayout.NORTH);
        panel.add(ports, BorderLayout.CENTER);
        String[] options = {Resources.getString("dialog.cancel"), Resources.getString("board.program.flash.confirm")};
        int answer = JOptionPane.showOptionDialog(this, panel, Resources.getString("board.program.flash"),
                JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, options, options[0]);
        Object port = ports.getSelectedItem();
        if (answer != 1 || port == null || port.toString().isBlank()) {
            return;
        }
        message.setText("...");
        BoardDialog.run(progress -> AvrToolchain.run(toolchain.flashCommand(hex, port.toString()), hex.getParentFile()),
                message,
                output -> message.setText(Resources.getString("board.program.flashed") + "\n" + output), () -> {
                });
    }
}
