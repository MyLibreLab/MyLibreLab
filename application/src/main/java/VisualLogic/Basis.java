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

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;
import java.util.Stack;

import javax.script.Bindings;
import javax.script.ScriptContext;
import javax.script.ScriptEngine;
import javax.script.ScriptEngineManager;
import javax.script.ScriptException;
import javax.script.SimpleBindings;
import javax.swing.AbstractButton;
import javax.swing.ButtonGroup;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import org.tinylog.Logger;

import com.github.mylibrelab.debug.DebugSession;
import com.github.mylibrelab.runtime.ExecutionProfiler;
import com.github.mylibrelab.ui.UIUtil;
import com.github.mylibrelab.undo.EditCommand;
import com.github.mylibrelab.undo.UndoHistory;

import MyParser.OpenVariable;
import MyParser.Parser;
import Peditor.PropertyEditor;
import SimpleFileSystem.FileSystemInput;
import SimpleFileSystem.FileSystemOutput;
import VisualLogic.variables.VS1DDouble;
import VisualLogic.variables.VSBoolean;
import VisualLogic.variables.VSColor;
import VisualLogic.variables.VSComboBox;
import VisualLogic.variables.VSDouble;
import VisualLogic.variables.VSFlowInfo;
import VisualLogic.variables.VSImage;
import VisualLogic.variables.VSInteger;
import VisualLogic.variables.VSObject;
import VisualLogic.variables.VSString;

class VariableNotifyRecord {

    public ExternalIF element;
    public String varName;

    public VariableNotifyRecord(ExternalIF element, String varName) {
        this.element = element;
        this.varName = varName;
    }
}


/**
 * @author Homer
 */
public class Basis implements ElementIF, VSBasisIF {

    public VSColor backDisabledColor = new VSColor(Color.yellow);
    public DataHistory dataHistory = new DataHistory();
    public String elementPaletteCircuitElementsOldPath = "";
    public String elementPaletteFrontElementsOldPath = "";
    // Created as soon as they are needed, see createMonitors().
    private volatile FrmTestpoints dialogTestpoint;
    private volatile FrameBooleanGraph frameBooleanGraph;
    private volatile FrameDoubleGraph frameDoubleGraph;
    private volatile FrameConsoleOutput console;
    public String vmPassword = "";
    private JPanel oldPanelFront = null;
    public VMEditorPanel ownerVMPanel = null;
    private final VMObject circuitBasis;
    private final VMObject frontBasis;
    public FrameRunning frm;
    private String XfileName = "";
    public FrameMain frameCircuit;
    public String projectPath = "";
    public boolean startInFrontMode = false;
    public boolean started = false;
    public boolean debugMode = false;
    private final DebugSession debugSession = new DebugSession();
    private final ExecutionProfiler executionProfiler = new ExecutionProfiler();
    public boolean unDecorated = false;
    public boolean showFrontPanelWhenStart = true;
    // private Hashtable variablen = new Hashtable();
    private final List<VariableNotifyRecord> variableNotifyList = new ArrayList<>();
    public List<OpenVariable> variablenListe = new ArrayList<>();
    public boolean showToolBar = false;
    public Parser parser = new Parser(this);
    public BufferedImage selectionImage = null;
    public boolean vmProtected = false;
    public JLabel panelLabel = null;
    private int dedugDelay = 10; // Speed from 0 to 100 : 0 = fast ; 100 =slow
    public int delay = 0; // Speed from 0 to 100 : 0 = fast ; 100 =slow

    public boolean AlwaysOnTop = false;
    public VSComboBox WindowsPosition = new VSComboBox();
    public int CustomXwindowPos = 0;
    public int CustomYwindowPos = 0;

    public Stack stack = new Stack();

    ScriptEngineManager engineManager;
    ScriptEngine engine;

    Bindings bindings;

    public int getDebugDelay() {
        return dedugDelay;
    }

    public void setDebugDelay(int value) {
        dedugDelay = value;
    }

    @Override
    public boolean varNameExist(String varname) {

        varname = varname.trim();
        for (OpenVariable openVariable : variablenListe) {
            if (varname.equals(openVariable.name)) {
                return true;
            }
        }
        return false;
    }

    public void vsClearVars() {
        // NOP
    }

    private final List<String> liste = new ArrayList<>();

    private boolean istEintragsBereitsVorhanden(String eintrag) {
        for (String val : liste) {
            if (val.equalsIgnoreCase(eintrag)) {
                return true;
            }
        }
        return false;
    }

    private boolean existierenDoppelteNodeTitles() {
        liste.clear();

        Element[] tpNodes = getCircuitBasis().getAllTestpointElements();

        String strName = "";
        for (Element tpNode : tpNodes) {
            strName = tpNode.jGetCaption();
            if (!istEintragsBereitsVorhanden(strName)) {
                liste.add(strName);
            } else {
                return true;
            }
        }
        return false;
    }

    @Override
    public void vsAddTestpointValue(ExternalIF element, VSObject in) {
        // System.out.println("element="+element.jGetCaption()+" "+in.toString());

        if (frameCircuit != null && !isLoading()) {

            if (existierenDoppelteNodeTitles()) {
                Tools.jException(this, "There are Testpoint Nodes with same name!");
            }

            /*
             * DataEntry entry;
             *
             * String name=element.jGetCaption(); if (dataHistory.entryExist(name)) { entry=
             * dataHistory.getEntry(name); }else { entry=dataHistory.addEntry(name); }
             *
             * entry.values.add(in);
             */
            // dataHistory.list.addLast(new DataEntry(element.jGetCaption(),in));
            if (console != null) {
                dialogTestpoint.addValue(element.jGetCaption(), in.toString());

                if (in instanceof VSBoolean) {
                    VSBoolean val = (VSBoolean) in;

                    frameBooleanGraph.addValue(element.jGetCaption(), val.getValue());
                } else if (in instanceof VSDouble) {
                    VSDouble val = (VSDouble) in;

                    frameDoubleGraph.addValue(element.jGetCaption(), val.getValue());
                }
            }
        }
    }

    @Override
    public String[] vsGetVMInfo() {
        String[] result = new String[3];
        result[0] = autorName;
        result[1] = autorMail;
        result[2] = autorWWW;

        return result;
    }

    public ButtonGroup[] buttonGroups = new ButtonGroup[20];

    public void initButtonGroups() {
        for (int i = 0; i < buttonGroups.length; i++) {
            buttonGroups[i] = new ButtonGroup();
        }
    }

    public void addJButtonToButtonGroup(AbstractButton button, int group) {
        buttonGroups[group].add(button);
    }

    public ExternalIF[] vsGetListOfPanelElements() {
        int count = getFrontBasis().getElementCount();
        ExternalIF[] result = new ExternalIF[count];

        for (int i = 0; i < count; i++) {
            result[i] = getFrontBasis().getElement(i);
        }

        return result;
    }

    public int vsGetVariableDT(String varname) {
        OpenVariable o = getVariable(varname);
        if (o != null) {
            return o.datatype;
        } else {
            return -1;
        }
    }

    private static final String ALPHA = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";

    private boolean isIn(String ch, String set) {
        String cha;
        for (int i = 0; i < set.length(); i++) {
            cha = set.substring(i, i + 1);

            if (cha.equals(ch)) {
                return true;
            }
        }
        return false;
    }

    /*
     * private boolean isVariable(String val) { String ch; for(int i=0;i<val.length();i++) {
     * ch=val.substring(i,i+1); if (isIn(ch,ALPHA)==false) return false; } return true; }
     */

    // TODO NumberUtils
    private boolean isNum(String val) {
        try {
            double x = Double.parseDouble(val);
            return true;
        } catch (NumberFormatException ex) {
            return false;
        }
    }

    public boolean isString(String val) {
        val = val.trim();

        int i = 0;
        String ch = val.substring(i, i + 1);
        if (ch.equalsIgnoreCase("\"")) {
            i = val.length() - 1;
            ch = val.substring(i, i + 1);
            return ch.equalsIgnoreCase("\"");
        } else {
            return false;
        }
    }

    public boolean isBoolean(String val) {
        val = val.trim();

        return val.equalsIgnoreCase("TRUE") || val.equalsIgnoreCase("FALSE");
    }

    public String[] vsGetVariablesNames() {
        String[] result = new String[variablenListe.size()];
        OpenVariable node;
        for (int i = 0; i < variablenListe.size(); i++) {
            node = variablenListe.get(i);

            result[i] = node.name;
        }

        return result;
    }

    public Object[] vsGetVariablesValues() {
        Object[] result = new Object[variablenListe.size()];
        OpenVariable node;
        for (int i = 0; i < variablenListe.size(); i++) {
            node = variablenListe.get(i);

            result[i] = node.value;
        }

        return result;
    }

    // Kopiert den Inhalt eines bekannten VSObjects
    // in einer Variable
    // liefert True wenn alles ok
    // und False wenn die Typen nicht kompatibel
    // oder Variable nicht gefunden.
    @Override
    public boolean vsCopyVSObjectToVariable(Object vsobject, String varname) {
        boolean result = false;

        OpenVariable node = getVariable(varname.trim());
        if (node != null) {
            if (vsobject instanceof VSDouble && node.value instanceof Double) {
                VSDouble v = (VSDouble) vsobject;
                node.value = Double.valueOf(v.getValue());
                result = true;
            } else if (vsobject instanceof VSString && node.value instanceof String) {
                VSString v = (VSString) vsobject;
                node.value = v.getValue();
                result = true;
            } else if (vsobject instanceof VSBoolean && node.value instanceof Boolean) {
                VSBoolean v = (VSBoolean) vsobject;
                node.value = Boolean.valueOf(v.getValue());
                result = true;
            } else if (vsobject instanceof VSInteger && node.value instanceof Integer) {
                VSInteger v = (VSInteger) vsobject;
                node.value = Integer.valueOf(v.getValue());
                result = true;
            }
        }

        bindVars();

        notifyAllElements(varname);
        return result;
    }

