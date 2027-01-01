package mars.venus;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.KeyboardFocusManager;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.RoundRectangle2D;
import java.io.File;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;
import javax.swing.text.JTextComponent;
import mars.Globals;
import mars.Settings;
import mars.mips.dump.DumpFormatLoader;
import mars.venus.ui.Glyph;
import mars.venus.ui.MarsIcon;
import mars.venus.ui.MarsLookAndFeel;
import mars.venus.ui.SystemAppearance;
import mars.venus.ui.Theme;

/** The MARS window, its menus, and which commands are available when. */
@SuppressWarnings({"serial", "this-escape"})
public class VenusUI extends JFrame {
   private static final long serialVersionUID = 1L;
   private static final int COMMAND = GraphicsEnvironment.isHeadless() ? InputEvent.CTRL_DOWN_MASK
      : Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();

   private static int menuState = FileStatus.NO_FILE;
   private static boolean reset = true;
   private static boolean started;

   final transient Editor editor;
   final MainPane mainPane;
   final MessagesPane messagesPane;
   final RegistersPane registersPane;

   private final StatusLight status = new StatusLight();
   private final JCheckBoxMenuItem valueBaseItem;
   private final JCheckBoxMenuItem addressBaseItem;
   private JButton assembleButton;
   private JButton goButton;

   private final Action newFile = action("New", "Start a new file", key(KeyEvent.VK_N), () -> editor().newFile());
   private final Action open = action("Open\u2026", "Open a file", key(KeyEvent.VK_O), () -> editor().open());
   private final Action close = action("Close", "Close this file", key(KeyEvent.VK_W), () -> editor().close());
   private final Action closeAll = action("Close All", "Close every file", key(KeyEvent.VK_W, InputEvent.ALT_DOWN_MASK),
      () -> editor().closeAll());
   private final Action save = action("Save", "Save this file", key(KeyEvent.VK_S), () -> editor().save());
   private final Action saveAs = action("Save As\u2026", "Save this file under another name",
      key(KeyEvent.VK_S, InputEvent.SHIFT_DOWN_MASK), () -> editor().saveAs());
   private final Action saveAll = action("Save All", "Save every file", key(KeyEvent.VK_S, InputEvent.ALT_DOWN_MASK),
      () -> editor().saveAll());
   private final Action dump = new FileDumpMemoryAction("Dump Memory\u2026", null,
      "Save machine code or data in a choice of formats", null, key(KeyEvent.VK_D), this);

   private final Action undo = action("Undo", "Undo the last edit", key(KeyEvent.VK_Z), () -> history(true));
   private final Action redo = action("Redo", "Redo the last edit undone", key(KeyEvent.VK_Z, InputEvent.SHIFT_DOWN_MASK),
      () -> history(false));
   private final Action cut = action("Cut", "Cut", key(KeyEvent.VK_X), () -> onText(JTextComponent::cut));
   private final Action copy = action("Copy", "Copy", key(KeyEvent.VK_C), () -> onText(JTextComponent::copy));
   private final Action paste = action("Paste", "Paste", key(KeyEvent.VK_V), () -> onText(JTextComponent::paste));
   private final Action selectAll = action("Select All", "Select all", key(KeyEvent.VK_A),
      () -> onText(JTextComponent::selectAll));
   private final Action find = action("Find and Replace\u2026", "Find text in this file", key(KeyEvent.VK_F), () -> {
      mainPane().setSelectedComponent(mainPane().getEditTabbedPane());
      mainPane().getEditPane().getFindBar().open();
   });
   private final Action findNext = action("Find Next", "Find the same text again", key(KeyEvent.VK_G), () -> {
      mainPane().setSelectedComponent(mainPane().getEditTabbedPane());
      mainPane().getEditPane().getFindBar().findAgain();
   });

