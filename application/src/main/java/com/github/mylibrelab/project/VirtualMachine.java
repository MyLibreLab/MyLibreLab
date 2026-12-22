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

package com.github.mylibrelab.project;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

import org.jetbrains.annotations.NotNull;

/**
 * A VM of a {@link Project}, i.e. a reference to a <code>.vlogic</code> file. The content of the
 * file is not part of the model as only the classes of the elements know how to read it.
 */
public final class VirtualMachine {

    static final String EXTENSION = ".vlogic";

    private final String name;
    private final Path file;

    VirtualMachine(@NotNull final Path directory, @NotNull final String name) {
        this.name = name;
        this.file = directory.resolve(name);
    }

    static boolean isVirtualMachine(@NotNull final Path file) {
        return file.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(EXTENSION)
                && Files.isRegularFile(file);
    }

    @NotNull
    public Path getFile() {
        return file;
    }

    /**
     * The name of the file including the extension, relative to the directory of the project. This
     * is how a project refers to its main VM.
     */
    @NotNull
    public String getName() {
        return name;
    }

    @Override
    public boolean equals(final Object o) {
        return o instanceof VirtualMachine && file.equals(((VirtualMachine) o).file);
    }

    @Override
    public int hashCode() {
        return file.hashCode();
    }

    @Override
    public String toString() {
        return file.toString();
    }
}