    // Kopiert den Inhalt eines einer Variable
    // in ein bekannten VSObjects
    // liefert True wenn alles ok
    // und False wenn die Typen nicht kompatibel
    // oder Variable nicht gefunden.
    public boolean vsCopyVariableToVSObject(String varname, Object vsobject) {
        OpenVariable node = getVariable(varname);

        boolean res = false;

        if (node != null) {

            if (vsobject instanceof VSInteger && node.value instanceof Integer) {
                Integer v1 = (Integer) node.value;
                VSInteger v2 = (VSInteger) vsobject;
                v2.setValue(v1);
                res = true;
            }
            if (vsobject instanceof VSDouble && node.value instanceof Double) {
                Double v1 = (Double) node.value;
                VSDouble v2 = (VSDouble) vsobject;
                v2.setValue(v1);
                res = true;
            }
            if (vsobject instanceof VSString && node.value instanceof String) {
                String v1 = (String) node.value;
                VSString v2 = (VSString) vsobject;
                v2.setValue(v1);
                res = true;
            }
            if (vsobject instanceof VSBoolean && node.value instanceof Boolean) {
                Boolean v1 = (Boolean) node.value;
                VSBoolean v2 = (VSBoolean) vsobject;
                v2.setValue(v1);
                res = true;
            }
            if (vsobject instanceof VS1DDouble && node.value instanceof VS1DDouble) {
                VS1DDouble v1 = (VS1DDouble) node.value;
                VS1DDouble v2 = (VS1DDouble) vsobject;
                v2.setValue(v1.getValue());
                res = true;
            }
        }

        return res;
    }

    // Liefert den DT in form einer neuen Objectvariable wie Double, Boolean, String
    // inklusive den Vert aus strValue
    // Liefert null wenn ein Fehler im Ausdruck vorhanden ist.
    @Override
    public Object vsGetTypeOF(String strValue) {
        if (isString(strValue)) {
            strValue = strValue.substring(1, strValue.length() - 1);
            return strValue;
        } else if (isBoolean(strValue)) {
            return Boolean.valueOf(strValue);
        } else if (isNum(strValue)) {
            return Double.valueOf(strValue);
        } else {
            OpenVariable o = getVariable(strValue);
            if (o != null) {
                return o.value;
            } else {
                return null;
            }
        }
    }

    // vergleicht zewi werte anhand des operators miteinander.
    @Override
    public boolean vsCompareValues(Object a, Object b, String operator) {
        if (a instanceof Double && b instanceof Double) {
            double ax = ((Double) a);
            double bx = ((Double) b);
            if (operator.equalsIgnoreCase("<")) {
                return ax < bx;
            }
            if (operator.equalsIgnoreCase(">")) {
                return ax > bx;
            }
            if (operator.equalsIgnoreCase("<=")) {
                return ax <= bx;
            }
            if (operator.equalsIgnoreCase(">=")) {
                return ax >= bx;
            }
            if (operator.equalsIgnoreCase("=")) {
                return ax == bx;
            }
            if (operator.equalsIgnoreCase("<>")) {
                return ax != bx;
            }
        } else if (a instanceof String && b instanceof String) {
            String ax = (String) a;
            String bx = (String) b;
            if (operator.equalsIgnoreCase("=")) {
                return ax.equals(bx);
            }
            if (operator.equalsIgnoreCase("<>")) {
                return !ax.equals(bx);
            }
        } else if (a instanceof Boolean && b instanceof Boolean) {
            boolean ax = ((Boolean) a);
            boolean bx = ((Boolean) b);
            if (operator.equalsIgnoreCase("=")) {
                return ax == bx;
            }
            if (operator.equalsIgnoreCase("<>")) {
                return ax != bx;
            }
        }

        return false;
    }

    public boolean vsCompareExpression(VSFlowInfo flowInfo, String expr) {
        /*
         * String[] str =mySplitt(expr.trim());
         *
         * //System.out.println("expr="+expr);
         *
         * if (str.length==3) { str[0]=str[0].trim(); str[1]=str[1].trim(); str[2]=str[2].trim();
         *
         * Object a=vsEvaluate(flowInfo,str[0]); Object b=vsEvaluate(flowInfo,str[2]);
         *
         * if (a!=null && b!=null) { return vsCompareValues(a, b, str[1]); } }
         *
         * return false;
         */

        try {
            // System.out.println("compareExpression(" + expr + ");");

            bindVars();
            if (engine == null) {
                return false;
            }

            Object o1 = engine.eval(expr, bindings);

            return (boolean) o1;
        } catch (ScriptException ex) {
            Logger.error(ex);
        }

        return false;
    }

    public String[] mySplitt(String str) {
        String[] result = new String[3];

        result[0] = "";
        result[1] = "";
        result[2] = "";

        int c = 0;
        String ch;
        boolean oki = false;

        for (int i = 0; i < str.length(); i++) {
            ch = str.substring(i, i + 1);

            if (ch.equalsIgnoreCase("<") || ch.equalsIgnoreCase(">") || ch.equalsIgnoreCase("=")) {
                result[1] += ch;
                oki = true;
            } else {
                if (!oki) {
                    c = 0;
                }
                if (oki) {
                    c = 2;
                }
                result[c] += ch;
            }
        }

        return result;
    }

    public OpenVariable getVariable(String varname) {
        varname = varname.trim();
        for (OpenVariable openVariable : variablenListe) {
            if (varname.equals(openVariable.name.trim())) {
                return openVariable;
            }
        }
        return null;
    }

    public OpenVariable getVariable(VSFlowInfo info, String varname) {
        varname = varname.trim();
        OpenVariable node;

        for (int i = 0; i < info.variablenListe.size(); i++) {
            node = info.variablenListe.get(i);

            if (varname.equals(node.name.trim())) {
                return node;
            }
        }

        for (OpenVariable openVariable : variablenListe) {
            node = openVariable;

            if (varname.equals(node.name.trim())) {
                return node;
            }
        }
        return null;
    }

    @Override
    public void vsSetVar(String varname, Object value) {
        OpenVariable o = getVariable(varname);
        if (o != null) {
            if (o.value instanceof Boolean && value instanceof Boolean) {
                o.value = value;
            } else if (o.value instanceof Double && value instanceof Double) {
                o.value = value;
            } else if (o.value instanceof String && value instanceof String) {
                o.value = value;
            } else {
                org.tinylog.Logger.info("Error setting Variable");
            }
        } else {
            Tools.showMessage("Variable \"" + varname + "\" not definied! \nPlease define the variable");
        }

        notifyAllElements(varname);
    }

    public void notifyAllElements(String varname) {
        for (VariableNotifyRecord variableNotifyRecord : variableNotifyList) {
            if (variableNotifyRecord.varName.equalsIgnoreCase(varname)) {
                variableNotifyRecord.element.jProcess();
            }
        }
    }

    public void generateAllVariabled() {
        OpenVariable node;
        for (OpenVariable openVariable : variablenListe) {
            node = openVariable;

            node.createVariableByDt();
        }
    }

    @Override
    public void vsNotifyMeWhenVariableChanged(ExternalIF element, String varName) {
        variableNotifyList.add(new VariableNotifyRecord(element, varName));
    }

    @Override
    public Stack getStack() {
        return stack;
    }

    @Override
    public Object vsGetVar(VSFlowInfo flowInfo, String varName) {
        Object o = flowInfo.getVariable(varName);

        if (o != null) {
            return o;
        }

        o = vsGetVar(varName);
        return o;
    }

    @Override
    public Object vsGetVar(String varname) {
        OpenVariable o = getVariable(varname);

        if (o == null) {
            Tools.showMessage("Variable \"" + varname + "\" not definied! \nPlease define the variable");
        }

        return o.value;
    }

    public FrameMain getFrameCircuit() {
        return frameCircuit;
    }

    public String caption = "";
    public VSImage vsIcon = new VSImage();
    public int fileCount = 0;

    public static final int MODE_NORMAL = 0;
    public static final int MODE_SUBVM = 1;
    public int modus = MODE_NORMAL;

    public PropertyEditor propertyEditor = null;
    public boolean isFileLoaded = false;
    private final UndoHistory undoHistory = new UndoHistory(this::loadUndoSnapshot);
    private String elementPath = "";

    public String getElementPath() {
        return elementPath;
    }

    public String fileName = "";
    public String letztesVerzeichniss = ".";
    public int id = -1;
    public String circuitPanelTitel = "";
    public int circuitPanelLeft = 0;
    public int circuitPanelTop = 0;
    public int circuitPanelWidth = 640;
    public int circuitPanelHeight = 480;
    public int circuitBasisWindowWidth = 900;
    public String frontPanelTitel = "";
    public int frontPanelWidth = 300;
    public int frontPanelHeight = 200;
    private boolean changed = false;
    private boolean oldRasterOn;
    // Die basisVersion �ndert sich nur bei �nderung der Basis Properties!
    public String basisVersion = "0";

