package mars.venus;

import java.awt.BorderLayout;
import java.awt.event.MouseEvent;
import javax.swing.JPanel;
import javax.swing.table.AbstractTableModel;
import mars.Globals;
import mars.mips.hardware.AccessNotice;
import mars.mips.hardware.Register;
import mars.mips.hardware.RegisterAccessNotice;
import mars.simulator.Simulator;
import mars.simulator.SimulatorNotice;
import mars.util.Observable;
import mars.util.Observer;
import mars.venus.ui.Tables;
import mars.venus.ui.Tables.Mark;

/** A table of registers that follows the program while it is stepped or run slowly. */
@SuppressWarnings("serial")
abstract class RegisterTable extends JPanel implements Observer {
   private static final long serialVersionUID = 1L;
   private static final int NAME_COLUMN = 0;

   private final String[] columns;
   private final String[] usage;
   private final Object[][] cells;
   private final Model model = new Model();
   protected final Tables.Table table;
   private volatile boolean highlighting;
   private int highlightRow = -1;

   /**
    * @param columns column names, the register's name first
    * @param tips what each column holds
    * @param usage what each register is for, by row
    * @param firstValueColumn columns before this one identify the register
    */
   RegisterTable(String[] columns, String[] tips, String[] usage, int firstValueColumn, int... widths) {
      super(new BorderLayout());
      this.columns = columns;
      this.usage = usage;
      cells = new Object[usage.length][columns.length];
      table = new Tables.Table(model, tips) {
         private static final long serialVersionUID = 1L;

         @Override
         public String getToolTipText(MouseEvent e) {
            int row = rowAtPoint(e.getPoint());
            return row < 0 ? null : usage[row];
         }
      };
      table.getTableHeader().setReorderingAllowed(false);
      for (int i = 0; i < columns.length; i++) {
         table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
         table.getColumnModel().getColumn(i).setCellRenderer(
            Tables.text(i > NAME_COLUMN && i < firstValueColumn, (row, column) -> mark(row)));
      }
      Simulator.getInstance().addObserver(this);
      add(Tables.scroll(table), BorderLayout.CENTER);
   }

   /** Starts or stops telling this table about register writes. */
   abstract void observeRegisters(boolean observe);

   abstract int rowOf(Register register);

   /** Puts every register's present value in its cell. */
   abstract void fill(int base);

   abstract void resetRegisters();

   abstract boolean isEditable(int row, int column);

   /** Stores a value the user typed. Throws NumberFormatException if it makes no sense. */
   abstract void store(String value, int row, int column);

   protected final void set(int row, int column, Object value) {
      if (!value.equals(cells[row][column])) {
         cells[row][column] = value;
         model.fireTableCellUpdated(row, column);
      }
   }

   private Mark mark(int row) {
      return highlighting && row == highlightRow
         ? Mark.REGISTER : Mark.NONE;
   }

   public void clearWindow() {
      clearHighlighting();
      resetRegisters();
      updateRegisters();
   }

   public void clearHighlighting() {
      highlighting = false;
      highlightRow = -1;
      table.repaint();
   }

   public void refresh() {
      table.repaint();
   }

   public void updateRegisters() {
      updateRegisters(Globals.getGui().getMainPane().getExecutePane().getValueDisplayBase());
   }

   public void updateRegisters(int base) {
      fill(base);
   }

   @Override
   public void update(Observable source, Object notice) {
      if (source == Simulator.getInstance()) {
         SimulatorNotice event = (SimulatorNotice) notice;
         if (event.getAction() != SimulatorNotice.SIMULATOR_START) {
            observeRegisters(false);
         }
         else if (event.getRunSpeed() != RunSpeedPanel.UNLIMITED_SPEED || event.getMaxSteps() == 1) {
            observeRegisters(true);
            highlighting = true;
         }
      }
      else if (notice instanceof RegisterAccessNotice access && access.getAccessType() == AccessNotice.WRITE) {
         DisplayUpdater.update(this, () -> {
            int row = rowOf((Register) source);
            if (row >= 0) {
               highlighting = true;
               highlightRow = row;
               table.scrollRectToVisible(table.getCellRect(row, 0, true));
               table.repaint();
               Globals.getGui().getRegistersPane().setSelectedComponent(this);
            }
         });
      }
   }

   private final class Model extends AbstractTableModel {
      private static final long serialVersionUID = 1L;

      @Override public int getRowCount() { return cells.length; }
      @Override public int getColumnCount() { return columns.length; }
      @Override public String getColumnName(int column) { return columns[column]; }
      @Override public Object getValueAt(int row, int column) { return cells[row][column]; }
      @Override public boolean isCellEditable(int row, int column) { return isEditable(row, column); }

      @Override
      public void setValueAt(Object value, int row, int column) {
         if (value.equals(cells[row][column])) {
            return;
         }
         try {
            store(((String) value).trim(), row, column);
         }
         catch (NumberFormatException e) {
            java.awt.Toolkit.getDefaultToolkit().beep();
            return;
         }
         Globals.getGui().getMainPane().getExecutePane().markDirty();
         updateRegisters();
      }
   }
}
