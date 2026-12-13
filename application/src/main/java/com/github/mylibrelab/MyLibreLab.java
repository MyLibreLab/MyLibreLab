package com.github.mylibrelab;

import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.WindowConstants;

import org.tinylog.Logger;

import com.github.mylibrelab.event.EventBus;
import com.github.mylibrelab.lifecycle.AppLifecycleManager;
import com.github.mylibrelab.resources.ErrorType;
import com.github.mylibrelab.resources.Resources;
import com.github.mylibrelab.settings.StartupSettings;
import com.github.mylibrelab.ui.component.AppContentPane;
import com.github.mylibrelab.ui.dialog.LicenceAgreementDialog;
import com.github.mylibrelab.ui.menu.ActionMenuBar;

import VisualLogic.FrameMain;
import VisualLogic.ProjectProperties;
import VisualLogic.Tools;

public class MyLibreLab {

    private static JFrame frame;

    public static void main(final String[] args) {
        Locale.setDefault(Locale.ENGLISH);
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
            // Launch old application for now.
            FrameMain.frm = new FrameMain(args);

            String projectPath = args.length > 1 ? args[1] : null;

            if (projectPath != null) {
                ProjectProperties props = Tools.openProjectFile(new File(projectPath));
                FrameMain.frm.openFileAsFront(projectPath, props.mainVM);
            } else {
                FrameMain.frm.setVisible(true);
            }
        });
        SwingUtilities.invokeLater(() -> {
            installLookAndFeel();
            frame = new JFrame();

            // Only hide for now. The application lifecycle is still bound to
            // the legacy frames lifetime. Because persistent components are weakly
            // referenced we also don't want to dispose the frame (though they will be saved
            // none the less). Ideally a persistent component should be bound to the
            // lifetime of
            // it's parent frame which currently is hard to estimate whether we need to have
            // such
            // capability as this would only be beneficial for complex dialogs.
            frame.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
            frame.addWindowListener(new WindowAdapter() {
                @Override
                public void windowClosing(WindowEvent e) {
                    AppLifecycleManager.INSTANCE.notifyAppFrameClosing();
                }
            });
            frame.setContentPane(new AppContentPane());
            frame.setJMenuBar(new ActionMenuBar());
            frame.setTitle("MyLibreLab");
            frame.pack();
            frame.setLocationRelativeTo(null);

            AppLifecycleManager.INSTANCE.notifyAppFrameCreated();
            frame.setVisible(true);
            AppLifecycleManager.INSTANCE.notifyAppFrameOpened();
        });

        // Necessary because the legacy code uses System#exit(int) in a lot of places
        // which makes
        // notifying the AppLifeCycleManager difficult.
        Runtime.getRuntime().addShutdownHook(new Thread(MyLibreLab::stopApplication));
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
