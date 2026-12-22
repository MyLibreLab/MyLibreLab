import static tools.Scene3D.allow;
import static tools.Scene3D.group;
import static tools.Scene3D.translation;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JSlider;
import javax.swing.SwingUtilities;

import org.jogamp.java3d.AmbientLight;
import org.jogamp.java3d.Appearance;
import org.jogamp.java3d.BoundingSphere;
import org.jogamp.java3d.BranchGroup;
import org.jogamp.java3d.DirectionalLight;
import org.jogamp.java3d.GeometryArray;
import org.jogamp.java3d.Group;
import org.jogamp.java3d.PickInfo;
import org.jogamp.java3d.PickRay;
import org.jogamp.java3d.QuadArray;
import org.jogamp.java3d.Shape3D;
import org.jogamp.java3d.Transform3D;
import org.jogamp.java3d.TransformGroup;
import org.jogamp.java3d.TransparencyAttributes;
import org.jogamp.java3d.utils.geometry.Box;
import org.jogamp.java3d.utils.geometry.Cylinder;
import org.jogamp.java3d.utils.geometry.Primitive;
import org.jogamp.java3d.utils.geometry.Sphere;
import org.jogamp.java3d.utils.image.TextureLoader;
import org.jogamp.java3d.utils.universe.SimpleUniverse;
import org.jogamp.vecmath.AxisAngle4f;
import org.jogamp.vecmath.Color3f;
import org.jogamp.vecmath.Matrix3d;
import org.jogamp.vecmath.Point3d;
import org.jogamp.vecmath.Point3f;
import org.jogamp.vecmath.TexCoord2f;
import org.jogamp.vecmath.Vector3d;
import org.jogamp.vecmath.Vector3f;

import tools.Scene3D;

/**
 * Robots which drive on a floor surrounded by walls and measure distances. Recovered from RobotSimulator3D.jar of
 * MyOpenLab, whose source code was not published, and ported to the current version of Java 3D.
 */
public class CanvasRobot3D extends JPanel
{
  private static final double VIEW_DISTANCE = 35.0;
  private static final int MAX_SENSOR_DISTANCE = 18;
  private static final Color3f BLACK = new Color3f();

  private final SimpleUniverse universe;
  private final JProgressBar signal = new JProgressBar();
  private final BranchGroup root = new BranchGroup();
  private final TransformGroup floor = group(0, 0, 0);
  private final TransformGroup object = group(1, 0, 0);
  private final Map<Integer, Robot> robots = new ConcurrentHashMap<>();

  private final Appearance bodyLook = look(1, 0, 0);
  private final Appearance armLook = look(1, 0.8f, 0.5f);
  private final Appearance headLook = look(1, 1, 0);
  private final Appearance eyeballLook = look(1, 1, 1);
  private final Appearance pupilLook = look(0, 0, 1);
  private final Appearance beamLook = look(1, 0, 0);

  /**
   * @param floorImage the file name of the image shown on the floor.
   */
  public CanvasRobot3D(String floorImage)
  {
    setLayout(new BorderLayout());
    add(createToolBar(), BorderLayout.PAGE_START);
    universe = Scene3D.createUniverse(this);
    createScene(floorImage);
    universe.addBranchGraph(root);

    // Look at the floor from above.
    Transform3D view = new Transform3D();
    view.setRotation(new AxisAngle4f(1, 0, 0, (float) Math.toRadians(-90)));
    view.mul(translation(0, 0, VIEW_DISTANCE));
    Scene3D.getView(universe).setTransform(view);
  }

  /** Releases the resources of the 3D view. The panel can not be used afterwards. */
  public void dispose()
  {
    universe.cleanup();
  }

  /** Removes all robots. */
  public void reinit()
  {
    for (Robot robot : robots.values()) floor.removeChild(robot.branch);
    robots.clear();
  }

  public boolean robotExist(int robotNr)
  {
    return robots.containsKey(robotNr);
  }

  public void createNewRobot(int robotNr)
  {
    if (robotExist(robotNr)) return;
    Robot robot = new Robot();
    floor.addChild(robot.branch);
    robots.put(robotNr, robot);
    getNearstPickableObjectDistance(robotNr);
  }

  /** Moves the robot relative to its position and turns it by an angle in degrees. */
  public void setBasisPos(int robotNr, double x, double y, double z, double angle)
  {
    Robot robot = robots.get(robotNr);
    if (robot == null) return;
    Transform3D move = new Transform3D();
    move.rotY(Math.toRadians(angle));
    move.setTranslation(new Vector3d(x, y, z));
    Transform3D transform = new Transform3D();
    robot.position.getTransform(transform);
    transform.mul(move);
    robot.position.setTransform(transform);
    getNearstPickableObjectDistance(robotNr);
  }

  public double getPositionX(int robotNr)
  {
    return round(getPosition(robotNr).x);
  }

  public double getPositionY(int robotNr)
  {
    return round(getPosition(robotNr).z);
  }

