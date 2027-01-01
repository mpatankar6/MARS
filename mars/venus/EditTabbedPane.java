package mars.venus;

import java.awt.BorderLayout;
import java.awt.FileDialog;
import java.io.File;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import mars.Globals;
import mars.MIPSprogram;
import mars.ProcessingException;
import mars.Settings;
import mars.mips.hardware.RegisterFile;
import mars.venus.ui.Glyph;
import mars.venus.ui.MarsLookAndFeel;
import mars.venus.ui.Theme;

/** The open files, and opening, saving and closing them. */
@SuppressWarnings({"serial", "this-escape"})
public class EditTabbedPane extends JTabbedPane {
   private static final long serialVersionUID = 1L;

   private final VenusUI mainUI;
   private final Editor editor;
   private final MainPane mainPane;
   private File mostRecentlyOpened;

   public EditTabbedPane(VenusUI mainUI, Editor editor, MainPane mainPane) {
      this.mainUI = mainUI;
      this.editor = editor;
      this.mainPane = mainPane;
      setTabLayoutPolicy(SCROLL_TAB_LAYOUT);
      editor.setEditTabbedPane(this);
      addChangeListener(e -> {
         EditPane pane = getCurrentEditTab();
         if (pane != null) {
            if (assemblesAll()) {
               updateTitles(pane);
            }
            else {
               updateTitlesAndMenuState(pane);
               mainPane.getExecutePane().clearPane();
            }
            pane.getEditor().requestFocusInWindow();
         }
      });
   }

   private static boolean assemblesAll() {
      return Globals.getSettings().getBooleanSetting(Settings.ASSEMBLE_ALL_ENABLED);
   }

   public EditPane getCurrentEditTab() {
      return (EditPane) getSelectedComponent();
   }

   public void setCurrentEditTab(EditPane pane) {
      setSelectedComponent(pane);
   }

   /** Shows the file so many tabs along, going round at the ends. */
   void showNeighbor(int step) {
      mainPane.setSelectedComponent(this);
      if (getTabCount() > 0) {
         setSelectedIndex(Math.floorMod(getSelectedIndex() + step, getTabCount()));
         getCurrentEditTab().getEditor().requestFocusInWindow();
      }
   }

   private List<EditPane> panes() {
      List<EditPane> panes = new ArrayList<>();
      for (int i = 0; i < getTabCount(); i++) {
         panes.add((EditPane) getComponentAt(i));
      }
      return panes;
   }

   public EditPane getEditPaneForFile(String pathname) {
      return panes().stream().filter(pane -> pathname.equals(pane.getPathname())).findFirst().orElse(null);
   }

   private void addPane(EditPane pane) {
      addTab(pane.getFilename(), null, pane, pane.getPathname());
      setTabComponentAt(indexOfComponent(pane), new Head(pane));
   }

   @Override
   public void setTitleAt(int index, String title) {
      super.setTitleAt(index, title);
      if (getTabComponentAt(index) instanceof Head head) {
         head.label.setText(title);
      }
   }

   public void newFile() {
      EditPane pane = new EditPane(mainUI);
      String name = editor.getNextDefaultFilename();
      pane.setPathname(name);
      pane.setFileStatus(FileStatus.NEW_NOT_EDITED);
      addPane(pane);
      FileStatus.reset();
      FileStatus.setName(name);
      FileStatus.set(FileStatus.NEW_NOT_EDITED);
      RegisterFile.resetRegisters();
      VenusUI.setReset(true);
      mainPane.getExecutePane().clearPane();
      mainPane.setSelectedComponent(this);
      setSelectedComponent(pane);
      updateTitlesAndMenuState(pane);
      pane.getEditor().requestFocusInWindow();
   }

   /** Asks which file to open. */
   public boolean openFile() {
      FileDialog dialog = new FileDialog(mainUI, "Open", FileDialog.LOAD);
      dialog.setDirectory(editor.getCurrentOpenDirectory());
      if (Globals.getSettings().getBooleanSetting(Settings.ASSEMBLE_ON_OPEN_ENABLED) && mostRecentlyOpened != null) {
         dialog.setFile(mostRecentlyOpened.getName());
      }
      dialog.setMultipleMode(true);
      dialog.setVisible(true);
      for (File file : dialog.getFiles()) {
         editor.setCurrentOpenDirectory(file.getParent());
         Globals.getSettings().setLastOpenDirectory(file.getParent());
         if (openFile(file) && Globals.getSettings().getBooleanSetting(Settings.ASSEMBLE_ON_OPEN_ENABLED)) {
            mainUI.getRunAssembleAction().actionPerformed(null);
         }
      }
      return true;
   }

