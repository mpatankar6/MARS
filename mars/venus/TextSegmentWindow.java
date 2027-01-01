package mars.venus;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.TableColumnModelEvent;
import javax.swing.event.TableColumnModelListener;
import javax.swing.event.TableModelEvent;
import javax.swing.event.TableModelListener;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableColumnModel;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableColumn;
import javax.swing.table.TableColumnModel;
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
import mars.util.EditorFont;
import mars.util.Observable;
import mars.util.Observer;
import mars.venus.ui.CocoaKeys;
import mars.venus.ui.Tables;
import mars.venus.ui.Tables.Mark;
import mars.venus.ui.Theme;

/** The assembled program: breakpoints, addresses, machine code, and the source each came from. */
@SuppressWarnings("this-escape")
public class TextSegmentWindow extends JPanel implements Observer {
   private static final String EMPTY = "empty";
   private static final String PROGRAM = "program";
   private static final long serialVersionUID = 1L;

   static final int BREAK_COLUMN = 0;
   private static final int ADDRESS_COLUMN = 1;
   private static final int CODE_COLUMN = 2;
   private static final int BASIC_COLUMN = 3;
   private static final int SOURCE_COLUMN = 4;
   private static final String[] COLUMNS = {"", "Address", "Code", "Basic", "Source"};
   private static final int[] WIDTHS = {30, 96, 96, 190, 320};
   private static final String MODIFIED = " ------ ";
   private static final int NO_ROW = -1;

   private record Original(String code, String basic, String source) {
   }

   private static final class Row {
      final int address;
      boolean breakpoint;
      String addressText;
      String code;
      String basic;
      String source;

      Row(int address) {
         this.address = address;
      }
   }

   private transient List<Row> rows = new ArrayList<>();
   private final transient Map<Integer, Integer> rowOfAddress = new HashMap<>();
   private final transient Map<Integer, Original> modified = new HashMap<>();
   private final Model model = new Model();
   private final CodeTable table = new CodeTable();
   private final JScrollPane scroller = Tables.scroll(table);
   private final JComponent placeholder = Tables.empty("Assemble a program to see its machine code here");
   // Both stay in the window, one of them hidden, so that a change of theme reaches both.
   private final CardLayout cards = new CardLayout();
   private final JPanel pages = new JPanel(cards);
   private final JPanel argumentsPanel = new JPanel(new BorderLayout(8, 0));
   private final JTextField arguments = new JTextField();
   private boolean showing;
   private boolean codeHighlighting = true;
   private boolean breakpointsEnabled = true;
   private int highlightRow = NO_ROW;
   private int selectedRow = NO_ROW;
   private boolean inDelaySlot;

   public TextSegmentWindow() {
      super(new BorderLayout());
      Simulator.getInstance().addObserver(this);
      Globals.getSettings().addObserver(this);
      argumentsPanel.setBorder(BorderFactory.createEmptyBorder(0, 12, 8, 12));
      argumentsPanel.add(new JLabel("Arguments"), BorderLayout.WEST);
      argumentsPanel.add(arguments, BorderLayout.CENTER);
      arguments.setToolTipText("Given to the program through $a0 (argc) and $a1 (argv)");
      CocoaKeys.install(arguments);
      argumentsPanel.setVisible(false);
      pages.add(placeholder, EMPTY);
      pages.add(scroller, PROGRAM);
      JPanel body = new JPanel(new BorderLayout());
      body.add(argumentsPanel, BorderLayout.NORTH);
      body.add(pages, BorderLayout.CENTER);
      add(Tables.section("Text segment", body, null), BorderLayout.CENTER);
   }

