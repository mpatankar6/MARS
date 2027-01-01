package mars.venus.ui;

import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.geom.Rectangle2D;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;
import javax.swing.Action;
import javax.swing.JTextField;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultEditorKit;
import javax.swing.text.Element;
import javax.swing.text.JTextComponent;
import mars.venus.ui.KeyBindingTable.Binding;
import mars.venus.ui.KeyBindingTable.Stroke;

/**
 * Makes a Swing text component obey the Mac's text key bindings. Keys are looked up in
 * {@link KeyBindingTable}; the commands they name are carried out here. As in Cocoa, a field can
 * claim a command first, the way a delegate's doCommandBySelector does.
 */
public final class CocoaKeys extends KeyAdapter {
   private static final String MODIFY = "AndModifySelection";
   private static final String INSTALLED = "mars.cocoaKeys";

   /** Text removed by ^K and friends, returned by ^Y. Shared by every field, as on the Mac. */
   private static String killed = "";

   private final JTextComponent text;
   private final Predicate<String> delegate;
   private final Map<Stroke, Binding> root;
   private Map<Stroke, Binding> pending;
   private boolean swallowTyped;
   private boolean killing;
   private boolean killedLast;
   private int mark = -1;

   private CocoaKeys(JTextComponent text, KeyBindingTable table, Predicate<String> delegate) {
      this.text = text;
      this.delegate = delegate;
      this.root = table.bindings();
   }

   /** Installs this Mac's bindings. Does nothing on other systems. */
   public static void install(JTextComponent text) {
      install(text, selector -> false);
   }

   /** @param delegate offered each command first; returns true if it dealt with it */
   public static void install(JTextComponent text, Predicate<String> delegate) {
      if (Theme.MAC) {
         install(text, KeyBindingTable.shared(), delegate);
      }
   }

   static void install(JTextComponent text, KeyBindingTable table, Predicate<String> delegate) {
      if (text.getClientProperty(INSTALLED) == null) {
         CocoaKeys keys = new CocoaKeys(text, table, delegate);
         text.putClientProperty(INSTALLED, keys);
         text.addKeyListener(keys);
         text.setFocusTraversalKeysEnabled(false);
      }
   }

   @Override
   public void keyPressed(KeyEvent e) {
      swallowTyped = false;
      if (e.isConsumed() || isModifier(e.getKeyCode())) {
         return;
      }
      Stroke stroke = Stroke.of(e);
      boolean inSequence = pending != null;
      Binding binding = stroke == null ? null : (inSequence ? pending : root).get(stroke);
      pending = null;
      switch (binding) {
         case Binding.Prefix(var next) -> {
            pending = next;
            take(e);
         }
         case Binding.Commands(var selectors) when run(selectors) -> take(e);
         case null, default -> {
            if (inSequence) {
               UIManager.getLookAndFeel().provideErrorFeedback(text);
               take(e);
            }
            else if (clipboard(e)) {
               take(e);
            }
            else {
               killedLast = false;
            }
         }
      }
   }

   @Override
   public void keyTyped(KeyEvent e) {
      if (swallowTyped) {
         e.consume();
      }
   }

   private void take(KeyEvent e) {
      e.consume();
      swallowTyped = true;
   }

   private static boolean isModifier(int code) {
      return code == KeyEvent.VK_SHIFT || code == KeyEvent.VK_CONTROL || code == KeyEvent.VK_ALT
         || code == KeyEvent.VK_META || code == KeyEvent.VK_CAPS_LOCK;
   }

   /** Native fields get these from the Edit menu. Dialogs here have no menu, so handle them. */
   private boolean clipboard(KeyEvent e) {
      if (!e.isMetaDown() || e.isControlDown() || e.isAltDown() || e.isShiftDown()) {
         return false;
      }
      String selector = switch (e.getKeyCode()) {
         case KeyEvent.VK_X -> "cut:";
         case KeyEvent.VK_C -> "copy:";
         case KeyEvent.VK_V -> "paste:";
         case KeyEvent.VK_A -> "selectAll:";
         default -> null;
      };
      return selector != null && run(List.of(selector));
   }

