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
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import org.tinylog.Logger;

import VisualLogic.variables.VSObject;

/**
 * Typed enumeration wire value ({@code index} + ordered {@code labels}) for State Machine and
 * Queued Message Handler (QMH) visual programming patterns.
 */
public class VSEnum extends VSObject {

    private final List<String> labels;
    private int index;

    public VSEnum() {
        this(List.of("INIT", "RUN", "STOP"), 0);
    }

    public VSEnum(final List<String> labels, final int initialIndex) {
        if (labels == null || labels.isEmpty()) {
            throw new IllegalArgumentException("Enum must define at least one label");
        }
        this.labels = new ArrayList<>(labels);
        this.index = clampIndex(initialIndex, this.labels.size());
    }

    public List<String> getLabels() {
        return Collections.unmodifiableList(labels);
    }

    public int getIndex() {
        return index;
    }

    public String getLabel() {
        return labels.get(index);
    }

    public void setIndex(final int idx) {
        this.index = clampIndex(idx, labels.size());
        setChanged(true);
    }

    public boolean setByLabel(final String label) {
        int found = labels.indexOf(label);
        if (found < 0) {
            return false;
        }
        this.index = found;
        setChanged(true);
        return true;
    }

    public void next() {
        this.index = (this.index + 1) % labels.size();
        setChanged(true);
    }

    @Override
    public void copyValueFrom(final Object in) {
        if (in instanceof VSEnum other) {
            labels.clear();
            labels.addAll(other.labels);
            index = other.index;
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
        return obj instanceof VSEnum other
                && index == other.index
                && Objects.equals(labels, other.labels);
    }

    @Override
    public boolean equals(final Object obj) {
        return obj instanceof VSEnum other
                && index == other.index
                && Objects.equals(labels, other.labels);
    }

    @Override
    public int hashCode() {
        return Objects.hash(labels, index);
    }

    @Override
    public boolean isBigger(final VSObject obj) {
        return obj instanceof VSEnum other && index > other.index;
    }

    @Override
    public boolean isSmaller(final VSObject obj) {
        return obj instanceof VSEnum other && index < other.index;
    }

    @Override
    public void loadFromStream(final FileInputStream fis) {
        try {
            DataInputStream dis = new DataInputStream(fis);
            int n = dis.readInt();
            labels.clear();
            for (int i = 0; i < n; i++) {
                labels.add(dis.readUTF());
            }
            if (labels.isEmpty()) {
                labels.add("DEFAULT");
            }
            index = clampIndex(dis.readInt(), labels.size());
        } catch (IOException ex) {
            Logger.error(ex);
        }
    }

    @Override
    public void saveToStream(final FileOutputStream fos) {
        try {
            DataOutputStream dos = new DataOutputStream(fos);
            dos.writeInt(labels.size());
            for (String label : labels) {
                dos.writeUTF(label);
            }
            dos.writeInt(index);
        } catch (IOException ex) {
            Logger.error(ex);
        }
    }

    @Override
    public String toString() {
        return getLabel() + " (" + index + ")";
    }

    private static int clampIndex(final int idx, final int size) {
        return Math.max(0, Math.min(idx, size - 1));
    }
}
