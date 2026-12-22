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
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.function.Consumer;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableModel;

import org.jetbrains.annotations.Nullable;

import com.github.mylibrelab.resources.Resources;

import VisualLogic.VMObject;
import net.miginfocom.swing.MigLayout;

/**
 * The setup of a board: the connection, the simulator and the signals.
 */
public final class BoardDialog extends JDialog {

    private static final long serialVersionUID = 1L;
    private static final String[] CONNECTIONS = {"simulator", "simulator:firmata", "simulator:uart",
            "link://127.0.0.1:19102", "firmata://COM5?baud=57600", "uart://COM5?baud=38400"};
    /** Files store a text with at most 65535 bytes. */
    private static final int MAX_DESCRIPTION = 60_000;

    private final transient BoardSettings settings;
    private final transient VMObject diagram;
    private final JComboBox<String> connection = new JComboBox<>(CONNECTIONS);
    private final JTextField plant = new JTextField();
    private final JTextField firmware = new JTextField();
    private final JTextField pyvsm = new JTextField();
    private final JTextArea pins = new JTextArea(5, 30);
    private final DefaultTableModel signals = new DefaultTableModel(0, 5) {
        private static final long serialVersionUID = 1L;

        @Override
        public boolean isCellEditable(final int row, final int column) {
            return false;
        }
    };
    private final JButton read = new JButton(Resources.getString("board.read"));
    private final JTextArea message = new JTextArea(3, 30);
    private String description;
    private boolean accepted;

    private BoardDialog(@Nullable final Frame owner, final BoardSettings settings, @Nullable final VMObject diagram) {
        super(owner, Resources.getString("board.title"), true);
        this.settings = settings;
        this.diagram = diagram;
        this.description = settings.description;
        connection.setEditable(true);
        connection.setSelectedItem(settings.connection);
        plant.setText(settings.plant);
        firmware.setText(settings.firmware);
        pyvsm.setText(settings.pyvsm);
        pins.setText(settings.pins.replaceAll("\\s*;\\s*", "\n"));
        message.setEditable(false);
        message.setLineWrap(true);
        message.setWrapStyleWord(true);
        createContent();
        connection.addActionListener(e -> showSignals());
        showSignals();
        pack();
        setLocationRelativeTo(owner);
    }

    /**
     * Shows the dialog.
     *
     * @param owner the window.
     * @param settings the settings, which are changed if the user accepts.
     * @param diagram the diagram for creating programs or null.
     * @return true if the user has accepted.
     */
    public static boolean show(@Nullable final Frame owner, final BoardSettings settings,
            @Nullable final VMObject diagram) {
        BoardDialog dialog = new BoardDialog(owner, settings, diagram);
        dialog.setVisible(true);
        return dialog.accepted;
    }

