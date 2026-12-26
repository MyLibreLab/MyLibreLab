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

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.jetbrains.annotations.Nullable;

/**
 * Finds the installation of PyVSM.
 */
final class PyVsmLocator {

    /** The name of the environment variable with the folder or program of PyVSM. */
    static final String HOME = "PYVSM_HOME";
    private static final String PROGRAM = "pyvsm";
    private static final String MODULE = "pyvsm/__main__.py";
    private static final String BOARD_LINK = "pyvsm/link/__init__.py";

    /**
     * How PyVSM is started.
     */
    static final class Command {
        final List<String> arguments;
        /** The working directory or null. */
        final File directory;

        Command(final List<String> arguments, @Nullable final File directory) {
            this.arguments = arguments;
            this.directory = directory;
        }
    }

    private final Map<String, String> environment;
    private final List<File> bases;
    private final List<String> tried = new ArrayList<>();

    /**
     * Creates a locator.
     *
     * @param environment the environment variables.
     * @param bases folders of MyLibreLab. A folder pyvsm next to one of them or their parents is found.
     */
    PyVsmLocator(final Map<String, String> environment, final List<File> bases) {
        this.environment = new LinkedHashMap<>();
        environment.forEach((name, value) -> this.environment.put(name.toUpperCase(Locale.ROOT), value));
        this.bases = bases;
    }

    /**
     * Searches for PyVSM.
     *
     * @param setting a folder or program chosen by the user, or an empty string.
     * @return the command.
     * @throws BoardException if there is none. The message says where it was searched for.
     */
    Command find(final String setting) throws BoardException {
        if (!setting.isBlank()) {
            return chosen(setting.trim(), "the element");
        }
        String home = environment.getOrDefault(HOME, "");
        if (!home.isBlank()) {
            return chosen(home.trim(), HOME);
        }
        Command found = nextToMyLibreLab();
        if (found == null) {
            found = onPath();
        }
        if (found == null) {
            throw new BoardException(BoardException.SIMULATOR,
                    "PyVSM was not found. Searched for: " + String.join(", ", tried)
                            + ". Get it from https://github.com/Foadsf/pyvsm and set " + HOME
                            + " or the property \"Simulator\" of the element to its folder or program.");
        }
        return found;
    }

    @Nullable
    private Command nextToMyLibreLab() throws BoardException {
        for (File base : bases) {
            for (File folder = base.getAbsoluteFile(); folder != null; folder = folder.getParentFile()) {
                File checkout = new File(folder, PROGRAM);
                if (new File(checkout, BOARD_LINK).isFile()) {
                    return checkout(checkout);
                }
            }
            tried.add("a folder pyvsm next to " + base);
        }
        return null;
    }

    /** Accepts pyvsm, pyvsm.exe and the portable binaries such as pyvsm-0.2.0-windows-x64.exe. */
    private static boolean isProgram(final String fileName) {
        String name = fileName.toLowerCase(Locale.ROOT);
        return PROGRAM.equals(name) || "pyvsm.exe".equals(name)
                || name.startsWith("pyvsm-") && !name.startsWith("pyvsm-workbench")
                        && Stream.of("windows", "linux", "macos").anyMatch(name::contains);
    }

    @Nullable
    private Command onPath() {
        for (File folder : path()) {
            File[] programs = folder.listFiles((dir, name) -> isProgram(name));
            for (File program : programs == null ? new File[0] : programs) {
                if (program.isFile() && program.canExecute()) {
                    return new Command(List.of(program.getPath()), null);
                }
            }
        }
        tried.add("a program pyvsm on the PATH");
        return null;
    }

    private Command chosen(final String location, final String origin) throws BoardException {
        File file = new File(location);
        if (file.isFile()) {
            return new Command(List.of(file.getAbsolutePath()), null);
        }
        if (new File(file, BOARD_LINK).isFile()) {
            return checkout(file.getAbsoluteFile());
        }
        if (new File(file, MODULE).isFile()) {
            throw new BoardException(BoardException.SIMULATOR, "The PyVSM in " + location + " (from " + origin
                    + ") is too old. Version 0.2 or newer is needed.");
        }
        throw new BoardException(BoardException.SIMULATOR,
                "There is no PyVSM in " + location + " (from " + origin + ").");
    }

    private Command checkout(final File folder) throws BoardException {
        File python = python(folder);
        if (python == null) {
            throw new BoardException(BoardException.SIMULATOR, "PyVSM in " + folder
                    + " needs Python 3.10 or newer, but there is no python on the PATH.");
        }
        return new Command(List.of(python.getPath(), "-m", PROGRAM), folder);
    }

    @Nullable
    private File python(final File folder) {
        for (String name : new String[] {".venv/Scripts/python.exe", ".venv/bin/python"}) {
            if (new File(folder, name).isFile()) {
                return new File(folder, name);
            }
        }
        return pythonOnPath(environment);
    }

    /**
     * Searches for Python.
     *
     * @param environment the environment variables.
     * @return the program or null.
     */
    @Nullable
    static File pythonOnPath(final Map<String, String> environment) {
        List<File> path = new PyVsmLocator(environment, List.of()).path();
        for (String name : new String[] {"python.exe", "python3", "python"}) {
            for (File directory : path) {
                File file = new File(directory, name);
                // The Microsoft Store installs empty files which only open the store.
                if (file.isFile() && file.canExecute() && file.length() > 0) {
                    return file;
                }
            }
        }
        return null;
    }

    private List<File> path() {
        List<File> result = new ArrayList<>();
        for (String entry : environment.getOrDefault("PATH", "").split(Pattern.quote(File.pathSeparator))) {
            if (!entry.isBlank()) {
                result.add(new File(entry));
            }
        }
        return result;
    }
}
