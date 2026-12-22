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

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;

import javax.swing.JFileChooser;

import org.tinylog.Logger;

import com.github.mylibrelab.project.Project;
import com.github.mylibrelab.project.VirtualMachine;

/**
 * @author Salafia
 */
public class DialogDistributionAssistent extends javax.swing.JDialog {

    private final String projectPath;

    /**
     * Creates new form DialogDistributionAssistent
     */
    public DialogDistributionAssistent(java.awt.Frame parent, boolean modal, String projectPath, String driverPath) {
        super(parent, modal);
        initComponents();

        this.projectPath = projectPath;

        java.awt.Dimension screenSize = java.awt.Toolkit.getDefaultToolkit().getScreenSize();
        setLocation((screenSize.width - getWidth()) / 2, (screenSize.height - getHeight()) / 2);

        try {
            listAllVMs(Project.load(Path.of(projectPath)));
        } catch (IOException ex) {
            Logger.error(ex);
            Tools.showMessage(parent, ex.toString());
        }

        jTextField1.setText(new File(projectPath).getAbsolutePath());

        jTextField2.setText(new File(projectPath).getName());

        make();
    }

    private void listAllVMs(Project project) throws IOException {
        jComboBox1.removeAllItems();
        jComboBox1.addItem("");
        for (VirtualMachine vm : project.getVirtualMachines()) {
            jComboBox1.addItem(vm.getName());
        }
        project.getMainVm().ifPresent(vm -> jComboBox1.setSelectedItem(vm.getName()));
    }

