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
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import org.tinylog.Logger;

import VisualLogic.variables.VSObject;

/**
 * First-class timestamped waveform wire type ({@code t0}, {@code dt}, {@code samples[]},
 * {@code attributes}), enabling high-rate block streaming and DSP pipelines.
 */
public class VSWaveform extends VSObject {

    private double t0;
    private double dt;
    private double[] samples;
    private Map<String, String> attributes;

    public VSWaveform() {
        this(0.0, 1.0, new double[0], Collections.emptyMap());
    }

    public VSWaveform(final double t0, final double dt, final double[] samples) {
        this(t0, dt, samples, Collections.emptyMap());
    }

    public VSWaveform(final double t0, final double dt, final double[] samples,
            final Map<String, String> attributes) {
        this.t0 = t0;
        this.dt = dt > 0.0 ? dt : 1.0;
        this.samples = samples == null ? new double[0] : samples.clone();
        this.attributes = attributes == null || attributes.isEmpty()
                ? Collections.emptyMap()
                : Collections.unmodifiableMap(new LinkedHashMap<>(attributes));
    }

    public double getT0() {
        return t0;
    }

    public double getDt() {
        return dt;
    }

    public double getSampleRate() {
        return 1.0 / dt;
    }

    public int getLength() {
        return samples.length;
    }

    public double getDuration() {
        return samples.length * dt;
    }

    public double[] getSamples() {
        return samples.clone();
    }

    /**
     * Direct read-only view for zero-copy high-throughput DSP pipelines. Callers must not mutate
     * the returned array.
     */
    public double[] getSamplesUnsafe() {
        return samples;
    }

    public Map<String, String> getAttributes() {
        return attributes;
    }

    public String getAttribute(final String key) {
        return attributes.get(key);
    }

    public void setWaveform(final double t0, final double dt, final double[] samples,
            final Map<String, String> attributes) {
        this.t0 = t0;
        this.dt = dt > 0.0 ? dt : 1.0;
        this.samples = samples == null ? new double[0] : samples.clone();
        this.attributes = attributes == null || attributes.isEmpty()
                ? Collections.emptyMap()
                : Collections.unmodifiableMap(new LinkedHashMap<>(attributes));
        setChanged(true);
    }

    public VSWaveform withSamples(final double[] newSamples) {
        return new VSWaveform(t0, dt, newSamples, attributes);
    }

    public VSWaveform slice(final int fromIndex, final int length) {
        int start = Math.max(0, Math.min(fromIndex, samples.length));
        int end = Math.max(start, Math.min(start + Math.max(0, length), samples.length));
        return new VSWaveform(t0 + start * dt, dt, Arrays.copyOfRange(samples, start, end), attributes);
    }

    @Override
    public void copyReferenceFrom(final Object in) {
        if (in instanceof VSWaveform) {
            VSWaveform other = (VSWaveform) in;
            this.t0 = other.t0;
            this.dt = other.dt;
            this.samples = other.samples;
            this.attributes = other.attributes;
            setChanged(other.isChanged());
        }
    }

    @Override
    public void copyValueFrom(final Object in) {
        if (in instanceof VSWaveform) {
            VSWaveform other = (VSWaveform) in;
            this.t0 = other.t0;
            this.dt = other.dt;
            this.samples = other.samples.clone();
            this.attributes = other.attributes;
            setChanged(other.isChanged());
        }
    }

    @SuppressWarnings("java:S1201")
    @Override
    public boolean equals(final VSObject obj) {
        return equals((Object) obj);
    }

    @Override
    public boolean equals(final Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof VSWaveform)) {
            return false;
        }
        VSWaveform other = (VSWaveform) obj;
        return Double.compare(t0, other.t0) == 0
                && Double.compare(dt, other.dt) == 0
                && Arrays.equals(samples, other.samples)
                && attributes.equals(other.attributes);
    }

    @Override
    public int hashCode() {
        int result = java.util.Objects.hash(t0, dt, attributes);
        return 31 * result + Arrays.hashCode(samples);
    }

    @Override
    public void saveToStream(final FileOutputStream fos) {
        DataOutputStream dos = new DataOutputStream(fos);
        try {
            dos.writeDouble(t0);
            dos.writeDouble(dt);
            dos.writeInt(samples.length);
            for (double v : samples) {
                dos.writeDouble(v);
            }
            dos.writeInt(attributes.size());
            for (Map.Entry<String, String> e : attributes.entrySet()) {
                dos.writeUTF(e.getKey() == null ? "" : e.getKey());
                dos.writeUTF(e.getValue() == null ? "" : e.getValue());
            }
        } catch (IOException ex) {
            Logger.error(ex);
        }
    }

    @Override
    public void loadFromStream(final FileInputStream fis) {
        DataInputStream dis = new DataInputStream(fis);
        try {
            this.t0 = dis.readDouble();
            double readDt = dis.readDouble();
            this.dt = readDt > 0.0 ? readDt : 1.0;
            int len = Math.max(0, dis.readInt());
            double[] arr = new double[len];
            for (int i = 0; i < len; i++) {
                arr[i] = dis.readDouble();
            }
            this.samples = arr;
            int attrCount = Math.max(0, dis.readInt());
            Map<String, String> map = new LinkedHashMap<>(attrCount);
            for (int i = 0; i < attrCount; i++) {
                map.put(dis.readUTF(), dis.readUTF());
            }
            this.attributes = Collections.unmodifiableMap(map);
        } catch (IOException ex) {
            Logger.error(ex);
        }
    }

    @Override
    public String toString() {
        return String.format(java.util.Locale.ROOT, "Waveform[n=%d, fs=%.3g Hz, t0=%.3g]",
                samples.length, getSampleRate(), t0);
    }
}
