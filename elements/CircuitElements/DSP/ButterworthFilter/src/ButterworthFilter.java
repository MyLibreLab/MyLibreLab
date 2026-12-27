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

import com.github.mylibrelab.dsp.DigitalFilters;
import com.github.mylibrelab.variables.VSWaveform;

import VisualLogic.ExternalIF;
import VisualLogic.variables.VS1DDouble;
import VisualLogic.variables.VSBoolean;
import VisualLogic.variables.VSDouble;
import VisualLogic.variables.VSInteger;
import VisualLogic.variables.VSObject;
import tools.JVSMain;

/**
 * Butterworth lowpass/highpass IIR filter accepting either a VSWaveform or 1D double array,
 * with optional zero-phase (filtfilt) mode.
 */
public class ButterworthFilter extends JVSMain {
    private static final int OUT_WAVEFORM = 0;
    private static final int OUT_ARRAY = 1;
    private static final int IN_SIGNAL = 2;
    private static final int IN_CUTOFF = 3;
    private static final int IN_FS = 4;

    private Image image;
    private final VSInteger order = new VSInteger(4);
    private final VSDouble defaultCutoff = new VSDouble(100.0);
    private final VSDouble defaultFs = new VSDouble(1000.0);
    private final VSBoolean highpass = new VSBoolean(false);
    private final VSBoolean zeroPhase = new VSBoolean(true);

    private final VSWaveform outWaveform = new VSWaveform();
    private final VS1DDouble outArray = new VS1DDouble(0);

    private VSObject inSignal;
    private VSDouble inCutoff;
    private VSDouble inFs;

    public void init() {
        setName("Butterworth IIR Filter");
        image = element.jLoadImage(element.jGetSourcePath() + "icon.png");
        initPins(0, 2, 0, 3);
        initPinVisibility(false, true, false, true);
        setSize(60, 54);
        element.jInitPins();
        setPin(OUT_WAVEFORM, ExternalIF.C_WAVEFORM, ExternalIF.PIN_OUTPUT);
        setPin(OUT_ARRAY, ExternalIF.C_ARRAY1D_DOUBLE, ExternalIF.PIN_OUTPUT);
        setPin(IN_SIGNAL, ExternalIF.C_VARIANT, ExternalIF.PIN_INPUT);
        setPin(IN_CUTOFF, ExternalIF.C_DOUBLE, ExternalIF.PIN_INPUT);
        setPin(IN_FS, ExternalIF.C_DOUBLE, ExternalIF.PIN_INPUT);
        element.jSetPinDescription(OUT_WAVEFORM, "Filtered waveform");
        element.jSetPinDescription(OUT_ARRAY, "Filtered 1D double array");
        element.jSetPinDescription(IN_SIGNAL, "Input VSWaveform or 1D double array");
        element.jSetPinDescription(IN_CUTOFF, "Cutoff frequency (Hz)");
        element.jSetPinDescription(IN_FS, "Sample rate (Hz, optional for VSWaveform)");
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
        inCutoff = (VSDouble) element.getPinInputReference(IN_CUTOFF);
        inFs = (VSDouble) element.getPinInputReference(IN_FS);
    }

    public void initOutputPins() {
        element.setPinOutputReference(OUT_WAVEFORM, outWaveform);
        element.setPinOutputReference(OUT_ARRAY, outArray);
    }

    public void setPropertyEditor() {
        element.jAddPEItem("Order", order, 1, 8);
        element.jAddPEItem("Cutoff (Hz)", defaultCutoff, 1e-6, 1e9);
        element.jAddPEItem("Sample Rate (Hz)", defaultFs, 1e-3, 1e9);
        element.jAddPEItem("Highpass", highpass, 0, 0);
        element.jAddPEItem("Zero-Phase (filtfilt)", zeroPhase, 0, 0);
    }

    public void process() {
        if (inSignal == null) {
            return;
        }
        double[] samples;
        double t0 = 0.0;
        double fs = inFs != null && inFs.getValue() > 0.0 ? inFs.getValue() : defaultFs.getValue();
        if (inSignal instanceof VSWaveform) {
            VSWaveform wf = (VSWaveform) inSignal;
            samples = wf.getSamplesUnsafe();
            t0 = wf.getT0();
            fs = wf.getSampleRate();
        } else if (inSignal instanceof VS1DDouble) {
            samples = ((VS1DDouble) inSignal).getValues();
        } else {
            return;
        }
        if (samples == null || samples.length == 0) {
            return;
        }
        double fc = inCutoff != null && inCutoff.getValue() > 0.0 ? inCutoff.getValue() : defaultCutoff.getValue();
        if (fc <= 0.0 || fc >= 0.5 * fs) {
            return;
        }
        int ord = Math.max(1, Math.min(8, order.getValue()));
        DigitalFilters.IirFilter filter = highpass.getValue()
                ? DigitalFilters.butterworthHighpass(ord, fc, fs)
                : DigitalFilters.butterworthLowpass(ord, fc, fs);
        double[] filtered = zeroPhase.getValue() ? filter.filterZeroPhase(samples) : filter.processBlock(samples);
        outWaveform.setWaveform(t0, 1.0 / fs, filtered, null);
        outArray.setValues(filtered);
        element.notifyPin(OUT_WAVEFORM);
        element.notifyPin(OUT_ARRAY);
    }
}