   private final Action showEdit = action("Edit", "Write the program", view(KeyEvent.VK_1), () -> {
      mainPane().setSelectedComponent(mainPane().getEditTabbedPane());
      if (mainPane().getEditPane() != null) {
         mainPane().getEditPane().getEditor().requestFocusInWindow();
      }
   });
   private final Action showExecute = action("Execute", "Watch the assembled program run", view(KeyEvent.VK_2),
      () -> mainPane().setSelectedComponent(mainPane().getExecutePane()));
   // Control, not Command, on every system: the Mac keeps Command-Tab for itself.
   private final Action nextFile = action("Next File", "Show the next open file",
      KeyStroke.getKeyStroke(KeyEvent.VK_TAB, InputEvent.CTRL_DOWN_MASK), () -> files().showNeighbor(1));
   private final Action previousFile = action("Previous File", "Show the previous open file",
      KeyStroke.getKeyStroke(KeyEvent.VK_TAB, InputEvent.CTRL_DOWN_MASK | InputEvent.SHIFT_DOWN_MASK),
      () -> files().showNeighbor(-1));

   // The simulator recognizes Go, Step, Pause and Stop by these names.
   private final Action assemble = new RunAssembleAction("Assemble", Glyph.ASSEMBLE,
      "Assemble the program and clear its breakpoints", null, function(KeyEvent.VK_F3), this);
   private final Action go = new RunGoAction("Go", Glyph.RUN, "Run the program", null, function(KeyEvent.VK_F5), this);
   private final Action step = new RunStepAction("Step", Glyph.STEP, "Run one instruction", null, function(KeyEvent.VK_F7), this);
   private final Action backstep = new RunBackstepAction("Backstep", Glyph.BACK, "Undo one instruction", null,
      function(KeyEvent.VK_F8), this);
   private final Action pause = new RunPauseAction("Pause", Glyph.PAUSE, "Pause the program", null, function(KeyEvent.VK_F9), this);
   private final Action stop = new RunStopAction("Stop", Glyph.STOP, "Stop the program", null, function(KeyEvent.VK_F11), this);
   private final Action resetAction = new RunResetAction("Reset", Glyph.RESET, "Put memory and registers back to the start",
      null, function(KeyEvent.VK_F12), this);
   private final Action toggleBreakpoints = action("Turn Breakpoints Off or On", "Ignore breakpoints without clearing them",
      key(KeyEvent.VK_T), () -> mainPane().getExecutePane().getTextSegmentWindow().toggleBreakpoints());
   private final Action clearBreakpoints;

   private final Action memoryConfiguration = new SettingsMemoryConfigurationAction("Memory Configuration\u2026", null,
      "Where each segment of memory begins", null, null, this);
   private final Action delayedBranching = new SettingsDelayedBranchingAction("Delayed Branching", null,
      "Run the instruction after a branch before branching", null, null, this);
   /** Builds the window without showing it. */
   public VenusUI(String title) {
      super(title);
      Globals.setGui(this);
      Globals.initialize(true);
      editor = new Editor(this);
      setIconImages(MarsIcon.windowIcons());

      RegistersWindow registers = new RegistersWindow();
      Coprocessor1Window coprocessor1 = new Coprocessor1Window();
      Coprocessor0Window coprocessor0 = new Coprocessor0Window();
      registersPane = new RegistersPane(this, registers, coprocessor1, coprocessor0);
      mainPane = new MainPane(this, editor, registers, coprocessor1, coprocessor0);
      messagesPane = new MessagesPane();
      clearBreakpoints = new RunClearBreakpointsAction("Clear Breakpoints", null, "Remove every breakpoint", null,
         key(KeyEvent.VK_K), this);

      Settings settings = Globals.getSettings();
      valueBaseItem = check("Hexadecimal Values", settings.getBooleanSetting(Settings.DISPLAY_VALUES_IN_HEX), on -> {
         mainPane.getExecutePane().getValueDisplayBaseChooser().setSelected(on);
         settings.setBooleanSetting(Settings.DISPLAY_VALUES_IN_HEX, on);
      });
      addressBaseItem = check("Hexadecimal Addresses", settings.getBooleanSetting(Settings.DISPLAY_ADDRESSES_IN_HEX), on -> {
         mainPane.getExecutePane().getAddressDisplayBaseChooser().setSelected(on);
         settings.setBooleanSetting(Settings.DISPLAY_ADDRESSES_IN_HEX, on);
      });
      mainPane.getExecutePane().getValueDisplayBaseChooser().setSettingsMenuItem(valueBaseItem);
      mainPane.getExecutePane().getAddressDisplayBaseChooser().setSettingsMenuItem(addressBaseItem);

      setJMenuBar(menus());
      setContentPane(layOut());
      integrateWithDesktop();
      KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(this::switchFile);
      FileStatus.reset();
      FileStatus.set(FileStatus.NO_FILE);

      setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
      addWindowListener(new WindowAdapter() {
         @Override
         public void windowClosing(WindowEvent e) {
            quit();
         }

         @Override
         public void windowActivated(WindowEvent e) {
            SystemAppearance.recheck();
         }
      });
      getRootPane().putClientProperty("apple.awt.transparentTitleBar", Boolean.TRUE);
      Theme.onChange(this::restyle);
      restyle();
      Rectangle screen = GraphicsEnvironment.isHeadless() ? new Rectangle(1440, 900)
         : GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
      setMinimumSize(new Dimension(820, 560));
      setSize(Math.min(1380, screen.width), Math.min(900, screen.height));
      setLocationRelativeTo(null);
   }

