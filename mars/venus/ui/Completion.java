package mars.venus.ui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.BadLocationException;
import javax.swing.text.Element;
import mars.Globals;
import mars.assembler.Directives;
import mars.mips.instructions.Instruction;

/** Suggests instructions and directives, with what each one does, while the operator is typed. */
final class Completion {
   private record Entry(String name, String example, String description) {
   }

   private static final int PREFIX_LENGTH = 2;
   private static final Pattern NO_OPERATOR = Pattern.compile("^\\s*(?:[\\w.$]+\\s*:\\s*)?$");
   /** An operator: first word on the line, or first after a label. */
   private static final Pattern OPERATOR = Pattern.compile("^\\s*(?:[\\w.$]+\\s*:\\s*)?(\\.?[A-Za-z][\\w.]*|\\.)$");

   private final CodeEditor editor;
   private final JPopupMenu popup = new JPopupMenu();
   private final JList<Entry> list = new JList<>();
   private String prefix = "";

   Completion(CodeEditor editor) {
      this.editor = editor;
      list.setFocusable(false);
      list.setCellRenderer(new Row());
      list.addMouseListener(new MouseAdapter() {
         @Override
         public void mouseClicked(MouseEvent e) {
            accept();
         }
      });
      JScrollPane scroller = new JScrollPane(list);
      scroller.setBorder(BorderFactory.createEmptyBorder());
      popup.setFocusable(false);
      popup.add(scroller);
      // Added before the key bindings, so it sees its keys first.
      editor.addKeyListener(new KeyAdapter() {
         @Override
         public void keyPressed(KeyEvent e) {
            boolean summoned = e.getKeyCode() == KeyEvent.VK_SPACE && e.isControlDown();
            if (summoned) {
               suggest(true);
            }
            if (summoned || popup.isVisible() && handle(e)) {
               e.consume();
            }
         }
      });
      editor.addFocusListener(new FocusAdapter() {
         @Override
         public void focusLost(FocusEvent e) {
            popup.setVisible(false);
         }
      });
      editor.getDocument().addDocumentListener(new DocumentListener() {
         @Override
         public void insertUpdate(DocumentEvent e) {
            if (editor.isFocusOwner() && e.getLength() == 1) {
               SwingUtilities.invokeLater(() -> suggest(false));
            }
            else {
               popup.setVisible(false);
            }
         }

         @Override
         public void removeUpdate(DocumentEvent e) {
            if (popup.isVisible()) {
               SwingUtilities.invokeLater(() -> suggest(false));
            }
         }

         @Override
         public void changedUpdate(DocumentEvent e) {
         }
      });
   }

   private boolean handle(KeyEvent e) {
      if (e.isControlDown()) {
         switch (e.getKeyCode()) {
            case KeyEvent.VK_N -> step(1);
            case KeyEvent.VK_P -> step(-1);
            default -> {
               return false;
            }
         }
         return true;
      }
      switch (e.getKeyCode()) {
         case KeyEvent.VK_DOWN -> step(1);
         case KeyEvent.VK_UP -> step(-1);
         case KeyEvent.VK_ESCAPE -> popup.setVisible(false);
         case KeyEvent.VK_TAB, KeyEvent.VK_ENTER -> accept();
         case KeyEvent.VK_LEFT, KeyEvent.VK_RIGHT -> {
            popup.setVisible(false);
            return false;
         }
         default -> {
            return false;
         }
      }
      return true;
   }

   private void step(int by) {
      int size = list.getModel().getSize();
      int index = Math.floorMod(list.getSelectedIndex() + by, size);
      list.setSelectedIndex(index);
      list.ensureIndexIsVisible(index);
   }

   private void accept() {
      Entry entry = list.getSelectedValue();
      popup.setVisible(false);
      if (entry != null) {
         int caret = editor.getCaretPosition();
         editor.history().asOne(() -> {
            editor.select(caret - prefix.length(), caret);
            editor.replaceSelection(entry.name());
         });
      }
   }

   /** The popup belongs to no window until it opens, so the editor passes on changes of theme. */
   void updateUI() {
      SwingUtilities.updateComponentTreeUI(popup);
   }

   static String operatorPrefix(String beforeCaret) {
      Matcher m = OPERATOR.matcher(beforeCaret);
      return m.find() ? m.group(1) : null;
   }

   /** @param summoned whether the user asked, rather than just typing */
   private void suggest(boolean summoned) {
      popup.setVisible(false);
      try {
         int caret = editor.getCaretPosition();
         Element lines = editor.getDocument().getDefaultRootElement();
         int start = lines.getElement(lines.getElementIndex(caret)).getStartOffset();
         String found = operatorPrefix(editor.getDocument().getText(start, caret - start));
         if (found == null && summoned && NO_OPERATOR.matcher(editor.getDocument().getText(start, caret - start)).matches()) {
            found = "";
         }
         if (found == null || found.length() < PREFIX_LENGTH && !summoned) {
            return;
         }
         List<Entry> entries = matches(found);
         // With nothing left to complete, Return should go straight to the next line.
         boolean complete = entries.size() == 1 && entries.getFirst().name().equals(found);
         if (entries.isEmpty() || complete) {
            return;
         }
         prefix = found;
         list.setListData(entries.toArray(Entry[]::new));
         list.setSelectedIndex(0);
         list.setVisibleRowCount(Math.min(8, entries.size()));
         Rectangle2D at = editor.modelToView2D(caret - found.length());
         if (at != null && editor.isShowing()) {
            popup.show(editor, (int) at.getX() - 10, (int) at.getMaxY() + 4);
         }
      }
      catch (BadLocationException e) {
         // The text changed before this ran. The next key will try again.
      }
   }

   private static List<Entry> matches(String prefix) {
      Map<String, Entry> entries = new LinkedHashMap<>();
      if (prefix.startsWith(".")) {
         List<Directives> directives = Directives.prefixMatchDirectives(prefix);
         if (directives != null) {
            directives.forEach(d -> entries.putIfAbsent(d.getName(), new Entry(d.getName(), d.getName(), d.getDescription())));
         }
      }
      else {
         List<Instruction> instructions = Globals.instructionSet.prefixMatchOperator(prefix);
         if (instructions != null) {
            instructions.forEach(i -> entries.putIfAbsent(i.getName(),
               new Entry(i.getName(), i.getExampleFormat(), i.getDescription())));
         }
      }
      return new ArrayList<>(entries.values());
   }

   private static final class Row extends DefaultListCellRenderer {
      private static final long serialVersionUID = 1L;
      private final JPanel panel = new JPanel(new BorderLayout(16, 0));
      private final JLabel description = new JLabel();

      Row() {
         panel.setBorder(BorderFactory.createEmptyBorder(3, 10, 3, 10));
         panel.add(description, BorderLayout.CENTER);
      }

      @Override
      public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected, boolean focus) {
         super.getListCellRendererComponent(list, "", index, selected, false);
         Entry entry = (Entry) value;
         setText(entry.example());
         setFont(Theme.mono(12));
         setOpaque(false);
         setPreferredSize(new Dimension(190, 20));
         panel.add(this, BorderLayout.WEST);
         description.setText(entry.description());
         description.setFont(Theme.ui(12));
         description.setForeground(Theme.get().muted());
         description.setPreferredSize(new Dimension(360, 20));
         panel.setBackground(selected ? Theme.get().selection() : Theme.get().surface());
         return panel;
      }
   }
}
