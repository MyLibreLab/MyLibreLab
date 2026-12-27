/*
 * Copyright (C) 2026 MyLibreLab
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

import java.awt.Graphics;
import java.awt.Image;

import com.github.mylibrelab.dsp.SpectralAnalysis;
import com.github.mylibrelab.dsp.WindowFunctions;
import com.github.mylibrelab.variables.VSWaveform;

import VisualLogic.ExternalIF;
import VisualLogic.variables.VS1DDouble;
import VisualLogic.variables.VSDouble;
import VisualLogic.variables.VSInteger;
import VisualLogic.variables.VSObject;
import tools.JVSMain;

/**
 * Computes Welch Power Spectral Density (PSD) and peak frequency from a waveform or 1D array.
 */
public class WelchPSD extends JVSMain {
    private static final int OUT_FREQS = 0;
    private static final int OUT_PSD = 1;
    private static final int OUT_PEAK_HZ = 2;
    private static final int IN_SIGNAL = 3;
    private static final int IN_FS = 4;

    private Image image;
    private final VSInteger segmentLength = new VSInteger(512);
    private final VSInteger overlap = new VSInteger(256);
    private final VSDouble defaultFs = new VSDouble(1000.0);

    private final VS1DDouble outFreqs = new VS1DDouble(0);
    private final VS1DDouble outPsd = new VS1DDouble(0);
    private final VSDouble outPeakHz = new VSDouble(0.0);

    private VSObject inSignal;
    private VSDouble inFs;

    public void init() {
        setName("Welch PSD");
        image = element.jLoadImage(element.jGetSourcePath() + "icon.png");
        initPins(0, 3, 0, 2);
        initPinVisibility(false, true, false, true);
        setSize(60, 54);
        element.jInitPins();
        setPin(OUT_FREQS, ExternalIF.C_ARRAY1D_DOUBLE, ExternalIF.PIN_OUTPUT);
        setPin(OUT_PSD, ExternalIF.C_ARRAY1D_DOUBLE, ExternalIF.PIN_OUTPUT);
        setPin(OUT_PEAK_HZ, ExternalIF.C_DOUBLE, ExternalIF.PIN_OUTPUT);
        setPin(IN_SIGNAL, ExternalIF.C_VARIANT, ExternalIF.PIN_INPUT);
        setPin(IN_FS, ExternalIF.C_DOUBLE, ExternalIF.PIN_INPUT);
        element.jSetPinDescription(OUT_FREQS, "Frequency bins (Hz)");
        element.jSetPinDescription(OUT_PSD, "Power spectral density (units^2/Hz)");
        element.jSetPinDescription(OUT_PEAK_HZ, "Dominant peak frequency (Hz)");
        element.jSetPinDescription(IN_SIGNAL, "Input VSWaveform or 1D double array");
        element.jSetPinDescription(IN_FS, "Sample rate (Hz)");
    }

    public void onDispose() {
        if (image != null) {
            image.flush();
            image = null;
        }
    }

    public void paint(Graphics g) {
        drawImageCentred(g, image);
    }

    public void initInputPins() {
        inSignal = (VSObject) element.getPinInputReference(IN_SIGNAL);
        inFs = (VSDouble) element.getPinInputReference(IN_FS);
    }

    public void initOutputPins() {
        element.setPinOutputReference(OUT_FREQS, outFreqs);
        element.setPinOutputReference(OUT_PSD, outPsd);
        element.setPinOutputReference(OUT_PEAK_HZ, outPeakHz);
    }

    public void setPropertyEditor() {
        element.jAddPEItem("Segment Length", segmentLength, 16, 65536);
        element.jAddPEItem("Overlap", overlap, 0, 32768);
        element.jAddPEItem("Sample Rate (Hz)", defaultFs, 1e-3, 1e9);
    }

    public void process() {
        if (inSignal == null) {
            return;
        }
        double[] samples;
        double fs = inFs != null && inFs.getValue() > 0.0 ? inFs.getValue() : defaultFs.getValue();
        if (inSignal instanceof VSWaveform) {
            VSWaveform wf = (VSWaveform) inSignal;
            samples = wf.getSamplesUnsafe();
            fs = wf.getSampleRate();
        } else if (inSignal instanceof VS1DDouble) {
            samples = ((VS1DDouble) inSignal).getValues();
        } else {
            return;
        }
        if (samples == null || samples.length < 4 || fs <= 0.0) {
            return;
        }
        SpectralAnalysis.Spectrum spec = SpectralAnalysis.welchPsd(
                samples, fs, segmentLength.getValue(), overlap.getValue(), WindowFunctions.Type.HANN);
        outFreqs.setValues(spec.getFrequenciesHz());
        outPsd.setValues(spec.getValues());
        outPeakHz.setValue(spec.peakFrequencyHz());
        element.notifyPin(OUT_FREQS);
        element.notifyPin(OUT_PSD);
        element.notifyPin(OUT_PEAK_HZ);
    }
}