   /** Opens a file, or shows it if it is open already. Returns true if it was opened now. */
   public boolean openFile(File file) {
      try {
         file = file.getCanonicalFile();
      }
      catch (IOException e) {
         // The path as given will have to do.
      }
      EditPane open = getEditPaneForFile(file.getPath());
      if (open != null) {
         mainPane.setSelectedComponent(this);
         setSelectedComponent(open);
         updateTitles(open);
         return false;
      }
      MIPSprogram program = new MIPSprogram();
      try {
         program.readSource(file.getPath());
      }
      catch (ProcessingException e) {
         JOptionPane.showMessageDialog(mainUI, "\u201c" + file.getName() + "\u201d could not be read.",
            "Open", JOptionPane.ERROR_MESSAGE);
         return false;
      }
      EditPane pane = new EditPane(mainUI);
      pane.setPathname(file.getPath());
      FileStatus.setName(file.getPath());
      FileStatus.setFile(file);
      FileStatus.set(FileStatus.OPENING);
      Globals.program = program;
      StringBuilder source = new StringBuilder();
      program.getSourceList().forEach(line -> source.append(line).append('\n'));
      pane.setSourceCode(source.toString());
      pane.setFileStatus(FileStatus.NOT_EDITED);
      addPane(pane);
      setSelectedComponent(pane);
      FileStatus.setSaved(true);
      FileStatus.setEdited(false);
      FileStatus.set(FileStatus.NOT_EDITED);
      if (assemblesAll()) {
         updateTitles(pane);
      }
      else {
         updateTitlesAndMenuState(pane);
         mainPane.getExecutePane().clearPane();
      }
      mainPane.setSelectedComponent(this);
      pane.getEditor().requestFocusInWindow();
      mostRecentlyOpened = file;
      return true;
   }

   public boolean closeCurrentFile() {
      EditPane pane = getCurrentEditTab();
      if (pane != null) {
         if (!editsSavedOrAbandoned()) {
            return false;
         }
         remove(pane);
         mainPane.getExecutePane().clearPane();
         mainPane.setSelectedComponent(this);
      }
      return true;
   }

   /** Closes everything, offering to save. Returns false if something was left open. */
   public boolean closeAllFiles() {
      List<EditPane> panes = panes();
      if (panes.isEmpty()) {
         return true;
      }
      mainPane.getExecutePane().clearPane();
      mainPane.setSelectedComponent(this);
      List<EditPane> unsaved = panes.stream().filter(EditPane::hasUnsavedEdits).toList();
      boolean save = false;
      if (!unsaved.isEmpty()) {
         int choice = confirm(unsaved.size() == 1 ? "\u201c" + unsaved.getFirst().getFilename() + "\u201d" : unsaved.size() + " files");
         if (choice == JOptionPane.CANCEL_OPTION || choice == JOptionPane.CLOSED_OPTION) {
            return false;
         }
         save = choice == JOptionPane.YES_OPTION;
      }
      boolean all = true;
      for (EditPane pane : panes) {
         if (save && pane.hasUnsavedEdits()) {
            setSelectedComponent(pane);
            if (!saveCurrentFile()) {
               all = false;
               continue;
            }
         }
         remove(pane);
      }
      return all;
   }

   public boolean saveCurrentFile() {
      EditPane pane = getCurrentEditTab();
      if (!saveFile(pane)) {
         return false;
      }
      markSaved(pane);
      return true;
   }

   private void markSaved(EditPane pane) {
      FileStatus.setSaved(true);
      FileStatus.setEdited(false);
      FileStatus.set(FileStatus.NOT_EDITED);
      pane.setFileStatus(FileStatus.NOT_EDITED);
      setToolTipTextAt(indexOfComponent(pane), pane.getPathname());
      updateTitlesAndMenuState(pane);
   }

   private boolean saveFile(EditPane pane) {
      if (pane == null) {
         return false;
      }
      if (pane.isNew()) {
         File file = saveAsFile(pane);
         if (file != null) {
            pane.setPathname(file.getPath());
         }
         return file != null;
      }
      return write(pane, new File(pane.getPathname()));
   }

   private boolean write(EditPane pane, File file) {
      try {
         // The assembler reads source in the platform's encoding, so write it the same way.
         Files.writeString(file.toPath(), pane.getSource(), Charset.defaultCharset());
         return true;
      }
      catch (IOException e) {
         JOptionPane.showMessageDialog(mainUI, "\u201c" + file.getName() + "\u201d could not be saved.\n" + e.getMessage(),
            "Save", JOptionPane.ERROR_MESSAGE);
         return false;
      }
   }

