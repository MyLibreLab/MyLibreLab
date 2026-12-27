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
import java.util.Objects;

import org.tinylog.Logger;

import VisualLogic.variables.VSObject;

/**
 * Structured error-cluster wire type ({@code status}, {@code code}, {@code source}) matching
 * LabVIEW's error-in / error-out propagation semantics so elements fail deterministically without
 * crashing the VM execution thread.
 */
public class VSError extends VSObject {

    private boolean status;
    private int code;
    private String source;

    public VSError() {
        this(false, 0, "");
    }

    public VSError(final boolean status, final int code, final String source) {
        this.status = status;
        this.code = code;
        this.source = source == null ? "" : source;
    }

    public static VSError ok() {
        return new VSError(false, 0, "");
    }

    public static VSError error(final int code, final String source) {
        return new VSError(true, code, source);
    }

    public boolean isError() {
        return status;
    }

    public int getCode() {
        return code;
    }

    public String getSource() {
        return source;
    }

    public void setOk() {
        this.status = false;
        this.code = 0;
        this.source = "";
        setChanged(true);
    }

    public void setError(final int code, final String source) {
        this.status = true;
        this.code = code;
        this.source = source == null ? "" : source;
        setChanged(true);
    }

    /**
     * Propagates an upstream error into this output error cluster.
     *
     * @return {@code true} if {@code upstream} carried an active error (caller should skip work).
     */
    public boolean propagateFrom(final VSError upstream) {
        if (upstream != null && upstream.isError()) {
            copyValueFrom(upstream);
            return true;
        }
        return false;
    }

    @Override
    public void copyReferenceFrom(final Object in) {
        copyValueFrom(in);
    }

    @Override
    public void copyValueFrom(final Object in) {
        if (in instanceof VSError) {
            VSError other = (VSError) in;
            this.status = other.status;
            this.code = other.code;
            this.source = other.source;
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
        if (!(obj instanceof VSError)) {
            return false;
        }
        VSError other = (VSError) obj;
        return status == other.status && code == other.code && Objects.equals(source, other.source);
    }

    @Override
    public int hashCode() {
        return Objects.hash(status, code, source);
    }

    @Override
    public void saveToStream(final FileOutputStream fos) {
        DataOutputStream dos = new DataOutputStream(fos);
        try {
            dos.writeBoolean(status);
            dos.writeInt(code);
            dos.writeUTF(source == null ? "" : source);
        } catch (IOException ex) {
            Logger.error(ex);
        }
    }

    @Override
    public void loadFromStream(final FileInputStream fis) {
        DataInputStream dis = new DataInputStream(fis);
        try {
            this.status = dis.readBoolean();
            this.code = dis.readInt();
            this.source = dis.readUTF();
        } catch (IOException ex) {
            Logger.error(ex);
        }
    }

    @Override
    public String toString() {
        if (!status) {
            return "OK (0)";
        }
        return "ERR(" + code + "): " + source;
    }
}
