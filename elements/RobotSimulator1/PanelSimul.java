//*****************************************************************************
//* The floor on which the robot of the RobotCanvas elements drives.          *
//*                                                                           *
//* Only compiled classes of this file were delivered, in                     *
//* RobotSimulatorI.jar. This source is rebuilt from them.                    *
//*                                                                           *
//* Based on MyOpenLab by Carmelo Salafia, http://www.myopenlab.de            *
//*                                                                           *
//* This program is free software: you can redistribute it and/or modify      *
//* it under the terms of the GNU General Public License as published by      *
//* the Free Software Foundation, either version 3 of the License, or         *
//* (at your option) any later version.                                       *
//* http://www.gnu.org/licenses/                                              *
//*                                                                           *
//* This program is distributed in the hope that it will be useful,           *
//* but WITHOUT ANY WARRANTY; without even the implied warranty of            *
//* MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the              *
//* GNU General Public License for more details.                              *
//*****************************************************************************

package RobotSimulator1;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.EventQueue;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Point;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.Stroke;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.awt.image.BufferedImage;
import java.util.ArrayList;

import javax.swing.ImageIcon;
import javax.swing.JPanel;
import javax.swing.Timer;

import org.jdesktop.layout.GroupLayout;

public class PanelSimul extends JPanel
{
  public Timer timer;
  private boolean goForward = false;
  private boolean goBack = false;
  public double alpha = 0;
  public double oldAlpha = 0;
  private double counter = 0;
  private double oldX;
  private double oldY;
  private double myOldX;
  private double myOldY;
  private double myOldAlpha;
  private double oldoldX;
  private double oldoldY;
  private Image image;
  private BufferedImage canvas;
  private Graphics canvasG;
  private RobotSensorIF owner;
  private Polygon poly;
  private int delay = 0;
  private boolean recording = false;
  private boolean isMoving = false;
  private Stroke strockeWand = new BasicStroke(10.0f);
  private Stroke strockeCollisionsAbfrage = new BasicStroke(5.0f);
  private Stroke strockeStandard = new BasicStroke(1.0f);
  private boolean gotoActive = false;
  private int oldP0;
  private int oldP1;
  private int oldP2;
  private Color backColor = Color.WHITE;
  private double gotoX;
  private double gotoY;
  private int greiferXa;
  private int greiferYa;
  private int greiferXb;
  private int greiferYb;
  private int greiferXc;
  private int greiferYc;
  private int greiferXd;
  private int greiferYd;
  private int pickableObjectIndex = -1;
  private boolean open = true;
  private ArrayList<ImageX> imageList = new ArrayList<>();
  private ArrayList<Point> pickableObject = new ArrayList<>();
  private ArrayList<Point> weg = new ArrayList<>();
  private boolean drawLine = false;
  public boolean gridVisible = true;
  public Color gridColor = Color.LIGHT_GRAY;
  public int gridDX = 20;
  public int gridDY = 20;

  public void setGridVisible(boolean value)
  {
    gridVisible = value;
    updateUI();
  }

  public void setGridColor(Color color)
  {
    gridColor = color;
    updateUI();
  }

  public void setGridDX(int dx)
  {
    gridDX = dx;
    updateUI();
  }

  public void setGridDY(int dy)
  {
    gridDY = dy;
    updateUI();
  }

  public void clearImages()
  {
    imageList.clear();
    updateUI();
  }

  public void setBackgroundColor(Color color)
  {
    backColor = color;
    updateUI();
  }

  public void clearWeg()
  {
    weg.clear();
  }

  public void setDrawLine(boolean value)
  {
    drawLine = value;
  }

  public void addImage(Image image, int x, int y)
  {
    if (image != null)
    {
      ImageX img = new ImageX();
      img.image = image;
      img.p = new Point(x, y);
      imageList.add(img);
    }
  }

  public void setRobotImage(Image image)
  {
    this.image = image;
  }

  public void setRecordWay(boolean value)
  {
    recording = value;
  }

  public void clearPickableObjects()
  {
    pickableObject.clear();
  }

  public void addPickableObject(int x, int y)
  {
    pickableObject.add(new Point(x, y));
  }

