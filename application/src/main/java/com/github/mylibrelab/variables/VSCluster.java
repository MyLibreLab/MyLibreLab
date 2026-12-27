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

package com.github.mylibrelab.variables;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.tinylog.Logger;

import VisualLogic.variables.VSObject;

/**
 * Named heterogeneous cluster wire type ({@code Bundle by Name} / {@code Unbundle by Name})
 * matching LabVIEW clusters for structured state-machine and DAQ payloads.
 */
public class VSCluster extends VSObject {

    private static final byte TAG_DOUBLE = 1;
    private static final byte TAG_INT = 2;
    private static final byte TAG_BOOLEAN = 3;
    private static final byte TAG_STRING = 4;

    private final Map<String, Object> fields = new LinkedHashMap<>();

    public VSCluster() {}

    public VSCluster(final Map<String, Object> initial) {
        if (initial != null) {
            fields.putAll(initial);
        }
    }

    public VSCluster put(final String name, final Object value) {
        Objects.requireNonNull(name, "Cluster field name must not be null");
        fields.put(name, value);
        setChanged(true);
        return this;
    }

    public Object get(final String name) {
        return fields.get(name);
    }

    public boolean hasField(final String name) {
        return fields.containsKey(name);
    }

    public double getDouble(final String name, final double defaultValue) {
        Object val = fields.get(name);
        return val instanceof Number num ? num.doubleValue() : defaultValue;
    }

    public int getInt(final String name, final int defaultValue) {
        Object val = fields.get(name);
        return val instanceof Number num ? num.intValue() : defaultValue;
    }

    public boolean getBoolean(final String name, final boolean defaultValue) {
        Object val = fields.get(name);
        return val instanceof Boolean b ? b : defaultValue;
    }

    public String getString(final String name, final String defaultValue) {
        Object val = fields.get(name);
        return val == null ? defaultValue : val.toString();
    }

    public Set<String> fieldNames() {
        return Collections.unmodifiableSet(fields.keySet());
    }

    public Map<String, Object> asMap() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(fields));
    }

    public int size() {
        return fields.size();
    }

    @Override
    public void copyValueFrom(final Object in) {
        fields.clear();
        if (in instanceof VSCluster other) {
            fields.putAll(other.fields);
            setChanged(other.isChanged());
        }
    }

    @Override
    public void copyReferenceFrom(final Object in) {
        copyValueFrom(in);
    }

    @Override
    @SuppressWarnings("java:S1201")
    public boolean equals(final VSObject obj) {
        return obj instanceof VSCluster other && Objects.equals(fields, other.fields);
    }

    @Override
    public boolean equals(final Object obj) {
        return obj instanceof VSCluster other && Objects.equals(fields, other.fields);
    }

    @Override
    public int hashCode() {
        return Objects.hash(fields);
    }

    @Override
    public void loadFromStream(final FileInputStream fis) {
        fields.clear();
        try {
            DataInputStream dis = new DataInputStream(fis);
            int count = dis.readInt();
            for (int i = 0; i < count; i++) {
                String key = dis.readUTF();
                byte tag = dis.readByte();
                switch (tag) {
                    case TAG_DOUBLE -> fields.put(key, dis.readDouble());
                    case TAG_INT -> fields.put(key, dis.readInt());
                    case TAG_BOOLEAN -> fields.put(key, dis.readBoolean());
                    default -> fields.put(key, dis.readUTF());
                }
            }
        } catch (IOException ex) {
            Logger.error(ex);
        }
    }

    @Override
    public void saveToStream(final FileOutputStream fos) {
        try {
            DataOutputStream dos = new DataOutputStream(fos);
            dos.writeInt(fields.size());
            for (Map.Entry<String, Object> e : fields.entrySet()) {
                dos.writeUTF(e.getKey());
                Object v = e.getValue();
                if (v instanceof Double d) {
                    dos.writeByte(TAG_DOUBLE);
                    dos.writeDouble(d);
                } else if (v instanceof Integer iv) {
                    dos.writeByte(TAG_INT);
                    dos.writeInt(iv);
                } else if (v instanceof Boolean b) {
                    dos.writeByte(TAG_BOOLEAN);
                    dos.writeBoolean(b);
                } else {
                    dos.writeByte(TAG_STRING);
                    dos.writeUTF(v == null ? "" : v.toString());
                }
            }
        } catch (IOException ex) {
            Logger.error(ex);
        }
    }

    @Override
    public String toString() {
        return "Cluster" + fields;
    }
}
