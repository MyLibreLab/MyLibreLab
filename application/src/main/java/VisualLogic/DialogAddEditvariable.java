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

import java.awt.event.KeyEvent;

import MyParser.OpenVariable;

/**
 * @author Salafia
 */
public class DialogAddEditvariable extends javax.swing.JDialog {

    /**
     * Creates new form DialogAddEditvariable
     */
    public DialogAddEditvariable(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        initComponents();

        jTextField2.setVisible(false);
        jLabel3.setVisible(false);

        jTextField3.setVisible(false);
        jLabel4.setVisible(false);

        java.awt.event.ActionListener actionListener = new java.awt.event.ActionListener() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent actionEvent) {
                dispose();
            }
        };

        javax.swing.KeyStroke stroke = javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0);
        rootPane.registerKeyboardAction(actionListener, stroke, javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);
    }

    /**
     * Creates and arranges the components.
     */
    private void initComponents() {

        jLabel2 = new javax.swing.JLabel();
        jTextField1 = new javax.swing.JTextField();
        jComboBox1 = new javax.swing.JComboBox();
        jLabel1 = new javax.swing.JLabel();
        jButton1 = new javax.swing.JButton();
        jButton2 = new javax.swing.JButton();
        jTextField2 = new javax.swing.JTextField();
        jLabel3 = new javax.swing.JLabel();
        jLabel4 = new javax.swing.JLabel();
        jTextField3 = new javax.swing.JTextField();

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);

        java.util.ResourceBundle bundle = java.util.ResourceBundle.getBundle("VisualLogic/DialogAddEditvariable"); // NOI18N
        jLabel2.setText(bundle.getString("VARIABLENAME")); // NOI18N

        jTextField1.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyReleased(java.awt.event.KeyEvent evt) {
                jTextField1KeyReleased(evt);
            }
        });

        jComboBox1.setModel(new javax.swing.DefaultComboBoxModel(
                new String[] {"Double", "String", "Boolean", "Integer", "1D_Double", "1D_String", "1D_Boolean",
                        "1D_Integer", "2D_Double", "2D_String", "2D_Boolean", "2D_Integer", " "}));
        jComboBox1.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jComboBox1ActionPerformed(evt);
            }
        });

        jLabel1.setText(bundle.getString("DATATYPE")); // NOI18N

        jButton1.setText(bundle.getString("OK")); // NOI18N
        jButton1.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton1ActionPerformed(evt);
            }
        });

        jButton2.setText(bundle.getString("CANCEL")); // NOI18N
        jButton2.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton2ActionPerformed(evt);
            }
        });

        jTextField2.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jTextField2ActionPerformed(evt);
            }
        });

        jLabel3.setText("Size");

        jLabel4.setText("Size2");

        org.jdesktop.layout.GroupLayout layout = new org.jdesktop.layout.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(layout.createParallelGroup(org.jdesktop.layout.GroupLayout.LEADING)
                .add(layout.createSequentialGroup().addContainerGap()
                        .add(layout.createParallelGroup(org.jdesktop.layout.GroupLayout.LEADING)
                                .add(layout.createParallelGroup(org.jdesktop.layout.GroupLayout.TRAILING, false)
                                        .add(jLabel1, org.jdesktop.layout.GroupLayout.DEFAULT_SIZE,
                                                org.jdesktop.layout.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                        .add(jLabel2, org.jdesktop.layout.GroupLayout.DEFAULT_SIZE,
                                                org.jdesktop.layout.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                                .add(jLabel3).add(jLabel4))
                        .addPreferredGap(org.jdesktop.layout.LayoutStyle.RELATED)
                        .add(layout.createParallelGroup(org.jdesktop.layout.GroupLayout.LEADING).add(jTextField2)
                                .add(jTextField1, org.jdesktop.layout.GroupLayout.DEFAULT_SIZE, 160, Short.MAX_VALUE)
                                .add(jComboBox1, 0, 160, Short.MAX_VALUE).add(jTextField3))
                        .add(40, 40, 40)
                        .add(layout.createParallelGroup(org.jdesktop.layout.GroupLayout.LEADING)
                                .add(jButton1, org.jdesktop.layout.GroupLayout.DEFAULT_SIZE, 105, Short.MAX_VALUE)
                                .add(jButton2, org.jdesktop.layout.GroupLayout.PREFERRED_SIZE, 105, Short.MAX_VALUE))
                        .addContainerGap()));
        layout.setVerticalGroup(layout.createParallelGroup(org.jdesktop.layout.GroupLayout.LEADING).add(layout
                .createSequentialGroup().addContainerGap()
                .add(layout.createParallelGroup(org.jdesktop.layout.GroupLayout.BASELINE).add(jLabel2).add(jButton1)
                        .add(jTextField1, org.jdesktop.layout.GroupLayout.PREFERRED_SIZE,
                                org.jdesktop.layout.GroupLayout.DEFAULT_SIZE,
                                org.jdesktop.layout.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(org.jdesktop.layout.LayoutStyle.RELATED)
                .add(layout.createParallelGroup(org.jdesktop.layout.GroupLayout.LEADING)
                        .add(layout.createParallelGroup(org.jdesktop.layout.GroupLayout.BASELINE)
                                .add(jComboBox1, org.jdesktop.layout.GroupLayout.PREFERRED_SIZE,
                                        org.jdesktop.layout.GroupLayout.DEFAULT_SIZE,
                                        org.jdesktop.layout.GroupLayout.PREFERRED_SIZE)
                                .add(jLabel1))
                        .add(jButton2))
                .addPreferredGap(org.jdesktop.layout.LayoutStyle.RELATED)
                .add(layout.createParallelGroup(org.jdesktop.layout.GroupLayout.BASELINE)
                        .add(jTextField2, org.jdesktop.layout.GroupLayout.PREFERRED_SIZE,
                                org.jdesktop.layout.GroupLayout.DEFAULT_SIZE,
                                org.jdesktop.layout.GroupLayout.PREFERRED_SIZE)
                        .add(jLabel3))
                .addPreferredGap(org.jdesktop.layout.LayoutStyle.RELATED)
                .add(layout.createParallelGroup(org.jdesktop.layout.GroupLayout.BASELINE)
                        .add(jTextField3, org.jdesktop.layout.GroupLayout.PREFERRED_SIZE,
                                org.jdesktop.layout.GroupLayout.DEFAULT_SIZE,
                                org.jdesktop.layout.GroupLayout.PREFERRED_SIZE)
                        .add(jLabel4))
                .addContainerGap(org.jdesktop.layout.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)));

        pack();
        setLocationRelativeTo(null);
    }

    private void jTextField1KeyReleased(java.awt.event.KeyEvent evt) {

        if (evt.getKeyCode() == KeyEvent.VK_ENTER) {
            abschliessen();
        }
    }

    private void abschliessen() {
        varName = jTextField1.getText();
        datatype = jComboBox1.getSelectedIndex();

        String item = (String) jComboBox1.getSelectedItem();

        if (item.contains("1D_")) {
            arr_size1 = Integer.parseInt(jTextField2.getText());
        }

        if (item.contains("2D_")) {
            arr_size1 = Integer.parseInt(jTextField2.getText());
            arr_size2 = Integer.parseInt(jTextField3.getText());
        }

        result = true;
        dispose();
    }

    public static boolean isNumeric(String value) {
        try {
            int number = Integer.parseInt(value);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private void jButton1ActionPerformed(java.awt.event.ActionEvent evt) {
        String item = (String) jComboBox1.getSelectedItem();

        String size1 = jTextField2.getText();
        String size2 = jTextField3.getText();

        if (item.contains("1D_") && !isNumeric(size1)) {
            Tools.showMessage("Please Fill Size 1");
            return;
        }

        if (item.contains("2D_") && (!isNumeric(size1) || !isNumeric(size2))) {
            Tools.showMessage("Please Fill Size 1 and Size 2");
            return;
        }

        abschliessen();
    }

    private void jButton2ActionPerformed(java.awt.event.ActionEvent evt) {
        result = false;
        dispose();
    }

    private void jComboBox1ActionPerformed(java.awt.event.ActionEvent evt) {
        String item = (String) jComboBox1.getSelectedItem();

        jTextField2.setVisible(false);
        jLabel3.setVisible(false);

        jTextField3.setVisible(false);
        jLabel4.setVisible(false);

        if (item.contains("1D_")) {
            jTextField2.setVisible(true);
            jLabel3.setVisible(true);
        }

        if (item.contains("2D_")) {
            jTextField2.setVisible(true);
            jLabel3.setVisible(true);

            jTextField3.setVisible(true);
            jLabel4.setVisible(true);
        }
    }

    private void jTextField2ActionPerformed(java.awt.event.ActionEvent evt) {
        // TODO add your handling code here:
    }

    public static void executeAdd(java.awt.Frame parent) {
        DialogAddEditvariable frm = new DialogAddEditvariable(parent, true);
        frm.setTitle(java.util.ResourceBundle.getBundle("VisualLogic/DialogAddEditvariable").getString("ADD VARIABLE"));
        frm.jTextField1.setEnabled(true);
        frm.setVisible(true);
    }

    public static void executeEdit(java.awt.Frame parent, OpenVariable node) {
        DialogAddEditvariable frm = new DialogAddEditvariable(parent, true);
        frm.setTitle(
                java.util.ResourceBundle.getBundle("VisualLogic/DialogAddEditvariable").getString("EDIT VARIABLE"));
        frm.jTextField1.setText(node.name);
        frm.jComboBox1.setSelectedIndex(node.datatype);
        frm.jTextField1.setEnabled(false);
        frm.jTextField2.setText("" + node.size1);
        frm.jTextField3.setText("" + node.size2);
        frm.setVisible(true);
    }

    public static boolean result = false;
    public static String varName;
    public static int datatype;
    public static int arr_size1;
    public static int arr_size2;

    // Variables declaration - do not modify
    private javax.swing.JButton jButton1;
    private javax.swing.JButton jButton2;
    private javax.swing.JComboBox jComboBox1;
    private javax.swing.JLabel jLabel1;
    private javax.swing.JLabel jLabel2;
    private javax.swing.JLabel jLabel3;
    private javax.swing.JLabel jLabel4;
    private javax.swing.JTextField jTextField1;
    private javax.swing.JTextField jTextField2;
    private javax.swing.JTextField jTextField3;
    // End of variables declaration
}