    public ExternalIF ownerElement;
    public Basis ownerBasis = null;

    public String vmFilename = "";

    public boolean canSaveForUndo = true;

    public boolean loading = false;

    public boolean isLoading() {
        return loading;
    }

    public boolean isChanged() {
        return changed;
    }

    public void setChanged(boolean value) {
        changed = value;
    }

    // Begin Falls als Element gesichert
    public int elementWidth = 50;
    public int elementHeight = 50;
    public String elementName = "";
    // Ende

    // Info ueber den Author
    public String basisTitel = "";
    public String basisGrupe = "";
    public String autorName = "";
    public String autorMail = "";
    public String autorWWW = "";
    // Ende Info ueber den Author

    private boolean asSubVMEditor = false;

    public boolean isAsSubVMEditor() {
        return asSubVMEditor;
    }

    public void setAsSubVMEditor(boolean asSubVMEditor) {
        this.asSubVMEditor = asSubVMEditor;
    }

    private boolean editable = true;

    public void setEditable(boolean value) {
        this.editable = value;
    }

    public boolean isEditable() {
        return editable;
    }

    public FrameMain getFrameMain() {
        return frameCircuit;
    }

    public VMObject getCircuitBasis() {
        return circuitBasis;
    }

    public VMObject getFrontBasis() {
        return frontBasis;
    }

    public boolean panelMode = false;

    public boolean getPanelMode() {
        return panelMode;
    }

    public void showCircuitWindow(boolean panelMode) {
        /*
         * this.panelMode=panelMode; if (frameCircuit==null) {
         *
         * JFrame.setDefaultLookAndFeelDecorated(false); frameCircuit=new FrameCircuit(frameMain);
         *
         *
         * frameCircuit.setTitle(Version.strApplicationTitle+" ["+new File(fileName).getName()+"]");
         * frameCircuit.setSize(circuitPanelWidth,circuitPanelHeight);
         *
         * circuitBasis.setSize(2000,2000); circuitBasis.setPreferredSize(new Dimension(2000,2000));
         * circuitBasis.setBackground(Color.white);
         *
         * frontBasis.setPreferredSize(new Dimension(500,500));
         *
         * int pos; pos=getFrameMain().settings.elementSplitterPosition;
         * frameCircuit.jSplitPane3.setDividerLocation(pos);
         *
         * pos=getFrameMain().settings.elementSplitterHozPosition;
         * frameCircuit.jSplitPane1.setDividerLocation(pos);
         *
         *
         * getCircuitBasis().setAlignToGrid(true); getCircuitBasis().setRasterOn(false);
         * getCircuitBasis().setRaster(5,5); //getCircuitBasis().setRaster
         *
         * getFrontBasis().setAlignToGrid(getFrameMain().settings.alignToGrid);
         * getFrontBasis().setRasterOn(getFrameMain().settings.rasterOn);
         * getFrontBasis().setRaster(getFrameMain().settings.rasterX,getFrameMain().settings.rasterY) ;
         *
         * frameCircuit.setLocation(getFrameMain().settings.circuitWindowLocation);
         * frameCircuit.setSize(getFrameMain().settings.circuitWindowDimension);
         * frameCircuit.setExtendedState(getFrameMain().settings.status);
         *
         * propertyEditor=frameCircuit.propertyEditor;
         *
         *
         *
         * getCircuitBasis().setOpaque(true); getFrontBasis().setOpaque(true);
         *
         * if (getPanelMode()==false) getFrameCircuit().setVisible(true); if (getPanelMode()==false)
         * getFrameCircuit().toFront();
         *
         * } else { if (panelMode==false) frameCircuit.setVisible(true); }
         * //frameCircuit.jTabbedPane1.setSelectedIndex(0); getFrontBasis().processPropertyEditor();
         * getCircuitBasis().processPropertyEditor();
         */
    }

    public void propertyChanged(Object o) {

    }

    public void showFrontWindow() {
        ownerVMPanel.jTabbedPane1.setSelectedIndex(1);
    }

    public Basis(FrameMain frameCircuit, String elementPath) {
        this.frameCircuit = frameCircuit;
        this.elementPath = elementPath;

        circuitBasis = new VMObject(this, elementPath);
        circuitBasis.setRasterOn(false);
        circuitBasis.setSize(4000, 2000);
        circuitBasis.setPreferredSize(new Dimension(4000, 2000));
        circuitBasis.setBackground(Color.white);

        frontBasis = new VMObject(this, elementPath);
        // frontBasis.setRasterOn(true);

        frontBasis.setPreferredSize(new Dimension(500, 500));

        WindowsPosition.addItem("CENTER");
        WindowsPosition.addItem("TOP_LEFT");
        WindowsPosition.addItem("TOP_RIGHT");
        WindowsPosition.addItem("BOTTOM_LEFT");
        WindowsPosition.addItem("BOTTOM_RIGHT");
        WindowsPosition.addItem("CUSTOM");
        WindowsPosition.addItem("MAXIMIZED");

        getCircuitBasis().setAlignToGrid(frameCircuit.settings.isCircuittAlignToGrid());
        getCircuitBasis().setRasterOn(frameCircuit.settings.isCircuitRasterOn());
        getCircuitBasis().setRaster(frameCircuit.settings.getCircuitRasterX(),
                frameCircuit.settings.getCircuitRasterY());
        getFrontBasis().setBackground(Color.WHITE);

        getFrontBasis().setAlignToGrid(frameCircuit.settings.isFrontAlignToGrid());
        getFrontBasis().setRasterOn(frameCircuit.settings.isFrontRasterOn());
        getFrontBasis().setRaster(frameCircuit.settings.getFrontRasterX(), frameCircuit.settings.getFrontRasterY());

        getFrontBasis().setBackground(Color.LIGHT_GRAY);

        initButtonGroups();

        Image img = new javax.swing.ImageIcon(getClass().getResource("/CustomColorPicker/Bild1.gif")).getImage();
        // img=Transparency.makeColorTransparent(img, Color.white);

        selectionImage = new BufferedImage(img.getWidth(null), img.getHeight(null), BufferedImage.TYPE_INT_RGB);
        Graphics2D g2 = selectionImage.createGraphics();
        g2.drawImage(img, null, null);

        // myPanel.image=bImage;
    }

    public void deleteAnythingSelected() {
        getCircuitBasis().deleteAllSelected();
        getFrontBasis().deleteAllSelected();
        frameCircuit.listeAllElements();
    }

    /**
     * Creates the windows which show the values of a running VM. VMs within others never need them.
     */
    void createMonitors() {
        if (console == null) {
            UIUtil.runAndWait(() -> {
                if (console == null) {
                    dialogTestpoint = new FrmTestpoints(this);
                    frameBooleanGraph = new FrameBooleanGraph(this);
                    frameDoubleGraph = new FrameDoubleGraph(this);
                    console = new FrameConsoleOutput(this);
                }
            });
        }
    }

    public FrmTestpoints getTestpointWindow() {
        createMonitors();
        return dialogTestpoint;
    }

    public FrameBooleanGraph getBooleanGraphWindow() {
        createMonitors();
        return frameBooleanGraph;
    }

    public FrameDoubleGraph getNumericGraphWindow() {
        createMonitors();
        return frameDoubleGraph;
    }

    public FrameConsoleOutput getConsoleWindow() {
        createMonitors();
        return console;
    }

    /** Records the values of the test points after a step of the VM. */
    void processMonitors() {
        if (console != null) {
            dialogTestpoint.process();
            frameBooleanGraph.process();
            frameDoubleGraph.process();
        }
    }

    public void println(String message) {
        if (frameCircuit == null) {
            return;
        }

        createMonitors();
        console.addMessageToConsole(message);
    }

    public void cut() {
        copy();
        deleteAnythingSelected();
    }

    public void copy() {

        String filename = getFrameMain().getUserDirectory() + "/Ablage.tmp";
        saveFile(filename, true);

    }

    public void paste() {
        String filename = getFrameMain().getUserDirectory() + "/Ablage.tmp";

        if (new File(filename).exists()) {
            loadFile(filename, true);
            getCircuitBasis().ProcessPinDataType();
            setChanged(true);
        }
    }

    public void verknuepfeElemente(boolean fromAblage) {

        if (fromAblage) {
            // 1. suche alle Elemente die mit loadedFromAblageFlag markiert worden sind
            // 2. suche alle circuitElemente und ermittle den passenden panelElement der
            // die panelElementID enthaelt

            for (int i = 0; i < circuitBasis.getElementCount(); i++) {
                Element circuitElement = circuitBasis.getElement(i);

                if (circuitElement.loadedFromAblageFlag) {
                    circuitElement.loadedFromAblageFlag = false;
                    for (int j = 0; j < frontBasis.getElementCount(); j++) {
                        Element frontElement = frontBasis.getElement(j);

                        if (frontElement.loadedFromAblageFlag) {
                            if (circuitElement.panelElementID == frontElement.oldID) {
                                frontElement.loadedFromAblageFlag = false;
                                circuitElement.panelElementID = frontElement.getID();
                                frontElement.circuitElementID = circuitElement.getID();
                                break;
                            }
                        }
                    }
                }
            }
        }

        for (int i = 0; i < frontBasis.getElementCount(); i++) {
            Element element = frontBasis.getElement(i);
            if (element.circuitElementID != -1) {
                element.circuitElement = (Element) circuitBasis.getObjectWithID(element.circuitElementID);
            }
        }

        for (int i = 0; i < circuitBasis.getElementCount(); i++) {
            Element element = circuitBasis.getElement(i);
            if (element.panelElementID != -1) {
                element.panelElement = (Element) frontBasis.getObjectWithID(element.panelElementID);
            }
        }
    }

