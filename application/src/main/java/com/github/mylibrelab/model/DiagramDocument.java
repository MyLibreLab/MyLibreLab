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

import java.util.List;

/**
 * Canonical, Swing-independent model of a MyLibreLab virtual machine (both Circuit and Front
 * panels), enabling headless analysis, lossless {@code .vlogic} binary conversion, and
 * deterministic Git-diffable {@code .vlogic.json} serialization.
 */
public record DiagramDocument(
        int schemaVersion,
        Metadata metadata,
        WindowConfig windowConfig,
        AuthorInfo author,
        List<DiagramVariable> variables,
        DiagramPanel circuit,
        DiagramPanel front) {

    public static final int CURRENT_SCHEMA_VERSION = 1;

    public DiagramDocument {
        variables = List.copyOf(variables);
    }

    public record Metadata(
            String fileVersion,
            String passwordHash,
            int mode,
            String caption,
            String iconBase64,
            String elementName) {
    }

    public record WindowFlags(boolean showToolbar, boolean undecorated, boolean alwaysOnTop) {
    }

    public record WindowPosition(int index, int customX, int customY) {
    }

    public record WindowConfig(
            String circuitTitle,
            String frontTitle,
            int elementWidth,
            int elementHeight,
            WindowFlags flags,
            WindowPosition position) {
    }

    public record AuthorInfo(String title, String version, String name, String email, String url) {
    }
}
