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

/**
 * Immutable UI-independent representation of a circuit or front-panel element.
 */
public record DiagramNode(
        Identity identity,
        Links links,
        PinLayout pins,
        Bounds bounds,
        Display display,
        String payloadBase64) {

    public record Identity(
            int id,
            int nameId,
            String classPath,
            String className,
            String definitionPath,
            String mainPath,
            String binPath) {
    }

    public record Links(int circuitElementId, int panelElementId, int destWireId) {
    }

    public record PinSide(boolean visible, int count) {
    }

    public record PinLayout(PinSide top, PinSide right, PinSide bottom, PinSide left) {
    }

    public record Bounds(int x, int y, int width, int height) {
    }

    public record Display(
            String caption,
            boolean captionVisible,
            boolean visibleWhenRun,
            String internName,
            String description,
            boolean visible) {
    }
}
