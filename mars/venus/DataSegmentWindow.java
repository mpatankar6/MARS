package mars.venus;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.FlowLayout;
import java.util.function.IntSupplier;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.Timer;
import javax.swing.table.AbstractTableModel;
import mars.Globals;
import mars.ProgramStatement;
import mars.Settings;
import mars.mips.hardware.AccessNotice;
import mars.mips.hardware.AddressErrorException;
import mars.mips.hardware.Memory;
import mars.mips.hardware.MemoryAccessNotice;
import mars.mips.hardware.RegisterFile;
import mars.simulator.Simulator;
import mars.simulator.SimulatorNotice;
import mars.util.Binary;
import mars.util.Observable;
import mars.util.Observer;
import mars.venus.ui.Glyph;
import mars.venus.ui.MarsLookAndFeel;
import mars.venus.ui.Tables;
import mars.venus.ui.Tables.Mark;

/** Memory contents, 512 bytes at a time, with a choice of region. */
@SuppressWarnings("this-escape")
public class DataSegmentWindow extends JPanel implements Observer {
   private static final String EMPTY = "empty";
   private static final String PROGRAM = "program";
   private static final long serialVersionUID = 1L;

   static final int VALUES_PER_ROW = 8;
   static final int NUMBER_OF_ROWS = 16;
   static final int BYTES_PER_VALUE = 4;
   static final int BYTES_PER_ROW = VALUES_PER_ROW * BYTES_PER_VALUE;
   static final int PAGE = NUMBER_OF_ROWS * BYTES_PER_ROW;
   static final int ADDRESS_COLUMN = 0;

   /** A part of memory to look at. Pointers move while the program runs, so those are looked up. */
   private enum Region {
      EXTERN(".extern", false, () -> Memory.externBaseAddress),
      DATA(".data", false, () -> Memory.dataBaseAddress),
      HEAP("heap", false, () -> Memory.heapBaseAddress),
      GLOBAL("current $gp", false, () -> pointer(RegisterFile.GLOBAL_POINTER_REGISTER)),
      STACK("current $sp", false, () -> pointer(RegisterFile.STACK_POINTER_REGISTER)),
      TEXT(".text", false, () -> Memory.textBaseAddress),
      KERNEL(".kdata", true, () -> Memory.kernelDataBaseAddress),
      MMIO("MMIO", true, () -> Memory.memoryMapBaseAddress);

      final String label;
      final boolean kernel;
      final IntSupplier start;

      Region(String label, boolean kernel, IntSupplier start) {
         this.label = label;
         this.kernel = kernel;
         this.start = start;
      }

      private static int pointer(int register) {
         int address = Math.max(Memory.dataSegmentBaseAddress, RegisterFile.getValue(register));
         return address - address % BYTES_PER_ROW;
      }

      @Override
      public String toString() {
         return this == GLOBAL || this == STACK ? label : Binary.intToHexString(start.getAsInt()) + " (" + label + ")";
      }
   }

   private final int[] words = new int[NUMBER_OF_ROWS * VALUES_PER_ROW];
   private final Model model = new Model();
   private final Tables.Table table = new Tables.Table(model, "Address of the first word in the row");
   private final JScrollPane scroller = Tables.scroll(table);
   private final JComponent placeholder = Tables.empty("Assemble a program to see its memory here");
   // Both stay in the window, one of them hidden, so that a change of theme reaches both.
   private final CardLayout cards = new CardLayout();
   private final JPanel pages = new JPanel(cards);
   private final JComboBox<Region> regions = new JComboBox<>(Region.values());
   private final JCheckBox ascii = new JCheckBox("ASCII");
   private final JButton previous = pager(Glyph.LEFT, "Lower addresses", -PAGE / 2);
   private final JButton next = pager(Glyph.RIGHT, "Higher addresses", PAGE / 2);
   private boolean showing;
   private boolean choosing;
   private volatile boolean highlighting;
   private int highlightedAddress = -1;
   private Region region = Region.DATA;
   private int firstAddress = Memory.dataBaseAddress;

