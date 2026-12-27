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

import com.github.mylibrelab.ui.plot.ScientificPlotPanel;
import com.github.mylibrelab.variables.VSWaveform;

import VisualLogic.PanelIF;
import VisualLogic.variables.VS1DDouble;
import VisualLogic.variables.VSObject;
import tools.JVSMain;

public class ScientificWaveformGraphPanel extends JVSMain implements PanelIF {
    private final ScientificPlotPanel plot = new ScientificPlotPanel();
    private VSObject lastCh1;
    private VSObject lastCh2;

    public void init() {
        initPins(0, 0, 0, 0);
        setSize(420, 260);
        element.jSetResizable(true);
        element.jSetResizeSynchron(false);
        JPanel front = element.getFrontPanel();
        front.setLayout(new BorderLayout());
        plot.setAxisLabels("Time [s]", "Amplitude");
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
        if (pinIndex == 2) {
            boolean logY = value > 0.5;
            SwingUtilities.invokeLater(() -> plot.setLogY(logY));
            return;
        }
        if (pinIndex == 0 && obj instanceof VSObject) {
            lastCh1 = (VSObject) obj;
        } else if (pinIndex == 1 && obj instanceof VSObject) {
            lastCh2 = (VSObject) obj;
        }
        SwingUtilities.invokeLater(this::refreshPlot);
    }

    private void refreshPlot() {
        plot.clearTraces();
        addSignal("CH1", lastCh1);
        addSignal("CH2", lastCh2);
    }

    private void addSignal(String name, VSObject obj) {
        if (obj instanceof VSWaveform) {
            plot.addWaveform(name, (VSWaveform) obj);
        } else if (obj instanceof VS1DDouble) {
            double[] y = ((VS1DDouble) obj).getValues();
            if (y != null && y.length > 0) {
                double[] x = new double[y.length];
                for (int i = 0; i < y.length; i++) {
                    x[i] = i;
                }
                plot.addTrace(name, x, y);
            }
        }
    }
}
