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

package com.github.mylibrelab.storage;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Pure-Java National Instruments TDMS v2.0 (Technical Data Management Streaming) reader and
 * writer for direct scientific-data interoperability with LabVIEW, DIAdem, and Python
 * {@code npTDMS}.
 */
public final class TdmsCodec {

    public static final int TDMS_VERSION_2_0 = 4713;
    private static final int LEAD_IN_SIZE = 28;
    private static final int TOC_METADATA = 1 << 1;
    private static final int TOC_NEW_OBJ_LIST = 1 << 2;
    private static final int TOC_RAW_DATA = 1 << 3;

    private static final int TDS_TYPE_I32 = 3;
    private static final int TDS_TYPE_I64 = 4;
    private static final int TDS_TYPE_DOUBLE = 10;
    private static final int TDS_TYPE_STRING = 32;
    private static final int TDS_TYPE_BOOLEAN = 33;
    private static final int NO_RAW_DATA = 0xFFFFFFFF;

    private TdmsCodec() {}

    public record Channel(String group, String name, Map<String, Object> properties, double[] samples) {
        public Channel {
            properties = properties == null
                    ? Collections.emptyMap()
                    : Collections.unmodifiableMap(new LinkedHashMap<>(properties));
            samples = samples == null ? new double[0] : samples.clone();
        }

        public String getGroup() {
            return group;
        }

        public String getName() {
            return name;
        }

        public Map<String, Object> getProperties() {
            return properties;
        }

        public double[] getSamples() {
            return samples.clone();
        }

        public int length() {
            return samples.length;
        }

