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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Deterministic, key-sorted, LF-terminated JSON codec for {@code .vlogic.json} diagrams.
 *
 * <p>
 * Because every object key is sorted canonically and indentation is stable, changing a single
 * element position or wire produces a minimal, human-readable Git diff.
 */
public final class DiagramJsonCodec {

    private static final String KEY_SCHEMA_VERSION = "schemaVersion";
    private static final String KEY_METADATA = "metadata";
    private static final String KEY_WINDOW_CONFIG = "windowConfig";
    private static final String KEY_AUTHOR = "author";
    private static final String KEY_VARIABLES = "variables";
    private static final String KEY_CIRCUIT = "circuit";
    private static final String KEY_FRONT = "front";
    private static final String KEY_WIDTH = "width";
    private static final String KEY_HEIGHT = "height";
    private static final String KEY_VISIBLE = "visible";
    private static final String KEY_COUNT = "count";
    private static final String KEY_CAPTION = "caption";
    private static final String KEY_VERSION = "version";
    private static final String KEY_NODES = "nodes";
    private static final String KEY_WIRES = "wires";
    private static final String KEY_POINTS = "points";
    private static final String KEY_PROPERTIES = "properties";
    private static final String KEY_BACKGROUND = "background";
    private static final String KEY_ELEMENT_ID = "elementId";
    private static final String KEY_PROPERTY_INDEX = "propertyIndex";
    private static final String KEY_IDENTITY = "identity";
    private static final String KEY_LINKS = "links";
    private static final String KEY_PINS = "pins";
    private static final String KEY_BOUNDS = "bounds";
    private static final String KEY_DISPLAY = "display";
    private static final String KEY_PAYLOAD = "payloadBase64";
    private static final String KEY_FLAGS = "flags";
    private static final String KEY_POSITION = "position";

    private DiagramJsonCodec() {}

    public static String toJson(final DiagramDocument doc) {
        Map<String, Object> root = new TreeMap<>();
        root.put(KEY_SCHEMA_VERSION, doc.schemaVersion());
        root.put(KEY_METADATA, encodeMetadata(doc.metadata()));
        root.put(KEY_WINDOW_CONFIG, encodeWindowConfig(doc.windowConfig()));
        root.put(KEY_AUTHOR, encodeAuthor(doc.author()));
        root.put(KEY_VARIABLES, encodeVariables(doc.variables()));
        root.put(KEY_CIRCUIT, encodePanel(doc.circuit()));
        root.put(KEY_FRONT, encodePanel(doc.front()));
        StringBuilder sb = new StringBuilder(1024);
        writeCanonicalJson(root, 0, sb);
        sb.append('\n');
        return sb.toString();
    }

    public static DiagramDocument fromJson(final String json) throws IOException {
        try {
            JSONObject root = new JSONObject(json);
            int schema = root.optInt(KEY_SCHEMA_VERSION, DiagramDocument.CURRENT_SCHEMA_VERSION);
            return new DiagramDocument(
                    schema,
                    decodeMetadata(root.getJSONObject(KEY_METADATA)),
                    decodeWindowConfig(root.getJSONObject(KEY_WINDOW_CONFIG)),
                    decodeAuthor(root.getJSONObject(KEY_AUTHOR)),
                    decodeVariables(root.optJSONArray(KEY_VARIABLES)),
                    decodePanel(root.getJSONObject(KEY_CIRCUIT)),
                    decodePanel(root.getJSONObject(KEY_FRONT)));
        } catch (JSONException ex) {
            throw new IOException("Malformed .vlogic.json document: " + ex.getMessage(), ex);
        }
    }

