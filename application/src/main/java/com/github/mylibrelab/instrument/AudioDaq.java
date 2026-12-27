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

package com.github.mylibrelab.instrument;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Map;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;
import javax.sound.sampled.TargetDataLine;

import com.github.mylibrelab.variables.VSWaveform;

/**
 * Zero-hardware audio-interface DAQ ({@code javax.sound.sampled}) turning any standard sound card
 * or USB audio interface into a 16-bit signed PCM waveform digitizer and function generator, plus
 * deterministic synthetic waveform synthesis for offline bench simulation.
 */
public final class AudioDaq {

    public static final float DEFAULT_SAMPLE_RATE = 44_100.0f;
    private static final double PCM16_SCALE = 32767.0;

    private AudioDaq() {}

    public enum WaveShape {
        SINE,
        SQUARE,
        TRIANGLE,
        SAWTOOTH,
        CHIRP
    }

    /**
     * Generates a calibrated {@link VSWaveform} test signal (for speaker/DAC output or offline
     * simulation without external hardware).
     */
    public static VSWaveform synthesize(final WaveShape shape, final double frequencyHz,
            final double amplitude, final double sampleRateHz, final int sampleCount) {
        double[] samples = new double[sampleCount];
        double dt = 1.0 / sampleRateHz;
        for (int i = 0; i < sampleCount; i++) {
            double t = i * dt;
            double phase = (t * frequencyHz) % 1.0;
            samples[i] = amplitude * evaluateShape(shape, phase, t, frequencyHz, sampleCount * dt);
        }
        return new VSWaveform(0.0, dt, samples,
                Map.of("unit", "V", "source", "AudioDaq:" + shape.name()));
    }

    /**
     * Encodes normalized {@code [-1.0, 1.0]} samples to little-endian signed 16-bit mono PCM bytes.
     */
    public static byte[] encodePcm16(final double[] samples) {
        ByteBuffer buf = ByteBuffer.allocate(samples.length * 2).order(ByteOrder.LITTLE_ENDIAN);
        for (double s : samples) {
            double clamped = Math.max(-1.0, Math.min(1.0, s));
            buf.putShort((short) Math.round(clamped * PCM16_SCALE));
        }
        return buf.array();
    }

    /**
     * Decodes little-endian signed 16-bit mono PCM bytes into normalized {@code [-1.0, 1.0]} samples.
     */
    public static double[] decodePcm16(final byte[] pcmBytes) {
        int count = pcmBytes.length / 2;
        double[] samples = new double[count];
        ByteBuffer buf = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN);
        for (int i = 0; i < count; i++) {
            samples[i] = buf.getShort() / PCM16_SCALE;
        }
        return samples;
    }

    /**
     * Captures a mono waveform directly from the default system audio input (microphone / line-in).
     */
    public static VSWaveform captureFromMicrophone(final float sampleRateHz, final int sampleCount)
            throws LineUnavailableException {
        AudioFormat fmt = new AudioFormat(sampleRateHz, 16, 1, true, false);
        DataLine.Info info = new DataLine.Info(TargetDataLine.class, fmt);
        try (TargetDataLine line = (TargetDataLine) AudioSystem.getLine(info)) {
            line.open(fmt);
            line.start();
            byte[] raw = new byte[sampleCount * 2];
            int read = 0;
            while (read < raw.length) {
                int n = line.read(raw, read, raw.length - read);
                if (n <= 0) {
                    break;
                }
                read += n;
            }
            line.stop();
            return new VSWaveform(System.currentTimeMillis() / 1000.0, 1.0 / sampleRateHz,
                    decodePcm16(raw), Map.of("source", "AudioDaq:Microphone"));
        }
    }

    /**
     * Plays a {@link VSWaveform} out through the default system audio DAC (speaker / line-out).
     */
    public static void playWaveform(final VSWaveform waveform) throws LineUnavailableException {
        float sr = (float) Math.max(8000.0, 1.0 / Math.max(1e-9, waveform.getDt()));
        AudioFormat fmt = new AudioFormat(sr, 16, 1, true, false);
        DataLine.Info info = new DataLine.Info(SourceDataLine.class, fmt);
        byte[] pcm = encodePcm16(waveform.getSamples());
        try (SourceDataLine line = (SourceDataLine) AudioSystem.getLine(info)) {
            line.open(fmt);
            line.start();
            line.write(pcm, 0, pcm.length);
            line.drain();
            line.stop();
        }
    }

    private static double evaluateShape(final WaveShape shape, final double phase, final double t,
            final double freqHz, final double durationSec) {
        return switch (shape) {
            case SINE -> Math.sin(2.0 * Math.PI * phase);
            case SQUARE -> phase < 0.5 ? 1.0 : -1.0;
            case TRIANGLE -> 4.0 * Math.abs(phase - 0.5) - 1.0;
            case SAWTOOTH -> 2.0 * phase - 1.0;
            case CHIRP -> {
                double fEnd = freqHz * 4.0;
                double k = (fEnd - freqHz) / Math.max(1e-9, durationSec);
                yield Math.sin(2.0 * Math.PI * (freqHz * t + 0.5 * k * t * t));
            }
        };
    }
}