   public DataSegmentWindow(NumberDisplayBaseChooser... choosers) {
      super(new BorderLayout());
      Simulator.getInstance().addObserver(this);
      Globals.getSettings().addObserver(this);
      regions.setSelectedItem(region);
      regions.setMaximumRowCount(Region.values().length);
      regions.setToolTipText("The part of memory to show");
      regions.addActionListener(e -> {
         if (!choosing) {
            showRegion((Region) regions.getSelectedItem());
         }
      });
      ascii.setToolTipText("Show memory as characters");
      ascii.addItemListener(e -> updateValues());
      JPanel controls = new JPanel(new FlowLayout(FlowLayout.TRAILING, 6, 0));
      for (JComponent control : new JComponent[] {ascii, choosers[0], choosers[1], regions, previous, next}) {
         controls.add(control);
      }
      table.getTableHeader().setReorderingAllowed(false);
      table.getColumnModel().getColumn(ADDRESS_COLUMN).setCellRenderer(Tables.text(true, (r, c) -> Mark.NONE));
      for (int i = 1; i <= VALUES_PER_ROW; i++) {
         table.getColumnModel().getColumn(i).setCellRenderer(Tables.text(false, this::mark));
      }
      for (int i = 0; i <= VALUES_PER_ROW; i++) {
         table.getColumnModel().getColumn(i).setPreferredWidth(92);
      }
      pages.add(placeholder, EMPTY);
      pages.add(scroller, PROGRAM);
      add(Tables.section("Data segment", pages, controls), BorderLayout.CENTER);
      setControlsEnabled(false);
   }

   /** A paging button that repeats while held down. */
   private JButton pager(Glyph glyph, String tip, int bytes) {
      JButton button = new JButton(glyph);
      button.putClientProperty(MarsLookAndFeel.VARIANT, "tool");
      button.setBorder(javax.swing.BorderFactory.createEmptyBorder(4, 4, 4, 4));
      button.setToolTipText(tip);
      button.setFocusable(false);
      Runnable turn = () -> {
         moveTo(firstAddress + bytes);
         updateValues();
      };
      Timer repeat = new Timer(80, e -> {
         if (button.getModel().isPressed() && button.isEnabled()) {
            turn.run();
         }
         else {
            ((Timer) e.getSource()).stop();
         }
      });
      repeat.setInitialDelay(450);
      button.getModel().addChangeListener(e -> {
         if (button.getModel().isPressed() && !repeat.isRunning()) {
            repeat.restart();
         }
         else if (!button.getModel().isPressed()) {
            repeat.stop();
         }
      });
      button.addActionListener(e -> turn.run());
      return button;
   }

   private Mark mark(int row, int column) {
      int address = firstAddress + row * BYTES_PER_ROW + (column - 1) * BYTES_PER_VALUE;
      return highlighting && address == highlightedAddress
         ? Mark.MEMORY : Mark.NONE;
   }

   private void showRegion(Region chosen) {
      region = chosen;
      moveTo(chosen.start.getAsInt());
      updateValues();
   }

   /** Sets the first address shown, kept inside the region's half of memory. */
   private void moveTo(int address) {
      int low = region.kernel ? Memory.kernelDataBaseAddress
         : Math.min(Math.min(Memory.textBaseAddress, Memory.dataSegmentBaseAddress), Memory.dataBaseAddress);
      int high = (region.kernel ? Memory.kernelHighAddress : Memory.userHighAddress) - PAGE;
      previous.setEnabled(address > low);
      next.setEnabled(address < high);
      firstAddress = address <= low ? low : address >= high ? high + 1 : address;
   }

   private void setControlsEnabled(boolean enabled) {
      for (JComponent control : new JComponent[] {regions, ascii, previous, next}) {
         control.setEnabled(enabled);
      }
   }

   /** Rereads the region addresses after the memory configuration changes. */
   public void updateBaseAddressComboBox() {
      choose(Region.DATA);
      moveTo(region.start.getAsInt());
      setControlsEnabled(showing);
      regions.repaint();
   }

   private void choose(Region chosen) {
      choosing = true;
      regions.setSelectedItem(chosen);
      choosing = false;
      region = chosen;
   }

   /** Shows the word at an address and marks it, as when its label is clicked. */
   void selectCellForAddress(int address) {
      highlightCellForAddress(address);
      highlighting = true;
      table.repaint();
   }

   void highlightCellForAddress(int address) {
      int word = address & -BYTES_PER_VALUE;
      highlightedAddress = word;
      if (word < firstAddress || word >= firstAddress + PAGE) {
         choose(regionOf(address));
         int start = region.start.getAsInt();
         moveTo(start + Math.floorDiv(word - start, PAGE) * PAGE);
      }
      updateValues();
      int row = (word - firstAddress) / BYTES_PER_ROW;
      table.scrollRectToVisible(table.getCellRect(row, 0, true));
   }

   /** The region whose start is the closest to an address. */
   private static Region regionOf(int address) {
      if (Memory.inKernelDataSegment(address)) {
         return Region.KERNEL;
      }
      if (Memory.inMemoryMapSegment(address)) {
         return Region.MMIO;
      }
      if (Memory.inTextSegment(address)) {
         return Region.TEXT;
      }
      Region best = Region.DATA;
      int shortest = Integer.MAX_VALUE;
      for (Region candidate : new Region[] {Region.EXTERN, Region.GLOBAL, Region.DATA, Region.HEAP, Region.STACK}) {
         int distance = switch (candidate) {
            case GLOBAL -> Math.abs(address - RegisterFile.getValue(RegisterFile.GLOBAL_POINTER_REGISTER));
            case STACK -> Math.abs(address - RegisterFile.getValue(RegisterFile.STACK_POINTER_REGISTER));
            default -> address - candidate.start.getAsInt();
         };
         if (distance >= 0 && distance < shortest) {
            shortest = distance;
            best = candidate;
         }
      }
      return best;
   }