    private void createContent() {
        JPanel form = new JPanel(new MigLayout("fillx, wrap 3", "[][grow, fill][]", "[]"));
        form.add(new JLabel(Resources.getString("board.connection")));
        form.add(connection, "span 2, growx");
        addFile(form, "board.plant", plant, "PyVSM (*.json)", "json");
        addFile(form, "board.firmware", firmware, "Firmware (*.hex, *.elf)", "hex", "elf");
        addFile(form, "board.pyvsm", pyvsm, null);
        form.add(new JLabel(Resources.getString("board.pins")), "top");
        JScrollPane pinPane = new JScrollPane(pins);
        pins.setToolTipText(Resources.getString("board.pins.tip"));
        form.add(pinPane, "span 2, growx");
        form.add(new JLabel(Resources.getString("board.signals")), "top");
        signals.setColumnIdentifiers(new Object[] {Resources.getString("board.signal.name"),
                Resources.getString("board.signal.direction"), Resources.getString("board.signal.type"),
                Resources.getString("board.signal.pin"), Resources.getString("board.signal.description")});
        JScrollPane table = new JScrollPane(new JTable(signals));
        table.setPreferredSize(new Dimension(560, 180));
        form.add(table, "span 2, grow, push");
        form.add(new JLabel());
        form.add(new JScrollPane(message), "span 2, growx");

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.TRAILING));
        read.addActionListener(e -> readDescription());
        buttons.add(read);
        JButton program = new JButton(Resources.getString("board.program"));
        program.setEnabled(diagram != null);
        program.addActionListener(e -> createProgram());
        buttons.add(program);
        JButton accept = new JButton(Resources.getString("dialog.ok"));
        accept.addActionListener(e -> accept());
        buttons.add(accept);
        JButton cancel = new JButton(Resources.getString("dialog.cancel"));
        cancel.addActionListener(e -> dispose());
        buttons.add(cancel);
        getRootPane().setDefaultButton(accept);
        setLayout(new BorderLayout());
        add(form, BorderLayout.CENTER);
        add(buttons, BorderLayout.SOUTH);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
    }

    private void addFile(final JPanel form, final String label, final JTextField field, @Nullable final String filter,
            final String... extensions) {
        form.add(new JLabel(Resources.getString(label)));
        form.add(field);
        JButton button = new JButton("...");
        button.addActionListener(e -> {
            JFileChooser chooser = new JFileChooser(settings.folder);
            if (filter == null) {
                chooser.setFileSelectionMode(JFileChooser.FILES_AND_DIRECTORIES);
            } else {
                chooser.setFileFilter(new FileNameExtensionFilter(filter, extensions));
            }
            if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
                field.setText(filter == null ? chooser.getSelectedFile().getPath()
                        : BoardSettings.relativize(settings.folder, chooser.getSelectedFile()));
            }
        });
        form.add(button);
    }

    private BoardSettings current() {
        BoardSettings result = new BoardSettings();
        result.folder = settings.folder;
        result.connection = String.valueOf(connection.getSelectedItem()).trim();
        result.plant = plant.getText().trim();
        result.firmware = firmware.getText().trim();
        result.pyvsm = pyvsm.getText().trim();
        result.pins = pins.getText().trim().replaceAll("\\s*[;\\r\\n]+\\s*", "; ");
        result.description = description;
        return result;
    }

    private void showSignals() {
        signals.setRowCount(0);
        try {
            for (Signal signal : current().getSignals().getSignals()) {
                signals.addRow(new Object[] {signal.getName(),
                        Resources.getString(signal.isInput() ? "board.signal.in" : "board.signal.out"),
                        signal.getType(),
                        (signal.getPin() + " " + signal.getMode()).trim(), signal.getDescription()});
            }
            message.setText("");
        } catch (BoardException e) {
            message.setText(e.getMessage());
        }
    }

    /**
     * Connects to the board in the background and shows its description.
     */
    private void readDescription() {
        read.setEnabled(false);
        BoardSettings used = current();
        inBackground(progress -> {
            // The own description isn't needed to read a new one.
            if (!used.usesPins()) {
                used.description = "";
            }
            try (BoardConnector connector = used.createConnector(); BoardConnection board = connector.open(progress)) {
                board.exchange(java.util.Map.of());
                String text = board.getDescription().toText();
                if (text.length() > MAX_DESCRIPTION) {
                    throw new BoardException(BoardException.SETTINGS, "The description of the board is too long.");
                }
                SwingUtilities.invokeLater(() -> {
                    if (!used.isPinConnection()) {
                        description = text;
                    }
                    showSignals();
                });
                return board.getDescription().getTitle();
            }
        }, title -> {
            message.setText(Resources.getString("board.connected") + " " + title);
            read.setEnabled(true);
        }, () -> read.setEnabled(true));
    }

    private void createProgram() {
        BoardSettings used = current();
        try {
            // The program uses the pins of the element as they are in the diagram now.
            Diagram content = DiagramReader.read(diagram);
            File folder = new File(used.folder, "program");
            String source = AvrProgram.generate(content, "Program of a diagram");
            ProgramDialog.show(this, source, folder, hex -> {
                connection.setSelectedItem("simulator");
                firmware.setText(BoardSettings.relativize(used.folder, hex));
            });
        } catch (BoardException e) {
            message.setText(e.getMessage());
        }
    }

    private void accept() {
        BoardSettings result = current();
        try {
            result.getSignals();
        } catch (BoardException e) {
            message.setText(e.getMessage());
            return;
        }
        settings.connection = result.connection;
        settings.plant = result.plant;
        settings.firmware = result.firmware;
        settings.pyvsm = result.pyvsm;
        settings.pins = result.pins;
        settings.description = result.description;
        accepted = true;
        dispose();
    }

    /** A task which reports its progress. */
    @FunctionalInterface
    interface Task {
        String run(Consumer<String> progress) throws IOException, BoardException;
    }

    private void inBackground(final Task task, final Consumer<String> success, final Runnable failure) {
        run(task, message, success, failure);
    }

    /**
     * Runs a task without blocking the window and shows its progress or the reason of a failure.
     */
    static void run(final Task task, final JTextArea output, final Consumer<String> success, final Runnable failure) {
        new SwingWorker<String, String>() {
            @Override
            protected String doInBackground() throws Exception {
                return task.run(this::publish);
            }

            @Override
            protected void process(final List<String> chunks) {
                output.setText(chunks.get(chunks.size() - 1));
            }

            @Override
            protected void done() {
                try {
                    success.accept(get());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (java.util.concurrent.ExecutionException e) {
                    output.setText(e.getCause().getMessage());
                    failure.run();
                }
            }
        }.execute();
    }
}