   /** Runs a list of commands. Returns false if none applied, so the key keeps its usual meaning. */
   private boolean run(List<String> selectors) {
      killing = false;
      boolean handled = false;
      for (int i = 0; i < selectors.size(); i++) {
         String selector = selectors.get(i);
         if (selector.equals("insertText:") && i + 1 < selectors.size()) {
            insert(selectors.get(++i));
            handled = true;
         }
         else {
            handled |= delegate.test(selector) || perform(selector);
         }
      }
      killedLast = killing;
      return handled;
   }

   private boolean perform(String selector) {
      String name = selector.endsWith(":") ? selector.substring(0, selector.length() - 1) : selector;
      boolean extend = name.endsWith(MODIFY);
      String motion = extend ? name.substring(0, name.length() - MODIFY.length()) : name;
      if (motion.startsWith("move") || motion.startsWith("page")) {
         return move(motion, extend);
      }
      int dot = text.getCaretPosition();
      switch (name) {
         case "deleteBackward", "deleteBackwardByDecomposingPreviousCharacter" -> delete(previous(dot), dot, false);
         case "deleteForward" -> delete(dot, next(dot), false);
         case "deleteWordBackward" -> delete(wordBackward(dot), dot, false);
         case "deleteWordForward" -> delete(dot, wordForward(dot), false);
         case "deleteToBeginningOfLine", "deleteToBeginningOfParagraph" ->
            delete(dot == lineStart(dot) ? previous(dot) : lineStart(dot), dot, true);
         case "deleteToEndOfLine", "deleteToEndOfParagraph" ->
            delete(dot, dot == lineEnd(dot) ? next(dot) : lineEnd(dot), true);
         case "delete" -> delete(dot, dot, false);
         case "deleteToMark" -> {
            if (mark >= 0) {
               text.setCaretPosition(dot);
               delete(Math.min(mark, dot), Math.min(Math.max(mark, dot), length()), true);
            }
         }
         case "setMark" -> mark = dot;
         case "selectToMark" -> {
            if (mark >= 0) {
               select(Math.min(mark, length()), dot);
            }
         }
         case "swapWithMark" -> {
            int target = Math.min(Math.max(mark, 0), length());
            mark = dot;
            text.setCaretPosition(target);
         }
         case "yank" -> insert(killed);
         case "transpose" -> transpose(dot);
         case "transposeWords" -> transposeWords(dot);
         case "uppercaseWord" -> changeWord(dot, String::toUpperCase);
         case "lowercaseWord" -> changeWord(dot, String::toLowerCase);
         case "capitalizeWord" -> changeWord(dot, word -> word.isEmpty() ? word
            : Character.toUpperCase(word.charAt(0)) + word.substring(1).toLowerCase());
         case "insertNewline", "insertLineBreak", "insertParagraphSeparator" -> newline();
         case "insertNewlineIgnoringFieldEditor" -> {
            if (!isField()) {
               insert("\n");
            }
         }
         case "insertTab" -> {
            if (isField()) {
               text.transferFocus();
            }
            else {
               insert("\t");
            }
         }
         case "insertTabIgnoringFieldEditor" -> insert("\t");
         case "insertBacktab", "selectPreviousKeyView" -> text.transferFocusBackward();
         case "selectNextKeyView" -> text.transferFocus();
         case "insertSingleQuoteIgnoringSubstitution" -> insert("'");
         case "insertDoubleQuoteIgnoringSubstitution" -> insert("\"");
         case "selectAll" -> text.selectAll();
         case "selectLine", "selectParagraph" -> select(lineStart(dot), Math.min(lineEnd(dot) + 1, length()));
         case "selectWord" -> select(wordBackward(next(dot)), wordForward(previous(dot)));
         case "copy" -> text.copy();
         case "cut" -> text.cut();
         case "paste" -> text.paste();
         case "scrollPageUp" -> scroll(-1);
         case "scrollPageDown" -> scroll(1);
         case "scrollLineUp" -> scrollLine(-1);
         case "scrollLineDown" -> scrollLine(1);
         case "scrollToBeginningOfDocument" -> reveal(0);
         case "scrollToEndOfDocument" -> reveal(length());
         case "centerSelectionInVisibleArea" -> center(dot);
         default -> {
            // noop:, cancelOperation:, complete: and the like: leave the key to whoever wants it.
            return false;
         }
      }
      return true;
   }