    public static void write(final DiagramDocument doc, final Path file) throws IOException {
        String content = toJson(doc);
        Path parent = file.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Path temp = Files.createTempFile(parent != null ? parent : Path.of("."), "vlogic-json-", ".tmp");
        try {
            Files.writeString(temp, content, StandardCharsets.UTF_8);
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    public static DiagramDocument read(final Path file) throws IOException {
        return fromJson(Files.readString(file, StandardCharsets.UTF_8));
    }

    private static Map<String, Object> encodeMetadata(final DiagramDocument.Metadata m) {
        Map<String, Object> map = new TreeMap<>();
        map.put("fileVersion", m.fileVersion());
        map.put("passwordHash", m.passwordHash());
        map.put("mode", m.mode());
        map.put(KEY_CAPTION, m.caption());
        map.put("iconBase64", m.iconBase64());
        map.put("elementName", m.elementName());
        return map;
    }

    private static DiagramDocument.Metadata decodeMetadata(final JSONObject o) {
        return new DiagramDocument.Metadata(
                o.optString("fileVersion", "3.13"),
                o.optString("passwordHash", ""),
                o.optInt("mode", 0),
                o.optString(KEY_CAPTION, ""),
                o.optString("iconBase64", ""),
                o.optString("elementName", ""));
    }

    private static Map<String, Object> encodeWindowConfig(final DiagramDocument.WindowConfig w) {
        Map<String, Object> flags = new TreeMap<>();
        flags.put("showToolbar", w.flags().showToolbar());
        flags.put("undecorated", w.flags().undecorated());
        flags.put("alwaysOnTop", w.flags().alwaysOnTop());

        Map<String, Object> pos = new TreeMap<>();
        pos.put("index", w.position().index());
        pos.put("customX", w.position().customX());
        pos.put("customY", w.position().customY());

        Map<String, Object> map = new TreeMap<>();
        map.put("circuitTitle", w.circuitTitle());
        map.put("frontTitle", w.frontTitle());
        map.put("elementWidth", w.elementWidth());
        map.put("elementHeight", w.elementHeight());
        map.put(KEY_FLAGS, flags);
        map.put(KEY_POSITION, pos);
        return map;
    }

    private static DiagramDocument.WindowConfig decodeWindowConfig(final JSONObject o) {
        JSONObject flags = o.optJSONObject(KEY_FLAGS);
        JSONObject pos = o.optJSONObject(KEY_POSITION);
        return new DiagramDocument.WindowConfig(
                o.optString("circuitTitle", ""),
                o.optString("frontTitle", ""),
                o.optInt("elementWidth", 50),
                o.optInt("elementHeight", 50),
                new DiagramDocument.WindowFlags(
                        flags != null && flags.optBoolean("showToolbar", false),
                        flags != null && flags.optBoolean("undecorated", false),
                        flags != null && flags.optBoolean("alwaysOnTop", false)),
                new DiagramDocument.WindowPosition(
                        pos == null ? 0 : pos.optInt("index", 0),
                        pos == null ? 0 : pos.optInt("customX", 0),
                        pos == null ? 0 : pos.optInt("customY", 0)));
    }

    private static Map<String, Object> encodeAuthor(final DiagramDocument.AuthorInfo a) {
        Map<String, Object> map = new TreeMap<>();
        map.put("title", a.title());
        map.put(KEY_VERSION, a.version());
        map.put("name", a.name());
        map.put("email", a.email());
        map.put("url", a.url());
        return map;
    }

    private static DiagramDocument.AuthorInfo decodeAuthor(final JSONObject o) {
        return new DiagramDocument.AuthorInfo(
                o.optString("title", ""),
                o.optString(KEY_VERSION, ""),
                o.optString("name", ""),
                o.optString("email", ""),
                o.optString("url", ""));
    }

    private static List<Map<String, Object>> encodeVariables(final List<DiagramVariable> vars) {
        List<Map<String, Object>> list = new ArrayList<>(vars.size());
        for (DiagramVariable v : vars) {
            Map<String, Object> map = new TreeMap<>();
            map.put("name", v.name());
            map.put("dataType", v.dataType());
            map.put("size1", v.size1());
            map.put("size2", v.size2());
            list.add(map);
        }
        return list;
    }

    private static List<DiagramVariable> decodeVariables(final JSONArray arr) {
        if (arr == null) {
            return List.of();
        }
        List<DiagramVariable> list = new ArrayList<>(arr.length());
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.getJSONObject(i);
            list.add(new DiagramVariable(
                    o.optString("name", ""),
                    o.optInt("dataType", 0),
                    o.optInt("size1", 0),
                    o.optInt("size2", 0)));
        }
        return list;
    }

    private static Map<String, Object> encodePanel(final DiagramPanel panel) {
        Map<String, Object> bg = new TreeMap<>();
        bg.put("r", panel.background().red());
        bg.put("g", panel.background().green());
        bg.put("b", panel.background().blue());

        List<Map<String, Object>> props = new ArrayList<>(panel.properties().size());
        for (DiagramPanel.PanelPropertyRef ref : panel.properties()) {
            Map<String, Object> m = new TreeMap<>();
            m.put(KEY_ELEMENT_ID, ref.elementId());
            m.put(KEY_PROPERTY_INDEX, ref.propertyIndex());
            props.add(m);
        }

        List<Map<String, Object>> nodes = new ArrayList<>(panel.nodes().size());
        for (DiagramNode node : panel.nodes()) {
            nodes.add(encodeNode(node));
        }

        List<Map<String, Object>> wires = new ArrayList<>(panel.wires().size());
        for (DiagramWire wire : panel.wires()) {
            wires.add(encodeWire(wire));
        }

        Map<String, Object> map = new TreeMap<>();
        map.put(KEY_WIDTH, panel.width());
        map.put(KEY_HEIGHT, panel.height());
        map.put(KEY_BACKGROUND, bg);
        map.put(KEY_PROPERTIES, props);
        map.put(KEY_NODES, nodes);
        map.put(KEY_WIRES, wires);
        return map;
    }

    private static DiagramPanel decodePanel(final JSONObject o) {
        JSONObject bgObj = o.getJSONObject(KEY_BACKGROUND);
        DiagramPanel.RgbColor bg = new DiagramPanel.RgbColor(
                bgObj.optInt("r", 255), bgObj.optInt("g", 255), bgObj.optInt("b", 255));

        List<DiagramPanel.PanelPropertyRef> props = new ArrayList<>();
        JSONArray propArr = o.optJSONArray(KEY_PROPERTIES);
        if (propArr != null) {
            for (int i = 0; i < propArr.length(); i++) {
                JSONObject p = propArr.getJSONObject(i);
                props.add(new DiagramPanel.PanelPropertyRef(p.getInt(KEY_ELEMENT_ID), p.getInt(KEY_PROPERTY_INDEX)));
            }
        }

        List<DiagramNode> nodes = new ArrayList<>();
        JSONArray nodeArr = o.optJSONArray(KEY_NODES);
        if (nodeArr != null) {
            for (int i = 0; i < nodeArr.length(); i++) {
                nodes.add(decodeNode(nodeArr.getJSONObject(i)));
            }
        }

        List<DiagramWire> wires = new ArrayList<>();
        JSONArray wireArr = o.optJSONArray(KEY_WIRES);
        if (wireArr != null) {
            for (int i = 0; i < wireArr.length(); i++) {
                wires.add(decodeWire(wireArr.getJSONObject(i)));
            }
        }
        return new DiagramPanel(o.getInt(KEY_WIDTH), o.getInt(KEY_HEIGHT), bg, props, nodes, wires);
    }

    private static Map<String, Object> encodeNode(final DiagramNode n) {
        Map<String, Object> identity = new TreeMap<>();
        identity.put("id", n.identity().id());
        identity.put("nameId", n.identity().nameId());
        identity.put("classPath", n.identity().classPath());
        identity.put("className", n.identity().className());
        identity.put("definitionPath", n.identity().definitionPath());
        identity.put("mainPath", n.identity().mainPath());
        identity.put("binPath", n.identity().binPath());

        Map<String, Object> links = new TreeMap<>();
        links.put("circuitElementId", n.links().circuitElementId());
        links.put("panelElementId", n.links().panelElementId());
        links.put("destWireId", n.links().destWireId());

        Map<String, Object> pins = new TreeMap<>();
        pins.put("top", encodePinSide(n.pins().top()));
        pins.put("right", encodePinSide(n.pins().right()));
        pins.put("bottom", encodePinSide(n.pins().bottom()));
        pins.put("left", encodePinSide(n.pins().left()));

        Map<String, Object> bounds = new TreeMap<>();
        bounds.put("x", n.bounds().x());
        bounds.put("y", n.bounds().y());
        bounds.put(KEY_WIDTH, n.bounds().width());
        bounds.put(KEY_HEIGHT, n.bounds().height());

        Map<String, Object> display = new TreeMap<>();
        display.put(KEY_CAPTION, n.display().caption());
        display.put("captionVisible", n.display().captionVisible());
        display.put("visibleWhenRun", n.display().visibleWhenRun());
        display.put("internName", n.display().internName());
        display.put("description", n.display().description());
        display.put(KEY_VISIBLE, n.display().visible());

        Map<String, Object> map = new TreeMap<>();
        map.put(KEY_IDENTITY, identity);
        map.put(KEY_LINKS, links);
        map.put(KEY_PINS, pins);
        map.put(KEY_BOUNDS, bounds);
        map.put(KEY_DISPLAY, display);
        if (n.payloadBase64() != null && !n.payloadBase64().isEmpty()) {
            map.put(KEY_PAYLOAD, n.payloadBase64());
        }
        return map;
    }

    private static Map<String, Object> encodePinSide(final DiagramNode.PinSide side) {
        Map<String, Object> map = new TreeMap<>();
        map.put(KEY_VISIBLE, side.visible());
        map.put(KEY_COUNT, side.count());
        return map;
    }

    private static DiagramNode decodeNode(final JSONObject o) {
        JSONObject id = o.getJSONObject(KEY_IDENTITY);
        JSONObject lk = o.getJSONObject(KEY_LINKS);
        JSONObject pins = o.getJSONObject(KEY_PINS);
        JSONObject b = o.getJSONObject(KEY_BOUNDS);
        JSONObject d = o.getJSONObject(KEY_DISPLAY);

        return new DiagramNode(
                new DiagramNode.Identity(
                        id.getInt("id"),
                        id.optInt("nameId", 0),
                        id.optString("classPath", ""),
                        id.optString("className", ""),
                        id.optString("definitionPath", ""),
                        id.optString("mainPath", ""),
                        id.optString("binPath", "")),
                new DiagramNode.Links(
                        lk.optInt("circuitElementId", -1),
                        lk.optInt("panelElementId", -1),
                        lk.optInt("destWireId", -1)),
                new DiagramNode.PinLayout(
                        decodePinSide(pins.getJSONObject("top")),
                        decodePinSide(pins.getJSONObject("right")),
                        decodePinSide(pins.getJSONObject("bottom")),
                        decodePinSide(pins.getJSONObject("left"))),
                new DiagramNode.Bounds(b.getInt("x"), b.getInt("y"), b.getInt(KEY_WIDTH), b.getInt(KEY_HEIGHT)),
                new DiagramNode.Display(
                        d.optString(KEY_CAPTION, ""),
                        d.optBoolean("captionVisible", false),
                        d.optBoolean("visibleWhenRun", true),
                        d.optString("internName", ""),
                        d.optString("description", ""),
                        d.optBoolean(KEY_VISIBLE, true)),
                o.optString(KEY_PAYLOAD, ""));
    }

    private static DiagramNode.PinSide decodePinSide(final JSONObject o) {
        return new DiagramNode.PinSide(o.optBoolean(KEY_VISIBLE, false), o.optInt(KEY_COUNT, 0));
    }

    private static Map<String, Object> encodeWire(final DiagramWire w) {
        List<Map<String, Object>> pts = new ArrayList<>(w.points().size());
        for (DiagramPoint pt : w.points()) {
            Map<String, Object> m = new TreeMap<>();
            m.put("x", pt.x());
            m.put("y", pt.y());
            pts.add(m);
        }
        Map<String, Object> map = new TreeMap<>();
        map.put("id", w.id());
        map.put("sourceElementId", w.sourceElementId());
        map.put("sourcePin", w.sourcePin());
        map.put("destElementId", w.destElementId());
        map.put("destPin", w.destPin());
        map.put(KEY_POINTS, pts);
        return map;
    }

    private static DiagramWire decodeWire(final JSONObject o) {
        JSONArray ptArr = o.optJSONArray(KEY_POINTS);
        List<DiagramPoint> pts = new ArrayList<>();
        if (ptArr != null) {
            for (int i = 0; i < ptArr.length(); i++) {
                JSONObject p = ptArr.getJSONObject(i);
                pts.add(new DiagramPoint(p.getInt("x"), p.getInt("y")));
            }
        }
        return new DiagramWire(
                o.getInt("id"),
                o.getInt("sourceElementId"),
                o.getInt("sourcePin"),
                o.getInt("destElementId"),
                o.getInt("destPin"),
                pts);
    }

    @SuppressWarnings("unchecked")
    private static void writeCanonicalJson(final Object value, final int indent, final StringBuilder sb) {
        if (value == null) {
            sb.append("null");
        } else if (value instanceof String) {
            sb.append(JSONObject.quote((String) value));
        } else if (value instanceof Number || value instanceof Boolean) {
            sb.append(value);
        } else if (value instanceof Map<?, ?>) {
            writeCanonicalMap((Map<String, Object>) value, indent, sb);
        } else if (value instanceof List<?>) {
            writeCanonicalList((List<?>) value, indent, sb);
        } else {
            sb.append(JSONObject.quote(value.toString()));
        }
    }

    private static void writeCanonicalMap(final Map<String, Object> map, final int indent, final StringBuilder sb) {
        if (map.isEmpty()) {
            sb.append("{}");
            return;
        }
        sb.append("{\n");
        int count = 0;
        for (Map.Entry<String, Object> entry : map.entrySet()) {
            if (count++ > 0) {
                sb.append(",\n");
            }
            appendIndent(sb, indent + 2);
            sb.append(JSONObject.quote(entry.getKey())).append(": ");
            writeCanonicalJson(entry.getValue(), indent + 2, sb);
        }
        sb.append('\n');
        appendIndent(sb, indent);
        sb.append('}');
    }

    private static void writeCanonicalList(final List<?> list, final int indent, final StringBuilder sb) {
        if (list.isEmpty()) {
            sb.append("[]");
            return;
        }
        sb.append("[\n");
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) {
                sb.append(",\n");
            }
            appendIndent(sb, indent + 2);
            writeCanonicalJson(list.get(i), indent + 2, sb);
        }
        sb.append('\n');
        appendIndent(sb, indent);
        sb.append(']');
    }

    private static void appendIndent(final StringBuilder sb, final int spaces) {
        for (int i = 0; i < spaces; i++) {
            sb.append(' ');
        }
    }
}
