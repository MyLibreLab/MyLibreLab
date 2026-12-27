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
import VisualLogic.variables.VSObject;
import tools.JVSMain;

public class ScientificSpectrumAnalyzer extends JVSMain {
    private static final int OUT_PEAK_HZ = 0;
    private static final int IN_SIGNAL = 1;
    private static final int IN_FS = 2;

    private ExternalIF panelElement;
    private Image image;
    private VSObject inSignal;
    private VSDouble inFs;
    private final VSDouble outPeakHz = new VSDouble(0.0);

    public void init() {
        setName("Scientific Spectrum Analyzer");
        image = element.jLoadImage(element.jGetSourcePath() + "icon.png");
        initPins(0, 1, 0, 2);
        initPinVisibility(false, true, false, true);
        setSize(60, 48);
        element.jInitPins();
        setPin(OUT_PEAK_HZ, ExternalIF.C_DOUBLE, ExternalIF.PIN_OUTPUT);
        setPin(IN_SIGNAL, ExternalIF.C_VARIANT, ExternalIF.PIN_INPUT);
        setPin(IN_FS, ExternalIF.C_DOUBLE, ExternalIF.PIN_INPUT);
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
        element.setPinOutputReference(OUT_PEAK_HZ, outPeakHz);
    }

    public void start() {
        panelElement = element.getPanelElement();
    }

    public void process() {
        if (inSignal == null) {
            return;
        }
        double[] samples;
        double fs = inFs != null && inFs.getValue() > 0.0 ? inFs.getValue() : 1000.0;
        if (inSignal instanceof VSWaveform) {
            VSWaveform wf = (VSWaveform) inSignal;
            samples = wf.getSamplesUnsafe();
            fs = wf.getSampleRate();
        } else if (inSignal instanceof VS1DDouble) {
            samples = ((VS1DDouble) inSignal).getValues();
        } else {
            return;
        }
        if (samples == null || samples.length < 8 || fs <= 0.0) {
            return;
        }
        int seg = Math.min(512, samples.length);
        SpectralAnalysis.Spectrum spec = SpectralAnalysis.welchPsd(
                samples, fs, seg, seg / 2, WindowFunctions.Type.HANN);
        outPeakHz.setValue(spec.peakFrequencyHz());
        element.notifyPin(OUT_PEAK_HZ);
        if (panelElement == null) {
            panelElement = element.getPanelElement();
        }
        if (panelElement != null) {
            panelElement.jProcessPanel(0, spec.peakFrequencyHz(), spec);
        }
    }
}