   private boolean move(String motion, boolean extend) {
      int dot = text.getCaretPosition();
      int anchor = text.getCaret().getMark();
      boolean collapse = !extend && dot != anchor;
      int target = switch (motion) {
         case "moveLeft", "moveBackward" -> collapse ? Math.min(dot, anchor) : previous(dot);
         case "moveRight", "moveForward" -> collapse ? Math.max(dot, anchor) : next(dot);
         case "moveWordLeft", "moveWordBackward" -> wordBackward(dot);
         case "moveWordRight", "moveWordForward" -> wordForward(dot);
         case "moveToBeginningOfLine", "moveToLeftEndOfLine", "moveToBeginningOfParagraph" -> lineStart(dot);
         case "moveToEndOfLine", "moveToRightEndOfLine", "moveToEndOfParagraph" -> lineEnd(dot);
         case "moveParagraphBackward" -> lineStart(previous(dot));
         case "moveParagraphForward" -> lineEnd(next(dot));
         case "moveToBeginningOfDocument" -> 0;
         case "moveToEndOfDocument" -> length();
         // Swing's own actions remember the column while moving between lines of different lengths.
         case "moveUp" -> vertical(DefaultEditorKit.upAction, DefaultEditorKit.selectionUpAction, extend, 0);
         case "moveDown" -> vertical(DefaultEditorKit.downAction, DefaultEditorKit.selectionDownAction, extend, length());
         case "pageUp" -> vertical(DefaultEditorKit.pageUpAction, "selection-page-up", extend, 0);
         case "pageDown" -> vertical(DefaultEditorKit.pageDownAction, "selection-page-down", extend, length());
         default -> -2;
      };
      if (target == -2) {
         return false;
      }
      if (target >= 0) {
         if (extend) {
            text.moveCaretPosition(target);
         }
         else {
            text.setCaretPosition(target);
         }
      }
      return true;
   }

   /** Runs a Swing action, or in a single-line field gives the end to jump to. */
   private int vertical(String plain, String extending, boolean extend, int fieldTarget) {
      if (isField()) {
         return fieldTarget;
      }
      Action action = text.getActionMap().get(extend ? extending : plain);
      if (action != null) {
         action.actionPerformed(new ActionEvent(text, ActionEvent.ACTION_PERFORMED, plain));
      }
      return -1;
   }

   private boolean isField() {
      return text instanceof JTextField;
   }

   private int length() {
      return text.getDocument().getLength();
   }

   private String content() {
      try {
         return text.getDocument().getText(0, length());
      }
      catch (BadLocationException e) {
         throw new IllegalStateException(e);
      }
   }

   private int previous(int at) {
      return at == 0 ? 0 : Math.max(0, content().offsetByCodePoints(at, -1));
   }

   private int next(int at) {
      return at >= length() ? length() : content().offsetByCodePoints(at, 1);
   }

   private static boolean isWord(char c) {
      return Character.isLetterOrDigit(c) || c == '_';
   }

   private int wordBackward(int at) {
      String s = content();
      while (at > 0 && !isWord(s.charAt(at - 1))) {
         at--;
      }
      while (at > 0 && isWord(s.charAt(at - 1))) {
         at--;
      }
      return at;
   }

   private int wordForward(int at) {
      String s = content();
      while (at < s.length() && !isWord(s.charAt(at))) {
         at++;
      }
      while (at < s.length() && isWord(s.charAt(at))) {
         at++;
      }
      return at;
   }

   private Element line(int at) {
      Element lines = text.getDocument().getDefaultRootElement();
      return lines.getElement(lines.getElementIndex(at));
   }

   private int lineStart(int at) {
      return isField() ? 0 : line(at).getStartOffset();
   }

   private int lineEnd(int at) {
      return isField() ? length() : Math.min(line(at).getEndOffset() - 1, length());
   }