  public PanelSimul(RobotSensorIF owner)
  {
    initComponents();

    this.owner = owner;

    ImageIcon icon = new ImageIcon(getClass().getResource("Mouse.png"));

    image = icon.getImage();

    canvas = new BufferedImage(500, 500, BufferedImage.TYPE_INT_ARGB);

    canvasG = canvas.createGraphics();

    oldX = 50.0;
    oldY = 50.0;
    oldoldX = oldX;
    oldoldY = oldY;

    alpha = 0.0;

    timer = new Timer(delay + 1, new ActionListener()
    {
      @Override
      public void actionPerformed(ActionEvent evt)
      {
        handle();
      }
    });

    handle();
  }

  public void handleMoving()
  {
    if (goForward || goBack || oldAlpha != alpha)
    {
      oldAlpha = alpha;
      if (!isMoving)
      {
        owner.robotMoving(true);
        isMoving = true;
      }
    }
    else if (isMoving == true)
    {
      owner.robotMoving(false);
      isMoving = false;
    }
  }

  /** One step of the simulation. */
  public void handle()
  {
    handleMoving();

    draw(canvasG);
    int width = canvas.getWidth();
    int height = canvas.getHeight();

    boolean changed = false;

    if (gotoActive)
    {
      if (Math.abs(gotoX - oldX) <= 1 && Math.abs(gotoY - oldY) <= 1)
      {
        stop();
      }
    }

    if (pickableObjectIndex > -1)
    {
      Point p = pickableObject.get(pickableObjectIndex);

      int xx1 = (int) (oldX + 35.0 * Math.sin(alpha));
      int yy1 = (int) (oldY + 35.0 * Math.cos(alpha));

      p.x = xx1;
      p.y = yy1;
    }

    double grad = Math.toDegrees(alpha);

    int radius = image.getWidth(this) / 2;

    for (double a = 0; a < 2 * Math.PI; a += 0.3)
    {
      int dist = getSensorDistance((int) oldX, (int) oldY, a, radius + 5, radius + 3 + 5);

      if (dist > radius + 3 && dist < radius + 3 + 5)
      {
        double a2 = Math.PI - a;
        double grad2 = Math.toDegrees(a2);

        oldX = oldoldX;
        oldY = oldoldY;
        break;
      }
    }

    double gg = 0.4;
    int p0 = getSensorDistance((int) oldX, (int) oldY, alpha + gg, 30, 80);
    int p1 = getSensorDistance((int) oldX, (int) oldY, alpha, 30, 80);
    int p2 = getSensorDistance((int) oldX, (int) oldY, alpha - gg, 30, 80);

    if (owner != null)
    {
      if (p0 != oldP0)
      {
        oldP0 = p0;
        owner.robotSensor0Changed(p0);
        changed = true;
      }
      if (p1 != oldP1)
      {
        oldP1 = p1;
        owner.robotSensor1Changed(p1);
        changed = true;
      }
      if (p2 != oldP2)
      {
        oldP2 = p2;
        owner.robotSensor2Changed(p2);
      }
    }

    if (oldX != myOldX || oldY != myOldY || alpha != myOldAlpha)
    {
      double degrees = Math.toDegrees(alpha);
      if (owner != null) owner.robotPositionChanged((int) oldX, (int) oldY, degrees);

      weg.add(new Point((int) oldX, (int) oldY));

      myOldX = oldX;
      myOldY = oldY;
      myOldAlpha = alpha;
    }

    int bodyRadius = image.getWidth(this) / 2 + 5;

    int xa = (int) oldX;
    int xb = (int) oldY;

    Graphics2D g2 = (Graphics2D) canvasG;

    g2.setColor(new Color(255, 0, 0, 30));
    g2.setStroke(strockeCollisionsAbfrage);
    g2.drawOval(xa - bodyRadius, xb - bodyRadius, bodyRadius * 2 + 1, bodyRadius * 2 + 1);
    g2.setStroke(strockeStandard);

    g2.setColor(new Color(255, 100, 100, 40));

    drawSensor2(g2, (int) oldX, (int) oldY, alpha, 30, 80);
    drawSensor2(g2, (int) oldX, (int) oldY, alpha - 0.4, 30, 80);
    drawSensor2(g2, (int) oldX, (int) oldY, alpha + 0.4, 30, 80);

    drawGreifer(g2);

    EventQueue.invokeLater(new Runnable()
    {
      @Override
      public void run()
      {
        updateUI();
      }
    });
  }

