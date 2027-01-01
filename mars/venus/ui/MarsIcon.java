package mars.venus.ui;

import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.Taskbar;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BaseMultiResolutionImage;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.stream.Stream;
import javax.imageio.ImageIO;

/** The application icon: Mars, drawn to order at any size. */
public final class MarsIcon {
   private MarsIcon() {
   }

   public static List<Image> windowIcons() {
      return Stream.of(16, 32, 64, 128, 256).<Image>map(MarsIcon::draw).toList();
   }

   /** One icon at a nominal size that stays sharp on a Retina screen. */
   public static Image image(int size) {
      return new BaseMultiResolutionImage(draw(size), draw(size * 2));
   }

   /** Puts the icon in the Dock or taskbar when running from a plain jar. */
   public static void showInDock() {
      if (Taskbar.isTaskbarSupported() && Taskbar.getTaskbar().isSupported(Taskbar.Feature.ICON_IMAGE)) {
         Taskbar.getTaskbar().setIconImage(draw(512));
      }
   }

   public static BufferedImage draw(int size) {
      BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
      Graphics2D g = image.createGraphics();
      g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
      g.scale(size / 1024.0, size / 1024.0);

      // macOS icons sit on an 824 square plate inside a 1024 canvas.
      Shape plate = new RoundRectangle2D.Double(100, 100, 824, 824, 370, 370);
      g.setPaint(new GradientPaint(0, 100, new Color(0x2B2130), 0, 924, new Color(0x120D17)));
      g.fill(plate);

      Ellipse2D planet = new Ellipse2D.Double(232, 232, 560, 560);
      g.setPaint(new RadialGradientPaint(new Point2D.Double(410, 390), 520, new float[] {0f, .55f, 1f},
         new Color[] {new Color(0xF0885A), new Color(0xCB4F2C), new Color(0x7C2717)}));
      g.fill(planet);

      g.setColor(new Color(0x8A2E1B));
      Path2D plain = new Path2D.Double();
      plain.moveTo(200, 560);
      plain.curveTo(330, 480, 430, 610, 560, 560);
      plain.curveTo(660, 520, 720, 560, 830, 500);
      plain.lineTo(830, 590);
      plain.curveTo(720, 650, 640, 610, 560, 650);
      plain.curveTo(430, 710, 330, 590, 200, 650);
      plain.closePath();
      g.fill(within(planet, plain));
      g.fill(within(planet, new Ellipse2D.Double(560, 350, 110, 78)));
      g.fill(within(planet, new Ellipse2D.Double(390, 408, 58, 42)));

      g.setColor(new Color(0xFBE9DF));
      g.fill(within(planet, new Ellipse2D.Double(392, 168, 240, 112)));
      g.dispose();
      return image;
   }

   private static Shape within(Shape planet, Shape feature) {
      Area area = new Area(feature);
      area.intersect(new Area(planet));
      return area;
   }

   /** Writes the files iconutil needs: java -cp ... mars.venus.ui.MarsIcon MARS.iconset */
   public static void main(String[] args) throws IOException {
      File folder = new File(args[0]);
      folder.mkdirs();
      for (int size : new int[] {16, 32, 128, 256, 512}) {
         ImageIO.write(draw(size), "png", new File(folder, "icon_" + size + "x" + size + ".png"));
         ImageIO.write(draw(size * 2), "png", new File(folder, "icon_" + size + "x" + size + "@2x.png"));
      }
   }
}
