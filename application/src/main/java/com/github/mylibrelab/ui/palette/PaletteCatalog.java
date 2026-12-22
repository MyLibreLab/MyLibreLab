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

package com.github.mylibrelab.ui.palette;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.tinylog.Logger;

import VisualLogic.DFProperties;
import VisualLogic.Tools;

/**
 * Reads the available elements from their definition files. This takes a while because there are
 * several hundred
 * files, hence it must not be done on the event dispatch thread.
 */
public final class PaletteCatalog {

    /** The elements of the circuit panel. */
    public static final String CIRCUIT = "/CircuitElements";
    /** The elements of the front panel. */
    public static final String FRONT = "/FrontElements";

    private static final String SORT_FILE = "sort.def";

    private PaletteCatalog() {
        throw new IllegalStateException("Utility class");
    }

    /**
     * Reads all elements of a panel.
     *
     * @param elementPath the directory of all elements.
     * @param rootPath {@link #CIRCUIT} or {@link #FRONT}.
     * @return the root category. It is empty if the directory does not exist.
     */
    @NotNull
    public static PaletteEntry load(@NotNull final String elementPath, @NotNull final String rootPath) {
        File directory = new File(Tools.mapFile(elementPath + rootPath));
        PaletteEntry root = createCategory(null, rootPath, directory, Tools.getProertiesFromDefinitionFile(directory));
        addChildren(root, elementPath);
        return root;
    }

    /**
     * Finds a category or element.
     *
     * @param root the category to start from.
     * @param path the path relative to the directory of all elements. A trailing slash is ignored.
     * @return the entry or null if there is none.
     */
    @Nullable
    public static PaletteEntry find(@NotNull final PaletteEntry root, @NotNull final String path) {
        String wanted = path.endsWith("/") ? path.substring(0, path.length() - 1) : path;
        if (root.getPath().equalsIgnoreCase(wanted)) {
            return root;
        }
        for (PaletteEntry child : root.getChildren()) {
            PaletteEntry found = find(child, wanted);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    private static void addChildren(final PaletteEntry category, final String elementPath) {
        File[] directories = category.getDirectory().listFiles(File::isDirectory);
        if (directories == null) {
            return;
        }
        // Several files at once, virus scanners delay the first access to each of them.
        sort(category.getDirectory(), directories).parallelStream()
                .map(file -> createChild(category, file, elementPath))
                .filter(Objects::nonNull).collect(Collectors.toList()).forEach(category::add);
    }

    private static PaletteEntry createChild(final PaletteEntry category, final File file, final String elementPath) {
        DFProperties properties = Tools.getProertiesFromDefinitionFile(file);
        String path = String.join("/", category.getPath(), file.getName());
        if (properties.isDirectory) {
            File directory = new File(Tools.mapFile(elementPath + path));
            PaletteEntry child = createCategory(category, path, directory,
                    directory.equals(file) ? properties : merge(properties, directory));
            addChildren(child, elementPath);
            return child;
        }
        String[] parameters = createParameters(path, properties);
        return parameters == null ? null
                : new PaletteEntry(category, path, caption(properties, file), file,
                        new File(file, properties.iconFilename), category.isEditable(), parameters);
    }

    private static PaletteEntry createCategory(final PaletteEntry parent, final String path, final File directory,
            final DFProperties properties) {
        return new PaletteEntry(parent, path, caption(properties, directory), directory,
                new File(directory, properties.iconFilename), Boolean.parseBoolean(properties.vm_dir_editable), null);
    }

    /**
     * The elements of the user are in another directory, whose definition decides whether it is
     * editable.
     */
    private static DFProperties merge(final DFProperties properties, final File directory) {
        DFProperties mapped = Tools.getProertiesFromDefinitionFile(directory);
        properties.vm_dir_editable = mapped.vm_dir_editable;
        if (!mapped.iconFilename.isEmpty()) {
            properties.iconFilename = mapped.iconFilename;
        }
        return properties;
    }

    private static String caption(final DFProperties properties, final File directory) {
        String caption = properties.captionInternationalized;
        return caption == null || caption.isBlank() ? directory.getName() : caption;
    }

    /** Returns null if the definition is incomplete. */
    @SuppressWarnings("java:S1168")
    private static String[] createParameters(final String path, final DFProperties properties) {
        String image = properties.elementImage.isEmpty() ? properties.iconFilename : properties.elementImage;
        if (!properties.loader.isEmpty()) {
            return new String[] {properties.loader, properties.classcircuit, properties.classfront, image, path,
                    "LOADER"};
        } else if (!properties.vm.isEmpty()) {
            return new String[] {path, properties.vm, properties.captionInternationalized, path + "/" + image,
                    properties.classfront, "VM"};
        } else if (!properties.classcircuit.isEmpty() || !properties.classfront.isEmpty()) {
            return new String[] {path, properties.classcircuit, properties.classfront, "", "", "NORMAL"};
        }
        return null;
    }

    /** The order in the sort file, everything else follows by name. */
    private static List<File> sort(final File directory, final File[] files) {
        List<String> order = new ArrayList<>();
        File sortFile = new File(directory, SORT_FILE);
        if (sortFile.isFile()) {
            try {
                for (String line : Files.readAllLines(sortFile.toPath(), StandardCharsets.ISO_8859_1)) {
                    order.add(line.trim().toLowerCase());
                }
            } catch (final IOException e) {
                Logger.error(e);
            }
        }
        List<File> sorted = new ArrayList<>(Arrays.asList(files));
        sorted.sort(Comparator.comparingInt((File f) -> {
            int index = order.indexOf(f.getName().toLowerCase());
            return index < 0 ? Integer.MAX_VALUE : index;
        }).thenComparing(f -> f.getName().toLowerCase()));
        return sorted;
    }
}
