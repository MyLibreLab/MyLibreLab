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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ExecutionException;

import javax.swing.SwingWorker;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.tinylog.Logger;

import com.github.mylibrelab.resources.Resources;
import com.github.mylibrelab.ui.module.DefaultApplicationModule;
import com.github.weisj.darklaf.util.Alignment;

/**
 * The palette with all elements which can be added to the current panel. The elements are read in
 * the background and
 * only once, all methods have to be called on the event dispatch thread.
 */
public class ElementPaletteModule extends DefaultApplicationModule {

    /**
     * What happens with the elements which the user chooses.
     */
    public interface Handler {

        /** The element follows the mouse until the user puts it down. */
        void startAdding(@NotNull PaletteEntry element);

        /** The element is added to the visible part of the panel. */
        void insert(@NotNull PaletteEntry element);

        /** The user wants to create, change or delete elements in a category. */
        void manage(@NotNull PaletteEntry category);
    }

    private final String elementPath;
    private final Handler handler;
    private final Map<String, PaletteEntry> catalogs = new HashMap<>();
    private final Map<String, String> openCategories = new HashMap<>();
    private final List<Runnable> listeners = new ArrayList<>();
    private String rootPath;
    private int generation;

    /**
     * @param elementPath the directory of all elements.
     * @param handler what happens with the chosen elements.
     */
    public ElementPaletteModule(@NotNull final String elementPath, @NotNull final Handler handler) {
        super(Resources.getResourceText("palette.title"), null, Alignment.NORTH_WEST);
        this.elementPath = elementPath;
        this.handler = handler;
    }

    /**
     * Reads the elements in advance.
     */
    public void preload() {
        for (String path : Arrays.asList(PaletteCatalog.CIRCUIT, PaletteCatalog.FRONT)) {
            load(path);
        }
    }

    /**
     * Shows the elements of a panel.
     *
     * @param path the outermost category to show or null if there is no panel for the elements.
     */
    public void show(@Nullable final String path) {
        String newPath = path == null || !path.endsWith("/") ? path : path.substring(0, path.length() - 1);
        if (Objects.equals(rootPath, newPath)) {
            return;
        }
        rootPath = newPath;
        fireChanged();
    }

    /**
     * Reads all elements again.
     */
    public void reload() {
        generation++;
        preload();
    }

    private void load(final String path) {
        int loading = generation;
        new SwingWorker<PaletteEntry, Void>() {
            @Override
            protected PaletteEntry doInBackground() {
                return PaletteCatalog.load(elementPath, path);
            }

            @Override
            protected void done() {
                try {
                    PaletteEntry catalog = get();
                    if (loading == generation) {
                        catalogs.put(path, catalog);
                        fireChanged();
                    }
                } catch (final InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (final ExecutionException e) {
                    Logger.error(e);
                }
            }
        }.execute();
    }

    void addListener(@NotNull final Runnable listener) {
        listeners.add(listener);
    }

    private void fireChanged() {
        listeners.forEach(Runnable::run);
    }

    /** Whether there is a panel for the elements. */
    boolean hasPanel() {
        return rootPath != null;
    }

    boolean isFrontPanel() {
        return rootPath != null && rootPath.startsWith(PaletteCatalog.FRONT);
    }

    /**
     * Returns the outermost category or null as long as the elements are being read.
     */
    @Nullable
    PaletteEntry getRoot() {
        if (rootPath == null) {
            return null;
        }
        PaletteEntry catalog = catalogs.get(isFrontPanel() ? PaletteCatalog.FRONT : PaletteCatalog.CIRCUIT);
        return catalog == null ? null : PaletteCatalog.find(catalog, rootPath);
    }

    /**
     * Explains why nothing has been found. New users often search for controls while they edit the
     * circuit.
     */
    @NotNull
    String getNothingFoundText(@NotNull final String query) {
        PaletteEntry other = catalogs.get(isFrontPanel() ? PaletteCatalog.CIRCUIT : PaletteCatalog.FRONT);
        int found = other == null ? 0 : new PaletteSearch(other).find(query).size();
        String key = "palette.nothingFound";
        if (found > 0) {
            key = isFrontPanel() ? "palette.foundInCircuit" : "palette.foundInFront";
        }
        return Resources.getString(key).replace("{0}", query).replace("{1}", Integer.toString(found));
    }

    /**
     * Returns the category which the user has opened.
     */
    @Nullable
    PaletteEntry getOpenCategory() {
        PaletteEntry root = getRoot();
        String path = openCategories.get(rootPath);
        PaletteEntry open = root == null || path == null ? null : PaletteCatalog.find(root, path);
        return open == null || !open.isCategory() ? root : open;
    }

    void open(@NotNull final PaletteEntry category) {
        openCategories.put(rootPath, category.getPath());
        fireChanged();
    }

    @NotNull
    Handler getHandler() {
        return handler;
    }
}