   private void select(int from, int to) {
      text.setCaretPosition(from);
      text.moveCaretPosition(to);
   }

   private void delete(int from, int to, boolean kill) {
      if (!text.isEditable()) {
         UIManager.getLookAndFeel().provideErrorFeedback(text);
         return;
      }
      if (text.getSelectionStart() != text.getSelectionEnd()) {
         from = text.getSelectionStart();
         to = text.getSelectionEnd();
      }
      if (from == to) {
         return;
      }
      boolean forward = from == text.getCaretPosition();
      String removed = content().substring(from, to);
      try {
         text.getDocument().remove(from, to - from);
      }
      catch (BadLocationException e) {
         throw new IllegalStateException(e);
      }
      if (kill) {
         killed = !killedLast ? removed : forward ? killed + removed : removed + killed;
         killing = true;
      }
   }

   private void insert(String string) {
      if (text.isEditable()) {
         text.replaceSelection(string);
      }
      else {
         UIManager.getLookAndFeel().provideErrorFeedback(text);
      }
   }

   private void newline() {
      if (text instanceof JTextField field) {
         field.postActionEvent();
      }
      else {
         Action action = text.getActionMap().get(DefaultEditorKit.insertBreakAction);
         if (action != null) {
            action.actionPerformed(new ActionEvent(text, ActionEvent.ACTION_PERFORMED, "\n"));
         }
      }
   }

   private void transpose(int dot) {
      int start = lineStart(dot);
      int end = lineEnd(dot);
      if (end - start < 2 || dot == start) {
         return;
      }
      int middle = dot == end ? previous(dot) : dot;
      int from = previous(middle);
      int to = next(middle);
      String s = content();
      replace(from, to, s.substring(middle, to) + s.substring(from, middle));
   }

   private void transposeWords(int dot) {
      int secondEnd = wordForward(dot);
      int secondStart = wordBackward(secondEnd);
      int firstStart = wordBackward(secondStart);
      int firstEnd = wordForward(firstStart);
      if (firstEnd <= secondStart && firstStart < firstEnd) {
         String s = content();
         replace(firstStart, secondEnd, s.substring(secondStart, secondEnd)
            + s.substring(firstEnd, secondStart) + s.substring(firstStart, firstEnd));
      }
   }

   private void changeWord(int dot, UnaryOperator<String> change) {
      String s = content();
      int start = dot;
      while (start < s.length() && !isWord(s.charAt(start))) {
         start++;
      }
      int end = wordForward(dot);
      if (start < end) {
         replace(start, end, change.apply(s.substring(start, end)));
      }
   }

   private void replace(int from, int to, String string) {
      if (!text.isEditable()) {
         UIManager.getLookAndFeel().provideErrorFeedback(text);
         return;
      }
      select(from, to);
      text.replaceSelection(string);
   }

   private void scroll(int direction) {
      scrollBy(direction * Math.max(20, text.getVisibleRect().height - 20));
   }

   private void scrollLine(int direction) {
      scrollBy(direction * text.getFontMetrics(text.getFont()).getHeight());
   }

   private void scrollBy(int pixels) {
      Rectangle visible = text.getVisibleRect();
      visible.y += pixels;
      text.scrollRectToVisible(visible);
   }

   private void reveal(int position) {
      Rectangle r = bounds(position);
      if (r != null) {
         text.scrollRectToVisible(r);
      }
   }

   private void center(int position) {
      Rectangle r = bounds(position);
      if (r != null && SwingUtilities.getAncestorOfClass(JViewport.class, text) instanceof JViewport viewport) {
         int limit = Math.max(0, text.getHeight() - viewport.getHeight());
         int y = Math.clamp(r.y - viewport.getHeight() / 2, 0, limit);
         viewport.setViewPosition(new Point(viewport.getViewPosition().x, y));
      }
   }

   private Rectangle bounds(int position) {
      try {
         Rectangle2D r = text.modelToView2D(position);
         return r == null ? null : r.getBounds();
      }
      catch (BadLocationException e) {
         return null;
      }
   }

}
