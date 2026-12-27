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

package com.github.mylibrelab.dsp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.github.mylibrelab.variables.VSError;
import com.github.mylibrelab.variables.VSWaveform;

import VisualLogic.ExternalIF;
import VisualLogic.VSDataType;

class DspAndWaveformTest {

    @TempDir
    Path tempDir;

    @Test
    void waveformAndErrorTypesSerializeAndRegisterInDataTypeRegistry() throws IOException {
        double[] samples = {0.0, 0.5, 1.0, 0.5, 0.0};
        VSWaveform wf = new VSWaveform(1000.5, 0.001, samples, Map.of("unit", "V", "channel", "AI0"));
        assertEquals(ExternalIF.C_WAVEFORM, VSDataType.getDataType(wf));
        assertEquals(1000.0, wf.getSampleRate(), 1e-9);
        assertEquals("V", wf.getAttribute("unit"));
        assertEquals(2, wf.slice(1, 2).getLength());

        Path wfFile = tempDir.resolve("wf.bin");
        try (FileOutputStream fos = new FileOutputStream(wfFile.toFile())) {
            wf.saveToStream(fos);
        }
        VSWaveform loadedWf = new VSWaveform();
        try (FileInputStream fis = new FileInputStream(wfFile.toFile())) {
            loadedWf.loadFromStream(fis);
        }
        assertTrue(wf.equals(loadedWf));

        VSError err = VSError.error(-1073807339, "SCPI.Query: Timeout");
        assertEquals(ExternalIF.C_ERROR, VSDataType.getDataType(err));
        VSError downstream = VSError.ok();
        assertTrue(downstream.propagateFrom(err));
        assertEquals(-1073807339, downstream.getCode());
        assertEquals("SCPI.Query: Timeout", downstream.getSource());
        assertFalse(VSError.ok().isError());
    }

    @Test
    void butterworthAndChebyshevFiltersMatchAnalyticalResponseAndThroughput() {
        double fs = 10_000.0;
        double fc = 1_000.0;
        DigitalFilters.IirFilter butter4 = DigitalFilters.butterworthLowpass(4, fc, fs);

        // 4th-order Butterworth has -3.01 dB (1/sqrt(2)) at cutoff and >= 35 dB attenuation at 3*fc
        assertEquals(1.0, butter4.magnitudeResponse(10.0, fs), 1e-3);
        assertEquals(1.0 / Math.sqrt(2.0), butter4.magnitudeResponse(fc, fs), 1e-3);
        assertTrue(butter4.magnitudeResponse(3_000.0, fs) < 0.02);

        DigitalFilters.IirFilter hp = DigitalFilters.butterworthHighpass(2, 1_000.0, fs);
        assertTrue(hp.magnitudeResponse(50.0, fs) < 0.01);
        assertEquals(1.0 / Math.sqrt(2.0), hp.magnitudeResponse(1_000.0, fs), 1e-3);
        assertTrue(hp.magnitudeResponse(4_000.0, fs) > 0.98);

        DigitalFilters.IirFilter cheb = DigitalFilters.chebyshev1Lowpass(4, 1.0, 1_000.0, fs);
        assertTrue(cheb.magnitudeResponse(2_000.0, fs) < 0.03);

        DigitalFilters.IirFilter notch = DigitalFilters.notchBiquad(50.0, 10.0, 1_000.0);
        assertTrue(notch.magnitudeResponse(50.0, 1_000.0) < 1e-6);
        assertTrue(notch.magnitudeResponse(200.0, 1_000.0) > 0.99);

        // Zero-phase filtfilt removes high-frequency tone while preserving low-frequency tone
        int n = 4096;
        double[] sig = new double[n];
        for (int i = 0; i < n; i++) {
            double t = i / fs;
            sig[i] = Math.sin(2.0 * Math.PI * 100.0 * t) + 0.8 * Math.sin(2.0 * Math.PI * 3_500.0 * t);
        }
        double[] cleaned = butter4.filterZeroPhase(sig);
        double maxErr = 0.0;
        for (int i = 500; i < n - 500; i++) {
            double expected = Math.sin(2.0 * Math.PI * 100.0 * (i / fs));
            maxErr = Math.max(maxErr, Math.abs(cleaned[i] - expected));
        }
        assertTrue(maxErr < 0.05, "Zero-phase lowpass residual error too large: " + maxErr);

        // Throughput benchmark: 100k samples through 4th-order IIR
        double[] block = new double[100_000];
        for (int i = 0; i < block.length; i++) {
            block[i] = Math.sin(0.01 * i);
        }
        long t0 = System.nanoTime();
        double[] out = butter4.processBlock(block);
        long elapsedNs = System.nanoTime() - t0;
        double msps = (block.length / 1e6) / (elapsedNs / 1e9);
        assertEquals(block.length, out.length);
        assertTrue(msps > 1.0, "Expected >= 1 MS/s IIR throughput, got " + msps + " MS/s");
    }

