package mars.venus.ui;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.geom.Rectangle2D;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultEditorKit;
import javax.swing.text.Document;
import javax.swing.text.Element;
import javax.swing.text.PlainView;
import javax.swing.text.Segment;
import javax.swing.text.Utilities;
import javax.swing.text.View;

/** The source editor: highlighting, line numbers, grouped undo, auto-indent and completion. */
public final class CodeEditor extends JTextArea {
   private static final long serialVersionUID = 1L;

   public static final int TAB_SIZE = 8;

   public static final int NOT_FOUND = 0;
   public static final int FOUND = 1;
   public static final int WRAPPED = 2;
   public static final int REPLACED = 3;
   public static final int REPLACED_LAST = 4;

   private final transient EditHistory history;
   private final LineNumbers lineNumbers = new LineNumbers();
   private final JScrollPane scroller;
   private final transient Completion completion;

   public CodeEditor(Runnable historyChanged) {
      history = new EditHistory(historyChanged);
      setOpaque(false);
      setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
      setDragEnabled(true);
      getDocument().addUndoableEditListener(history);
      getActionMap().put(DefaultEditorKit.insertBreakAction, new AbstractAction() {
         private static final long serialVersionUID = 1L;

         @Override
         public void actionPerformed(ActionEvent e) {
            replaceSelection("\n" + indent());
         }
      });
      addCaretListener(e -> {
         repaint();
         lineNumbers.repaint();
      });
      getDocument().addDocumentListener(new DocumentListener() {
         @Override public void insertUpdate(DocumentEvent e) { lineNumbers.revalidate(); lineNumbers.repaint(); }
         @Override public void removeUpdate(DocumentEvent e) { insertUpdate(e); }
         @Override public void changedUpdate(DocumentEvent e) { }
      });
      completion = new Completion(this);
      CocoaKeys.install(this);
      scroller = new JScrollPane(this);
      scroller.setBorder(BorderFactory.createEmptyBorder());
      scroller.setRowHeaderView(lineNumbers);
      setFont(Theme.mono(12));
      setTabSize(TAB_SIZE);
      getCaret().setBlinkRate(500);
   }

   public JScrollPane scroller() {
      return scroller;
   }

   public EditHistory history() {
      return history;
   }

   /** Replaces the whole text without leaving anything to undo. */
   public void load(String source) {
      setText(source);
      history.discardAllEdits();
      setCaretPosition(0);
   }

   private String indent() {
      Element lines = getDocument().getDefaultRootElement();
      int start = lines.getElement(lines.getElementIndex(getSelectionStart())).getStartOffset();
      try {
         String before = getDocument().getText(start, getSelectionStart() - start);
         int end = 0;
         while (end < before.length() && (before.charAt(end) == ' ' || before.charAt(end) == '\t')) {
            end++;
         }
         return before.substring(0, end);
      }
      catch (BadLocationException e) {
         return "";
      }
   }

   public int find(String wanted, boolean caseSensitive) {
      String source = getText();
      String target = wanted;
      if (!caseSensitive) {
         source = source.toLowerCase();
         target = target.toLowerCase();
      }
      if (target.isEmpty()) {
         return NOT_FOUND;
      }
      int from = getSelectionEnd();
      int at = source.indexOf(target, from);
      int result = FOUND;
      if (at < 0) {
         at = source.indexOf(target);
         result = WRAPPED;
      }
      if (at < 0) {
         return NOT_FOUND;
      }
      select(at, at + target.length());
      getCaret().setSelectionVisible(true);
      return result;
   }

   public int replace(String wanted, String replacement, boolean caseSensitive) {
      String selected = getSelectedText();
      boolean matches = selected != null && !wanted.isEmpty()
         && (caseSensitive ? selected.equals(wanted) : selected.equalsIgnoreCase(wanted));
      if (!matches) {
         return find(wanted, caseSensitive);
      }
      history.asOne(() -> replaceSelection(replacement));
      return find(wanted, caseSensitive) == NOT_FOUND ? REPLACED_LAST : REPLACED;
   }

   public int replaceAll(String wanted, String replacement, boolean caseSensitive) {
      if (wanted.isEmpty()) {
         return 0;
      }
      String source = getText();
      String searched = caseSensitive ? source : source.toLowerCase();
      String target = caseSensitive ? wanted : wanted.toLowerCase();
      StringBuilder result = new StringBuilder();
      int count = 0;
      int from = 0;
      for (int at; (at = searched.indexOf(target, from)) >= 0; from = at + target.length()) {
         result.append(source, from, at).append(replacement);
         count++;
      }
      if (count > 0) {
         int caret = getCaretPosition();
         String replaced = result.append(source.substring(from)).toString();
         history.asOne(() -> setText(replaced));
         setCaretPosition(Math.min(caret, getDocument().getLength()));
      }
      return count;
   }

