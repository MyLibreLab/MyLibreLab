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
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * An element or a category of elements in the palette.
 */
public final class PaletteEntry {

    private final PaletteEntry parent;
    private final String path;
    private final String caption;
    private final File directory;
    private final File icon;
    private final boolean editable;
    private final String[] parameters;
    private final List<PaletteEntry> children = new ArrayList<>();

    /**
     * @param parent the category or null for the root.
     * @param path the path relative to the directory of all elements, e.g. /CircuitElements/Boolean.
     * @param caption the name from the definition file.
     * @param directory the directory with the definition file.
     * @param icon the icon, the file does not necessarily exist.
     * @param editable whether the user may change the elements in this category.
     * @param parameters how to create the element or null for a category.
     */
    PaletteEntry(@Nullable final PaletteEntry parent, @NotNull final String path, @NotNull final String caption,
            @NotNull final File directory, @NotNull final File icon, final boolean editable,
            @Nullable final String[] parameters) {
        this.parent = parent;
        this.path = path;
        this.caption = caption;
        this.directory = directory;
        this.icon = icon;
        this.editable = editable;
        this.parameters = parameters == null ? null : parameters.clone();
    }

    void add(@NotNull final PaletteEntry child) {
        children.add(child);
    }

    @Nullable
    public PaletteEntry getParent() {
        return parent;
    }

    /**
     * Returns the path relative to the directory of all elements, separated by slashes.
     */
    @NotNull
    public String getPath() {
        return path;
    }

    /**
     * Returns the name of the directory, which is unique in a category.
     */
    @NotNull
    public String getId() {
        return path.substring(path.lastIndexOf('/') + 1);
    }

    /**
     * Returns the readable name. The names in the definition files contain underscores and the initials
     * of authors.
     */
    @NotNull
    public String getName() {
        return readableName(caption);
    }

    /** Removes underscores and the initials of an author from the name of an element. */
    @NotNull
    public static String readableName(@NotNull final String caption) {
        String name = caption.replace('_', ' ').replaceAll("\\bJV\\b", " ").replaceAll("\\s+", " ").trim();
        return name.isEmpty() ? caption : name;
    }

    @NotNull
    public File getDirectory() {
        return directory;
    }

    @NotNull
    public File getIcon() {
        return icon;
    }

    public boolean isCategory() {
        return parameters == null;
    }

    /**
     * Returns whether the user may change, delete and add elements in this category.
     */
    public boolean isEditable() {
        return editable;
    }

    /**
     * Returns how to create the element, in the format of VMObject#newElement.
     */
    @NotNull
    public String[] getParameters() {
        if (parameters == null) {
            throw new IllegalStateException(path + " is a category");
        }
        return parameters.clone();
    }

    @NotNull
    public List<PaletteEntry> getChildren() {
        return Collections.unmodifiableList(children);
    }

    /**
     * Returns all elements in this category and its sub categories.
     */
    @NotNull
    public Stream<PaletteEntry> elements() {
        return isCategory() ? children.stream().flatMap(PaletteEntry::elements) : Stream.of(this);
    }

    /**
     * Returns the names of the categories from the outermost to the innermost, without the root.
     */
    @NotNull
    public List<String> getCategoryNames() {
        List<String> names = new ArrayList<>();
        for (PaletteEntry entry = parent; entry != null && entry.parent != null; entry = entry.parent) {
            names.add(0, entry.getName());
        }
        return names;
    }

    @Override
    public String toString() {
        return getName();
    }
}