    public boolean isWriteable(File f) {
        if (f.exists()) {
            return Tools.setQuestionDialog(frameCircuit,
                    java.util.ResourceBundle.getBundle("VisualLogic/Basic").getString("overrideFile"));
        }
        return true;
    }

    public void saveAs() {
        if (vmProtected) {
            return;
        }

        JFileChooser chooser = new JFileChooser();
        chooser.setCurrentDirectory(new java.io.File(letztesVerzeichniss));
        chooser.setSelectedFile(new File(fileName));

        chooser.setDialogTitle(java.util.ResourceBundle.getBundle("VisualLogic/Basic").getString("Speichern_als..."));
        chooser.setDialogType(JFileChooser.SAVE_DIALOG);

        vlogicFilter filter = new vlogicFilter();

        chooser.setFileFilter(filter);

        int value = chooser.showSaveDialog(new JFrame());

        if (value == JFileChooser.APPROVE_OPTION) {
            File file = chooser.getSelectedFile();

            String fileName = file.getPath();

            String s = file.getName();
            int i = s.lastIndexOf('.');

            if (i > 0) {
            } else {
                fileName += ".vlogic";
            }

            if (isWriteable(new File(fileName))) {
                saveToFile(fileName, false);
                setChanged(false);
            }
        }
    }

    public void save() {
        if (vmProtected) {
            return;
        }
        if (isFileLoaded) {
            saveToFile(fileName, false);
        } else {
            saveAs();
        }

        setChanged(false);
    }

    public void deleteHistoryFiles() {
        undoHistory.clear();
    }

    public UndoHistory getUndoHistory() {
        return undoHistory;
    }

    public DebugSession getDebugSession() {
        if (ownerBasis != null) {
            return ownerBasis.getDebugSession();
        }
        return debugSession;
    }

    public ExecutionProfiler getExecutionProfiler() {
        if (ownerBasis != null) {
            return ownerBasis.getExecutionProfiler();
        }
        return executionProfiler;
    }

    public void close() {
        if (modus != MODE_SUBVM) {
            getCircuitBasis().selectAny(true);

            getCircuitBasis().deleteAllSelected();

            getFrontBasis().selectAny(true);
            getFrontBasis().deleteAllSelected();
        }
    }

    public void closeCircuitWindow() {
        /*
         * if (onClose() && frameCircuit!=null) { frameCircuit.timer.stop(); int pos=0;
         *
         * if (modus==MODE_NORMAL) { this.clear(); }
         *
         * if (frameCircuit.dialogTestpoint!=null) frameCircuit.dialogTestpoint.dispose(); if
         * (frameCircuit.frameBooleanGraph!=null) frameCircuit.frameBooleanGraph.dispose(); if
         * (frameCircuit.frameDoubleGraph!=null) frameCircuit.frameDoubleGraph.dispose();
         *
         * // getFrameMain().settings.panelDirectory=frameCircuit.oldPanelDirectory; //
         * getFrameMain().settings.circuitDirectory=frameCircuit.oldCircuitDirectory;
         *
         *
         * if (frameCircuit.docFrame!=null ) { frameCircuit.docFrame.setVisible(false);
         *
         * frameCircuit.timer.stop();
         *
         * Point loc=frameCircuit.docFrame.getLocation(); getFrameMain().settings.docLocation=loc;
         *
         * Dimension dim=frameCircuit.docFrame.getSize(); getFrameMain().settings.docDimension=dim;
         *
         * frameCircuit.docFrame.dispose(); getFrameMain().settings.isDocWindowsVisible=true; } else {
         * getFrameMain().settings.isDocWindowsVisible=false; }
         *
         * pos=frameCircuit.jSplitPane1.getDividerLocation();
         * getFrameMain().settings.elementSplitterHozPosition=pos;
         *
         * pos=frameCircuit.jSplitPane3.getDividerLocation();
         * getFrameMain().settings.elementSplitterPosition=pos;
         *
         *
         * getFrameMain().settings.status=frameCircuit.getExtendedState();
         * frameCircuit.setExtendedState(JFrame.NORMAL);
         * getFrameMain().settings.circuitWindowLocation=frameCircuit.getLocation();
         * getFrameMain().settings.circuitWindowDimension=frameCircuit.getSize();
         *
         * frameCircuit.dispose(); frameCircuit=null; System.gc();
         *
         * deleteHistoryFiles();
         *
         * frameCircuit=null; } if (frameCircuit==null) { frameMain.desktop.remove(this); }
         */
    }

    public boolean onClose() {

        if (isChanged()) {

            int result = JOptionPane.showConfirmDialog(null,
                    java.util.ResourceBundle.getBundle("VisualLogic/Basic").getString("Inhalt_Wurde_Geaendert"),
                    java.util.ResourceBundle.getBundle("VisualLogic/Basic").getString("VM"),
                    JOptionPane.YES_NO_CANCEL_OPTION);

            if (result == JOptionPane.YES_OPTION) {
                save();
                return true;
            }

            if (result == JOptionPane.NO_OPTION) {
                return true;
            }
            return result != JOptionPane.CANCEL_OPTION;
        }
        return true;
    }

    public boolean isRunning() {
        return circuitBasis.isRunning();
    }

    public boolean isPaused() {
        return circuitBasis.isPaused();
    }

    public void stop() {
        debugMode = false;
        getDebugSession().onStop();

        started = false;
        circuitBasis.isBasisResizePinVisible = true;
        frontBasis.isBasisResizePinVisible = true;

        dataHistory.clearEntries();

        // circuitBasis.initAllInputPins();
        // frontBasis.initAllInputPins();
        // xonInitInputPins();
        circuitBasis.stop();
        frontBasis.stop();

        circuitBasis.selectAny(false);
        frontBasis.setLocation(0, 0);
        frontBasis.selectAny(false);

        if (ownerVMPanel != null) {
            // frameCircuit.timer.start();
            // JFrame.setDefaultLookAndFeelDecorated(false);
            if (oldPanelFront != null) {
                // getFrontBasis()=oldPanelFront;
                frontBasis.setRasterOn(oldRasterOn);
            }

            // ownerVMPanel.panelFront.add(getFrontBasis());
            // frameCircuit.jScrollPane2.setViewportView(oldPanelFront);
            // frameCircuit.panelFront=frm.panelFront;
            if (frm != null) {
                // frm.panelFront.removeAll();
                frm.dispose();
            }
            ownerVMPanel.panelFront.add(getFrontBasis());
            ownerVMPanel.invalidate();

            // ownerVMPanel.panelFront.add(oldPanelFront);
            if (startInFrontMode) {
                System.exit(0);
            }

            // String
            // title=java.util.ResourceBundle.getBundle("VisualLogic/FrameCircuit").getString("Front_Panel") ;
            /*
             * if (ownerVMPanel.jTabbedPane1.isAncestorOf(ownerVMPanel.jScrollPane2)==false) {
             * ownerVMPanel.jTabbedPane1.insertTab(title, null,ownerVMPanel.jScrollPane2,"",1); // NOI18N }
             */
        }
    }

    private void createRunningFrame(boolean unDecoratedIn, boolean AlwaysOnTopIn) {
        // JFrame.setDefaultLookAndFeelDecorated(false);
        this.unDecorated = unDecoratedIn;
        this.AlwaysOnTop = AlwaysOnTopIn;
        // this.WindowsPosition=WindowPositionIn;

        frm = new FrameRunning(this, unDecorated);

        frm.setIconImage(vsIcon.getImage());
        int h = 0;
        if (showToolBar) {
            frm.jToolBar1.setVisible(true);
            frm.jToolBar1.setPreferredSize(new Dimension(10, 33));
            h = frm.jToolBar1.getHeight();
        } else {
            frm.jToolBar1.setVisible(false);
            frm.jToolBar1.setPreferredSize(new Dimension(10, 0));
            h = 0;
        }

        frm.setTitle(caption);
        // frm.setSize(frontBasis.getWidth()+10,frontBasis.getHeight()+30+h);

        frm.pack();
        Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();

        // VMObject.java Line 579
        // vsWindowsPosition.addItem("CENTER");
        // vsWindowsPosition.addItem("TOP_LEFT");
        // vsWindowsPosition.addItem("TOP_RIGHT");
        // vsWindowsPosition.addItem("BOTTOM_LEFT");
        // vsWindowsPosition.addItem("BOTTOM_RIGHT");
        int XPosTemp = 0;
        int YPosTemp = 0;
        if (WindowsPosition.selectedIndex == 0) {// CENTER
            // frm.setLocation(screenSize.width / 2 - frm.getWidth() / 2, screenSize.height / 2 -
            // frm.getHeight() / 2);
            XPosTemp = screenSize.width / 2 - frm.getWidth() / 2;
            YPosTemp = screenSize.height / 2 - frm.getHeight() / 2;
        }
        if (WindowsPosition.selectedIndex == 1) {
            // frm.setLocation(0,0);
            XPosTemp = 0;
            YPosTemp = 0;
        }
        if (WindowsPosition.selectedIndex == 2) {
            // frm.setLocation(screenSize.width - frm.getWidth(),0);
            XPosTemp = screenSize.width - frm.getWidth();
            YPosTemp = 0;
        }
        if (WindowsPosition.selectedIndex == 3) {
            // frm.setLocation(0,screenSize.height - frm.getHeight());
            XPosTemp = 0;
            YPosTemp = screenSize.height - frm.getHeight();
        }
        if (WindowsPosition.selectedIndex == 4) {
            // frm.setLocation(screenSize.width - frm.getWidth(),screenSize.height - frm.getHeight());
            XPosTemp = screenSize.width - frm.getWidth();
            YPosTemp = screenSize.height - frm.getHeight();
        }

        if (WindowsPosition.selectedIndex == 5) { // If Customized Position
            XPosTemp = CustomXwindowPos;
            YPosTemp = CustomYwindowPos;
        } else {
            CustomXwindowPos = XPosTemp;
            CustomYwindowPos = YPosTemp;
        }

        if (WindowsPosition.selectedIndex == 6) {// MAXIMIZED
            // frm.setLocation(XPosTemp,YPosTemp);
            frm.setSize(screenSize);
            Rectangle b = this.frontBasis.getBounds();

            // Thread.currentThread().sleep(125);
            frm.getContentPane().getComponent(1).setBackground(this.frontBasis.getBackground());
            this.frontBasis.setLocation((screenSize.width / 2) - (b.width / 2),
                    ((screenSize.height / 2) - (b.height / 2)));

            // frm.repaint();
        } else {
            frm.setLocation(CustomXwindowPos, CustomYwindowPos);
        }
        frm.setVisible(true);

        if (debugMode || AlwaysOnTop) {
            frm.setAlwaysOnTop(true);
        }
        frm.toFront();
    }

