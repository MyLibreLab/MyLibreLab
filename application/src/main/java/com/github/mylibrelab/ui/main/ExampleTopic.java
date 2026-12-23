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

package com.github.mylibrelab.ui.main;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import org.jetbrains.annotations.NotNull;

/**
 * Examples about the same topic on the start page. They are chosen by hand: they need no hardware,
 * make no sound and
 * show something useful within a few seconds.
 */
public final class ExampleTopic {

    private static final String FILE = "examples.txt";

    private final String name;
    private final List<Example> examples = new ArrayList<>();

    /** A virtual machine. */
    public static final class Example {

        private final String name;
        private final String path;

        private Example(final String name, final String path) {
            this.name = name;
            this.path = path;
        }

        @NotNull
        public String getName() {
            return name;
        }

        /** Returns the path relative to the directory of all examples. */
        @NotNull
        public String getPath() {
            return path;
        }
    }

    private ExampleTopic(final String name) {
        this.name = name;
    }

    @NotNull
    public String getName() {
        return name;
    }

    @NotNull
    public List<Example> getExamples() {
        return new ArrayList<>(examples);
    }

    /**
     * Reads the examples. Lines without an equals sign contain a topic, the others a name and a path.
     */
    @NotNull
    static List<ExampleTopic> load() {
        List<ExampleTopic> topics = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(ExampleTopic.class.getResourceAsStream(FILE), StandardCharsets.UTF_8))) {
            for (String line : reader.lines().map(String::trim).filter(l -> !l.isEmpty() && !l.startsWith("#"))
                    .collect(Collectors.toList())) {
                int separator = line.indexOf('=');
                if (separator < 0) {
                    topics.add(new ExampleTopic(line));
                } else {
                    topics.get(topics.size() - 1).examples.add(
                            new Example(line.substring(0, separator).trim(), line.substring(separator + 1).trim()));
                }
            }
        } catch (final IOException e) {
            throw new UncheckedIOException(e);
        }
        return topics;
    }
}
