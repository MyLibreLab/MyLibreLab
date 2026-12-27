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

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.json.JSONArray;
import org.json.JSONObject;

import com.github.mylibrelab.model.DiagramDocument;
import com.github.mylibrelab.model.DiagramNode;
import com.github.mylibrelab.model.DiagramPanel;
import com.github.mylibrelab.model.DiagramWire;

/**
 * Static diagram / VI analyzer operating on the Swing-free {@link DiagramDocument} model.
 *
 * <p>
 * Checks structural integrity, undelayed feedback cycles, disconnected elements, deprecated
 * elements, and excessive fan-out hubs for both in-IDE diagnostics and headless CI gates.
 */
public final class DiagramAnalyzer {

    public static final int HIGH_FANOUT_THRESHOLD = 8;

    private static final String PANEL_CIRCUIT = "Circuit";
    private static final String PANEL_FRONT = "Front";

    private static final List<String> PACE_KEYWORDS = List.of(
            "delay", "timer", "clock", "sleep", "trigger", "memory", "latch", "flip", "counter", "takt");
    private static final List<String> PASSIVE_KEYWORDS = List.of(
            "dekor", "decor", "label", "text", "rect", "line", "ellipse", "image", "#pin", "node", "splitter");

    private DiagramAnalyzer() {}

    public enum Severity {
        ERROR,
        WARNING,
        INFO
    }

    public record AnalysisFinding(
            Severity severity,
            String ruleId,
            String panel,
            int elementId,
            String elementName,
            String message) {}

    public record AnalysisReport(
            int totalNodes,
            int totalWires,
            int cycleCount,
            List<AnalysisFinding> findings) {

        public AnalysisReport {
            findings = List.copyOf(findings);
        }

        public long errorCount() {
            return findings.stream().filter(f -> f.severity() == Severity.ERROR).count();
        }

        public long warningCount() {
            return findings.stream().filter(f -> f.severity() == Severity.WARNING).count();
        }

        public long infoCount() {
            return findings.stream().filter(f -> f.severity() == Severity.INFO).count();
        }

        public String toTextSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("Diagram Analysis: ")
                    .append(totalNodes).append(" elements, ")
                    .append(totalWires).append(" wires, ")
                    .append(cycleCount).append(" cycle(s) | ")
                    .append(errorCount()).append(" error(s), ")
                    .append(warningCount()).append(" warning(s), ")
                    .append(infoCount()).append(" info\n");
            for (AnalysisFinding f : findings) {
                sb.append("  [").append(f.severity()).append("] ")
                        .append(f.ruleId()).append(" (").append(f.panel()).append(" #")
                        .append(f.elementId()).append(' ').append(f.elementName()).append("): ")
                        .append(f.message()).append('\n');
            }
            return sb.toString();
        }

