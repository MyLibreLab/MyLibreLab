import static tools.Scene3D.allow;
import static tools.Scene3D.group;
import static tools.Scene3D.translation;

import java.awt.BorderLayout;

import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.SwingConstants;
import javax.swing.Timer;

import org.jogamp.java3d.AmbientLight;
import org.jogamp.java3d.Appearance;
import org.jogamp.java3d.BoundingSphere;
import org.jogamp.java3d.BranchGroup;
import org.jogamp.java3d.DirectionalLight;
import org.jogamp.java3d.Group;
import org.jogamp.java3d.Transform3D;
import org.jogamp.java3d.TransformGroup;
import org.jogamp.java3d.utils.geometry.Box;
import org.jogamp.java3d.utils.geometry.Cylinder;
import org.jogamp.java3d.utils.geometry.Primitive;
import org.jogamp.java3d.utils.geometry.Sphere;
import org.jogamp.java3d.utils.universe.SimpleUniverse;
import org.jogamp.vecmath.AxisAngle4f;
import org.jogamp.vecmath.Color3f;
import org.jogamp.vecmath.Point3d;
import org.jogamp.vecmath.Vector3d;
import org.jogamp.vecmath.Vector3f;

import tools.Scene3D;

/**
 * A robot arm with a gripper which can pick up a ball. Recovered from Java3DRobot.jar of MyOpenLab, whose source code
 * was not published, and ported to the current version of Java 3D.
 */
public class CanvasRobot3D extends JPanel
{
  private static final double VIEW_DISTANCE = 25.0;
  private static final double HAND_CLOSED = 0.2;
  private static final double HAND_OPEN = 0.6;
  private static final double HAND_STEP = 0.01;
  private static final Color3f WHITE = new Color3f(1, 1, 1);
  private static final Color3f YELLOW = new Color3f(1, 1, 0);

  private final SimpleUniverse universe;
  private final Timer timer;

  private final BranchGroup root = new BranchGroup();
  private final TransformGroup basis = group(0, 0.5, 0);
  private final TransformGroup arm1 = group(0, 2.5, 0);
  private final TransformGroup arm2 = group(-1.5, 1.5, 0);
  private final TransformGroup arm3 = group(-2, 0, 0);
  private final TransformGroup hand = group(-0.8, 0, 0);
  private final TransformGroup fingerLeft = group(-0.6, 0, 0.5);
  private final TransformGroup fingerRight = group(-0.6, 0, 0.5);

  /** The ball is a branch of its own, so it can move from the floor to the hand. */
  private final BranchGroup ball = new BranchGroup();
  private final TransformGroup ballPosition = group(-5, 0.65, 0);
  private final Appearance jointLook = Scene3D.appearance(new Color3f(0.2f, 0.2f, 0.2f), YELLOW, WHITE, 128);
  private final Sphere ballShape = new Sphere(0.5f, jointLook);

  private volatile boolean handOpen = true;
  private double handValue = 0;
  private boolean picked = false;
  private volatile double ballDistance = 0;

  public CanvasRobot3D()
  {
    setLayout(new BorderLayout());
    JSlider viewAngle = new JSlider(SwingConstants.VERTICAL);
    viewAngle.setMaximum(90);
    viewAngle.addChangeListener(evt -> setViewAngle(-viewAngle.getValue()));
    add(viewAngle, BorderLayout.LINE_END);

    universe = Scene3D.createUniverse(this);
    createScene();
    universe.addBranchGraph(root);
    resetView();

    timer = new Timer(20, evt -> moveFingers());
    timer.start();
  }

  /** Releases the resources of the 3D view. The panel can not be used afterwards. */
  public void dispose()
  {
    timer.stop();
    universe.cleanup();
  }

  public void setBasisAngle(double angle)
  {
    Transform3D transform = new Transform3D();
    transform.rotY(Math.toRadians(angle));
    transform.setTranslation(new Vector3d(0, 0.5, 0));
    basis.setTransform(transform);
  }

  public void setZ1Angle(double angle)
  {
    rotateZ(arm1, new Vector3d(0, 1, 0), angle, new Vector3d(0, 1.5, 0));
  }

  public void setZ2Angle(double angle)
  {
    rotateZ(arm2, new Vector3d(0, 1.5, 0), angle - 90, new Vector3d(-1.5, 0, 0));
  }

  public void setZ3Angle(double angle)
  {
    rotateZ(arm3, new Vector3d(-1.5, 0, 0), angle, new Vector3d(-0.5, 0, 0));
  }

  public void setHandAngle(double angle)
  {
    Transform3D transform = new Transform3D();
    transform.rotX(Math.toRadians(angle));
    transform.mul(translation(-0.8, 0, 0));
    hand.setTransform(transform);
  }

