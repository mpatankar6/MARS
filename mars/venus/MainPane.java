package mars.venus;

import javax.swing.JComponent;
import javax.swing.JTabbedPane;

/** Switches between editing the program and watching it run. */
@SuppressWarnings("this-escape")
public class MainPane extends JTabbedPane {
   private static final long serialVersionUID = 1L;

   private final EditTabbedPane editor;
   private final ExecutePane execute;

   public MainPane(VenusUI mainUI, Editor editor, RegistersWindow registers, Coprocessor1Window coprocessor1,
         Coprocessor0Window coprocessor0) {
      this.editor = new EditTabbedPane(mainUI, editor, this);
      execute = new ExecutePane(mainUI, registers, coprocessor1, coprocessor0);
      addTab("Edit", this.editor);
      addTab("Execute", execute);
      setToolTipTextAt(0, "Write the program");
      setToolTipTextAt(1, "Watch the assembled program run");
   }

   public EditPane getEditPane() {
      return editor.getCurrentEditTab();
   }

   public JComponent getEditTabbedPane() {
      return editor;
   }

   public ExecutePane getExecutePane() {
      return execute;
   }

   public ExecutePane getExecuteTab() {
      return execute;
   }
}