  public void gotoCoordinated(double x, double y)
  {
    if (Math.abs(x - oldX) > 1 || Math.abs(y - oldY) > 1)
    {
      double dx = x - oldX;
      double dy = y - oldY;

      double newAlpha = 0.0;

      if (dx > 0 && y > 0)
      {
        newAlpha = -Math.atan(dy / dx);
        alpha = Math.PI / 2 + newAlpha;
      }

      if (dx < 0 && y > 0)
      {
        newAlpha = -Math.atan(dy / dx);
        alpha = 3 * Math.PI / 2 + newAlpha;
      }

      stop();

      goForward();

      gotoActive = true;
    }
    gotoX = x;
    gotoY = y;
  }

  public void setDelay(int delay)
  {
    this.delay = delay;
    timer.setDelay(delay + 1);
  }

  public void setPosition(double x, double y)
  {
    stop();

    oldX = x;
    oldY = y;
    oldoldX = oldX;
    oldoldY = oldY;
  }

  public void startProcess()
  {
    ImageIcon icon = new ImageIcon(getClass().getResource("Mouse.png"));
    image = icon.getImage();
    oldX = 50.0;
    oldY = 50.0;
    oldoldX = oldX;
    oldoldY = oldY;

    alpha = 0.0;
    weg.clear();
    imageList.clear();
    pickableObject.clear();
    timer.start();
  }

  public void endProcess()
  {
    timer.stop();
  }

  public RGBColor getPixel(int x, int y)
  {
    if (x >= 0 && y >= 0 && x <= canvas.getWidth() - 1 && y <= canvas.getHeight() - 1)
    {
      int pixel = canvas.getRGB(x, y);

      RGBColor col = new RGBColor();
      col.alpha = (pixel >> 24) & 0xff;
      col.red = (pixel >> 16) & 0xff;
      col.green = (pixel >> 8) & 0xff;
      col.blue = pixel & 0xff;

      return col;
    }
    RGBColor col = new RGBColor();
    col.red = 0;
    col.green = 0;
    col.blue = 0;
    return col;
  }

  public void goForward()
  {
    gotoActive = false;
    goForward = true;
    goBack = false;
  }

  /** Opens or closes the gripper. Closing it picks up the object between its arms. */
  public void setGreiferStatus(boolean open)
  {
    gotoActive = false;

    if (!goForward && !goBack)
    {
      this.open = open;

      if (poly != null && !open)
      {
        Point p;
        for (int i = 0; i < pickableObject.size(); i++)
        {
          p = pickableObject.get(i);

          if (poly.contains(p.x, p.y))
          {
            pickableObjectIndex = i;
            break;
          }
        }
      }
      else
      {
        pickableObjectIndex = -1;
      }
      updateUI();
    }
  }

  public boolean getGreiferStatus()
  {
    return open;
  }

  public void goBack()
  {
    goBack = true;
    goForward = false;
    gotoActive = false;
  }

  public void stop()
  {
    gotoActive = false;
    goForward = false;
    goBack = false;
  }

  public void rotateLeft(double angle)
  {
    alpha += angle;
  }

  public void setAngle(double angle)
  {
    gotoActive = false;
    alpha = Math.toRadians(angle);
  }

  public void rotateRight(double angle)
  {
    alpha -= angle;
  }

  public void drawHindernisse(Graphics2D g)
  {
    ImageX img;
    for (int i = 0; i < imageList.size(); i++)
    {
      img = imageList.get(i);
      g.drawImage(img.image, img.p.x, img.p.y, null);
    }
  }

  public void correctRanges()
  {
    if (oldX < 0)
    {
      oldX = 0;
    }
    if (oldY < 0)
    {
      oldY = 0;
    }
    if (oldX > canvas.getWidth())
    {
      oldX = canvas.getWidth();
    }
    if (oldY > canvas.getHeight())
    {
      oldY = canvas.getHeight();
    }
  }

  public void drawPickableObjects(Graphics2D g)
  {
    g.setColor(Color.BLACK);
    Point p;
    for (int i = 0; i < pickableObject.size(); i++)
    {
      p = pickableObject.get(i);
      int d = 4;
      g.fillOval(p.x - d, p.y - d, d * 2, d * 2);
    }
  }

  private void drawGrid(Graphics g, int dx, int dy)
  {
    int x;
    int y;
    int w = getWidth();
    int h = getHeight();

    g.setColor(gridColor);
    for (y = 0; y < h; y += dy)
    {
      g.drawLine(0, y, w, y);
    }
    for (x = 0; x < w; x += dx)
    {
      g.drawLine(x, 0, x, h);
    }
  }

