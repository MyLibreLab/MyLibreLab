package tools;

import java.awt.AWTEvent;
import java.awt.BorderLayout;
import java.awt.event.KeyEvent;
import java.util.Iterator;

import javax.swing.JPanel;

import org.jogamp.java3d.Appearance;
import org.jogamp.java3d.Behavior;
import org.jogamp.java3d.Canvas3D;
import org.jogamp.java3d.Material;
import org.jogamp.java3d.Node;
import org.jogamp.java3d.SceneGraphObject;
import org.jogamp.java3d.Transform3D;
import org.jogamp.java3d.TransformGroup;
import org.jogamp.java3d.VirtualUniverse;
import org.jogamp.java3d.WakeupCriterion;
import org.jogamp.java3d.WakeupOnAWTEvent;
import org.jogamp.java3d.utils.universe.SimpleUniverse;
import org.jogamp.vecmath.Color3f;
import org.jogamp.vecmath.Vector3d;
import org.jogamp.vecmath.Vector3f;
import org.tinylog.Logger;

/**
 * Shared parts of the elements which show a scene with Java 3D.
 */
public final class Scene3D
{
  static
  {
    // Java 3D needs the classic OpenGL only. Without this JOGL also tries all newer versions, which doubles the time
    // until the first scene is shown.
    System.setProperty("jogl.disable.openglarbcontext", "true");
    System.setProperty("jogl.disable.opengles", "true");
    // The default listener of Java 3D exits the application if a scene can not be rendered.
    VirtualUniverse.addRenderingErrorListener(error -> Logger.error("Java 3D: {}", error));
  }

  private Scene3D()
  {
  }

  /** Creates a universe whose canvas fills the center of the panel. */
  public static SimpleUniverse createUniverse(JPanel panel)
  {
    Canvas3D canvas = new Canvas3D(SimpleUniverse.getPreferredConfiguration());
    panel.add(canvas, BorderLayout.CENTER);
    return new SimpleUniverse(canvas);
  }

  public static TransformGroup getView(SimpleUniverse universe)
  {
    return universe.getViewingPlatform().getViewPlatformTransform();
  }

  /** Creates a group which can be moved while the scene is shown. */
  public static TransformGroup group(double x, double y, double z)
  {
    TransformGroup group = new TransformGroup(translation(x, y, z));
    allow(group, TransformGroup.ALLOW_TRANSFORM_WRITE);
    return group;
  }

  public static void allow(SceneGraphObject object, int... capabilities)
  {
    for (int capability : capabilities) object.setCapability(capability);
  }

  public static Transform3D translation(double x, double y, double z)
  {
    Transform3D result = new Transform3D();
    result.setTranslation(new Vector3d(x, y, z));
    return result;
  }

  public static Appearance appearance(Color3f ambient, Color3f diffuse, Color3f specular, float shininess)
  {
    Appearance result = new Appearance();
    result.setMaterial(new Material(ambient, new Color3f(), diffuse, specular, shininess));
    return result;
  }

  /**
   * Returns the origin of the coordinates in which a node is placed. The own transform of a transform group is not
   * included, so pass one of its children to get the position of its content.
   */
  public static Vector3d position(Node node)
  {
    Transform3D transform = new Transform3D();
    node.getLocalToVworld(transform);
    Vector3d result = new Vector3d();
    transform.get(result);
    return result;
  }

  /**
   * Moves the camera with the keyboard: cursor keys turn it around the scene, W and Y move it forward and back, A and S
   * turn it left and right, R resets it.
   */
  public static class CameraKeys extends Behavior
  {
    private static final float DISTANCE = 25.0f;
    private final TransformGroup view;
    private final WakeupCriterion keyPressed = new WakeupOnAWTEvent(KeyEvent.KEY_PRESSED);

    public CameraKeys(TransformGroup view)
    {
      this.view = view;
    }

    @Override
    public void initialize()
    {
      wakeupOn(keyPressed);
    }

    @Override
    public void processStimulus(Iterator<WakeupCriterion> criteria)
    {
      while (criteria.hasNext())
      {
        for (AWTEvent event : ((WakeupOnAWTEvent) criteria.next()).getAWTEvent())
        {
          if (event instanceof KeyEvent) handle(((KeyEvent) event).getKeyCode());
        }
      }
      wakeupOn(keyPressed);
    }

    private void handle(int key)
    {
      Transform3D move = new Transform3D();
      switch (key)
      {
        case KeyEvent.VK_W: move.setTranslation(new Vector3f(0, 0, -0.2f)); break;
        case KeyEvent.VK_Y: move.setTranslation(new Vector3f(0, 0, 0.2f)); break;
        case KeyEvent.VK_A: move.rotY(Math.toRadians(2)); break;
        case KeyEvent.VK_S: move.rotY(Math.toRadians(-2)); break;
        case KeyEvent.VK_LEFT: move = aroundScene(0, -1); break;
        case KeyEvent.VK_RIGHT: move = aroundScene(0, 1); break;
        case KeyEvent.VK_UP: move = aroundScene(-1, 0); break;
        case KeyEvent.VK_DOWN: move = aroundScene(1, 0); break;
        case KeyEvent.VK_R: view.setTransform(translation(0, 0, DISTANCE)); return;
        default: return;
      }
      Transform3D transform = new Transform3D();
      view.getTransform(transform);
      transform.mul(move);
      view.setTransform(transform);
    }

    private static Transform3D aroundScene(double angleX, double angleY)
    {
      Transform3D result = translation(0, 0, -DISTANCE);
      Transform3D rotation = new Transform3D();
      rotation.rotX(Math.toRadians(angleX));
      result.mul(rotation);
      rotation.rotY(Math.toRadians(angleY));
      result.mul(rotation);
      result.mul(translation(0, 0, DISTANCE));
      return result;
    }
  }
}