    public void baseprintln(String value) {

        createMonitors();
        console.setVisible(true);
        console.addMessageToConsole(value + "\n");
    }

    public void start(boolean debugmode) {
        loading = true;

        stack.clear();

        if (frameCircuit != null) {
            createMonitors();
            frameBooleanGraph.init();
            frameDoubleGraph.init();
            dialogTestpoint.init();
        }

        this.debugMode = debugmode;
        getDebugSession().onStart();

        circuitBasis.clockList.clear();
        frontBasis.clockList.clear();

        getFrontBasis().sortSubPanels();

        variableNotifyList.clear();
        generateAllVariabled();

        engineManager = new ScriptEngineManager();
        engine = engineManager.getEngineByName("javascript");

        if (engine != null) {
            bindings = engine.getBindings(ScriptContext.ENGINE_SCOPE);
            bindings.put("basis", this);
            engine.setBindings(bindings, ScriptContext.ENGINE_SCOPE);
        } else {
            bindings = new SimpleBindings();
            bindings.put("basis", this);
        }

        OpenVariable node;
        for (OpenVariable openVariable : variablenListe) {
            node = openVariable;

            bindings.put(node.name, node.value);
        }

        if (circuitBasis.errorExist()) {
            Tools.showMessage(
                    java.util.ResourceBundle.getBundle("VisualLogic/Basic").getString("errors_in_logic_panel"));
        } else {
            circuitBasis.isBasisResizePinVisible = false;
            frontBasis.isBasisResizePinVisible = false;

            circuitBasis.setDraehteInRunMode();
            frontBasis.setDraehteInRunMode();

            started = true;
            // circuitBasis.ProcessPinDataType();
            // frontBasis.ProcessPinDataType();

            circuitBasis.initAllOutputPins();
            frontBasis.initAllOutputPins();

            circuitBasis.initAllInputPins();
            frontBasis.initAllInputPins();

            oldRasterOn = frontBasis.isRasterOn();
            frontBasis.setRasterOn(false);

            if (ownerVMPanel != null && frameCircuit != null && showFrontPanelWhenStart) {
                if (!debugmode) {
                    // frameCircuit.timer.stop();
                }
                // oldPanelFront=getFrontBasis().panel;
                ownerVMPanel.jTabbedPane1.setSelectedIndex(0);

                oldPanelFront = getFrontBasis();

                ownerVMPanel.panelFront.remove(oldPanelFront);
                ownerVMPanel.updateUI();

                // BasisPanel panelFront = new BasisPanel(basis.getFrontBasis());
                // this.getContentPane().add(panelFront);
                createRunningFrame(unDecorated, AlwaysOnTop);
            }

            circuitBasis.start();
            frontBasis.start();

            SwingUtilities.invokeLater(new Runnable() {
                @Override
                public void run() {
                    if (frm != null) {
                        frm.toFront();
                    }
                }
            });
        }
        loading = false;
    }

    public void pause() {
        circuitBasis.pause();
        frontBasis.pause();
    }

    public void resume() {
        getDebugSession().onResumeOrStep();
        circuitBasis.resume();
        frontBasis.resume();
    }

    public void step() {
        getDebugSession().onResumeOrStep();
        circuitBasis.step();
        frontBasis.step();
    }

    public void disableAllElements() {
        circuitBasis.disableAllElements();
        frontBasis.disableAllElements();
    }

    public void loadFile(String filename, boolean fromAblage) {
        loading = true;
        stop();
        // circuitBasis.lockGraphics();
        // frontBasis.lockGraphics();
        disableAllElements();

        this.XfileName = fileName;


        FileSystemInput fsi = new FileSystemInput(filename);

        loadFromStream(fsi, fromAblage);
        fsi.close();

        circuitBasis.korrigiereFehler();
        frontBasis.korrigiereFehler();

        circuitBasis.reorderWireFrames();
        frontBasis.reorderWireFrames();

        circuitBasis.unlockGraphics();
        frontBasis.unlockGraphics();

        // System.out.println(fileName +
        // java.util.ResourceBundle.getBundle("VisualLogic/Basic").getString("_ist_in_Ordnung."));


        circuitBasis.processPropertyEditor();
        frontBasis.sortSubPanels();

        loading = false;
        getCircuitBasis().ProcessPinDataType();
    }

    public void scrambleElementAndWires() {
        VMObject vm = getCircuitBasis();

        Element element;
        for (int i = 0; i < vm.getElementCount(); i++) {
            element = vm.getElement(i);
            element.setLocation(0, 0);
        }

        Draht draht;
        for (int i = 0; i < vm.getDrahtCount(); i++) {
            draht = vm.getDraht(i);
            draht.scrambleAllPoints();
        }
    }

    private String generatePassword() {
        double c = Math.random();
        if (c == 0) {
            c = 1;
        }
        double time = System.currentTimeMillis() / c;

        return "" + time;
    }

    public void saveAsExecutable(String filename) {
        if (vmProtected) {
            return;
        }

        scrambleElementAndWires();

        String vmPassword = generatePassword();
        vmProtected = true;
        saveFile(filename, false);
    }

    public void loadFromFile(String fileName, boolean fromAblage) {
        if (!fromAblage) {
            this.fileName = fileName;
            clear();
        }

        loadFile(fileName, fromAblage);

        setChanged(false);

        getCircuitBasis().ProcessPinDataType();

        // getFrontBasis().setSize(getFrontBasis().getWidth(),getFrontBasis().getHeight());
    }

    public int getUndoPointer() {
        return undoHistory.getPointer();
    }

    public int getUndoHistorySize() {
        return undoHistory.size();
    }

    public boolean canUndo() {
        return undoHistory.canUndo();
    }

    public boolean canRedo() {
        return undoHistory.canRedo();
    }

    /**
     * Captures the initial baseline for a newly opened or created VM. When the VM was just loaded
     * from disk, copies the existing file bytes directly instead of re-serializing every element on
     * the EDT.
     */
    public void initializeUndoHistory() {
        if (!canSaveForUndo) {
            return;
        }
        try {
            Path tmp = createUndoTempFile();
            Path source = (isFileLoaded && fileName != null && !fileName.isEmpty()) ? Path.of(fileName) : null;
            if (source != null && Files.isRegularFile(source)) {
                Files.copy(source, tmp, StandardCopyOption.REPLACE_EXISTING);
            } else {
                saveFile(tmp.toString(), false);
            }
            undoHistory.resetToSnapshot(tmp);
        } catch (IOException e) {
            Logger.error(e, "Error creating baseline temp file for Undo/Redo");
            Tools.showMessage("Error creating Temp File for Undo/Redo function!");
        }
    }

    /**
     * Records an incremental in-memory edit (move, resize, nudge) without serializing the VM to
     * disk.
     */
    public void recordUndoCommand(final EditCommand command) {
        if (!canSaveForUndo || command == null) {
            return;
        }
        if (undoHistory.size() == 0) {
            initializeUndoHistory();
        }
        undoHistory.recordCommand(command);
        setChanged(true);
    }

    public void saveForUndoRedo() {
        if (canSaveForUndo) {
            try {
                Path tmp = createUndoTempFile();
                saveFile(tmp.toString(), false);
                setChanged(true);
                undoHistory.recordSnapshot(tmp);
            } catch (IOException e) {
                Logger.error(e, "Error creating temp file for Undo/Redo");
                Tools.showMessage("Error creating Temp File for Undo/Redo function!");
            }
        }
    }

    public void undo() {
        if (undoHistory.undo()) {
            setChanged(true);
        }
    }

    public void redo() {
        if (undoHistory.redo()) {
            setChanged(true);
        }
    }