    @Test
    void fftWelchPsdAndWindowsRecoverToneFrequencyAndAmplitude() {
        double fs = 4_096.0;
        double toneHz = 256.0;
        double amp = 2.5;
        int n = 4096;
        double[] signal = new double[n];
        for (int i = 0; i < n; i++) {
            signal[i] = amp * Math.sin(2.0 * Math.PI * toneHz * i / fs);
        }

        // Exact FFT -> IFFT round-trip
        double[] re = signal.clone();
        double[] im = new double[n];
        SpectralAnalysis.fft(re, im);
        SpectralAnalysis.ifft(re, im);
        for (int i = 0; i < n; i += 64) {
            assertEquals(signal[i], re[i], 1e-9);
        }

        SpectralAnalysis.Spectrum ampSpec = SpectralAnalysis.amplitudeSpectrum(signal, fs, WindowFunctions.Type.HANN);
        assertEquals(toneHz, ampSpec.peakFrequencyHz(), 1.0);
        int toneBin = (int) Math.round(toneHz * n / fs);
        assertEquals(amp, ampSpec.getValues()[toneBin], 0.05);

        SpectralAnalysis.Spectrum psd = SpectralAnalysis.welchPsd(
                signal, fs, 512, 256, WindowFunctions.Type.HAMMING);
        assertEquals(toneHz, psd.peakFrequencyHz(), fs / 512.0);

        double[] kaiser = WindowFunctions.generate(WindowFunctions.Type.KAISER, 65, 8.6);
        assertEquals(1.0, kaiser[32], 1e-9);
        assertTrue(kaiser[0] < 0.01);
    }

    @Test
    void curveFittingAndSignalStatisticsMatchAnalyticalSolutions() {
        double[] x = {0, 1, 2, 3, 4, 5};
        double[] yPoly = new double[x.length];
        double[] yExp = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            yPoly[i] = 1.5 - 2.0 * x[i] + 0.75 * x[i] * x[i];
            yExp[i] = 3.2 * Math.exp(-0.4 * x[i]);
        }

        CurveFitting.PolynomialFit quad = CurveFitting.fitPolynomial(x, yPoly, 2);
        assertEquals(1.5, quad.getCoefficients()[0], 1e-9);
        assertEquals(-2.0, quad.getCoefficients()[1], 1e-9);
        assertEquals(0.75, quad.getCoefficients()[2], 1e-9);
        assertEquals(1.0, quad.getRSquared(), 1e-9);

        CurveFitting.ExponentialFit expFit = CurveFitting.fitExponential(x, yExp);
        assertEquals(3.2, expFit.amplitude(), 1e-6);
        assertEquals(-0.4, expFit.rate(), 1e-6);
        assertEquals(1.0, expFit.rSquared(), 1e-9);

        double[] wave = {0, 2, 5, 2, 0, 1, 4, 1, 0, 3, 7, 3, 0};
        SignalStatistics.Summary stats = SignalStatistics.summarize(wave);
        assertEquals(13, stats.count());
        assertEquals(0.0, stats.min(), 1e-9);
        assertEquals(7.0, stats.max(), 1e-9);
        assertEquals(7.0, stats.peakToPeak(), 1e-9);

        SignalStatistics.Histogram hist = SignalStatistics.histogram(wave, 4);
        int total = 0;
        for (int c : hist.getCounts()) {
            total += c;
        }
        assertEquals(wave.length, total);

        List<SignalStatistics.Peak> peaks = SignalStatistics.findPeaks(wave, 3.5, 3);
        assertEquals(3, peaks.size());
        assertEquals(2, peaks.get(0).index());
        assertEquals(6, peaks.get(1).index());
        assertEquals(10, peaks.get(2).index());
    }
}
