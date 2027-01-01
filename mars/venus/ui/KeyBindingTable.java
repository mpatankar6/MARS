package mars.venus.ui;

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * The Cocoa text key bindings: AppKit's own StandardKeyBinding.dict with the user's
 * ~/Library/KeyBindings/DefaultKeyBinding.dict laid over it, the same two files native Mac text
 * fields read. In a key string ^ is Control, ~ Option, $ Shift, @ Command and # the keypad.
 */
public final class KeyBindingTable {
   static final int CONTROL = 1;
   static final int OPTION = 2;
   static final int SHIFT = 4;
   static final int COMMAND = 8;

   private static final Path SYSTEM =
      Path.of("/System/Library/Frameworks/AppKit.framework/Resources/StandardKeyBinding.dict");
   private static final Path USER =
      Path.of(System.getProperty("user.home"), "Library", "KeyBindings", "DefaultKeyBinding.dict");

   private static final String SHIFTED = "~!@#$%^&*()_+{}|:\"<>?";
   private static final String UNSHIFTED = "`1234567890-=[]\\;',./";

   /** Used only if AppKit's file cannot be read. */
   private static final String FALLBACK = """
      {"^a":"moveToBeginningOfParagraph:","^e":"moveToEndOfParagraph:","^b":"moveBackward:",
       "^f":"moveForward:","^n":"moveDown:","^p":"moveUp:","^d":"deleteForward:","^h":"deleteBackward:",
       "^k":"deleteToEndOfParagraph:","^y":"yank:","^t":"transpose:","^v":"pageDown:",
       "\\u007f":"deleteBackward:","~\\u007f":"deleteWordBackward:","@\\u007f":"deleteToBeginningOfLine:",
       "\\uf728":"deleteForward:","~\\uf728":"deleteWordForward:",
       "\\uf700":"moveUp:","\\uf701":"moveDown:","\\uf702":"moveLeft:","\\uf703":"moveRight:",
       "$\\uf700":"moveUpAndModifySelection:","$\\uf701":"moveDownAndModifySelection:",
       "$\\uf702":"moveLeftAndModifySelection:","$\\uf703":"moveRightAndModifySelection:",
       "~\\uf702":"moveWordLeft:","~\\uf703":"moveWordRight:",
       "~$\\uf702":"moveWordLeftAndModifySelection:","~$\\uf703":"moveWordRightAndModifySelection:",
       "@\\uf702":"moveToLeftEndOfLine:","@\\uf703":"moveToRightEndOfLine:",
       "@$\\uf702":"moveToLeftEndOfLineAndModifySelection:","@$\\uf703":"moveToRightEndOfLineAndModifySelection:",
       "@\\uf700":"moveToBeginningOfDocument:","@\\uf701":"moveToEndOfDocument:",
       "@$\\uf700":"moveToBeginningOfDocumentAndModifySelection:","@$\\uf701":"moveToEndOfDocumentAndModifySelection:",
       "\\r":"insertNewline:","\\u0003":"insertNewline:","\\t":"insertTab:","\\u0019":"insertBacktab:",
       "\\u001b":"cancelOperation:"}""";

   /** One key press, normalized so that files and Java key events compare equal. */
   public record Stroke(int modifiers, char key) {
      static Stroke of(int modifiers, char key) {
         if (Character.isUpperCase(key)) {
            return new Stroke(modifiers | SHIFT, Character.toLowerCase(key));
         }
         if (SHIFTED.indexOf(key) >= 0 || key == '\u0019') {
            modifiers &= ~SHIFT;
         }
         return new Stroke(modifiers, key);
      }

      static Stroke parse(String text) {
         int modifiers = 0;
         int i = 0;
         for (; i < text.length() - 1; i++) {
            int flag = switch (text.charAt(i)) {
               case '^' -> CONTROL;
               case '~' -> OPTION;
               case '$' -> SHIFT;
               case '@' -> COMMAND;
               case '#' -> 0;
               default -> -1;
            };
            if (flag < 0) {
               break;
            }
            modifiers |= flag;
         }
         if (text.charAt(i) == '\\' && i < text.length() - 1) {
            i++;
         }
         return of(modifiers, text.charAt(i));
      }

