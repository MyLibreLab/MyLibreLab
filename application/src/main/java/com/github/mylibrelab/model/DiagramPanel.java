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
 * Immutable UI-independent model of either the Circuit Panel or Front Panel of a VM.
 */
public record DiagramPanel(
        int width,
        int height,
        RgbColor background,
        List<PanelPropertyRef> properties,
        List<DiagramNode> nodes,
        List<DiagramWire> wires) {

    public DiagramPanel {
        properties = List.copyOf(properties);
        nodes = List.copyOf(nodes);
        wires = List.copyOf(wires);
    }

    public record RgbColor(int red, int green, int blue) {
    }

    public record PanelPropertyRef(int elementId, int propertyIndex) {
    }
}
