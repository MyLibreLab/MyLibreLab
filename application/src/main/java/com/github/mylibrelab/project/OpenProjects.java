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

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.function.Consumer;

import org.jetbrains.annotations.NotNull;
import org.tinylog.Logger;

import com.github.mylibrelab.event.EventBus;

/**
 * The projects which are shown to the user. Only their directories are kept because the files may
 * be changed by other programs at any time, use {@link Project#load(Path)} to get the current
 * properties.
 */
public final class OpenProjects {

    private static final EventBus<Consumer<ProjectListener>, ProjectListener> EVENT_BUS =
            EventBus.get(ProjectListener.TOPIC);

    private final SortedSet<Path> directories = new TreeSet<>();

    /**
     * Loads the projects from a file with one directory per line.
     *
     * @param file the file. There are no projects if it does not exist.
     * @return the projects. Their directories do not necessarily exist.
     * @throws IOException if the file can not be read.
     */
    @NotNull
    public static OpenProjects load(@NotNull final Path file) throws IOException {
        OpenProjects projects = new OpenProjects();
        if (!Files.exists(file)) {
            return projects;
        }
        for (String line : new String(Files.readAllBytes(file), StandardCharsets.ISO_8859_1).split("[\r\n]+")) {
            String directory = LegacyText.decode(line.getBytes(StandardCharsets.ISO_8859_1));
            if (directory.isBlank()) {
                continue;
            }
            try {
                projects.directories.add(normalize(Path.of(directory)));
            } catch (final InvalidPathException e) {
                Logger.warn(e, "Ignoring invalid project {}", directory);
            }
        }
        return projects;
    }

    /**
     * Saves the projects such that they can be loaded using {@link #load(Path)}.
     *
     * @param file the file.
     * @throws IOException if the file can not be written.
     */
    public void save(@NotNull final Path file) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        for (Path directory : getDirectories()) {
            bytes.write(LegacyText.encode(directory.toString()));
            bytes.write(System.lineSeparator().getBytes(StandardCharsets.US_ASCII));
        }
        Files.write(file, bytes.toByteArray());
    }

    /**
     * Returns the absolute directories of the projects.
     *
     * @return a sorted copy.
     */
    @NotNull
    public synchronized List<Path> getDirectories() {
        return new ArrayList<>(directories);
    }

    /**
     * Adds a project.
     *
     * @param directory the directory of the project.
     * @return false if the project is already open.
     */
    public synchronized boolean open(@NotNull final Path directory) {
        Path path = normalize(directory);
        boolean isNew = directories.add(path);
        if (isNew) {
            EVENT_BUS.post(listener -> listener.projectOpened(path));
        }
        return isNew;
    }

    /**
     * Removes a project. Its files are not deleted.
     *
     * @param directory the directory of the project.
     * @return false if the project is not open.
     */
    public synchronized boolean close(@NotNull final Path directory) {
        Path path = normalize(directory);
        boolean wasOpen = directories.remove(path);
        if (wasOpen) {
            EVENT_BUS.post(listener -> listener.projectClosed(path));
        }
        return wasOpen;
    }

    private static Path normalize(final Path directory) {
        return directory.toAbsolutePath().normalize();
    }
}
