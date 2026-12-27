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

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/**
 * Pure-Java, Swing-free lossless codec for MyLibreLab's legacy binary {@code .vlogic}
 * SimpleFileSystem format.
 */
public final class VLogicBinaryCodec {

    private static final String CANONICAL_FILE_VERSION = "3.13";
    private static final long HEADER_PLACEHOLDER = 123479L;

    private VLogicBinaryCodec() {}

    private static final class ArchiveEntry {
        final String name;
        final byte[] bytes;

        ArchiveEntry(final String name, final byte[] bytes) {
            this.name = name;
            this.bytes = bytes;
        }

        String name() {
            return name;
        }

        byte[] bytes() {
            return bytes;
        }
    }

    /**
     * Reads a legacy binary {@code .vlogic} file into an immutable {@link DiagramDocument}.
     */
    public static DiagramDocument read(final Path file) throws IOException {
        byte[] raw = Files.readAllBytes(file);
        List<ArchiveEntry> entries = readArchive(raw);
        if (entries.size() < 3) {
            throw new IOException("Invalid .vlogic archive (expected >= 3 entries, got " + entries.size() + ")");
        }
        int[] cursor = {0};
        PropertiesData props = parseProperties(entries.get(cursor[0]++).bytes());
        double verNum = parseVersionNumber(props.metadata.fileVersion());
        DiagramPanel circuit = parsePanel(entries, cursor, verNum);
        DiagramPanel front = parsePanel(entries, cursor, verNum);
        return new DiagramDocument(
                DiagramDocument.CURRENT_SCHEMA_VERSION,
                props.metadata,
                props.windowConfig,
                props.author,
                props.variables,
                circuit,
                front);
    }