    private Path createUndoTempFile() throws IOException {
        Path tmp = Files.createTempFile("Undo", ".vslogicTemp");
        tmp.toFile().deleteOnExit();
        return tmp;
    }

    private void loadUndoSnapshot(final Path snapshotFile) {
        clear();
        loadFile(snapshotFile.toString(), false);
        getCircuitBasis().ProcessPinDataType();
    }

    /*
     * Loescht bei CircuitPanel und FrontPanel alle Elemente
     */
    public void clear() {
        while (circuitBasis.getElementCount() > 0) {
            Element element = circuitBasis.getElement(0);
            circuitBasis.deleteElement(element);
        }

        while (frontBasis.getElementCount() > 0) {
            Element element = frontBasis.getElement(0);
            frontBasis.deleteElement(element);
        }
    }

    private void rufeXOnInit(VMObject vm) {
        Element element;
        for (int i = 0; i < vm.getComponentCount(); i++) {
            Component comp = vm.getComponent(i);
            if (comp instanceof Element) {
                element = (Element) comp;

                element.classRef.xOnInit();

            }
        }
    }

    private void rufeXOnInitOnlyFromAblage(VMObject vm) {
        Element element;
        for (int i = 0; i < vm.getComponentCount(); i++) {
            Component comp = vm.getComponent(i);
            if (comp instanceof Element) {
                element = (Element) comp;

            }
        }
    }

    public void addPublishingFiles(List<String> list) {
        getCircuitBasis().addPublishingFiles(list);
        getFrontBasis().addPublishingFiles(list);
    }

    private void resetFromAblage2Flag(VMObject vm) {
        Element element;
        for (int i = 0; i < vm.getElementCount(); i++) {
            element = vm.getElement(i);
            // if (element.loadedFromAblageFlag2)
            {
                // element.loadedFromAblageFlag2=false;
            }
        }
    }

    /**
     * Konvertiert ein Byte in einen Hex-String.
     */
    public static String toHexString(byte b) {
        int value = (b & 0x7F) + (b < 0 ? 128 : 0);
        String ret = (value < 16 ? "0" : "");
        ret += Integer.toHexString(value).toUpperCase();
        return ret;
    }

    private String bytesToHex(byte[] val) {
        StringBuilder result = new StringBuilder();
        for (byte b : val) {
            result.append(toHexString(b));
        }

        return result.toString();
    }

    private byte[] calcDigest(String str) {
        MessageDigest md;
        try {
            md = MessageDigest.getInstance("SHA");
            md.update(str.getBytes());
            // MessageDigest berechnen und ausgeben

            return md.digest();
        } catch (NoSuchAlgorithmException ex) {
            org.tinylog.Logger.error(ex);
        }

        return null;
    }

    private boolean compareDigest(byte[] a, byte[] b) {
        if (a.length == b.length) {
            for (int i = 0; i < a.length; i++) {
                if (a[i] != b[i]) {
                    return false;
                }
            }
            return true;
        }
        return false;
    }

    public void loadFromStream(FileSystemInput fsIn, boolean fromAblage) {
        try {
            fileCount = 0;
            String tmpPassword;
            int modusx = 0;
            String strCaption;
            String strCircuitPanelTitel;
            String strFrontPanelTitel;
            int intElementWidth;
            int intElementHeight;
            String strElementName;
            String strBasisTitel;
            String strBasisVersion;
            String strAutorName;
            String strAutorMail;
            String strAutorWWW;

            FileInputStream fis = fsIn.gotoItem(fileCount++);
            DataInputStream stream = new DataInputStream(fis);
            String ver = stream.readUTF(); // Version
            if (Double.parseDouble(ver) == 3.13) {
                Logger.debug("File version {}", ver);
                tmpPassword = stream.readUTF(); // Password einlesen
                if (tmpPassword.length() > 0) {
                    if (frameCircuit != null && !frameCircuit.frontMode) {
                        DialogPassword dialog = new DialogPassword(null, true);

                        dialog.setVisible(true);
                        String refPassword = DialogPassword.password;
                        vmPassword = tmpPassword;

                        String res = bytesToHex(calcDigest(refPassword));

                        // Tools.showMessage("Password incorrect!\nVM is now readonly.");
                        vmProtected = !res.equals(tmpPassword);
                    } else {
                        vmProtected = true;
                    }
                }

                modusx = stream.readInt();
                strCaption = stream.readUTF();
                vsIcon.loadFromStream(fis);
                strCircuitPanelTitel = stream.readUTF();
                strFrontPanelTitel = stream.readUTF();
                intElementWidth = stream.readInt();
                intElementHeight = stream.readInt();
                strElementName = stream.readUTF();
                showToolBar = stream.readBoolean();
                unDecorated = stream.readBoolean();
                AlwaysOnTop = stream.readBoolean();
                WindowsPosition.loadFromStream(fis);
                CustomXwindowPos = stream.readInt();
                CustomYwindowPos = stream.readInt();
                strBasisTitel = stream.readUTF();
                strBasisVersion = stream.readUTF();
                strAutorName = stream.readUTF();
                strAutorMail = stream.readUTF();
                strAutorWWW = stream.readUTF();
                if (!fromAblage) {
                    variablenListe.clear();
                    int count = stream.readInt();
                    for (int i = 0; i < count; i++) {
                        OpenVariable node = new OpenVariable();
                        node.name = stream.readUTF();
                        node.datatype = stream.readInt();
                        if (Double.parseDouble(ver) >= 3.84) {
                        }

                        node.size1 = stream.readInt();
                        node.size2 = stream.readInt();
                        // }

                        variablenListe.add(node);
                    }
                }
                /*
                 * dos.writeUTF(Version.strFileVersion); // Version dos.writeUTF(vmPassword); int modusx = 0;
                 * dos.writeInt(modusx); dos.writeUTF(caption); vsIcon.saveToStream(fos);
                 * dos.writeUTF(circuitPanelTitel); dos.writeUTF(frontPanelTitel); dos.writeInt(elementWidth);
                 * dos.writeInt(elementHeight); dos.writeUTF(elementName); dos.writeBoolean(showToolBar);
                 * dos.writeBoolean(unDecorated); dos.writeUTF(basisTitel); dos.writeUTF(basisVersion);
                 * dos.writeUTF(autorName); dos.writeUTF(autorMail); dos.writeUTF(autorWWW); if (onlySelected ==
                 * false) { dos.writeInt(variablenListe.size()); OpenVariable node; for (int i = 0; i <
                 * variablenListe.size(); i++) { node = (OpenVariable) variablenListe.get(i);
                 * dos.writeUTF(node.name); dos.writeInt(node.datatype); dos.writeInt(node.size1);
                 * dos.writeInt(node.size2); } }
                 */
            } else {
                if (Double.parseDouble(ver) < 1.981) {
                    showErrorMessage(java.util.ResourceBundle.getBundle("VisualLogic/Basic")
                            .getString("Ungueltige_Version_oder_Version_wird_nicht_unterstuetzt"));
                    return;
                }

                if (Double.parseDouble(ver) >= 3.12) {

                    tmpPassword = stream.readUTF(); // Password einlesen

                    if (tmpPassword.length() > 0) {
                        if (frameCircuit != null && frameCircuit.frontMode == false) {
                            DialogPassword dialog = new DialogPassword(null, true);

                            dialog.setVisible(true);
                            String refPassword = DialogPassword.password;
                            vmPassword = tmpPassword;

                            String res = bytesToHex(calcDigest(refPassword));
                            String res1 = tmpPassword;

                            // Tools.showMessage("Password incorrect!\nVM is now readonly.");
                            vmProtected = !res.equals(res1);
                        } else {
                            vmProtected = true;
                        }
                    }
                }

                if (Double.parseDouble(ver) >= 3.04) {
                    modusx = stream.readInt();
                }

                strCaption = stream.readUTF();

                if (Double.parseDouble(ver) >= 3.06) {
                    vsIcon.loadFromStream(fis);
                }

                strCircuitPanelTitel = stream.readUTF();
                strFrontPanelTitel = stream.readUTF();
                intElementWidth = stream.readInt();
                intElementHeight = stream.readInt();
                strElementName = stream.readUTF();

                if (Double.parseDouble(ver) >= 3.11) {
                    showToolBar = stream.readBoolean();
                }

                strBasisTitel = stream.readUTF();
                strBasisVersion = stream.readUTF();
                strAutorName = stream.readUTF();
                strAutorMail = stream.readUTF();
                strAutorWWW = stream.readUTF();

                if (Double.parseDouble(ver) >= 3.07) {
                    if (!fromAblage) {
                        variablenListe.clear();
                        int count = stream.readInt();

                        for (int i = 0; i < count; i++) {
                            OpenVariable node = new OpenVariable();
                            node.name = stream.readUTF();
                            node.datatype = stream.readInt();
                            if (Double.parseDouble(ver) >= 3.84) {
                                node.size1 = stream.readInt();
                                node.size2 = stream.readInt();
                            }

                            variablenListe.add(node);
                        }
                    }
                }
            }

            if (!fromAblage) {
                caption = strCaption;
                circuitPanelTitel = strCircuitPanelTitel;
                frontPanelTitel = strFrontPanelTitel;
                elementWidth = intElementWidth;
                elementHeight = intElementHeight;
                elementName = strElementName;
                basisTitel = strBasisTitel;
                basisVersion = strBasisVersion;
                autorName = strAutorName;
                autorMail = strAutorMail;
                autorWWW = strAutorWWW;

                if (basisVersion.equalsIgnoreCase("")) {
                    basisVersion = "0";
                }
            }

            circuitBasis.loadFromStream(fsIn, fromAblage, ver);
            frontBasis.loadFromStream(fsIn, fromAblage, ver);

            circuitBasis.verknuepfeDraehte();
            frontBasis.verknuepfeDraehte();
            circuitBasis.reorderWireFrames();
            frontBasis.reorderWireFrames();
            setChanged(false);
        } catch (IOException | NumberFormatException ex) {
            showErrorMessage(java.util.ResourceBundle.getBundle("VisualLogic/Basic")
                    .getString("Fehler_in_Basis.loadFromStream()_:") + ex.toString());
            showErrorMessage("error loading File : " + XfileName + "\n" + ex.getMessage());
        }
    }

