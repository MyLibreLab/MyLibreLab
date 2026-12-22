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

package com.github.mylibrelab.util;

import java.awt.*;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.tinylog.Logger;

/**
 * Opens files in other programs, independent of the operating system.
 */
public final class ExternalPrograms {

    private ExternalPrograms() {}

    /**
     * Opens a file for editing.
     *
     * @param program the program chosen by the user, either a path or the name of a program on the
     *        PATH. If it is null,
     *        empty or not installed the default program of the operating system is used.
     * @param file the file to edit.
     * @throws IOException if there is no program for the file or it could not be started.
     */
    public static void edit(@Nullable final String program, @NotNull final File file) throws IOException {
        File executable = find(program, System.getenv("PATH"), System.getenv("PATHEXT"));
        if (executable != null) {
            new ProcessBuilder(command(executable, file)).start();
            return;
        }
        if (!Desktop.isDesktopSupported()) {
            throw new IOException("There is no program to open " + file);
        }
        editWithDefaultProgram(Desktop.getDesktop(), file);
    }

    private static void editWithDefaultProgram(final Desktop desktop, final File file) throws IOException {
        if (desktop.isSupported(Desktop.Action.EDIT)) {
            try {
                desktop.edit(file);
                return;
            } catch (IOException e) {
                Logger.debug(e, "There is no editor for {}, trying to open it", file);
            }
        }
        desktop.open(file);
    }

    static List<String> command(@NotNull final File executable, @NotNull final File file) {
        List<String> command = new ArrayList<>();
        if (executable.isDirectory()) {
            // macOS application bundle
            command.add("open");
            command.add("-a");
        }
        command.add(executable.getPath());
        command.add(file.getAbsolutePath());
        return command;
    }

    /**
     * Searches a program.
     *
     * @param program the path or name of the program.
     * @param path the content of the PATH variable.
     * @param pathExt the content of the PATHEXT variable, null if the platform has none.
     * @return the executable or null if there is none.
     */
    @Nullable
    static File find(@Nullable final String program, @Nullable final String path, @Nullable final String pathExt) {
        if (program == null || program.trim().isEmpty()) return null;
        File file = new File(program.trim());
        if (file.isAbsolute()) return isExecutable(file) ? file : null;
        if (path == null) return null;
        for (String directory : path.split(File.pathSeparator)) {
            File candidate = findInDirectory(directory, file.getPath(), pathExt);
            if (candidate != null) return candidate;
        }
        return null;
    }

    private static File findInDirectory(final String directory, final String name, final String pathExt) {
        File candidate = new File(directory, name);
        if (candidate.isFile() && candidate.canExecute()) return candidate;
        if (pathExt == null) return null;
        for (String extension : pathExt.split(";")) {
            candidate = new File(directory, name + extension.toLowerCase(Locale.ROOT));
            if (candidate.isFile()) return candidate;
        }
        return null;
    }

    private static boolean isExecutable(final File file) {
        return file.isFile() ? file.canExecute() : file.isDirectory() && file.getName().endsWith(".app");
    }
}
