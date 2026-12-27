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

package com.github.mylibrelab.analysis;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import com.github.mylibrelab.model.DiagramDocument;
import com.github.mylibrelab.model.DiagramJsonCodec;
import com.github.mylibrelab.model.DiagramNode;
import com.github.mylibrelab.model.DiagramPanel;
import com.github.mylibrelab.model.DiagramVariable;
import com.github.mylibrelab.model.DiagramWire;
import com.github.mylibrelab.model.VLogicBinaryCodec;

/**
 * Semantic block-diagram diff engine comparing any two {@code .vlogic} or {@code .vlogic.json}
 * diagrams across circuit nodes, front-panel widgets, wires, and VM variables.
 */
public final class DiagramDiffEngine {

    private static final String PANEL_VARIABLES = "variables";
    private static final String ENTITY_VARIABLE = "variable";
    private static final String ENTITY_NODE = "node";
    private static final String ENTITY_WIRE = "wire";

    private DiagramDiffEngine() {}

    public enum Kind {
        ADDED,
        REMOVED,
        MODIFIED
    }

    public record Change(Kind kind, String panel, String entityType, int id, String summary) {}

    public record DiffReport(List<Change> changes) {
        public DiffReport {
            changes = List.copyOf(changes);
        }

        public boolean isIdentical() {
            return changes.isEmpty();
        }

        public int count(final Kind kind) {
            int c = 0;
            for (Change ch : changes) {
                if (ch.kind() == kind) {
                    c++;
                }
            }
            return c;
        }

        public String toTextSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append(String.format(Locale.ROOT,
                    "Diagram Diff: +%d added, -%d removed, ~%d modified (%d total)%n",
                    count(Kind.ADDED), count(Kind.REMOVED), count(Kind.MODIFIED), changes.size()));
            for (Change ch : changes) {
                sb.append(String.format(Locale.ROOT, "  [%s] (%s %s #%d) %s%n",
                        ch.kind(), ch.panel(), ch.entityType(), ch.id(), ch.summary()));
            }
            return sb.toString();
        }

        public String toJson() {
            StringBuilder sb = new StringBuilder();
            sb.append("{\n");
            sb.append("  \"identical\": ").append(isIdentical()).append(",\n");
            sb.append("  \"added\": ").append(count(Kind.ADDED)).append(",\n");
            sb.append("  \"removed\": ").append(count(Kind.REMOVED)).append(",\n");
            sb.append("  \"modified\": ").append(count(Kind.MODIFIED)).append(",\n");
            sb.append("  \"changes\": [");
            for (int i = 0; i < changes.size(); i++) {
                Change ch = changes.get(i);
                if (i > 0) {
                    sb.append(',');
                }
                sb.append("\n    {")
                        .append("\"kind\": \"").append(ch.kind()).append("\", ")
                        .append("\"panel\": \"").append(escape(ch.panel())).append("\", ")
                        .append("\"entityType\": \"").append(escape(ch.entityType())).append("\", ")
                        .append("\"id\": ").append(ch.id()).append(", ")
                        .append("\"summary\": \"").append(escape(ch.summary())).append("\"")
                        .append('}');
            }
            if (!changes.isEmpty()) {
                sb.append('\n').append("  ");
            }
            sb.append("]\n}");
            return sb.toString();
        }