    public void showErrorMessage(String message) {
        if (frameCircuit != null) {
            frameCircuit.addMessageToConsoleErrorWarnings(message);
        }
    }

    /*
     * public void ladeNunAlleBasisElementeOnlyFromAblage(VMObject vm,FileSystemInput fsIn) { Element
     * element;
     *
     *
     * for (int i=0;i<vm.getElementCount();i++) { element=vm.getElement(i);
     *
     *
     * if (element.loadedFromAblageFlag2) { FileInputStream fis=fsIn.gotoItem(fileCount++);
     * DataInputStream stream= new DataInputStream(fis);
     *
     * try { element.classRef.loadFromStreamAfterXOnInit(fis); } catch(Exception ex) {
     * Logger.error(ex); } catch(java.lang.AbstractMethodError ee) {
     * System.out.println(ee.toString()); }
     *
     * if (element.elementBasis!=null) { element.elementBasis.getCircuitBasis().
     * processpropertyChangedToAllElements(null); element.elementBasis.getFrontBasis().
     * processpropertyChangedToAllElements(null); }
     *
     * } }
     *
     * }
     */
    public void ladeNunAlleBasisElemente(VMObject vm, FileSystemInput fsIn) {
        Element element;

        for (int i = 0; i < vm.getElementCount(); i++) {
            element = vm.getElement(i);

            // System.out.println("Element ="+element.getCaption());
            FileInputStream fis = fsIn.gotoItem(fileCount++);
            try {
                element.classRef.loadFromStreamAfterXOnInit(fis);
            } catch (Exception ex) {
                Logger.error(ex);
            }

            if (element.elementBasis != null) {
                element.elementBasis.getCircuitBasis().processpropertyChangedToAllElements(null);
                element.elementBasis.getFrontBasis().processpropertyChangedToAllElements(null);
            }
        }
    }

    public void setPassword(String pass) {
        vmPassword = bytesToHex(calcDigest(pass));
    }

    public void saveToStream(FileSystemOutput fsOut, boolean onlySelected) {
        FileOutputStream fos = fsOut.addItem("Properties");
        DataOutputStream dos = new DataOutputStream(fos);
        try {
            dos.writeUTF(Version.strFileVersion); // Version

            // System.out.println("SavetoStream_BasisVersion:"+Version.strFileVersion+"|");
            if (vmPassword.length() == 0) {
                vmPassword = "";
            }

            dos.writeUTF(vmPassword); // Password
            int modusx = 0;
            dos.writeInt(modusx); // NOPE!
            dos.writeUTF(caption); // Caption
            vsIcon.saveToStream(fos);
            dos.writeUTF(circuitPanelTitel);
            dos.writeUTF(frontPanelTitel);
            dos.writeInt(elementWidth);
            dos.writeInt(elementHeight);
            dos.writeUTF(elementName);
            dos.writeBoolean(showToolBar);

            if (Double.parseDouble(Version.strFileVersion) >= 3.12) {
                dos.writeBoolean(unDecorated);
                dos.writeBoolean(AlwaysOnTop);
                WindowsPosition.saveToStream(fos);
                dos.writeInt(CustomXwindowPos);
                dos.writeInt(CustomYwindowPos);
            }


            dos.writeUTF(basisTitel);
            dos.writeUTF(basisVersion);
            dos.writeUTF(autorName);
            dos.writeUTF(autorMail);
            dos.writeUTF(autorWWW);

            if (!onlySelected) {
                dos.writeInt(variablenListe.size());
                OpenVariable node;
                for (OpenVariable openVariable : variablenListe) {
                    node = openVariable;
                    dos.writeUTF(node.name);
                    dos.writeInt(node.datatype);
                    dos.writeInt(node.size1);
                    dos.writeInt(node.size2);
                }
            }

            fsOut.postItem();

            circuitBasis.saveToStream(fsOut, "CircuitPanel", onlySelected);
            frontBasis.saveToStream(fsOut, "FrontPanel", onlySelected);

            // speichereNunAlleBasisElemente(circuitBasis,fsOut,onlySelected);
            // speichereNunAlleBasisElemente(frontBasis,fsOut,onlySelected);
        } catch (IOException e) {
            org.tinylog.Logger.error(e);
            showErrorMessage(java.util.ResourceBundle.getBundle("VisualLogic/Basic")
                    .getString("Fehler_in_Basis.saveToStream()_:") + e.toString());
        }
    }



    private void saveFile(String fileName, boolean onlySelected) {
        try (FileSystemOutput fsOut = new FileSystemOutput(fileName)) {

            saveToStream(fsOut, onlySelected);


        }
    }

    public void saveToFile(String fileName, boolean onlySelected) {
        this.fileName = fileName;
        vmFilename = fileName;
        isFileLoaded = true;
        setChanged(false);

        if (ownerVMPanel != null && frameCircuit != null && panelLabel != null) {
            int index = frameCircuit.getTabIndex(ownerVMPanel);

            if (index > -1) {
                panelLabel.setText(new File(fileName).getName());
            }
        }
        saveFile(fileName, onlySelected);
    }

    public ExternalIF panelElement;
    public ExternalIF element;

    @Override
    public void setPropertyEditor() {

    }

    @Override
    public void xpaint(java.awt.Graphics g) {
        // getCircuitBasis().panel=((Element)element).owner.owner.frameCircuit.panelCircuit;
        // getCircuitBasis().paint(g);
    }

    @Override
    public void xsetExternalIF(ExternalIF externalIF) {

        /*
         * getCircuitBasis().xsetExternalIF(externalIF); element=(Element)externalIF;
         *
         * this.element=externalIF;
         *
         * if (getFrontBasis().getElementCount()>0) { panelElement=externalIF.setPanelElement("Dummy");
         * Element element = (Element)panelElement; element.classRef=new PanelClass(this);
         * element.classRef.xsetExternalIF(panelElement); }
         */
    }

    public void jSetChanged(boolean value) {
        changed = value;
    }

    @Override
    public void changePin(int pinIndex, Object value) {

    }

    @Override
    public void resetValues() {

    }

    @Override
    public void xonChangeElement() {

    }

    @Override
    public void xonMouseDragged(MouseEvent e) {

    }

    @Override
    public void xonMousePressed(MouseEvent e) {
        getCircuitBasis().mousePressed(e);
    }

    @Override
    public void xonMouseReleased(MouseEvent e) {}

    @Override
    public void xonMouseMoved(MouseEvent e) {

    }

    @Override
    public void xonInitInputPins() {
        /*
         * getCircuitBasis().initAllInputPins(); getFrontBasis().initAllInputPins();
         */

        getCircuitBasis().xonInitInputPins();
        getFrontBasis().xonInitInputPins();
    }

    public void xonInitOutputPins() {
        getCircuitBasis().initAllOutputPins();
        getFrontBasis().initAllOutputPins();
        getCircuitBasis().xonInitOutputPins();
        getFrontBasis().xonInitOutputPins();
    }

    @Override
    public void checkPinDataType() {

    }

    @Override
    public void xonStart() {
        getCircuitBasis().xonStart();
        getFrontBasis().xonStart();
    }

    @Override
    public void xonStop() {
        getCircuitBasis().xonStop();
        getFrontBasis().xonStop();
    }

    @Override
    public void xonProcess() {
        getCircuitBasis().xonProcess();
        getFrontBasis().xonProcess();
    }

    @Override
    public void xopenPropertyDialog() {
        showCircuitWindow(false);
    }

    @Override
    public void onDispose() {

        try {// Added on v3.12.0
            this.finalize();
        } catch (Throwable ex) {
            Logger.error(ex);
        }
    }

    @Override
    public void xOnInit() {}

    @Override
    public void saveToStreamAfterXOnInit(FileOutputStream fos) {}

    @Override
    public void loadFromStreamAfterXOnInit(FileInputStream fis) {}

    @Override
    public void xSaveToStream(java.io.FileOutputStream fos) {}

    @Override
    public void xLoadFromStream(java.io.FileInputStream fis) {}

    @Override
    public String xgetName() {
        return "";
    }

    @Override
    public void vsPaint(Graphics g, int x, int y) {
        getFrontBasis().paint(g);
    }

    @Override
    public int getPinsLeftCount() {
        VMObject vm = getCircuitBasis();
        int c = 0;
        for (int i = 0; i < vm.getComponentCount(); i++) {
            Component comp = vm.getComponent(i);
            if (comp instanceof Element) {
                Element element = (Element) comp;
                String str = element.getName();
                if (str.equalsIgnoreCase("#PININPUT_INTERNAL#")) {
                    c++;
                }
            }
        }
        return c;
    }