   // Field initializers cannot name fields assigned later, so the actions go through these.
   private Editor editor() {
      return editor;
   }

   private MainPane mainPane() {
      return mainPane;
   }

   private EditTabbedPane files() {
      return (EditTabbedPane) mainPane.getEditTabbedPane();
   }

   /**
    * Switches files on Control-Tab. Swing and Cocoa both use that key to move between controls, and
    * would take it before the menu saw it.
    */
   private boolean switchFile(KeyEvent e) {
      Component target = e.getComponent();
      if (target != this && SwingUtilities.getWindowAncestor(target) != this) {
         return false;
      }
      if (e.getID() == KeyEvent.KEY_TYPED) {
         return e.isControlDown() && (e.getKeyChar() == '\t' || e.getKeyChar() == '\u0019');
      }
      KeyStroke stroke = KeyStroke.getKeyStrokeForEvent(e);
      for (Action action : List.of(nextFile, previousFile)) {
         if (stroke.equals(action.getValue(Action.ACCELERATOR_KEY))) {
            if (action.isEnabled()) {
               action.actionPerformed(new ActionEvent(this, ActionEvent.ACTION_PERFORMED, null));
            }
            return true;
         }
      }
      return false;
   }

   private static KeyStroke key(int code) {
      return key(code, 0);
   }

   private static KeyStroke key(int code, int modifiers) {
      return KeyStroke.getKeyStroke(code, COMMAND | modifiers);
   }

   /** Command with a number on the Mac, where Option types characters, and Alt with one elsewhere. */
   private static KeyStroke view(int code) {
      return KeyStroke.getKeyStroke(code, Theme.MAC ? COMMAND : InputEvent.ALT_DOWN_MASK);
   }

   private static KeyStroke function(int code) {
      return KeyStroke.getKeyStroke(code, 0);
   }

   private static Action action(String name, String description, KeyStroke key, Runnable task) {
      AbstractAction action = new AbstractAction(name) {
         private static final long serialVersionUID = 1L;

         @Override
         public void actionPerformed(ActionEvent e) {
            task.run();
         }
      };
      action.putValue(Action.SHORT_DESCRIPTION, description);
      action.putValue(Action.ACCELERATOR_KEY, key);
      return action;
   }

   private static JCheckBoxMenuItem check(String name, boolean on, Consumer<Boolean> change) {
      JCheckBoxMenuItem item = new JCheckBoxMenuItem(name, on);
      item.addActionListener(e -> change.accept(item.isSelected()));
      return item;
   }

