package mars.venus;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.EventQueue;
import java.awt.FlowLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.text.BadLocationException;
import mars.ErrorList;
import mars.Globals;
import mars.simulator.Simulator;
import mars.venus.ui.ConsoleInput;
import mars.venus.ui.MarsLookAndFeel;
import mars.venus.ui.Theme;

/** Assembler messages, and the running program's console with its input field. */
@SuppressWarnings("this-escape")
public class MessagesPane extends JTabbedPane {
   private static final long serialVersionUID = 1L;

   public static final int MAXIMUM_SCROLLED_CHARACTERS = Globals.maximumMessageCharacters;
   public static final int NUMBER_OF_CHARACTERS_TO_CUT = Globals.maximumMessageCharacters / 10;

   final JTextArea assemble = textArea();
   final JTextArea run = textArea();
   final JPanel assembleTab;
   final JPanel runTab;
   private final ConsoleInput input = new ConsoleInput();
   private final StringBuilder pendingRunOutput = new StringBuilder();
   private boolean runOutputFlushPending;

   public MessagesPane() {
      setMinimumSize(new Dimension(0, 120));
      assembleTab = tab(assemble, null);
      runTab = tab(run, input);
      addTab("Messages", assembleTab);
      addTab("Console", runTab);
      setToolTipTextAt(0, "Assembler and run messages. Click an error to go to its line");
      setToolTipTextAt(1, "What the running program prints and reads");
      assemble.addMouseListener(new MouseAdapter() {
         @Override
         public void mouseClicked(MouseEvent e) {
            openErrorAt(assemble.viewToModel2D(e.getPoint()));
         }
      });
      // Stop and Pause must also end a wait for input, or the simulator would never notice them.
      Simulator.getInstance().addStopListener(s -> EventQueue.invokeLater(input::interrupt));
      input.addPropertyChangeListener("waiting", e -> {
         if (Globals.getGui() != null) {
            Globals.getGui().updateStatus();
         }
      });
   }

   private static JTextArea textArea() {
      JTextArea area = new JTextArea() {
         private static final long serialVersionUID = 1L;

         @Override
         public void updateUI() {
            super.updateUI();
            setFont(Theme.mono(12));
         }
      };
      area.setEditable(false);
      area.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
      return area;
   }

   private static JPanel tab(JTextArea area, JComponent footer) {
      JPanel panel = new JPanel(new BorderLayout());
      JScrollPane scroller = new JScrollPane(area);
      scroller.setBorder(BorderFactory.createEmptyBorder());
      panel.add(scroller, BorderLayout.CENTER);
      JButton clear = new JButton("Clear");
      clear.putClientProperty(MarsLookAndFeel.VARIANT, "tool");
      clear.setToolTipText("Clear this text");
      clear.addActionListener(e -> area.setText(""));
      JPanel side = new JPanel(new FlowLayout(FlowLayout.CENTER, 6, 6)) {
         private static final long serialVersionUID = 1L;

         @Override
         public void updateUI() {
            super.updateUI();
            setBackground(Theme.get().surface());
         }
      };
      side.add(clear);
      panel.add(side, BorderLayout.EAST);
      if (footer != null) {
         panel.add(footer, BorderLayout.SOUTH);
      }
      return panel;
   }

   public ConsoleInput getConsoleInput() {
      return input;
   }

   private void openErrorAt(int offset) {
      String text;
      try {
         int line = assemble.getLineOfOffset(offset);
         int start = assemble.getLineStartOffset(line);
         text = assemble.getText(start, assemble.getLineEndOffset(line) - start);
      }
      catch (BadLocationException e) {
         return;
      }
      if (!text.startsWith(ErrorList.ERROR_MESSAGE_PREFIX) && !text.startsWith(ErrorList.WARNING_MESSAGE_PREFIX)) {
         return;
      }
      int separator = text.indexOf(ErrorList.MESSAGE_SEPARATOR);
      if (separator >= 0) {
         text = text.substring(0, separator);
      }
      int nameStart = text.indexOf(ErrorList.FILENAME_PREFIX);
      int nameEnd = text.lastIndexOf(ErrorList.LINE_PREFIX);
      if (nameStart < 0 || nameEnd < nameStart + ErrorList.FILENAME_PREFIX.length()) {
         return;
      }
      String file = text.substring(nameStart + ErrorList.FILENAME_PREFIX.length(), nameEnd).trim();
      int line = numberAfter(text, ErrorList.LINE_PREFIX, nameEnd);
      int column = numberAfter(text, ErrorList.POSITION_PREFIX, nameEnd);
      if (!file.isEmpty()) {
         selectEditorTextLine(file, line, column);
         selectErrorMessage(file, line, column);
      }
   }

   private static int numberAfter(String text, String marker, int from) {
      int start = text.indexOf(marker, from);
      if (start < 0) {
         return 0;
      }
      start += marker.length();
      int end = start;
      while (end < text.length() && Character.isDigit(text.charAt(end))) {
         end++;
      }
      return end == start ? 0 : Integer.parseInt(text.substring(start, end));
   }

