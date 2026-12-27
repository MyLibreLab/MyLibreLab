package com.github.mylibrelab;

import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Locale;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import org.tinylog.Logger;

import com.github.mylibrelab.analysis.DiagramAnalyzer;
import com.github.mylibrelab.analysis.DiagramDiffEngine;
import com.github.mylibrelab.benchmark.PerformanceBenchmark;
import com.github.mylibrelab.event.EventBus;
import com.github.mylibrelab.lifecycle.AppLifecycleManager;
import com.github.mylibrelab.mcp.McpBridgeServer;
import com.github.mylibrelab.model.DiagramConverter;
import com.github.mylibrelab.model.DiagramDocument;
import com.github.mylibrelab.model.DiagramJsonCodec;
import com.github.mylibrelab.model.VLogicBinaryCodec;
import com.github.mylibrelab.project.Project;
import com.github.mylibrelab.project.VirtualMachine;
import com.github.mylibrelab.resources.ErrorType;
import com.github.mylibrelab.resources.Resources;
import com.github.mylibrelab.settings.StartupSettings;
import com.github.mylibrelab.testing.VmTestRunner;
import com.github.mylibrelab.ui.FontPreloader;
import com.github.mylibrelab.ui.dialog.LicenceAgreementDialog;
import com.github.mylibrelab.web.WebFrontPanelServer;

import VisualLogic.FrameMain;
import VisualLogic.Tools;

public class MyLibreLab {

    private static final String FLAG_JSON = "--json";

    private static JFrame frame;

    public static void main(final String[] args) {
        Locale.setDefault(Locale.ENGLISH);
        if (handleCliConvert(args) || handleCliAnalyze(args) || handleCliDiff(args)
                || handleCliTest(args) || handleCliBenchmark(args) || handleCliMcp(args)
                || handleCliWebPanel(args)) {
            return;
        }
        parseArguments(args);

        AppLifecycleManager.INSTANCE.notifyApplicationStarted();

        if (!checkLicenceAgreement()) {
            Logger.error(Resources.getErrorMessage(ErrorType.LICENCE_DECLINED));
            stopApplication();
            return;
        }

        try {
            FrameMain.userURL = getApplicationDirectory().toUri().toURL();
        } catch (MalformedURLException ex) {
            Logger.error(ex);
        }

        SwingUtilities.invokeLater(() -> {
            installLookAndFeel();
            FrameMain.frm = new FrameMain(args);
            frame = FrameMain.frm;
            frame.addWindowListener(new WindowAdapter() {
                @Override
                public void windowClosing(WindowEvent e) {
                    AppLifecycleManager.INSTANCE.notifyAppFrameClosing();
                }
            });
            AppLifecycleManager.INSTANCE.notifyAppFrameCreated();

            String projectPath = args.length > 1 ? args[1] : null;

            if (projectPath != null) {
                openMainVm(projectPath);
            } else {
                FrameMain.frm.setVisible(true);
            }
            AppLifecycleManager.INSTANCE.notifyAppFrameOpened();
            FontPreloader.start();
        });
        // Necessary because the legacy code uses System#exit(int) in a lot of places
        // which makes
        // notifying the AppLifeCycleManager difficult.
        Runtime.getRuntime().addShutdownHook(new Thread(MyLibreLab::stopApplication));
    }

    private static void openMainVm(final String projectPath) {
        try {
            String mainVm = Project.load(Path.of(projectPath)).getMainVm().map(VirtualMachine::getName).orElse("");
            FrameMain.frm.openFileAsFront(projectPath, mainVm);
        } catch (IOException | InvalidPathException e) {
            Logger.error(e);
            Tools.showMessage(e.toString());
            FrameMain.frm.setVisible(true);
        }
    }

    private static void installLookAndFeel() {
        if (com.github.weisj.darklaf.LafManager.isInstalled()) {
            return;
        }
        try {
            com.github.weisj.darklaf.LafManager.install();
        } catch (Exception e) {
            Logger.error(e, "Failed to initialize darklaf theme, falling back to cross-platform LaF");
            try {
                UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
            } catch (Exception fallbackException) {
                Logger.error(fallbackException, "Failed to install fallback LookAndFeel");
            }
        }
    }

    public static JFrame getFrame() {
        return frame;
    }

    private static void stopApplication() {
        if (frame != null && frame.isDisplayable()) {
            // Necessary if the legacy frame gets closed first.
            AppLifecycleManager.INSTANCE.notifyAppFrameClosing();
        }
        AppLifecycleManager.INSTANCE.notifyApplicationStopping();
        try {
            EventBus.shutDown();
        } catch (InterruptedException e) {
            Logger.error(e);
            Thread.currentThread().interrupt();
        }
    }

    private static Path getApplicationDirectory() {
        Path applicationPath = Path.of(System.getProperty("user.home"), "VisualLogic");
        if (!Files.exists(applicationPath)) {
            try {
                Files.createDirectory(applicationPath);
            } catch (IOException e) {
                Tools.showMessage(String.format("%s %s", Resources.getErrorMessage(ErrorType.DIRECTORY_NOT_FOUND),
                        applicationPath.toAbsolutePath().toString()));
            }
        }
        return applicationPath;
    }

    private static boolean checkLicenceAgreement() {
        if (Boolean.getBoolean("mylibrelab.acceptLicense")) {
            StartupSettings.INSTANCE.setLicenceAccepted(true);
            return true;
        }
        if (!StartupSettings.INSTANCE.getLicenceAccepted()) {
            LicenceAgreementDialog.Result result = LicenceAgreementDialog.showLicenceDialog(null);
            StartupSettings.INSTANCE.setLicenceAccepted(LicenceAgreementDialog.Result.ACCEPT == result);
        }
        return StartupSettings.INSTANCE.getLicenceAccepted();
    }

