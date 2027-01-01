package mars.venus.ui;

import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;

/** Find and replace, along the top of the editor. Return finds the next match and Esc closes. */
public final class FindBar extends JPanel {
   private static final long serialVersionUID = 1L;

   private final CodeEditor editor;
   private final JTextField wanted = field("Find");
   private final JTextField replacement = field("Replace with");
   private final JCheckBox matchCase = new JCheckBox("Match case", true);
   private final JLabel result = new JLabel();
   private boolean failed;

   public FindBar(CodeEditor editor) {
      super(new FlowLayout(FlowLayout.LEADING, 8, 8));
      this.editor = editor;
      wanted.addActionListener(e -> find());
      replacement.addActionListener(e -> replace());
      add(new JLabel("Find"));
      add(wanted);
      add(new JLabel("Replace"));
      add(replacement);
      add(button("Replace", this::replace));
      add(button("Replace All", this::replaceAll));
      add(matchCase);
      add(result);
      setVisible(false);
   }

   @Override
   public void updateUI() {
      super.updateUI();
      if (result != null) {
         colorResult();
      }
   }

   private void colorResult() {
      result.setForeground(failed ? Theme.get().error() : Theme.get().muted());
   }

   private JTextField field(String name) {
      JTextField field = new JTextField();
      field.setPreferredSize(new Dimension(170, 28));
      field.getAccessibleContext().setAccessibleName(name);
      field.addKeyListener(new KeyAdapter() {
         @Override
         public void keyPressed(KeyEvent e) {
            if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
               close();
               e.consume();
            }
         }
      });
      CocoaKeys.install(field);
      return field;
   }

   private static JComponent button(String label, Runnable action) {
      JButton button = new JButton(label);
      button.addActionListener(e -> action.run());
      return button;
   }

   /** Shows the bar, looking for the selected text if there is some on a single line. */
   public void open() {
      String selected = editor.getSelectedText();
      if (selected != null && !selected.contains("\n")) {
         wanted.setText(selected);
      }
      result.setText("");
      setVisible(true);
      wanted.selectAll();
      wanted.requestFocusInWindow();
   }

   public void findAgain() {
      if (wanted.getText().isEmpty()) {
         open();
      }
      else {
         find();
      }
   }

   private void close() {
      setVisible(false);
      editor.requestFocusInWindow();
   }

   private void find() {
      say(editor.find(wanted.getText(), matchCase.isSelected()));
   }

   private void replace() {
      say(editor.replace(wanted.getText(), replacement.getText(), matchCase.isSelected()));
   }

   private void replaceAll() {
      int count = editor.replaceAll(wanted.getText(), replacement.getText(), matchCase.isSelected());
      failed = count == 0;
      colorResult();
      result.setText(count == 0 ? "Not found" : "Replaced " + count);
   }

   private void say(int outcome) {
      failed = outcome == CodeEditor.NOT_FOUND;
      colorResult();
      result.setText(switch (outcome) {
         case CodeEditor.NOT_FOUND -> "Not found";
         case CodeEditor.WRAPPED -> "Back to the top";
         case CodeEditor.REPLACED_LAST -> "Replaced the last one";
         default -> "";
      });
   }
}