  /** Returns 100 if the magnet of the robot touches the object, and less the farther it is away. */
  public double getNearstPickableObjectDistance(int robotNr)
  {
    Robot robot = robots.get(robotNr);
    if (robot == null) return 0;
    Vector3d distance = Scene3D.position(robot.magnet);
    Transform3D transform = new Transform3D();
    object.getTransform(transform);
    Vector3d position = new Vector3d();
    transform.get(position);
    distance.sub(position);
    double result = 100 - distance.length() * 10;
    SwingUtilities.invokeLater(() -> signal.setValue((int) result));
    return result;
  }

  /**
   * Returns the distance to the next obstacle in tenths of a unit, at most 18.
   *
   * @param sensorNr 1 to 3
   */
  public double getSensorValue(int robotNr, int sensorNr)
  {
    Robot robot = robots.get(robotNr);
    if (robot == null || sensorNr < 1 || sensorNr > robot.beams.length) return MAX_SENSOR_DISTANCE;
    Transform3D beam = new Transform3D();
    robot.position.getTransform(beam);
    Transform3D onRobot = new Transform3D();
    robot.beams[sensorNr - 1].getTransform(onRobot);
    beam.mul(onRobot);
    Matrix3d rotation = new Matrix3d();
    beam.getRotationScale(rotation);
    Vector3d start = new Vector3d();
    beam.get(start);

    PickRay ray = new PickRay(new Point3d(start), new Vector3d(rotation.m00, 0, rotation.m20));
    PickInfo hit = root.pickClosest(PickInfo.PICK_GEOMETRY, PickInfo.CLOSEST_DISTANCE, ray);
    if (hit != null)
    {
      robot.distances[sensorNr - 1] = Math.min(MAX_SENSOR_DISTANCE, (int) (hit.getClosestDistance() * 10));
    }
    return robot.distances[sensorNr - 1];
  }

  private Vector3d getPosition(int robotNr)
  {
    Vector3d result = new Vector3d();
    Robot robot = robots.get(robotNr);
    if (robot != null)
    {
      Transform3D transform = new Transform3D();
      robot.position.getTransform(transform);
      transform.get(result);
    }
    return result;
  }

  private static double round(double value)
  {
    return Math.round(value * 100) / 100.0;
  }

  private JPanel createToolBar()
  {
    JPanel result = new JPanel(new FlowLayout(FlowLayout.LEFT));
    result.setPreferredSize(new Dimension(100, 32));
    JSlider viewAngle = new JSlider(0, 90, 90);
    viewAngle.setPreferredSize(new Dimension(100, 24));
    viewAngle.addChangeListener(evt -> setViewAngle(-viewAngle.getValue()));
    result.add(viewAngle);
    JButton left = new JButton("<");
    left.addActionListener(evt -> turnView(10));
    result.add(left);
    JButton right = new JButton(">");
    right.addActionListener(evt -> turnView(-10));
    result.add(right);
    result.add(new JLabel("signal strength"));
    result.add(signal);
    return result;
  }

  private void turnView(int angle)
  {
    TransformGroup view = Scene3D.getView(universe);
    Transform3D old = new Transform3D();
    view.getTransform(old);
    Transform3D transform = new Transform3D();
    transform.rotY(Math.toRadians(angle));
    transform.mul(old);
    view.setTransform(transform);
  }

  private void setViewAngle(int angle)
  {
    TransformGroup view = Scene3D.getView(universe);
    Transform3D transform = new Transform3D();
    view.getTransform(transform);
    transform.mul(translation(0, 0, -VIEW_DISTANCE));
    transform.setRotation(new AxisAngle4f(1, 0, 0, (float) Math.toRadians(angle)));
    transform.mul(translation(0, 0, VIEW_DISTANCE));
    view.setTransform(transform);
  }

  private void createScene(String floorImage)
  {
    beamLook.setTransparencyAttributes(new TransparencyAttributes(TransparencyAttributes.BLENDED, 0.7f,
        TransparencyAttributes.BLEND_SRC_ALPHA, TransparencyAttributes.BLEND_ONE));

    BoundingSphere everywhere = new BoundingSphere(new Point3d(), 200000);
    AmbientLight ambient = new AmbientLight(new Color3f(0.2f, 0.2f, 0.2f));
    ambient.setInfluencingBounds(everywhere);
    root.addChild(ambient);
    DirectionalLight light = new DirectionalLight(new Color3f(1, 0.9f, 0.9f), new Vector3f(-0.9f, -5, -1));
    light.setInfluencingBounds(everywhere);
    root.addChild(light);

    allow(floor, Group.ALLOW_CHILDREN_EXTEND, Group.ALLOW_CHILDREN_WRITE);
    floor.addChild(createFloor(floorImage));
    floor.addChild(wall(0, 10, 10.2f, 0.2f));
    floor.addChild(wall(0, -10, 10.2f, 0.2f));
    floor.addChild(wall(-10, 0, 0.2f, 10));
    floor.addChild(wall(10, 0, 0.2f, 10));
    object.addChild(cylinder(0.3f, 0.6f, 30, bodyLook));
    floor.addChild(object);
    root.addChild(floor);

    Scene3D.CameraKeys keys = new Scene3D.CameraKeys(Scene3D.getView(universe));
    keys.setSchedulingBounds(everywhere);
    root.addChild(keys);
    root.compile();
  }