   private JMenuBar menus() {
      Settings settings = Globals.getSettings();
      JMenuBar bar = new JMenuBar();
      boolean canDump = !new DumpFormatLoader().loadDumpFormats().isEmpty();
      bar.add(menu("File", newFile, open, null, close, closeAll, save, saveAs, saveAll, null,
         canDump ? dump : null));
      bar.add(menu("Edit", undo, redo, null, cut, copy, paste, selectAll, null, find, findNext));
      bar.add(menu("Run", assemble, go, step, backstep, pause, stop, resetAction, null, clearBreakpoints, toggleBreakpoints));
      bar.add(menu("View", showEdit, showExecute, null, nextFile, previousFile, null,
         check("Labels", settings.getBooleanSetting(Settings.LABEL_WINDOW_VISIBILITY), on -> {
            mainPane.getExecutePane().setLabelWindowVisibility(on);
            settings.setBooleanSetting(Settings.LABEL_WINDOW_VISIBILITY, on);
         }),
         addressBaseItem, valueBaseItem));
      JCheckBoxMenuItem delayed = new JCheckBoxMenuItem(delayedBranching);
      delayed.setSelected(settings.getBooleanSetting(Settings.DELAYED_BRANCHING_ENABLED));
      bar.add(menu("Settings",
         check("Assemble Files on Opening", settings.getBooleanSetting(Settings.ASSEMBLE_ON_OPEN_ENABLED), on -> settings.setBooleanSetting(Settings.ASSEMBLE_ON_OPEN_ENABLED, on)),
         check("Assemble All Files in Folder", settings.getBooleanSetting(Settings.ASSEMBLE_ALL_ENABLED), on -> settings.setBooleanSetting(Settings.ASSEMBLE_ALL_ENABLED, on)),
         check("Treat Warnings as Errors", settings.getBooleanSetting(Settings.WARNINGS_ARE_ERRORS), on -> settings.setBooleanSetting(Settings.WARNINGS_ARE_ERRORS, on)),
         check("Start at \u201cmain\u201d if Defined", settings.getBooleanSetting(Settings.START_AT_MAIN), on -> settings.setBooleanSetting(Settings.START_AT_MAIN, on)),
         null,
         check("Allow Pseudo-instructions", settings.getBooleanSetting(Settings.EXTENDED_ASSEMBLER_ENABLED), on -> settings.setBooleanSetting(Settings.EXTENDED_ASSEMBLER_ENABLED, on)),
         delayed,
         check("Allow Self-modifying Code", settings.getBooleanSetting(Settings.SELF_MODIFYING_CODE_ENABLED),
            on -> settings.setBooleanSetting(Settings.SELF_MODIFYING_CODE_ENABLED, on)),
         null,
         check("Give the Program Arguments", settings.getBooleanSetting(Settings.PROGRAM_ARGUMENTS), on -> {
            settings.setBooleanSetting(Settings.PROGRAM_ARGUMENTS, on);
            TextSegmentWindow text = mainPane.getExecutePane().getTextSegmentWindow();
            if (on) {
               text.addProgramArgumentsPanel();
            }
            else {
               text.removeProgramArgumentsPanel();
            }
         }),
         check("Ask for Input in a Dialog", settings.getBooleanSetting(Settings.POPUP_SYSCALL_INPUT),
            on -> settings.setBooleanSetting(Settings.POPUP_SYSCALL_INPUT, on)),
         null,
         new SettingsExceptionHandlerAction("Exception Handler\u2026", null, "Assemble a handler with every program", null, null, this),
         memoryConfiguration));
      JMenu tools = new ToolLoader().buildToolsMenu();
      if (tools != null) {
         tools.setMnemonic(0);
         bar.add(tools);
      }
      JMenu help = menu("Help", new HelpHelpAction("MARS Help", null, "MIPS and MARS reference", null,
         function(KeyEvent.VK_F1), this));
      bar.add(help);
      if (!Theme.MAC) {
         // The Mac puts these two in the application menu.
         bar.getMenu(0).addSeparator();
         bar.getMenu(0).add(action("Exit", "Leave MARS", key(KeyEvent.VK_Q), this::quit));
         help.add(action("About MARS", "About this program", null, this::about));
      }
      return bar;
   }