   /** Fills the table from the program just assembled. */
   public void setupTable() {
      ExecutePane execute = Globals.getGui().getMainPane().getExecutePane();
      execute.markDirty();
      int base = execute.getAddressDisplayBase();
      codeHighlighting = true;
      breakpointsEnabled = true;
      highlightRow = NO_ROW;
      selectedRow = NO_ROW;
      rowOfAddress.clear();
      modified.clear();
      List<ProgramStatement> statements = Globals.program.getMachineList();
      int digits = String.valueOf(statements.stream().mapToInt(ProgramStatement::getSourceLine).max().orElse(0)).length();
      List<Row> built = new ArrayList<>(statements.size());
      int lastLine = -1;
      for (ProgramStatement statement : statements) {
         Row row = new Row(statement.getAddress());
         row.addressText = NumberDisplayBaseChooser.formatUnsignedInteger(row.address, base);
         row.code = Binary.intToHexString(statement.getBinaryStatement());
         row.basic = statement.getPrintableBasicAssemblyStatement();
         row.source = "";
         if (!statement.getSource().isEmpty()) {
            // Several instructions can come from one line. Only the first shows its number.
            String number = statement.getSourceLine() == lastLine ? " ".repeat(digits + 2)
               : String.format("%" + digits + "d: ", statement.getSourceLine());
            row.source = number + EditorFont.substituteSpacesForTabs(statement.getSource());
         }
         lastLine = statement.getSourceLine();
         rowOfAddress.put(row.address, built.size());
         built.add(row);
      }
      rows = built;
      model.fireTableDataChanged();
      showProgram(true);
      if (Globals.getSettings().getBooleanSetting(Settings.PROGRAM_ARGUMENTS)) {
         addProgramArgumentsPanel();
      }
      observeMemory();
   }

   private void showProgram(boolean program) {
      showing = program;
      cards.show(pages, program ? PROGRAM : EMPTY);
   }

   /** Whether an assembled program is on display. */
   public boolean isShowingProgram() {
      return showing;
   }

   public String getProgramArguments() {
      return arguments.getText();
   }

   public void addProgramArgumentsPanel() {
      if (showing) {
         argumentsPanel.setVisible(true);
      }
   }

   public void removeProgramArgumentsPanel() {
      argumentsPanel.setVisible(false);
   }

   public void clearWindow() {
      argumentsPanel.setVisible(false);
      showProgram(false);
   }

   /** Told of breakpoint changes, among others, for as long as the window lives. */
   public void registerTableModelListener(TableModelListener listener) {
      model.addTableModelListener(listener);
   }

   public void updateCodeAddresses() {
      if (showing) {
         int base = Globals.getGui().getMainPane().getExecutePane().getAddressDisplayBase();
         rows.forEach(row -> row.addressText = NumberDisplayBaseChooser.formatUnsignedInteger(row.address, base));
         model.columnChanged(ADDRESS_COLUMN);
      }
   }

   public void updateBasicStatements() {
      if (!showing) {
         return;
      }
      List<ProgramStatement> statements = Globals.program.getMachineList();
      for (int i = 0; i < rows.size() && i < statements.size(); i++) {
         Row row = rows.get(i);
         ProgramStatement statement = modified.containsKey(i)
            ? new ProgramStatement(Binary.stringToInt(row.code), row.address) : statements.get(i);
         row.basic = statement.getPrintableBasicAssemblyStatement();
      }
      model.columnChanged(BASIC_COLUMN);
   }

   @Override
   public void update(Observable source, Object notice) {
      if (source == Simulator.getInstance()) {
         if (((SimulatorNotice) notice).getAction() == SimulatorNotice.SIMULATOR_START) {
            observeMemory();
         }
      }
      else if (source == Globals.getSettings()) {
         observeMemory();
         table.repaint();
      }
      else if (notice instanceof MemoryAccessNotice access && access.getAccessType() == AccessNotice.WRITE) {
         int address = access.getAddress();
         int value = access.getValue();
         DisplayUpdater.update(Arrays.asList(this, address), () -> showModifiedCode(address, value));
      }
   }

   /** Watches the text segment while self-modifying code is allowed. */
   private void observeMemory() {
      Memory.getInstance().deleteObserver(this);
      if (Globals.getSettings().getBooleanSetting(Settings.SELF_MODIFYING_CODE_ENABLED)) {
         try {
            Memory.getInstance().addObserver(this, Memory.textBaseAddress, Memory.dataSegmentBaseAddress);
         }
         catch (AddressErrorException e) {
            throw new IllegalStateException(e);
         }
      }
   }

   private void showModifiedCode(int address, int value) {
      Integer index = rowOfAddress.get(address);
      if (index == null) {
         return;
      }
      Row row = rows.get(index);
      String code = Binary.intToHexString(value);
      Original original = modified.get(index);
      if (original == null) {
         if (row.code.equals(code)) {
            return;
         }
         modified.put(index, new Original(row.code, row.basic, row.source));
         row.source = MODIFIED;
         row.basic = new ProgramStatement(value, address).getPrintableBasicAssemblyStatement();
      }
      else if (original.code().equals(code)) {
         row.basic = original.basic();
         row.source = original.source();
         modified.remove(index);
      }
      else {
         row.basic = new ProgramStatement(value, address).getPrintableBasicAssemblyStatement();
      }
      row.code = code;
      model.fireTableRowsUpdated(index, index);
      // The data table may be showing the text segment too.
      Globals.getGui().getMainPane().getExecutePane().getDataSegmentWindow()
         .update(Memory.getInstance(), new MemoryAccessNotice(AccessNotice.WRITE, address, value));
   }