  public void setOpenHand(boolean value)
  {
    handOpen = value;
    if (!value && !picked && ballDistance > 0.2 && ballDistance < 2.0)
    {
      picked = true;
      root.removeChild(ball);
      ballPosition.setTransform(translation(-0.7, 0, 0));
      hand.addChild(ball);
    } else if (value && picked)
    {
      picked = false;
      Vector3d position = Scene3D.position(fingerLeft);
      hand.removeChild(ball);
      ballPosition.setTransform(translation(position.x, 0.65, position.z));
      root.addChild(ball);
    }
  }

  public void resetView()
  {
    Scene3D.getView(universe).setTransform(translation(0, 0, VIEW_DISTANCE));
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

  private void moveFingers()
  {
    if (handOpen)
    {
      if (handValue < HAND_OPEN) handValue += HAND_STEP;
    } else if (handValue > HAND_CLOSED) handValue -= HAND_STEP;

    fingerLeft.setTransform(translation(-0.6, 0, 0.2 + handValue));
    fingerRight.setTransform(translation(-0.6, 0, -0.2 - handValue));

    Vector3d distance = Scene3D.position(hand);
    distance.sub(Scene3D.position(ballShape));
    ballDistance = distance.length();
  }

  /** Rotates a part around its joint. */
  private static void rotateZ(TransformGroup part, Vector3d joint, double angle, Vector3d center)
  {
    Transform3D transform = translation(joint.x, joint.y, joint.z);
    Transform3D rotation = new Transform3D();
    rotation.rotZ(Math.toRadians(angle));
    transform.mul(rotation);
    transform.mul(translation(center.x, center.y, center.z));
    part.setTransform(transform);
  }

  private void createScene()
  {
    Appearance floorLook =
        Scene3D.appearance(new Color3f(0, 0.02f, 0.1f), new Color3f(0.5f, 0.5f, 0.5f), WHITE, 128);
    Appearance armLook = Scene3D.appearance(new Color3f(0, 0.1f, 1), YELLOW, WHITE, 128);
    Appearance basisLook = Scene3D.appearance(new Color3f(1, 0.1f, 0.1f), WHITE, WHITE, 128);
    Appearance fingerLook = Scene3D.appearance(new Color3f(0, 0.2f, 0.2f), WHITE, WHITE, 12);

    allow(root, BranchGroup.ALLOW_DETACH, Group.ALLOW_CHILDREN_EXTEND, Group.ALLOW_CHILDREN_WRITE);
    BoundingSphere everywhere = new BoundingSphere(new Point3d(), 1000000);
    AmbientLight ambient = new AmbientLight(WHITE);
    ambient.setInfluencingBounds(everywhere);
    root.addChild(ambient);
    DirectionalLight light =
        new DirectionalLight(new Color3f(0.9f, 0.9f, 0.9f), new Vector3f(-0.5f, -0.5f, -0.5f));
    light.setInfluencingBounds(everywhere);
    root.addChild(light);

    root.addChild(new Box(10, 0.1f, 10, floorLook));
    root.addChild(basis);
    basis.addChild(cylinder(1.5f, 1, basisLook));
    basis.addChild(arm1);

    arm1.addChild(new Box(0.5f, 1.5f, 0.5f, armLook));
    arm1.addChild(joint(0, 0, 1.5, jointLook));
    arm1.addChild(arm2);

    arm2.addChild(new Box(1.5f, 0.45f, 0.45f, armLook));
    arm2.addChild(joint(1.5, 0, 0, jointLook));
    arm2.addChild(arm3);

    arm3.addChild(new Box(0.6f, 0.5f, 0.5f, armLook));
    arm3.addChild(joint(0.5, 0, 0, jointLook));
    arm3.addChild(hand);

    allow(hand, Group.ALLOW_CHILDREN_EXTEND, Group.ALLOW_CHILDREN_WRITE);
    hand.addChild(new Box(0.2f, 0.5f, 1, jointLook));
    hand.addChild(fingerLeft);
    fingerLeft.addChild(new Box(0.4f, 0.45f, 0.2f, fingerLook));
    hand.addChild(fingerRight);
    fingerRight.addChild(new Box(0.4f, 0.45f, 0.2f, fingerLook));

    ball.setCapability(BranchGroup.ALLOW_DETACH);
    ball.addChild(ballPosition);
    ballPosition.addChild(ballShape);
    root.addChild(ball);

    Scene3D.CameraKeys keys = new Scene3D.CameraKeys(Scene3D.getView(universe));
    keys.setSchedulingBounds(everywhere);
    root.addChild(keys);
    root.compile();
  }

  private static Cylinder cylinder(float radius, float height, Appearance look)
  {
    return new Cylinder(radius, height, Primitive.GENERATE_NORMALS, 30, 30, look);
  }

  private static TransformGroup joint(double x, double y, double z, Appearance look)
  {
    Transform3D transform = new Transform3D();
    transform.rotX(Math.toRadians(90));
    transform.mul(translation(x, y, z));
    TransformGroup result = new TransformGroup(transform);
    result.addChild(cylinder(0.6f, 1.2f, look));
    return result;
  }
}
