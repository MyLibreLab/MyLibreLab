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
import java.util.Locale;
import java.util.Objects;

import org.tinylog.Logger;

import VisualLogic.variables.VSObject;

/**
 * First-class IEEE-754 double-precision complex wire type ({@code re + j*im}) matching LabVIEW's
 * {@code CDB} complex double for RF, AC circuits, FFT bins, and control-system frequency responses.
 */
public class VSComplex extends VSObject {

    private double re;
    private double im;

    public VSComplex() {
        this(0.0, 0.0);
    }

    public VSComplex(final double re, final double im) {
        this.re = re;
        this.im = im;
    }

    public static VSComplex fromPolar(final double magnitude, final double phaseRad) {
        return new VSComplex(magnitude * Math.cos(phaseRad), magnitude * Math.sin(phaseRad));
    }

    public double getReal() {
        return re;
    }

    public double getImag() {
        return im;
    }

    public void setValue(final double real, final double imag) {
        this.re = real;
        this.im = imag;
        setChanged(true);
    }

    public double magnitude() {
        return Math.hypot(re, im);
    }

    public double phaseRad() {
        return Math.atan2(im, re);
    }

    public double phaseDeg() {
        return Math.toDegrees(phaseRad());
    }

    public VSComplex add(final VSComplex other) {
        return new VSComplex(re + other.re, im + other.im);
    }

    public VSComplex subtract(final VSComplex other) {
        return new VSComplex(re - other.re, im - other.im);
    }

    public VSComplex multiply(final VSComplex other) {
        return new VSComplex(re * other.re - im * other.im, re * other.im + im * other.re);
    }

    public VSComplex divide(final VSComplex other) {
        double denom = other.re * other.re + other.im * other.im;
        if (denom == 0.0) {
            return new VSComplex(Double.NaN, Double.NaN);
        }
        return new VSComplex(
                (re * other.re + im * other.im) / denom,
                (im * other.re - re * other.im) / denom);
    }

    public VSComplex conjugate() {
        return new VSComplex(re, -im);
    }

    public VSComplex exp() {
        double r = Math.exp(re);
        return new VSComplex(r * Math.cos(im), r * Math.sin(im));
    }

    public VSComplex sqrt() {
        double r = magnitude();
        double half = phaseRad() * 0.5;
        double rootR = Math.sqrt(r);
        return new VSComplex(rootR * Math.cos(half), rootR * Math.sin(half));
    }

    public VSComplex log() {
        return new VSComplex(Math.log(magnitude()), phaseRad());
    }

    @Override
    public void copyValueFrom(final Object in) {
        if (in instanceof VSComplex other) {
            this.re = other.re;
            this.im = other.im;
            setChanged(other.isChanged());
        } else {
            this.re = 0.0;
            this.im = 0.0;
        }
    }

    @Override
    public void copyReferenceFrom(final Object in) {
        copyValueFrom(in);
    }

    @Override
    @SuppressWarnings("java:S1201")
    public boolean equals(final VSObject obj) {
        if (!(obj instanceof VSComplex other)) {
            return false;
        }
        return Double.compare(re, other.re) == 0 && Double.compare(im, other.im) == 0;
    }

    @Override
    public boolean equals(final Object obj) {
        return obj instanceof VSComplex other
                && Double.compare(re, other.re) == 0
                && Double.compare(im, other.im) == 0;
    }

    @Override
    public int hashCode() {
        return Objects.hash(re, im);
    }

    @Override
    public boolean isBigger(final VSObject obj) {
        return obj instanceof VSComplex other && magnitude() > other.magnitude();
    }

    @Override
    public boolean isSmaller(final VSObject obj) {
        return obj instanceof VSComplex other && magnitude() < other.magnitude();
    }

    @Override
    public void loadFromStream(final FileInputStream fis) {
        try {
            DataInputStream dis = new DataInputStream(fis);
            re = dis.readDouble();
            im = dis.readDouble();
        } catch (IOException ex) {
            Logger.error(ex);
        }
    }

    @Override
    public void saveToStream(final FileOutputStream fos) {
        try {
            DataOutputStream dos = new DataOutputStream(fos);
            dos.writeDouble(re);
            dos.writeDouble(im);
        } catch (IOException ex) {
            Logger.error(ex);
        }
    }

    @Override
    public String toString() {
        String sign = im < 0.0 ? "-" : "+";
        return String.format(Locale.ROOT, "%.4g %s %.4gj", re, sign, Math.abs(im));
    }
}
