package mars.venus.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.PlainDocument;

/**
 * The line where a running MIPS program's keyboard input is typed. It edits like a native Mac
 * field, recalls earlier lines with the up and down arrows, and lets lines be entered before the
 * program asks for them. Used on the event thread only.
 */
public final class ConsoleInput extends JPanel {
   private static final long serialVersionUID = 1L;
   private static final int HISTORY_LIMIT = 200;

   private final Field field = new Field();
   private final transient Deque<String> typedAhead = new ArrayDeque<>();
   private final transient List<String> history = new ArrayList<>();
   private int historyAt;
   private String draft = "";
   private boolean running;
   private boolean interrupted;
   private int limit = -1;
   private transient Consumer<String> reader;

   public ConsoleInput() {
      super(new BorderLayout(8, 0));
      setBorder(BorderFactory.createEmptyBorder(8, 12, 10, 12));
      add(field, BorderLayout.CENTER);
      field.getAccessibleContext().setAccessibleName("Program input");
      field.addActionListener(e -> submit());
      field.addKeyListener(new KeyAdapter() {
         @Override
         public void keyPressed(KeyEvent e) {
            // The Cocoa bindings cover this on the Mac; these serve the other systems.
            if (!Theme.MAC && e.getModifiersEx() == 0
                  && (e.getKeyCode() == KeyEvent.VK_UP || e.getKeyCode() == KeyEvent.VK_DOWN)) {
               recall(e.getKeyCode() == KeyEvent.VK_UP ? -1 : 1);
               e.consume();
            }
         }
      });
      CocoaKeys.install(field, selector -> switch (selector) {
         case "moveUp:" -> recall(-1);
         case "moveDown:" -> recall(1);
         case "cancelOperation:" -> clear();
         // Nothing useful to tab to while the program waits, and tabs are legal input.
         case "insertTab:" -> insertTab();
         default -> false;
      });
      field.getDocument().addDocumentListener(new DocumentListener() {
         @Override
         public void insertUpdate(DocumentEvent e) {
            if (reader != null && limit == 1) {
               SwingUtilities.invokeLater(ConsoleInput.this::submitCharacter);
            }
         }

         @Override public void removeUpdate(DocumentEvent e) { }
         @Override public void changedUpdate(DocumentEvent e) { }
      });
      update();
   }

   public JTextField field() {
      return field;
   }

   public boolean isWaiting() {
      return reader != null;
   }

   /** Enables typing ahead while the program runs. */
   public void setRunning(boolean running) {
      this.running = running;
      interrupted = false;
      update();
   }

   /** Forgets lines the program never read, ready for a new run. */
   public void discardTypedAhead() {
      typedAhead.clear();
   }

   /**
    * Asks for input on the program's behalf.
    * @param maxLength most characters to return, or -1 for a whole line; 1 returns on the first key
    * @param reader receives the text, ending in a newline if Return was pressed and it fits
    */
   public void request(int maxLength, Consumer<String> reader) {
      this.reader = reader;
      limit = maxLength;
      if (interrupted) {
         answer("");
         return;
      }
      if (!typedAhead.isEmpty()) {
         String line = typedAhead.pop();
         if (maxLength == 1 && line.length() > 1) {
            typedAhead.push(line.substring(1));
         }
         answer(line);
         return;
      }
      update();
      field.requestFocusInWindow();
      if (maxLength == 1) {
         submitCharacter();
      }
   }

   /** Ends a pending request with whatever has been typed, as Stop and Pause do. */
   public void interrupt() {
      if (reader == null) {
         // The request may be on its way already. Answer it as soon as it arrives.
         interrupted = running;
      }
      else {
         String text = field.getText();
         field.setText("");
         answer(text);
      }
   }

   private void submitCharacter() {
      if (reader != null && limit == 1 && field.getDocument().getLength() > 0) {
         String text = field.getText();
         int end = text.offsetByCodePoints(0, 1);
         field.setText(text.substring(end));
         answer(text.substring(0, end));
      }
   }

   private void submit() {
      if (!field.isEnabled()) {
         return;
      }
      String text = field.getText();
      if (!text.isEmpty() && (history.isEmpty() || !history.getLast().equals(text))) {
         history.add(text);
         if (history.size() > HISTORY_LIMIT) {
            history.removeFirst();
         }
      }
      historyAt = history.size();
      draft = "";
      field.setText("");
      if (reader != null) {
         answer(text + "\n");
      }
      else {
         typedAhead.add(text + "\n");
         update();
      }
   }

   private void answer(String line) {
      Consumer<String> waiting = reader;
      reader = null;
      waiting.accept(limit >= 0 && line.length() > limit ? line.substring(0, limit) : line);
      limit = -1;
      update();
   }

   private boolean recall(int by) {
      int target = historyAt + by;
      if (target < 0 || target > history.size()) {
         UIManager.getLookAndFeel().provideErrorFeedback(field);
         return true;
      }
      if (historyAt == history.size()) {
         draft = field.getText();
      }
      historyAt = target;
      field.setText(target == history.size() ? draft : history.get(target));
      return true;
   }

   private boolean clear() {
      if (field.getDocument().getLength() == 0) {
         return false;
      }
      field.setText("");
      return true;
   }

   private boolean insertTab() {
      if (reader == null) {
         return false;
      }
      field.replaceSelection("\t");
      return true;
   }

   private void update() {
      boolean usable = reader != null || running;
      field.setEnabled(usable);
      if (reader != null) {
         field.hint = limit == 1 ? "The program is waiting for one character"
            : limit >= 0 ? "The program is waiting for input, up to " + limit + " characters"
            : "The program is waiting for input";
      }
      else if (!typedAhead.isEmpty()) {
         field.hint = typedAhead.size() == 1 ? "1 line ready for the program to read"
            : typedAhead.size() + " lines ready for the program to read";
      }
      else {
         field.hint = usable ? "Type ahead for the program" : "Input for the program goes here while it runs";
      }
      field.repaint();
      firePropertyChange("waiting", null, reader != null);
   }

   /** Turns pasted line breaks into separate entries instead of Swing's spaces. */
   private final class Lines extends PlainDocument {
      private static final long serialVersionUID = 1L;

      Lines() {
         putProperty("filterNewlines", Boolean.FALSE);
      }

      @Override
      public void insertString(int offset, String string, AttributeSet attributes) throws BadLocationException {
         if (string == null) {
            return;
         }
         String[] lines = string.split("\r\n|\r|\n", -1);
         super.insertString(offset, lines[0], attributes);
         if (lines.length > 1) {
            SwingUtilities.invokeLater(() -> {
               for (int i = 1; i < lines.length; i++) {
                  submit();
                  field.setText(lines[i]);
               }
            });
         }
      }
   }

   private final class Field extends JTextField {
      private static final long serialVersionUID = 1L;
      private String hint = "";

      Field() {
         setDocument(new Lines());
      }

      @Override
      public void updateUI() {
         super.updateUI();
         setFont(Theme.mono(13));
      }

      @Override
      protected void paintComponent(Graphics graphics) {
         super.paintComponent(graphics);
         if (getDocument().getLength() == 0) {
            Graphics2D g = Theme.smooth(graphics);
            Color color = reader != null ? Theme.get().waiting() : Theme.get().faint();
            g.setColor(color);
            g.setFont(Theme.ui(13));
            int x = getInsets().left + (isFocusOwner() ? 4 : 0);
            g.drawString(hint, x, (getHeight() - g.getFontMetrics().getHeight()) / 2 + g.getFontMetrics().getAscent());
            g.dispose();
         }
      }
   }
}
