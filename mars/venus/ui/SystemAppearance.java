package mars.venus.ui;

import java.awt.Toolkit;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/** Whether the desktop is in dark mode, and keeping MARS in step when that changes. */
public final class SystemAppearance {
   private static final int CHECK_MILLIS = 500;

   private SystemAppearance() {
   }

   /** Applies the system's appearance now and whenever it changes. Call on the event thread. */
   public static void follow() {
      // Starting the toolkit is what gives the Mac an application to ask about.
      Toolkit.getDefaultToolkit();
      Theme.apply(isDark());
      if (Theme.MAC) {
         new Timer(CHECK_MILLIS, e -> use(MacAppearance.isDark())).start();
      }
   }

   /** Asks again. Elsewhere than on a Mac this runs a command, so it is kept off the event thread. */
   public static void recheck() {
      Thread.ofVirtual().start(() -> {
         boolean dark = isDark();
         SwingUtilities.invokeLater(() -> use(dark));
      });
   }

   private static void use(boolean dark) {
      if (dark != Theme.get().dark()) {
         Theme.apply(dark);
      }
   }

   static boolean isDark() {
      String os = System.getProperty("os.name", "");
      if (Theme.MAC) {
         return MacAppearance.isDark();
      }
      if (os.startsWith("Windows")) {
         return ask("reg", "query", "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize",
            "/v", "AppsUseLightTheme").contains("0x0");
      }
      return ask("gsettings", "get", "org.gnome.desktop.interface", "color-scheme").contains("dark");
   }

   /** What a command prints, in lower case. Nothing if it fails. */
   private static String ask(String... command) {
      try {
         Process process = new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.DISCARD).start();
         process.getOutputStream().close();
         String answer = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
         return process.waitFor() == 0 ? answer.toLowerCase(Locale.ROOT) : "";
      }
      catch (IOException e) {
         return "";
      }
      catch (InterruptedException e) {
         Thread.currentThread().interrupt();
         return "";
      }
   }
}
