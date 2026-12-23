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

import java.awt.Dimension;

import javax.swing.JPanel;
import javax.swing.SpinnerNumberModel;

import com.github.mylibrelab.ui.icons.AllIcons;
import com.github.mylibrelab.ui.icons.Icons;

/**
 * @author Homer
 */
public class FrameRunning extends javax.swing.JFrame {

    private final Basis basis;

    /**
     * Creates new form FrameRunning
     */
    public FrameRunning(Basis basis, boolean unDecorated) {
        this.setVisible(false);
        this.setUndecorated(unDecorated);

        initComponents();

        this.basis = basis;

        SpinnerNumberModel model1 = new SpinnerNumberModel(0, 0, 5000, 1);
        jSpinnerDebugDelay.setModel(model1);

        JPanel panelFront = new BasisPanel(basis.getFrontBasis());
        panelFront.setSize(basis.getFrontBasis().getWidth(), basis.getFrontBasis().getHeight());
        panelFront.setPreferredSize(new Dimension(basis.getFrontBasis().getWidth(), basis.getFrontBasis().getHeight()));
        this.getContentPane().add(panelFront);
        // basis.getFrontBasis().panel=panelFront;

        basis.delay = 0;
        if (basis.frameCircuit != null) {

            setIconImage(basis.frameCircuit.getIconImage());

        }
    }