   @Override
   public void updateUI() {
      setUI(new CodeUI());
      setOpaque(false);
      if (completion != null) {
         completion.updateUI();
      }
   }

   @Override
   protected void paintComponent(Graphics g) {
      g.setColor(Theme.get().surface());
      g.fillRect(0, 0, getWidth(), getHeight());
      if (isEditable()) {
         try {
            Rectangle2D caret = modelToView2D(getCaretPosition());
            if (caret != null) {
               g.setColor(Theme.get().currentLine());
               g.fillRect(0, (int) caret.getY(), getWidth(), (int) Math.ceil(caret.getHeight()));
            }
         }
         catch (BadLocationException e) {
            // The caret is between documents. There is no line to mark.
         }
      }
      super.paintComponent(g);
   }

   private static final class CodeUI extends MarsLookAndFeel.FlatArea {
      @Override
      public View create(Element element) {
         return new CodeView(element);
      }
   }

   private static final class CodeView extends PlainView {
      CodeView(Element element) {
         super(element);
      }

      @Override
      protected float drawUnselectedText(Graphics2D g, float x, float y, int p0, int p1) throws BadLocationException {
         return draw(g, x, y, p0, p1);
      }

      @Override
      protected float drawSelectedText(Graphics2D g, float x, float y, int p0, int p1) throws BadLocationException {
         return draw(g, x, y, p0, p1);
      }

      private float draw(Graphics2D g, float x, float y, int p0, int p1) throws BadLocationException {
         Document document = getDocument();
         Element root = document.getDefaultRootElement();
         Element line = root.getElement(root.getElementIndex(p0));
         int start = line.getStartOffset();
         String text = document.getText(start, Math.min(line.getEndOffset(), document.getLength()) - start);
         Font font = g.getFont();
         int at = p0;
         for (MipsSyntax.Span span : MipsSyntax.spans(text)) {
            int from = Math.max(at, start + span.start());
            int to = Math.min(p1, start + span.end());
            if (from < to) {
               x = part(g, font, MipsSyntax.Kind.PLAIN, x, y, at, from);
               x = part(g, font, span.kind(), x, y, from, to);
               at = to;
            }
         }
         x = part(g, font, MipsSyntax.Kind.PLAIN, x, y, at, p1);
         g.setFont(font);
         return x;
      }

      private float part(Graphics2D g, Font font, MipsSyntax.Kind kind, float x, float y, int from, int to)
            throws BadLocationException {
         if (from >= to) {
            return x;
         }
                  Segment segment = new Segment();
         getDocument().getText(from, to - from, segment);
         g.setColor(MipsSyntax.color(kind));
         return Utilities.drawTabbedText(segment, x, y, g, this, from);
      }
   }

   private final class LineNumbers extends JComponent {
      private static final long serialVersionUID = 1L;

      @Override
      public Dimension getPreferredSize() {
         int digits = Math.max(3, String.valueOf(getLineCount()).length());
         FontMetrics metrics = getFontMetrics(CodeEditor.this.getFont());
         return new Dimension(metrics.charWidth('0') * digits + 24, CodeEditor.this.getPreferredSize().height);
      }

      @Override
      protected void paintComponent(Graphics graphics) {
         Graphics2D g = Theme.smooth(graphics);
         Palette p = Theme.get();
         Rectangle clip = g.getClipBounds();
         g.setColor(p.surface());
         g.fill(clip);
         g.setFont(CodeEditor.this.getFont());
         FontMetrics metrics = g.getFontMetrics();
         Element lines = getDocument().getDefaultRootElement();
         int height = CodeEditor.this.getFontMetrics(CodeEditor.this.getFont()).getHeight();
         int top = CodeEditor.this.getInsets().top;
         int current = lines.getElementIndex(getCaretPosition());
         int first = Math.max(0, (clip.y - top) / height);
         int last = Math.min(lines.getElementCount() - 1, (clip.y + clip.height - top) / height);
         for (int i = first; i <= last; i++) {
            String number = String.valueOf(i + 1);
            Color color = i == current ? p.text() : p.faint();
            g.setColor(color);
            g.drawString(number, getWidth() - 12 - metrics.stringWidth(number), top + i * height + metrics.getAscent());
         }
         g.dispose();
      }
   }
}
