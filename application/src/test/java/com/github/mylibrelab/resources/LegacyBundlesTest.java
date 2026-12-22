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

package com.github.mylibrelab.resources;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * Checks the texts of the legacy user interface.
 */
class LegacyBundlesTest {

    private static final Path RESOURCES = Path.of("src", "main", "resources");
    private static final Path SOURCES = Path.of("src", "main", "java");

    private static final Pattern GERMAN = Pattern.compile("[\\u00e4\\u00f6\\u00fc\\u00c4\\u00d6\\u00dc\\u00df]"
            + "|\\b(und|oder|nicht|wurde|ist|bitte|Datei|Fehler|Abbrechen|Speichern|Gespendet|Spanisch)\\b");
    private static final Pattern LOOKUP =
            Pattern.compile("getBundle\\(\\s*\"([^\"]+)\"\\)\\s*\\.getString\\(\\s*\"([^\"]+)\"");

    private static List<Path> files(final Path root, final String extension) throws IOException {
        try (Stream<Path> files = Files.walk(root)) {
            return files.filter(p -> p.toString().endsWith(extension)).collect(Collectors.toList());
        }
    }

    private static Properties load(final Path file) throws IOException {
        Properties properties = new Properties();
        try (InputStream in = Files.newInputStream(file)) {
            properties.load(in);
        }
        return properties;
    }

    @Test
    void textsAreEnglish() throws IOException {
        List<String> german = new ArrayList<>();
        for (Path file : files(RESOURCES, ".properties")) {
            load(file).forEach((key, value) -> {
                if (GERMAN.matcher(value.toString()).find()) german.add(file + " " + key + "=" + value);
            });
        }
        assertEquals(List.of(), german);
    }

    @Test
    void allTextsUsedInTheSourcesExist() throws IOException {
        Set<String> missing = new TreeSet<>();
        for (Path file : files(SOURCES, ".java")) {
            // Without comments
            String source = new String(Files.readAllBytes(file), StandardCharsets.UTF_8)
                    .replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("(?m)^\\s*//.*$", "");
            Matcher matcher = LOOKUP.matcher(source);
            while (matcher.find()) {
                Path bundle = RESOURCES.resolve(matcher.group(1) + ".properties");
                if (!Files.exists(bundle)) {
                    missing.add(file + ": " + bundle);
                } else if (!load(bundle).containsKey(matcher.group(2))) {
                    missing.add(file + ": " + matcher.group(1) + " " + matcher.group(2));
                }
            }
        }
        assertEquals(Set.of(), missing);
    }
}
