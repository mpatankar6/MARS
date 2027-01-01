package mars.venus;

import java.awt.BorderLayout;
import java.awt.Point;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.Element;
import mars.venus.ui.CodeEditor;
import mars.venus.ui.FindBar;

/** One open file: its editor, find bar, and place in the save cycle. */
@SuppressWarnings("this-escape")
public class EditPane extends JPanel {
   private static final long serialVersionUID = 1L;

   private final VenusUI mainUI;
   private final CodeEditor editor;
   private final FindBar findBar;
   private final JLabel caretPosition = new JLabel();
   private final transient FileStatus fileStatus = new FileStatus();

   public EditPane(VenusUI mainUI) {
      super(new BorderLayout());
      this.mainUI = mainUI;
      editor = new CodeEditor(mainUI::updateUndoState);
      findBar = new FindBar(editor);
      editor.getDocument().addDocumentListener(new DocumentListener() {
         @Override public void insertUpdate(DocumentEvent e) { edited(); }
         @Override public void removeUpdate(DocumentEvent e) { edited(); }
         @Override public void changedUpdate(DocumentEvent e) { }
      });
      editor.addCaretListener(e -> displayCaretPosition(e.getDot()));
      JPanel info = new JPanel(new BorderLayout());
      info.setBorder(BorderFactory.createEmptyBorder(4, 12, 4, 12));
      info.add(caretPosition, BorderLayout.WEST);
      displayCaretPosition(0);
      add(findBar, BorderLayout.NORTH);
      add(editor.scroller(), BorderLayout.CENTER);
      add(info, BorderLayout.SOUTH);
   }

   /** Moves the file, and the application's idea of it, to the matching edited state. */
   private void edited() {
      if (FileStatus.get() == FileStatus.OPENING) {
         setFileStatus(FileStatus.NOT_EDITED);
         FileStatus.set(FileStatus.NOT_EDITED);
         return;
      }
      switch (getFileStatus()) {
         case FileStatus.NEW_NOT_EDITED -> setFileStatus(FileStatus.NEW_EDITED);
         case FileStatus.NOT_EDITED -> setFileStatus(FileStatus.EDITED);
         default -> { }
      }
      mainUI.editor.setTitle(getPathname(), getFilename(), getFileStatus());
      FileStatus.setEdited(true);
      switch (FileStatus.get()) {
         case FileStatus.NEW_NOT_EDITED -> FileStatus.set(FileStatus.NEW_EDITED);
         case FileStatus.NEW_EDITED -> { }
         default -> FileStatus.set(FileStatus.EDITED);
      }
      mainUI.getMainPane().getExecutePane().clearPane();
   }

   public CodeEditor getEditor() {
      return editor;
   }

   public FindBar getFindBar() {
      return findBar;
   }

   public void setSourceCode(String source) {
      editor.load(source);
   }

   public int getSourceLineCount() {
      return (int) getSource().lines().count();
   }

   public String getSource() {
      return editor.getText();
   }

   public void setFileStatus(int status) {
      fileStatus.setFileStatus(status);
   }

   public int getFileStatus() {
      return fileStatus.getFileStatus();
   }

   public String getFilename() {
      return fileStatus.getFilename();
   }

   public String getPathname() {
      return fileStatus.getPathname();
   }

   public void setPathname(String pathname) {
      fileStatus.setPathname(pathname);
   }

   public boolean hasUnsavedEdits() {
      return fileStatus.hasUnsavedEdits();
   }

   public boolean isNew() {
      return fileStatus.isNew();
   }

   public void updateStaticFileStatus() {
      fileStatus.updateStaticFileStatus();
   }

   private void displayCaretPosition(int position) {
      Point p = convertStreamPositionToLineColumn(position);
      caretPosition.setText("Line " + p.y + ", column " + p.x);
   }

   /** Column as x and line as y, both counted from 1. */
   public Point convertStreamPositionToLineColumn(int position) {
      Element lines = editor.getDocument().getDefaultRootElement();
      int line = lines.getElementIndex(position);
      return new Point(position - lines.getElement(line).getStartOffset() + 1, line + 1);
   }

   /** Selects a line, counted from 1, and brings it into view. */
   public void selectLine(int line) {
      Element lines = editor.getDocument().getDefaultRootElement();
      if (line >= 1 && line <= lines.getElementCount()) {
         Element element = lines.getElement(line - 1);
         editor.select(element.getStartOffset(), Math.min(element.getEndOffset() - 1, editor.getDocument().getLength()));
         editor.getCaret().setSelectionVisible(true);
         editor.requestFocusInWindow();
      }
   }

   public void selectLine(int line, int column) {
      selectLine(line);
   }
}
