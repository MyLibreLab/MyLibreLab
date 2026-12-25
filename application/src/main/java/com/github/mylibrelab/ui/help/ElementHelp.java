/*
 * Copyright (C) 2026 MyLibreLab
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
 */

package com.github.mylibrelab.ui.help;

import java.io.File;
import java.util.Optional;
import java.util.stream.Stream;

import org.jetbrains.annotations.NotNull;

/**
 * The help page of an element. It belongs into the directory of the element, as
 * {@code doc_en/index.html} with its pictures beside it.
 */
public final class ElementHelp {

    /** In this order. The other two names are used by elements which users have made. */
    private static final String[] PAGES = {"doc_en/index.html", "doc_en.html", "doc.html"};

    private ElementHelp() {
        throw new IllegalStateException("Utility class");
    }

    /**
     * The directory of an element, with a separator at the end.
     *
     * @param elementsDirectory the directory which contains all elements
     * @param element the path of the element below it
     */
    @NotNull
    public static String directory(@NotNull final String elementsDirectory, @NotNull final String element) {
        return new File(elementsDirectory, element).getPath() + File.separator;
    }

    /** The existing help page of the element in this directory. */
    @NotNull
    public static Optional<File> find(@NotNull final String elementDirectory) {
        return Stream.of(PAGES).map(page -> new File(elementDirectory, page)).filter(File::isFile).findFirst();
    }

    /** The existing help page or the place where a new one belongs. */
    @NotNull
    public static File findOrDefault(@NotNull final String elementDirectory) {
        return find(elementDirectory).orElseGet(() -> new File(elementDirectory, PAGES[0]));
    }
}