   void resetModifiedSourceCode() {
      modified.forEach((index, original) -> {
         Row row = rows.get(index);
         row.code = original.code();
         row.basic = original.basic();
         row.source = original.source();
      });
      modified.clear();
      model.fireTableDataChanged();
   }

   int getIntCodeAddressAtRow(int row) {
      return rows.get(row).address;
   }

   public int getBreakpointCount() {
      return (int) rows.stream().filter(row -> row.breakpoint).count();
   }

   /** Addresses to stop at, in order, or null if there are none or they are switched off. */
   public int[] getSortedBreakPointsArray() {
      int[] addresses = rows.stream().filter(row -> row.breakpoint).mapToInt(row -> row.address).sorted().toArray();
      return addresses.length == 0 || !breakpointsEnabled ? null : addresses;
   }

   public void clearAllBreakpoints() {
      rows.forEach(row -> row.breakpoint = false);
      model.columnChanged(BREAK_COLUMN);
   }

   /** Switches all breakpoints off or back on without forgetting them. */
   public void toggleBreakpoints() {
      breakpointsEnabled = !breakpointsEnabled;
      model.columnChanged(BREAK_COLUMN);
   }

   public void highlightStepAtPC() {
      highlightStepAtAddress(RegisterFile.getProgramCounter(), false);
   }

   public void highlightStepAtPC(boolean inDelaySlot) {
      highlightStepAtAddress(RegisterFile.getProgramCounter(), inDelaySlot);
   }

   public void highlightStepAtAddress(int address) {
      highlightStepAtAddress(address, false);
   }

   public void highlightStepAtAddress(int address, boolean inDelaySlot) {
      Integer row = rowOfAddress.get(address);
      if (row == null) {
         return;
      }
      this.inDelaySlot = inDelaySlot;
      highlightRow = row;
      selectedRow = NO_ROW;
      table.scrollRectToVisible(table.getCellRect(row, 0, true));
      table.repaint();
   }

   public void setCodeHighlighting(boolean highlighting) {
      codeHighlighting = highlighting;
   }

   public boolean getCodeHighlighting() {
      return codeHighlighting;
   }

   public void unhighlightAllSteps() {
      highlightRow = NO_ROW;
      table.repaint();
   }

   /** Brings an instruction into view and marks it, as when its label is clicked. */
   void selectStepAtAddress(int address) {
      Integer row = rowOfAddress.get(address);
      if (row != null) {
         selectedRow = row;
         Rectangle cell = table.getCellRect(row, 0, true);
         int height = scroller.getViewport().getExtentSize().height;
         scroller.getViewport().setViewPosition(new Point(0,
            Math.clamp(cell.y - height / 2, 0, Math.max(0, table.getHeight() - height))));
         table.repaint();
      }
   }

   private Mark mark(int row) {
      if (codeHighlighting && row == highlightRow) {
         return inDelaySlot || Simulator.inDelaySlot() ? Mark.DELAY_SLOT : Mark.STEP;
      }
      return row == selectedRow ? Mark.MEMORY : Mark.NONE;
   }

   private final class Model extends AbstractTableModel {
      private static final long serialVersionUID = 1L;

      void columnChanged(int column) {
         if (!rows.isEmpty()) {
            fireTableChanged(new TableModelEvent(this, 0, rows.size() - 1, column));
         }
      }

      @Override public int getRowCount() { return rows.size(); }
      @Override public int getColumnCount() { return COLUMNS.length; }
      @Override public String getColumnName(int column) { return COLUMNS[column]; }

      @Override
      public Object getValueAt(int index, int column) {
         Row row = rows.get(index);
         return switch (column) {
            case BREAK_COLUMN -> row.breakpoint;
            case ADDRESS_COLUMN -> row.addressText;
            case CODE_COLUMN -> row.code;
            case BASIC_COLUMN -> row.basic;
            default -> row.source;
         };
      }

      @Override
      public boolean isCellEditable(int row, int column) {
         return column == CODE_COLUMN
            && Globals.getSettings().getBooleanSetting(Settings.SELF_MODIFYING_CODE_ENABLED);
      }

