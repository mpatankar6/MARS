package mars.venus.ui;

import javax.swing.event.DocumentEvent;
import javax.swing.event.UndoableEditEvent;
import javax.swing.text.AbstractDocument;
import javax.swing.undo.CompoundEdit;
import javax.swing.undo.UndoManager;
import javax.swing.undo.UndoableEdit;

/** Undo that steps back by runs of typing, not by single letters. */
public final class EditHistory extends UndoManager {
   private static final long serialVersionUID = 1L;
   private static final long PAUSE_MILLIS = 1000;

   private final transient Runnable changed;
   private Run run;
   private int grouping;

   public EditHistory(Runnable changed) {
      this.changed = changed;
      setLimit(-1);
   }

   @Override
   public synchronized void undoableEditHappened(UndoableEditEvent e) {
      UndoableEdit edit = e.getEdit();
      if (run == null || !(grouping > 0 || run.continues(edit))) {
         run = new Run();
         run.addEdit(edit);
         addEdit(run);
      }
      else {
         run.addEdit(edit);
      }
      run.remember(edit);
      changed.run();
   }

   /** Makes everything done by the action a single undo step. */
   public void asOne(Runnable action) {
      if (grouping++ == 0) {
         run = null;
      }
      try {
         action.run();
      }
      finally {
         if (--grouping == 0) {
            run = null;
         }
      }
   }

   @Override
   public synchronized void undo() {
      run = null;
      super.undo();
      changed.run();
   }

   @Override
   public synchronized void redo() {
      run = null;
      super.redo();
      changed.run();
   }

   @Override
   public synchronized void discardAllEdits() {
      run = null;
      super.discardAllEdits();
      if (changed != null) {
         changed.run();
      }
   }

   private static final class Run extends CompoundEdit {
      private static final long serialVersionUID = 1L;
      private transient DocumentEvent.EventType type;
      private int nextOffset;
      private long time;

      boolean continues(UndoableEdit edit) {
         if (!(edit instanceof AbstractDocument.DefaultDocumentEvent e) || e.getLength() != 1
               || e.getType() != type || System.currentTimeMillis() - time > PAUSE_MILLIS) {
            return false;
         }
         return type == DocumentEvent.EventType.INSERT ? e.getOffset() == nextOffset
            : e.getOffset() == nextOffset || e.getOffset() == nextOffset - 1;
      }

      void remember(UndoableEdit edit) {
         time = System.currentTimeMillis();
         if (edit instanceof AbstractDocument.DefaultDocumentEvent e) {
            boolean single = e.getLength() == 1;
            type = single ? e.getType() : null;
            nextOffset = e.getType() == DocumentEvent.EventType.INSERT ? e.getOffset() + 1 : e.getOffset();
         }
      }

      @Override
      public void undo() {
         end();
         super.undo();
      }

      // A run stays open while typing continues, but must still count as undoable.
      @Override
      public boolean isInProgress() {
         return false;
      }
   }
}