   /** @param entries actions or menu items, with null for a dividing line */
   private static JMenu menu(String name, Object... entries) {
      JMenu menu = new JMenu(name);
      boolean divide = false;
      for (Object entry : entries) {
         if (entry == null) {
            divide = menu.getItemCount() > 0;
            continue;
         }
         if (divide) {
            menu.addSeparator();
            divide = false;
         }
         JMenuItem item = entry instanceof Action action ? new JMenuItem(action) : (JMenuItem) entry;
         item.setIcon(null);
         item.setToolTipText(null);
         menu.add(item);
      }
      return menu;
   }

   private JPanel layOut() {
      JPanel tools = new JPanel(new FlowLayout(FlowLayout.LEADING, 4, 0));
      assembleButton = button(assemble, "Assemble");
      goButton = button(go, "Run");
      tools.add(assembleButton);
      tools.add(goButton);
      tools.add(Box.createHorizontalStrut(6));
      for (Action action : List.of(backstep, step, pause, stop, resetAction)) {
         tools.add(button(action, null));
      }
      tools.add(Box.createHorizontalStrut(10));
      tools.add(RunSpeedPanel.getInstance());

      JPanel top = new JPanel(new BorderLayout());
      top.setBorder(BorderFactory.createEmptyBorder(2, 10, 8, 16));
      top.add(tools, BorderLayout.WEST);
      top.add(status, BorderLayout.EAST);

      JSplitPane left = new JSplitPane(JSplitPane.VERTICAL_SPLIT, mainPane, messagesPane);
      mainPane.setPreferredSize(new Dimension(1040, 590));
      messagesPane.setPreferredSize(new Dimension(1040, 230));
      left.setResizeWeight(0.75);
      registersPane.setPreferredSize(new Dimension(300, 800));
      registersPane.setMinimumSize(new Dimension(200, 0));
      mainPane.setMinimumSize(new Dimension(320, 160));
      JSplitPane whole = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, registersPane);
      whole.setResizeWeight(1);
      for (JSplitPane split : new JSplitPane[] {left, whole}) {
         split.setContinuousLayout(true);
      }
      JPanel content = new JPanel(new BorderLayout());
      content.add(top, BorderLayout.NORTH);
      content.add(whole, BorderLayout.CENTER);
      return content;
   }

   private static JButton button(Action action, String label) {
      JButton button = new JButton(action);
      button.setText(label);
      button.setFocusable(false);
      button.setIconTextGap(7);
      if (label == null) {
         button.putClientProperty(MarsLookAndFeel.VARIANT, "tool");
         button.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
         button.getAccessibleContext().setAccessibleName((String) action.getValue(Action.NAME));
      }
      KeyStroke key = (KeyStroke) action.getValue(Action.ACCELERATOR_KEY);
      button.setToolTipText(action.getValue(Action.SHORT_DESCRIPTION) + " (" + KeyEvent.getKeyText(key.getKeyCode()) + ")");
      return button;
   }

   private void integrateWithDesktop() {
      if (!Desktop.isDesktopSupported()) {
         return;
      }
      Desktop desktop = Desktop.getDesktop();
      if (desktop.isSupported(Desktop.Action.APP_ABOUT)) {
         desktop.setAboutHandler(e -> about());
      }
      if (desktop.isSupported(Desktop.Action.APP_QUIT_HANDLER)) {
         desktop.setQuitHandler((e, response) -> {
            if (editor.closeAll()) {
               response.performQuit();
            }
            else {
               response.cancelQuit();
            }
         });
      }
      if (desktop.isSupported(Desktop.Action.APP_OPEN_FILE)) {
         desktop.setOpenFileHandler(e -> e.getFiles().forEach(file -> ((EditTabbedPane) mainPane.getEditTabbedPane()).openFile(file)));
      }
   }

   private void quit() {
      if (editor.closeAll()) {
         System.exit(0);
      }
   }

   private void about() {
      JOptionPane.showMessageDialog(this, "MARS " + Globals.version + "\nMIPS Assembler and Runtime Simulator\n\n"
         + "Copyright " + Globals.copyrightYears + "\n" + Globals.copyrightHolders + "\n\n"
         + "The icon uses the Viking mosaic of Mars by NASA and the USGS.\n"
         + "Tool images are from the Tango Desktop Project, glyFX,\nKDE-Look crystalline-blue and Nuvola.",
         "About MARS", JOptionPane.INFORMATION_MESSAGE, new ImageIcon(MarsIcon.image(72)));
   }

   private void restyle() {
      setBackground(Theme.get().window());
      getContentPane().setBackground(Theme.get().window());
      updateStatus();
      repaint();
   }

   /** The text the Edit menu works on: whichever field has the keyboard, or else the source. */
   private void onText(Consumer<JTextComponent> command) {
      Component focused = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
      if (focused instanceof JTextComponent text) {
         command.accept(text);
      }
      else if (mainPane.getEditPane() != null) {
         command.accept(mainPane.getEditPane().getEditor());
      }
   }

   private void history(boolean back) {
      EditPane pane = mainPane.getEditPane();
      if (pane != null) {
         var history = pane.getEditor().history();
         if (back && history.canUndo()) {
            history.undo();
         }
         else if (!back && history.canRedo()) {
            history.redo();
         }
      }
   }

   void updateUndoState() {
      EditPane pane = mainPane == null ? null : mainPane.getEditPane();
      boolean editable = pane != null && menuState != FileStatus.RUNNING;
      undo.setEnabled(editable && pane.getEditor().history().canUndo());
      redo.setEnabled(editable && pane.getEditor().history().canRedo());
   }

   /** Enables the commands that make sense in a state from {@link FileStatus}. */
   public void setMenuState(int state) {
      menuState = state;
      boolean running = state == FileStatus.RUNNING;
      boolean file = state != FileStatus.NO_FILE && !running;
      boolean assembled = state == FileStatus.RUNNABLE || state == FileStatus.TERMINATED;
      enable(!running, newFile, open, delayedBranching, memoryConfiguration);
      enable(file, close, closeAll, save, saveAs, saveAll, find, findNext, nextFile, previousFile);
      enable(assembled, dump);
      enable(running, pause, stop);
      switch (state) {
         case FileStatus.NO_FILE, FileStatus.NEW_NOT_EDITED, FileStatus.NEW_EDITED -> {
            enable(false, assemble);
            enableRun(false);
         }
         case FileStatus.NOT_EDITED -> {
            enable(true, assemble);
            // With assemble-all, moving between files leaves the assembled program runnable.
            if (!Globals.getSettings().getBooleanSetting(Settings.ASSEMBLE_ALL_ENABLED)) {
               enableRun(false);
            }
         }
         case FileStatus.EDITED -> {
            enable(true, assemble);
            enableRun(false);
         }
         case FileStatus.RUNNABLE, FileStatus.TERMINATED -> {
            enable(true, assemble, resetAction, toggleBreakpoints);
            enable(state == FileStatus.RUNNABLE, go, step);
            enable(Globals.getSettings().getBackSteppingEnabled() && !Globals.program.getBackStepper().empty(), backstep);
         }
         case FileStatus.RUNNING -> enable(false, assemble, go, step, backstep, resetAction, toggleBreakpoints);
         case FileStatus.OPENING -> { }
         default -> throw new IllegalArgumentException("No such file status: " + state);
      }
      messagesPane.getConsoleInput().setRunning(running);
      if (state != FileStatus.RUNNING && state != FileStatus.RUNNABLE) {
         messagesPane.getConsoleInput().discardTypedAhead();
      }
      updateUndoState();
      updateStatus();
   }

   private void enableRun(boolean enabled) {
      enable(enabled, go, step, backstep, resetAction, toggleBreakpoints, clearBreakpoints);
   }

   private static void enable(boolean enabled, Action... actions) {
      for (Action action : actions) {
         action.setEnabled(enabled);
      }
   }

   /** One instruction is being run. Nothing else may start until it ends. */
   void setMenuStateStepping() {
      enable(false, assemble, go, step, backstep, resetAction);
      enable(true, stop);
   }

   void updateStatus() {
      if (assembleButton == null || messagesPane == null) {
         return;
      }
      // The next thing to do is the button that stands out.
      boolean canRun = go.isEnabled();
      emphasize(goButton, canRun);
      emphasize(assembleButton, !canRun && assemble.isEnabled());
      var p = Theme.get();
      if (messagesPane.getConsoleInput().isWaiting()) {
         status.show("Waiting for input", p.waiting());
         return;
      }
      switch (menuState) {
         case FileStatus.NO_FILE -> status.show("No file open", p.faint());
         case FileStatus.NEW_NOT_EDITED, FileStatus.NEW_EDITED -> status.show("Save to assemble", p.faint());
         case FileStatus.RUNNABLE -> status.show(started ? "Paused" : "Ready to run", started ? p.waiting() : p.good());
         case FileStatus.RUNNING -> status.show("Running", p.good());
         case FileStatus.TERMINATED -> status.show("Finished", p.muted());
         default -> status.show("Not assembled", p.faint());
      }
   }

   private static void emphasize(JButton button, boolean primary) {
      button.putClientProperty(MarsLookAndFeel.VARIANT, primary ? "primary" : null);
      button.setForeground(primary ? Theme.get().onAccent() : Theme.get().text());
      button.repaint();
   }

   /** Shows the file in the title bar the Mac way: its icon, and a dot in the close button if edited. */
   void showFile(String path, boolean edited) {
      File file = path == null || path.isEmpty() ? null : new File(path);
      getRootPane().putClientProperty("Window.documentFile", file != null && file.isAbsolute() ? file : null);
      getRootPane().putClientProperty("Window.documentModified", edited);
   }

   public static int getMenuState() {
      return menuState;
   }

   public static void setReset(boolean value) {
      reset = value;
   }

   public static boolean getReset() {
      return reset;
   }

   public static void setStarted(boolean value) {
      started = value;
   }

   public static boolean getStarted() {
      return started;
   }

   public Editor getEditor() {
      return editor;
   }

   public MainPane getMainPane() {
      return mainPane;
   }

   public MessagesPane getMessagesPane() {
      return messagesPane;
   }

   public RegistersPane getRegistersPane() {
      return registersPane;
   }

   public JCheckBoxMenuItem getValueDisplayBaseMenuItem() {
      return valueBaseItem;
   }

   public JCheckBoxMenuItem getAddressDisplayBaseMenuItem() {
      return addressBaseItem;
   }

   public Action getRunAssembleAction() {
      return assemble;
   }

   /** What the program is doing, in words with a colored dot. */
   private static final class StatusLight extends JLabel {
      private static final long serialVersionUID = 1L;
      private Color light = Color.GRAY;

      StatusLight() {
         setBorder(BorderFactory.createEmptyBorder(0, 18, 0, 0));
      }

      void show(String text, Color light) {
         this.light = light;
         setForeground(Theme.get().muted());
         setText(text);
         repaint();
      }

      @Override
      protected void paintComponent(Graphics graphics) {
         super.paintComponent(graphics);
         Graphics2D g = Theme.smooth(graphics);
         g.setColor(light);
         g.fill(new RoundRectangle2D.Double(3, getHeight() / 2.0 - 4, 8, 8, 8, 8));
         g.dispose();
      }
   }
}