      @Override
      public void setValueAt(Object value, int index, int column) {
         Row row = rows.get(index);
         if (column != CODE_COLUMN || value.equals(row.code)) {
            return;
         }
         try {
            int word = Binary.stringToInt((String) value);
            synchronized (Globals.memoryAndRegistersLock) {
               Globals.memory.setRawWord(row.address, word);
            }
         }
         catch (NumberFormatException e) {
            java.awt.Toolkit.getDefaultToolkit().beep();
         }
         catch (AddressErrorException e) {
            throw new IllegalStateException(e);
         }
      }
   }

   private final class CodeTable extends Tables.Table {
      private static final long serialVersionUID = 1L;

      CodeTable() {
         super(model, "Breakpoints. Click here to switch them all off or on", "Where the instruction is in memory",
            "The instruction as a 32-bit word", "The instruction the processor runs",
            "The line of your program it came from");
         getTableHeader().addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
               int column = columnAtPoint(e.getPoint());
               if (column >= 0 && convertColumnIndexToModel(column) == BREAK_COLUMN) {
                  toggleBreakpoints();
               }
            }
         });
         addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
               int row = rowAtPoint(e.getPoint());
               int column = columnAtPoint(e.getPoint());
               if (row >= 0 && column >= 0 && convertColumnIndexToModel(column) == BREAK_COLUMN) {
                  rows.get(row).breakpoint ^= true;
                  TextSegmentWindow.this.model.fireTableCellUpdated(row, BREAK_COLUMN);
               }
            }
         });
         Tables.Marker marker = (row, column) -> mark(row);
         TableCellRenderer[] renderers = {new BreakpointCell(), Tables.text(true, marker), Tables.text(true, marker),
            new Tables.CodeCell(false, marker), new Tables.CodeCell(true, marker)};
         TableColumnModel columns = getColumnModel();
         for (int i = 0; i < COLUMNS.length; i++) {
            TableColumn column = columns.getColumn(i);
            column.setPreferredWidth(WIDTHS[i]);
            column.setCellRenderer(renderers[i]);
            if (i < BASIC_COLUMN) {
               column.setMinWidth(WIDTHS[i]);
               column.setMaxWidth(i == BREAK_COLUMN ? WIDTHS[i] : WIDTHS[i] + 24);
            }
         }
         restoreOrder(columns);
         getColumnModel().addColumnModelListener(new OrderSaver());
      }

      private void restoreOrder(TableColumnModel columns) {
         int[] order = Globals.getSettings().getTextColumnOrder();
         if (order.length == COLUMNS.length) {
            TableColumnModel ordered = new DefaultTableColumnModel();
            for (int index : order) {
               ordered.addColumn(columns.getColumn(index));
            }
            setColumnModel(ordered);
         }
      }

      private final class OrderSaver implements TableColumnModelListener {
         @Override
         public void columnMoved(TableColumnModelEvent e) {
            if (e.getFromIndex() != e.getToIndex()) {
               int[] order = new int[getColumnCount()];
               Arrays.setAll(order, CodeTable.this::convertColumnIndexToModel);
               Globals.getSettings().setTextColumnOrder(order);
            }
         }

         @Override public void columnAdded(TableColumnModelEvent e) { }
         @Override public void columnRemoved(TableColumnModelEvent e) { }
         @Override public void columnMarginChanged(ChangeEvent e) { }
         @Override public void columnSelectionChanged(ListSelectionEvent e) { }
      }
   }

   private final class BreakpointCell extends JComponent implements TableCellRenderer {
      private static final long serialVersionUID = 1L;
      private boolean set;

      @Override
      public Component getTableCellRendererComponent(JTable table, Object value, boolean selected, boolean focus,
            int row, int column) {
         set = Boolean.TRUE.equals(value);
         Tables.paint(this, row, mark(row));
         return this;
      }

      @Override
      protected void paintComponent(Graphics graphics) {
         Graphics2D g = Theme.smooth(graphics);
         g.setColor(getBackground());
         g.fillRect(0, 0, getWidth(), getHeight());
         double size = set ? 11 : 7;
         var dot = new Ellipse2D.Double((getWidth() - size) / 2, (getHeight() - size) / 2, size, size);
         if (set) {
            g.setColor(breakpointsEnabled ? Theme.get().error() : Theme.get().faint());
            if (breakpointsEnabled) {
               g.fill(dot);
            }
            else {
               g.draw(dot);
            }
         }
         else {
            g.setColor(Theme.get().border());
            g.draw(dot);
         }
         g.dispose();
      }
   }
}
