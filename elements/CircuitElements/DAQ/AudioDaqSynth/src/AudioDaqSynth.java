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

import com.github.mylibrelab.instrument.AudioDaq;
import com.github.mylibrelab.variables.VSWaveform;

import VisualLogic.ExternalIF;
import VisualLogic.variables.VS1DDouble;
import VisualLogic.variables.VSDouble;
import VisualLogic.variables.VSInteger;
import tools.JVSMain;

public class AudioDaqSynth extends JVSMain {
    private static final int OUT_WAVEFORM = 0;
    private static final int OUT_ARRAY = 1;
    private static final int IN_FREQ = 2;
    private static final int IN_AMP = 3;

    private Image image;
    private final VSDouble defaultFreq = new VSDouble(440.0);
    private final VSDouble defaultAmp = new VSDouble(1.0);
    private final VSInteger sampleCount = new VSInteger(1024);
    private final VSWaveform outWaveform = new VSWaveform();
    private final VS1DDouble outArray = new VS1DDouble(0);
    private VSDouble inFreq;
    private VSDouble inAmp;

    public void init() {
        setName("Audio DAQ Generator");
        image = element.jLoadImage(element.jGetSourcePath() + "icon.png");
        initPins(0, 2, 0, 2);
        initPinVisibility(false, true, false, true);
        setSize(60, 54);
        element.jInitPins();
        setPin(OUT_WAVEFORM, ExternalIF.C_WAVEFORM, ExternalIF.PIN_OUTPUT);
        setPin(OUT_ARRAY, ExternalIF.C_ARRAY1D_DOUBLE, ExternalIF.PIN_OUTPUT);
        setPin(IN_FREQ, ExternalIF.C_DOUBLE, ExternalIF.PIN_INPUT);
        setPin(IN_AMP, ExternalIF.C_DOUBLE, ExternalIF.PIN_INPUT);
        element.jSetPinDescription(OUT_WAVEFORM, "Generated VSWaveform");
        element.jSetPinDescription(OUT_ARRAY, "Generated 1D double array");
        element.jSetPinDescription(IN_FREQ, "Frequency (Hz)");
        element.jSetPinDescription(IN_AMP, "Amplitude");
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
        inFreq = (VSDouble) element.getPinInputReference(IN_FREQ);
        inAmp = (VSDouble) element.getPinInputReference(IN_AMP);
    }

    public void initOutputPins() {
        element.setPinOutputReference(OUT_WAVEFORM, outWaveform);
        element.setPinOutputReference(OUT_ARRAY, outArray);
    }

    public void setPropertyEditor() {
        element.jAddPEItem("Frequency (Hz)", defaultFreq, 1.0, 20000.0);
        element.jAddPEItem("Amplitude", defaultAmp, 0.0, 100.0);
        element.jAddPEItem("Samples", sampleCount, 16, 65536);
    }

    public void process() {
        double freq = inFreq != null && inFreq.getValue() > 0.0 ? inFreq.getValue() : defaultFreq.getValue();
        double amp = inAmp != null ? inAmp.getValue() : defaultAmp.getValue();
        VSWaveform wf = AudioDaq.synthesize(
                AudioDaq.WaveShape.SINE, freq, amp, AudioDaq.DEFAULT_SAMPLE_RATE, sampleCount.getValue());
        outWaveform.setWaveform(wf.getT0(), wf.getDt(), wf.getSamples(), wf.getAttributes());
        outArray.setValues(wf.getSamples());
        element.notifyPin(OUT_WAVEFORM);
        element.notifyPin(OUT_ARRAY);
    }
}
