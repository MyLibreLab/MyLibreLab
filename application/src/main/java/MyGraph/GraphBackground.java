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

package MyGraph;

import java.awt.Color;
import java.awt.Graphics;

/**
 * @author Homer
 */
public class GraphBackground extends javax.swing.JPanel {
    private double stepX = 2;
    private double stepY = 2;

    public double minX = 0;
    public double maxX = 100;
    public double minY = 00;
    public double maxY = 100;

    private boolean backgroundTransparent = false;

    public int bufferLen = 600;

    public void setAutoScaleInterval(Integer Interval) {
        this.bufferLen = Interval;
    }

    public Integer getAutosCaleInterval() {
        return this.bufferLen;
    }

    public boolean getBackgroundTransparent() {
        return backgroundTransparent;
    }

    public void setBackgroundTransparent(boolean value) {
        backgroundTransparent = value;
    }

    /**
     * Creates new form GraphBackground
     */
    public GraphBackground() {
        initComponents();
        // setBackground(new Color(0,80,0));
        setBackground(Color.WHITE); // White Color
    }

    public void setStepXInProzent(double stepXInProzent) {
        stepX = ((double) getWidth() * stepXInProzent) / 100.0;
    }

    public void setStepYInProzent(double stepYInProzent) {
        stepY = ((double) getHeight() * stepYInProzent) / 100.0;
    }

    /**
     * Creates and arranges the components.
     */
    private void initComponents() {
        jLabel1 = new javax.swing.JLabel();

        setLayout(null);

        addMouseMotionListener(new java.awt.event.MouseMotionAdapter() {
            public void mouseMoved(java.awt.event.MouseEvent evt) {
                formMouseMoved(evt);
            }
        });

        jLabel1.setFont(new java.awt.Font("Arial", 0, 10));
        jLabel1.setForeground(new java.awt.Color(255, 255, 255));
        jLabel1.setPreferredSize(new java.awt.Dimension(0, 20));
        add(jLabel1);
        jLabel1.setBounds(10, 0, 0, 20);
    }

    private void formMouseMoved(java.awt.event.MouseEvent evt) {

    }

    // Variables declaration - do not modify
    public javax.swing.JLabel jLabel1;
    // End of variables declaration

    // public Color colorGrid= new Color(0,120,0);
    public Color colorGrid = new Color(200, 200, 200);
    // public Color colorSubGrid= new Color(0,90,0);
    public Color colorSubGrid = new Color(240, 240, 240);

    protected void paintComponent(Graphics g) {
        super.paintComponent(g);

        if (!backgroundTransparent) {
            g.setColor(getBackground());
            g.fillRect(0, 0, getWidth(), getHeight());

            double step = (stepX * 20) / 100;
            double step2 = (stepY * 20) / 100;

            g.setColor(colorSubGrid);
            for (double v = 0; v < (double) getWidth(); v += stepX) {
                for (double c = 0; c < stepX; c += step) {
                    g.drawLine((int) (v + c), 0, (int) (v + c), getHeight());
                }
            }

            for (double v = 0; v < (double) getHeight(); v += stepY) {
                for (double c = 0; c < stepY; c += step2) {
                    g.drawLine(0, (int) (v + c), getWidth(), (int) (v + c));
                }
            }

            g.setColor(colorGrid);
            for (double v = 0; v < (double) getWidth(); v += stepX) {
                g.drawLine((int) v, 0, (int) v, getHeight());
            }

            for (double v = 0; v < (double) getHeight(); v += stepY) {
                g.drawLine(0, (int) v, getWidth(), (int) v);
            }
        }
    }
}