   public boolean saveAsCurrentFile() {
      EditPane pane = getCurrentEditTab();
      File file = pane == null ? null : saveAsFile(pane);
      if (file == null) {
         return false;
      }
      FileStatus.setFile(file);
      FileStatus.setName(file.getPath());
      pane.setPathname(file.getPath());
      markSaved(pane);
      return true;
   }

   private File saveAsFile(EditPane pane) {
      FileDialog dialog = new FileDialog(mainUI, "Save As", FileDialog.SAVE);
      String parent = pane.isNew() ? null : new File(pane.getPathname()).getParent();
      dialog.setDirectory(parent == null ? editor.getCurrentSaveDirectory() : parent);
      dialog.setFile(pane.getFilename());
      dialog.setVisible(true);
      if (dialog.getFile() == null) {
         return null;
      }
      File file = new File(dialog.getDirectory(), dialog.getFile());
      // The Mac's own panel has already asked about replacing a file.
      if (!Theme.MAC && file.exists() && JOptionPane.showConfirmDialog(mainUI,
            "\u201c" + file.getName() + "\u201d already exists. Replace it?", "Save As",
            JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION) {
         return null;
      }
      if (!write(pane, file)) {
         return null;
      }
      editor.setCurrentSaveDirectory(file.getParent());
      Globals.getSettings().setLastSaveDirectory(file.getParent());
      return file;
   }

   public boolean saveAllFiles() {
      EditPane current = getCurrentEditTab();
      if (current == null) {
         return false;
      }
      boolean all = true;
      for (EditPane pane : panes()) {
         if (pane.hasUnsavedEdits()) {
            setCurrentEditTab(pane);
            if (saveFile(pane)) {
               pane.setFileStatus(FileStatus.NOT_EDITED);
               editor.setTitle(pane.getPathname(), pane.getFilename(), pane.getFileStatus());
            }
            else {
               all = false;
            }
         }
      }
      setCurrentEditTab(current);
      if (all) {
         markSaved(current);
      }
      return all;
   }

   private void remove(EditPane pane) {
      super.remove(pane);
      EditPane next = getCurrentEditTab();
      if (next == null) {
         FileStatus.reset();
         FileStatus.set(FileStatus.NO_FILE);
         editor.setTitle("", "", FileStatus.NO_FILE);
      }
      else {
         FileStatus.set(next.getFileStatus());
         updateTitlesAndMenuState(next);
      }
   }

   private void updateTitlesAndMenuState(EditPane pane) {
      editor.setTitle(pane.getPathname(), pane.getFilename(), pane.getFileStatus());
      pane.updateStaticFileStatus();
      mainUI.setMenuState(pane.getFileStatus());
   }

   private void updateTitles(EditPane pane) {
      editor.setTitle(pane.getPathname(), pane.getFilename(), pane.getFileStatus());
      boolean assembled = FileStatus.isAssembled();
      pane.updateStaticFileStatus();
      FileStatus.setAssembled(assembled);
   }

   /** Offers to save the current file. Returns true if it is now safe to close. */
   public boolean editsSavedOrAbandoned() {
      EditPane pane = getCurrentEditTab();
      if (pane == null || !pane.hasUnsavedEdits()) {
         return true;
      }
      return switch (confirm("\u201c" + pane.getFilename() + "\u201d")) {
         case JOptionPane.YES_OPTION -> saveCurrentFile();
         case JOptionPane.NO_OPTION -> true;
         default -> false;
      };
   }

   private int confirm(String what) {
      Object[] choices = {"Save", "Don\u2019t Save", "Cancel"};
      int choice = JOptionPane.showOptionDialog(mainUI, "Save the changes to " + what + "?\nOtherwise they will be lost.",
         "Unsaved Changes", JOptionPane.YES_NO_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE, null, choices, choices[0]);
      return choice == JOptionPane.CLOSED_OPTION ? JOptionPane.CANCEL_OPTION : choice;
   }

   /** A tab's name and close button. */
   private final class Head extends JPanel {
      private static final long serialVersionUID = 1L;
      private final JLabel label;

      Head(EditPane pane) {
         super(new BorderLayout(6, 0));
         setOpaque(false);
         label = new JLabel(pane.getFilename());
         JButton close = new JButton(Glyph.CLOSE);
         close.putClientProperty(MarsLookAndFeel.VARIANT, "tool");
         close.setBorder(BorderFactory.createEmptyBorder(3, 3, 3, 3));
         close.setFocusable(false);
         close.setToolTipText("Close");
         close.addActionListener(e -> {
            if (FileStatus.get() != FileStatus.RUNNING) {
               setSelectedComponent(pane);
               closeCurrentFile();
            }
         });
         add(label, BorderLayout.CENTER);
         add(close, BorderLayout.EAST);
      }
   }
}