      /** The stroke for a KEY_PRESSED event, or null for a key Cocoa bindings cannot name. */
      static Stroke of(KeyEvent e) {
         int modifiers = (e.isControlDown() ? CONTROL : 0) | (e.isAltDown() ? OPTION : 0)
            | (e.isShiftDown() ? SHIFT : 0) | (e.isMetaDown() ? COMMAND : 0);
         int code = e.getKeyCode();
         char key = switch (code) {
            case KeyEvent.VK_UP, KeyEvent.VK_KP_UP -> '\uF700';
            case KeyEvent.VK_DOWN, KeyEvent.VK_KP_DOWN -> '\uF701';
            case KeyEvent.VK_LEFT, KeyEvent.VK_KP_LEFT -> '\uF702';
            case KeyEvent.VK_RIGHT, KeyEvent.VK_KP_RIGHT -> '\uF703';
            case KeyEvent.VK_INSERT -> '\uF727';
            case KeyEvent.VK_DELETE -> '\uF728';
            case KeyEvent.VK_HOME -> '\uF729';
            case KeyEvent.VK_END -> '\uF72B';
            case KeyEvent.VK_PAGE_UP -> '\uF72C';
            case KeyEvent.VK_PAGE_DOWN -> '\uF72D';
            case KeyEvent.VK_CLEAR -> '\uF739';
            case KeyEvent.VK_HELP -> '\uF746';
            case KeyEvent.VK_BACK_SPACE -> '\u007F';
            case KeyEvent.VK_ESCAPE -> '\u001B';
            case KeyEvent.VK_TAB -> e.isShiftDown() ? '\u0019' : '\t';
            case KeyEvent.VK_ENTER -> e.getKeyLocation() == KeyEvent.KEY_LOCATION_NUMPAD ? '\u0003' : '\r';
            case KeyEvent.VK_SPACE -> ' ';
            default -> 0;
         };
         if (key == 0 && code >= KeyEvent.VK_F1 && code <= KeyEvent.VK_F12) {
            key = (char) ('\uF704' + code - KeyEvent.VK_F1);
         }
         if (key == 0 && code >= KeyEvent.VK_A && code <= KeyEvent.VK_Z) {
            key = (char) ('a' + code - KeyEvent.VK_A);
         }
         if (key == 0) {
            key = punctuation(e, code);
         }
         return key == 0 ? null : of(modifiers, key);
      }

      private static char punctuation(KeyEvent e, int code) {
         char typed = e.getKeyChar();
         boolean plain = (e.getModifiersEx() & (InputEvent.CTRL_DOWN_MASK | InputEvent.ALT_DOWN_MASK)) == 0;
         if (plain && typed != KeyEvent.CHAR_UNDEFINED && typed > ' ') {
            return typed;
         }
         // With Control or Option held Java reports the altered character, so go by the key itself.
         char base = code == KeyEvent.VK_QUOTE ? '\'' : code == KeyEvent.VK_BACK_QUOTE ? '`' : (char) code;
         int index = code < 128 || code == KeyEvent.VK_QUOTE || code == KeyEvent.VK_BACK_QUOTE
            ? UNSHIFTED.indexOf(base) : -1;
         return index < 0 ? 0 : e.isShiftDown() ? SHIFTED.charAt(index) : base;
      }
   }

   /** What a stroke leads to: commands to run, or more keys to wait for. */
   public sealed interface Binding {
      record Commands(List<String> selectors) implements Binding {
      }

      record Prefix(Map<Stroke, Binding> next) implements Binding {
      }
   }

   private final Map<Stroke, Binding> bindings;

   private KeyBindingTable(Map<Stroke, Binding> bindings) {
      this.bindings = bindings;
   }

   public Map<Stroke, Binding> bindings() {
      return bindings;
   }

   private static final class Shared {
      static final KeyBindingTable TABLE = load(SYSTEM, USER);
   }

   /** The bindings of this Mac, read once. */
   public static KeyBindingTable shared() {
      return Shared.TABLE;
   }