        @Override
        public boolean equals(final Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof Channel)) {
                return false;
            }
            Channel other = (Channel) o;
            return java.util.Objects.equals(group, other.group)
                    && java.util.Objects.equals(name, other.name)
                    && java.util.Objects.equals(properties, other.properties)
                    && java.util.Arrays.equals(samples, other.samples);
        }

        @Override
        public int hashCode() {
            int result = java.util.Objects.hash(group, name, properties);
            return 31 * result + java.util.Arrays.hashCode(samples);
        }

        @Override
        public String toString() {
            return "Channel[" + group + "/" + name + ", n=" + samples.length + "]";
        }
    }

    public record Document(Map<String, Object> rootProperties, List<Channel> channels) {
        public Document {
            rootProperties = Collections.unmodifiableMap(new LinkedHashMap<>(rootProperties));
            channels = List.copyOf(channels);
        }

        public Channel findChannel(final String group, final String name) {
            for (Channel ch : channels) {
                if (ch.getGroup().equals(group) && ch.getName().equals(name)) {
                    return ch;
                }
            }
            return null;
        }
    }

    /**
     * Writes a complete TDMS v2.0 file atomically.
     */
    public static void write(final Document doc, final Path file) throws IOException {
        byte[] segment = encodeSegment(doc);
        Path parent = file.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Path temp = Files.createTempFile(parent != null ? parent : Path.of("."), "tdms-", ".tmp");
        try {
            Files.write(temp, segment);
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    /**
     * Appends an additional TDMS v2.0 segment to an existing (or new) TDMS file for streaming DAQ.
     */
    public static void appendSegment(final Document segmentDoc, final Path file) throws IOException {
        byte[] segment = encodeSegment(segmentDoc);
        Path parent = file.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Files.write(file, segment, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }

    /**
     * Reads all segments of a TDMS v2.0 file, concatenating channel samples across segments.
     */
    public static Document read(final Path file) throws IOException {
        byte[] bytes = Files.readAllBytes(file);
        ByteBuffer buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        Map<String, Object> rootProps = new LinkedHashMap<>();
        Map<String, ChannelAccumulator> channelMap = new LinkedHashMap<>();

        while (buf.remaining() >= LEAD_IN_SIZE) {
            readSegment(buf, rootProps, channelMap);
        }
        List<Channel> channels = new ArrayList<>(channelMap.size());
        for (ChannelAccumulator acc : channelMap.values()) {
            channels.add(acc.toChannel());
        }
        return new Document(rootProps, channels);
    }

    private static byte[] encodeSegment(final Document doc) throws IOException {
        Map<String, List<Channel>> byGroup = new LinkedHashMap<>();
        for (Channel ch : doc.channels()) {
            byGroup.computeIfAbsent(ch.getGroup(), k -> new ArrayList<>()).add(ch);
        }

        ByteArrayOutputStream metaOut = new ByteArrayOutputStream();
        ByteArrayOutputStream rawOut = new ByteArrayOutputStream();
        int objectCount = 1 + byGroup.size() + doc.channels().size();
        writeLeInt(metaOut, objectCount);

        // Root object "/"
        writeTdmsString(metaOut, "/");
        writeLeInt(metaOut, NO_RAW_DATA);
        writeProperties(metaOut, doc.rootProperties());

        for (Map.Entry<String, List<Channel>> entry : byGroup.entrySet()) {
            String groupPath = "/'" + escapeTdmsName(entry.getKey()) + "'";
            writeTdmsString(metaOut, groupPath);
            writeLeInt(metaOut, NO_RAW_DATA);
            writeLeInt(metaOut, 0);

            for (Channel ch : entry.getValue()) {
                String chPath = groupPath + "/'" + escapeTdmsName(ch.getName()) + "'";
                writeTdmsString(metaOut, chPath);
                double[] data = ch.getSamples();
                if (data.length == 0) {
                    writeLeInt(metaOut, NO_RAW_DATA);
                } else {
                    writeLeInt(metaOut, 20); // raw data index header length
                    writeLeInt(metaOut, TDS_TYPE_DOUBLE);
                    writeLeInt(metaOut, 1); // 1D array
                    writeLeLong(metaOut, data.length);
                    for (double v : data) {
                        writeLeDouble(rawOut, v);
                    }
                }
                writeProperties(metaOut, ch.getProperties());
            }
        }

        byte[] metaBytes = metaOut.toByteArray();
        byte[] rawBytes = rawOut.toByteArray();
        int toc = TOC_METADATA | TOC_NEW_OBJ_LIST | (rawBytes.length > 0 ? TOC_RAW_DATA : 0);

        ByteBuffer full = ByteBuffer.allocate(LEAD_IN_SIZE + metaBytes.length + rawBytes.length)
                .order(ByteOrder.LITTLE_ENDIAN);
        full.put((byte) 'T').put((byte) 'D').put((byte) 'S').put((byte) 'm');
        full.putInt(toc);
        full.putInt(TDMS_VERSION_2_0);
        full.putLong((long) metaBytes.length + rawBytes.length);
        full.putLong(metaBytes.length);
        full.put(metaBytes);
        full.put(rawBytes);
        return full.array();
    }

    private static void readSegment(final ByteBuffer buf, final Map<String, Object> rootProps,
            final Map<String, ChannelAccumulator> channelMap) throws IOException {
        byte[] tag = new byte[4];
        buf.get(tag);
        if (tag[0] != 'T' || tag[1] != 'D' || tag[2] != 'S' || tag[3] != 'm') {
            throw new IOException("Invalid TDMS lead-in tag: " + new String(tag, StandardCharsets.US_ASCII));
        }
        int toc = buf.getInt();
        int version = buf.getInt();
        if (version != TDMS_VERSION_2_0) {
            throw new IOException("Unsupported TDMS version: " + version);
        }
        long nextSegOffset = buf.getLong();
        long rawDataOffset = buf.getLong();
        int segmentStart = buf.position();
        int rawStart = segmentStart + (int) rawDataOffset;
        int segmentEnd = segmentStart + (int) nextSegOffset;

        List<ChannelChunkSpec> chunkSpecs = new ArrayList<>();
        if ((toc & TOC_METADATA) != 0) {
            int objCount = buf.getInt();
            for (int i = 0; i < objCount; i++) {
                readMetaObject(buf, rootProps, channelMap, chunkSpecs);
            }
        }

        buf.position(rawStart);
        if ((toc & TOC_RAW_DATA) != 0) {
            for (ChannelChunkSpec spec : chunkSpecs) {
                ChannelAccumulator acc = channelMap.get(spec.key);
                readChannelRawData(buf, spec, acc);
            }
        }
        buf.position(Math.min(buf.limit(), segmentEnd));
    }

    private record ChannelChunkSpec(String key, int dataType, long count) {}

    private static void readMetaObject(final ByteBuffer buf, final Map<String, Object> rootProps,
            final Map<String, ChannelAccumulator> channelMap,
            final List<ChannelChunkSpec> chunkSpecs) throws IOException {
        String objPath = readTdmsString(buf);
        int rawIndexLen = buf.getInt();
        int dataType = -1;
        long count = 0;
        if (rawIndexLen != NO_RAW_DATA && rawIndexLen > 0) {
            dataType = buf.getInt();
            buf.getInt(); // array dimension (1)
            count = buf.getLong();
            if (dataType == TDS_TYPE_STRING) {
                buf.getLong(); // total byte size for string channels
            }
        }
        Map<String, Object> props = readProperties(buf);

        if ("/".equals(objPath)) {
            rootProps.putAll(props);
        } else {
            ChannelPath parsed = parseChannelPath(objPath);
            if (parsed != null) {
                String key = parsed.group() + "\u0000" + parsed.name();
                ChannelAccumulator acc = channelMap.computeIfAbsent(key,
                        k -> new ChannelAccumulator(parsed.group(), parsed.name()));
                acc.properties.putAll(props);
                if (count > 0) {
                    chunkSpecs.add(new ChannelChunkSpec(key, dataType, count));
                }
            }
        }
    }

    private static void readChannelRawData(final ByteBuffer buf, final ChannelChunkSpec spec,
            final ChannelAccumulator acc) throws IOException {
        for (long i = 0; i < spec.count; i++) {
            switch (spec.dataType) {
                case TDS_TYPE_DOUBLE:
                    acc.add(buf.getDouble());
                    break;
                case TDS_TYPE_I32:
                    acc.add(buf.getInt());
                    break;
                case TDS_TYPE_I64:
                    acc.add(buf.getLong());
                    break;
                default:
                    throw new IOException("Unsupported TDMS numeric channel type: " + spec.dataType);
            }
        }
    }

    private static void writeProperties(final ByteArrayOutputStream out, final Map<String, Object> props)
            throws IOException {
        writeLeInt(out, props.size());
        for (Map.Entry<String, Object> e : props.entrySet()) {
            writeTdmsString(out, e.getKey());
            Object v = e.getValue();
            if (v instanceof Double) {
                writeLeInt(out, TDS_TYPE_DOUBLE);
                writeLeDouble(out, (Double) v);
            } else if (v instanceof Integer) {
                writeLeInt(out, TDS_TYPE_I32);
                writeLeInt(out, (Integer) v);
            } else if (v instanceof Long) {
                writeLeInt(out, TDS_TYPE_I64);
                writeLeLong(out, (Long) v);
            } else if (v instanceof Boolean) {
                writeLeInt(out, TDS_TYPE_BOOLEAN);
                out.write(Boolean.TRUE.equals(v) ? 1 : 0);
            } else {
                writeLeInt(out, TDS_TYPE_STRING);
                writeTdmsString(out, v == null ? "" : v.toString());
            }
        }
    }

    private static Map<String, Object> readProperties(final ByteBuffer buf) throws IOException {
        int count = buf.getInt();
        Map<String, Object> props = new LinkedHashMap<>(Math.max(0, count));
        for (int i = 0; i < count; i++) {
            String key = readTdmsString(buf);
            int type = buf.getInt();
            Object val;
            switch (type) {
                case TDS_TYPE_DOUBLE:
                    val = buf.getDouble();
                    break;
                case TDS_TYPE_I32:
                    val = buf.getInt();
                    break;
                case TDS_TYPE_I64:
                    val = buf.getLong();
                    break;
                case TDS_TYPE_BOOLEAN:
                    val = buf.get() != 0;
                    break;
                case TDS_TYPE_STRING:
                    val = readTdmsString(buf);
                    break;
                default:
                    throw new IOException("Unsupported TDMS property type: " + type);
            }
            props.put(key, val);
        }
        return props;
    }

    private record ChannelPath(String group, String name) {}

    private static ChannelPath parseChannelPath(final String path) {
        if (!path.startsWith("/'")) {
            return null;
        }
        int sep = path.indexOf("'/'", 2);
        if (sep < 0 || !path.endsWith("'")) {
            return null;
        }
        String group = unescapeTdmsName(path.substring(2, sep));
        String channel = unescapeTdmsName(path.substring(sep + 3, path.length() - 1));
        return new ChannelPath(group, channel);
    }

    private static String escapeTdmsName(final String name) {
        return name.replace("'", "''");
    }

    private static String unescapeTdmsName(final String name) {
        return name.replace("''", "'");
    }

    private static void writeTdmsString(final ByteArrayOutputStream out, final String s) throws IOException {
        byte[] utf8 = s.getBytes(StandardCharsets.UTF_8);
        writeLeInt(out, utf8.length);
        out.write(utf8);
    }

    private static String readTdmsString(final ByteBuffer buf) {
        int len = buf.getInt();
        byte[] utf8 = new byte[Math.max(0, len)];
        buf.get(utf8);
        return new String(utf8, StandardCharsets.UTF_8);
    }

    private static void writeLeInt(final ByteArrayOutputStream out, final int v) {
        out.write(v & 0xFF);
        out.write((v >>> 8) & 0xFF);
        out.write((v >>> 16) & 0xFF);
        out.write((v >>> 24) & 0xFF);
    }

    private static void writeLeLong(final ByteArrayOutputStream out, final long v) {
        for (int i = 0; i < 8; i++) {
            out.write((int) ((v >>> (8 * i)) & 0xFF));
        }
    }

    private static void writeLeDouble(final ByteArrayOutputStream out, final double v) {
        writeLeLong(out, Double.doubleToRawLongBits(v));
    }

    private static final class ChannelAccumulator {
        final String group;
        final String name;
        final Map<String, Object> properties = new LinkedHashMap<>();
        double[] data = new double[64];
        int size = 0;

        ChannelAccumulator(final String group, final String name) {
            this.group = group;
            this.name = name;
        }

        void add(final double v) {
            if (size == data.length) {
                data = java.util.Arrays.copyOf(data, data.length * 2);
            }
            data[size++] = v;
        }

        Channel toChannel() {
            return new Channel(group, name, properties, java.util.Arrays.copyOf(data, size));
        }
    }
}
