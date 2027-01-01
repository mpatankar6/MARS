package mars.venus.ui;

import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.Taskbar;
import java.awt.image.BaseMultiResolutionImage;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.stream.Stream;
import javax.imageio.ImageIO;

/** The application icon, at any size: NASA and the USGS's Viking mosaic of Mars. */
public final class MarsIcon {
   private MarsIcon() {
   }

   public static List<Image> windowIcons() {
      BufferedImage master = master();
      return Stream.of(16, 32, 64, 128, 256).<Image>map(size -> scale(master, size)).toList();
   }

   /** One icon at a nominal size that stays sharp on a Retina screen. */
   public static Image image(int size) {
      BufferedImage master = master();
      return new BaseMultiResolutionImage(scale(master, size), scale(master, size * 2));
   }

   /** Puts the icon in the Dock or taskbar when running from a plain jar. */
   public static void showInDock() {
      if (Taskbar.isTaskbarSupported() && Taskbar.getTaskbar().isSupported(Taskbar.Feature.ICON_IMAGE)) {
         Taskbar.getTaskbar().setIconImage(scale(master(), 512));
      }
   }

   private static BufferedImage master() {
      try (InputStream in = MarsIcon.class.getResourceAsStream("/images/MarsIcon.png")) {
         return ImageIO.read(in);
      }
      catch (IOException e) {
         throw new UncheckedIOException(e);
      }
   }

   /** Shrinks by halves, since one big step would skip most of the pixels. */
   private static BufferedImage scale(BufferedImage image, int size) {
      while (image.getWidth() > size) {
         int next = Math.max(size, image.getWidth() / 2);
         BufferedImage smaller = new BufferedImage(next, next, BufferedImage.TYPE_INT_ARGB_PRE);
         Graphics2D g = smaller.createGraphics();
         g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
         g.drawImage(image, 0, 0, next, next, null);
         g.dispose();
         image = smaller;
      }
      return image;
   }

   /** Writes the files iconutil needs: java -cp ... mars.venus.ui.MarsIcon MARS.iconset */
   public static void main(String[] args) throws IOException {
      File folder = new File(args[0]);
      folder.mkdirs();
      BufferedImage master = master();
      for (int size : new int[] {16, 32, 128, 256, 512}) {
         ImageIO.write(scale(master, size), "png", new File(folder, "icon_" + size + "x" + size + ".png"));
         ImageIO.write(scale(master, size * 2), "png", new File(folder, "icon_" + size + "x" + size + "@2x.png"));
      }
   }
}
