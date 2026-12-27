/*
 * Copyright (C) 2026 MyLibreLab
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

package com.github.mylibrelab.model;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Locale;

/**
 * High-level format-agnostic entry point and CLI utility for converting between legacy binary
 * {@code .vlogic} files and canonical Git-diffable {@code .vlogic.json} diagrams.
 */
public final class DiagramConverter {

    public static final String JSON_EXTENSION = ".vlogic.json";

    private DiagramConverter() {}

    public static boolean isJsonDiagram(final Path path) {
        return path != null && path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(JSON_EXTENSION);
    }

    public static DiagramDocument load(final Path path) throws IOException {
        return isJsonDiagram(path) ? DiagramJsonCodec.read(path) : VLogicBinaryCodec.read(path);
    }

    public static void save(final DiagramDocument doc, final Path path) throws IOException {
        if (isJsonDiagram(path)) {
            DiagramJsonCodec.write(doc, path);
        } else {
            VLogicBinaryCodec.write(doc, path);
        }
    }

    public static void convert(final Path input, final Path output) throws IOException {
        DiagramDocument doc = load(input);
        save(doc, output);
    }
}
