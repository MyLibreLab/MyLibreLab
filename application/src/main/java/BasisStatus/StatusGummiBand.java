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

package BasisStatus;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;

import javax.swing.UIManager;

import VisualLogic.VMObject;

/**
 * @author Homer
 */
public class StatusGummiBand implements StatusBasisIF {

    private static final int FILL_ALPHA = 40;

    private final VMObject vmObject;
    private final int startX;
    private final int startY;
    private Rectangle area = new Rectangle();

    /**
     * Creates a new instance of GummiBand
     */

    public StatusGummiBand(VMObject vmObject, int startX, int startY) {
        this.vmObject = vmObject;
        this.startX = startX;
        this.startY = startY;
    }

    public void mouseDblClick(MouseEvent e) {

    }

    public void finalize() {}

    public void elementPinMousePressed(MouseEvent e, int elementID, int pin) {}

    public void elementPinMouseReleased(MouseEvent e, int elementID, int pin) {

    }

    public void elementPinMouseMoved(MouseEvent e, int elementID, int pin) {

    }

    public void processKeyEvent(KeyEvent ke) {

    }

    private static Rectangle rectangle(int x1, int y1, int x2, int y2) {
        return new Rectangle(Math.min(x1, x2), Math.min(y1, y2), Math.abs(x2 - x1), Math.abs(y2 - y1));
    }

    private void repaint(Rectangle area) {
        vmObject.repaint(area.x - 1, area.y - 1, area.width + 3, area.height + 3);
    }

    public void mouseDragged(MouseEvent e) {
        repaint(area);
        area = rectangle(startX, startY, e.getX(), e.getY());
        repaint(area);
    }

    /*
     * wurde aus ein PolyLine Punkt gedrueckt
     **/
    public void mousePressed(MouseEvent e) {

    }

    public void mouseReleased(MouseEvent e) {
        area = rectangle(startX, startY, e.getX(), e.getY());
        vmObject.markAllinRect(area.x, area.y, area.x + area.width, area.y + area.height);
        vmObject.repaint();
        vmObject.setModusIdle();
    }

    public void mouseClicked(MouseEvent e) {

    }

    public void mouseEntered(MouseEvent e) {

    }

    public void mouseExited(MouseEvent e) {

    }

    public void mouseMoved(MouseEvent e) {

    }

    /** The band is painted by {@link #drawOnTop}, otherwise it would be hidden by the elements. */
    public void draw(Graphics g) {}

    public void drawOnTop(Graphics g) {
        Color color = UIManager.getColor("Component.focusColor");
        if (color == null) {
            color = Color.BLUE;
        }
        g.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), FILL_ALPHA));
        g.fillRect(area.x, area.y, area.width, area.height);
        g.setColor(new Color(color.getRGB()));
        g.drawRect(area.x, area.y, area.width, area.height);
    }
}
