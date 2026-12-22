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

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import org.jetbrains.annotations.NotNull;
import org.tinylog.Logger;

/**
 * The virtual machines which have been opened last. They are saved immediately, one file per line.
 */
public final class RecentFiles {

    /** The number of files which are remembered. */
    public static final int MAXIMUM = 12;

    private final Path file;
    private final List<Path> entries = new ArrayList<>();

    /**
     * @param file where to save the entries. It does not have to exist yet.
     */
    public RecentFiles(@NotNull final Path file) {
        this.file = file;
        if (!Files.exists(file)) {
            return;
        }
        try {
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                addLast(line);
            }
        } catch (final IOException e) {
            // Not worth to bother the user.
            Logger.warn(e, "Can not read {}", file);
        }
    }

    private void addLast(final String line) {
        try {
            if (!line.isBlank() && entries.size() < MAXIMUM) {
                entries.add(Path.of(line.trim()));
            }
        } catch (final InvalidPathException e) {
            Logger.warn("Ignoring {}", e.getMessage());
        }
    }

    /**
     * Puts a file at the beginning.
     *
     * @param opened the opened file.
     */
    public synchronized void add(@NotNull final Path opened) {
        Path path = opened.toAbsolutePath().normalize();
        entries.remove(path);
        entries.add(0, path);
        while (entries.size() > MAXIMUM) {
            entries.remove(entries.size() - 1);
        }
        try {
            Files.write(file, entries.stream().map(Path::toString).collect(Collectors.toList()),
                    StandardCharsets.UTF_8);
        } catch (final IOException e) {
            Logger.warn(e, "Can not write {}", file);
        }
    }

    /**
     * Returns the files, the last opened one first.
     *
     * @return the files which exist. The others are not forgotten, they may be on a removable disk.
     */
    @NotNull
    public synchronized List<Path> getExisting() {
        return entries.stream().filter(Files::isRegularFile).collect(Collectors.toList());
    }
}