   public void setupTable() {
      Globals.getGui().getMainPane().getExecutePane().markDirty();
      setControlsEnabled(true);
      showProgram(true);
      choose(Region.DATA);
      showRegion(Region.DATA);
   }

   private void showProgram(boolean program) {
      showing = program;
      cards.show(pages, program ? PROGRAM : EMPTY);
   }

   public void clearWindow() {
      showProgram(false);
      setControlsEnabled(false);
   }

   public void clearHighlighting() {
      highlighting = false;
      highlightedAddress = -1;
      table.repaint();
   }

   /** Rereads the memory on display. */
   public void updateValues() {
      if (!showing) {
         return;
      }
      for (int i = 0; i < words.length; i++) {
         words[i] = read(firstAddress + i * BYTES_PER_VALUE);
      }
      model.fireTableRowsUpdated(0, NUMBER_OF_ROWS - 1);
   }

   private static int read(int address) {
      try {
         if (Memory.inTextSegment(address)) {
            ProgramStatement statement = Globals.memory.getStatementNoNotify(address);
            return statement == null ? 0 : statement.getBinaryStatement();
         }
         return Globals.memory.getWordNoNotify(address);
      }
      catch (AddressErrorException e) {
         return 0;
      }
   }

   public void updateDataAddresses() {
      int base = Globals.getGui().getMainPane().getExecutePane().getAddressDisplayBase();
      for (int i = 1; i <= VALUES_PER_ROW; i++) {
         table.getColumnModel().getColumn(i).setHeaderValue("+" + Integer.toString((i - 1) * BYTES_PER_VALUE, base));
      }
      table.getTableHeader().repaint();
      model.fireTableRowsUpdated(0, NUMBER_OF_ROWS - 1);
   }

   @Override
   public void update(Observable source, Object notice) {
      if (source == Simulator.getInstance()) {
         SimulatorNotice event = (SimulatorNotice) notice;
         if (event.getAction() != SimulatorNotice.SIMULATOR_START) {
            Memory.getInstance().deleteObserver(this);
         }
         else if (event.getRunSpeed() != RunSpeedPanel.UNLIMITED_SPEED || event.getMaxSteps() == 1) {
            Memory.getInstance().addObserver(this);
            highlighting = true;
         }
      }
      else if (source == Globals.getSettings()) {
         table.repaint();
      }
      else if (notice instanceof MemoryAccessNotice access && access.getAccessType() == AccessNotice.WRITE) {
         int address = access.getAddress();
         DisplayUpdater.update(this, () -> highlightCellForAddress(address));
      }
   }

   private final class Model extends AbstractTableModel {
      private static final long serialVersionUID = 1L;

      @Override public int getRowCount() { return NUMBER_OF_ROWS; }
      @Override public int getColumnCount() { return VALUES_PER_ROW + 1; }

      @Override
      public String getColumnName(int column) {
         boolean hex = Globals.getSettings().getBooleanSetting(Settings.DISPLAY_ADDRESSES_IN_HEX);
         return column == ADDRESS_COLUMN ? "Address"
            : "+" + Integer.toString((column - 1) * BYTES_PER_VALUE, hex ? 16 : 10);
      }

      @Override
      public Object getValueAt(int row, int column) {
         ExecutePane execute = Globals.getGui().getMainPane().getExecutePane();
         return column == ADDRESS_COLUMN
            ? NumberDisplayBaseChooser.formatUnsignedInteger(firstAddress + row * BYTES_PER_ROW, execute.getAddressDisplayBase())
            : NumberDisplayBaseChooser.formatNumber(words[row * VALUES_PER_ROW + column - 1],
               ascii.isSelected() ? NumberDisplayBaseChooser.ASCII : execute.getValueDisplayBase());
      }

      @Override
      public boolean isCellEditable(int row, int column) {
         return column != ADDRESS_COLUMN && !ascii.isSelected();
      }

      @Override
      public void setValueAt(Object value, int row, int column) {
         int index = row * VALUES_PER_ROW + column - 1;
         try {
            int word = Binary.stringToInt((String) value);
            synchronized (Globals.memoryAndRegistersLock) {
               Globals.memory.setRawWord(firstAddress + index * BYTES_PER_VALUE, word);
            }
            words[index] = word;
            fireTableCellUpdated(row, column);
         }
         catch (NumberFormatException | AddressErrorException e) {
            java.awt.Toolkit.getDefaultToolkit().beep();
         }
      }
   }
}
