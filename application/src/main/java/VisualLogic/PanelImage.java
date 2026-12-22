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

import java.awt.Image;
import java.awt.Toolkit;

/**
 * @author Homer
 */
public class PanelImage extends javax.swing.JFrame {

    private final Image image = null;

    /**
     * Creates new form PanelImage
     */
    public PanelImage(String imageFilename) {
        initComponents();

        Image iconImage = Toolkit.getDefaultToolkit().getImage(imageFilename);
    }

    public void paintComponent(java.awt.Graphics g) {
        super.paintComponents(g);
        g.drawImage(image, 0, 0, null);
    }

    /**
     * Creates and arranges the components.
     */
    private void initComponents() {

        setDefaultCloseOperation(javax.swing.WindowConstants.EXIT_ON_CLOSE);
        pack();
    }

    // Variables declaration - do not modify
    // End of variables declaration
}
