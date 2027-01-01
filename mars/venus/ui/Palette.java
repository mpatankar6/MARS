package mars.venus.ui;

import java.awt.Color;

/** Every color the interface draws with. */
public record Palette(
      boolean dark,
      Color window, Color surface, Color field, Color stripe, Color border,
      Color text, Color muted, Color faint,
      Color accent, Color accentHover, Color onAccent,
      Color hover, Color pressed, Color selection,
      Color step, Color delaySlot, Color changed,
      Color error, Color good, Color waiting, Color currentLine,
      Color comment, Color string, Color label, Color instruction, Color directive,
      Color register, Color number, Color macro) {

   public static final Palette LIGHT = new Palette(false,
      hex(0xF3F3F5), hex(0xFFFFFF), hex(0xFFFFFF), hex(0xF8F8FA), hex(0xDDDDE2),
      hex(0x1D1D21), hex(0x63636B), hex(0xA2A2AB),
      hex(0xBC4326), hex(0xA63A20), hex(0xFFFFFF),
      hex(0xE6E6EA), hex(0xD8D8DE), hex(0xF6D5CB),
      hex(0xFFEBB0), hex(0xD4EFC6), hex(0xCFE5FF),
      hex(0xC62F2F), hex(0x23804A), hex(0xA66300), hex(0xF6F6F8),
      hex(0x6C7A6C), hex(0x1F7A45), hex(0x8A3FA8), hex(0x1B5FBF), hex(0xA04A12),
      hex(0xB3261E), hex(0x0B7285), hex(0x7A5C00));

   public static final Palette DARK = new Palette(true,
      hex(0x1F1F23), hex(0x18181B), hex(0x26262B), hex(0x1D1D21), hex(0x35353C),
      hex(0xE7E7EA), hex(0xA0A0AA), hex(0x6B6B75),
      hex(0xD9603F), hex(0xE5714F), hex(0xFFFFFF),
      hex(0x2E2E34), hex(0x3A3A42), hex(0x5A3226),
      hex(0x54450F), hex(0x254A24), hex(0x1F4468),
      hex(0xFF7B72), hex(0x5CC98A), hex(0xF0B04A), hex(0x202024),
      hex(0x7E8C80), hex(0x8FCB9B), hex(0xD2A6FF), hex(0x7DB7FF), hex(0xFFA972),
      hex(0xFF8A80), hex(0x6FD3E3), hex(0xE3C567));

   private static Color hex(int rgb) {
      return new Color(rgb);
   }
}