    /**
     * Writes a {@link DiagramDocument} to a canonical v3.13 binary {@code .vlogic} file atomically.
     */
    public static void write(final DiagramDocument doc, final Path file) throws IOException {
        List<ArchiveEntry> entries = new ArrayList<>();
        entries.add(new ArchiveEntry("Properties", encodeProperties(doc)));
        appendPanelEntries(entries, "CircuitPanel", doc.circuit());
        appendPanelEntries(entries, "FrontPanel", doc.front());

        byte[] archive = writeArchive(entries);
        Path parent = file.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Path temp = Files.createTempFile(parent != null ? parent : Path.of("."), "vlogic-", ".tmp");
        try {
            Files.write(temp, archive);
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private record PropertiesData(
            DiagramDocument.Metadata metadata,
            DiagramDocument.WindowConfig windowConfig,
            DiagramDocument.AuthorInfo author,
            List<DiagramVariable> variables) {}

    private static PropertiesData parseProperties(final byte[] bytes) throws IOException {
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes))) {
            String ver = in.readUTF();
            double verNum = parseVersionNumber(ver);
            if (Math.abs(verNum - 3.13) < 1e-6) {
                return parseProperties313(in, ver);
            }
            return parsePropertiesLegacy(in, ver, verNum);
        }
    }

    private static PropertiesData parseProperties313(final DataInputStream in, final String ver) throws IOException {
        String password = in.readUTF();
        int mode = in.readInt();
        String caption = in.readUTF();
        String iconBase64 = readImageBytesBase64(in);
        String circuitTitle = in.readUTF();
        String frontTitle = in.readUTF();
        int elemW = in.readInt();
        int elemH = in.readInt();
        String elemName = in.readUTF();
        boolean showToolbar = in.readBoolean();
        boolean undecorated = in.readBoolean();
        boolean alwaysOnTop = in.readBoolean();
        int winPosIndex = in.readInt();
        int customX = in.readInt();
        int customY = in.readInt();
        String title = in.readUTF();
        String version = in.readUTF();
        String authorName = in.readUTF();
        String authorEmail = in.readUTF();
        String authorUrl = in.readUTF();
        List<DiagramVariable> vars = readVariables(in, true);

        return new PropertiesData(
                new DiagramDocument.Metadata(ver, password, mode, caption, iconBase64, elemName),
                new DiagramDocument.WindowConfig(circuitTitle, frontTitle, elemW, elemH,
                        new DiagramDocument.WindowFlags(showToolbar, undecorated, alwaysOnTop),
                        new DiagramDocument.WindowPosition(winPosIndex, customX, customY)),
                new DiagramDocument.AuthorInfo(title, version, authorName, authorEmail, authorUrl),
                vars);
    }

    private static PropertiesData parsePropertiesLegacy(final DataInputStream in, final String ver,
            final double verNum) throws IOException {
        String password = verNum >= 3.12 ? in.readUTF() : "";
        int mode = verNum >= 3.04 ? in.readInt() : 0;
        String caption = in.readUTF();
        String iconBase64 = verNum >= 3.06 ? readImageBytesBase64(in) : "";
        String circuitTitle = in.readUTF();
        String frontTitle = in.readUTF();
        int elemW = in.readInt();
        int elemH = in.readInt();
        String elemName = in.readUTF();
        boolean showToolbar = verNum >= 3.11 && in.readBoolean();
        String title = in.readUTF();
        String version = in.readUTF();
        String authorName = in.readUTF();
        String authorEmail = in.readUTF();
        String authorUrl = in.readUTF();
        List<DiagramVariable> vars = verNum >= 3.07 ? readVariables(in, verNum >= 3.84) : List.of();

        return new PropertiesData(
                new DiagramDocument.Metadata(ver, password, mode, caption, iconBase64, elemName),
                new DiagramDocument.WindowConfig(circuitTitle, frontTitle, elemW, elemH,
                        new DiagramDocument.WindowFlags(showToolbar, false, false),
                        new DiagramDocument.WindowPosition(0, 0, 0)),
                new DiagramDocument.AuthorInfo(title, version, authorName, authorEmail, authorUrl),
                vars);
    }

    private static List<DiagramVariable> readVariables(final DataInputStream in, final boolean hasSizes)
            throws IOException {
        int count = in.readInt();
        List<DiagramVariable> vars = new ArrayList<>(Math.max(0, count));
        for (int i = 0; i < count; i++) {
            String name = in.readUTF();
            int dt = in.readInt();
            int s1 = hasSizes ? in.readInt() : 0;
            int s2 = hasSizes ? in.readInt() : 0;
            vars.add(new DiagramVariable(name, dt, s1, s2));
        }
        return vars;
    }

    private static String readImageBytesBase64(final DataInputStream in) throws IOException {
        int size = in.readInt();
        if (size <= 0) {
            return "";
        }
        byte[] img = in.readNBytes(size);
        return Base64.getEncoder().encodeToString(img);
    }

    private static byte[] encodeProperties(final DiagramDocument doc) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(baos)) {
            DiagramDocument.Metadata m = doc.metadata();
            DiagramDocument.WindowConfig w = doc.windowConfig();
            DiagramDocument.AuthorInfo a = doc.author();
            out.writeUTF(CANONICAL_FILE_VERSION);
            out.writeUTF(safe(m.passwordHash()));
            out.writeInt(m.mode());
            out.writeUTF(safe(m.caption()));
            writeImageBytesBase64(out, m.iconBase64());
            out.writeUTF(safe(w.circuitTitle()));
            out.writeUTF(safe(w.frontTitle()));
            out.writeInt(w.elementWidth());
            out.writeInt(w.elementHeight());
            out.writeUTF(safe(m.elementName()));
            out.writeBoolean(w.flags().showToolbar());
            out.writeBoolean(w.flags().undecorated());
            out.writeBoolean(w.flags().alwaysOnTop());
            out.writeInt(w.position().index());
            out.writeInt(w.position().customX());
            out.writeInt(w.position().customY());
            out.writeUTF(safe(a.title()));
            out.writeUTF(safe(a.version()));
            out.writeUTF(safe(a.name()));
            out.writeUTF(safe(a.email()));
            out.writeUTF(safe(a.url()));
            out.writeInt(doc.variables().size());
            for (DiagramVariable v : doc.variables()) {
                out.writeUTF(safe(v.name()));
                out.writeInt(v.dataType());
                out.writeInt(v.size1());
                out.writeInt(v.size2());
            }
        }
        return baos.toByteArray();
    }

    private static void writeImageBytesBase64(final DataOutputStream out, final String b64) throws IOException {
        if (b64 == null || b64.isEmpty()) {
            out.writeInt(0);
            return;
        }
        byte[] img = Base64.getDecoder().decode(b64);
        out.writeInt(img.length);
        out.write(img);
    }

    private static DiagramPanel parsePanel(final List<ArchiveEntry> entries, final int[] cursor,
            final double verNum) throws IOException {
        byte[] header = entries.get(cursor[0]++).bytes();
        int width;
        int height;
        DiagramPanel.RgbColor bg;
        List<DiagramPanel.PanelPropertyRef> props = new ArrayList<>();
        int elCount;
        int wireCount;

        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(header))) {
            width = in.readInt();
            height = in.readInt();
            bg = new DiagramPanel.RgbColor(in.readInt(), in.readInt(), in.readInt());
            if (verNum >= 3.01) {
                int pCount = in.readInt();
                for (int i = 0; i < pCount; i++) {
                    props.add(new DiagramPanel.PanelPropertyRef(in.readInt(), in.readInt()));
                }
            }
            elCount = in.readInt();
            wireCount = in.readInt();
        }

        List<DiagramNode> nodes = new ArrayList<>(Math.max(0, elCount));
        for (int i = 0; i < elCount; i++) {
            nodes.add(parseNode(entries.get(cursor[0]++).bytes(), verNum));
        }
        List<DiagramWire> wires = parseWires(entries.get(cursor[0]++).bytes(), wireCount);
        return new DiagramPanel(width, height, bg, props, nodes, wires);
    }

    private static DiagramNode parseNode(final byte[] bytes, final double verNum) throws IOException {
        ByteArrayInputStream bais = new ByteArrayInputStream(bytes);
        try (DataInputStream in = new DataInputStream(bais)) {
            String classPath = in.readUTF();
            String className = in.readUTF();
            int id = in.readInt();
            String defPath = verNum >= 3.10 ? in.readUTF() : "";
            String mainPath = in.readUTF();
            String binPath = in.readUTF();
            int nameId = in.readInt();
            int circuitElementId = in.readInt();
            int panelElementId = in.readInt();

            boolean topVis = in.readBoolean();
            boolean rightVis = in.readBoolean();
            boolean bottomVis = in.readBoolean();
            boolean leftVis = in.readBoolean();
            int topCount = in.readInt();
            int rightCount = in.readInt();
            int bottomCount = in.readInt();
            int leftCount = in.readInt();

            int x = in.readInt();
            int y = in.readInt();
            int w = in.readInt();
            int h = in.readInt();
            String caption = in.readUTF();
            boolean captionVis = in.readBoolean();
            boolean visWhenRun = verNum < 3.09 || in.readBoolean();
            String internName = in.readUTF();
            String description = in.readUTF();
            in.readBoolean(); // duplicate captionVisible flag stored in legacy format
            int destWireId = in.readInt();
            boolean visible = in.readBoolean();

            byte[] remaining = in.readAllBytes();
            String payloadBase64 = remaining.length == 0 ? "" : Base64.getEncoder().encodeToString(remaining);

            return new DiagramNode(
                    new DiagramNode.Identity(id, nameId, classPath, className, defPath, mainPath, binPath),
                    new DiagramNode.Links(circuitElementId, panelElementId, destWireId),
                    new DiagramNode.PinLayout(
                            new DiagramNode.PinSide(topVis, topCount),
                            new DiagramNode.PinSide(rightVis, rightCount),
                            new DiagramNode.PinSide(bottomVis, bottomCount),
                            new DiagramNode.PinSide(leftVis, leftCount)),
                    new DiagramNode.Bounds(x, y, w, h),
                    new DiagramNode.Display(caption, captionVis, visWhenRun, internName, description, visible),
                    payloadBase64);
        }
    }

    private static List<DiagramWire> parseWires(final byte[] bytes, final int count) throws IOException {
        List<DiagramWire> wires = new ArrayList<>(Math.max(0, count));
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes))) {
            for (int i = 0; i < count; i++) {
                int srcElem = in.readInt();
                int dstElem = in.readInt();
                int srcPin = in.readInt();
                int dstPin = in.readInt();
                int id = in.readInt();
                int polyCount = in.readInt();
                List<DiagramPoint> pts = new ArrayList<>(Math.max(0, polyCount));
                for (int p = 0; p < polyCount; p++) {
                    pts.add(new DiagramPoint(in.readInt(), in.readInt()));
                }
                wires.add(new DiagramWire(id, srcElem, srcPin, dstElem, dstPin, pts));
            }
        }
        return wires;
    }

    private static void appendPanelEntries(final List<ArchiveEntry> entries, final String panelName,
            final DiagramPanel panel) throws IOException {
        ByteArrayOutputStream header = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(header)) {
            out.writeInt(panel.width());
            out.writeInt(panel.height());
            out.writeInt(panel.background().red());
            out.writeInt(panel.background().green());
            out.writeInt(panel.background().blue());
            out.writeInt(panel.properties().size());
            for (DiagramPanel.PanelPropertyRef ref : panel.properties()) {
                out.writeInt(ref.elementId());
                out.writeInt(ref.propertyIndex());
            }
            out.writeInt(panel.nodes().size());
            out.writeInt(panel.wires().size());
        }
        entries.add(new ArchiveEntry(panelName, header.toByteArray()));

        for (DiagramNode node : panel.nodes()) {
            entries.add(new ArchiveEntry("Element", encodeNode(node)));
        }
        entries.add(new ArchiveEntry("Element", encodeWires(panel.wires())));
    }

    private static byte[] encodeNode(final DiagramNode node) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(baos)) {
            DiagramNode.Identity id = node.identity();
            DiagramNode.Links lk = node.links();
            DiagramNode.PinLayout p = node.pins();
            DiagramNode.Bounds b = node.bounds();
            DiagramNode.Display d = node.display();

            out.writeUTF(safe(id.classPath()));
            out.writeUTF(safe(id.className()));
            out.writeInt(id.id());
            out.writeUTF(safe(id.definitionPath()));
            out.writeUTF(safe(id.mainPath()));
            out.writeUTF(safe(id.binPath()));
            out.writeInt(id.nameId());
            out.writeInt(lk.circuitElementId());
            out.writeInt(lk.panelElementId());

            out.writeBoolean(p.top().visible());
            out.writeBoolean(p.right().visible());
            out.writeBoolean(p.bottom().visible());
            out.writeBoolean(p.left().visible());
            out.writeInt(p.top().count());
            out.writeInt(p.right().count());
            out.writeInt(p.bottom().count());
            out.writeInt(p.left().count());

            out.writeInt(b.x());
            out.writeInt(b.y());
            out.writeInt(b.width());
            out.writeInt(b.height());
            out.writeUTF(safe(d.caption()));
            out.writeBoolean(d.captionVisible());
            out.writeBoolean(d.visibleWhenRun());
            out.writeUTF(safe(d.internName()));
            out.writeUTF(safe(d.description()));
            out.writeBoolean(d.captionVisible());
            out.writeInt(lk.destWireId());
            out.writeBoolean(d.visible());

            if (node.payloadBase64() != null && !node.payloadBase64().isEmpty()) {
                out.write(Base64.getDecoder().decode(node.payloadBase64()));
            }
        }
        return baos.toByteArray();
    }

    private static byte[] encodeWires(final List<DiagramWire> wires) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(baos)) {
            for (DiagramWire wire : wires) {
                out.writeInt(wire.sourceElementId());
                out.writeInt(wire.destElementId());
                out.writeInt(wire.sourcePin());
                out.writeInt(wire.destPin());
                out.writeInt(wire.id());
                out.writeInt(wire.points().size());
                for (DiagramPoint pt : wire.points()) {
                    out.writeInt(pt.x());
                    out.writeInt(pt.y());
                }
            }
        }
        return baos.toByteArray();
    }

    private static List<ArchiveEntry> readArchive(final byte[] raw) throws IOException {
        if (raw.length < 16) {
            throw new IOException("Truncated .vlogic file (" + raw.length + " bytes)");
        }
        long indexPos;
        try (DataInputStream head = new DataInputStream(new ByteArrayInputStream(raw, 0, 8))) {
            indexPos = head.readLong();
        }
        if (indexPos < 8 || indexPos >= raw.length) {
            throw new IOException("Invalid .vlogic index offset: " + indexPos);
        }
        List<ArchiveEntry> entries = new ArrayList<>();
        try (DataInputStream idx = new DataInputStream(
                new ByteArrayInputStream(raw, (int) indexPos, raw.length - (int) indexPos))) {
            long count = idx.readLong();
            for (long i = 0; i < count; i++) {
                int len = idx.readByte() & 0xFF;
                StringBuilder name = new StringBuilder(len);
                for (int c = 0; c < len; c++) {
                    name.append(idx.readChar());
                }
                long pos = idx.readLong();
                long size = idx.readLong();
                if (pos < 0 || size < 0 || pos + size > raw.length) {
                    throw new IOException("Invalid .vlogic entry bounds: " + name + " @" + pos + "+" + size);
                }
                byte[] slice = new byte[(int) size];
                System.arraycopy(raw, (int) pos, slice, 0, (int) size);
                entries.add(new ArchiveEntry(name.toString(), slice));
            }
        }
        return entries;
    }

    private static byte[] writeArchive(final List<ArchiveEntry> entries) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(baos)) {
            out.writeLong(HEADER_PLACEHOLDER);
            long[] positions = new long[entries.size()];
            long cursor = 8L;
            for (int i = 0; i < entries.size(); i++) {
                positions[i] = cursor;
                byte[] data = entries.get(i).bytes();
                out.write(data);
                cursor += data.length;
            }
            long indexOffset = cursor;
            out.writeLong(entries.size());
            for (int i = 0; i < entries.size(); i++) {
                ArchiveEntry entry = entries.get(i);
                out.writeByte(entry.name().length());
                for (int c = 0; c < entry.name().length(); c++) {
                    out.writeChar(entry.name().charAt(c));
                }
                out.writeLong(positions[i]);
                out.writeLong(entry.bytes().length);
            }
            out.flush();
            byte[] all = baos.toByteArray();
            for (int b = 0; b < 8; b++) {
                all[b] = (byte) ((indexOffset >>> (56 - 8 * b)) & 0xFF);
            }
            return all;
        }
    }

    private static double parseVersionNumber(final String ver) throws IOException {
        try {
            return Double.parseDouble(ver);
        } catch (NumberFormatException ex) {
            throw new IOException("Unparseable .vlogic file version: " + ver, ex);
        }
    }

    private static String safe(final String s) {
        return s == null ? "" : s;
    }
}
