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

package com.github.mylibrelab.ui;

import java.awt.Component;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;

import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.filechooser.FileNameExtensionFilter;

import org.tinylog.Logger;

import com.github.mylibrelab.model.DiagramConverter;
import com.github.mylibrelab.model.DiagramDocument;
import com.github.mylibrelab.model.DiagramJsonCodec;
import com.github.mylibrelab.model.VLogicBinaryCodec;

import SimpleFileSystem.FileSystemOutput;
import VisualLogic.Basis;
import VisualLogic.FrameMain;

/**
 * UI actions for exporting the active VM as Git-diffable {@code .vlogic.json} and importing a
 * {@code .vlogic.json} diagram back into the editor.
 */
public final class DiagramJsonActions {

    private static final String DIALOG_ERROR_TITLE = "JSON Diagram Error";

    private DiagramJsonActions() {}

    /**
     * Exports the active VM to a canonical, Git-diffable {@code .vlogic.json} file.
     */
    public static void exportActiveVmToJson(final FrameMain frame, final Basis basis) {
        if (basis == null) {
            return;
        }
        JFileChooser chooser = createJsonChooser("Export VM as Git-Diffable JSON (.vlogic.json)");
        Path current = currentVmPath(basis);
        if (current != null) {
            Path suggested = current.resolveSibling(stripExtension(current.getFileName().toString())
                    + DiagramConverter.JSON_EXTENSION);
            chooser.setSelectedFile(suggested.toFile());
        }
        if (chooser.showSaveDialog(frame) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        Path target = ensureJsonExtension(chooser.getSelectedFile().toPath());
        try {
            Path targetDir = target.toAbsolutePath().getParent();
            if (targetDir != null) {
                Files.createDirectories(targetDir);
            }
            Path tempBin = Files.createTempFile(targetDir != null ? targetDir : Path.of("."),
                    "mylibrelab-export-", ".vlogic");
            try {
                try (FileSystemOutput fsOut = new FileSystemOutput(tempBin.toString())) {
                    basis.saveToStream(fsOut, false);
                }
                DiagramDocument doc = VLogicBinaryCodec.read(tempBin);
                DiagramJsonCodec.write(doc, target);
            } finally {
                Files.deleteIfExists(tempBin);
            }
        } catch (IOException ex) {
            Logger.error(ex, "Failed to export VM to {}", target);
            showError(frame, "Could not export JSON diagram: " + ex.getMessage());
        }
    }

    /**
     * Prompts for a {@code .vlogic.json} file, converts it losslessly to a sibling {@code .vlogic}
     * file, and opens it in the editor.
     */
    public static void importJsonDiagram(final FrameMain frame, final Consumer<Path> opener) {
        JFileChooser chooser = createJsonChooser("Import Git-Diffable JSON Diagram (.vlogic.json)");
        if (chooser.showOpenDialog(frame) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        Path source = chooser.getSelectedFile().toPath();
        String baseName = source.getFileName().toString();
        if (baseName.toLowerCase(java.util.Locale.ROOT).endsWith(DiagramConverter.JSON_EXTENSION)) {
            baseName = baseName.substring(0, baseName.length() - DiagramConverter.JSON_EXTENSION.length());
        } else {
            baseName = stripExtension(baseName);
        }
        Path targetVlogic = source.resolveSibling(baseName + ".vlogic");
        try {
            DiagramDocument doc = DiagramJsonCodec.read(source);
            VLogicBinaryCodec.write(doc, targetVlogic);
            opener.accept(targetVlogic);
        } catch (IOException ex) {
            Logger.error(ex, "Failed to import JSON diagram {}", source);
            showError(frame, "Could not import JSON diagram: " + ex.getMessage());
        }
    }

    private static JFileChooser createJsonChooser(final String title) {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle(title);
        chooser.setFileFilter(new FileNameExtensionFilter("MyLibreLab JSON Diagram (*.vlogic.json)", "json"));
        return chooser;
    }

    private static Path currentVmPath(final Basis basis) {
        String file = basis.fileName;
        if (file == null || file.isBlank()) {
            return null;
        }
        File f = new File(file);
        return f.toPath();
    }

    private static Path ensureJsonExtension(final Path path) {
        String name = path.getFileName().toString();
        if (!name.toLowerCase(java.util.Locale.ROOT).endsWith(DiagramConverter.JSON_EXTENSION)) {
            return path.resolveSibling(name + DiagramConverter.JSON_EXTENSION);
        }
        return path;
    }

    private static String stripExtension(final String name) {
        int idx = name.lastIndexOf('.');
        return idx > 0 ? name.substring(0, idx) : name;
    }

    private static void showError(final Component parent, final String message) {
        JOptionPane.showMessageDialog(parent, message, DIALOG_ERROR_TITLE, JOptionPane.ERROR_MESSAGE);
    }
}