    /**
     * Creates and arranges the components.
     */
    private void initComponents() {

        jButton3 = new javax.swing.JButton();
        jButton4 = new javax.swing.JButton();
        jLabel1 = new javax.swing.JLabel();
        jComboBox1 = new javax.swing.JComboBox();
        jLabel2 = new javax.swing.JLabel();
        jTextField1 = new javax.swing.JTextField();
        jButton5 = new javax.swing.JButton();
        jLabel3 = new javax.swing.JLabel();
        jTextField2 = new javax.swing.JTextField();
        jTextField3 = new javax.swing.JTextField();
        jLabel4 = new javax.swing.JLabel();
        jLabel5 = new javax.swing.JLabel();
        jTextField4 = new javax.swing.JTextField();

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        java.util.ResourceBundle bundle =
                java.util.ResourceBundle.getBundle("VisualLogic/DialogDistributionAssistent"); // NOI18N
        setTitle(bundle.getString("DISTRIBUTION ASSISTENT")); // NOI18N
        addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseReleased(java.awt.event.MouseEvent evt) {
                formMouseReleased(evt);
            }
        });

        jButton3.setText(bundle.getString("CANCEL")); // NOI18N
        jButton3.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton3ActionPerformed(evt);
            }
        });

        jButton4.setText(bundle.getString("CREATE DISTRIBUTION")); // NOI18N
        jButton4.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton4ActionPerformed(evt);
            }
        });

        jLabel1.setText(bundle.getString("MAIN_VM")); // NOI18N

        jLabel2.setText(bundle.getString("DEST_LOCATION")); // NOI18N

        jTextField1.setText(bundle.getString("JTEXTFIELD1")); // NOI18N
        jTextField1.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseReleased(java.awt.event.MouseEvent evt) {
                jTextField1MouseReleased(evt);
            }
        });
        jTextField1.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyReleased(java.awt.event.KeyEvent evt) {
                jTextField1KeyReleased(evt);
            }
        });

        jButton5.setText(bundle.getString("BROWSE")); // NOI18N
        jButton5.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton5ActionPerformed(evt);
            }
        });

        jLabel3.setText(bundle.getString("PROJECT_NAME")); // NOI18N

        jTextField2.setEditable(false);
        jTextField2.setText(bundle.getString("JTEXTFIELD2")); // NOI18N

        jTextField3.setEditable(false);
        jTextField3.setText(bundle.getString("JTEXTFIELD3")); // NOI18N

        jLabel4.setText(bundle.getString("DEST_PATH")); // NOI18N

        jLabel5.setText(bundle.getString("DEST_NAME")); // NOI18N

        jTextField4.setText(bundle.getString("DISTRIBUTION1")); // NOI18N
        jTextField4.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseReleased(java.awt.event.MouseEvent evt) {
                jTextField4MouseReleased(evt);
            }
        });
        jTextField4.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyReleased(java.awt.event.KeyEvent evt) {
                jTextField4KeyReleased(evt);
            }
        });

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                .addGroup(layout.createSequentialGroup().addContainerGap()
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                .addGroup(javax.swing.GroupLayout.Alignment.TRAILING,
                                        layout.createSequentialGroup().addComponent(jButton4)
                                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                                .addComponent(jButton3).addContainerGap())
                                .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                                .addGroup(layout.createSequentialGroup().addGroup(layout
                                                        .createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING,
                                                                false)
                                                        .addComponent(jLabel1, javax.swing.GroupLayout.DEFAULT_SIZE,
                                                                javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                                        .addComponent(jLabel3, javax.swing.GroupLayout.DEFAULT_SIZE, 87,
                                                                Short.MAX_VALUE))
                                                        .addPreferredGap(
                                                                javax.swing.LayoutStyle.ComponentPlacement.RELATED,
                                                                javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                                                .addComponent(jLabel5, javax.swing.GroupLayout.DEFAULT_SIZE, 105,
                                                        Short.MAX_VALUE)
                                                .addComponent(
                                                        jLabel2, javax.swing.GroupLayout.DEFAULT_SIZE, 105,
                                                        Short.MAX_VALUE))
                                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                                .addGroup(javax.swing.GroupLayout.Alignment.TRAILING,
                                                        layout.createSequentialGroup().addGroup(layout
                                                                .createParallelGroup(
                                                                        javax.swing.GroupLayout.Alignment.TRAILING)
                                                                .addComponent(jTextField3)
                                                                .addGroup(layout.createSequentialGroup()
                                                                        .addComponent(jTextField1)
                                                                        .addPreferredGap(
                                                                                javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                                                        .addComponent(jButton5,
                                                                                javax.swing.GroupLayout.PREFERRED_SIZE,
                                                                                81,
                                                                                javax.swing.GroupLayout.PREFERRED_SIZE)))
                                                                .addGap(13, 13, 13))
                                                .addGroup(javax.swing.GroupLayout.Alignment.TRAILING,
                                                        layout.createSequentialGroup().addComponent(jTextField2)
                                                                .addContainerGap())
                                                .addGroup(javax.swing.GroupLayout.Alignment.TRAILING,
                                                        layout.createSequentialGroup()
                                                                .addComponent(jComboBox1,
                                                                        javax.swing.GroupLayout.PREFERRED_SIZE, 467,
                                                                        javax.swing.GroupLayout.PREFERRED_SIZE)
                                                                .addContainerGap())
                                                .addGroup(layout.createSequentialGroup()
                                                        .addComponent(jTextField4,
                                                                javax.swing.GroupLayout.PREFERRED_SIZE, 206,
                                                                javax.swing.GroupLayout.PREFERRED_SIZE)
                                                        .addContainerGap())))
                                .addGroup(layout
                                        .createSequentialGroup().addComponent(jLabel4,
                                                javax.swing.GroupLayout.DEFAULT_SIZE, 101, Short.MAX_VALUE)
                                        .addGap(481, 481, 481)))));
        layout.setVerticalGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                .addGroup(layout.createSequentialGroup().addContainerGap()
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                .addComponent(jLabel3).addComponent(jTextField2, javax.swing.GroupLayout.PREFERRED_SIZE,
                                        javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                .addComponent(jLabel1).addComponent(jComboBox1, javax.swing.GroupLayout.PREFERRED_SIZE,
                                        javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                .addComponent(jLabel5).addComponent(jTextField4, javax.swing.GroupLayout.PREFERRED_SIZE,
                                        javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                .addComponent(jLabel2).addComponent(jTextField1, javax.swing.GroupLayout.PREFERRED_SIZE,
                                        javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addComponent(jButton5))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                .addComponent(jLabel4).addComponent(jTextField3, javax.swing.GroupLayout.PREFERRED_SIZE,
                                        javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 27, Short.MAX_VALUE)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                .addComponent(jButton3).addComponent(jButton4))
                        .addContainerGap()));

        pack();
    }

    private void jTextField1KeyReleased(java.awt.event.KeyEvent evt) {
        make();
    }

    private void jTextField4KeyReleased(java.awt.event.KeyEvent evt) {
        make();
    }

    private void formMouseReleased(java.awt.event.MouseEvent evt) {

    }

    private void jTextField4MouseReleased(java.awt.event.MouseEvent evt) {

    }

    private void jButton5ActionPerformed(java.awt.event.ActionEvent evt) {
        JFileChooser chooser = new JFileChooser();

        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        OnlyDirectoryFilter filter = new OnlyDirectoryFilter();
        chooser.setFileFilter(filter);

        chooser.setDialogTitle(java.util.ResourceBundle.getBundle("VisualLogic/DialogDistributionAssistent")
                .getString("BROWSE..."));
        chooser.setDialogType(JFileChooser.DIRECTORIES_ONLY);

        chooser.setCurrentDirectory(new File("."));

        // OnlyDirectoryFilter filter= new OnlyDirectoryFilter();
        // chooser.setFileFilter(filter);

        int value = chooser.showSaveDialog(this);

        if (value == JFileChooser.APPROVE_OPTION) {

            File file = chooser.getSelectedFile();
            jTextField1.setText(file.getPath());
            make();
        }
    }

    private void jTextField1MouseReleased(java.awt.event.MouseEvent evt) {
        make();
    }

    private void make() {

        jTextField3.setText(jTextField1.getText() + File.separator + jTextField4.getText());
    }

    private void jButton3ActionPerformed(java.awt.event.ActionEvent evt) {
        result = false;
        dispose();
    }

    private void jButton4ActionPerformed(java.awt.event.ActionEvent evt) {

        if (jComboBox1.getSelectedItem() == null || ((String) jComboBox1.getSelectedItem()).length() == 0) {
            Tools.showMessage(this, java.util.ResourceBundle.getBundle("VisualLogic/DialogDistributionAssistent")
                    .getString("PLEASE SELECT A MAIN VM."));
            return;
        }

        mainVM = (String) jComboBox1.getSelectedItem();
        destPath = jTextField1.getText() + "/" + jTextField4.getText();

        result = true;
        dispose();
    }

    public static boolean result = false;
    public static String mainVM;
    public static String destPath;

    // Variables declaration - do not modify
    private javax.swing.JButton jButton3;
    private javax.swing.JButton jButton4;
    private javax.swing.JButton jButton5;
    private javax.swing.JComboBox jComboBox1;
    private javax.swing.JLabel jLabel1;
    private javax.swing.JLabel jLabel2;
    private javax.swing.JLabel jLabel3;
    private javax.swing.JLabel jLabel4;
    private javax.swing.JLabel jLabel5;
    private javax.swing.JTextField jTextField1;
    private javax.swing.JTextField jTextField2;
    private javax.swing.JTextField jTextField3;
    private javax.swing.JTextField jTextField4;
    // End of variables declaration
}
