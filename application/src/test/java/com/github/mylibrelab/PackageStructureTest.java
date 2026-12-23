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

package com.github.mylibrelab;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * The packages inherited from MyOpenLab are the programming interface of the elements and can not
 * be renamed, but new
 * classes belong to com.github.mylibrelab. Reduce the numbers if a legacy class is removed.
 */
class PackageStructureTest {

    private static final Path SOURCES = Path.of("src", "main", "java");
    private static final Map<String, Integer> LEGACY_PACKAGES = Map.ofEntries(
            Map.entry("BasisStatus", 20),
            Map.entry("CustomColorPicker", 3),
            Map.entry("MyGraph", 9),
            Map.entry("MyParser", 2),
            Map.entry("ParserCode", 1),
            Map.entry("Peditor", 4),
            Map.entry("SimpleFileSystem", 3),
            Map.entry("SimulatorSocket", 4),
            Map.entry("VisualLogic", 91),
            Map.entry("VisualLogic.variables", 30),
            Map.entry("codeeditor", 8),
            Map.entry("create_new_group", 3),
            Map.entry("de.myopenlab.update", 10),
            Map.entry("de.myopenlab.update.exception", 1),
            Map.entry("projectfolder", 4),
            Map.entry("ziputils", 1));

    @Test
    void newClassesAreNotAddedToLegacyPackages() throws IOException {
        Map<String, Integer> packages;
        try (Stream<Path> files = Files.walk(SOURCES)) {
            packages = files.filter(f -> f.toString().endsWith(".java"))
                    .map(f -> SOURCES.relativize(f.getParent()).toString().replaceAll("[/\\\\]", "."))
                    .filter(p -> !p.startsWith("com.github.mylibrelab"))
                    .collect(Collectors.toMap(p -> p, p -> 1, Integer::sum, TreeMap::new));
        }
        assertEquals(new TreeMap<>(LEGACY_PACKAGES), packages);
    }

    @Test
    void projectModelIsIndependentOfTheUserInterface() throws IOException {
        try (Stream<Path> files = Files.list(SOURCES.resolve("com/github/mylibrelab/project"))) {
            for (Path file : files.collect(Collectors.toList())) {
                String source = Files.readString(file);
                for (String name : new String[] {"java.awt", "javax.swing", "VisualLogic.", "mylibrelab.ui"}) {
                    assertFalse(source.contains(name), file + " uses " + name);
                }
            }
        }
    }
}
