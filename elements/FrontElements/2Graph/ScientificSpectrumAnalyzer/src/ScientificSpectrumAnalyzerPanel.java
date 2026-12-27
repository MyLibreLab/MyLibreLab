/*
 * Copyright (C) 2026 MyLibreLab
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

import java.awt.BorderLayout;

import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import com.github.mylibrelab.dsp.SpectralAnalysis;
import com.github.mylibrelab.ui.plot.ScientificPlotPanel;

import VisualLogic.PanelIF;
import tools.JVSMain;

public class ScientificSpectrumAnalyzerPanel extends JVSMain implements PanelIF {
    private final ScientificPlotPanel plot = new ScientificPlotPanel();

    public void init() {
        initPins(0, 0, 0, 0);
        setSize(420, 260);
        element.jSetResizable(true);
        element.jSetResizeSynchron(false);
        JPanel front = element.getFrontPanel();
        front.setLayout(new BorderLayout());
        plot.setAxisLabels("Frequency [Hz]", "PSD");
        plot.setLogY(true);
        front.add(plot, BorderLayout.CENTER);
        front.revalidate();
    }

    public void onDispose() {
        JPanel front = element.getFrontPanel();
        if (front != null) {
            front.remove(plot);
        }
    }

    public void processPanel(int pinIndex, double value, Object obj) {
        if (obj instanceof SpectralAnalysis.Spectrum) {
            SpectralAnalysis.Spectrum spec = (SpectralAnalysis.Spectrum) obj;
            SwingUtilities.invokeLater(() -> {
                plot.clearTraces();
                plot.addTrace("Welch PSD", spec.getFrequenciesHz(), spec.getValues());
            });
        }
    }
}
