/*
 * Copyright (C) 2020 MyLibreLab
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

package VisualLogic;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Image;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.print.PrinterException;
import java.awt.print.PrinterJob;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.beans.XMLDecoder;
import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.net.URL;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

import javax.swing.Box;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JEditorPane;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.JMenu;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.UIManager;
import javax.swing.filechooser.FileView;
import javax.swing.plaf.ColorUIResource;
import javax.swing.plaf.metal.DefaultMetalTheme;
import javax.swing.plaf.metal.OceanTheme;
import javax.swing.tree.TreePath;
import javax.tools.JavaCompiler;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

import org.tinylog.Logger;

import com.github.mylibrelab.debug.DebugMenuActions;
import com.github.mylibrelab.debug.DebugSession;
import com.github.mylibrelab.distribution.StandalonePackager;
import com.github.mylibrelab.event.EventBus;
import com.github.mylibrelab.project.OpenProjects;
import com.github.mylibrelab.project.Project;
import com.github.mylibrelab.project.ProjectListener;
import com.github.mylibrelab.project.ProjectType;
import com.github.mylibrelab.project.RecentFiles;
import com.github.mylibrelab.project.VirtualMachine;
import com.github.mylibrelab.resources.ProjectLinks;
import com.github.mylibrelab.resources.Resources;
import com.github.mylibrelab.ui.DiagramJsonActions;
import com.github.mylibrelab.ui.UIUtil;
import com.github.mylibrelab.ui.canvas.CanvasViewport;
import com.github.mylibrelab.ui.canvas.DiagramAligner;
import com.github.mylibrelab.ui.icons.AllIcons;
import com.github.mylibrelab.ui.icons.Icons;
import com.github.mylibrelab.ui.instrument.InstrumentExplorerDialog;
import com.github.mylibrelab.ui.main.DataTypeLegend;
import com.github.mylibrelab.ui.main.MainToolBar;
import com.github.mylibrelab.ui.main.MainWindowPanel;
import com.github.mylibrelab.ui.main.StartPageModule;
import com.github.mylibrelab.ui.main.StatusBar;
import com.github.mylibrelab.ui.main.WindowLayout;
import com.github.mylibrelab.ui.palette.ElementPaletteModule;
import com.github.mylibrelab.ui.palette.PaletteCatalog;
import com.github.mylibrelab.ui.palette.PaletteEntry;
import com.github.mylibrelab.ui.palette.QuickInsertPopup;
import com.github.mylibrelab.ui.runtime.DiagramAnalyzerDialog;
import com.github.mylibrelab.ui.runtime.DiagramDiffDialog;
import com.github.mylibrelab.ui.runtime.LiveProbeWatchDialog;
import com.github.mylibrelab.ui.runtime.ProfilerDialog;
import com.github.mylibrelab.ui.runtime.WebFrontPanelDialog;
import com.github.mylibrelab.ui.ux.CanvasMinimapDialog;
import com.github.mylibrelab.ui.ux.CommandPaletteDialog;
import com.github.mylibrelab.ui.ux.ContextHelpDialog;
import com.github.mylibrelab.ui.ux.ProjectTemplateDialog;
import com.github.mylibrelab.ui.ux.StandaloneBuilderDialog;
import com.github.mylibrelab.util.ExternalPrograms;

import BasisStatus.StatusGummiBandX;
import BasisStatus.StatusGummiBandXBackIF;
import ParserCode.Expression;
import Peditor.PropertyEditor;
import SimulatorSocket.MyOpenLabOwnerIF;
import de.myopenlab.update.frmUpdate;
import projectfolder.MyNode;
import projectfolder.ProjectPalette;

// import com.apple.eawt.Application;

class MyButtonX extends JButton {

    public VMEditorPanel panel;

    public MyButtonX(String caption) {
        super(caption);
    }

    public MyButtonX(Icon icon) {
        super(icon);
    }
}


public class FrameMain extends javax.swing.JFrame implements MyOpenLabOwnerIF, projectfolder.ProjectPaletteIF,
        ElementPaletteIF, VMEditorPanelIF, StatusGummiBandXBackIF {

    private final boolean oki = false;
    // public MyImage doc_image = new MyImage();
    public PanelDokumentation panelDoc;
    // public static String elementPath = ""; //NOI18N
    public static String elementPath = System.getProperty("user.dir") + File.separator + "elements";
    public String activeElement = ""; // NOI18N
    public static FrameMain frm;
    public javax.swing.Timer timer;
    private final String letztesVerzeichniss = "."; // NOI18N
    public static Image iconImage = null;
    public static URL userURL = null;
    public String oldCircuitDirectory = "/CircuitElements"; // NOI18N
    public String oldPanelDirectory = "/FrontElements"; // NOI18N
    private Element oldElement = null;
    public FrameDoc docFrame = null;
    public DialogVariableWatcher watcher = null;
    public JLabel layedLabel = new JLabel(""); // NOI18N
    public FrameErrorWarnings errorWarnings = new FrameErrorWarnings();
    public boolean frontMode = false;
    private OpenProjects openProjects = new OpenProjects();
    private final ProjectListener projectListener = new ProjectListener() {
        @Override
        public void projectOpened(Path directory) {
            SwingUtilities.invokeLater(FrameMain.this::reloadProjectPanel);
        }

        @Override
        public void projectClosed(Path directory) {
            SwingUtilities.invokeLater(FrameMain.this::reloadProjectPanel);
        }
    };
    String driverPath;
    // public Console console= new Console();
    public List<Basis> desktop = new ArrayList<>();
    public boolean modePanel = false;
    public Settings settings = new Settings();
    // private FrameMain frameMain;
    private final ElementPaletteModule elementPalette;
    private final StartPageModule startPage;
    private final MainWindowPanel mainPanel;
    private final projectfolder.ProjectPalette projectPalette1;
    private final PropertyEditor propertyEditor;

    /**
     * Shows the elements for the current panel. A programmable logic controller has its own elements.
     */
    private void updatePalette() {
        Basis basis = getActualBasis();
        mainPanel.setVMsVisible(basis != null);
        if (basis == null) {
            elementPalette.show(null);
        } else if (getVMObject() == basis.getFrontBasis()) {
            elementPalette.show(isSpsProject(basis) ? "/FrontElements/MCU/Interpreter" : PaletteCatalog.FRONT);
        } else {
            elementPalette.show(
                    isSpsProject(basis) ? "/CircuitElements/MCU/StackInterpreter" : PaletteCatalog.CIRCUIT);
        }
    }

    /** Does what the user chooses on the start page. */
    private final class StartPageHandler implements StartPageModule.Handler {

        @Override
        public void createProject() {
            FrameMain.this.createProject();
        }

        @Override
        public void openProject() {
            chooseProject();
        }

        @Override
        public void openFile(Path file) {
            Path project = findProject(file);
            if (project != null) {
                openProjects.open(project);
            }
            openVM(file, project);
        }

        @Override
        public void openLink(String url) {
            Tools.openUrl(FrameMain.this, url);
        }
    }

    /**
     * Returns the directory of the project which contains the file or null if there is none.
     */
    private static Path findProject(Path file) {
        Path directory = file.getParent();
        while (directory != null && !Project.isProject(directory.toFile())) {
            directory = directory.getParent();
        }
        return directory;
    }

    /**
     * Opens a VM in the background.
     *
     * @param project the directory of its project or null if it does not belong to a project.
     */
    private void openVM(Path file, Path project) {
        mainPanel.getStatusBar()
                .setTask(Resources.getString("status.opening").replace("{0}", file.getFileName().toString()));
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        new SwingWorker<Basis, Object>() {

            @Override
            protected Basis doInBackground() {
                Basis basis = addBasisToVMPanel(file.toString(), project == null ? "" : project.toString(), true);
                if (basis != null) {
                    startPage.addRecentFile(file);
                }
                return basis;
            }

            @Override
            protected void done() {
                mainPanel.getStatusBar().setTask("");
                setCursor(Cursor.getDefaultCursor());
                try {
                    Basis basis = get();
                    if (basis != null) {
                        jPaneVMPanels.setSelectedComponent(basis.ownerVMPanel);
                        // Afterwards, the user already sees the VM.
                        SwingUtilities.invokeLater(basis::createMonitors);
                    }
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                } catch (java.util.concurrent.ExecutionException ex) {
                    org.tinylog.Logger.error(ex);
                    Tools.showMessage(FrameMain.this, String.valueOf(ex.getCause()));
                }
            }
        }.execute();
    }

    /**
     * Opens the main VM of a project. It is what the user wants to see in most cases.
     */
    private void openMainVM(Path project) {
        try {
            Project.load(project).getMainVm().map(vm -> project.resolve(vm.getName()))
                    .filter(java.nio.file.Files::exists)
                    .ifPresentOrElse(vm -> openVM(vm, project), mainPanel::showProjects);
        } catch (IOException ex) {
            org.tinylog.Logger.error(ex);
            Tools.showMessage(this, ex.toString());
        }
    }

    /** What happens with the elements which the user chooses in the palette. */
    private final class PaletteHandler implements ElementPaletteModule.Handler {

        @Override
        public void startAdding(PaletteEntry element) {
            VMObject panel = getVMObject();
            if (panel != null && panel.canInsert(element)) {
                panel.newElement = element.getParameters();
            }
        }

        @Override
        public void insert(PaletteEntry element) {
            VMObject panel = getVMObject();
            if (panel != null) {
                Rectangle visible = panel.getVisibleRect();
                panel.insertElement(element, new Point((int) visible.getCenterX(), (int) visible.getCenterY()));
            }
        }

        @Override
        public void manage(PaletteEntry category) {
            showElementManager(category.getPath());
        }
    }

    /**
     * Shows a window to create, change and delete elements.
     */
    private void showElementManager(String path) {
        boolean front = path.startsWith(PaletteCatalog.FRONT);
        ElementPalette manager = new ElementPalette(this);
        manager.frameCircuit = this;
        manager.init(this, null, elementPath, front ? PaletteCatalog.FRONT : PaletteCatalog.CIRCUIT);
        manager.loadFolder(path);

        JDialog dialog = new JDialog(this, Resources.getString("palette.manage"));
        dialog.setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        dialog.add(manager);
        dialog.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                elementPalette.reload();
            }
        });
        dialog.setSize(700, 170);
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }

    /**
     * Lets the user add an element with the keyboard.
     */
    private void quickInsert() {
        VMObject panel = getVMObject();
        if (panel == null || !panel.isInsertable()) {
            return;
        }
        Rectangle visible = panel.getVisibleRect();
        Point pointer = panel.getPointer();
        Point position = pointer != null && visible.contains(pointer) ? pointer
                : new Point((int) visible.getCenterX(), (int) visible.getCenterY());
        QuickInsertPopup.show(elementPalette, panel, position, element -> panel.insertElement(element, position));
    }

    /** The project types by directory. The type is needed several times per second. */
    private final Map<String, Boolean> spsProjects = new ConcurrentHashMap<>();

    /**
     * Whether the VM is part of a project for a programmable logic controller.
     */
    private boolean isSpsProject(Basis basis) {
        if (basis.projectPath == null || basis.projectPath.isBlank()) {
            return false;
        }
        Boolean isSps = spsProjects.get(basis.projectPath);
        if (isSps == null) {
            isSps = loadIsSpsProject(basis.projectPath);
            spsProjects.put(basis.projectPath, isSps);
        }
        return isSps;
    }

    private boolean loadIsSpsProject(String projectPath) {
        try {
            return Project.load(Path.of(projectPath)).getType() == ProjectType.SPS;
        } catch (IOException ex) {
            org.tinylog.Logger.error(ex);
            Tools.showMessage(this, ex.toString());
            return false;
        }
    }

    public void reloadElementPalettes() {
        elementPalette.reload();
    }

    // ------- BEGIN INTERFACES Implementation ---------------------
    public void projectPaletteAddNewVM(MyNode node) {
        DialogVMName frmVmName = new DialogVMName(this, true);
        frmVmName.setVisible(true);

        if (DialogVMName.result) {
            // String filename = node.projectPath + node.relativePath + "/" +
            // DialogVMName.newName + ".vlogic";
            // //NOI18N
            String filename = node.projectPath + node.relativePath + File.separator + DialogVMName.newName + ".vlogic"; // NOI18N

            if (!new File(filename).exists()) {
                Basis basis = new Basis(this, FrameMain.elementPath);
                basis.saveToFile(filename, false);
                reloadProjectPanel();
            } else {
                Tools.showMessage(this,
                        java.util.ResourceBundle.getBundle("VisualLogic/Messages").getString("VM already exist") + " : "
                                + new File(filename).getName());
            }
        }
    }

    public void dirAdd(MyNode node) {
        String value = JOptionPane.showInputDialog(this,
                java.util.ResourceBundle.getBundle("VisualLogic/FrameCircuit").getString("NEW_FOLDER"),
                java.util.ResourceBundle.getBundle("VisualLogic/FrameCircuit").getString("FOLDER_NAME"),
                JOptionPane.QUESTION_MESSAGE);

        if (value != null && value.length() > 0) {
            File file = new File(node.projectPath + node.relativePath);
            String projectName = file.getPath();

            // new File(projectName + "/" + value).mkdir(); //NOI18N
            new File(projectName + File.separator + value).mkdir(); // NOI18N
            reloadProjectPanel();
        }
    }

    public void dirDelete(MyNode node) {
        File file = new File(node.projectPath + node.relativePath);
        String projectName = file.getPath();

        if (Tools.setQuestionDialog(this,
                java.util.ResourceBundle.getBundle("VisualLogic/Messages")
                        .getString("Do you really want to delete this Folder with any subFolder and Data? :") + " \""
                        + file.getName() + "\"")) {
            Tools.deleteDirectory(file);

            if (node.getLevel() != 1 || !openProjects.close(file.toPath())) {
                reloadProjectPanel();
            }
        }
    }

    public void dirRename(MyNode node) {

        if (node != null) {
            File file = new File(node.projectPath + node.relativePath);

            boolean res = setQuestionDialogYES_NO_CANCEL(this,
                    "All VMs will be closed to rename this project, Do you want to continue?");
            if (res) {
                closeAllVms();

                DialogRename frm = new DialogRename(this, true);
                frm.init(file.getName());
                frm.setVisible(true);

                if (DialogRename.result && DialogRename.newName.length() > 0) {
                    // String std = file.getParent() + "/" + frm.newName;
                    String std = file.getParent() + File.separator + DialogRename.newName;

                    boolean renamed = file.renameTo(new File(std));

                    if (renamed && node.getLevel() == 1 && openProjects.close(file.toPath())) {
                        openProjects.open(Path.of(std));
                    } else {
                        reloadProjectPanel();
                    }
                    /*
                     * node.setUserObject(new File(newFilename)); projectPalette1.jTree1.updateUI();
                     * projectPalette1.reloadFolder(node);
                     */
                    // reloadProjectPanelFolder(node);

                }
            }
        }
    }

    public static final int MODE_NOPE = 0;
    public static final int MODE_COPY_DIR = 1;
    public static final int MODE_CUT_DIR = 2;
    public static final int MODE_COPY_FILE = 3;
    public static final int MODE_CUT_FILE = 4;
    public int mode = MODE_NOPE;
    public String modePath = "";

    public void dirCopy(MyNode node) {
        String projectName = node.projectPath + node.relativePath;

        mode = MODE_COPY_DIR;
        modePath = projectName;
    }

    public void dirCut(MyNode node) {
        String projectName = node.projectPath + node.relativePath;

        mode = MODE_CUT_DIR;
        modePath = projectName;
    }

    public void dirFilePaste(MyNode node) {
        File destFile = new File(node.projectPath + node.relativePath);

        if (modePath.length() > 0) {
            if (mode == MODE_COPY_DIR) {
                if (node.isFolder) {
                    try {
                        String srcParent = new File(modePath).getParent();
                        String srcDirName = modePath.substring(srcParent.length());
                        String dest = Tools.generateNewFileName(destFile.getAbsolutePath() + srcDirName);

                        Tools.copy(new File(modePath), new File(dest));
                        reloadProjectPanel();
                    } catch (IOException ex) {
                        org.tinylog.Logger.error(ex);
                    }
                }
            } else if (mode == MODE_CUT_DIR) {
                if (node.isFolder) {
                    try {
                        String srcParent = new File(modePath).getParent();
                        String srcDirName = modePath.substring(srcParent.length());
                        String dest = Tools.generateNewFileName(destFile.getAbsolutePath() + srcDirName);

                        Tools.copy(new File(modePath), new File(dest));
                        Tools.deleteDirectory(new File(modePath));
                        reloadProjectPanel();
                    } catch (IOException ex) {
                        org.tinylog.Logger.error(ex);
                    }
                }
            } else if (mode == MODE_COPY_FILE) {
                if (node.isFolder) {
                    try {
                        String extension = Tools.getExtension(new File(modePath));
                        String filename = Tools.getFileNameWithoutExtension(new File(modePath));
                        // String destFileName = Tools.generateNewFileName(destFile.getAbsolutePath() +
                        // "/" + filename,
                        // extension);
                        String destFileName = Tools
                                .generateNewFileName(destFile.getAbsolutePath() + File.separator + filename, extension);

                        Tools.copy(new File(modePath), new File(destFileName));
                        reloadProjectPanel();
                    } catch (IOException ex) {
                        org.tinylog.Logger.error(ex);
                    }
                }
            } else if (mode == MODE_CUT_FILE) {
                if (node.isFolder) {
                    try {
                        String extension = Tools.getExtension(new File(modePath));
                        String filename = Tools.getFileNameWithoutExtension(new File(modePath));
                        // String destFileName = Tools.generateNewFileName(destFile.getAbsolutePath() +
                        // "/" + filename,
                        // extension);
                        String destFileName = Tools
                                .generateNewFileName(destFile.getAbsolutePath() + File.separator + filename, extension);

                        Tools.copy(new File(modePath), new File(destFileName));
                        new File(modePath).delete();
                        reloadProjectPanel();
                    } catch (IOException ex) {
                        org.tinylog.Logger.error(ex);
                    }
                }
            }
        }

        mode = MODE_NOPE;
        modePath = "";
    }

    public void fileCopy(MyNode node) {
        String projectName = node.projectPath + node.relativePath;

        mode = MODE_COPY_FILE;
        modePath = projectName;
    }

    public void fileCut(MyNode node) {
        String projectName = node.projectPath + node.relativePath;

        mode = MODE_CUT_FILE;
        modePath = projectName;
    }

    public String searchElement(File file) {
        org.tinylog.Logger.info("Element not found : " + file.getName());
        // boolean res = setQuestionDialogYES_NO_CANCEL(this, "Element not found : " +
        // file.getName() + "\n"
        // + "do you want to search the Element?");
        boolean res = false;
        if (res) {
            DialogElementSearchAssistent frm = new DialogElementSearchAssistent(this, true);
            frm.init(file);

            return DialogElementSearchAssistent.result;
        }

        return "";
    }

    public void projectPaletteItemSelected(MyNode node) {
        String path = node.projectPath + node.relativePath;

        if (Project.isExecutable(new File(path))) {
            openProject(new File(path));
            return;
        }

        String extension = Tools.getExtension(new File(path));
        if (extension != null && (extension.equalsIgnoreCase("jpg") || extension.equalsIgnoreCase("gif")
                || extension.equalsIgnoreCase("png"))) {
            Tools.openFileImage(this, new File(path));
        } else if (extension != null && (extension.equalsIgnoreCase("txt") || extension.equalsIgnoreCase("html")
                || extension.equalsIgnoreCase("htm"))) {
            Tools.editFile(this, new File(path));
        } else if (extension != null && extension.equalsIgnoreCase("vlogic")) {
            openVM(Path.of(path), Path.of(node.projectPath));
        }
    }

    public void projectPaletteAction(String command, MyNode node) {
        if (command.equalsIgnoreCase("OPENFILE")) {
            String str = node.projectPath + node.relativePath;

            if (str.endsWith("vlogic")) {
                projectPaletteItemSelected(node);
                return;
            }

            try {
                if (java.awt.Desktop.isDesktopSupported()) {

                    File myFile = new File(str);
                    java.awt.Desktop.getDesktop().open(myFile);
                }
            } catch (IOException ex) {
                org.tinylog.Logger.error(ex);
            }
        } else if (command.equalsIgnoreCase("EDITFILE")) {

            String str = new File(node.projectPath + node.relativePath).getAbsolutePath();

            String ext = Tools.getExtension(new File(str));

            if (str.endsWith("vlogic")) {
                projectPaletteItemSelected(node);
                return;
            }

            if (ext.equalsIgnoreCase("html") || ext.equalsIgnoreCase("htm")) {

                String htmlEditor = settings.getHTMLEditor();

                try {
                    ExternalPrograms.edit(htmlEditor, new File(str));
                    return;
                } catch (IOException ex) {
                    org.tinylog.Logger.error(ex);
                }
            }

            if (ext.equalsIgnoreCase("gif") || ext.equalsIgnoreCase("jpg") || ext.equalsIgnoreCase("png")) {
                try {
                    ExternalPrograms.edit(settings.getGraphicEditor(), new File(str));
                    return;
                } catch (IOException ex) {
                    org.tinylog.Logger.error(ex);
                }
            }

            /*
             * if (str.endsWith("vlogic")) { } else { Tools.editFile(this, new
             * File(node.projectPath +
             * node.relativePath)); }
             */
        } else if (command.equalsIgnoreCase("ADDVM")) {
            projectPaletteAddNewVM(node);
        } else if (command.equalsIgnoreCase("ITEMSELECTED")) {
            projectPaletteItemSelected(node);
        } else if (command.equalsIgnoreCase("FILE_COPY")) {
            fileCopy(node);
        } else if (command.equalsIgnoreCase("FILE_CUT")) {
            fileCut(node);
        } else if (command.equalsIgnoreCase("RELOAD")) {
            reloadProjectPanel();
        } else if (command.equalsIgnoreCase("DIR_ADD")) {
            dirAdd(node);
        } else if (command.equalsIgnoreCase("DIR_DELETE")) {
            dirDelete(node);
        } else if (command.equalsIgnoreCase("DIR_RENAME")) {
            dirRename(node);
        } else if (command.equalsIgnoreCase("DIR_COPY")) {
            dirCopy(node);
        } else if (command.equalsIgnoreCase("DIR_CUT")) {
            dirCut(node);
        } else if (command.equalsIgnoreCase("PASTE")) {
            dirFilePaste(node);
        } else if (command.equalsIgnoreCase("DISTRIBUTION")) {
            File file = new File(node.projectPath + node.relativePath);
            String projectPath = file.getPath();

            DialogDistributionAssistent frm = new DialogDistributionAssistent(this, true, file.getAbsolutePath(),
                    driverPath);

            frm.setVisible(true);

            if (DialogDistributionAssistent.result) {
                String mainVM = DialogDistributionAssistent.mainVM;
                String destPath = DialogDistributionAssistent.destPath;

                if (mainVM.length() > 0 && destPath.length() > 0) {
                    createDistribution(projectPath, destPath, mainVM);
                }
            }

            /*
             * Basis basis = getActualBasis(); if (basis!=null) { if (basis.vmProtected)
             * return;
             * DialogDistributionAssistent frm = new DialogDistributionAssistent(this,true,
             * basis);
             * frm.setVisible(true); if (frm.result) { createDistribution(basis); } }
             */
        }
    }

    public void projectPaletteProjectClose(MyNode node) {
        if (node != null) {
            File file = new File(node.projectPath + node.relativePath);
            openProjects.close(file.toPath());
        }
    }

    public void projectPaletteNewSubVM(MyNode node) {
        if (node != null) {
            DialogSubVMAssistent frm = new DialogSubVMAssistent(this, true);
            frm.setVisible(true);
            if (DialogSubVMAssistent.result && DialogSubVMAssistent.vmName.length() > 0) {

                // 1. Verzeichniss mit Value unter dem Project erzeugen
                String dir = node.projectPath + "/" + DialogSubVMAssistent.vmName;
                // String dir = node.projectPath + File.separator + frm.vmName;
                if (!new File(dir).exists()) {
                    new File(dir).mkdir();

                    try {
                        Tools.copy(new File(elementPath + "/element.gif"),
                                new File(dir + "/" + DialogSubVMAssistent.vmName + ".gif"));
                        // Tools.copy(new File(elementPath + File.separator+"element.gif"), new File(dir
                        // +
                        // File.separator + frm.vmName + ".gif"));
                    } catch (IOException ex) {
                        org.tinylog.Logger.error(ex);
                    }
                    // File file = new File(dir + File.separator+"subvm.vlogic");
                    File file = new File(dir + "/" + "subvm.vlogic");

                    generateSubVM(node.projectPath, DialogSubVMAssistent.pinsLeft, DialogSubVMAssistent.pinsRight,
                            dir + "/" + DialogSubVMAssistent.vmName + ".vlogic");
                    // generateSubVM(node.projectPath, frm.pinsLeft, frm.pinsRight, dir +
                    // File.separator + frm.vmName +
                    // ".vlogic");

                    // Basis basis=new Basis(this,this.elementPath);
                    // basis.saveToFile(filename,false);
                    reloadProjectPanel();
                } else {
                    Tools.showMessage(this,
                            java.util.ResourceBundle.getBundle("VisualLogic/Messages").getString("Folder already exist")
                                    + " : " + new File(dir).getName());
                }
            }
        }
    }

    public boolean setQuestionDialogYES_NO_CANCEL(JFrame parent, String s) {
        int res = JOptionPane.showOptionDialog(parent, s,
                java.util.ResourceBundle.getBundle("VisualLogic/Basic").getString("attention"),
                JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE, null, null, null);
        if (res == JOptionPane.NO_OPTION) {
            return false;
        }
        return res != JOptionPane.CANCEL_OPTION;
    }

    public void projectPaletteOpenProject(MyNode node) {
        jmiOpenProjectActionPerformed(null);
    }

    public void projectPaletteDeleteProject(MyNode node) {
        if (node != null) {
            File file = new File(node.projectPath + node.relativePath);
            if (Tools.setQuestionDialog(this,
                    java.util.ResourceBundle.getBundle("VisualLogic/Messages").getString(
                            "Do you really want to delete the Project and Remove all Project Files from disc ? :")
                            + " \"" + file.getName() + "\"")) {
                if (Tools.deleteDirectory(file)) {
                    openProjects.close(file.toPath());
                }
            }
        }
    }

    public void projectPaletteProjectProperties(MyNode node) {
        if (node != null) {
            File file = new File(node.projectPath + node.relativePath);

            if (Project.isExecutable(file)) {
                return;
            }

            DialogProjectProperties.execute(this, file.getAbsolutePath());
            spsProjects.clear();
        }
    }

    public void removeTab(String vmFileName) {
        for (int i = 0; i < jPaneVMPanels.getComponentCount(); i++) {
            Component comp = jPaneVMPanels.getComponent(i);

            org.tinylog.Logger.info("" + comp.toString());
            if (comp instanceof VMEditorPanel) {
                VMEditorPanel pnl = (VMEditorPanel) comp;
                if (pnl.basis.fileName.equalsIgnoreCase(vmFileName)) {
                    jPaneVMPanels.remove(pnl);
                    desktop.remove(pnl.basis);
                    return;
                }
            }
        }
    }

    public void projectPaletteDeleteVM(MyNode node) {
        if (node != null) {
            File file = new File(node.projectPath + node.relativePath);
            if (Tools.setQuestionDialog(this, java.util.ResourceBundle.getBundle("VisualLogic/Messages")
                    .getString("Do you really want to delete the VM") + " : \"" + file.getName() + "\"")) {
                try {
                    Project.load(file.toPath().getParent()).deleteVm(file.getName());
                } catch (IOException ex) {
                    org.tinylog.Logger.error(ex);
                    Tools.showMessage(this, ex.toString());
                }

                if (!file.exists()) {
                    removeTab(file.getPath());
                }
                reloadProjectPanel();
            }
        }
    }

    public void projectPaletteRenameVM(MyNode node) {
        if (node != null) {
            File file = new File(node.projectPath + node.relativePath);

            DialogRename frm = new DialogRename(this, true);

            String nm = file.getName();
            String ext = Tools.getExtension(file);

            frm.init(nm.substring(0, nm.length() - ext.length() - 1));

            frm.setVisible(true);

            if (DialogRename.result && DialogRename.newName.length() > 0) {
                // String std = file.getParent() + "/" + frm.newName + "." + ext;
                String std = file.getParent() + File.separator + DialogRename.newName + "." + ext;

                if (!new File(std).exists()) {

                    try {
                        Project.load(file.toPath().getParent()).renameVm(nm, DialogRename.newName + "." + ext);
                    } catch (IOException ex) {
                        org.tinylog.Logger.error(ex);
                        Tools.showMessage(this, ex.toString());
                    }

                    Basis basis = isBasisInDesktop(file.getAbsolutePath());
                    if (basis != null && !file.exists()) {
                        basis.fileName = std;
                        basis.vmFilename = std;

                        if (basis.panelLabel != null) {
                            int index = getTabIndex(basis.ownerVMPanel);
                            if (index > -1) {
                                basis.panelLabel.setText(new File(std).getName());
                            }
                        }
                    }

                    reloadProjectPanel();
                } else {
                    Tools.showMessage(java.util.ResourceBundle.getBundle("VisualLogic/Messages")
                            .getString("File already exist."));
                }
            }
        }
    }

    public void projectPaletteAddNewProject(MyNode node) {
        jmiNewProjectActionPerformed(null);
    }

    public Basis getActualBasis() {
        Component comp = jPaneVMPanels.getSelectedComponent();
        if (comp != null) {
            VMEditorPanel editor = (VMEditorPanel) jPaneVMPanels.getSelectedComponent();
            return editor.basis;
        }
        return null;
    }

    public VMObject getVMObject() {
        Component comp = jPaneVMPanels.getSelectedComponent();
        if (comp != null) {
            VMEditorPanel editor = (VMEditorPanel) jPaneVMPanels.getSelectedComponent();
            return editor.getVMObject();
        }
        return null;
    }

    public void onButtonClicken(String[] params) {
        Component comp = jPaneVMPanels.getSelectedComponent();
        if (comp != null) {
            VMEditorPanel editor = (VMEditorPanel) jPaneVMPanels.getSelectedComponent();
            editor.getVMObject().newElement = params;
        }
    }

    public void vmEditorPanelTabChanged(VMObject vmobject) {
        Basis basis = getActualBasis();
        if (basis == null) {
            return;
        }

        jSpinnerDebugDelayTime.setValue(basis.getDebugDelay());
        propertyEditor.vmobject = null;
        propertyEditor.clear();

        updatePalette();

        listeAllElements();
        Element selected = basis.isRunning() || basis.vmProtected ? null : getVMObject().getSelectedElement();
        activate_DocFrame(selected);
        if (selected != null) {
            selected.processPropertyEditor();
        }
    }

    /**
     * Shows the pins of the element whose properties are being shown.
     *
     * @param vmObject the panel of the element.
     * @param element the element or null if the properties of the panel itself are shown.
     */
    public void showPinsOf(VMObject vmObject, Element element) {
        Element documented = element == null || element.definition_def == null ? null : element;
        if (vmObject.owner == getActualBasis() && documented != panelDoc.getElement()) {
            activate_DocFrame(documented);
        }
    }

    // ------- END INTERFACES Implementation ---------------------
    public void closeApplication() {
        saveConfiFile();

        // String fileName = getUserURL().getFile() + "/projects.file";
        String fileName = getUserDirectory() + File.separator + "projects.file";
        try {
            openProjects.save(Path.of(fileName));
        } catch (IOException ex) {
            org.tinylog.Logger.error(ex);
            Tools.showMessage(this, ex.toString());
        }

        if (closeAllVms()) {
            System.exit(Tools.appResult);
        }
    }

    public void saveConfiFile() {
        settings.setLeftWidth(mainPanel.getLeftWidth());
        settings.setInspectorWidth(mainPanel.getInspectorWidth());

        settings.setDocumentation_language(panelDoc.selectedLanguage);

        settings.setStatus(getExtendedState());
        if (getExtendedState() == NORMAL) {
            // Otherwise it would have the size of the screen as soon as it is not maximized anymore.
            settings.setCircuitWindowLocation(getLocation());
            settings.setCircuitWindowDimension(getSize());
        }

        // settings.userdefinedElementsPath=
        if (docFrame != null) {
            settings.setDocLocation(docFrame.getLocation());
            settings.setDocDimension(docFrame.getSize());
        }

        // String fileName = getUserURL().getFile() +
        // System.getProperty("file.separator") + "Config.conf";
        // File fconf = new File(fileName);

        // ObjectOutputStream oos = new ObjectOutputStream(new
        // FileOutputStream(fconf.getAbsolutePath()));
        settings.setMainFrameLocation(this.getLocation());
        settings.setMainFrameSize(this.getSize());
        // oos.writeObject(settings);
        // oos.flush();
        // oos.close();

        String fileName_xml = getUserDirectory() + File.separator + "config.xml";

        XMLSerializer.write(settings, fileName_xml);

    }

    public Basis isBasisInDesktop(String path) {
        for (Basis basis : desktop) {
            File f1 = new File(basis.fileName);
            File f2 = new File(path);

            if (f1.getAbsolutePath().equalsIgnoreCase(f2.getAbsolutePath())) {
                return basis;
            }
        }

        return null;
    }

    class XJLabel extends JLabel {

        public VMEditorPanel editor;

        public XJLabel() {
            super();
        }
    }

    public void XaddBasisToVMPanel(Basis basis) {
        VMEditorPanel pnl = new VMEditorPanel(this, basis, "", false);

        basis.propertyEditor = propertyEditor;
        // propertyEditor.vmobject=basis;

        String caption = new File(basis.fileName).getName();
        jPaneVMPanels.add(pnl);
        // paneRight.addTab("",new
        // javax.swing.ImageIcon("Y:\\icons\\tango-icon-theme-0.7.2\\tango-icon-theme-0.7.2\\16x16\\actions\\address-book-new.png"),pnl);

        // jTabbedPane1.addTab("tab1", jPanel1);
        int index = jPaneVMPanels.getTabCount() - 1;
        jPaneVMPanels.setSelectedIndex(index);

        final JPanel content = new JPanel();

        JPanel tab = new JPanel();
        tab.setLayout(new BorderLayout());
        tab.setOpaque(false);

        XJLabel tabLabel = new XJLabel();
        tabLabel.editor = pnl;

        tabLabel.setText(caption + "  ");
        // tabLabel.setVerticalAlignment(JLabel.TOP);

        basis.panelLabel = tabLabel;

        javax.swing.Icon closeXIcon = Icons.resize(AllIcons.Legacy.CLOSE_TAB, 12);
        Dimension closeButtonSize;

        closeButtonSize = new Dimension(closeXIcon.getIconWidth() + 3, closeXIcon.getIconHeight() + 3);

        MyButtonX tabCloseButton = new MyButtonX(closeXIcon);
        tabCloseButton.setBorderPainted(false);

        tabCloseButton.setPreferredSize(closeButtonSize);
        tabCloseButton.panel = pnl;

        tabLabel.setIcon(AllIcons.Legacy.VM);
        tabLabel.setBorder(null);
        tab.setBorder(null);
        tabCloseButton.setBorder(null);

        tabCloseButton.addActionListener(new ActionListener() {

            @Override
            public void actionPerformed(ActionEvent e) {
                if (e.getSource() instanceof MyButtonX) {
                    MyButtonX button = (MyButtonX) e.getSource();
                    if (button.panel != null) {
                        closeVM(button.panel);
                    } else {
                        org.tinylog.Logger
                                .info("Null Button - VisualLogic.FrameMain$2.actionPerformed(FrameMain.java:898)");
                    }
                    // button.panel = null; //If user Cancel this button will be null when try to
                    // close, It must not be
                    // setted null
                }
            }
        });

        tab.setBorder(javax.swing.BorderFactory.createEmptyBorder(1, 1, 1, 1));

        tab.add(tabLabel, BorderLayout.WEST);
        tab.add(tabCloseButton, BorderLayout.EAST);

        /*
         * tabLabel.setPreferredSize(new Dimension(87,15));
         * tabCloseButton.setPreferredSize(new
         * Dimension(10,15)); tab.setPreferredSize(new Dimension(110,15));
         */
        jPaneVMPanels.setTabComponentAt(jPaneVMPanels.getTabCount() - 1, tab);

        basis.initializeUndoHistory();
        basis.setChanged(false);
    }

    public boolean closeVM(VMEditorPanel panel) {
        String titel;
        int res;
        String str = new File(panel.basis.fileName).getName();
        if (panel.basis.isChanged()) {

            String MSG_SAVE_CHANGES_IN_VM = java.util.ResourceBundle.getBundle("VisualLogic/FrameCircuit")
                    .getString("MSG_SAVE_CHANGES_IN_VM");

            titel = MSG_SAVE_CHANGES_IN_VM + " \"" + str + "\"?";
            res = JOptionPane.showOptionDialog(this, titel,
                    java.util.ResourceBundle.getBundle("VisualLogic/Basic").getString("attention"),
                    JOptionPane.YES_NO_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE, null, null, null);
            if (res == JOptionPane.CANCEL_OPTION) {
                return false;
            }

            if (res == JOptionPane.YES_OPTION) {
                panel.basis.save();
            }
        }

        if (panel.basis.isRunning()) {
            titel = "VM : \"" + str + "\" is running!\n Stop VM?";
            res = JOptionPane.showOptionDialog(this, titel,
                    java.util.ResourceBundle.getBundle("VisualLogic/Basic").getString("attention"),
                    JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE, null, null, null);
            if (res == JOptionPane.NO_OPTION) {
                return false;
            }
        }
        panel.basis.stop();
        // panel.basis.frameCircuit.dispose(); // v3.12.0
        panel.basis.frameCircuit = null;
        jPaneVMPanels.remove(panel);
        desktop.remove(panel.basis);
        panel.basis.deleteHistoryFiles();
        panel.basis.close();
        panel.basis.onDispose(); // v3.12.0
        panel.basis = null;

        panel = null;
        return true;
    }

    public void addMessageToConsoleErrorWarnings(String message) {
        if (errorWarnings != null) {
            errorWarnings.setVisible(true);
            errorWarnings.addMessageToConsole(message + "\n");
        }
        /*
         * txtMessages.setText(txtMessages.getText()+message+"\n");
         * txtMessages.setCaretPosition(txtMessages.getDocument().getLength());
         * if(jSplitPane2.getDividerLocation()<10) {
         * jSplitPane2.setDividerLocation(100); }
         */
    }

    /**
     * Opens a VM file.
     *
     * @return the opened VM or null if the file can not be read.
     */
    public Basis addBasisToVMPanel(String path, String projectPath, boolean basisPanelVisible) {
        Basis Obasis = isBasisInDesktop(path);
        if (Obasis == null) {
            timer.stop();
            propertyEditor.vmobject = null;
            propertyEditor.locked = true;
            Basis basis = new Basis(this, FrameMain.elementPath);
            basis.frameCircuit = this;
            basis.propertyEditor = propertyEditor;
            desktop.add(basis);

            basis.projectPath = projectPath;

            double time1 = System.currentTimeMillis();

            try {
                basis.loadFromFile(path, false);
            } catch (java.io.UncheckedIOException e) {
                org.tinylog.Logger.error(e);
                desktop.remove(basis);
                propertyEditor.locked = false;
                timer.start();
                Tools.showMessage(this, e.getMessage());
                return null;
            }

            double time2 = System.currentTimeMillis() - time1;

            // lblStatus.setText(java.util.ResourceBundle.getBundle("VisualLogic/Messages").getString("Basis
            // loading Time") + time2 + " ms");
            basis.isFileLoaded = true;
            UIUtil.runAndWait(() -> XaddBasisToVMPanel(basis));
            propertyEditor.locked = false;

            timer.start();

            return basis;
        } else {
            timer.start();
            return Obasis;
        }
    }

    public void addBasisToVMPanel(Basis basis) {
        basis.frameCircuit = this;
        basis.propertyEditor = propertyEditor;
        desktop.add(basis);

        XaddBasisToVMPanel(basis);
    }

    public void initApp() {


        System.setErr(new PrintStream(new TextAreaStream(errorWarnings)));

        String ver = Version.strApplicationVersion + " " + Version.strStatus;

        setTitle(Version.strApplicationTitle + " " + ver.trim());

        // Clean up leftover temporary files in the user directory off the EDT.
        File verzeichniss = new File(getUserDirectory() + File.separator);
        CompletableFuture.runAsync(() -> {
            if (verzeichniss.exists()) {
                File[] files = verzeichniss.listFiles();
                if (files != null) {
                    for (File file : files) {
                        String filename = file.getName();
                        if (filename.endsWith(".tmp") || filename.endsWith(".vlogic")) {
                            file.delete();
                        }
                    }
                }
            }
        });

        Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();

        if (this.getX() < 0 || this.getX() > screenSize.width) {
            this.setLocation(screenSize.width - 250, this.getY());
        }

        if (this.getY() < 0 || this.getY() > screenSize.height) {
            this.setLocation(this.getX(), screenSize.height - 250);
        }

        addWindowListener(new java.awt.event.WindowAdapter() {

            public void windowClosing(WindowEvent e) {
                // closeApplication();
            }
        });

        // this.setMaximumSize(new Dimension(500,500));
    }

    private String createDefString(String path) {
        String result = "";

        result += "ISDIRECTORY     = TRUE\n";
        result += "CAPTION         = Eigene Elemente\n";
        result += "CAPTION_EN      = User defined Elements\n";
        result += "CAPTION_ES      = definido por el usario\n";
        result += "REDIRECT        = " + path + "\n";
        result += "ICON            = library.png\n";

        return result;
    }

    public void createUserElementSubDirs(String path) {
        path = new File(path).getAbsolutePath();

        File userdefFile1 = new File(elementPath + File.separator + "CircuitElements" + File.separator + "2user-defined"
                + File.separator + "definition.def");
        // File userdefFile1 = new File(elementPath +
        // "/CircuitElements/2user-defined/definition.def");
        File userdefFile2 = new File(elementPath + File.separator + "FrontElements" + File.separator + "2user-defined"
                + File.separator + "definition.def");
        // File userdefFile2 = new File(elementPath +
        // "/FrontElements/2user-defined/definition.def");

        // Tools.saveText(userdefFile1, createDefString(new File(path +
        // "/CircuitElements").getAbsolutePath()));
        Tools.saveText(userdefFile1,
                createDefString(new File(path + File.separator + "CircuitElements").getAbsolutePath()));
        // Tools.saveText(userdefFile2, createDefString(new File(path +
        // "/FrontElements").getAbsolutePath()));
        Tools.saveText(userdefFile2,
                createDefString(new File(path + File.separator + "FrontElements").getAbsolutePath()));

        new File(path).mkdirs();
        new File(path + File.separator + "CircuitElements").mkdirs();
        // new File(path + "/CircuitElements").mkdirs();
        new File(path + File.separator + "FrontElements").mkdirs();
        // new File(path + "/FrontElements").mkdirs();

        if (!new File(path + File.separator + "CircuitElements" + File.separator + "definition.def").exists()) {
            String src = elementPath + File.separator + "UserElementsTemplate" + File.separator + "CircuitElements"
                    + File.separator + "definition.def";
            String dst = path + File.separator + "CircuitElements" + File.separator + "definition.def";
            try {
                Tools.copyFile(new File(src), new File(dst));
            } catch (IOException ex) {
                org.tinylog.Logger.error(ex);
            }
        }
        if (!new File(path + File.separator + "CircuitElements" + File.separator + "icon.png").exists()) {
            String src = elementPath + File.separator + "UserElementsTemplate" + File.separator + "CircuitElements"
                    + File.separator + "icon.png";
            String dst = path + File.separator + "CircuitElements" + File.separator + "icon.png";
            try {
                Tools.copyFile(new File(src), new File(dst));
            } catch (IOException ex) {
                org.tinylog.Logger.error(ex);
            }
        }

        if (!new File(path + File.separator + "FrontElements" + File.separator + "definition.def").exists()) {
            String src = elementPath + File.separator + "UserElementsTemplate" + File.separator + "FrontElements"
                    + File.separator + "definition.def";
            String dst = path + File.separator + "FrontElements" + File.separator + "definition.def";
            try {
                Tools.copyFile(new File(src), new File(dst));
            } catch (IOException ex) {
                org.tinylog.Logger.error(ex);
            }
        }
        if (!new File(path + File.separator + "FrontElements" + File.separator + "icon.png").exists()) {
            String src = elementPath + File.separator + "UserElementsTemplate" + File.separator + "FrontElements"
                    + File.separator + "icon.png";
            String dst = path + File.separator + "FrontElements" + File.separator + "icon.png";
            try {
                Tools.copyFile(new File(src), new File(dst));
            } catch (IOException ex) {
                org.tinylog.Logger.error(ex);
            }
        }

        String fileName = getUserDirectory() + File.separator + "userdefinedElements.path";
        Tools.saveText(new File(fileName), path);
        settings.setUserdefinedElementsPath(path);
    }

    public void handleUserElementDirectory() {
        String fileName = getUserDirectory() + File.separator + "userdefinedElements.path";

        if (!new File(fileName).exists()) {
            // It can be changed in the options.
            createUserElementSubDirs(System.getProperty("user.home") + File.separator + "MyLibreLab" + File.separator
                    + "UserElements");
        }

        String fn = getUserDirectory() + File.separator + "userdefinedElements.path";
        String path = Tools.loadTextFile(new File(fn));
        settings.setUserdefinedElementsPath(path);
    }

    private void copyUserdefElementsRecursive(String elPath, String actualPath) {
        copyMissingUserdefElements(new File(elPath), new File(actualPath));
    }

    /**
     * Copies bundled user-defined element templates without overwriting any element directory the
     * user already has on disk, avoiding destructive overwrites and blocking startup modals.
     */
    public static int copyMissingUserdefElements(final File sourceDir, final File targetDir) {
        File[] files = sourceDir.listFiles();
        if (!targetDir.exists()) {
            targetDir.mkdirs();
        }
        int copied = 0;
        if (files != null) {
            for (File file : files) {
                if (file.isDirectory()) {
                    File dest = new File(targetDir, file.getName());
                    if (dest.exists()) {
                        Logger.info("Preserving existing user-defined element directory: {}", dest.getAbsolutePath());
                        continue;
                    }
                    try {
                        Tools.copy(file, dest);
                        copied++;
                    } catch (IOException ex) {
                        Logger.warn(ex, "Failed to copy user-defined element {}", file.getName());
                    }
                }
            }
        }
        return copied;
    }

    public void copyUserdefElements() {
        // Non-destructive sync: copy any new bundled user-defined elements while preserving
        // existing user directories, so version upgrades never block startup with a modal dialog.
        String elPath = elementPath + File.separator + "CircuitElements" + File.separator + "user-defined";
        String actualPath = Tools.userElementPath + File.separator + "CircuitElements" + File.separator;
        copyUserdefElementsRecursive(elPath, actualPath);

        String elPathFront = elementPath + File.separator + "FrontElements" + File.separator + "user-defined";
        String actualPathFront = Tools.userElementPath + File.separator + "FrontElements" + File.separator;
        copyUserdefElementsRecursive(elPathFront, actualPathFront);
    }

    private List<String> listDirectory(String dir) {
        File directory = new File(dir);
        List<String> files = new ArrayList<>();
        // get all the files from a directory
        File[] fList = directory.listFiles();
        if (fList != null) {
            for (File file : fList) {

                if (!file.isDirectory()) {

                    if (file.exists()) {
                        files.add(file.getName());
                    }
                }
            }
        }

        return files;
    }

    private static final class DocCategory {
        final String caption;
        final List<File> pdfs;

        DocCategory(final String caption, final List<File> pdfs) {
            this.caption = caption;
            this.pdfs = pdfs;
        }
    }

    private void initDocs() {
        jmnuDocs.removeAll();
        String docsPath = elementPath + "/Documentations";
        new SwingWorker<List<DocCategory>, Void>() {
            @Override
            protected List<DocCategory> doInBackground() {
                List<DocCategory> categories = new ArrayList<>();
                File directory = new File(docsPath);
                directory.mkdir();
                File[] fList = directory.listFiles();
                if (fList != null) {
                    for (File file : fList) {
                        if (file.isDirectory()) {
                            String caption = Tools.getInfoXMLCaption(file);
                            List<String> files2 = listDirectory(file.getAbsolutePath());
                            List<File> pdfs = new ArrayList<>();
                            for (String file2 : files2) {
                                if (file2.endsWith(".pdf")) {
                                    pdfs.add(new File(file.getAbsolutePath() + File.separator + file2));
                                }
                            }
                            categories.add(new DocCategory(caption, pdfs));
                        }
                    }
                }
                return categories;
            }

            @Override
            protected void done() {
                try {
                    for (DocCategory category : get()) {
                        JMenu menu = new JMenu();
                        menu.setText(category.caption);
                        jmnuDocs.add(menu);
                        Icons.install(menu, AllIcons.Legacy.HELP, 16); // NOI18N
                        for (File pdf : category.pdfs) {
                            MyMenuItem item = new MyMenuItem();
                            item.setText(pdf.getName());
                            menu.add(item);
                            Icons.install(item, AllIcons.Legacy.HELP, 16); // NOI18N
                            item.path = pdf.getAbsolutePath();
                            item.addActionListener(evt -> {
                                try {
                                    if (java.awt.Desktop.isDesktopSupported()) {
                                        MyMenuItem clicked = (MyMenuItem) evt.getSource();
                                        java.awt.Desktop.getDesktop().open(new File(clicked.path));
                                    }
                                } catch (IOException ex) {
                                    // no application registered for PDFs
                                }
                            });
                        }
                    }
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                } catch (java.util.concurrent.ExecutionException ex) {
                    Logger.error(ex);
                }
            }
        }.execute();
    }

    public FrameMain(String[] args) {

        // iconImage =
        // setIconImage(iconImage); ?
        iconImage = Toolkit.getDefaultToolkit().getImage(getClass().getResource("/Bilder/icon_16.png"));
        Image iconImage32 = Toolkit.getDefaultToolkit().getImage(getClass().getResource("/Bilder/icon_32.png"));
        Image iconImage64 = Toolkit.getDefaultToolkit().getImage(getClass().getResource("/Bilder/icon_64.png"));

        List<Image> images = new ArrayList<>();
        images.add(iconImage);
        images.add(iconImage32);
        images.add(iconImage64);
        setIconImages(images);

        // for mac os!
        // Application application = Application.getApplication();
        // application.setDockIconImage(iconImage64);

        // Resolve portable elements override BEFORE deriving driverPath, projects, or user element paths
        String elementsOverride = System.getProperty("mylibrelab.elements");
        if (elementsOverride != null) {
            File overrideDir = new File(elementsOverride);
            if (overrideDir.isDirectory()) {
                elementPath = overrideDir.getAbsolutePath();
                Tools.elementPath = elementPath;
            }
        }

        driverPath = elementPath + File.separator + "Drivers";

        LoadConfigFile();

        Tools.settings = settings;

        // String fileName = getUserURL().getFile() + "/projects.file";
        String fileName = getUserDirectory() + File.separator + "projects.file";

        if (!new File(fileName).exists()) {
            try {
                new File(fileName).createNewFile();
            } catch (IOException ex) {
                org.tinylog.Logger.error(ex);
            }
        }

        try {
            openProjects = OpenProjects.load(Path.of(fileName));
        } catch (IOException ex) {
            org.tinylog.Logger.error(ex);
            Tools.showMessage(ex.toString());
        }

        // The examples are always the ones of the current elements directory.
        String vms = "VirtualMachines";
        for (Path directory : openProjects.getDirectories()) {
            if (directory.endsWith(vms)) {
                openProjects.close(directory);
            }
        }
        openProjects.open(Path.of(elementPath, vms));

        handleUserElementDirectory();

        Tools.userElementPath = settings.getUserdefinedElementsPath();

        // myopenlab.path speichert immer das verzeichniss wo
        // sich MyOpenLab befindet!
        // fileName = getUserURL().getFile() + "/myopenlab.path";
        fileName = getUserDirectory() + File.separator + "myopenlab.path";

        if (!new File(fileName).exists()) {
            try {
                new File(fileName).createNewFile();
            } catch (IOException ex) {
                org.tinylog.Logger.error(ex);
            }
        }

        String myopenlab = "";

        String value = Tools.loadTextFile(new File(fileName));
        if (value.length() > 0) {
            myopenlab = value;
        }

        String myopenlabX = new File(elementPath).getAbsolutePath();

        if (!myopenlab.equalsIgnoreCase(myopenlabX)) {
            Tools.saveText(new File(fileName), myopenlabX);
        }

        org.tinylog.Logger.info("myopenlab Path=" + myopenlabX);

        String OS_arch = System.getProperty("os.arch"); // arm Raspberry PI
        String OS_name = System.getProperty("os.name"); // Linux Raspberry PI
        org.tinylog.Logger.info("OS_Name={} OS_Arch={}", OS_name, OS_arch);

        if (OS_arch.equalsIgnoreCase("arm") || OS_name.contains("Linux") || OS_name.contains("linux")
                || OS_name.contains("LINUX") || OS_name.contains("mac") || OS_name.contains("MAC")
                || OS_name.contains("Mac")) {

            // System.setProperty( "sun.java2d.xrender","True"); //sun.java2d.xrender=True
            // xrender Intended use: To enable the XRender-based Java 2D rendering pipeline
            // for modern X11-based
            // desktops, offering improved graphics performance.

            // System.setProperty( "sun.java2d.d3d","false"); //sun.java2d.d3d=false //d3d
            // Intended use: To turn off the Java 2D system's use of Direct3D.
            // https://docs.oracle.com/javase/7/docs/technotes/guides/2d/flags.html#xrender
        }

        /*
         * DialogLanguage lan = new DialogLanguage(this, true);
         *
         * lan.execute(settings.language);
         *
         * settings.language = lan.result;
         */
        // jMenuBar2.setFont(new Font("Tahoma", Font.PLAIN, 21));
        Font f = new Font("Dialog", Font.PLAIN, 13);
        UIManager.put("Menu.font", f);
        UIManager.put("MenuItem.font", f);

        initComponents();

        jButtonNewProject_A.setMnemonic(KeyEvent.VK_A);
        jButtonOpenProject_B.setMnemonic(KeyEvent.VK_B);
        jButtonSave_C.setMnemonic(KeyEvent.VK_C);
        jButtonUndo_D.setMnemonic(KeyEvent.VK_D);
        jButtonRedo_E.setMnemonic(KeyEvent.VK_E);
        jButtonRefreshVM_F.setMnemonic(KeyEvent.VK_F);
        jButtonOptions_G.setMnemonic(KeyEvent.VK_G);
        jButtonVariables_H.setMnemonic(KeyEvent.VK_H);
        jButtonWireLegends_I.setMnemonic(KeyEvent.VK_I);
        jButtonStart_J.setMnemonic(KeyEvent.VK_J);
        jButtonDebug_K.setMnemonic(KeyEvent.VK_K);
        jButtonStop_L.setMnemonic(KeyEvent.VK_L);
        jButtonPause_M.setMnemonic(KeyEvent.VK_M);
        jButtonResume_N.setMnemonic(KeyEvent.VK_N);
        jButtonStep_O.setMnemonic(KeyEvent.VK_O);
        jButtonAnalogWindow_P.setMnemonic(KeyEvent.VK_P);
        jButtonDigitalWindow_Q.setMnemonic(KeyEvent.VK_Q);
        jButtonTestPointWin_R.setMnemonic(KeyEvent.VK_R);
        jButtonConsoleOut_S.setMnemonic(KeyEvent.VK_S);
        jButtonRepository_T.setMnemonic(KeyEvent.VK_T);
        jButtonAbout_U.setMnemonic(KeyEvent.VK_U);
        installShortcuts();
        getContentPane().add(createToolBar(), BorderLayout.NORTH);

        panelDoc = new PanelDokumentation();
        initDocs();

        jmiSaveAsModul.setVisible(false);
        jmniChooseLanguage.setVisible(false);

        // jButton1.setVisible(false);
        initApp();

        if (!settings.getVersion().equalsIgnoreCase(Version.strApplicationVersion)) {
            copyUserdefElements();
        }

        settings.setVersion(Version.strApplicationVersion);

        // Load Drivers from "Drivers" Directory off the EDT so window startup stays responsive.
        Tools.driverManager = new DriverManager(this);
        NewSerialDriverManager.NewDriverManager(this); // v3.12.0
        Logger.info("elementPath={}", elementPath);
        Logger.info("driverPath={}", driverPath);
        Tools.driverManager.registerDriversAsync(driverPath);
        // End Loading Drivers.

        panelDoc.setSelectedLanguage(settings.getDocumentation_language());

        if (args.length >= 3 && args[2].equalsIgnoreCase("runtime=true")) {

        } else {
            SwingUtilities.invokeLater(() -> activate_DocFrame(null));
        }

        // JLayeredPane mnu = getLayeredPane();
        SpinnerNumberModel model = new SpinnerNumberModel(100, 0, 5000, 1);
        jSpinnerDebugDelayTime.setModel(model);
        JSpinner.NumberEditor editor = new JSpinner.NumberEditor(jSpinnerDebugDelayTime, "####0000");
        jSpinnerDebugDelayTime.setEditor(editor);

        JLayeredPane mnu = getLayeredPane();

        layedLabel.setFont(new Font("Dialog", 1, 13));
        layedLabel.setLocation(0, 0);
        layedLabel.setSize(0, 0);
        mnu.add(layedLabel);

        // this.frameMain=frameMain;
        propertyEditor = new PropertyEditor(this);
        jPanelPropertyEditor.add(propertyEditor, BorderLayout.CENTER);

        projectPalette1 = new ProjectPalette(this);
        elementPalette = new ElementPaletteModule(elementPath, new PaletteHandler());
        elementPalette.preload();

        startPage = new StartPageModule(new StartPageHandler(),
                new RecentFiles(getUserDirectory().toPath().resolve("recentFiles.txt")), Path.of(elementPath, vms));
        mainPanel = new MainWindowPanel(elementPalette.getComponent(), projectPalette1, startPage.getComponent(),
                jPaneVMPanels,
                jPanelPropertyEditor, panelDoc);
        mainPanel.getStatusBar().setZoomHandler(new StatusBar.ZoomHandler() {
            @Override
            public void zoomOut() {
                CanvasViewport vp = getActiveViewport();
                if (vp != null) {
                    vp.zoomOut();
                    updateStatusBar(getActualBasis());
                }
            }

            @Override
            public void resetZoom() {
                CanvasViewport vp = getActiveViewport();
                if (vp != null) {
                    vp.resetZoom();
                    updateStatusBar(getActualBasis());
                }
            }

            @Override
            public void zoomIn() {
                CanvasViewport vp = getActiveViewport();
                if (vp != null) {
                    vp.zoomIn();
                    updateStatusBar(getActualBasis());
                }
            }

            @Override
            public void fitToWindow() {
                CanvasViewport vp = getActiveViewport();
                if (vp != null) {
                    vp.fitToWindow();
                    updateStatusBar(getActualBasis());
                }
            }
        });
        mainPanel.setLeftWidth(settings.getLeftWidth());
        mainPanel.setInspectorWidth(settings.getInspectorWidth());
        getContentPane().add(mainPanel, BorderLayout.CENTER);
        WindowLayout.restore(this, new Rectangle(settings.getCircuitWindowLocation(),
                settings.getCircuitWindowDimension()), settings.getStatus() != NORMAL);
        reloadProjectPanel();
        EventBus.get(ProjectListener.TOPIC).subscribe(projectListener);

        startButtonHandler();

        // SwingUtilities.updateComponentTreeUI()

    }

    public void removePinDescription() {
        JLabel lbl = layedLabel;
        lbl.setLocation(0, 0);
        lbl.setSize(0, 0);
        lbl.setOpaque(false);
        lbl.setText("");
    }

    public void showPinDescription(JPin pin) {
        showPinDescription(pin, null);
    }

    /**
     * Shows the name of a pin beside the mouse.
     *
     * @param problem why the pin can not be connected or null.
     */
    public void showPinDescription(JPin pin, String problem) {
        VMObject panel = getVMObject();
        Point p = panel == null ? null : panel.getPointer();
        if (p == null) {
            return;
        }
        String desc = " " + pin.getDescription() + " (" + VSDataType.getDataTypeShortCut(pin.dataType) + ") ";
        if (problem != null) {
            desc += "\u2013 " + problem + " ";
        }
        JLabel lbl = layedLabel;

        lbl.setText(desc);

        FontMetrics fm = lbl.getFontMetrics(lbl.getFont());
        int xx = fm.stringWidth(desc);
        p = SwingUtilities.convertPoint(panel, p, getLayeredPane());
        lbl.setLocation(Math.max(0, Math.min(p.x + 10, getLayeredPane().getWidth() - xx)), p.y - fm.getHeight() * 2);
        lbl.setSize(xx, fm.getHeight());
        lbl.setOpaque(true);

        lbl.updateUI();

    }

    public void startButtonHandler() {
        timer = new javax.swing.Timer(300, new ActionListener() {

            public void actionPerformed(ActionEvent evt) {
                // settings.rightSplitterPos=jTabbedPane1.getWidth()+15;

                Basis basis = getActualBasis();
                updateStatusBar(basis);

                if (basis == null) {
                    jButtonVariables_H.setEnabled(false);
                    jmiStart.setEnabled(false);
                    jmiStop.setEnabled(false);
                    jButtonStart_J.setEnabled(false);
                    jButtonStop_L.setEnabled(false);
                    jButtonPause_M.setEnabled(false);
                    jButtonResume_N.setEnabled(false);
                    jmiPause.setEnabled(false);
                    jmiResume.setEnabled(false);

                    jButtonStep_O.setEnabled(false);
                    jmiStep.setEnabled(false);
                    jButtonRefreshVM_F.setEnabled(false);
                    jButtonUndo_D.setEnabled(false);
                    jButtonRedo_E.setEnabled(false);
                    jButtonSave_C.setEnabled(false);
                    jButtonDebug_K.setEnabled(false);

                    jButtonTestPointWin_R.setEnabled(false);
                    jButtonDigitalWindow_Q.setEnabled(false);
                    jButtonAnalogWindow_P.setEnabled(false);
                    jSpinnerDebugDelayTime.setEnabled(false);
                    jButtonConsoleOut_S.setEnabled(false);

                    jmniDefineVariables.setEnabled(false);
                    jmniPasswordProtection.setEnabled(false);
                    jmniDeletePasswordProtection.setEnabled(false);
                    jmiEigenschaten.setEnabled(false);

                    jmiUndo.setEnabled(false);
                    jmiRedo.setEnabled(false);
                    jmiCut.setEnabled(false);
                    jmiCopy.setEnabled(false);
                    jmiPaste.setEnabled(false);
                    jmiSelectAny.setEnabled(false);

                    jmiSave.setEnabled(false);
                    jmniSaveAsSingleVM.setEnabled(false);
                    // jmniSaveAs.setEnabled(false);
                    jmiSaveAsModul.setEnabled(false);
                    jmiSaveAsJPG.setEnabled(false);

                    jmiVariableWatcher.setEnabled(false);
                    jmiShowAnalogWindow.setEnabled(false);
                    jmiShowDigitalWindow.setEnabled(false);
                    jmiShowTestpointWindow.setEnabled(false);

                    return;
                }

                jmiVariableWatcher.setEnabled(true);
                jmiShowAnalogWindow.setEnabled(true);
                jmiShowDigitalWindow.setEnabled(true);
                jmiShowTestpointWindow.setEnabled(true);

                jmniDeletePasswordProtection.setEnabled(true);
                jmiEigenschaten.setEnabled(true);
                jmiUndo.setEnabled(true);
                jmiRedo.setEnabled(true);

                jmiCut.setEnabled(true);
                jmiCopy.setEnabled(true);
                jmiPaste.setEnabled(true);
                jmiSelectAny.setEnabled(true);

                jmiSave.setEnabled(true);
                jmniSaveAsSingleVM.setEnabled(true);
                // jmniSaveAs.setEnabled(true);
                jmiSaveAsModul.setEnabled(true);
                jmiSaveAsJPG.setEnabled(true);

                jmniDefineVariables.setEnabled(true);
                jmniPasswordProtection.setEnabled(true);

                jButtonConsoleOut_S.setEnabled(true);
                jSpinnerDebugDelayTime.setEnabled(true);
                jButtonTestPointWin_R.setEnabled(true);
                jButtonDigitalWindow_Q.setEnabled(true);
                jButtonAnalogWindow_P.setEnabled(true);

                if (basis != null) {
                    if (basis.projectPath.trim().length() > 0) {
                        jButtonDebug_K.setEnabled(!isSpsProject(basis));
                    }
                }

                jButtonVariables_H.setEnabled(true);
                jButtonRefreshVM_F.setEnabled(true);
                jButtonUndo_D.setEnabled(true);
                jButtonRedo_E.setEnabled(true);
                jButtonSave_C.setEnabled(true);

                if (basis.isLoading()) {
                    return;
                }

                basis.getFrontBasis().sortSubPanels();

                basis.getCircuitBasis().adjustAllElemnts();
                basis.getFrontBasis().adjustAllElemnts();

                basis.getCircuitBasis().checkPins();

                Element element = getVMObject().getSelectedElement();
                if (element != null) {
                    if (element != oldElement) {
                        comboIsEditing = true;
                        jComboBoxElementList.setSelectedItem(element);
                        comboIsEditing = false;
                    }
                    oldElement = element;
                }
                /*
                 * if (getVMObject().getElementCount()!=oldElementCount) {
                 * oldElementCount=getVMObject().getElementCount(); }
                 */

                jButtonStart_J.setEnabled(true);

                jmiSave.setEnabled(true);
                // jmiSaveAsModul.setEnabled(true);
                jmiSelectAny.setEnabled(true);
                jmiStart.setEnabled(true);
                // jButtonDebug.setEnabled(true);
                jmiStop.setEnabled(true);

                jButtonRefreshVM_F.setEnabled(true);

                jButtonPause_M.setEnabled(true);
                jButtonResume_N.setEnabled(true);
                jmiPause.setEnabled(true);
                jmiResume.setEnabled(true);
                jmiStep.setEnabled(true);

                // jComboBox1.setEnabled(true);
                // jComboBox1.setSelectedItem(""+getVMObject().owner.getDelay());
                if (getVMObject().owner.getUndoPointer() > 1) {
                    jmiUndo.setEnabled(true);
                    jButtonUndo_D.setEnabled(true);
                } else {
                    jmiUndo.setEnabled(false);
                    jButtonUndo_D.setEnabled(false);
                }

                if (getVMObject().owner.getUndoPointer() < getVMObject().owner.getUndoHistorySize()) {
                    jmiRedo.setEnabled(true);
                    jButtonRedo_E.setEnabled(true);
                } else {
                    jmiRedo.setEnabled(false);
                    jButtonRedo_E.setEnabled(false);
                }

                if (getVMObject().isRunning()) {
                    jmiStart.setEnabled(false);
                    jmiStop.setEnabled(true);
                    jButtonStart_J.setEnabled(false);
                    jButtonDebug_K.setEnabled(false);
                    jButtonStop_L.setEnabled(true);

                    jButtonStep_O.setEnabled(true);
                    jmiStep.setEnabled(true);
                    // setBarsEnabled(false);

                    jButtonRefreshVM_F.setEnabled(false);

                    if (getVMObject().isPaused()) {
                        jButtonPause_M.setEnabled(false);
                        jButtonResume_N.setEnabled(true);
                        jmiPause.setEnabled(false);
                        jmiResume.setEnabled(true);

                        jButtonStep_O.setEnabled(true);
                        jmiStep.setEnabled(true);
                    } else {
                        jmiPause.setEnabled(true);
                        jmiResume.setEnabled(false);

                        jButtonPause_M.setEnabled(true);
                        jButtonResume_N.setEnabled(false);

                        jButtonStep_O.setEnabled(false);
                        jmiStep.setEnabled(false);
                    }
                } else {
                    jmiStart.setEnabled(true);
                    jmiStop.setEnabled(false);
                    jButtonStart_J.setEnabled(true);
                    jButtonStop_L.setEnabled(false);
                    jButtonPause_M.setEnabled(false);
                    jButtonResume_N.setEnabled(false);
                    jmiPause.setEnabled(false);
                    jmiResume.setEnabled(false);

                    jButtonStep_O.setEnabled(false);
                    jmiStep.setEnabled(false);
                }
            }
        });

        timer.start();

        listeAllElements();
    }

    private void updateStatusBar(Basis basis) {
        StatusBar.State state = StatusBar.State.NO_VM;
        String hint = "";
        VMObject panel = getVMObject();
        if (basis != null && panel != null) {
            if (!basis.isRunning()) {
                state = StatusBar.State.STOPPED;
            } else if (panel.isPaused()) {
                state = StatusBar.State.PAUSED;
            } else {
                state = basis.debugMode ? StatusBar.State.DEBUGGING : StatusBar.State.RUNNING;
            }
            hint = panel.getHint();
            DebugSession.HitInfo hit = basis.getDebugSession().getActiveHit();
            if (hit != null && panel.isPaused()) {
                hint = hit.formatStatusMessage();
            }
        }
        mainPanel.getStatusBar().setState(state);
        mainPanel.getStatusBar().setHint(hint);
        CanvasViewport vp = getActiveViewport();
        mainPanel.getStatusBar().setZoomControlsVisible(vp != null);
        if (vp != null) {
            mainPanel.getStatusBar().setZoomPercent(vp.getZoomPercent());
        }
    }

    private CanvasViewport getActiveViewport() {
        Basis basis = getActualBasis();
        if (basis != null && basis.ownerVMPanel != null) {
            return basis.ownerVMPanel.getActiveViewport();
        }
        return null;
    }

    private boolean comboIsEditing = false;

    public void listeAllElements() {

        VMObject vmObject = getVMObject();
        if (vmObject != null) {
            comboIsEditing = true;
            jComboBoxElementList.removeAllItems();

            Element element = null;
            for (int i = 0; i < vmObject.getElementCount(); i++) {
                element = vmObject.getElement(i);
                jComboBoxElementList.addItem(element);
            }
            jComboBoxElementList.setSelectedItem(vmObject.getSelectedElement());
            comboIsEditing = false;
        }
    }

    private final List<String> selectedPaths = new ArrayList<String>();

    private void saveProjectPanelStatus() {
        selectedPaths.clear();
        MyNode node = (MyNode) projectPalette1.jTree1.getModel().getRoot();
        while (node != null) {
            if (node.isExpanded) {
                selectedPaths.add(node.toString());
            }
            node = (MyNode) node.getNextNode();
        }
    }

    private void recursionRestoreProjectStatus() {
        for (int i = 0; i < projectPalette1.jTree1.getRowCount(); i++) {
            TreePath selPath = projectPalette1.jTree1.getPathForRow(i);
            if (selectedPaths.contains(selPath.getLastPathComponent().toString())) {
                projectPalette1.jTree1.expandRow(i);
            }
        }
    }

    private int projectPanelVersion;

    /**
     * Reads the files of all projects in the background and shows them.
     */
    public void reloadProjectPanel() {
        projectPanelVersion++;
        int version = projectPanelVersion;
        List<Path> directories = openProjects.getDirectories();
        new SwingWorker<List<MyNode>, Object>() {

            @Override
            protected List<MyNode> doInBackground() {
                return projectPalette1.loadProjects(directories);
            }

            @Override
            protected void done() {
                if (version != projectPanelVersion) {
                    // The projects have changed in the meantime.
                    return;
                }
                try {
                    List<MyNode> projects = get();
                    saveProjectPanelStatus();
                    projectPalette1.setProjects(projects);
                    projectPalette1.expandRow(0);
                    recursionRestoreProjectStatus();
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                } catch (java.util.concurrent.ExecutionException ex) {
                    org.tinylog.Logger.error(ex);
                }
            }
        }.execute();
    }

    public void removeVMPanel(VMEditorPanel panel) {
        jPaneVMPanels.remove(panel);
        desktop.remove(panel.basis);
    }

    private MainToolBar createToolBar() {
        MainToolBar toolBar = new MainToolBar();
        toolBar.addButton(jButtonNewProject_A, jmiNewProject.getAccelerator());
        toolBar.addButton(jButtonOpenProject_B, jmiOpenProject.getAccelerator());
        toolBar.addButton(jButtonSave_C, jmiSave.getAccelerator());
        toolBar.addGroup();
        toolBar.addButton(jButtonUndo_D, jmiUndo.getAccelerator());
        toolBar.addButton(jButtonRedo_E, jmiRedo.getAccelerator());
        toolBar.addGroup();
        toolBar.addTextButton(jButtonStart_J, Resources.getString("toolbar.run"), jmiStart.getAccelerator());
        toolBar.addTextButton(jButtonStop_L, Resources.getString("toolbar.stop"), jmiStop.getAccelerator());
        toolBar.addButton(jButtonPause_M, jmiPause.getAccelerator());
        toolBar.addButton(jButtonResume_N, jmiResume.getAccelerator());
        toolBar.addGroup();
        toolBar.addButton(jButtonDebug_K, null);
        toolBar.addButton(jButtonStep_O, jmiStep.getAccelerator());
        toolBar.addField(jLabelDebugDelay, jSpinnerDebugDelayTime);
        toolBar.addGroup();
        toolBar.addButton(jButtonAnalogWindow_P, null);
        toolBar.addButton(jButtonDigitalWindow_Q, null);
        toolBar.addButton(jButtonTestPointWin_R, null);
        toolBar.addButton(jButtonConsoleOut_S, null);
        toolBar.addGroup();
        toolBar.addButton(jButtonRefreshVM_F, null);
        toolBar.addButton(jButtonVariables_H, null);
        toolBar.addButton(jButtonWireLegends_I, null);
        toolBar.add(Box.createHorizontalGlue());
        toolBar.addButton(jButtonOptions_G, null);
        toolBar.addButton(jButtonRepository_T, null);
        toolBar.addButton(jButtonAbout_U, null);
        return toolBar;
    }

    /**
     * Menu accelerators in addition to the ones of the edit menu. The mnemonics of the tool bar (Alt +
     * letter) do not
     * exist on macOS, so everything important has to be reachable using an accelerator.
     */
    private void installShortcuts() {
        int shift = java.awt.event.InputEvent.SHIFT_DOWN_MASK;
        jmiNewProject.setAccelerator(UIUtil.menuShortcut(KeyEvent.VK_N));
        jmiOpenProject.setAccelerator(UIUtil.menuShortcut(KeyEvent.VK_O));
        jmnuOpenSingleVM.setAccelerator(UIUtil.menuShortcut(KeyEvent.VK_O, shift));
        jmiSave.setAccelerator(UIUtil.menuShortcut(KeyEvent.VK_S));
        jmniSaveAsSingleVM.setAccelerator(UIUtil.menuShortcut(KeyEvent.VK_S, shift));
        jmniPrintVM.setAccelerator(UIUtil.menuShortcut(KeyEvent.VK_P));
        jmiStart.setAccelerator(javax.swing.KeyStroke.getKeyStroke(KeyEvent.VK_F5, 0));
        jmiStop.setAccelerator(javax.swing.KeyStroke.getKeyStroke(KeyEvent.VK_F5, shift));
        jmiPause.setAccelerator(javax.swing.KeyStroke.getKeyStroke(KeyEvent.VK_F6, 0));
        jmiStep.setAccelerator(javax.swing.KeyStroke.getKeyStroke(KeyEvent.VK_F7, 0));
        jmiResume.setAccelerator(javax.swing.KeyStroke.getKeyStroke(KeyEvent.VK_F8, 0));
        UIUtil.bindAction(getRootPane(), JComponent.WHEN_IN_FOCUSED_WINDOW, "quickInsert",
                javax.swing.KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, java.awt.event.InputEvent.CTRL_DOWN_MASK),
                e -> quickInsert());
        UIUtil.bindAction(getRootPane(), JComponent.WHEN_IN_FOCUSED_WINDOW, "zoomIn",
                UIUtil.menuShortcut(KeyEvent.VK_EQUALS), e -> zoomActiveViewport(1));
        UIUtil.bindAction(getRootPane(), JComponent.WHEN_IN_FOCUSED_WINDOW, "zoomInNumpad",
                UIUtil.menuShortcut(KeyEvent.VK_ADD), e -> zoomActiveViewport(1));
        UIUtil.bindAction(getRootPane(), JComponent.WHEN_IN_FOCUSED_WINDOW, "zoomOut",
                UIUtil.menuShortcut(KeyEvent.VK_MINUS), e -> zoomActiveViewport(-1));
        UIUtil.bindAction(getRootPane(), JComponent.WHEN_IN_FOCUSED_WINDOW, "zoomOutNumpad",
                UIUtil.menuShortcut(KeyEvent.VK_SUBTRACT), e -> zoomActiveViewport(-1));
        UIUtil.bindAction(getRootPane(), JComponent.WHEN_IN_FOCUSED_WINDOW, "zoomReset",
                UIUtil.menuShortcut(KeyEvent.VK_0), e -> zoomActiveViewport(0));
        UIUtil.bindAction(getRootPane(), JComponent.WHEN_IN_FOCUSED_WINDOW, "zoomFit",
                UIUtil.menuShortcut(KeyEvent.VK_1), e -> zoomActiveViewport(2));
        UIUtil.bindAction(getRootPane(), JComponent.WHEN_IN_FOCUSED_WINDOW, "cleanUpWires",
                UIUtil.menuShortcut(KeyEvent.VK_U, shift), e -> cleanUpActiveWires());
        UIUtil.bindAction(getRootPane(), JComponent.WHEN_IN_FOCUSED_WINDOW, "toggleBreakpoint",
                javax.swing.KeyStroke.getKeyStroke(KeyEvent.VK_F9, 0), e -> toggleSelectedElementBreakpoint());
        UIUtil.bindAction(getRootPane(), JComponent.WHEN_IN_FOCUSED_WINDOW, "commandPalette",
                UIUtil.menuShortcut(KeyEvent.VK_P, shift), e -> openCommandPalette());
        UIUtil.bindAction(getRootPane(), JComponent.WHEN_IN_FOCUSED_WINDOW, "navigationMinimap",
                UIUtil.menuShortcut(KeyEvent.VK_N, shift), e -> openNavigationMinimap());
        UIUtil.bindAction(getRootPane(), JComponent.WHEN_IN_FOCUSED_WINDOW, "contextHelp",
                UIUtil.menuShortcut(KeyEvent.VK_H), e -> openContextHelp());
    }

    private void openCommandPalette() {
        java.util.List<CommandPaletteDialog.CommandEntry> cmds = java.util.List.of(
                new CommandPaletteDialog.CommandEntry("View", "Zoom In", "Ctrl+=", () -> zoomActiveViewport(1)),
                new CommandPaletteDialog.CommandEntry("View", "Zoom Out", "Ctrl+-", () -> zoomActiveViewport(-1)),
                new CommandPaletteDialog.CommandEntry("View", "Reset Zoom (100%)", "Ctrl+0",
                        () -> zoomActiveViewport(0)),
                new CommandPaletteDialog.CommandEntry("View", "Fit Diagram to Window", "Ctrl+1",
                        () -> zoomActiveViewport(2)),
                new CommandPaletteDialog.CommandEntry("Edit", "Clean Up Wires", "Ctrl+Shift+U",
                        this::cleanUpActiveWires),
                new CommandPaletteDialog.CommandEntry("Edit", "Quick Insert Element", "Ctrl+Space", this::quickInsert),
                new CommandPaletteDialog.CommandEntry("Debug", "Toggle Breakpoint", "F9",
                        this::toggleSelectedElementBreakpoint),
                new CommandPaletteDialog.CommandEntry("Debug", "Clear All Breakpoints & Probes", "",
                        () -> DebugMenuActions.clearAll(getActualBasis())),
                new CommandPaletteDialog.CommandEntry("File", "New Project from Template...", "",
                        () -> new ProjectTemplateDialog(this, p -> openVM(p, p.getParent())).setVisible(true)),
                new CommandPaletteDialog.CommandEntry("File", "Build Standalone Executable...", "",
                        () -> new StandaloneBuilderDialog(this, getActiveProjectDir(), elementPath).setVisible(true)),
                new CommandPaletteDialog.CommandEntry("File", "Export Active VM as JSON", "",
                        () -> DiagramJsonActions.exportActiveVmToJson(this, getActualBasis())),
                new CommandPaletteDialog.CommandEntry("File", "Import JSON Diagram", "",
                        () -> DiagramJsonActions.importJsonDiagram(this, p -> openVM(p, null))),
                new CommandPaletteDialog.CommandEntry("Window", "Navigation Minimap", "Ctrl+Shift+N",
                        this::openNavigationMinimap),
                new CommandPaletteDialog.CommandEntry("Window", "Context Help", "Ctrl+H", this::openContextHelp),
                new CommandPaletteDialog.CommandEntry("Window", "Instrument Explorer", "",
                        () -> new InstrumentExplorerDialog(this).setVisible(true)),
                new CommandPaletteDialog.CommandEntry("Window", "Serve Front Panel on Web...", "",
                        () -> new WebFrontPanelDialog(this, this::getActualBasis).setVisible(true)),
                new CommandPaletteDialog.CommandEntry("VM", "Performance Profiler", "",
                        () -> new ProfilerDialog(this, this::getActualBasis).setVisible(true)),
                new CommandPaletteDialog.CommandEntry("VM", "Analyze Diagram", "",
                        () -> DiagramAnalyzerDialog.showForBasis(this, getActualBasis())),
                new CommandPaletteDialog.CommandEntry("VM", "Compare Diagrams (Diff)...", "",
                        () -> new DiagramDiffDialog(this, getActiveVmPath()).setVisible(true)),
                new CommandPaletteDialog.CommandEntry("Debug", "Live Wire Probe Watch", "",
                        () -> new LiveProbeWatchDialog(this, this::getActualBasis).setVisible(true)),
                new CommandPaletteDialog.CommandEntry("Window", "Datatype Legend", "",
                        () -> DataTypeLegend.show(this)));
        new CommandPaletteDialog(this, cmds).setVisible(true);
    }

    private void openNavigationMinimap() {
        new CanvasMinimapDialog(this, this::getActualBasis, () -> {
            CanvasViewport vp = getActiveViewport();
            return vp == null ? null : vp.getScrollPane();
        }).setVisible(true);
    }

    private String getActiveVmPath() {
        Basis basis = getActualBasis();
        return (basis != null && basis.fileName != null) ? basis.fileName : "";
    }

    private String getActiveProjectDir() {
        Basis basis = getActualBasis();
        if (basis != null && basis.fileName != null && !basis.fileName.isBlank()) {
            Path parent = Path.of(basis.fileName).getParent();
            if (parent != null) {
                return parent.toString();
            }
        }
        return "";
    }

    private void openContextHelp() {
        new ContextHelpDialog(this, this::getActualBasis).setVisible(true);
    }

    private void toggleSelectedElementBreakpoint() {
        VMObject vm = getVMObject();
        if (vm != null) {
            DebugMenuActions.toggleElementBreakpoint(vm, vm.getSelectedElement());
        }
    }

    private void zoomActiveViewport(final int mode) {
        CanvasViewport vp = getActiveViewport();
        if (vp == null) {
            return;
        }
        if (mode > 1) {
            vp.fitToWindow();
        } else if (mode > 0) {
            vp.zoomIn();
        } else if (mode < 0) {
            vp.zoomOut();
        } else {
            vp.resetZoom();
        }
        updateStatusBar(getActualBasis());
    }

    private void cleanUpActiveWires() {
        VMObject vm = getVMObject();
        if (vm != null) {
            DiagramAligner.cleanUpWires(vm);
        }
    }

    /**
     * The directory for the settings and temporary files of the user.
     */
    public File getUserDirectory() {
        try {
            // Not URL#getFile(), which leaves special characters such as spaces encoded.
            return new File(userURL.toURI());
        } catch (java.net.URISyntaxException | IllegalArgumentException e) {
            org.tinylog.Logger.error(e);
            return new File(userURL.getFile());
        }
    }

    public void LoadConfigFile() {

        boolean config_file_loaded = false;

        // Alte Config.xml l�schen!
        String fileName = getUserDirectory() + File.separator + "Config.conf";
        File fconf = new File(fileName);
        fconf.delete();

        String fileNameXML = getUserDirectory() + File.separator + "config.xml";
        File fxml = new File(fileNameXML);
        if (fxml.exists()) {
            try (XMLDecoder d = new XMLDecoder(new BufferedInputStream(new FileInputStream(fxml.getAbsolutePath())))) {

                settings = (Settings) d.readObject();
                d.close();

                config_file_loaded = true;
            } catch (IOException ioe) {
                org.tinylog.Logger.error(ioe);
            }
        }

        settings.setLanguage("en_US");
        Locale.setDefault(Locale.US);

        this.setLocation(settings.getMainFrameLocation());

        if (errorWarnings == null) {
            errorWarnings = new FrameErrorWarnings();
        }

        org.tinylog.Logger.info("Locale=" + settings.getLanguage());
    }

    public void openFileAsFront(String projectPath, String vmName) {
        // globalPath = projectPath + "/" + vmName;
        globalPath = projectPath + File.separator + vmName;
        globalProjectPath = projectPath;
        SwingWorker<Object, Object> worker = new SwingWorker<Object, Object>() {

            public Object doInBackground() {
                Tools.dialogWait = new DialogWait();
                Tools.dialogWait.setVisible(true);
                Tools.dialogWait.setLocation(Tools.dialogWait.getLocation().x, Tools.dialogWait.getLocation().y - 150);

                frontMode = true;
                Basis basis = addBasisToVMPanel(globalPath, globalProjectPath, true);
                if (basis == null) {
                    frontMode = false;
                    FrameMain.this.setVisible(true);
                    return null;
                }

                basis.startInFrontMode = true;
                basis.panelMode = true;
                basis.getFrontBasis().sortSubPanels();

                basis.getCircuitBasis().adjustAllElemnts();
                basis.getFrontBasis().adjustAllElemnts();

                basis.getCircuitBasis().checkPins();

                basis.getCircuitBasis().ProcessPinDataType();

                basis.start(false);
                return null;
            }

            protected void done() {
                Tools.dialogWait.dispose();
            }
        };

        worker.execute();

        /*
         * Basis basis = new Basis(this, elementPath); basis.panelMode=true;
         * addBasisToVMPanel(filename);
         * /*basis.loadFromFile(filename,false); basis.vmFilename=filename;
         * basis.fileName=filename;
         * addBasisToVMPanel(basis); basis.frameCircuit=this;
         */
        // basis.startInFrontMode=true;
        // basis.loading=false;
    }

    private void initComponents() {

        jPopupMenu1 = new javax.swing.JPopupMenu();
        jmiClearWindow = new javax.swing.JMenuItem();
        jmiCopyToClip = new javax.swing.JMenuItem();
        jPopupMenu2 = new javax.swing.JPopupMenu();
        jmniCloseAllVMs = new javax.swing.JMenuItem();
        jButtonNewProject_A = new javax.swing.JButton();
        jButtonOpenProject_B = new javax.swing.JButton();
        jButtonSave_C = new javax.swing.JButton();
        jButtonUndo_D = new javax.swing.JButton();
        jButtonRedo_E = new javax.swing.JButton();
        jButtonRefreshVM_F = new javax.swing.JButton();
        jButtonOptions_G = new javax.swing.JButton();
        jButtonVariables_H = new javax.swing.JButton();
        jButtonWireLegends_I = new javax.swing.JButton();
        jButtonStart_J = new javax.swing.JButton();
        jButtonDebug_K = new javax.swing.JButton();
        jButtonStop_L = new javax.swing.JButton();
        jButtonPause_M = new javax.swing.JButton();
        jButtonResume_N = new javax.swing.JButton();
        jButtonStep_O = new javax.swing.JButton();
        jButtonAnalogWindow_P = new javax.swing.JButton();
        jButtonDigitalWindow_Q = new javax.swing.JButton();
        jButtonTestPointWin_R = new javax.swing.JButton();
        jButtonConsoleOut_S = new javax.swing.JButton();
        jButtonRepository_T = new javax.swing.JButton();
        jButtonAbout_U = new javax.swing.JButton();
        jLabelDebugDelay = new javax.swing.JLabel();
        jSpinnerDebugDelayTime = new javax.swing.JSpinner();
        jPanelPropertyEditor = new javax.swing.JPanel();
        jPanelElementList = new javax.swing.JPanel();
        jComboBoxElementList = new javax.swing.JComboBox();
        jPaneVMPanels = new javax.swing.JTabbedPane();
        jMenuBar_MainMenuBar = new javax.swing.JMenuBar();
        jmnuDatei = new javax.swing.JMenu();
        jmiNewProject = new javax.swing.JMenuItem();
        jmiOpenProject = new javax.swing.JMenuItem();
        jmnuOpenSingleVM = new javax.swing.JMenuItem();
        jmiSave = new javax.swing.JMenuItem();
        jmniSaveAsSingleVM = new javax.swing.JMenuItem();
        jmiSaveAsModul = new javax.swing.JMenuItem();
        jmniPrintVM = new javax.swing.JMenuItem();
        jmiSaveAsJPG = new javax.swing.JMenuItem();
        jSeparator1 = new javax.swing.JSeparator();
        jmiCloseWindow = new javax.swing.JMenuItem();
        jmnuEdit = new javax.swing.JMenu();
        jmiUndo = new javax.swing.JMenuItem();
        jmiRedo = new javax.swing.JMenuItem();
        jSeparator2 = new javax.swing.JSeparator();
        jmiCut = new javax.swing.JMenuItem();
        jmiCopy = new javax.swing.JMenuItem();
        jmiPaste = new javax.swing.JMenuItem();
        jmiSelectAny = new javax.swing.JMenuItem();
        jmnuVM = new javax.swing.JMenu();
        jmiStart = new javax.swing.JMenuItem();
        jmiStop = new javax.swing.JMenuItem();
        jmiPause = new javax.swing.JMenuItem();
        jmiResume = new javax.swing.JMenuItem();
        jmiStep = new javax.swing.JMenuItem();
        jmiEigenschaten = new javax.swing.JMenuItem();
        jmniDefineVariables = new javax.swing.JMenuItem();
        jmniPasswordProtection = new javax.swing.JMenuItem();
        jmniDeletePasswordProtection = new javax.swing.JMenuItem();
        jmnuExtras = new javax.swing.JMenu();
        jmniOptions = new javax.swing.JMenuItem();
        jmniChooseLanguage = new javax.swing.JMenuItem();
        jmniCreateSubVM = new javax.swing.JMenuItem();
        jmniCreateNewJavaComponent = new javax.swing.JMenuItem();
        jmniUpdater = new javax.swing.JMenuItem();
        jmnuWindow = new javax.swing.JMenu();
        jmiLegend = new javax.swing.JMenuItem();
        jmiVariableWatcher = new javax.swing.JMenuItem();
        jmiShowAnalogWindow = new javax.swing.JMenuItem();
        jmiShowDigitalWindow = new javax.swing.JMenuItem();
        jmiShowTestpointWindow = new javax.swing.JMenuItem();
        jmniShowErrorsAndWarnings = new javax.swing.JMenuItem();
        jmniCloseAllVms = new javax.swing.JMenuItem();
        jmnuHelp = new javax.swing.JMenu();
        jmnuDocs = new javax.swing.JMenu();
        jmiHomepage = new javax.swing.JMenuItem();
        jmiForum = new javax.swing.JMenuItem();
        jmiTutorials = new javax.swing.JMenuItem();
        jmiMantis = new javax.swing.JMenuItem();
        jmiInfo = new javax.swing.JMenuItem();

        java.util.ResourceBundle bundle = java.util.ResourceBundle.getBundle("VisualLogic/FrameCircuit"); // NOI18N
        jmiClearWindow.setText(bundle.getString("Fenster_bereinigen")); // NOI18N
        jmiClearWindow.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jmiClearWindowActionPerformed(evt);
            }
        });
        jPopupMenu1.add(jmiClearWindow);

        jmiCopyToClip.setText(bundle.getString("Kopieren")); // NOI18N
        jmiCopyToClip.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jmiCopyToClipActionPerformed(evt);
            }
        });
        jPopupMenu1.add(jmiCopyToClip);

        jmniCloseAllVMs.setText("null");
        jmniCloseAllVMs.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jmniCloseAllVMsActionPerformed(evt);
            }
        });
        jPopupMenu2.add(jmniCloseAllVMs);

        setDefaultCloseOperation(javax.swing.WindowConstants.DO_NOTHING_ON_CLOSE);
        setLocationByPlatform(true);
        addWindowFocusListener(new java.awt.event.WindowFocusListener() {
            public void windowGainedFocus(java.awt.event.WindowEvent evt) {
                formWindowGainedFocus(evt);
            }

            public void windowLostFocus(java.awt.event.WindowEvent evt) {
                formWindowLostFocus(evt);
            }
        });
        addWindowListener(new java.awt.event.WindowAdapter() {
            public void windowActivated(java.awt.event.WindowEvent evt) {
                formWindowActivated(evt);
            }

            public void windowClosing(java.awt.event.WindowEvent evt) {
                formWindowClosing(evt);
            }
        });
        addComponentListener(new java.awt.event.ComponentAdapter() {
            public void componentMoved(java.awt.event.ComponentEvent evt) {
                formComponentMoved(evt);
            }

            public void componentResized(java.awt.event.ComponentEvent evt) {
                formComponentResized(evt);
            }

            public void componentShown(java.awt.event.ComponentEvent evt) {
                formComponentShown(evt);
            }
        });
        addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusGained(java.awt.event.FocusEvent evt) {
                formFocusGained(evt);
            }
        });
        addWindowStateListener(new java.awt.event.WindowStateListener() {
            public void windowStateChanged(java.awt.event.WindowEvent evt) {
                formWindowStateChanged(evt);
            }
        });

        Icons.install(jButtonNewProject_A, AllIcons.Legacy.NEW_DOCUMENT, 24); // NOI18N
        jButtonNewProject_A.setToolTipText(bundle.getString("NewProject")); // NOI18N
        jButtonNewProject_A.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButtonNewProject_AActionPerformed(evt);
            }
        });

        Icons.install(jButtonOpenProject_B, AllIcons.Legacy.OPEN, 24); // NOI18N
        jButtonOpenProject_B.setToolTipText(bundle.getString("openProject")); // NOI18N
        jButtonOpenProject_B.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButtonOpenProject_BActionPerformed(evt);
            }
        });

        Icons.install(jButtonSave_C, AllIcons.Legacy.SAVE, 24); // NOI18N
        jButtonSave_C.setToolTipText(bundle.getString("VM_Speichern")); // NOI18N
        jButtonSave_C.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButtonSave_CActionPerformed(evt);
            }
        });

        Icons.install(jButtonUndo_D, AllIcons.Legacy.UNDO, 24); // NOI18N
        jButtonUndo_D.setToolTipText(bundle.getString("Rueckgaengig")); // NOI18N
        jButtonUndo_D.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButtonUndo_DActionPerformed(evt);
            }
        });

        Icons.install(jButtonRedo_E, AllIcons.Legacy.REDO, 24); // NOI18N
        jButtonRedo_E.setToolTipText(bundle.getString("Wiederholen")); // NOI18N
        jButtonRedo_E.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButtonRedo_EActionPerformed(evt);
            }
        });

        Icons.install(jButtonRefreshVM_F, AllIcons.Legacy.REFRESH, 24); // NOI18N
        jButtonRefreshVM_F.setToolTipText(bundle.getString("Reload VM")); // NOI18N
        jButtonRefreshVM_F.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButtonRefreshVM_FActionPerformed(evt);
            }
        });

        Icons.install(jButtonOptions_G, AllIcons.Legacy.PREFERENCES, 24); // NOI18N
        jButtonOptions_G.setToolTipText(bundle.getString("Options")); // NOI18N
        jButtonOptions_G.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButtonOptions_GActionPerformed(evt);
            }
        });

        Icons.install(jButtonVariables_H, AllIcons.Legacy.VARIABLES, 24); // NOI18N
        jButtonVariables_H.setToolTipText(bundle.getString("variable_definition")); // NOI18N
        jButtonVariables_H.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButtonVariables_HActionPerformed(evt);
            }
        });

        Icons.install(jButtonWireLegends_I, AllIcons.Legacy.LEGEND, 24); // NOI18N
        jButtonWireLegends_I.setToolTipText(bundle.getString("Datentyp-Legende")); // NOI18N
        jButtonWireLegends_I.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButtonWireLegends_IActionPerformed(evt);
            }
        });

        Icons.install(jButtonStart_J, AllIcons.Legacy.PLAY, 24); // NOI18N
        jButtonStart_J.setToolTipText(bundle.getString("Start_VM")); // NOI18N
        jButtonStart_J.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButtonStart_JActionPerformed(evt);
            }
        });

        Icons.install(jButtonDebug_K, AllIcons.Legacy.DEBUG, 24); // NOI18N
        jButtonDebug_K.setToolTipText(bundle.getString("Start_VM_(Debug_Modus)")); // NOI18N
        jButtonDebug_K.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButtonDebug_KActionPerformed(evt);
            }
        });

        Icons.install(jButtonStop_L, AllIcons.Legacy.STOP, 24); // NOI18N
        jButtonStop_L.setToolTipText(bundle.getString("Stop_VM")); // NOI18N
        jButtonStop_L.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButtonStop_LActionPerformed(evt);
            }
        });

        Icons.install(jButtonPause_M, AllIcons.Legacy.PAUSE, 24); // NOI18N
        jButtonPause_M.setToolTipText(bundle.getString("Pause_VM")); // NOI18N
        jButtonPause_M.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButtonPause_MActionPerformed(evt);
            }
        });

        Icons.install(jButtonResume_N, AllIcons.Legacy.RESUME, 24); // NOI18N
        jButtonResume_N.setToolTipText(bundle.getString("Weiter_VM")); // NOI18N
        jButtonResume_N.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButtonResume_NActionPerformed(evt);
            }
        });

        Icons.install(jButtonStep_O, AllIcons.Legacy.STEP, 24); // NOI18N
        jButtonStep_O.setToolTipText(bundle.getString("Schritt_VM")); // NOI18N
        jButtonStep_O.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButtonStep_OActionPerformed(evt);
            }
        });

        Icons.install(jButtonAnalogWindow_P, AllIcons.Legacy.GRAPH_NUMERIC, 24); // NOI18N
        jButtonAnalogWindow_P.setToolTipText(bundle.getString("NumerikGraphWindow")); // NOI18N
        jButtonAnalogWindow_P.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButtonAnalogWindow_PActionPerformed(evt);
            }
        });

        Icons.install(jButtonDigitalWindow_Q, AllIcons.Legacy.GRAPH_DIGITAL, 24); // NOI18N
        jButtonDigitalWindow_Q.setToolTipText(bundle.getString("DigitalGraphWindow")); // NOI18N
        jButtonDigitalWindow_Q.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButtonDigitalWindow_QActionPerformed(evt);
            }
        });

        Icons.install(jButtonTestPointWin_R, AllIcons.Legacy.TESTPOINT, 24); // NOI18N
        jButtonTestPointWin_R.setToolTipText(bundle.getString("TestpointWindow")); // NOI18N
        jButtonTestPointWin_R.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButtonTestPointWin_RActionPerformed(evt);
            }
        });

        Icons.install(jButtonConsoleOut_S, AllIcons.Legacy.TERMINAL, 24); // NOI18N
        jButtonConsoleOut_S.setToolTipText(bundle.getString("FrameMain.jButtonConsoleOut_S.toolTipText")); // NOI18N
        jButtonConsoleOut_S.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButtonConsoleOut_SActionPerformed(evt);
            }
        });

        Icons.install(jButtonRepository_T, AllIcons.Legacy.PACKAGE, 24); // NOI18N
        jButtonRepository_T.setText(bundle.getString("FrameMain.jButtonRepository_T.text")); // NOI18N
        jButtonRepository_T.setToolTipText(bundle.getString("FrameMain.jButtonRepository_T.toolTipText")); // NOI18N
        jButtonRepository_T.setEnabled(false);
        jButtonRepository_T.setFocusable(false);
        jButtonRepository_T.setHorizontalTextPosition(javax.swing.SwingConstants.CENTER);
        jButtonRepository_T.setVerticalTextPosition(javax.swing.SwingConstants.BOTTOM);
        jButtonRepository_T.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButtonRepository_TActionPerformed(evt);
            }
        });

        Icons.install(jButtonAbout_U, AllIcons.Legacy.INFORMATION, 24); // NOI18N
        jButtonAbout_U.setToolTipText(bundle.getString("Info")); // NOI18N
        jButtonAbout_U.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButtonAbout_UActionPerformed(evt);
            }
        });

        jLabelDebugDelay.setText(bundle.getString("Delay")); // NOI18N
        jLabelDebugDelay.setToolTipText(bundle.getString("FrameMain.jLabelDebugDelay.toolTipText")); // NOI18N

        jSpinnerDebugDelayTime.setToolTipText(bundle.getString("FrameMain.jSpinnerDebugDelayTime.toolTipText")); // NOI18N
        jSpinnerDebugDelayTime.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                jSpinnerDebugDelayTimeStateChanged(evt);
            }
        });
        jSpinnerDebugDelayTime.addPropertyChangeListener(new java.beans.PropertyChangeListener() {
            public void propertyChange(java.beans.PropertyChangeEvent evt) {
                jSpinnerDebugDelayTimePropertyChange(evt);
            }
        });

        jPanelPropertyEditor.setLayout(new java.awt.BorderLayout());

        jPanelElementList.setLayout(new java.awt.BorderLayout());

        jComboBoxElementList.setToolTipText(bundle.getString("FrameMain.jComboBoxElementList.toolTipText")); // NOI18N
        jComboBoxElementList.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent evt) {
                jComboBoxElementListItemStateChanged(evt);
            }
        });
        jComboBoxElementList.addMouseMotionListener(new java.awt.event.MouseMotionAdapter() {
            public void mouseDragged(java.awt.event.MouseEvent evt) {
                jComboBoxElementListMouseDragged(evt);
            }
        });
        jComboBoxElementList.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jComboBoxElementListActionPerformed(evt);
            }
        });
        jComboBoxElementList.addPropertyChangeListener(new java.beans.PropertyChangeListener() {
            public void propertyChange(java.beans.PropertyChangeEvent evt) {
                jComboBoxElementListPropertyChange(evt);
            }
        });
        jPanelElementList.add(jComboBoxElementList, java.awt.BorderLayout.CENTER);

        jPanelPropertyEditor.add(jPanelElementList, java.awt.BorderLayout.NORTH);

        jPaneVMPanels.setPreferredSize(new java.awt.Dimension(500, 500));
        jPaneVMPanels.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                jPaneVMPanelsStateChanged(evt);
            }
        });
        jPaneVMPanels.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mousePressed(java.awt.event.MouseEvent evt) {
                jPaneVMPanelsMousePressed(evt);
            }
        });
        jMenuBar_MainMenuBar.setBorder(javax.swing.BorderFactory.createEtchedBorder());
        jMenuBar_MainMenuBar.setFont(new java.awt.Font("Serif", 3, 36)); // NOI18N

        jmnuDatei.setMnemonic('D');
        jmnuDatei.setText(bundle.getString("Datei")); // NOI18N
        jmnuDatei.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jmnuDateiActionPerformed(evt);
            }
        });

        Icons.install(jmiNewProject, AllIcons.Legacy.NEW_DOCUMENT, 16); // NOI18N
        jmiNewProject.setText(bundle.getString("NewProject")); // NOI18N
        jmiNewProject.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jmiNewProjectActionPerformed(evt);
            }
        });
        jmnuDatei.add(jmiNewProject);

        Icons.install(jmiOpenProject, AllIcons.Legacy.OPEN, 16); // NOI18N
        jmiOpenProject.setText(bundle.getString("openProject")); // NOI18N
        jmiOpenProject.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jmiOpenProjectActionPerformed(evt);
            }
        });
        jmnuDatei.add(jmiOpenProject);

        Icons.install(jmnuOpenSingleVM, AllIcons.Legacy.OPEN, 16); // NOI18N
        jmnuOpenSingleVM.setText(bundle.getString("VM_Oeffnen")); // NOI18N
        jmnuOpenSingleVM.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jmnuOpenSingleVMActionPerformed(evt);
            }
        });
        jmnuDatei.add(jmnuOpenSingleVM);

        Icons.install(jmiSave, AllIcons.Legacy.SAVE, 16); // NOI18N
        jmiSave.setText(bundle.getString("Speichern")); // NOI18N
        jmiSave.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jmiSaveActionPerformed(evt);
            }
        });
        jmnuDatei.add(jmiSave);

        Icons.install(jmniSaveAsSingleVM, AllIcons.Legacy.SAVE, 16); // NOI18N
        jmniSaveAsSingleVM.setText(bundle.getString("Speichern_als...")); // NOI18N
        jmniSaveAsSingleVM.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jmniSaveAsSingleVMActionPerformed(evt);
            }
        });
        jmnuDatei.add(jmniSaveAsSingleVM);

        Icons.install(jmiSaveAsModul, AllIcons.Legacy.SAVE, 16); // NOI18N
        jmiSaveAsModul.setText(bundle.getString("Als_Modul_speichern")); // NOI18N
        jmiSaveAsModul.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jmiSaveAsModulActionPerformed(evt);
            }
        });
        jmnuDatei.add(jmiSaveAsModul);

        Icons.install(jmniPrintVM, AllIcons.Legacy.PRINT, 16); // NOI18N
        jmniPrintVM.setText(bundle.getString("Print VM")); // NOI18N
        jmniPrintVM.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jmniPrintVMActionPerformed(evt);
            }
        });
        jmnuDatei.add(jmniPrintVM);

        Icons.install(jmiSaveAsJPG, AllIcons.Legacy.EXPORT, 16); // NOI18N
        jmiSaveAsJPG.setText(bundle.getString("Exportieren_als_JPG")); // NOI18N
        jmiSaveAsJPG.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jmiSaveAsJPGActionPerformed(evt);
            }
        });
        jmnuDatei.add(jmiSaveAsJPG);

        javax.swing.JMenuItem jmiNewFromTemplate = new javax.swing.JMenuItem("New Project from Template...");
        jmiNewFromTemplate.addActionListener(
                evt -> new ProjectTemplateDialog(this, p -> openVM(p, p.getParent())).setVisible(true));
        jmnuDatei.add(jmiNewFromTemplate);

        javax.swing.JMenuItem jmiBuildStandalone = new javax.swing.JMenuItem("Build Standalone Executable...");
        jmiBuildStandalone.addActionListener(
                evt -> new StandaloneBuilderDialog(this, getActiveProjectDir(), elementPath).setVisible(true));
        jmnuDatei.add(jmiBuildStandalone);

        javax.swing.JMenuItem jmiExportJson = new javax.swing.JMenuItem("Export as JSON (.vlogic.json)...");
        jmiExportJson.addActionListener(evt -> DiagramJsonActions.exportActiveVmToJson(this, getActualBasis()));
        jmnuDatei.add(jmiExportJson);

        javax.swing.JMenuItem jmiImportJson = new javax.swing.JMenuItem("Import JSON Diagram (.vlogic.json)...");
        jmiImportJson.addActionListener(evt -> DiagramJsonActions.importJsonDiagram(this, p -> openVM(p, null)));
        jmnuDatei.add(jmiImportJson);
        jmnuDatei.add(jSeparator1);

        Icons.install(jmiCloseWindow, AllIcons.Legacy.EXIT, 16); // NOI18N
        jmiCloseWindow.setText(bundle.getString("Schliessen")); // NOI18N
        jmiCloseWindow.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jmiCloseWindowActionPerformed(evt);
            }
        });
        jmnuDatei.add(jmiCloseWindow);

        jMenuBar_MainMenuBar.add(jmnuDatei);

        jmnuEdit.setText(bundle.getString("Bearbeiten")); // NOI18N

        jmiUndo.setAccelerator(com.github.mylibrelab.ui.UIUtil.menuShortcut(java.awt.event.KeyEvent.VK_Z));
        Icons.install(jmiUndo, AllIcons.Legacy.UNDO, 16); // NOI18N
        jmiUndo.setText(bundle.getString("Rueckgaengig")); // NOI18N
        jmiUndo.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jmiUndoActionPerformed(evt);
            }
        });
        jmnuEdit.add(jmiUndo);

        jmiRedo.setAccelerator(com.github.mylibrelab.ui.UIUtil.menuShortcut(java.awt.event.KeyEvent.VK_Y));
        Icons.install(jmiRedo, AllIcons.Legacy.REDO, 16); // NOI18N
        jmiRedo.setText(bundle.getString("Wiederholen")); // NOI18N
        jmiRedo.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jmiRedoActionPerformed(evt);
            }
        });
        jmnuEdit.add(jmiRedo);
        jmnuEdit.add(jSeparator2);

        jmiCut.setAccelerator(com.github.mylibrelab.ui.UIUtil.menuShortcut(java.awt.event.KeyEvent.VK_X));
        Icons.install(jmiCut, AllIcons.Legacy.CUT, 16); // NOI18N
        jmiCut.setText(bundle.getString("Ausschneiden")); // NOI18N
        jmiCut.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jmiCutActionPerformed(evt);
            }
        });
        jmnuEdit.add(jmiCut);

        jmiCopy.setAccelerator(com.github.mylibrelab.ui.UIUtil.menuShortcut(java.awt.event.KeyEvent.VK_C));
        Icons.install(jmiCopy, AllIcons.Legacy.COPY, 16); // NOI18N
        jmiCopy.setText(bundle.getString("Kopieren")); // NOI18N
        jmiCopy.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jmiCopyActionPerformed(evt);
            }
        });
        jmnuEdit.add(jmiCopy);

        jmiPaste.setAccelerator(com.github.mylibrelab.ui.UIUtil.menuShortcut(java.awt.event.KeyEvent.VK_V));
        Icons.install(jmiPaste, AllIcons.Legacy.PASTE, 16); // NOI18N
        jmiPaste.setText(bundle.getString("Einfuegen")); // NOI18N
        jmiPaste.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jmiPasteActionPerformed(evt);
            }
        });
        jmnuEdit.add(jmiPaste);

        jmiSelectAny.setAccelerator(com.github.mylibrelab.ui.UIUtil.menuShortcut(java.awt.event.KeyEvent.VK_A));
        jmiSelectAny.setText(bundle.getString("Alles_markieren")); // NOI18N
        jmiSelectAny.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jmiSelectAnyActionPerformed(evt);
            }
        });
        jmnuEdit.add(jmiSelectAny);
        jmnuEdit.addSeparator();

        JMenu alignMenu = new JMenu("Align & Distribute");
        javax.swing.JMenuItem miAlignLeft = new javax.swing.JMenuItem("Align Left");
        miAlignLeft.addActionListener(e -> DiagramAligner.alignSelected(getVMObject(), DiagramAligner.Alignment.LEFT));
        javax.swing.JMenuItem miAlignCenterX = new javax.swing.JMenuItem("Align Horizontal Center");
        miAlignCenterX.addActionListener(
                e -> DiagramAligner.alignSelected(getVMObject(), DiagramAligner.Alignment.CENTER_X));
        javax.swing.JMenuItem miAlignRight = new javax.swing.JMenuItem("Align Right");
        miAlignRight
                .addActionListener(e -> DiagramAligner.alignSelected(getVMObject(), DiagramAligner.Alignment.RIGHT));
        javax.swing.JMenuItem miAlignTop = new javax.swing.JMenuItem("Align Top");
        miAlignTop.addActionListener(e -> DiagramAligner.alignSelected(getVMObject(), DiagramAligner.Alignment.TOP));
        javax.swing.JMenuItem miAlignCenterY = new javax.swing.JMenuItem("Align Vertical Center");
        miAlignCenterY.addActionListener(
                e -> DiagramAligner.alignSelected(getVMObject(), DiagramAligner.Alignment.CENTER_Y));
        javax.swing.JMenuItem miAlignBottom = new javax.swing.JMenuItem("Align Bottom");
        miAlignBottom.addActionListener(
                e -> DiagramAligner.alignSelected(getVMObject(), DiagramAligner.Alignment.BOTTOM));
        javax.swing.JMenuItem miDistH = new javax.swing.JMenuItem("Distribute Horizontally");
        miDistH.addActionListener(
                e -> DiagramAligner.distributeSelected(getVMObject(), DiagramAligner.Distribution.HORIZONTAL));
        javax.swing.JMenuItem miDistV = new javax.swing.JMenuItem("Distribute Vertically");
        miDistV.addActionListener(
                e -> DiagramAligner.distributeSelected(getVMObject(), DiagramAligner.Distribution.VERTICAL));
        alignMenu.add(miAlignLeft);
        alignMenu.add(miAlignCenterX);
        alignMenu.add(miAlignRight);
        alignMenu.addSeparator();
        alignMenu.add(miAlignTop);
        alignMenu.add(miAlignCenterY);
        alignMenu.add(miAlignBottom);
        alignMenu.addSeparator();
        alignMenu.add(miDistH);
        alignMenu.add(miDistV);
        jmnuEdit.add(alignMenu);

        javax.swing.JMenuItem miCleanWires = new javax.swing.JMenuItem("Clean Up Wires");
        miCleanWires.setAccelerator(UIUtil.menuShortcut(KeyEvent.VK_U, java.awt.event.InputEvent.SHIFT_DOWN_MASK));
        miCleanWires.addActionListener(e -> cleanUpActiveWires());
        jmnuEdit.add(miCleanWires);

        jMenuBar_MainMenuBar.add(jmnuEdit);

        jmnuVM.setText(bundle.getString("VM")); // NOI18N
        jmnuVM.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jmnuVMActionPerformed(evt);
            }
        });

        Icons.install(jmiStart, AllIcons.Legacy.PLAY, 16); // NOI18N
        jmiStart.setText(bundle.getString("Start")); // NOI18N
        jmiStart.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jmiStartActionPerformed(evt);
            }
        });
        jmnuVM.add(jmiStart);

        Icons.install(jmiStop, AllIcons.Legacy.STOP, 16); // NOI18N
        jmiStop.setText(bundle.getString("Stop")); // NOI18N
        jmiStop.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jmiStopActionPerformed(evt);
            }
        });
        jmnuVM.add(jmiStop);

        Icons.install(jmiPause, AllIcons.Legacy.PAUSE, 16); // NOI18N
        jmiPause.setText(bundle.getString("Pause")); // NOI18N
        jmiPause.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jmiPauseActionPerformed(evt);
            }
        });
        jmnuVM.add(jmiPause);

        Icons.install(jmiResume, AllIcons.Legacy.RESUME, 16); // NOI18N
        jmiResume.setMnemonic('F');
        jmiResume.setText(bundle.getString("Weiter")); // NOI18N
        jmiResume.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jmiResumeActionPerformed(evt);
            }
        });
        jmnuVM.add(jmiResume);

        Icons.install(jmiStep, AllIcons.Legacy.STEP, 16); // NOI18N
        jmiStep.setText(bundle.getString("Schritt")); // NOI18N
        jmiStep.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jmiStepActionPerformed(evt);
            }
        });
        jmnuVM.add(jmiStep);

        jmnuVM.addSeparator();
        javax.swing.JMenuItem jmiToggleBp = new javax.swing.JMenuItem("Toggle Breakpoint");
        jmiToggleBp.setAccelerator(javax.swing.KeyStroke.getKeyStroke(KeyEvent.VK_F9, 0));
        jmiToggleBp.addActionListener(evt -> toggleSelectedElementBreakpoint());
        jmnuVM.add(jmiToggleBp);

        javax.swing.JMenuItem jmiClearDebug = new javax.swing.JMenuItem("Clear All Breakpoints & Probes");
        jmiClearDebug.addActionListener(evt -> DebugMenuActions.clearAll(getActualBasis()));
        jmnuVM.add(jmiClearDebug);

        javax.swing.JMenuItem jmiProfiler = new javax.swing.JMenuItem("Performance Profiler...");
        jmiProfiler.addActionListener(evt -> new ProfilerDialog(this, this::getActualBasis).setVisible(true));
        jmnuVM.add(jmiProfiler);

        javax.swing.JMenuItem jmiAnalyze = new javax.swing.JMenuItem("Analyze Diagram...");
        jmiAnalyze.addActionListener(evt -> DiagramAnalyzerDialog.showForBasis(this, getActualBasis()));
        jmnuVM.add(jmiAnalyze);

        javax.swing.JMenuItem jmiDiff = new javax.swing.JMenuItem("Compare Diagrams (Diff)...");
        jmiDiff.addActionListener(evt -> new DiagramDiffDialog(this, getActiveVmPath()).setVisible(true));
        jmnuVM.add(jmiDiff);

        javax.swing.JMenuItem jmiProbeWatch = new javax.swing.JMenuItem("Live Wire Probe Watch...");
        jmiProbeWatch.addActionListener(evt -> new LiveProbeWatchDialog(this, this::getActualBasis).setVisible(true));
        jmnuVM.add(jmiProbeWatch);
        jmnuVM.addSeparator();

        jmiEigenschaten.setText(bundle.getString("Eigenschaften")); // NOI18N
        jmiEigenschaten.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jmiEigenschatenActionPerformed(evt);
            }
        });
        jmnuVM.add(jmiEigenschaten);

        Icons.install(jmniDefineVariables, AllIcons.Legacy.VARIABLES, 16); // NOI18N
        jmniDefineVariables.setText(bundle.getString("variable_definition")); // NOI18N
        jmniDefineVariables.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jmniDefineVariablesActionPerformed(evt);
            }
        });
        jmnuVM.add(jmniDefineVariables);

        Icons.install(jmniPasswordProtection, AllIcons.Legacy.LOCK, 16); // NOI18N
        jmniPasswordProtection.setText(bundle.getString("Passwort Protection")); // NOI18N
        jmniPasswordProtection.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jmniPasswordProtectionActionPerformed(evt);
            }
        });
        jmnuVM.add(jmniPasswordProtection);

        Icons.install(jmniDeletePasswordProtection, AllIcons.Legacy.UNLOCK, 16); // NOI18N
        jmniDeletePasswordProtection.setText(bundle.getString("Delete Password protection")); // NOI18N
        jmniDeletePasswordProtection.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jmniDeletePasswordProtectionActionPerformed(evt);
            }
        });
        jmnuVM.add(jmniDeletePasswordProtection);

        jMenuBar_MainMenuBar.add(jmnuVM);

        jmnuExtras.setText(bundle.getString("FrameMain.jmnuExtras.text_1")); // NOI18N
        jmnuExtras.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jmnuExtrasActionPerformed(evt);
            }
        });

        Icons.install(jmniOptions, AllIcons.Legacy.PREFERENCES, 16); // NOI18N
        jmniOptions.setText(bundle.getString("Options")); // NOI18N
        jmniOptions.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jmniOptionsActionPerformed(evt);
            }
        });
        jmnuExtras.add(jmniOptions);

        Icons.install(jmniChooseLanguage, AllIcons.Legacy.LANGUAGE, 16); // NOI18N
        jmniChooseLanguage.setText(bundle.getString("language")); // NOI18N
        jmniChooseLanguage.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jmniChooseLanguageActionPerformed(evt);
            }
        });
        jmnuExtras.add(jmniChooseLanguage);

        jmniCreateSubVM.setText(bundle.getString("Create SubVM")); // NOI18N
        jmniCreateSubVM.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jmniCreateSubVMActionPerformed(evt);
            }
        });
        jmnuExtras.add(jmniCreateSubVM);

        Icons.install(jmniCreateNewJavaComponent, AllIcons.Legacy.ADD_ELEMENT, 16); // NOI18N
        jmniCreateNewJavaComponent.setText(bundle.getString("Create Java Component")); // NOI18N
        jmniCreateNewJavaComponent.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jmniCreateNewJavaComponentActionPerformed(evt);
            }
        });
        jmnuExtras.add(jmniCreateNewJavaComponent);

        Icons.install(jmniUpdater, AllIcons.Legacy.PACKAGE, 16); // NOI18N
        jmniUpdater.setText(bundle.getString("FrameMain.jmniUpdater.text")); // NOI18N
        jmniUpdater.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jmniUpdaterActionPerformed(evt);
            }
        });
        jmnuExtras.add(jmniUpdater);

        jMenuBar_MainMenuBar.add(jmnuExtras);

        jmnuWindow.setText(bundle.getString("Fenster")); // NOI18N

        Icons.install(jmiLegend, AllIcons.Legacy.LEGEND, 16); // NOI18N
        jmiLegend.setText(bundle.getString("Datentyp-Legende")); // NOI18N
        jmiLegend.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jmiLegendActionPerformed(evt);
            }
        });
        jmnuWindow.add(jmiLegend);

        Icons.install(jmiVariableWatcher, AllIcons.Legacy.WATCH, 16); // NOI18N
        jmiVariableWatcher.setText(bundle.getString("Variable Watcher")); // NOI18N
        jmiVariableWatcher.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jmiVariableWatcherActionPerformed(evt);
            }
        });
        jmnuWindow.add(jmiVariableWatcher);

        Icons.install(jmiShowAnalogWindow, AllIcons.Legacy.GRAPH_NUMERIC, 16); // NOI18N
        jmiShowAnalogWindow.setText(bundle.getString("NumerikGraphWindow")); // NOI18N
        jmiShowAnalogWindow.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jmiShowAnalogWindowActionPerformed(evt);
            }
        });
        jmnuWindow.add(jmiShowAnalogWindow);

        Icons.install(jmiShowDigitalWindow, AllIcons.Legacy.GRAPH_DIGITAL, 16); // NOI18N
        jmiShowDigitalWindow.setText(bundle.getString("DigitalGraphWindow")); // NOI18N
        jmiShowDigitalWindow.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jmiShowDigitalWindowActionPerformed(evt);
            }
        });
        jmnuWindow.add(jmiShowDigitalWindow);

        Icons.install(jmiShowTestpointWindow, AllIcons.Legacy.TESTPOINT, 16); // NOI18N
        jmiShowTestpointWindow.setText(bundle.getString("TestpointWindow")); // NOI18N
        jmiShowTestpointWindow.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jmiShowTestpointWindowActionPerformed(evt);
            }
        });
        jmnuWindow.add(jmiShowTestpointWindow);

        Icons.install(jmniShowErrorsAndWarnings, AllIcons.Legacy.ERROR_LOG, 16); // NOI18N
        jmniShowErrorsAndWarnings.setText(bundle.getString("Show Errors and Warnings")); // NOI18N
        jmniShowErrorsAndWarnings.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jmniShowErrorsAndWarningsActionPerformed(evt);
            }
        });
        jmnuWindow.add(jmniShowErrorsAndWarnings);

        jmnuWindow.addSeparator();
        javax.swing.JMenuItem jmiCmdPalette = new javax.swing.JMenuItem("Command Palette... (Ctrl+Shift+P)");
        jmiCmdPalette.addActionListener(evt -> openCommandPalette());
        jmnuWindow.add(jmiCmdPalette);

        javax.swing.JMenuItem jmiMinimap = new javax.swing.JMenuItem("Navigation Minimap (Ctrl+Shift+N)");
        jmiMinimap.addActionListener(evt -> openNavigationMinimap());
        jmnuWindow.add(jmiMinimap);

        javax.swing.JMenuItem jmiContextHelp = new javax.swing.JMenuItem("Context Help (Ctrl+H)");
        jmiContextHelp.addActionListener(evt -> openContextHelp());
        jmnuWindow.add(jmiContextHelp);

        javax.swing.JMenuItem jmiInstrumentExplorer = new javax.swing.JMenuItem("Instrument Explorer...");
        jmiInstrumentExplorer.addActionListener(evt -> new InstrumentExplorerDialog(this).setVisible(true));
        jmnuWindow.add(jmiInstrumentExplorer);

        javax.swing.JMenuItem jmiWebPanel = new javax.swing.JMenuItem("Serve Front Panel on Web...");
        jmiWebPanel.addActionListener(evt -> new WebFrontPanelDialog(this, this::getActualBasis).setVisible(true));
        jmnuWindow.add(jmiWebPanel);

        javax.swing.JMenuItem jmiDatatypeLegend = new javax.swing.JMenuItem("Datatype Legend");
        jmiDatatypeLegend.addActionListener(evt -> DataTypeLegend.show(this));
        jmnuWindow.add(jmiDatatypeLegend);
        jmnuWindow.addSeparator();

        jmniCloseAllVms.setText(bundle.getString("Close All VMs")); // NOI18N
        jmniCloseAllVms.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jmniCloseAllVmsActionPerformed(evt);
            }
        });
        jmnuWindow.add(jmniCloseAllVms);

        jMenuBar_MainMenuBar.add(jmnuWindow);

        jmnuHelp.setText(bundle.getString("Hilfe")); // NOI18N

        Icons.install(jmnuDocs, AllIcons.Legacy.HELP, 16); // NOI18N
        jmnuDocs.setText(bundle.getString("FrameMain.jmnuDocs.text")); // NOI18N
        jmnuHelp.add(jmnuDocs);

        Icons.install(jmiHomepage, AllIcons.Legacy.INTERNET, 16); // NOI18N
        jmiHomepage.setText(bundle.getString("FrameMain.jmiHomepage")); // NOI18N
        jmiHomepage.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jmiHomepageActionPerformed(evt);
            }
        });
        jmnuHelp.add(jmiHomepage);

        Icons.install(jmiForum, AllIcons.Legacy.INTERNET, 16); // NOI18N
        jmiForum.setText(bundle.getString("FrameMain.jmiForum")); // NOI18N
        jmiForum.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jmiForumActionPerformed(evt);
            }
        });
        jmnuHelp.add(jmiForum);

        Icons.install(jmiTutorials, AllIcons.Legacy.INTERNET, 16); // NOI18N
        jmiTutorials.setText(bundle.getString("FrameMain.jmiTutorials")); // NOI18N
        jmiTutorials.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jmiTutorialsActionPerformed(evt);
            }
        });
        jmnuHelp.add(jmiTutorials);

        Icons.install(jmiMantis, AllIcons.Legacy.INTERNET, 16); // NOI18N
        jmiMantis.setText(bundle.getString("FrameMain.jmiMantis")); // NOI18N
        jmiMantis.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jmiMantisActionPerformed(evt);
            }
        });
        jmnuHelp.add(jmiMantis);

        Icons.install(jmiInfo, AllIcons.Legacy.INFORMATION, 16); // NOI18N
        jmiInfo.setText(bundle.getString("Info")); // NOI18N
        jmiInfo.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jmiInfoActionPerformed(evt);
            }
        });
        jmnuHelp.add(jmiInfo);

        jMenuBar_MainMenuBar.add(jmnuHelp);

        setJMenuBar(jMenuBar_MainMenuBar);
    }

    private boolean unusedPinsExist() {
        Basis basis = getActualBasis();
        if (basis != null) {
            VMObject circuit = basis.getCircuitBasis();

            // Alle Element als noch nicht Compiliert markieren
            for (int i = 0; i < circuit.getElementCount(); i++) {
                Element element = circuit.getElement(i);

                for (int j = 0; j < element.getPinCount(); j++) {
                    JPin pin = element.getPin(j);

                    if (pin.draht == null) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private String extraceNumber(String str, int startIndex) {
        String ch;
        for (int i = startIndex; i < str.length(); i++) {
            ch = str.substring(i, i + 1);
            if (ch.equalsIgnoreCase("%")) {
                String res = str.substring(startIndex, i);
                return res;
            }
        }
        return "";
    }

    private String eval(String str) {
        String result = "";
        Expression parser = new Expression();
        ParserCode.Expression.Scanner scanner = new ParserCode.Expression.Scanner(new java.io.StringReader(str));

        Expression.liste.clear();

        while (scanner.ttype != ParserCode.Expression.Scanner.TT_EOF) {
            try {
                parser.yyparse(scanner, null);

                for (int i = 0; i < Expression.liste.size(); i++) {
                    result += Expression.liste.get(i) + "\n";
                }
                break;
            } catch (IOException ioException) {
                org.tinylog.Logger.error(ioException);
            } catch (Expression.yyException e) {
                org.tinylog.Logger.error(e);
            }
        }

        return result;
    }

    private String substitude(String str, Element element) {
        int index;

        while (true) {
            index = str.indexOf("%eval-property%");

            if (index > -1) {
                int idx = str.indexOf("\n", index);

                org.tinylog.Logger.info("idx=" + idx);
                String aa = "%eval-property%";
                String str2 = str.substring(index + aa.length(), idx);
                str2 = str2.trim();

                // Zeile entfernen das Wort aus dem String!
                String strOben = str.substring(0, index);

                ElementProperty prop = element.getProperty(str2);

                String strMitte = "";
                if (prop != null) {
                    if (prop.referenz != null) {
                        strMitte = "" + eval(prop.referenz.toString());
                    }
                }
                String strUnten = str.substring(idx);

                str = strOben + strMitte + strUnten;
                org.tinylog.Logger.info("" + str);
            }
            if (index == -1) {
                break;
            }
        }

        while (true) {
            index = str.indexOf("%get-property%");

            if (index > -1) {
                int idx = str.indexOf(" ", index);

                int idx2 = str.indexOf(" ", idx + 1);
                int idx3 = str.indexOf("\n", index);

                if (idx2 > -1) {
                    idx = idx2;
                } else if (idx3 > -1) {
                    idx = idx3;
                }

                org.tinylog.Logger.info("idx=" + idx);
                String aa = "%get-property%";
                String str2 = str.substring(index + aa.length(), idx);
                str2 = str2.trim();

                // Zeile entfernen das Wort aus dem String!
                String strOben = str.substring(0, index);

                ElementProperty prop = element.getProperty(str2);

                String strMitte = "";
                if (prop != null) {
                    if (prop.referenz != null) {
                        strMitte = prop.referenz.toString();
                    }
                }
                String strUnten = str.substring(idx);

                str = strOben + strMitte + strUnten;
                org.tinylog.Logger.info("" + str);
            }
            if (index == -1) {
                break;
            }
        }

        while (true) {

            index = str.indexOf("%pin");

            if (index > -1) {
                String number = extraceNumber(str, index + 4);

                // L�sche das Wort aus dem String!
                String newString = str.substring(0, index);

                JPin pin = element.getPin(Integer.parseInt(number));

                if (pin.draht != null) {
                    int id = pin.draht.getDestElementID();
                    /*
                     * if (id==element.getID()) {
                     * newString+="element_"+element.getID()+"_pin"+number; }else
                     */
                    {
                        int destPinNr = pin.draht.getDestPin();
                        String elementPin = "ELEMENT" + id + "_PIN" + destPinNr;

                        newString += elementPin;
                        // int regNr=suchNachEntsprechenderRegisterNr(elementPin);
                        // newString+="R"+regNr;
                    }
                } else {
                    newString += "R0";
                }

                newString += str.substring(index + 4 + number.length() + 1);
                str = newString;
            }

            if (index == -1) {
                break;
            }
        }

        while (true) {
            index = str.indexOf("%procedure");

            if (index > -1) {
                // L�sche das Wort aus dem String!
                String newString = str.substring(0, index);

                String xx = "ELEMENT" + element.getID();
                newString += xx;
                newString += str.substring(index + 11);
                str = newString;
            }

            if (index == -1) {
                break;
            }
        }

        while (true) {
            index = str.indexOf("%notify");

            if (index > -1) {
                String number = extraceNumber(str, index + 7);
                if (number.trim().equalsIgnoreCase("")) {
                    Tools.showMessage(this, "Notify Number not found!");
                    return str;
                }

                // L�sche das Wort aus dem String!
                String newString = str.substring(0, index);

                // newString+="NOTIFY";
                JPin pin = element.getPin(Integer.parseInt(number));
                if (number.trim().equalsIgnoreCase("")) {
                    Tools.showMessage(this, "Notify Number not found!");
                    return str;
                }

                if (pin.draht != null) {
                    int id = pin.draht.getDestElementID();

                    newString += "PUSH_NEXTELEMENT ELEMENT" + id
                            + "// PUSHT die Adresse des NextElements in den Stack\n";
                } else {
                    newString += "";
                }
                newString += str.substring(index + 7 + number.length() + 1);
                str = newString;
            }

            if (index == -1) {
                break;
            }
        }

        while (true) {
            index = str.indexOf("%nextElement");

            if (index > -1) {
                String number = extraceNumber(str, index + 12);
                if (number.trim().equalsIgnoreCase("")) {
                    Tools.showMessage(this, "nextElement-PinNr not found!");
                    return str;
                }

                // L�sche das Wort aus dem String!
                String newString = str.substring(0, index);

                // newString+="NOTIFY";
                JPin pin = element.getPin(Integer.parseInt(number));
                if (number.trim().equalsIgnoreCase("")) {
                    Tools.showMessage(this, "nextElement-PinNr not found!");
                    return str;
                }

                if (pin.draht != null) {
                    int id = pin.draht.getDestElementID();
                    /*
                     * if (id==element.getID()) { Tools.showMessage(this,"NotifyID==elementID!");
                     * return str; }else
                     */
                    {
                        int destPinNr = pin.draht.getDestPin();
                        newString += "ELEMENT" + id;
                        // newString += "ADD_NEXTELEMENT // Adress in NextElement Queue FIFO!\n";
                    }
                } else {
                    newString += "";
                }

                newString += str.substring(index + 12 + number.length() + 1);
                str = newString;
            }

            if (index == -1) {
                break;
            }
        }

        // Einheitliche Formatierung : Einr�cken
        String result = "";

        int i = 0;
        int old = 0;
        String ch = "";
        while (i < str.length()) {
            ch = str.substring(i, i + 1);
            if (ch.equalsIgnoreCase("\n")) {
                String aa = str.substring(old, i).trim() + "\n";
                result += "  " + aa;
                // System.out.println("aa="+aa);
                old = i;
            }
            i++;
        }

        return result;
    }

    // Ergebnis ist der Code der Linken, eigener und Rechten Elemente
    // PinNr ist der zu analysierende Pin des Elements
    private String recursion(VMObject circuit, int srcElementID, Element element) {
        // System.out.println(element.getCaption());
        element.isAlreadyCompiled = true;
        String code = "";
        // Alle Inputs
        for (int j = 0; j < element.getPinCount(); j++) {
            JPin pin = element.getPin(j);

            if (pin.draht != null && pin.pinIO == JPin.PIN_INPUT) {
                if (pin.draht.getSourceElementID() == srcElementID) {
                } else {
                    Element el = circuit.getElementWithID(pin.draht.getSourceElementID());

                    if (!el.isAlreadyCompiled) {
                        code += recursion(circuit, element.getID(), el);
                    }
                }
            }
        }
        String eigenerCode = (String) element.jGetTag(2);
        // code += eigenerCode;
        // code += substitudeMCUFlowChart(eigenerCode, element);
        code += substitude(eigenerCode, element);

        // Alle Outputs
        for (int j = 0; j < element.getPinCount(); j++) {
            JPin pin = element.getPin(j);

            if (pin.draht != null && pin.pinIO == JPin.PIN_OUTPUT) {
                if (pin.draht.getDestElementID() == srcElementID) {
                } else {
                    Element el = circuit.getElementWithID(pin.draht.getDestElementID());
                    if (!el.isAlreadyCompiled) {
                        code += recursion(circuit, element.getID(), el);
                    }
                }
            }
        }

        return code;
    }

    public String generateMCUCode() {
        Basis basis = getActualBasis();

        String code = "";
        code += "// *********************************************************\n";
        code += "// * Code generated from MyOpenLab (www.MyOpenLab.org)\n";
        code += "// * MyOpenLab is Freeware!\n";
        code += "// * This Code is generated from MyOpenLab v." + Version.strApplicationVersion + " "
                + Version.strStatus + "\n";
        code += "// * Date : " + new java.util.Date() + " \n";
        code += "// *********************************************************\n\n";

        // code+="GOTO MAIN // JUMP To Main Routine\n\n";
        if (basis != null) {
            VMObject circuit = basis.getCircuitBasis();

            // Globals
            code += "// GLOBALS\n";
            for (int i = 0; i < circuit.getElementCount(); i++) {
                Element element = circuit.getElement(i);
                String str = (String) element.jGetTag(4);
                if (str != null) {
                    code += str;
                }
            }
            code += "\n";

            // Alle Element als noch nicht Compiliert markieren
            for (int i = 0; i < circuit.getElementCount(); i++) {
                Element element = circuit.getElement(i);
                element.isAlreadyCompiled = false;
            }

            code += "BEGIN:\n";

            for (int i = 0; i < circuit.getElementCount(); i++) {
                Element element = circuit.getElement(i);
                if (element.isAlreadyCompiled == false) {
                    code += recursion(circuit, -1, element);
                }
            }
            code += "GOTO BEGIN\n";
        }

        return code;
    }

    /*
     * private String substitudeMCUFlowChart(String str, Element element) { int
     * index; while (true) {
     * index = str.indexOf("%pin"); if (index > -1) { String number =
     * extraceNumber(str, index + 4); //
     * L�sche das Wort aus dem String! String newString = str.substring(0, index);
     * JPin pin =
     * element.getPin(Integer.parseInt(number)); if (pin.draht != null) { int id =
     * pin.draht.getDestElementID(); //int destPinNr = pin.draht.getDestPin();
     * String elementPin =
     * "ELEMENT" + id; newString += elementPin; } newString += str.substring(index +
     * 4 + number.length()
     * + 1, str.length()); str = newString; } if (index == -1) { break; } } return
     * str; }
     */
    // Ergebnis ist der Code der Linken, eigener und Rechten Elemente
    // PinNr ist der zu analysierende Pin des Elements
    private String recursionMCUFlowChart(VMObject circuit, Element element) {
        // System.out.println(element.getCaption());
        element.isAlreadyCompiled = true;
        String code = "";

        String eigenerCode = (String) element.jGetTag(2);

        // code += substitudeMCUFlowChart(eigenerCode, element);
        code += substitude(eigenerCode, element);

        // Alle Outputs
        for (int i = 0; i < element.getPinCount(); i++) {
            JPin pin = element.getPin(i);
            if (pin.draht != null && pin.pinIO == JPin.PIN_OUTPUT) {
                int dstID = pin.draht.getDestElementID();
                // int dstPin = pin.draht.getDestPin();

                Element dstElement = circuit.getElementWithID(dstID);
                if (!dstElement.isAlreadyCompiled) {
                    code += recursionMCUFlowChart(circuit, dstElement);
                }
            }
        }

        return code;
    }

    public String generateMCUFlowChartCode() {
        Basis basis = getActualBasis();

        String code = "";
        code += "// *********************************************************\n";
        code += "// * Code generated from MyOpenLab (www.MyOpenLab.org)\n";
        code += "// * MyOpenLab is Freeware!\n";
        code += "// * This Code is generated from MyOpenLab v." + Version.strApplicationVersion + " "
                + Version.strStatus + "\n";
        code += "// * Date : " + new java.util.Date() + " \n";
        code += "// *********************************************************\n\n";

        // code+="GOTO MAIN // JUMP To Main Routine\n\n";
        if (basis != null) {
            VMObject circuit = basis.getCircuitBasis();

            // Remove all Errors and Warnings
            errorWarnings.clearMessages();

            // Code generierung f�r jedes Element ausl�sen!
            for (int i = 0; i < circuit.getElementCount(); i++) {
                Element element = circuit.getElement(i);

                element.classRef.xonStart();
            }
            String errors = errorWarnings.getMessages();

            if (errors.trim().length() > 0) {
                return "";
            }

            // Variablen
            code += "// Variables\n";

            String[] vars = basis.vsGetVariablesNames();

            for (int j = 0; j < vars.length; j++) {
                code += "  DIM " + vars[j] + ", SSHORT\n";
            }

            // Globals
            code += "// GLOBALS\n";
            for (int i = 0; i < circuit.getElementCount(); i++) {
                Element element = circuit.getElement(i);
                String str = (String) element.jGetTag(4);
                if (str != null) {
                    code += str;
                }
            }
            code += "\n";

            // code += "GOTO MAIN\n";
            // Alle Element als noch nicht Compiliert markieren
            for (int i = 0; i < circuit.getElementCount(); i++) {
                Element element = circuit.getElement(i);
                element.isAlreadyCompiled = false;
            }

            int startProcID = 0;

            for (int i = 0; i < circuit.getElementCount(); i++) {
                Element element = circuit.getElement(i);
                String str = element.getInternName();

                if (element.isAlreadyCompiled == false && str.equalsIgnoreCase("#MCU-FLOWCHART-START#")) {
                    startProcID = element.getID();

                    code += recursionMCUFlowChart(circuit, element);
                }
            }

            // code += "// MAIN\n";
            // code += "MAIN:\n";
            // code += "CALL ELEMENT"+startProcID+"\n";
        }

        return code;
    }

    private boolean isElementMCUFlowChartElement(Element element) {
        String str = element.getInternName().substring(0, 13);
        return str.equalsIgnoreCase("#MCU-FLOWCHART");
    }

    public String generateMCUVMCode() {
        Basis basis = getActualBasis();
        String code = "";
        code += "// *********************************************************\n";
        code += "// * Code generated from MyOpenLab (www.MyOpenLab.org)\n";
        code += "// * MyOpenLab is Freeware!\n";
        code += "// * This is a nano VM for MyOpenLab v." + Version.strApplicationVersion + " " + Version.strStatus
                + "\n";
        code += "// * Date : " + new java.util.Date() + " \n";
        code += "// *********************************************************\n\n\n";
        // code+="GOTO MAIN // JUMP To Main Routine\n\n";
        if (basis != null) {
            VMObject circuit = basis.getCircuitBasis();
            for (int i = 0; i < circuit.getElementCount(); i++) {
                Element element = circuit.getElement(i);
                String eventHandler = (String) element.jGetTag(3);
                if (eventHandler != null) {
                    code += eventHandler;
                }
            }
            code += "\n";
            // code+=" // Register 0 is only for Operation Results (ADD, SUB, AND,...)\n";
            // Alles Element.Pins eine Variable zuweisen
            code += "  // Variables\n";
            for (int i = 0; i < circuit.getElementCount(); i++) {
                Element element = circuit.getElement(i);
                for (int j = 0; j < element.getPinCount(); j++) {
                    if (element.getPin(j).draht != null) {
                        if (element.getPin(j).dataType == ExternalIF.C_BOOLEAN) {
                            code += "  DIM ELEMENT" + element.getID() + "_PIN" + j + ",BYTE\n";
                        }
                        if (element.getPin(j).dataType == ExternalIF.C_INTEGER) {
                            code += "  DIM ELEMENT" + element.getID() + "_PIN" + j + ",WORD\n";
                        }

                        // code += " DIM ELEMENT" + element.getID() + "_PIN" + j + "\n";
                    }
                }
            }
            code += "\n";
            // Element Globals
            code += "  // Element globals\n";
            for (int i = 0; i < circuit.getElementCount(); i++) {
                Element element = circuit.getElement(i);
                String str = (String) element.jGetTag(4);
                if (str != null) {
                    code += substitude(str, element);
                }
            }
            code += "\n";
            code += " GOTO MAIN\n";
            code += "\n";

            // Deklaration der Prozeduren
            for (int i = 0; i < circuit.getElementCount(); i++) {
                Element element = circuit.getElement(i);
                code += "//******************************************************\n";
                code += "//* FUNCTION " + element.getCaption() + "\n";
                code += "//******************************************************\n";
                code += "ELEMENT" + element.getID() + ":\n";
                code += "\n";
                String str = element.jGetTag(2) + "\n";
                if (str != null) {
                    code += substitude(str, element);
                }
                code += "RETURN\n\n";
            }
            // Initalisationen
            code += "MAIN:\n";
            code += "  //INIT-BLOCK\n";
            for (int i = 0; i < circuit.getElementCount(); i++) {
                Element element = circuit.getElement(i);
                String str = (String) element.jGetTag(5);
                if (str != null && str.trim().length() > 0) {
                    code += "  //--INIT : ELEMENT_" + element.getID() + "-" + element.getCaption() + "\n";
                    code += substitude(str, element);
                    // System.out.println("code="+code);
                }
            }
            code += "MAIN_BEGIN:\n";
            // Main-Init Block
            code += "  //---BEGIN EVENT-Handler \n";
            for (int i = 0; i < circuit.getElementCount(); i++) {
                Element element = circuit.getElement(i);
                String eventHandler = (String) element.jGetTag(1);
                if (eventHandler != null && eventHandler.trim().length() > 0) {
                    code += "  //--EVENT-H : ELEMENT_" + element.getID() + "-" + element.getCaption() + "\n";
                    code += substitude(eventHandler, element);
                }
            }
            code += "  //---END EVENT-Handler \n";
            for (int i = 0; i < circuit.getElementCount(); i++) {
                Element element = circuit.getElement(i);
                String eventHandler = (String) element.jGetTag(0);
                if (eventHandler != null && eventHandler.equalsIgnoreCase("REGISTER_AS_EVENTHANDLER")) {
                    code += "    element_" + element.getID() + "();\n";
                }
            }

            code += "  PROCESS_NEXTELEMENT\n";
            code += "  PROCESS_TIMERS\n";

            /*
             * code += "  MAIN_LOOP:\n"; code +=
             * "    POP NEXTELEMENT        // GET NEXTELEMENT\n"; code +=
             * "    CMP NEXTELEMENT,0      // if (NEXTELEMENT==0) Stack=0 -> Stack is Empty!\n"
             * ; code +=
             * "    JMP_IF_A=B MAIN_BEGIN  // then goto MAIN\n"; code +=
             * "    CALL NEXTELEMENT       // CALLS NEXTELEMENT procedure\n";
             */
            code += "  GOTO MAIN_BEGIN\n";
            code += "MAIN_EXIT:\n";
        }
        return code;
    }

    private void jmniSaveAsSingleVMActionPerformed(java.awt.event.ActionEvent evt) {
        Basis basis = getActualBasis();

        if (basis != null) {
            basis.saveAs();
        }
    }

    private boolean isInJDKMode() {
        JavaCompiler jc = null;
        StandardJavaFileManager sjfm = null;
        try {

            jc = ToolProvider.getSystemJavaCompiler();
            sjfm = jc.getStandardFileManager(null, null, null);
        } /* TODO do we need this here ? */ catch (Exception ex) {
            return false;
        }

        return true;
    }

    private void jmniCreateNewJavaComponentActionPerformed(java.awt.event.ActionEvent evt) {
        createJavaComponent();
    }

    /**
     * Starts the assistent for a new Java element.
     */
    public void createJavaComponent() {

        if (isInJDKMode()) {
            DialogNewJavaComponentAssistent frm = new DialogNewJavaComponentAssistent(this, true);
            frm.setVisible(true);

            if (DialogNewJavaComponentAssistent.result) {
                String mappedFile = Tools.mapFile(elementPath + DialogNewJavaComponentAssistent.group);
                String grp = new File(mappedFile).getAbsolutePath();

                // String circuitPath = new File(Tools.userElementPath +
                // "/CircuitElements").getAbsolutePath();
                String circuitPath = new File(Tools.userElementPath + File.separator + "CircuitElements")
                        .getAbsolutePath();
                // String frontPath = new File(Tools.userElementPath +
                // "/FrontElements").getAbsolutePath();
                String frontPath = new File(Tools.userElementPath + File.separator + "FrontElements").getAbsolutePath();

                /*
                 * if (grp.equalsIgnoreCase(circuitPath) || grp.equalsIgnoreCase(frontPath)) {
                 * Tools.showMessage(this,java.util.ResourceBundle.getBundle(
                 * "VisualLogic/Messages").
                 * getString("you can not put Element in Root Directory!")); return; }
                 */
                // String basisDir = grp + "/" + frm.compName;
                // String srcDir = grp + "/" + frm.compName + "/src";
                // String binDir = grp + "/" + frm.compName + "/bin";
                String basisDir = grp + File.separator + DialogNewJavaComponentAssistent.compName;
                // String srcDir = grp + File.separator + frm.compName + "/src";
                String srcDir = grp + File.separator + DialogNewJavaComponentAssistent.compName + File.separator
                        + "src";
                // String binDir = grp + File.separator + frm.compName + "/bin";
                String binDir = grp + File.separator + DialogNewJavaComponentAssistent.compName + File.separator
                        + "bin";

                // String str = grp + "/" + frm.compName;
                String str = grp + File.separator + DialogNewJavaComponentAssistent.compName;
                new File(str).mkdir();
                new File(srcDir).mkdir();
                new File(binDir).mkdir();
                try {
                    copyFiles(elementPath + "/compTemplate/icon.gif", str + "/icon.gif", false);
                    copyFiles(elementPath + "/compTemplate/bin/image.gif", str + "/bin/image.gif", false);

                    frm.generateSrcFiles(basisDir, srcDir, DialogNewJavaComponentAssistent.type);

                    Tools.showMessage(this, java.util.ResourceBundle.getBundle("VisualLogic/Messages")
                            .getString("Don't forget to compile the new Element"));

                    // frmCodeEditor frmCode = new frmCodeEditor(this);
                    String strGrp = "";
                    if (DialogNewJavaComponentAssistent.type == 0) {
                        // strGrp = "/CircuitElements/";
                        strGrp = File.separator + "CircuitElements" + File.separator;
                    } else {
                        // strGrp = "/FrontElements/";
                        strGrp = File.separator + "FrontElements" + File.separator;
                    }

                    openEditor(Tools.userElementPath + strGrp + DialogNewJavaComponentAssistent.compName);

                    // frmCode.execute(elementPath, strGrp+frm.compName, frm.compName);
                    // copyFiles(elementPath+"/compTemplate/src",srcDir,false);
                } catch (IOException ex) {
                    org.tinylog.Logger.error(ex);
                }

                elementPalette.reload();
            }
            frm.dispose();
            // frameCircuit.openJavaEditor(element);

        } else {

            String message = java.util.ResourceBundle.getBundle("VisualLogic/FrameCircuit")
                    .getString("TO_COMPILE_YOU_NEED_JDK");
            Tools.showMessage(this, message);
        }
    }

    public void editModule(String filePath) {
        DialogSaveAsModul frmSave = new DialogSaveAsModul(this, this, true);

        frmSave.executeEdit(filePath);
    }

    private void jmniPrintVMActionPerformed(java.awt.event.ActionEvent evt) {
        printVM();
    }

    /**
     * Prints the current VM.
     */
    public void printVM() {

        if (getActualBasis() != null) {
            PrinterJob printJob = PrinterJob.getPrinterJob();
            printJob.setPrintable(getVMObject());
            if (printJob.printDialog()) {
                try {
                    printJob.print();
                } catch (PrinterException pe) {
                    org.tinylog.Logger.error(pe, "Error printing");
                }
            }
        }
    }

    private void jComboBoxElementListMouseDragged(java.awt.event.MouseEvent evt) {

    }

    /**
     * generate a new subVM
     *
     * @param projectPath
     * @param pinsLeft count of input-pins
     * @param pinsRight count of output-pins
     * @param vmFilepath filepath for the new subVM
     */
    public void generateSubVM(String projectPath, int pinsLeft, int pinsRight, String vmFilepath) {
        Basis basis = createNewVM();

        String filename = vmFilepath;// projectPath + "/" + vmFilename + ".vlogic";
        if (basis.isWriteable(new File(filename))) {
            addBasisToVMPanel(basis);
            basis.projectPath = projectPath;

            VMObject vm = basis.getCircuitBasis();
            if (basis.projectPath.length() == 0) {
                basis.save();
            } else {
                basis.saveToFile(filename, false);
                basis.vmFilename = filename;
                basis.fileName = filename;

                reloadProjectPanel();
            }

            int xPositionInPins = 50;
            int yPos = 50;
            for (int i = 0; i < pinsLeft; i++) {
                Element inputPin = Tools.addInputPin(vm, null);
                inputPin.setLocation(xPositionInPins, yPos);
                yPos += 50;
            }

            int xPositionOutPins = 500;
            yPos = 50;
            for (int i = 0; i < pinsRight; i++) {
                Element outputPin = Tools.addOutputPin(vm, null);
                outputPin.setLocation(xPositionOutPins, yPos);
                yPos += 50;
            }
        }
    }

    private void jmnuExtrasActionPerformed(java.awt.event.ActionEvent evt) {
        // TODO add your handling code here:
    }

    private void jmniCreateSubVMActionPerformed(java.awt.event.ActionEvent evt) {
        createSubVM();
    }

    /**
     * Lets the user select the part of the current VM which becomes a sub VM.
     */
    public void createSubVM() {
        if (getActualBasis() != null) {
            VMObject vm = getActualBasis().getCircuitBasis();
            vm.status = new StatusGummiBandX(vm, this);

            // ruft dann binFertig() auf!!
        }
    }

    class BackupDrahtInput {

        int sourceElementID;
        int sourcePin;
        int pinIndex;
    }

    class BackupDrahtOutut {

        int destElementID;
        int destPin;
        int pinIndex;
    }

    public List<LineInfo> selectAllDrahtsWhereIntersectWithRectaqngle(List<Element> elements, int x1, int y1, int x2,
            int y2, int align) {
        List<LineInfo> result = new ArrayList<>();

        Element element;
        JPin pin;
        int i, j;

        for (i = 0; i < elements.size(); i++) {
            element = elements.get(i);

            for (j = 0; j < element.getPinCount(); j++) {
                pin = element.getPin(j);

                if (pin != null && pin.draht != null && pin.getPinAlign() == align) {
                    Line line = pin.draht.schneidetLinieDenDraht(x1, y1, x2, y2);
                    if (line != null) {
                        LineInfo info = new LineInfo();
                        info.line = line;
                        info.pin = pin;
                        result.add(info);
                    }
                }
            }
        }

        // Sortieren! f�r LEFT Lines!
        // also nach Y sortieren
        if (align == 1 || align == 3) {
            Collections.sort(result, new Comparator() {

                public int compare(Object o1, Object o2) {
                    LineInfo info1 = ((LineInfo) o1);
                    LineInfo info2 = ((LineInfo) o2);

                    Line line1 = info1.line;
                    Line line2 = info1.line;
                    if (line1.getStartPoint().y < line2.getStartPoint().y) {
                        return -1;
                    }
                    if (line1.getStartPoint().y > line2.getStartPoint().y) {
                        return 1;
                    }
                    if (line1.getStartPoint().y == line2.getStartPoint().y) {
                        return 0;
                    }

                    return 0;
                }
            });
        }

        if (align == 0 || align == 2) {
            Collections.sort(result, new Comparator() {

                public int compare(Object o1, Object o2) {
                    LineInfo info1 = ((LineInfo) o1);
                    LineInfo info2 = ((LineInfo) o2);

                    Line line1 = info1.line;
                    Line line2 = info1.line;

                    if (line1.getStartPoint().x < line2.getStartPoint().x) {
                        return -1;
                    }
                    if (line1.getStartPoint().x > line2.getStartPoint().x) {
                        return 1;
                    }
                    if (line1.getStartPoint().x == line2.getStartPoint().x) {
                        return 0;
                    }

                    return 0;
                }
            });
        }

        return result;
    }

    public void packBasis(Basis basis) {
        if (basis != null) {
            basis.getCircuitBasis().pack();
            basis.getFrontBasis().pack();
        }
    }

    public void processDraht(LineInfo info, VMObject vm) {
        Draht draht = info.line.getDraht();

        Element srcElement = vm.getElementWithID(draht.sourceElementID);
        Element dstElement = vm.getElementWithID(draht.destElementID);

        int srcPin = draht.sourcePin;
        int dstPin = draht.destPin;

        JPin srcPinX = srcElement.getPin(srcPin);
        JPin dstPinX = dstElement.getPin(dstPin);

        if (info.pin != null && info.pin.pinIO == JPin.PIN_INPUT) {
            org.tinylog.Logger.info("X INPUT");

            BackupDrahtInput tmp = new BackupDrahtInput();
            tmp.sourceElementID = draht.sourceElementID;
            tmp.sourcePin = draht.sourcePin;

            tmp.pinIndex = IPindex++;
            backupDrahtsInputs.add(tmp);

            srcElement.getPin(srcPin).draht = null;

            String[] args = new String[1];
            args[0] = "" + info.pin.dataType;

            Element inputPin = Tools.addInputPin(vm, args);
            inputPin.setLocation(10, yx1);

            inputPin.getPin(0).draht = draht;

            draht.sourceElementID = inputPin.getID();
            draht.sourcePin = 0;

            draht.setSelected(true);
            inputPin.setSelected(true);
            yx1 += 50;
        } else if (info.pin != null && info.pin.pinIO == JPin.PIN_OUTPUT) {
            org.tinylog.Logger.info("X OUTPUT");

            BackupDrahtOutut tmp = new BackupDrahtOutut();
            tmp.destElementID = draht.destElementID;
            tmp.destPin = draht.destPin;

            tmp.pinIndex = OPindex++;
            backupDrahtsOutputs.add(tmp);

            dstElement.getPin(dstPin).draht = null;

            String[] args = new String[1];
            args[0] = "" + info.pin.dataType;

            Element outputPin = Tools.addOutputPin(vm, args);

            outputPin.getPin(0).draht = draht;
            draht.destElementID = outputPin.getID();
            draht.destPin = 0;

            if (draht.getPolySize() < 4) {
                while (draht.getPolySize() > 0) {
                    draht.deletePoint(0);
                }

                int dx = (srcElement.getLocation().x + srcPinX.getLocation().x + dstElement.getLocation().x
                        + dstPinX.getLocation().x) / 2;
                for (int k = 0; k < 4; k++) {
                    draht.addPoint(dx, 100);
                }
            }

            draht.setSelected(true);
            outputPin.setSelected(true);

            outputPin.setLocation(500, yx2);
            yx2 += 50;
        }
    }

    int yx1 = 20;
    int yx2 = 20;
    int IPindex = 0;
    int OPindex = 0;
    ArrayList<BackupDrahtInput> backupDrahtsInputs;
    ArrayList<BackupDrahtOutut> backupDrahtsOutputs;

    public void createSubElementFromVM(VMObject vm, Rectangle rect, String vmFilename) {
        timer.stop();


        int x1 = rect.x;
        int y1 = rect.y;
        int x2 = rect.width;
        int y2 = rect.height;

        List<Element> elements = vm.getSelectedElements();

        Basis basis = createNewVM();

        addBasisToVMPanel(basis);

        Element element;
        JPin pin;
        int i, j;
        LineInfo info;
        Draht draht;

        yx1 = 20;
        yx2 = 20;
        IPindex = 0;
        OPindex = 0;

        backupDrahtsInputs = new ArrayList<BackupDrahtInput>();
        backupDrahtsOutputs = new ArrayList<BackupDrahtOutut>();

        for (i = 0; i < 4; i++) {
            List<LineInfo> lineInfos = selectAllDrahtsWhereIntersectWithRectaqngle(elements, x1, y1, x2, y2, i);

            for (j = 0; j < lineInfos.size(); j++) {
                info = lineInfos.get(j);

                processDraht(info, vm);
            }
        }

        vm.owner.cut();
        basis.paste();

        basis.projectPath = vm.owner.projectPath;

        if (basis.projectPath.length() == 0) {
            basis.save();
        } else {
            String fileName = "";
            // fileName = basis.projectPath + "/" + vmFilename + ".vlogic";
            fileName = basis.projectPath + File.separator + vmFilename + ".vlogic";
            basis.saveToFile(fileName, false);
            basis.vmFilename = fileName;
            basis.fileName = fileName;

            reloadProjectPanel();
        }

        Element subVM = null;

        String mainPath = basis.fileName;

        String frontClass = "VMPanel";

        if (basis.getFrontBasis().getSelectedElements().size() > 0) {
            frontClass = "VMPanel";
        } else {
            frontClass = "";
        }

        File f = new File(mainPath);

        // String path=fconf.getPath();
        String vmName = f.getName();

        String[] args = new String[3];
        args[0] = vmName; // vmName zb: "Untiled.vlogic""
        args[1] = vmName; // caption!
        args[2] = "";

        subVM = Tools.addSubVM(vm, frontClass, args);

        int dx = (x1 + x2) / 2;
        int dy = (y1 + y2) / 2;
        subVM.setLocation(dx, dy);

        // verbinde die subVM mit den Dr�hten!
        if (subVM != null) {
            // INPUTS
            int outpintCount = subVM.getRightPins();
            BackupDrahtInput tmp;
            for (i = 0; i < backupDrahtsInputs.size(); i++) {
                tmp = backupDrahtsInputs.get(i);

                Element srcElement = vm.getElementWithID(tmp.sourceElementID);
                int srcPin = tmp.sourcePin;

                draht = vm.addDrahtIntoCanvas(tmp.sourceElementID, tmp.sourcePin, subVM.getID(),
                        outpintCount + tmp.pinIndex);

                Point p = srcElement.getPin(srcPin).getLocation();
                Point px = subVM.getPin(outpintCount + tmp.pinIndex).getLocation();

                while (draht.getPolySize() > 0) {
                    draht.deletePoint(0);
                }

                draht.addPoint(srcElement.getLocation().x + p.x, srcElement.getLocation().y + p.y);

                dx = (srcElement.getLocation().x + subVM.getLocation().x) / 2;
                dy = 300;// wird eh automatisch gesetzt von reorderWireFrames();
                draht.addPoint(dx, 10);
                draht.addPoint(dx, 10);
                draht.addPoint(10, 10);

                srcElement.getPin(srcPin).draht = draht;
                subVM.getPin(outpintCount + tmp.pinIndex).draht = draht;

                vm.reorderWireFrames();
            }

            // OUTPUTS
            BackupDrahtOutut tmp2;
            for (i = 0; i < backupDrahtsOutputs.size(); i++) {
                tmp2 = backupDrahtsOutputs.get(i);

                Element dstElement = vm.getElementWithID(tmp2.destElementID);
                int dstPin = tmp2.destPin;

                draht = vm.addDrahtIntoCanvas(subVM.getID(), tmp2.pinIndex, tmp2.destElementID, tmp2.destPin);

                Point p = dstElement.getPin(dstPin).getLocation();
                // Point px=subVM.getPin(tmp.pinIndex).getLocation();

                dx = (dstElement.getLocation().x + subVM.getLocation().x) / 2;
                dy = 300;// wird eh automatisch gesetzt von reorderWireFrames();

                while (draht.getPolySize() > 0) {
                    draht.deletePoint(0);
                }

                draht.addPoint(dstElement.getLocation().x + p.x, dstElement.getLocation().y + p.y);
                draht.addPoint(dx, 10);
                draht.addPoint(dx, 10);
                draht.addPoint(10, 10);

                dstElement.getPin(dstPin).draht = draht;
                subVM.getPin(tmp2.pinIndex).draht = draht;
                vm.reorderWireFrames();
            }
        }

        packBasis(basis);

        timer.start();
    }

    public void binFertig(VMObject vm, Rectangle rect) {
        vm.setModusIdle();

        DialogVMName frm = new DialogVMName(this, true);

        frm.setVisible(true);

        if (DialogVMName.result && DialogVMName.newName.length() > 0) {
            String vmfilename = DialogVMName.newName;

            createSubElementFromVM(vm, rect, vmfilename);
        }
    }

    private void jmniShowErrorsAndWarningsActionPerformed(java.awt.event.ActionEvent evt) {
        showErrorLog();
    }

    /**
     * Shows the errors and warnings.
     */
    public void showErrorLog() {
        if (errorWarnings != null) {
            errorWarnings.setVisible(true);
        }
    }

    private void jButtonConsoleOut_SActionPerformed(java.awt.event.ActionEvent evt) {
        if (getActualBasis() != null) {
            getActualBasis().getConsoleWindow().setVisible(true);
        }
    }

    private void jButtonAbout_UActionPerformed(java.awt.event.ActionEvent evt) {
        showInfo(this);
    }

    public static void copyFile(String src, String dst) throws IOException {
        Tools.copyHighSpeed(new File(src), new File(dst));
    }

    public static void copyFiles(String strPath, String dstPath, boolean javaFilter) throws IOException {
        File src = new File(strPath);
        File dest = new File(dstPath);

        if (src.isDirectory()) {
            dest.mkdirs();
            String[] list = src.list();

            for (int i = 0; i < list.length; i++) {
                if (javaFilter) {
                    if (list[i].endsWith("java") == false && list[i].endsWith("bat") == false) {
                        String dest1 = dest.getAbsolutePath() + File.separator + list[i];
                        // String dest1 = dest.getAbsolutePath() + "\\" + list[i];
                        String src1 = src.getAbsolutePath() + File.separator + list[i];
                        // String src1 = src.getAbsolutePath() + "\\" + list[i];
                        copyFiles(src1, dest1, javaFilter);
                    }
                } else {
                    String dest1 = dest.getAbsolutePath() + File.separator + list[i];
                    // String dest1 = dest.getAbsolutePath() + "\\" + list[i];
                    String src1 = src.getAbsolutePath() + File.separator + list[i];
                    // String src1 = src.getAbsolutePath() + "\\" + list[i];
                    copyFiles(src1, dest1, javaFilter);
                }
            }
        } else {
            Tools.copyHighSpeed(src, dest);
        }
    }

    private boolean isVM(String path) {
        String p1 = new File(path).getAbsolutePath();
        String p2 = new File(elementPath + "/FrontElements/Version_2_0/VMElement").getAbsolutePath();
        String p3 = new File(elementPath + "/FrontElements/Version_2_0/VMElementUniversal").getAbsolutePath();

        return p1.equalsIgnoreCase(p2) || p1.equalsIgnoreCase(p3);
    }

    public void openEditor(String path) {
        if (isVM(elementPath + path)) {
            // lade VM
        } else {
            String javaeditor = settings.getJavaEditor();

            String str = Tools.mapFile(path);
            File file = new File(str);
            DFProperties definition_def = Tools.getProertiesFromDefinitionFile(file);

            if (javaeditor == null || javaeditor.equalsIgnoreCase("") || new File(javaeditor).exists() == false) {
                codeeditor.frmCodeEditor codeForm = new codeeditor.frmCodeEditor(this);
                codeForm.execute(elementPath, path, definition_def.captionInternationalized);
            } else {
                String srcPath = elementPath + path + File.separator + "src" + File.separator;
                // String srcPath = elementPath + path + "/src/";

                List<String> cmd = new ArrayList<>();
                cmd.add(javaeditor);
                if (definition_def.classcircuit.length() > 0) {
                    cmd.add(srcPath + definition_def.classcircuit + ".java");
                }

                if (definition_def.classfront.length() > 0) {
                    cmd.add(srcPath + definition_def.classfront + ".java");
                }

                try {
                    new ProcessBuilder(cmd).start();
                } catch (IOException ex) {
                    Tools.showMessage(java.util.ResourceBundle.getBundle("BasisStatus/StatusIdle")
                            .getString("Javaeditor_not_found!"));
                }
            }
        }
    }

    public void openElement(String path) {
        DFProperties definition_def = Tools.getProertiesFromDefinitionFile(new File(path));
        if (definition_def.vm.length() == 0) {
            // �ffne Code editor

            String f1 = new File(Tools.userElementPath).getAbsolutePath();
            String f2 = new File(path).getAbsolutePath();

            String str = f2.substring(f1.length());
            openEditor(Tools.userElementPath + str);
        } else {
            // addBasisToVMPanel(path + "/" + definition_def.vm, "", true);
            addBasisToVMPanel(path + File.separator + definition_def.vm, "", true);
        }
    }

    public void openJavaEditor(Element element) {
        // openEditor(Tools.userElementPath, strGrp+frm.compName);
        String strX = elementPath + element.mainPath;

        String str = Tools.mapFile(strX);

        openEditor(str);
    }

    private void jmniDeletePasswordProtectionActionPerformed(java.awt.event.ActionEvent evt) {
        unprotectVM();
    }

    /**
     * Removes the password protection of the current VM.
     */
    public void unprotectVM() {

        Basis basis = getActualBasis();
        if (basis != null) {
            if (basis.vmProtected) {
                return;
            }

            if (Tools.setQuestionDialog(this, java.util.ResourceBundle.getBundle("VisualLogic/Messages")
                    .getString("Delete password protection"))) {
                basis.vmPassword = "";
                basis.vmProtected = false;
                basis.setChanged(true);
                Tools.showMessage(this,
                        java.util.ResourceBundle.getBundle("VisualLogic/Messages").getString("Password removed"));
            }
        }
    }

    private void jmniPasswordProtectionActionPerformed(java.awt.event.ActionEvent evt) {
        protectVM();
    }

    /**
     * Asks for a password and protects the current VM with it.
     */
    public void protectVM() {
        Basis basis = getActualBasis();
        if (basis != null) {
            if (basis.vmProtected) {
                return;
            }

            DialogPassword frm = new DialogPassword(this, true);
            frm.setVisible(true);
            if (DialogPassword.password.length() > 0) {
                basis.setPassword(DialogPassword.password);
                basis.setChanged(true);
            }
        }
    }

    public String generateUntiledFileName(String path) {
        String fn;
        for (int i = 0; i < 99999; i++) {
            fn = path + "Untiled" + i + ".vlogic";

            if (!(new File(fn).exists())) {
                return fn;
            }
        }
        return null;
    }

    private void createNewSingleVM() {
        Basis basis = createNewVM();

        addBasisToVMPanel(basis);
    }

    public Basis createNewVM() {
        Basis basis = new Basis(this, elementPath);

        // basis.fileName="Untilted";
        String path = getUserDirectory() + File.separator;
        basis.fileName = generateUntiledFileName(path);
        if (basis.fileName != null) {

            basis.saveToFile(basis.fileName, false);

            // desktop.add(basis);
            basis.loading = true;

            basis.isFileLoaded = false;
            basis.loading = false;
            return basis;
        } else {
            return null;
        }
    }

    private void saveAs() {
        Basis basis = getActualBasis();
        if (basis != null) {
            basis.saveAs();
        }
    }

    public int getTabIndex(VMEditorPanel panel) {
        for (int i = 0; i < jPaneVMPanels.getComponentCount(); i++) {
            Component comp = jPaneVMPanels.getComponentAt(i);

            if (comp.equals(panel)) {
                return i;
            }
        }
        return -1;
    }

    public String globalPath = "";
    public String globalProjectPath = "";

    private void jmnuOpenSingleVMActionPerformed(java.awt.event.ActionEvent evt) {
        openSingleVM();
    }

    /**
     * Asks for a VM file and opens it.
     */
    public void openSingleVM() {

        JFileChooser chooser = new JFileChooser();
        chooser.setCurrentDirectory(new File(settings.getOldProjectPath()));
        chooser.setDialogTitle(java.util.ResourceBundle.getBundle("VisualLogic/FrameCircuit").getString("VM_Oeffnen"));

        chooser.addChoosableFileFilter(new javax.swing.filechooser.FileFilter() {

            public boolean accept(File f) {
                if (f.isDirectory()) {
                    return true;
                }
                return f.getName().toLowerCase().endsWith(".vlogic");
            }

            public String getDescription() {
                return "vlogic Dateien (vlogic)";
            }
        });

        // chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        // OnlyDirectoryFilter filter= new OnlyDirectoryFilter();
        // chooser.setFileFilter(filter);
        // FileView view = new JavaFileView();
        // chooser.setFileView(view);
        // chooser.setAccessory(new LabelAccessory(chooser));
        int value = chooser.showOpenDialog(this);
        if (value == JFileChooser.APPROVE_OPTION) {
            File file = chooser.getSelectedFile();
            settings.setCurrentDirectory(chooser.getCurrentDirectory().getPath());

            openVM(file.toPath(), null);
        }
    }

    private void jmiShowDigitalWindowActionPerformed(java.awt.event.ActionEvent evt) {
        jButtonDigitalWindow_QActionPerformed(evt);
    }

    private void jmiShowAnalogWindowActionPerformed(java.awt.event.ActionEvent evt) {
        jButtonAnalogWindow_PActionPerformed(evt);
    }

    private void jmniCloseAllVmsActionPerformed(java.awt.event.ActionEvent evt) {
        closeAllVms();
    }

    public boolean closeAllVms() {
        while (jPaneVMPanels.getTabCount() > 0) {
            Component comp = jPaneVMPanels.getComponentAt(0);

            if (comp instanceof VMEditorPanel) {
                VMEditorPanel panel = (VMEditorPanel) comp;

                if (closeVM(panel) == false) {
                    return false;
                }
            }
        }

        return true;
    }

    private void jmniCloseAllVMsActionPerformed(java.awt.event.ActionEvent evt) {
        closeAllVms();
    }

    private void jPaneVMPanelsStateChanged(javax.swing.event.ChangeEvent evt) {

        Basis basis = getActualBasis();
        if (basis == null) {
            propertyEditor.vmobject = null;
            propertyEditor.clear();
            activate_DocFrame(null);
            updatePalette();
            return;
        }
        vmEditorPanelTabChanged(getVMObject());
        /*
         * Basis basis = getActualBasis(); if (basis==null) return; if
         * (vmobject==basis.getCircuitBasis()) {
         * if (elementPalette.vmObject==basis.getFrontBasis()) {
         * oldPanelDirectory=elementPalette.aktuellesVerzeichniss; }
         * elementPalette.aktuellesVerzeichniss=oldCircuitDirectory;
         * elementPalette.vmObject=vmobject;
         * elementPalette.loadFolder(elementPalette.aktuellesVerzeichniss); } if
         * (vmobject==basis.getFrontBasis() ) { if
         * (elementPalette.vmObject==basis.getCircuitBasis()) {
         * oldCircuitDirectory=elementPalette.aktuellesVerzeichniss; }
         * elementPalette.aktuellesVerzeichniss=oldPanelDirectory;
         * elementPalette.vmObject=vmobject;
         * elementPalette.loadFolder(elementPalette.aktuellesVerzeichniss); }
         */

    }

    private void jButtonAnalogWindow_PActionPerformed(java.awt.event.ActionEvent evt) {

        if (getActualBasis() != null) {
            getActualBasis().getNumericGraphWindow().setVisible(true);
        }
    }

    private void jButtonDigitalWindow_QActionPerformed(java.awt.event.ActionEvent evt) {
        if (getActualBasis() != null) {
            getActualBasis().getBooleanGraphWindow().setVisible(true);
        }
    }

    private void jButtonTestPointWin_RActionPerformed(java.awt.event.ActionEvent evt) {

        if (getActualBasis() != null) {
            getActualBasis().getTestpointWindow().setVisible(true);
        }
    }

    private void jButtonNewProject_AActionPerformed(java.awt.event.ActionEvent evt) {
        jmiNewProjectActionPerformed(evt);
    }

    public void choiceLanguage(JFrame frame) {
        settings.setLanguage("en_US");
        Locale.setDefault(Locale.US);
    }

    private void jmniChooseLanguageActionPerformed(java.awt.event.ActionEvent evt) {

        String lan = settings.getLanguage();
        String old = lan;

        choiceLanguage(this);
        lan = settings.getLanguage();
        if (!old.equalsIgnoreCase(lan)) {
            Tools.showMessage(java.util.ResourceBundle.getBundle("VisualLogic/Messages")
                    .getString("Please restart the Application!"));
        }
    }

    private void jmiShowTestpointWindowActionPerformed(java.awt.event.ActionEvent evt) {
        jButtonTestPointWin_RActionPerformed(evt);
    }

    private void jSpinnerDebugDelayTimePropertyChange(java.beans.PropertyChangeEvent evt) {

    }

    private void jSpinnerDebugDelayTimeStateChanged(javax.swing.event.ChangeEvent evt) {
        int value = (((Integer) jSpinnerDebugDelayTime.getValue()).intValue());

        Basis basis = getActualBasis();
        if (basis != null) {
            basis.setDebugDelay(value);
        }
    }

    private void jmiCopyToClipActionPerformed(java.awt.event.ActionEvent evt) {
        // txtMessages.selectAll();
        // txtMessages.copy();
    }

    private void jmiVariableWatcherActionPerformed(java.awt.event.ActionEvent evt) {
        showVariableWatcher();
    }

    /**
     * Shows the values of the variables of the current VM.
     */
    public void showVariableWatcher() {
        Basis basis = getActualBasis();
        if (basis != null) {
            watcher = new DialogVariableWatcher(this, false);
            watcher.execute(basis.variablenListe);
            watcher.setVisible(true);
        }
    }

    public void reloadBasis() {
        Basis basis = getActualBasis();
        if (basis != null) {
            setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
            basis.getCircuitBasis().selectAny(true);

            basis.cut();
            basis.paste();

            basis.getCircuitBasis().selectAny(false);
            // basis.getCircuitBasis().updateUI();
            // basis.getFrontBasis().updateUI();
            setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
        }
    }

    private void jButtonRefreshVM_FActionPerformed(java.awt.event.ActionEvent evt) {

        timer.stop();
        propertyEditor.locked = true;
        reloadBasis();
        timer.start();
        propertyEditor.locked = false;

        /*
         * SwingWorker worker = new SwingWorker<Object, Object>() { //DialogWait frm;
         * public Object
         * doInBackground() { Tools.dialogWait=new DialogWait();
         * Tools.dialogWait.setVisible(true);
         * Tools.dialogWait.setLocation(Tools.dialogWait.getLocation().x,
         * Tools.dialogWait.getLocation().y-150); timer.stop();
         * propertyEditor.locked=true; reloadBasis();
         * return null; } protected void done() { timer.start();
         * propertyEditor.locked=false;
         * Tools.dialogWait.dispose(); } }; worker.execute();
         */

    }

    private void jmiForumActionPerformed(java.awt.event.ActionEvent evt) {

        Tools.openUrl(this, ProjectLinks.FORUM);
    }

    private void jmiTutorialsActionPerformed(java.awt.event.ActionEvent evt) {

        Tools.openUrl(this, ProjectLinks.TUTORIALS);
    }

    private void jmniDefineVariablesActionPerformed(java.awt.event.ActionEvent evt) {
        jButtonVariables_HActionPerformed(evt);
    }

    private void jButtonVariables_HActionPerformed(java.awt.event.ActionEvent evt) {
        defineVariables();
    }

    /**
     * Edits the variables of the current VM.
     */
    public void defineVariables() {

        Basis basis = getActualBasis();
        if (basis != null) {
            if (basis.vmProtected) {
                return;
            }
            DialogVariables dialogVariables = new DialogVariables(this, true, basis);
            dialogVariables.setVisible(true);
            basis.generateAllVariabled();
        }
    }

    public void generateExecutableVM(String projectPath, String destPath, String vmName) {
        Basis basis = new Basis(this, elementPath);
        basis.projectPath = projectPath;

        String filename = projectPath + File.separator + vmName;

        basis.loadFromFile(filename, false);

        String ext = Tools.getExtension(new File(vmName));
        String onlyName = vmName.substring(0, vmName.length() - ext.length() - 1);

        String destFilename = destPath + File.separator + onlyName + ".vlogic";

        basis.saveAsExecutable(destFilename);
    }

    public void createDistribution(String projectPath, String destPath, String mainVM) {
        try {
            java.nio.file.Path home = StandalonePackager.detectMyLibreLabHome(elementPath);
            StandalonePackager.PackageResult result = StandalonePackager.build(
                    Path.of(projectPath), Path.of(destPath), mainVM, home, true);
            String modeNote = result.bundledRuntime()
                    ? "Self-contained runtime bundled (zero-install portable app)."
                    : "Launch scripts created (run with MyLibreLab installation or set MYLIBRELAB_HOME).";
            JOptionPane.showMessageDialog(rootPane,
                    "Standalone Distribution Created Successfully\n"
                            + "Files packaged: " + result.copiedFiles() + "\n"
                            + "Launchers: " + result.windowsLauncher().getFileName() + ", "
                            + result.unixLauncher().getFileName() + "\n" + modeNote);
        } catch (IOException ex) {
            org.tinylog.Logger.error(ex, "Failed to build standalone distribution");
            JOptionPane.showMessageDialog(rootPane,
                    "Distribution Could not be Created: " + ex.getMessage());
        }
    }

    private void jmiSaveAsJPGActionPerformed(java.awt.event.ActionEvent evt) {

        Basis basis = getActualBasis();

        if (basis != null) {
            basis.ownerVMPanel.saveJpg();
        }
    }

    private void jButtonOptions_GActionPerformed(java.awt.event.ActionEvent evt) {
        jmniOptionsActionPerformed(evt);
    }

    private void jmiHomepageActionPerformed(java.awt.event.ActionEvent evt) {

        // Tools.openUrl(this, "http://myopenlab.de");
        Tools.openUrl(this, ProjectLinks.HOMEPAGE);
    }

    private void jComboBoxElementListItemStateChanged(java.awt.event.ItemEvent evt) {

    }

    private void jComboBoxElementListPropertyChange(java.beans.PropertyChangeEvent evt) {

    }

    private void jComboBoxElementListActionPerformed(java.awt.event.ActionEvent evt) {

        Basis basis = getActualBasis();

        if (basis != null) {
            if (basis.vmProtected) {
                return;
            }

            if (comboIsEditing == false && evt.getSource() instanceof JComboBox) {
                JComboBox cb = (JComboBox) evt.getSource();
                int index = cb.getSelectedIndex();
                if (index >= 0 && index <= getVMObject().getElementCount()) {
                    Element el = getVMObject().getElement(index);
                    getVMObject().disableAllElements();

                    if (el != null) {
                        el.setSelected(true);
                        el.processPropertyEditor();
                    }
                }
            }
        }
    }

    private void jmiLegendActionPerformed(java.awt.event.ActionEvent evt) {
        jButtonWireLegends_IActionPerformed(evt);
    }

    private void refreshAllBasis() {
        for (int i = 0; i < jPaneVMPanels.getTabCount(); i++) {
            Component comp = jPaneVMPanels.getComponentAt(i);

            if (comp instanceof VMEditorPanel) {
                VMEditorPanel panel = (VMEditorPanel) comp;

                panel.basis.getCircuitBasis().setRasterOn(settings.isCircuitRasterOn());
                panel.basis.getCircuitBasis().setAlignToGrid(settings.isCircuittAlignToGrid());
                panel.basis.getCircuitBasis().setRaster(settings.getCircuitRasterX(), settings.getCircuitRasterY());

                panel.basis.getFrontBasis().setRasterOn(settings.isFrontRasterOn());
                panel.basis.getFrontBasis().setAlignToGrid(settings.isFrontAlignToGrid());
                panel.basis.getFrontBasis().setRaster(settings.getFrontRasterX(), settings.getFrontRasterY());
                panel.updateUI();
            }
        }
    }

    private void jmniOptionsActionPerformed(java.awt.event.ActionEvent evt) {
        DialogOptions frm = new DialogOptions(settings, this, true);

        frm.execute(settings);
        if (DialogOptions.result) {
            refreshAllBasis();
        }
    }

    public void showInfo(JFrame frame) {
        FrameInfo info = new FrameInfo(frame, true, elementPath);

        Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
        int mitteX = (int) screenSize.getWidth() / 2;
        int mitteY = (int) screenSize.getHeight() / 2;

        info.setLocation(mitteX - info.getWidth() / 2, mitteY - info.getHeight() / 2);
        info.setVisible(true);
    }

    public void showElementWindow() {

    }

    private void formComponentShown(java.awt.event.ComponentEvent evt) {
        // TODO add your handling code here:
    }

    private void jmiClearWindowActionPerformed(java.awt.event.ActionEvent evt) {

    }

    private void jButtonRedo_EActionPerformed(java.awt.event.ActionEvent evt) {
        if (getActualBasis() != null) {
            getActualBasis().redo();
        }
    }

    private void jButtonUndo_DActionPerformed(java.awt.event.ActionEvent evt) {

        if (getActualBasis() != null) {
            getActualBasis().undo();
        }
    }

    private void formWindowStateChanged(java.awt.event.WindowEvent evt) {

        if (getExtendedState() == MAXIMIZED_BOTH) {
            org.tinylog.Logger.info("MAX");
        }

        if (getExtendedState() == NORMAL) {
            org.tinylog.Logger.info("NORMAL");

            java.awt.Dimension screenSize = java.awt.Toolkit.getDefaultToolkit().getScreenSize();
            // setLocation((screenSize.width-getWidth())/2,
            // (screenSize.height-getHeight())/2);

            Dimension size = getSize();

            int x1 = (int) size.getWidth();
            int x2 = screenSize.width;

            if (Math.abs(x1 - x2) < 20) {
                setLocation(50, 50);
                setSize(screenSize.width - 100, screenSize.height - 100);
            }
        }
        // if (getState()==MA)
        {
            // setSize(500,500);
            // System.out.println("");
        }
    }

    private void jmiRedoActionPerformed(java.awt.event.ActionEvent evt) {
        if (getActualBasis() != null) {
            getActualBasis().redo();
        }
    }

    private void jButtonWireLegends_IActionPerformed(java.awt.event.ActionEvent evt) {
        showDatatypeLegend();
    }

    /**
     * Shows the colors of the data types.
     */
    public void showDatatypeLegend() {
        DataTypeLegend.show(this);
    }

    private void formComponentMoved(java.awt.event.ComponentEvent evt) {
        // basis.circuitPanelLeft=getLocation().x;
        // basis.circuitPanelTop=getLocation().y;
    }

    private void jButtonSave_CActionPerformed(java.awt.event.ActionEvent evt) {
        jmiSaveActionPerformed(evt);
    }

    private void jButtonOpenProject_BActionPerformed(java.awt.event.ActionEvent evt) {

        jmiOpenProjectActionPerformed(evt);
    }

    private void jButtonDebug_KActionPerformed(java.awt.event.ActionEvent evt) {

        Basis basis = getActualBasis();
        if (basis != null && !isSpsProject(basis)) {
            basis.start(true);
        }
    }

    private void formWindowActivated(java.awt.event.WindowEvent evt) {

    }

    private void jmiEigenschatenActionPerformed(java.awt.event.ActionEvent evt) {
        showVMProperties();
    }

    /**
     * Edits the properties of the current VM.
     */
    public void showVMProperties() {

        Basis basis = getActualBasis();
        if (basis != null) {
            if (basis.vmProtected) {
                return;
            }

            VMProperties.intVMWidth = basis.getCircuitBasis().getWidth();
            VMProperties.intVMHeight = basis.getCircuitBasis().getHeight();
            VMProperties.intElementWidth = basis.elementWidth;
            VMProperties.intElementHeight = basis.elementHeight;
            VMProperties.strName = basis.caption;
            VMProperties.strAutorName = basis.autorName;
            VMProperties.strAutorEmail = basis.autorMail;
            VMProperties.strAutorWWW = basis.autorWWW;
            String str = java.util.ResourceBundle.getBundle("VisualLogic/FrameCircuit").getString("VM_Properties");
            if (VMProperties.showDialog(this, str)) {
                basis.getCircuitBasis().setSize(VMProperties.intVMWidth, VMProperties.intVMHeight);
                basis.elementWidth = VMProperties.intElementWidth;
                basis.elementHeight = VMProperties.intElementHeight;
                basis.caption = VMProperties.strName;

                basis.autorName = VMProperties.strAutorName;
                basis.autorMail = VMProperties.strAutorEmail;
                basis.autorWWW = VMProperties.strAutorWWW;
                basis.setChanged(true);
            }
        }
    }

    private void jmnuVMActionPerformed(java.awt.event.ActionEvent evt) {
        // TODO add your handling code here:
    }

    private void formComponentResized(java.awt.event.ComponentEvent evt) {

        if (timer != null) {
            timer.stop();
        }
        // jSplitPane4.setDividerLocation(getWidth()-settings.rightSplitterPos);
        if (timer != null) {
            timer.start();
        }
    }

    private void jmiCloseWindowActionPerformed(java.awt.event.ActionEvent evt) {

        closeApplication();
    }

    private void jmiStepActionPerformed(java.awt.event.ActionEvent evt) {
        Basis basis = getActualBasis();
        if (basis != null) {
            basis.step();
        }
    }

    private void jmiResumeActionPerformed(java.awt.event.ActionEvent evt) {
        Basis basis = getActualBasis();
        if (basis != null) {
            basis.resume();
        }
    }

    private void jmiPauseActionPerformed(java.awt.event.ActionEvent evt) {

        Basis basis = getActualBasis();
        if (basis != null) {
            basis.pause();
        }
    }

    private void jmiStopActionPerformed(java.awt.event.ActionEvent evt) {
        Basis basis = getActualBasis();
        if (basis != null) {
            basis.stop();
        }
    }

    private void jmiStartActionPerformed(java.awt.event.ActionEvent evt) {
        startVM();
    }

    private void jmiSelectAnyActionPerformed(java.awt.event.ActionEvent evt) {

        if (getVMObject() != null) {
            getVMObject().selectAny(true);
        }
    }

    private void jmiPasteActionPerformed(java.awt.event.ActionEvent evt) {
        if (getVMObject() != null) {
            getVMObject().owner.paste();
        }
    }

    private void jmiCopyActionPerformed(java.awt.event.ActionEvent evt) {
        if (getVMObject() != null) {
            getVMObject().owner.copy();
        }
    }

    private void jmiCutActionPerformed(java.awt.event.ActionEvent evt) {
        if (getVMObject() != null) {
            getVMObject().owner.cut();
        }
    }

    private void jmiUndoActionPerformed(java.awt.event.ActionEvent evt) {
        Basis basis = getActualBasis();
        if (basis != null) {
            basis.undo();
        }
    }

    private void jmiSaveAsModulActionPerformed(java.awt.event.ActionEvent evt) {

        Basis basis = getActualBasis();
        if (basis != null) {
            if (basis.vmProtected) {
                return;
            }

            DialogSaveAsModul frmDialogSave = new DialogSaveAsModul(this, this, true);
            frmDialogSave.executeNew();
            reloadElementPalettes();
        }

        // elementPalette.loadFolder(elementPalette.aktuellesVerzeichniss);
    }

    private void jmnuDateiActionPerformed(java.awt.event.ActionEvent evt) {
        // TODO add your handling code here:
    }

    private void jmiSaveActionPerformed(java.awt.event.ActionEvent evt) {
        // if (isEnabled)
        {
            Basis basis = getActualBasis();
            if (basis != null) {
                basis.save();
            }
        }
    }

    private void jmiInfoActionPerformed(java.awt.event.ActionEvent evt) {
        showInfo(this);
    }

    public void executeMainVM(String projectPath, String mainVM) {
        // globalPath = projectPath + "/" + mainVM;
        globalPath = projectPath + File.separator + mainVM;
        globalProjectPath = projectPath;
        SwingWorker worker = new SwingWorker<Object, Object>() {

            DialogWait frm;

            public Object doInBackground() {
                Tools.dialogWait = new DialogWait();
                Tools.dialogWait.setVisible(true);
                // Tools.dialogWait.setLocation(Tools.dialogWait.getLocation().x,
                // Tools.dialogWait.getLocation().y -
                // 150);

                frontMode = true;
                Basis basis = addBasisToVMPanel(globalPath, globalProjectPath, false);
                if (basis == null) {
                    frontMode = false;
                    FrameMain.this.setVisible(true);
                    return null;
                }

                // basis.startInFrontMode=true;
                // basis.panelMode=true;
                basis.getFrontBasis().sortSubPanels();

                basis.getCircuitBasis().adjustAllElemnts();
                basis.getFrontBasis().adjustAllElemnts();

                basis.getCircuitBasis().checkPins();

                basis.getCircuitBasis().ProcessPinDataType();

                basis.start(false);
                return null;
            }

            protected void done() {
                Tools.dialogWait.dispose();
            }
        };

        worker.execute();

        /*
         * Basis basis = new Basis(this, elementPath); basis.panelMode=true;
         * addBasisToVMPanel(filename);
         * /*basis.loadFromFile(filename,false); basis.vmFilename=filename;
         * basis.fileName=filename;
         * addBasisToVMPanel(basis); basis.frameCircuit=this;
         */
        // basis.startInFrontMode=true;
        // basis.loading=false;
    }

    public void openProject(File project) {
        Path directory = project.toPath();
        if (Project.isExecutable(project)) {
            openProjects.open(directory);
            try {
                String mainVM = Project.load(directory).getMainVm().map(VirtualMachine::getName).orElse("");
                executeMainVM(project.getPath(), mainVM);
            } catch (IOException ex) {
                org.tinylog.Logger.error(ex);
                Tools.showMessage(this, ex.toString());
            }
        } else if (Project.isProject(project)) {
            openProjects.open(directory);
            openMainVM(directory);
        } else {
            Tools.showMessage(this, "\"" + project.getName() + "\""
                    + java.util.ResourceBundle.getBundle("VisualLogic/Messages").getString("is not a project"));
        }
    }

    class LabelAccessory extends JLabel implements PropertyChangeListener {

        private final ImageIcon iconOK = new javax.swing.ImageIcon(getClass().getResource("/Bilder/isProject.png"));
        private final ImageIcon iconX = new javax.swing.ImageIcon(getClass().getResource("/Bilder/notAProject.png"));

        public LabelAccessory(JFileChooser chooser) {
            chooser.addPropertyChangeListener(this);
            setPreferredSize(new Dimension(100, 100));

            setBorder(javax.swing.BorderFactory.createTitledBorder(""));
        }

        public void propertyChange(PropertyChangeEvent changeEvent) {
            String changeName = changeEvent.getPropertyName();
            if (changeName.equals(JFileChooser.SELECTED_FILE_CHANGED_PROPERTY)) {
                File file = (File) changeEvent.getNewValue();
                if (file != null) {
                    if (Project.isProject(file)) {
                        setIcon(iconOK);
                    } else {
                        setIcon(iconX);
                    }
                    // else setText("Not a Project!");

                }
            }
        }
    }

    private void jmiOpenProjectActionPerformed(java.awt.event.ActionEvent evt) {
        chooseProject();
    }

    /**
     * Asks for a project and opens it.
     */
    public void chooseProject() {

        JFileChooser chooser = new JFileChooser();
        chooser.setCurrentDirectory(new File(settings.getOldProjectPath()));
        chooser.setDialogTitle(java.util.ResourceBundle.getBundle("VisualLogic/Messages").getString("Open Project"));
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        OnlyDirectoryFilter filter = new OnlyDirectoryFilter();
        chooser.setFileFilter(filter);

        FileView view = new JavaFileView();

        chooser.setFileView(view);

        // chooser.setAccessory(new LabelAccessory(chooser));
        int value = chooser.showOpenDialog(this);
        if (value == JFileChooser.APPROVE_OPTION) {
            File file = chooser.getSelectedFile();
            settings.setOldProjectPath(chooser.getCurrentDirectory().getPath());
            openProject(file);
        }

        /*
         * if (isEnabled) { basis.stop(); basis.getFrameMain().openFile(); }
         */
    }

    private void createNewProject(String projectName, boolean createMainVM, String mainVMFilename,
            ProjectType projectType) {
        new SwingWorker<Path, Object>() {

            @Override
            protected Path doInBackground() throws IOException {
                Project project = Project.create(Path.of(projectName));

                if (createMainVM) {
                    String mainVM = mainVMFilename + ".vlogic";
                    Basis basis = new Basis(FrameMain.this, elementPath);
                    basis.saveToFile(projectName + File.separator + mainVM, false);
                    project = project.withMainVm(mainVM);
                }

                project.withType(projectType).save();
                return project.getDirectory();
            }

            @Override
            protected void done() {
                try {
                    Path directory = get();
                    openProjects.open(directory);
                    openMainVM(directory);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                } catch (java.util.concurrent.ExecutionException ex) {
                    org.tinylog.Logger.error(ex);
                    Tools.showMessage(FrameMain.this, java.util.ResourceBundle.getBundle("VisualLogic/Messages")
                            .getString("Could not create") + " " + projectName);
                }
            }
        }.execute();
    }

    private void jmiNewProjectActionPerformed(java.awt.event.ActionEvent evt) {
        createProject();
    }

    /**
     * Asks for the properties of a new project and creates it.
     */
    public void createProject() {

        DialogNewProject frm = new DialogNewProject(this, true);
        frm.setVisible(true);
        if (DialogNewProject.result) {
            String projectName = DialogNewProject.projectName;

            File f = new File(projectName);
            if (!f.exists()) {

                projectName = projectName.replace("\\", File.separator);
                projectName = projectName.replace("/", File.separator);

                createNewProject(projectName, DialogNewProject.createMainVM, DialogNewProject.mainVMFilename,
                        DialogNewProject.projectType);
            } else {
                Tools.showMessage(
                        java.util.ResourceBundle.getBundle("VisualLogic/Messages").getString("Directory already exist")
                                + " : " + f.getAbsolutePath());
            }
        }
        // basis.stop();
        // basis.getFrameMain().createNewVM();
    }

    private void formWindowClosing(java.awt.event.WindowEvent evt) {
        // if (isEnabled)
        {
            SwingUtilities.invokeLater(this::closeApplication);
        }
    }

    private void formWindowLostFocus(java.awt.event.WindowEvent evt) {

    }

    private void formWindowGainedFocus(java.awt.event.WindowEvent evt) {

    }

    private void formFocusGained(java.awt.event.FocusEvent evt) {

    }

    private void jButtonStep_OActionPerformed(java.awt.event.ActionEvent evt) {

        Basis basis = getActualBasis();
        if (basis != null) {
            basis.step();
        }
    }

    private void jButtonResume_NActionPerformed(java.awt.event.ActionEvent evt) {
        Basis basis = getActualBasis();
        if (basis != null) {
            basis.resume();
        }
    }

    private void jButtonPause_MActionPerformed(java.awt.event.ActionEvent evt) {
        Basis basis = getActualBasis();
        if (basis != null) {
            basis.pause();
        }
    }

    private void jButtonStop_LActionPerformed(java.awt.event.ActionEvent evt) {
        Basis basis = getActualBasis();
        if (basis != null) {
            basis.stop();
        }
    }

    // MyOpenLabIF
    public void ownerMessage(String message) {
        // Tools.showMessage(this, message);
        org.tinylog.Logger.info("Message=" + message);
    }

    private void runPLCSimulator(String code) {
        /*
         * URL url = null; try { url = new URL("file:" + System.getProperty("user.home")
         * +
         * System.getProperty("file.separator") + "MyOpenLabMCU");
         *
         * } catch (MalformedURLException ex) { ex.printStackTrace(); } if (url != null)
         */

        {
            // SimulatorSocket.Server server = new SimulatorSocket.Server(this);
            // server.start();

            // ASM Datei ins MyOpenLab User Dir speichern
            String fileNameDest_ASM = getUserDirectory() + File.separator + "mcu_code.asm";
            Tools.saveText(new File(fileNameDest_ASM), code);

            // String fileName = elementPath+"..\simulator";
            String jarFileDir = System.getProperty("user.dir") + File.separator + "simulator";

            String jarFile = new File(jarFileDir + File.separator + "Simulator.jar").getAbsolutePath();

            // String jarFile="E:\\ASM_Simulation\\Simulator\\dist\\Simulator.jar";
            if (new File(jarFile).exists()) {
                String javaBin = ProcessHandle.current().info().command()
                        .orElse(System.getProperty("java.home") + File.separator + "bin" + File.separator + "java");
                ProcessBuilder builder = new ProcessBuilder(javaBin, "-jar", jarFile, fileNameDest_ASM);

                builder.directory(new File(jarFileDir));
                try {
                    Process simulatorProcess = builder.start();
                } catch (IOException ex) {
                    org.tinylog.Logger.error(ex);
                }
            } else {
                Tools.showMessage(this,
                        "Application \"Simulator\" not found.\nPlease start the Application \"Simulator\" for registering.");
                new FrameCode(this, code);
            }
        }
        /*
         * else { new FrameCode(this, code); }
         */

    }

    private void execSPSProject() {
        /*
         * if (unusedPinsExist()) { Tools.showMessage(this,
         * "There are unused Pins or Element!"); } else
         */
        {

            // String code = generateMCUCode();
            // String code = generateMCUFlowChartCode();
            // String code = generateMCUVMCode();
            String code = generateMCUFlowChartCode();
            // new FrameCode(this, code);

            if (code.length() > 0) {
                code = entferneReduntanteJMPs(code);
                runPLCSimulator(code);
            }

            // runPLCSimulator(code);
        }
    }

    private void jButtonStart_JActionPerformed(java.awt.event.ActionEvent evt) {
        startVM();
    }

    /**
     * Starts the current VM.
     */
    public void startVM() {
        // startBasis();
        Basis basis = getActualBasis();
        if (basis != null) {

            if (isSpsProject(basis)) {
                execSPSProject();
            } else {
                basis.start(false);
            }
        }
    }

    private void jmiMantisActionPerformed(java.awt.event.ActionEvent evt) {
        // Tools.openUrl(this, "http://mantis.myopenlab.de");
        Tools.openUrl(this, ProjectLinks.REPORT_BUG);
    }

    public void reinitPackage() {
        reloadElementPalettes();
        initDocs();
    }

    private void jmniUpdaterActionPerformed(java.awt.event.ActionEvent evt) {

        showRepository();
    }

    private void jButtonRepository_TActionPerformed(java.awt.event.ActionEvent evt) {
        showRepository();
    }

    private void jPaneVMPanelsMousePressed(java.awt.event.MouseEvent evt) {

    }

    public void showRepository() {
        String tmp = new File(elementPath).getAbsolutePath();

        String distributiondir = tmp.substring(0, tmp.length() - "Elements".length());

        // Tools.showMessage(this, distributiondir);
        de.myopenlab.update.frmUpdate.myopenlabpath = distributiondir;

        de.myopenlab.update.frmUpdate frm2 = new frmUpdate();
        frm2.owner = this;

        frm2.setVisible(true);
    }

    int beginIndex = 0;
    int index = 0;

    private String removeJMPs(String code) {
        String ch = "";
        while (true) {
            ch = code.substring(index, index + 1);
            if (index >= code.length()) {
                return code;
            }
            if (ch.trim().length() == 0) {
                // ende des Labe erkannt
                String label = code.substring(beginIndex, index);
                org.tinylog.Logger.info("" + label);

                // ist untendrunter das Label vorhanden?
                int lastIndex = index;
                while (true) {
                    // gehe bis keine Leerzeilen/Zeichen vorhanden
                    ch = code.substring(index, index + 1);
                    index++;
                    if (index >= code.length()) {
                        return code;
                    }
                    if (ch.trim().length() > 0) {
                        index--;
                        int start2 = index;
                        while (true) {
                            // und hole das erste Wort+':'
                            ch = code.substring(index, index + 1);
                            index++;
                            if (index >= code.length()) {
                                return code;
                            }
                            if (ch.trim().length() == 0) {
                                // ende des Labe erkannt
                                // String gg=code.substring(beginIndex, index);
                                String gg = code.substring(start2, index - 2);
                                if (gg.equalsIgnoreCase(label)) {
                                    String newCode = code.substring(0, beginIndex - 5);
                                    newCode += code.substring(lastIndex);
                                    code = newCode;
                                }
                                return code;
                                // System.out.println(""+gg);
                            }
                        }
                    }
                }
            }

            index++;
        }
    }

    private String entferneReduntanteJMPs(String code) {
        index = 0;
        while (true) {
            index = code.indexOf("JMP", index);
            if (index == -1) {
                break;
            }

            index += 4;
            org.tinylog.Logger.info("" + code.length());
            if (index >= code.length()) {
                break;
            }
            // extract the Label
            String ch = "";
            beginIndex = index;

            code = removeJMPs(code);
        }
        return code;
    }

    public Image createImageOfElement(Element element) {

        File file = new File(element.elementPath + element.mainPath);
        DFProperties definition_def = Tools.getProertiesFromDefinitionFile(file);

        ImageIcon icon = new ImageIcon(
                element.elementPath + element.mainPath + File.separator + definition_def.iconFilename);
        return icon.getImage();
    }

    private void loadDoc(Element element, String filename, JEditorPane pane) {
        URL url = null;
        // String nope = element.elementPath + "/nope.html";
        String nope = element.elementPath + File.separator + "nope.html";
        if (!new File(filename).exists()) {
            filename = nope;
        }

        try {
            url = new URL("file:" + filename);
        } catch (IOException ex) {
            org.tinylog.Logger.error(ex);

        }

        try {
            pane.setContentType("text/html");
            pane.setPage(url);
        } catch (IOException e) {
            org.tinylog.Logger.error(e);
        }
    }

    public void activate_DocFrame(Element element) {

        panelDoc.openElementDocFile(this, element);

    }

    // Variables declaration - do not modify
    private javax.swing.JButton jButtonAbout_U;
    private javax.swing.JButton jButtonAnalogWindow_P;
    private javax.swing.JButton jButtonConsoleOut_S;
    private javax.swing.JButton jButtonDebug_K;
    private javax.swing.JButton jButtonDigitalWindow_Q;
    private javax.swing.JButton jButtonNewProject_A;
    private javax.swing.JButton jButtonOpenProject_B;
    private javax.swing.JButton jButtonOptions_G;
    private javax.swing.JButton jButtonPause_M;
    private javax.swing.JButton jButtonRedo_E;
    private javax.swing.JButton jButtonRefreshVM_F;
    private javax.swing.JButton jButtonRepository_T;
    private javax.swing.JButton jButtonResume_N;
    private javax.swing.JButton jButtonSave_C;
    private javax.swing.JButton jButtonStart_J;
    private javax.swing.JButton jButtonStep_O;
    private javax.swing.JButton jButtonStop_L;
    private javax.swing.JButton jButtonTestPointWin_R;
    private javax.swing.JButton jButtonUndo_D;
    private javax.swing.JButton jButtonVariables_H;
    private javax.swing.JButton jButtonWireLegends_I;
    private javax.swing.JComboBox jComboBoxElementList;
    private javax.swing.JLabel jLabelDebugDelay;
    private javax.swing.JMenuBar jMenuBar_MainMenuBar;
    public javax.swing.JTabbedPane jPaneVMPanels;
    private javax.swing.JPanel jPanelElementList;
    private javax.swing.JPanel jPanelPropertyEditor;
    private javax.swing.JPopupMenu jPopupMenu1;
    public javax.swing.JPopupMenu jPopupMenu2;
    private javax.swing.JSeparator jSeparator1;
    private javax.swing.JSeparator jSeparator2;
    private javax.swing.JSpinner jSpinnerDebugDelayTime;
    private javax.swing.JMenuItem jmiClearWindow;
    private javax.swing.JMenuItem jmiCloseWindow;
    private javax.swing.JMenuItem jmiCopy;
    private javax.swing.JMenuItem jmiCopyToClip;
    private javax.swing.JMenuItem jmiCut;
    private javax.swing.JMenuItem jmiEigenschaten;
    private javax.swing.JMenuItem jmiForum;
    private javax.swing.JMenuItem jmiHomepage;
    private javax.swing.JMenuItem jmiInfo;
    private javax.swing.JMenuItem jmiLegend;
    private javax.swing.JMenuItem jmiMantis;
    private javax.swing.JMenuItem jmiNewProject;
    private javax.swing.JMenuItem jmiOpenProject;
    private javax.swing.JMenuItem jmiPaste;
    private javax.swing.JMenuItem jmiPause;
    private javax.swing.JMenuItem jmiRedo;
    private javax.swing.JMenuItem jmiResume;
    private javax.swing.JMenuItem jmiSave;
    private javax.swing.JMenuItem jmiSaveAsJPG;
    private javax.swing.JMenuItem jmiSaveAsModul;
    private javax.swing.JMenuItem jmiSelectAny;
    private javax.swing.JMenuItem jmiShowAnalogWindow;
    private javax.swing.JMenuItem jmiShowDigitalWindow;
    private javax.swing.JMenuItem jmiShowTestpointWindow;
    private javax.swing.JMenuItem jmiStart;
    private javax.swing.JMenuItem jmiStep;
    private javax.swing.JMenuItem jmiStop;
    private javax.swing.JMenuItem jmiTutorials;
    private javax.swing.JMenuItem jmiUndo;
    private javax.swing.JMenuItem jmiVariableWatcher;
    private javax.swing.JMenuItem jmniChooseLanguage;
    private javax.swing.JMenuItem jmniCloseAllVMs;
    private javax.swing.JMenuItem jmniCloseAllVms;
    private javax.swing.JMenuItem jmniCreateNewJavaComponent;
    private javax.swing.JMenuItem jmniCreateSubVM;
    private javax.swing.JMenuItem jmniDefineVariables;
    private javax.swing.JMenuItem jmniDeletePasswordProtection;
    private javax.swing.JMenuItem jmniOptions;
    private javax.swing.JMenuItem jmniPasswordProtection;
    private javax.swing.JMenuItem jmniPrintVM;
    private javax.swing.JMenuItem jmniSaveAsSingleVM;
    private javax.swing.JMenuItem jmniShowErrorsAndWarnings;
    private javax.swing.JMenuItem jmniUpdater;
    private javax.swing.JMenu jmnuDatei;
    private javax.swing.JMenu jmnuDocs;
    private javax.swing.JMenu jmnuEdit;
    private javax.swing.JMenu jmnuExtras;
    private javax.swing.JMenu jmnuHelp;
    private javax.swing.JMenuItem jmnuOpenSingleVM;
    private javax.swing.JMenu jmnuVM;
    private javax.swing.JMenu jmnuWindow;
    // End of variables declaration
}


/**
 * This class describes a theme using "primary" colors. You can change the
 * colors to anything else
 * you want.
 * <p>
 * 1.9 07/26/04
 */

class TestTheme extends DefaultMetalTheme {

    public String getName() {
        return "Toms";
    }

    private final OceanTheme oc = new OceanTheme();

    private final ColorUIResource primary1 = new ColorUIResource(0, 0, 0); // Borde de Marcos
    private final ColorUIResource primary2 = new ColorUIResource(51, 98, 140); // Resasltado de Texto Menu
    private final ColorUIResource primary3 = new ColorUIResource(115, 164, 209); // Color Fondo Textos

    private final ColorUIResource SECONDARY1 = new ColorUIResource(115, 164, 209); // Resaltado al seleccionar
    // private final ColorUIResource SECONDARY1 = new ColorUIResource(214,217,223);
    // // Resaltado al
    // seleccionar
    private final ColorUIResource SECONDARY2 = new ColorUIResource(164, 171, 184); // Bordes Sombra
    private final ColorUIResource SECONDARY3 = new ColorUIResource(214, 217, 223); // Color Fondo
    private final ColorUIResource CONTROL_TEXT_COLOR = new ColorUIResource(242, 242, 189);
    private final ColorUIResource INACTIVE_CONTROL_TEXT_COLOR = new ColorUIResource(242, 242, 189);
    private final ColorUIResource MENU_DISABLED_FOREGROUND = new ColorUIResource(242, 242, 189);
    private final ColorUIResource OCEAN_BLACK = new ColorUIResource(242, 242, 189);
    private final ColorUIResource OCEAN_DROP = new ColorUIResource(242, 242, 189);

    protected ColorUIResource getPrimary1() {
        return primary1;
    }

    protected ColorUIResource getPrimary2() {
        return primary2;
    }

    protected ColorUIResource getPrimary3() {
        return primary3;
    }

    protected ColorUIResource getSecondary1() {
        return SECONDARY1;
    }

    protected ColorUIResource getSecondary2() {
        return SECONDARY2;
    }

    protected ColorUIResource getSecondary3() {
        return SECONDARY3;
    }

    protected String getDefaultFontName() {
        return "Dialog";
    }

    protected int getDefaultFontSize() {
        return 13;
    }
}