  public void draw(Graphics g)
  {
    Graphics2D g2 = (Graphics2D) g;

    g2.setColor(backColor);
    g2.fillRect(0, 0, canvas.getWidth(), canvas.getHeight());

    if (gridVisible)
    {
      drawGrid(g, gridDX, gridDY);
    }

    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);

    drawHindernisse(g2);

    drawPickableObjects(g2);

    if (goForward)
    {
      double x = oldX + 2.0 * Math.sin(alpha);
      double y = oldY + 2.0 * Math.cos(alpha);

      oldoldX = oldX;
      oldoldY = oldY;
      oldX = x;
      oldY = y;
    }
    else if (goBack)
    {
      double x = oldX + 2.0 * Math.sin(alpha - 3.14);
      double y = oldY + 2.0 * Math.cos(alpha - 3.14);
      oldoldX = oldX;
      oldoldY = oldY;
      oldX = x;
      oldY = y;
    }

    correctRanges();

    drawRobot(g2, oldX, oldY);

    drawDirection(g2, (int) oldX, (int) oldY);
  }

  public void drawGreifer(Graphics2D g2)
  {
    g2.setColor(Color.BLACK);

    int w2 = image.getWidth(this) / 2;
    int h2 = image.getHeight(this) / 2;

    double winkel = 0.6;
    double xxxx = 0.28;

    if (open)
    {
      winkel = 0.6;
      xxxx = 0.28;
    }
    else
    {
      winkel = 0.3;
      xxxx = 0.15;
    }

    int xa = (int) (oldX + h2 * Math.sin(alpha - winkel));
    int ya = (int) (oldY + h2 * Math.cos(alpha - winkel));

    int xb = (int) (oldX + h2 * Math.sin(alpha + winkel));
    int yb = (int) (oldY + h2 * Math.cos(alpha + winkel));

    int xc = (int) (oldX + (h2 + 15) * Math.sin(alpha + winkel - xxxx));
    int yc = (int) (oldY + (h2 + 15) * Math.cos(alpha + winkel - xxxx));

    int xd = (int) (oldX + (h2 + 15) * Math.sin(alpha - winkel + xxxx));
    int yd = (int) (oldY + (h2 + 15) * Math.cos(alpha - winkel + xxxx));

    g2.setStroke(strockeCollisionsAbfrage);
    g2.drawLine(xa, ya, xd, yd);
    g2.drawLine(xb, yb, xc, yc);

    greiferXa = xa;
    greiferYa = ya;
    greiferXb = xb;
    greiferYb = yb;

    greiferXc = xc;
    greiferYc = yc;
    greiferXd = xd;
    greiferYd = yd;

    g2.setStroke(strockeStandard);

    poly = new Polygon();
    poly.addPoint(xa, ya);
    poly.addPoint(xb, yb);
    poly.addPoint(xc, yc);
    poly.addPoint(xd, yd);
  }

  public void drawDirection(Graphics2D g2, int mx, int my)
  {
    double vecLen = 20.0;
    double procent = vecLen * 25.0 / 100.0;

    double dd = 0.0;

    if (goBack) dd = -Math.PI;

    double x1 = vecLen * Math.sin(alpha + dd);
    double y1 = vecLen * Math.cos(alpha + dd);

    double x2 = (vecLen - procent) * Math.sin(alpha + dd - 0.3);
    double y2 = (vecLen - procent) * Math.cos(alpha + dd - 0.3);
    double x3 = (vecLen - procent) * Math.sin(alpha + dd + 0.3);
    double y3 = (vecLen - procent) * Math.cos(alpha + dd + 0.3);

    int xx = (int) (mx + x1);
    int yy = (int) (my + y1);
    g2.setColor(Color.ORANGE);

    g2.drawLine(mx, my, xx, yy);

    g2.drawLine(xx, yy, (int) (mx + x2), (int) (my + y2));
    g2.drawLine(xx, yy, (int) (mx + x3), (int) (my + y3));
  }

  public void drawRobot(Graphics2D g2, double x, double y)
  {
    int w2 = image.getWidth(this) / 2;
    int h2 = image.getHeight(this) / 2;

    Graphics2D gx = (Graphics2D) g2.create();
    gx.translate(x, y);
    gx.rotate(-alpha);
    gx.drawImage(image, -w2, -h2, this);
    gx.translate(-x, -y);
    gx.rotate(alpha);
    gx.dispose();
  }

  public void drawSensor(Graphics2D g2, int mx, int my, double alpha, int startDistance, int maxDistance)
  {
    int x1;
    int y1;
    int startX = mx;
    int startY = my;

    for (double c = 0; c < maxDistance; c++)
    {
      x1 = (int) (startX + c * Math.sin(alpha));
      y1 = (int) (startY + c * Math.cos(alpha));

      if (c > startDistance)
      {
        g2.drawLine(x1, y1, x1, y1);
      }
    }
  }

  public void drawSensor2(Graphics2D g2, int mx, int my, double alpha, int startDistance, int maxDistance)
  {
    int startX = mx;
    int startY = my;

    int x1 = (int) (startX + startDistance * Math.sin(alpha));
    int y1 = (int) (startY + startDistance * Math.cos(alpha));

    int x2 = (int) (startX + maxDistance * Math.sin(alpha));
    int y2 = (int) (startY + maxDistance * Math.cos(alpha));

    g2.drawLine(x1, y1, x2, y2);
  }

  /** The distance to the next black pixel in this direction, or -1. */
  public int getSensorDistance(int mx, int my, double alpha, int startDistance, int endDistance)
  {
    int x1;
    int y1;
    int startX = mx;
    int startY = my;

    for (double c = 0; c < endDistance; c++)
    {
      double dd = 0.0;

      x1 = (int) (startX + c * Math.sin(alpha + dd));
      y1 = (int) (startY + c * Math.cos(alpha + dd));

      if (c > startDistance)
      {
        RGBColor color = getPixel(x1, y1);
        if (color.red == 0 && color.green == 0 && color.blue == 0)
        {
          return (int) c;
        }
      }
    }

    return -1;
  }

  public void drawWeg(Graphics2D g)
  {
    if (drawLine)
    {
      Point p;

      Polygon polygon = new Polygon();
      for (int i = 0; i < weg.size(); i++)
      {
        p = weg.get(i);
        polygon.addPoint(p.x, p.y);
      }

      g.setColor(Color.GRAY);
      g.drawPolyline(polygon.xpoints, polygon.ypoints, polygon.npoints);
    }
  }

  @Override
  public void paintComponent(Graphics g)
  {
    super.paintComponent(g);

    Graphics2D g2 = (Graphics2D) g;
    g.drawImage(canvas, 0, 0, null);

    drawWeg(g2);

    g2.setStroke(strockeWand);
    g.setColor(Color.DARK_GRAY);
    g.drawRect(0, 0, getWidth() - 1, getHeight() - 1);
  }

  private void initComponents()
  {
    setBackground(new Color(255, 255, 255));
    addComponentListener(new ComponentAdapter()
    {
      @Override
      public void componentResized(ComponentEvent evt)
      {
        formComponentResized(evt);
      }
    });
    addMouseMotionListener(new MouseMotionAdapter()
    {
      @Override
      public void mouseMoved(MouseEvent evt)
      {
        formMouseMoved(evt);
      }
    });
    addMouseListener(new MouseAdapter()
    {
      @Override
      public void mousePressed(MouseEvent evt)
      {
        formMousePressed(evt);
      }
    });

    GroupLayout layout = new GroupLayout(this);
    this.setLayout(layout);
    layout.setHorizontalGroup(
      layout.createParallelGroup(GroupLayout.LEADING)
        .add(0, 400, Short.MAX_VALUE)
    );
    layout.setVerticalGroup(
      layout.createParallelGroup(GroupLayout.LEADING)
        .add(0, 300, Short.MAX_VALUE)
    );
  }

  private void formMousePressed(MouseEvent evt)
  {
    int x = evt.getX();
    int y = evt.getY();

    gotoCoordinated(x, y);
  }

  private void formComponentResized(ComponentEvent evt)
  {
    canvas = new BufferedImage(getWidth(), getHeight(), BufferedImage.TYPE_INT_ARGB);

    canvasG = canvas.createGraphics();

    handle();
    updateUI();
  }

  private void formMouseMoved(MouseEvent evt)
  {
  }
}

class RGBColor
{
  int alpha;
  int red;
  int green;
  int blue;
}

class ImageX
{
  Image image;
  Point p;
}