  private Shape3D createFloor(String image)
  {
    QuadArray square = new QuadArray(4, GeometryArray.COORDINATES | GeometryArray.TEXTURE_COORDINATE_2);
    square.setCoordinates(0, new Point3f[] {new Point3f(-10, 0, -10), new Point3f(-10, 0, 10),
        new Point3f(10, 0, 10), new Point3f(10, 0, -10)});
    square.setTextureCoordinates(0, 0, new TexCoord2f[] {new TexCoord2f(0, 1), new TexCoord2f(0, 0),
        new TexCoord2f(1, 0), new TexCoord2f(1, 1)});
    Appearance look = look(0, 1, 0);
    look.setTexture(new TextureLoader(image, this).getTexture());
    return new Shape3D(square, look);
  }

  private TransformGroup wall(double x, double z, float halfWidth, float halfDepth)
  {
    TransformGroup result = group(x, 0.5, z);
    result.addChild(new Box(halfWidth, 1, halfDepth, armLook));
    return result;
  }

  private static Appearance look(float red, float green, float blue)
  {
    return Scene3D.appearance(BLACK, new Color3f(red, green, blue), BLACK, 128);
  }

  private static Cylinder cylinder(float radius, float height, int divisions, Appearance look)
  {
    return new Cylinder(radius, height, Primitive.GENERATE_NORMALS, divisions, divisions, look);
  }

  private static Sphere sphere(float radius, Appearance look)
  {
    return new Sphere(radius, Primitive.GENERATE_NORMALS, 40, look);
  }

  private class Robot
  {
    final BranchGroup branch = new BranchGroup();
    final TransformGroup position;
    final TransformGroup magnet = group(0, -0.3, 0);
    final TransformGroup[] beams = new TransformGroup[3];
    final int[] distances = {MAX_SENSOR_DISTANCE, MAX_SENSOR_DISTANCE, MAX_SENSOR_DISTANCE};

    Robot()
    {
      Transform3D start = translation(0, 0.5, 0);
      start.setScale(0.6);
      position = new TransformGroup(start);
      allow(position, TransformGroup.ALLOW_TRANSFORM_WRITE);
      branch.setCapability(BranchGroup.ALLOW_DETACH);
      branch.addChild(position);

      position.addChild(cylinder(1.5f, 3, 30, bodyLook));
      position.addChild(at(0, 1.3, 0, sphere(1.52f, headLook)));
      for (int side : new int[] {-1, 1})
      {
        position.addChild(at(1, 1.8, side * 0.5, sphere(0.5f, eyeballLook)));
        position.addChild(turned(1.48, 1.82, side * 0.55, new AxisAngle4f(0, 0, 1, radians(90)),
            cylinder(0.2f, 0.05f, 20, pupilLook)));
      }

      // The arm with the magnet does not cover the view of the sensors.
      magnet.addChild(cylinder(0.7f, 0.5f, 30, headLook));
      TransformGroup lowerArm = at(1.9, -0.5, 0, new Box(0.1f, 0.5f, 0.1f, armLook));
      lowerArm.addChild(magnet);
      TransformGroup upperArm = at(1, 1, 0, new Box(2, 0.1f, 0.1f, armLook));
      upperArm.addChild(lowerArm);
      upperArm.setPickable(false);
      position.addChild(upperArm);

      position.addChild(turned(1, 0, 1.1, new AxisAngle4f(1, 0, -1, radians(90)), sensor()));
      position.addChild(turned(1.5, 0, 0, new AxisAngle4f(0, 0, 1, radians(90)), sensor()));
      position.addChild(turned(1, 0, -1.1, new AxisAngle4f(1, 0, 1, radians(90)), sensor()));

      for (int i = 0; i < beams.length; i++)
      {
        beams[i] = turned(2, 0, (i - 1) * 2, new AxisAngle4f(0, 1, 0, radians((1 - i) * 45)),
            new Box(3.5f, 0.1f, 0.1f, beamLook));
        beams[i].setPickable(false);
        position.addChild(beams[i]);
      }
    }

    private Cylinder sensor()
    {
      return cylinder(0.5f, 0.1f, 30, headLook);
    }

    private TransformGroup at(double x, double y, double z, Primitive shape)
    {
      return turned(x, y, z, new AxisAngle4f(0, 1, 0, 0), shape);
    }

    private TransformGroup turned(double x, double y, double z, AxisAngle4f rotation, Primitive shape)
    {
      Transform3D transform = new Transform3D();
      transform.setRotation(rotation);
      transform.setTranslation(new Vector3d(x, y, z));
      TransformGroup result = new TransformGroup(transform);
      result.addChild(shape);
      return result;
    }

    private float radians(double degrees)
    {
      return (float) Math.toRadians(degrees);
    }
  }
}