    @Override
    public int getPinsRightCount() {
        VMObject vm = getCircuitBasis();
        int c = 0;
        for (int i = 0; i < vm.getComponentCount(); i++) {
            Component comp = vm.getComponent(i);
            if (comp instanceof Element) {
                Element element = (Element) comp;
                String str = element.getName();
                if (str.equalsIgnoreCase("#PINOUTPUT_INTERNAL#")) {
                    c++;
                }
            }
        }
        return c;
    }

    @Override
    public int vsGetFrontVMPanelWidth() {
        return getFrontBasis().getWidth();
    }

    @Override
    public int vsGetFrontVMPanelHeight() {
        return getFrontBasis().getHeight();
    }

    @Override
    public void vsSetBackgroungColor(Color color) {}

    // Alle Subroutinen werden vor dem Start
    // in einer Liste gespeichert!
    // vsStartSubRoutine startet die Routine aus dieser Liste!
    // Die Liste wird in der VM gehalten
    @Override
    public void vsStartSubRoutine(ExternalIF sourceElement, String name, ArrayList paramList) {
        name = name.trim();
        ExternalIF[] elements = circuitBasis.getElementList(this, "#FLOWCHART_START#");

        Bindings b = engine != null ? engine.createBindings() : new SimpleBindings();
        b.put("basis", this);

        Object o;
        Object o2;
        for (ExternalIF element1 : elements) {
            Element elementX = (Element) element1;
            o = elementX.jGetTag(0);
            if (o instanceof String) {
                String oo = ((String) o).trim();
                if (oo.equalsIgnoreCase(name)) {
                    o2 = elementX.jGetTag(1);

                    VSFlowInfo flowInfo = (VSFlowInfo) o2;
                    flowInfo.bindings = b;
                    flowInfo.variablenListe.clear();

                    if (flowInfo.parameterDefinitions.size() == paramList.size()) {
                        for (int j = 0; j < flowInfo.parameterDefinitions.size(); j++) {
                            OpenVariable var = flowInfo.parameterDefinitions.get(j);

                            Object obj = paramList.get(j);

                            if (var.datatype == flowInfo.getDataType(obj)) {
                                flowInfo.addVariable(var.name, var.datatype);
                                flowInfo.setVariable(var.name, obj);

                                var.createVariableByDt();

                                var.value = obj;

                                flowInfo.bindings.put(var.name, var.value);
                            }
                        }
                    } else {
                        elementX.jException("parameter count have to be equal!");
                        return;
                    }

                    if (elementX != null && elementX.classRef != null) {
                        flowInfo.source = sourceElement;

                        elementX.classRef.processMethod(flowInfo);

                    }
                }
            }
        }
    }

    @Override
    public void vsStartElement(int elementID) {

        Element element = getCircuitBasis().getElementWithID(elementID);

        element.classRef.xonProcess();

    }

    @Override
    public Object vsEvaluate(VSFlowInfo flowInfo, String expression) {
        try {

            // parser.flowInfo = flowInfo;
            // parser.delErrorMessage();

            /*
             * Object o=parser.parseString(expression);
             *
             * String err=parser.getErrorMessage().trim(); if (err.length()>0) { Tools.jException(this,err); }
             */
            OpenVariable node;
            Object o1;

            Bindings b = bindings;
            List<OpenVariable> vars = variablenListe;

            if (flowInfo.bindings != null) {
                b = flowInfo.bindings;
                vars = flowInfo.variablenListe;
            }

            if (engine == null) {
                return null;
            }
            o1 = engine.eval(expression, b);

            for (OpenVariable var : vars) {
                node = var;

                if (b.get(node.name) instanceof Double && node.value instanceof Integer) {
                    node.value = ((Double) b.get(node.name)).intValue();
                } else if (b.get(node.name) instanceof Integer && node.value instanceof Double) {
                    node.value = ((Integer) b.get(node.name)).doubleValue();
                } else {
                    node.value = b.get(node.name);
                }

                notifyAllElements(node.name);
            }

            return o1;
            // return o;
        } catch (ScriptException ex) {
            Logger.error(ex);
        }
        return "";
    }

    @Override
    public void vsReturnSubProcedure(VSFlowInfo flowInfo) {
        // Suche das letzte auf dem Stack mit den Namen!
        Element el = ((Element) flowInfo.source);

        if (el != null && el.classRef != null) {
            el.classRef.returnFromMethod(flowInfo.returnValue);
        }

        /*
         * Object o; for (int i=0;i<stack.size();i++) { ExternalIF sourceElement=(ExternalIF)stack.get(i);
         *
         * o=sourceElement.jGetTag(0); if (o instanceof String) { String oo = ((String)o).trim(); if
         * (oo.equalsIgnoreCase(name)) {
         *
         * Element el = ((Element)sourceElement);
         *
         * if (el!=null && el.classRef!=null) { el.classRef.resetValues(); stack.remove(sourceElement);
         * return; } } } }
         */
    }

    @Override
    public void vsShow() {
        // System.out.println(""+fileName);

        if (ownerBasis != null) {
            if (ownerBasis.frameCircuit != null) {
                if (ownerBasis.frameCircuit.isBasisInDesktop(fileName) == null) {
                    modus = MODE_SUBVM;

                    this.frameCircuit = ownerBasis.frameCircuit;
                    ownerBasis.frameCircuit.addBasisToVMPanel(this);
                    // Transparenz aufheben!
                    getCircuitBasis().setOpaque(true);
                    getFrontBasis().setOpaque(true);

                    isFileLoaded = true;

                    setEditable(true);
                    stop();

                    loading = false;
                } else if (ownerBasis != null && ownerBasis.frameCircuit != null) {
                    ownerBasis.frameCircuit.jPaneVMPanels.setSelectedComponent(this.ownerVMPanel);
                }
            }

            // showFrontPanelWhenStart=false;
        }
    }

    @Override
    public void vsShowFrontPanelWhenStart(boolean value) {
        showFrontPanelWhenStart = value;
    }

    @Override
    public String vsGetProjectPath() {
        return new File(projectPath).getPath();
    }

    public void vsXLoadFromFile(String fileName) {
        fileName = Tools.mapFile(fileName);

        // System.out.println(""+fileName);
        // System.out.println(""+this);
        loadFromFile(fileName, false);

        circuitBasis.ProcessDeGruppierer();
        frontBasis.ProcessDeGruppierer();
        circuitBasis.ProcessDeGruppierer();
        frontBasis.ProcessDeGruppierer();
    }

    @Override
    public void vsLoadFromFile(String fileName) {
        /*
         * File file = new File(fileName);
         *
         * if (!file.exists()) { String result=frameCircuit.searchElement(file.getParentFile()); if
         * (result.length()>0) {
         *
         * fileName=result+"/"+file.getName(); } }
         */

        vsXLoadFromFile(fileName);
    }

    @Override
    public void vsClose() {
        close();
    }

    @Override
    public void vsStart() {
        start(debugMode);
    }

    @Override
    public void vsStop() {
        stop();
    }

    @Override
    public ExternalIF vsgetOwnerElement() {
        return ownerElement;
    }

    @Override
    public void vsProcess() {
        getCircuitBasis().processAllElements();
    }

    @Override
    public void vsMousePressed(MouseEvent e) {
        getFrontBasis().mousePressed(e);
    }

    @Override
    public void vsMouseReleased(MouseEvent e) {
        getFrontBasis().mouseReleased(e);
    }

    @Override
    public void vsMouseMoved(MouseEvent e) {
        // getFrontBasis().mouseMoved(e);
    }

    @Override
    public void vsMouseDragged(MouseEvent e) {
        // getFrontBasis().mouseDragged(e);
    }

    @Override
    public void vsloadFromXML(org.w3c.dom.Element nodeElement) {}

    @Override
    public void vssaveToXML(org.w3c.dom.Element nodeElement) {}

    @Override
    public void vsLoadFromStream(FileInputStream fis) {}

    @Override
    public void vsSaveToStream(FileOutputStream fos) {}

    @Override
    public void beforeInit(String[] args) {}

    @Override
    public int vsGetCircuitPanelComponentCount() {
        return getCircuitBasis().getComponentCount();
    }

    @Override
    public int vsGetFrontPanelComponentCount() {
        return getFrontBasis().getComponentCount();
    }

    @Override
    public String getBasisElementVersion() {
        return basisVersion;
    }

    @Override
    public String getBinDir() {
        return "";
    }

    @Override
    public void elementActionPerformed(ElementActionEvent evt) {}

    @Override
    public void destElementCalled() {}

    @Override
    public String jGetVMFilename() {
        return "";
    }

    @Override
    public void xonMousePressedOnIdle(MouseEvent e) {}

    @Override
    public void xonClock() {
        getCircuitBasis().processClock();
    }

    @Override
    public void processMethod(VSFlowInfo flowInfo) {}

    /**
     * @param result
     */
    @Override
    public void returnFromMethod(Object result) {}

    @Override
    public String getJavascriptEditor() {
        return getFrameMain().settings.getJavascript_editor();
    }

    public void setProperexterntyEditor() {
        throw new UnsupportedOperationException("Not supported yet.");
    }

    private void bindVars() {
        OpenVariable node;
        for (OpenVariable openVariable : variablenListe) {
            node = openVariable;

            bindings.put(node.name, node.value);
        }
    }

    @Override
    public ScriptEngine vsGetEngine() {
        return engine;
    }
}