   public void selectErrorMessage(String fileName, int line, int column) {
      String wanted = new File(fileName).getName() + ErrorList.LINE_PREFIX + line + ErrorList.POSITION_PREFIX + column;
      int at = assemble.getText().lastIndexOf(wanted);
      if (at < 0) {
         return;
      }
      try {
         int row = assemble.getLineOfOffset(at);
         assemble.select(assemble.getLineStartOffset(row), assemble.getLineEndOffset(row));
         assemble.getCaret().setSelectionVisible(true);
      }
      catch (BadLocationException e) {
         // The message scrolled away in the meantime.
      }
   }

   public void selectEditorTextLine(String fileName, int line, int column) {
      EditTabbedPane tabs = (EditTabbedPane) Globals.getGui().getMainPane().getEditTabbedPane();
      File file = new File(fileName);
      EditPane pane = tabs.getEditPaneForFile(file.getPath());
      if (pane != null) {
         tabs.setCurrentEditTab(pane);
      }
      else if (tabs.openFile(file)) {
         pane = tabs.getCurrentEditTab();
      }
      if (pane != null) {
         Globals.getGui().getMainPane().setSelectedComponent(tabs);
         pane.selectLine(line, column);
      }
   }

   public JTextArea getAssembleTextArea() {
      return assemble;
   }

   /** The console text. The clear-screen syscall empties it. */
   public JTextArea getRunTextArea() {
      return run;
   }

   public void postMarsMessage(String message) {
      assemble.append(message);
      trim(assemble);
      assemble.setCaretPosition(assemble.getDocument().getLength());
      setSelectedComponent(assembleTab);
   }

   /** May be called from any thread. Output is gathered so a fast program cannot flood the display. */
   public void postRunMessage(String message) {
      synchronized (pendingRunOutput) {
         pendingRunOutput.append(message);
         int excess = pendingRunOutput.length() - MAXIMUM_SCROLLED_CHARACTERS;
         if (excess > 0) {
            pendingRunOutput.delete(0, excess);
         }
         if (runOutputFlushPending) {
            return;
         }
         runOutputFlushPending = true;
      }
      SwingUtilities.invokeLater(() -> {
         setSelectedComponent(runTab);
         flushRunOutput();
      });
   }

   private void flushRunOutput() {
      String text;
      synchronized (pendingRunOutput) {
         text = pendingRunOutput.toString();
         pendingRunOutput.setLength(0);
         runOutputFlushPending = false;
      }
      run.append(text);
      trim(run);
      run.setCaretPosition(run.getDocument().getLength());
   }

   private static void trim(JTextArea area) {
      int excess = area.getDocument().getLength() - MAXIMUM_SCROLLED_CHARACTERS;
      if (excess > 0) {
         area.replaceRange("", 0, Math.max(NUMBER_OF_CHARACTERS_TO_CUT, excess));
      }
   }

   public void selectMarsMessageTab() {
      setSelectedComponent(assembleTab);
   }

   public void selectRunMessageTab() {
      setSelectedComponent(runTab);
   }

   /** Asks for a line in a dialog. Called by the input syscalls when that setting is on. */
   public String getInputString(String prompt) {
      String[] result = {""};
      Runnable ask = () -> {
         JOptionPane pane = new JOptionPane(prompt, JOptionPane.QUESTION_MESSAGE, JOptionPane.DEFAULT_OPTION);
         pane.setWantsInput(true);
         JDialog dialog = pane.createDialog(Globals.getGui(), "Program Input");
         dialog.setVisible(true);
         result[0] = pane.getInputValue() instanceof String s && pane.getInputValue() != JOptionPane.UNINITIALIZED_VALUE
            ? s : "";
      };
      if (SwingUtilities.isEventDispatchThread()) {
         ask.run();
      }
      else {
         try {
            SwingUtilities.invokeAndWait(ask);
         }
         catch (InterruptedException e) {
            Thread.currentThread().interrupt();
         }
         catch (java.lang.reflect.InvocationTargetException e) {
            result[0] = "";
         }
      }
      postRunMessage(Globals.userInputAlert + result[0] + "\n");
      return result[0];
   }

   /**
    * Waits for input from the console field. Called on the simulator thread, which holds the memory
    * and registers lock; waiting on that lock lets go of it meanwhile.
    * @param maxLength most characters to return, or -1 for a whole line
    */
   public String getInputString(int maxLength) {
      String[] response = {null};
      EventQueue.invokeLater(() -> {
         setSelectedComponent(runTab);
         flushRunOutput();
         input.request(maxLength, text -> {
            run.append(text);
            run.setCaretPosition(run.getDocument().getLength());
            synchronized (Globals.memoryAndRegistersLock) {
               response[0] = text;
               Globals.memoryAndRegistersLock.notifyAll();
            }
         });
      });
      synchronized (Globals.memoryAndRegistersLock) {
         try {
            while (response[0] == null) {
               Globals.memoryAndRegistersLock.wait();
            }
            return response[0];
         }
         catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return "";
         }
      }
   }
}
