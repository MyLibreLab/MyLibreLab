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

package com.github.mylibrelab.board;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import VisualLogic.Draht;
import VisualLogic.Element;
import VisualLogic.ExternalIF;
import VisualLogic.VMObject;
import VisualLogic.variables.VSBoolean;
import VisualLogic.variables.VSDouble;
import VisualLogic.variables.VSInteger;
import VisualLogic.variables.VSObject;

/**
 * Reads the diagram shown in an editor.
 */
final class DiagramReader {

    private DiagramReader() {}

    static Diagram read(final VMObject vm) {
        Diagram diagram = new Diagram();
        Map<Integer, Diagram.Node> nodes = new HashMap<>();
        for (int i = 0; i < vm.getElementCount(); i++) {
            Element element = vm.getElement(i);
            Diagram.Node node = read(element);
            nodes.put(element.jGetID(), node);
            diagram.nodes.add(node);
        }
        for (int i = 0; i < vm.getDrahtCount(); i++) {
            Draht wire = vm.getDraht(i);
            Diagram.Node source = nodes.get(wire.sourceElementID);
            Diagram.Node target = nodes.get(wire.destElementID);
            if (source != null && target != null) {
                diagram.wires.add(new Diagram.Wire(source, wire.sourcePin, target, wire.destPin));
            }
        }
        return diagram;
    }

    private static Diagram.Node read(final Element element) {
        List<Object> properties = new ArrayList<>();
        for (VSObject value : element.jGetProperties()) {
            if (value instanceof VSBoolean) {
                properties.add(((VSBoolean) value).getValue());
            } else if (value instanceof VSInteger) {
                properties.add(((VSInteger) value).getValue());
            } else if (value instanceof VSDouble) {
                properties.add(((VSDouble) value).getValue());
            } else {
                properties.add(value == null ? "" : value.toString());
            }
        }
        List<Diagram.Type> pins = new ArrayList<>();
        for (int i = 0; i < element.getPinCount(); i++) {
            pins.add(type(element.jGetPinDataType(i)));
        }
        String caption = element.jGetCaption();
        return new Diagram.Node(element.jGetID(), kind(element.mainPath),
                caption == null || caption.isBlank() ? element.getInternName() : caption, properties, pins,
                element.classRef instanceof BoardElement ? ((BoardElement) element.classRef).getSignals() : null);
    }

    /**
     * Returns the last two folders, which identify an element of the library.
     */
    static String kind(final String path) {
        List<String> parts = Arrays.stream(path.replace('\\', '/').split("/")).filter(part -> !part.isEmpty())
                .collect(Collectors.toList());
        int count = parts.size();
        return String.join("/",
                parts.subList(count < 2 || "CircuitElements".equals(parts.get(count - 2)) ? Math.max(0, count - 1)
                        : count - 2, count));
    }

    private static Diagram.Type type(final int dataType) {
        switch (dataType) {
            case ExternalIF.C_BOOLEAN:
                return Diagram.Type.BOOL;
            case ExternalIF.C_INTEGER:
                return Diagram.Type.INT;
            case ExternalIF.C_DOUBLE:
                return Diagram.Type.FLOAT;
            default:
                return Diagram.Type.OTHER;
        }
    }
}