    /**
     * Creates and arranges the components.
     */
    private void initComponents() {

        jToolBar1 = new javax.swing.JToolBar();
        jButton_PauseVM = new javax.swing.JButton();
        jButtonStopVM = new javax.swing.JButton();
        jButtonStepVM = new javax.swing.JButton();
        jButtonAnalogWindow = new javax.swing.JButton();
        jButtonDigitalWindow = new javax.swing.JButton();
        jButtonTestPoint = new javax.swing.JButton();
        jButtonDebugConsole = new javax.swing.JButton();
        jPanel1 = new javax.swing.JPanel();
        jLabelDebugDelay = new javax.swing.JLabel();
        jSpinnerDebugDelay = new javax.swing.JSpinner();

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setResizable(false);
        addWindowListener(new java.awt.event.WindowAdapter() {
            public void windowClosing(java.awt.event.WindowEvent evt) {
                formWindowClosing(evt);
            }
        });

        jToolBar1.setFloatable(false);
        jToolBar1.setRollover(true);
        jToolBar1.setPreferredSize(new java.awt.Dimension(100, 33));

        Icons.install(jButton_PauseVM, AllIcons.Legacy.PAUSE, 24); // NOI18N
        java.util.ResourceBundle bundle = java.util.ResourceBundle.getBundle("VisualLogic/FrameCircuit"); // NOI18N
        jButton_PauseVM.setToolTipText(bundle.getString("Pause_VM")); // NOI18N
        jButton_PauseVM.setPreferredSize(new java.awt.Dimension(25, 25));
        jButton_PauseVM.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton_PauseVMActionPerformed(evt);
            }
        });
        jToolBar1.add(jButton_PauseVM);

        Icons.install(jButtonStopVM, AllIcons.Legacy.STOP, 24); // NOI18N
        jButtonStopVM.setToolTipText(bundle.getString("Stop_VM")); // NOI18N
        jButtonStopVM.setPreferredSize(new java.awt.Dimension(25, 25));
        jButtonStopVM.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButtonStopVMActionPerformed(evt);
            }
        });
        jToolBar1.add(jButtonStopVM);

        Icons.install(jButtonStepVM, AllIcons.Legacy.RESUME, 24); // NOI18N
        jButtonStepVM.setToolTipText(bundle.getString("Weiter_VM")); // NOI18N
        jButtonStepVM.setPreferredSize(new java.awt.Dimension(25, 25));
        jButtonStepVM.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButtonStepVMActionPerformed(evt);
            }
        });
        jToolBar1.add(jButtonStepVM);

        Icons.install(jButtonAnalogWindow, AllIcons.Legacy.GRAPH_NUMERIC, 24); // NOI18N
        jButtonAnalogWindow.setToolTipText(bundle.getString("NumerikGraphWindow")); // NOI18N
        jButtonAnalogWindow.setPreferredSize(new java.awt.Dimension(25, 25));
        jButtonAnalogWindow.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButtonAnalogWindowActionPerformed(evt);
            }
        });
        jToolBar1.add(jButtonAnalogWindow);

        Icons.install(jButtonDigitalWindow, AllIcons.Legacy.GRAPH_DIGITAL, 24); // NOI18N
        jButtonDigitalWindow.setToolTipText(bundle.getString("DigitalGraphWindow")); // NOI18N
        jButtonDigitalWindow.setPreferredSize(new java.awt.Dimension(25, 25));
        jButtonDigitalWindow.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButtonDigitalWindowActionPerformed(evt);
            }
        });
        jToolBar1.add(jButtonDigitalWindow);

        Icons.install(jButtonTestPoint, AllIcons.Legacy.TESTPOINT, 24); // NOI18N
        jButtonTestPoint.setToolTipText(bundle.getString("TestpointWindow")); // NOI18N
        jButtonTestPoint.setPreferredSize(new java.awt.Dimension(25, 25));
        jButtonTestPoint.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButtonTestPointActionPerformed(evt);
            }
        });
        jToolBar1.add(jButtonTestPoint);

        Icons.install(jButtonDebugConsole, AllIcons.Legacy.TERMINAL, 24); // NOI18N
        jButtonDebugConsole.setToolTipText("Console");
        jButtonDebugConsole.setPreferredSize(new java.awt.Dimension(25, 25));
        jButtonDebugConsole.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButtonDebugConsoleActionPerformed(evt);
            }
        });
        jToolBar1.add(jButtonDebugConsole);

        jPanel1.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT));

        jLabelDebugDelay.setText(bundle.getString("Delay")); // NOI18N
        jPanel1.add(jLabelDebugDelay);

        jSpinnerDebugDelay.setPreferredSize(new java.awt.Dimension(50, 20));
        jSpinnerDebugDelay.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                jSpinnerDebugDelayStateChanged(evt);
            }
        });
        jPanel1.add(jSpinnerDebugDelay);

        jToolBar1.add(jPanel1);

        getContentPane().add(jToolBar1, java.awt.BorderLayout.NORTH);

        pack();
    }

    private void jButtonDebugConsoleActionPerformed(java.awt.event.ActionEvent evt) {
        if (basis.frameCircuit != null) {
            basis.getConsoleWindow().setVisible(true);
        }
    }

    private void jSpinnerDebugDelayStateChanged(javax.swing.event.ChangeEvent evt) {

        basis.delay = (Integer) jSpinnerDebugDelay.getValue();
    }

    private void jButtonAnalogWindowActionPerformed(java.awt.event.ActionEvent evt) {
        if (basis.frameCircuit != null) {
            basis.getNumericGraphWindow().setVisible(true);
        }
    }

    private void jButtonStepVMActionPerformed(java.awt.event.ActionEvent evt) {
        basis.resume();
    }

    private void jButton_PauseVMActionPerformed(java.awt.event.ActionEvent evt) {
        basis.pause();
    }

    private void jButtonStopVMActionPerformed(java.awt.event.ActionEvent evt) {

        basis.stop();
        if (basis.frameCircuit != null) {
            // basis.frameCircuit.stopBasis();
            // basis.frameCircuit.setVisible(true);
        }
    }

    private void jButtonTestPointActionPerformed(java.awt.event.ActionEvent evt) {
        if (basis.frameCircuit != null) {
            basis.getTestpointWindow().setVisible(true);
        }
    }

    private void jButtonDigitalWindowActionPerformed(java.awt.event.ActionEvent evt) {
        if (basis.frameCircuit != null) {
            basis.getBooleanGraphWindow().setVisible(true);
        }
    }

    private void formWindowClosing(java.awt.event.WindowEvent evt) {
        // removeAll();

        basis.stop();
        if (basis.panelMode)
            basis.closeCircuitWindow();
        else
            basis.frameCircuit.setVisible(true);
    }

    // Variables declaration - do not modify
    private javax.swing.JButton jButtonAnalogWindow;
    private javax.swing.JButton jButtonDebugConsole;
    private javax.swing.JButton jButtonDigitalWindow;
    private javax.swing.JButton jButtonStepVM;
    private javax.swing.JButton jButtonStopVM;
    private javax.swing.JButton jButtonTestPoint;
    private javax.swing.JButton jButton_PauseVM;
    private javax.swing.JLabel jLabelDebugDelay;
    private javax.swing.JPanel jPanel1;
    private javax.swing.JSpinner jSpinnerDebugDelay;
    public javax.swing.JToolBar jToolBar1;
    // End of variables declaration
}