   /** Reads the files in order, later ones overriding earlier ones. Missing files are skipped. */
   public static KeyBindingTable load(Path... files) {
      Map<Stroke, Binding> merged = new HashMap<>();
      boolean first = true;
      for (Path file : files) {
         String json = Files.isReadable(file) ? toJson(file) : null;
         if (json == null && first) {
            json = FALLBACK;
         }
         first = false;
         if (json != null) {
            try {
               merge(merged, compile(new Json(json).object()));
            }
            catch (IllegalArgumentException | IndexOutOfBoundsException e) {
               System.err.println("Ignoring unreadable key bindings in " + file + ": " + e.getMessage());
            }
         }
      }
      return new KeyBindingTable(Map.copyOf(merged));
   }

   private static void merge(Map<Stroke, Binding> into, Map<Stroke, Binding> from) {
      from.forEach((stroke, binding) -> into.merge(stroke, binding, (old, replacement) -> {
         if (old instanceof Binding.Prefix(var a) && replacement instanceof Binding.Prefix(var b)) {
            Map<Stroke, Binding> both = new HashMap<>(a);
            merge(both, b);
            return new Binding.Prefix(both);
         }
         return replacement;
      }));
   }

   private static Map<Stroke, Binding> compile(Map<String, Object> source) {
      Map<Stroke, Binding> result = new HashMap<>();
      source.forEach((key, value) -> {
         if (key.isEmpty()) {
            return;
         }
         Binding binding = switch (value) {
            case String selector -> new Binding.Commands(List.of(selector));
            case List<?> list -> new Binding.Commands(list.stream().map(String::valueOf).toList());
            case Map<?, ?> map -> {
               Map<String, Object> nested = new LinkedHashMap<>();
               map.forEach((k, v) -> nested.put(String.valueOf(k), v));
               yield new Binding.Prefix(compile(nested));
            }
            default -> null;
         };
         if (binding != null) {
            result.put(Stroke.parse(key), binding);
         }
      });
      return result;
   }

   /** Property lists come as binary, XML or old-style text. plutil reads all three. */
   private static String toJson(Path file) {
      try {
         Process process = new ProcessBuilder("/usr/bin/plutil", "-convert", "json", "-o", "-", file.toString())
            .redirectError(ProcessBuilder.Redirect.DISCARD).start();
         process.getOutputStream().close();
         String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
         return process.waitFor(5, TimeUnit.SECONDS) && process.exitValue() == 0 ? output : null;
      }
      catch (IOException e) {
         return null;
      }
      catch (InterruptedException e) {
         Thread.currentThread().interrupt();
         return null;
      }
   }

   /** Just enough JSON for plutil's output: objects, arrays and strings. */
   private static final class Json {
      private final String text;
      private int at;

      Json(String text) {
         this.text = text;
      }

      Map<String, Object> object() {
         Map<String, Object> result = new LinkedHashMap<>();
         expect('{');
         while (peek() != '}') {
            String key = string();
            expect(':');
            result.put(key, value());
            if (peek() == ',') {
               at++;
            }
         }
         at++;
         return result;
      }

      private Object value() {
         return switch (peek()) {
            case '{' -> object();
            case '"' -> string();
            case '[' -> {
               List<Object> list = new ArrayList<>();
               at++;
               while (peek() != ']') {
                  list.add(value());
                  if (peek() == ',') {
                     at++;
                  }
               }
               at++;
               yield list;
            }
            default -> {
               int start = at;
               while (",}]".indexOf(text.charAt(at)) < 0) {
                  at++;
               }
               yield text.substring(start, at).trim();
            }
         };
      }

      private String string() {
         expect('"');
         StringBuilder result = new StringBuilder();
         while (text.charAt(at) != '"') {
            char c = text.charAt(at++);
            if (c == '\\') {
               c = text.charAt(at++);
               c = switch (c) {
                  case 'n' -> '\n';
                  case 'r' -> '\r';
                  case 't' -> '\t';
                  case 'b' -> '\b';
                  case 'f' -> '\f';
                  case 'u' -> {
                     at += 4;
                     yield (char) Integer.parseInt(text.substring(at - 4, at), 16);
                  }
                  default -> c;
               };
            }
            result.append(c);
         }
         at++;
         return result.toString();
      }

      private char peek() {
         while (Character.isWhitespace(text.charAt(at))) {
            at++;
         }
         return text.charAt(at);
      }

      private void expect(char c) {
         if (peek() != c) {
            throw new IllegalArgumentException("expected " + c + " at " + at);
         }
         at++;
      }
   }
}
