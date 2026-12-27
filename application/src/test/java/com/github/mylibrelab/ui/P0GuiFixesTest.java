package com.github.mylibrelab.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.github.mylibrelab.ui.plot.ScientificPlotPanel;

import VisualLogic.FrameMain;

class P0GuiFixesTest {

    @Test
    void copyMissingUserdefElementsPreservesExistingAndCopiesNew(@TempDir final Path tmp) throws Exception {
        Path src = tmp.resolve("src");
        Path dst = tmp.resolve("dst");
        Files.createDirectories(src.resolve("existingElem"));
        Files.writeString(src.resolve("existingElem/file.txt"), "bundled-version", StandardCharsets.UTF_8);
        Files.createDirectories(src.resolve("newElem"));
        Files.writeString(src.resolve("newElem/file.txt"), "new-template", StandardCharsets.UTF_8);

        Files.createDirectories(dst.resolve("existingElem"));
        Files.writeString(dst.resolve("existingElem/file.txt"), "user-custom", StandardCharsets.UTF_8);

        int copied = FrameMain.copyMissingUserdefElements(src.toFile(), dst.toFile());
        assertEquals(1, copied);
        assertEquals("user-custom", Files.readString(dst.resolve("existingElem/file.txt"), StandardCharsets.UTF_8));
        assertEquals("new-template", Files.readString(dst.resolve("newElem/file.txt"), StandardCharsets.UTF_8));
    }

    @Test
    void scientificPlotSupportsLogYAndCleanPngExport(@TempDir final Path tmp) throws Exception {
        ScientificPlotPanel plot = new ScientificPlotPanel();
        plot.setAxisLabels("Frequency [Hz]", "Magnitude [V]");
        double[] x = {10, 100, 1000, 10000};
        double[] y = {1.0, 0.5, 0.05, 0.002};
        plot.addTrace("Filter Response", x, y);
        assertFalse(plot.isLogY());
        plot.setLogY(true);
        assertTrue(plot.isLogY());
        assertEquals(1, plot.getTraces().size());

        Path png = tmp.resolve("log_plot.png");
        plot.exportPng(png, 800, 480);
        assertTrue(Files.size(png) > 1000);
    }
}