        private static String escape(final String s) {
            return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\"");
        }
    }

    public static DiagramDocument loadDiagram(final Path path) throws IOException {
        if (path.toString().toLowerCase(Locale.ROOT).endsWith(".json")) {
            return DiagramJsonCodec.read(path);
        }
        return VLogicBinaryCodec.read(path);
    }

    public static DiffReport diff(final Path basePath, final Path targetPath) throws IOException {
        return diff(loadDiagram(basePath), loadDiagram(targetPath));
    }

    public static DiffReport diff(final DiagramDocument base, final DiagramDocument target) {
        List<Change> out = new ArrayList<>();
        diffPanel("circuit", base.circuit(), target.circuit(), out);
        diffPanel("front", base.front(), target.front(), out);
        diffVariables(base.variables(), target.variables(), out);
        return new DiffReport(out);
    }

    private static void diffPanel(final String panelName, final DiagramPanel base,
            final DiagramPanel target, final List<Change> out) {
        diffNodes(panelName, base.nodes(), target.nodes(), out);
        diffWires(panelName, base.wires(), target.wires(), out);
    }

    private static void diffNodes(final String panelName, final List<DiagramNode> baseList,
            final List<DiagramNode> targetList, final List<Change> out) {
        Map<Integer, DiagramNode> baseNodes = new LinkedHashMap<>();
        for (DiagramNode n : baseList) {
            baseNodes.put(n.identity().id(), n);
        }
        Map<Integer, DiagramNode> targetNodes = new LinkedHashMap<>();
        for (DiagramNode n : targetList) {
            targetNodes.put(n.identity().id(), n);
        }
        for (Map.Entry<Integer, DiagramNode> e : targetNodes.entrySet()) {
            DiagramNode tn = e.getValue();
            DiagramNode bn = baseNodes.get(e.getKey());
            if (bn == null) {
                out.add(new Change(Kind.ADDED, panelName, ENTITY_NODE, tn.identity().id(),
                        tn.identity().className() + " at (" + tn.bounds().x() + "," + tn.bounds().y() + ")"));
            } else if (!bn.equals(tn)) {
                out.add(new Change(Kind.MODIFIED, panelName, ENTITY_NODE, tn.identity().id(),
                        describeNodeChange(bn, tn)));
            }
        }
        for (Map.Entry<Integer, DiagramNode> e : baseNodes.entrySet()) {
            if (!targetNodes.containsKey(e.getKey())) {
                DiagramNode bn = e.getValue();
                out.add(new Change(Kind.REMOVED, panelName, ENTITY_NODE, bn.identity().id(),
                        bn.identity().className()));
            }
        }
    }

    private static void diffWires(final String panelName, final List<DiagramWire> baseList,
            final List<DiagramWire> targetList, final List<Change> out) {
        Map<Integer, DiagramWire> baseWires = new LinkedHashMap<>();
        for (DiagramWire w : baseList) {
            baseWires.put(w.id(), w);
        }
        Map<Integer, DiagramWire> targetWires = new LinkedHashMap<>();
        for (DiagramWire w : targetList) {
            targetWires.put(w.id(), w);
        }
        for (Map.Entry<Integer, DiagramWire> e : targetWires.entrySet()) {
            DiagramWire tw = e.getValue();
            DiagramWire bw = baseWires.get(e.getKey());
            if (bw == null) {
                out.add(new Change(Kind.ADDED, panelName, ENTITY_WIRE, tw.id(),
                        tw.sourceElementId() + ":" + tw.sourcePin() + " -> "
                                + tw.destElementId() + ":" + tw.destPin()));
            } else if (!bw.equals(tw)) {
                out.add(new Change(Kind.MODIFIED, panelName, ENTITY_WIRE, tw.id(),
                        "Re-routed/reconnected wire " + tw.sourceElementId() + ":" + tw.sourcePin()
                                + " -> " + tw.destElementId() + ":" + tw.destPin()));
            }
        }
        for (Map.Entry<Integer, DiagramWire> e : baseWires.entrySet()) {
            if (!targetWires.containsKey(e.getKey())) {
                DiagramWire bw = e.getValue();
                out.add(new Change(Kind.REMOVED, panelName, ENTITY_WIRE, bw.id(),
                        bw.sourceElementId() + ":" + bw.sourcePin() + " -> "
                                + bw.destElementId() + ":" + bw.destPin()));
            }
        }
    }

    private static String describeNodeChange(final DiagramNode bn, final DiagramNode tn) {
        List<String> parts = new ArrayList<>();
        if (!Objects.equals(bn.bounds(), tn.bounds())) {
            parts.add("moved/resized " + bn.bounds().x() + "," + bn.bounds().y()
                    + " -> " + tn.bounds().x() + "," + tn.bounds().y());
        }
        if (!Objects.equals(bn.identity().className(), tn.identity().className())) {
            parts.add("class " + bn.identity().className() + " -> " + tn.identity().className());
        }
        if (!Objects.equals(bn.payloadBase64(), tn.payloadBase64())) {
            parts.add("properties updated");
        }
        if (parts.isEmpty()) {
            parts.add("metadata/display updated");
        }
        return tn.identity().className() + ": " + String.join("; ", parts);
    }

    private static void diffVariables(final List<DiagramVariable> baseVars,
            final List<DiagramVariable> targetVars, final List<Change> out) {
        Map<String, DiagramVariable> baseMap = new LinkedHashMap<>();
        for (DiagramVariable v : baseVars) {
            baseMap.put(v.name(), v);
        }
        Map<String, DiagramVariable> targetMap = new LinkedHashMap<>();
        for (DiagramVariable v : targetVars) {
            targetMap.put(v.name(), v);
        }
        int idx = 0;
        for (Map.Entry<String, DiagramVariable> e : targetMap.entrySet()) {
            DiagramVariable bv = baseMap.get(e.getKey());
            if (bv == null) {
                out.add(new Change(Kind.ADDED, PANEL_VARIABLES, ENTITY_VARIABLE, ++idx, e.getKey()));
            } else if (!bv.equals(e.getValue())) {
                out.add(new Change(Kind.MODIFIED, PANEL_VARIABLES, ENTITY_VARIABLE, ++idx, e.getKey() + " changed"));
            }
        }
        for (String name : baseMap.keySet()) {
            if (!targetMap.containsKey(name)) {
                out.add(new Change(Kind.REMOVED, PANEL_VARIABLES, ENTITY_VARIABLE, ++idx, name));
            }
        }
    }
}