        public String toJson() {
            JSONObject root = new JSONObject();
            root.put("totalNodes", totalNodes);
            root.put("totalWires", totalWires);
            root.put("cycleCount", cycleCount);
            root.put("errors", errorCount());
            root.put("warnings", warningCount());
            root.put("info", infoCount());
            JSONArray arr = new JSONArray();
            for (AnalysisFinding f : findings) {
                JSONObject item = new JSONObject();
                item.put("severity", f.severity().name());
                item.put("ruleId", f.ruleId());
                item.put("panel", f.panel());
                item.put("elementId", f.elementId());
                item.put("elementName", f.elementName());
                item.put("message", f.message());
                arr.put(item);
            }
            root.put("findings", arr);
            return root.toString(2);
        }
    }

    public static AnalysisReport analyze(final DiagramDocument doc) {
        List<AnalysisFinding> findings = new ArrayList<>();
        DiagramPanel circuit = doc.circuit();
        DiagramPanel front = doc.front();

        int circuitNodes = circuit == null ? 0 : circuit.nodes().size();
        int frontNodes = front == null ? 0 : front.nodes().size();
        int circuitWires = circuit == null ? 0 : circuit.wires().size();
        int frontWires = front == null ? 0 : front.wires().size();

        int cycleCount = 0;
        if (circuit != null) {
            cycleCount = analyzePanel(PANEL_CIRCUIT, circuit, true, findings);
        }
        if (front != null) {
            analyzePanel(PANEL_FRONT, front, false, findings);
        }

        if (circuitNodes == 0) {
            findings.add(new AnalysisFinding(
                    Severity.INFO, "MLL007", PANEL_CIRCUIT, -1, PANEL_CIRCUIT,
                    "Circuit panel contains no elements."));
        }

        return new AnalysisReport(circuitNodes + frontNodes, circuitWires + frontWires, cycleCount, findings);
    }

    private static int analyzePanel(final String panelName, final DiagramPanel panel,
            final boolean isCircuit, final List<AnalysisFinding> findings) {
        Map<Integer, DiagramNode> byId = new LinkedHashMap<>();
        Map<Integer, List<Integer>> adjacency = new HashMap<>();
        Map<Integer, Integer> inDegree = new HashMap<>();
        Map<Integer, Integer> outDegree = new HashMap<>();

        indexPanelNodes(panelName, panel, byId, adjacency, inDegree, outDegree, findings);
        wirePanelEdges(panelName, panel, byId, adjacency, inDegree, outDegree, findings);

        if (!isCircuit) {
            return 0;
        }
        checkCircuitNodeDegrees(panelName, panel, inDegree, outDegree, findings);
        return checkFeedbackCycles(panelName, byId, adjacency, findings);
    }

    private static void indexPanelNodes(final String panelName, final DiagramPanel panel,
            final Map<Integer, DiagramNode> byId, final Map<Integer, List<Integer>> adjacency,
            final Map<Integer, Integer> inDegree, final Map<Integer, Integer> outDegree,
            final List<AnalysisFinding> findings) {
        for (DiagramNode node : panel.nodes()) {
            int nodeId = node.identity().id();
            String label = nodeDisplayName(node);
            if (byId.containsKey(nodeId)) {
                findings.add(new AnalysisFinding(
                        Severity.ERROR, "MLL002", panelName, nodeId, label,
                        "Duplicate element ID " + nodeId + " detected in " + panelName + " panel."));
            }
            byId.put(nodeId, node);
            adjacency.computeIfAbsent(nodeId, k -> new ArrayList<>());
            inDegree.putIfAbsent(nodeId, 0);
            outDegree.putIfAbsent(nodeId, 0);

            if (isDeprecatedNode(node)) {
                findings.add(new AnalysisFinding(
                        Severity.WARNING, "MLL005", panelName, nodeId, label,
                        "Uses legacy/deprecated element '" + label
                                + "'. Consider replacing with its modern counterpart."));
            }
        }
    }

    private static void wirePanelEdges(final String panelName, final DiagramPanel panel,
            final Map<Integer, DiagramNode> byId, final Map<Integer, List<Integer>> adjacency,
            final Map<Integer, Integer> inDegree, final Map<Integer, Integer> outDegree,
            final List<AnalysisFinding> findings) {
        for (DiagramWire wire : panel.wires()) {
            boolean srcExists = byId.containsKey(wire.sourceElementId());
            boolean dstExists = byId.containsKey(wire.destElementId());
            if (!srcExists || !dstExists) {
                findings.add(new AnalysisFinding(
                        Severity.ERROR, "MLL001", panelName, wire.id(), "Wire#" + wire.id(),
                        "Wire references missing endpoint (source=" + wire.sourceElementId()
                                + ", dest=" + wire.destElementId() + ")."));
            } else {
                adjacency.get(wire.sourceElementId()).add(wire.destElementId());
                outDegree.merge(wire.sourceElementId(), 1, Integer::sum);
                inDegree.merge(wire.destElementId(), 1, Integer::sum);
            }
        }
    }

    private static void checkCircuitNodeDegrees(final String panelName, final DiagramPanel panel,
            final Map<Integer, Integer> inDegree, final Map<Integer, Integer> outDegree,
            final List<AnalysisFinding> findings) {
        for (DiagramNode node : panel.nodes()) {
            int nodeId = node.identity().id();
            int in = inDegree.getOrDefault(nodeId, 0);
            int out = outDegree.getOrDefault(nodeId, 0);
            String label = nodeDisplayName(node);
            if (in == 0 && out == 0 && !isPassiveElement(node)) {
                findings.add(new AnalysisFinding(
                        Severity.WARNING, "MLL004", panelName, nodeId, label,
                        "Circuit element is completely disconnected (0 input and 0 output wires)."));
            }
            if (out > HIGH_FANOUT_THRESHOLD) {
                findings.add(new AnalysisFinding(
                        Severity.INFO, "MLL006", panelName, nodeId, label,
                        "High fan-out (" + out + " outgoing wires). Consider grouping or extracting a Sub-VM."));
            }
        }
    }

    private static int checkFeedbackCycles(final String panelName, final Map<Integer, DiagramNode> byId,
            final Map<Integer, List<Integer>> adjacency, final List<AnalysisFinding> findings) {
        List<List<Integer>> cycles = findStronglyConnectedCycles(adjacency);
        for (List<Integer> scc : cycles) {
            boolean hasPacer = scc.stream().anyMatch(id -> isPacingElement(byId.get(id)));
            if (!hasPacer) {
                int anchorId = scc.get(0);
                String anchorName = nodeDisplayName(byId.get(anchorId));
                findings.add(new AnalysisFinding(
                        Severity.WARNING, "MLL003", panelName, anchorId, anchorName,
                        "Feedback loop across " + scc.size()
                                + " element(s) has no Delay/Timer/Memory pacer and may saturate the event queue."));
            }
        }
        return cycles.size();
    }

    private static List<List<Integer>> findStronglyConnectedCycles(final Map<Integer, List<Integer>> adjacency) {
        TarjanState state = new TarjanState(adjacency);
        for (Integer node : adjacency.keySet()) {
            if (!state.indexMap.containsKey(node)) {
                state.strongConnect(node);
            }
        }
        return state.cycles;
    }

    private static final class TarjanState {
        final Map<Integer, List<Integer>> adjacency;
        final Map<Integer, Integer> indexMap = new HashMap<>();
        final Map<Integer, Integer> lowlink = new HashMap<>();
        final Set<Integer> onStack = new HashSet<>();
        final Deque<Integer> stack = new ArrayDeque<>();
        final List<List<Integer>> cycles = new ArrayList<>();
        int nextIndex = 0;

        TarjanState(final Map<Integer, List<Integer>> adjacency) {
            this.adjacency = adjacency;
        }

        void strongConnect(final int v) {
            indexMap.put(v, nextIndex);
            lowlink.put(v, nextIndex);
            nextIndex++;
            stack.push(v);
            onStack.add(v);

            boolean selfLoop = false;
            for (int w : adjacency.getOrDefault(v, List.of())) {
                if (w == v) {
                    selfLoop = true;
                }
                if (!indexMap.containsKey(w)) {
                    strongConnect(w);
                    lowlink.put(v, Math.min(lowlink.get(v), lowlink.get(w)));
                } else if (onStack.contains(w)) {
                    lowlink.put(v, Math.min(lowlink.get(v), indexMap.get(w)));
                }
            }

            if (lowlink.get(v).equals(indexMap.get(v))) {
                List<Integer> component = new ArrayList<>();
                int w;
                do {
                    w = stack.pop();
                    onStack.remove(w);
                    component.add(w);
                } while (w != v);

                if (component.size() > 1 || selfLoop) {
                    cycles.add(component);
                }
            }
        }
    }

    private static String nodeDisplayName(final DiagramNode node) {
        if (node == null) {
            return "Unknown";
        }
        if (node.display() != null && node.display().caption() != null && !node.display().caption().isBlank()) {
            return node.display().caption();
        }
        if (node.display() != null && node.display().internName() != null && !node.display().internName().isBlank()) {
            return node.display().internName();
        }
        if (node.identity() != null && node.identity().className() != null && !node.identity().className().isBlank()) {
            return node.identity().className();
        }
        int id = node.identity() == null ? -1 : node.identity().id();
        return "Element#" + id;
    }

    private static boolean isDeprecatedNode(final DiagramNode node) {
        String combined = combinedNodeText(node);
        return combined.contains("(old)") || combined.contains("_old");
    }

    private static boolean isPacingElement(final DiagramNode node) {
        String combined = combinedNodeText(node);
        for (String kw : PACE_KEYWORDS) {
            if (combined.contains(kw)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isPassiveElement(final DiagramNode node) {
        String combined = combinedNodeText(node);
        for (String kw : PASSIVE_KEYWORDS) {
            if (combined.contains(kw)) {
                return true;
            }
        }
        return false;
    }

    private static String combinedNodeText(final DiagramNode node) {
        if (node == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        if (node.display() != null) {
            if (node.display().caption() != null) {
                sb.append(node.display().caption()).append(' ');
            }
            if (node.display().internName() != null) {
                sb.append(node.display().internName()).append(' ');
            }
        }
        if (node.identity() != null) {
            if (node.identity().mainPath() != null) {
                sb.append(node.identity().mainPath()).append(' ');
            }
            if (node.identity().className() != null) {
                sb.append(node.identity().className()).append(' ');
            }
            if (node.identity().definitionPath() != null) {
                sb.append(node.identity().definitionPath());
            }
        }
        return sb.toString().toLowerCase(Locale.ROOT);
    }
}
