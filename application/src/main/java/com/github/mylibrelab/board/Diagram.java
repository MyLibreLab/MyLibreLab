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
import java.util.List;

import org.jetbrains.annotations.Nullable;

/**
 * The elements and wires of a diagram as far as a program needs them.
 */
final class Diagram {

    /** The types of values which programs support. */
    enum Type {
        BOOL("bool"),
        INT("int32_t"),
        FLOAT("float"),
        OTHER("");

        final String code;

        Type(final String code) {
            this.code = code;
        }
    }

    /**
     * An element.
     */
    static final class Node {
        final int id;
        /** The folder of the element in the library, for example Numerik/addierer. */
        final String kind;
        final String label;
        /** The values of the properties. */
        final List<Object> properties;
        final List<Type> pins;
        /** The signals if the element is a board, otherwise null. */
        final List<Signal> board;

        Node(final int id, final String kind, final String label, final List<Object> properties, final List<Type> pins,
                @Nullable final List<Signal> board) {
            this.id = id;
            this.kind = kind;
            this.label = label;
            this.properties = properties;
            this.pins = pins;
            this.board = board;
        }

        @Override
        public String toString() {
            return "\"" + label + "\" (" + kind + ")";
        }
    }

    /**
     * A connection from an output to an input.
     */
    static final class Wire {
        final Node source;
        final int sourcePin;
        final Node target;
        final int targetPin;

        Wire(final Node source, final int sourcePin, final Node target, final int targetPin) {
            this.source = source;
            this.sourcePin = sourcePin;
            this.target = target;
            this.targetPin = targetPin;
        }
    }

    final List<Node> nodes = new ArrayList<>();
    final List<Wire> wires = new ArrayList<>();

    @Nullable
    Wire into(final Node node, final int pin) {
        for (Wire wire : wires) {
            if (wire.target == node && wire.targetPin == pin) {
                return wire;
            }
        }
        return null;
    }

    boolean hasWires(final Node node) {
        return wires.stream().anyMatch(wire -> wire.source == node || wire.target == node);
    }
}