    private static boolean handleCliConvert(final String[] args) {
        if (args.length >= 3 && "--convert".equalsIgnoreCase(args[0])) {
            try {
                DiagramConverter.convert(Path.of(args[1]), Path.of(args[2]));
                Logger.info("Converted {} -> {}", args[1], args[2]);
            } catch (IOException | InvalidPathException ex) {
                Logger.error(ex, "Failed to convert {} -> {}", args[1], args[2]);
                System.exit(1);
            }
            return true;
        }
        return false;
    }

    private static boolean handleCliAnalyze(final String[] args) {
        if (args.length >= 2 && "--analyze".equalsIgnoreCase(args[0])) {
            try {
                Path target = Path.of(args[1]);
                DiagramDocument doc = target.toString().toLowerCase(Locale.ROOT).endsWith(".json")
                        ? DiagramJsonCodec.read(target)
                        : VLogicBinaryCodec.read(target);
                DiagramAnalyzer.AnalysisReport report = DiagramAnalyzer.analyze(doc);
                boolean json = args.length >= 3 && FLAG_JSON.equalsIgnoreCase(args[2]);
                Logger.info("\n{}", json ? report.toJson() : report.toTextSummary());
                if (report.errorCount() > 0) {
                    System.exit(1);
                }
            } catch (IOException | InvalidPathException ex) {
                Logger.error(ex, "Failed to analyze {}", args[1]);
                System.exit(1);
            }
            return true;
        }
        return false;
    }

    private static boolean handleCliDiff(final String[] args) {
        if (args.length >= 3 && "--diff".equalsIgnoreCase(args[0])) {
            try {
                DiagramDiffEngine.DiffReport report = DiagramDiffEngine.diff(Path.of(args[1]), Path.of(args[2]));
                boolean json = args.length >= 4 && FLAG_JSON.equalsIgnoreCase(args[3]);
                Logger.info("\n{}", json ? report.toJson() : report.toTextSummary());
            } catch (IOException | InvalidPathException ex) {
                Logger.error(ex, "Failed to diff {} vs {}", args[1], args[2]);
                System.exit(1);
            }
            return true;
        }
        return false;
    }

    private static boolean handleCliTest(final String[] args) {
        if (args.length >= 2 && "--test".equalsIgnoreCase(args[0])) {
            try {
                Path specFile = Path.of(args[1]);
                VmTestRunner.SuiteReport report = VmTestRunner.runSuite(
                        specFile.getFileName().toString(), VmTestRunner.loadSpecs(specFile));
                Logger.info("VM Test Suite {}: {}/{} passed",
                        report.suiteName(), report.passedCount(), report.results().size());
                if (args.length >= 4 && "--junit".equalsIgnoreCase(args[2])) {
                    report.writeJUnitXml(Path.of(args[3]));
                }
                if (!report.allPassed()) {
                    System.exit(1);
                }
            } catch (IOException | InvalidPathException ex) {
                Logger.error(ex, "Failed to run VM test suite {}", args[1]);
                System.exit(1);
            }
            return true;
        }
        return false;
    }

    private static boolean handleCliBenchmark(final String[] args) {
        if (args.length >= 1 && "--benchmark".equalsIgnoreCase(args[0])) {
            int samples = 200_000;
            boolean json = false;
            for (int i = 1; i < args.length; i++) {
                if (FLAG_JSON.equalsIgnoreCase(args[i])) {
                    json = true;
                } else {
                    try {
                        samples = Integer.parseInt(args[i]);
                    } catch (NumberFormatException ignored) {
                        // keep default sample count
                    }
                }
            }
            PerformanceBenchmark.BenchmarkReport rep = PerformanceBenchmark.run(samples);
            Logger.info("\n{}", json ? rep.toJson() : rep.toTextSummary());
            return true;
        }
        return false;
    }

    @SuppressWarnings("java:S106")
    private static boolean handleCliMcp(final String[] args) {
        if (args.length >= 1 && "--mcp".equalsIgnoreCase(args[0])) {
            try {
                McpBridgeServer.serveStdio(System.in, System.out);
            } catch (IOException ex) {
                Logger.error(ex, "MCP bridge terminated with error");
                System.exit(1);
            }
            return true;
        }
        return false;
    }

    private static boolean handleCliWebPanel(final String[] args) {
        if (args.length >= 2 && "--web-panel".equalsIgnoreCase(args[0])) {
            int port = 8088;
            if (args.length >= 4 && "--port".equalsIgnoreCase(args[2])) {
                port = Integer.parseInt(args[3]);
            }
            try {
                DiagramDocument doc = DiagramDiffEngine.loadDiagram(Path.of(args[1]));
                WebFrontPanelServer srv = new WebFrontPanelServer(port, null, doc);
                srv.start();
                Logger.info("WEB_PANEL_URL={}", srv.getUrl());
                Thread.currentThread().join();
            } catch (IOException | InterruptedException ex) {
                Logger.error(ex, "Web front-panel server failed");
                Thread.currentThread().interrupt();
                System.exit(1);
            }
            return true;
        }
        return false;
    }

    private static void parseArguments(final String[] args) {
        for (int i = 0; i < args.length; i++) {
            Logger.debug("Arg[" + i + "]=" + args[i]);
        }
        if (args.length > 0) {
            FrameMain.elementPath = args[0];
            Tools.elementPath = FrameMain.elementPath;
        }
    }
}
