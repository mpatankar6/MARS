package mars.venus.ui;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.UnsupportedLookAndFeelException;
import mars.Globals;
import mars.Settings;

/** The active palette and fonts, and the switch between light and dark. */
public final class Theme {
   public static final boolean MAC = System.getProperty("os.name", "").startsWith("Mac");

   private static final List<Runnable> listeners = new ArrayList<>();
   private static Palette palette = Palette.LIGHT;

   private Theme() {
   }

   public static Palette get() {
      return palette;
   }

   /** Installs the look and feel and restyles any window that is already open. */
   public static void apply(boolean dark) {
      palette = dark ? Palette.DARK : Palette.LIGHT;
      // The tools and the syntax colors look here. It is never saved, since the system decides.
      Globals.getSettings().setBooleanSettingNonPersistent(Settings.DARK_MODE, dark);
      try {
         UIManager.setLookAndFeel(new MarsLookAndFeel());
      }
      catch (UnsupportedLookAndFeelException e) {
         throw new IllegalStateException(e);
      }
      for (Window window : Window.getWindows()) {
         SwingUtilities.updateComponentTreeUI(window);
      }
      List.copyOf(listeners).forEach(Runnable::run);
   }

   public static void onChange(Runnable listener) {
      listeners.add(listener);
   }

   public static Font ui(float size) {
      return ui(size, Font.PLAIN);
   }

   public static Font ui(float size, int style) {
      return new Font(MAC ? ".AppleSystemUIFont" : Font.SANS_SERIF, style, 13).deriveFont(size);
   }

   /** The system's fixed-width font, so that columns of code and hex line up. */
   public static Font mono(float size) {
      return new Font(MAC ? "Menlo" : Font.MONOSPACED, Font.PLAIN, 12).deriveFont(size);
   }

   public static Graphics2D smooth(Graphics g) {
      Graphics2D g2 = (Graphics2D) g.create();
      g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
      textHints(g2);
      return g2;
   }

   public static void textHints(Graphics2D g) {
      Object hints = Toolkit.getDefaultToolkit().getDesktopProperty("awt.font.desktophints");
      if (hints instanceof Map<?, ?> map) {
         g.addRenderingHints(map);
      }
      else {
         g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
      }
   }
}
