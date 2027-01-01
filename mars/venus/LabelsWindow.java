package mars.venus;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import javax.swing.JCheckBox;
import javax.swing.JPanel;
import javax.swing.table.AbstractTableModel;
import mars.Globals;
import mars.MIPSprogram;
import mars.assembler.Symbol;
import mars.assembler.SymbolTable;
import mars.mips.hardware.Memory;
import mars.venus.ui.Tables;
import mars.venus.ui.Tables.Mark;

/** The symbol table. Clicking a label shows where it points. */
@SuppressWarnings("this-escape")
public class LabelsWindow extends JPanel {
   private static final long serialVersionUID = 1L;
   private static final int LABEL_COLUMN = 0;
   private static final int ADDRESS_COLUMN = 1;

   // MARS stores the order as 0-7: bit 2 sorts by label, and then bit 1 is descending; otherwise
   // bit 0 is descending by address.
   private static final int BY_LABEL = 4;

   private record Entry(String file, Symbol symbol) {
   }

   private transient List<Entry> entries = new ArrayList<>();
   private final transient List<Entry> all = new ArrayList<>();
   private final JCheckBox data = new JCheckBox("Data", true);
   private final JCheckBox text = new JCheckBox("Text", true);
   private final Model model = new Model();
   private final Tables.Table table = new Tables.Table(model, "Click to sort by label", "Click to sort by address");
   private boolean byLabel;
   private boolean descending;

   public LabelsWindow() {
      super(new BorderLayout());
      restoreOrder();
      data.setToolTipText("Show labels in the data segment");
      text.setToolTipText("Show labels in the text segment");
      data.addItemListener(e -> arrange());
      text.addItemListener(e -> arrange());
      JPanel controls = new JPanel(new FlowLayout(FlowLayout.TRAILING, 6, 0));
      controls.add(data);
      controls.add(text);
      table.getTableHeader().setReorderingAllowed(false);
      table.getColumnModel().getColumn(LABEL_COLUMN).setCellRenderer(Tables.text(false, (r, c) -> Mark.NONE));
      table.getColumnModel().getColumn(ADDRESS_COLUMN).setCellRenderer(Tables.text(true, (r, c) -> Mark.NONE));
      table.getTableHeader().addMouseListener(new MouseAdapter() {
         @Override
         public void mouseClicked(MouseEvent e) {
            boolean label = table.columnAtPoint(e.getPoint()) == LABEL_COLUMN;
            descending = label == byLabel && !descending;
            byLabel = label;
            Globals.getSettings().setLabelSortState(String.valueOf(byLabel ? BY_LABEL + (descending ? 2 : 0) : descending ? 1 : 0));
            arrange();
         }
      });
      table.addMouseListener(new MouseAdapter() {
         @Override
         public void mousePressed(MouseEvent e) {
            int row = table.rowAtPoint(e.getPoint());
            if (row >= 0) {
               reveal(entries.get(row).symbol().getAddress());
            }
         }
      });
      add(Tables.section("Labels", Tables.scroll(table), controls), BorderLayout.CENTER);
   }

   private void restoreOrder() {
      int state = 0;
      try {
         state = Integer.parseInt(Globals.getSettings().getLabelSortState());
      }
      catch (NumberFormatException e) {
         // Keep the standard order, by address.
      }
      byLabel = state >= BY_LABEL;
      descending = byLabel ? (state & 2) != 0 : (state & 1) != 0;
   }

   private static void reveal(int address) {
      ExecutePane execute = Globals.getGui().getMainPane().getExecutePane();
      if (Memory.inTextSegment(address) || Memory.inKernelTextSegment(address)) {
         execute.getTextSegmentWindow().selectStepAtAddress(address);
      }
      else {
         execute.getDataSegmentWindow().selectCellForAddress(address);
      }
   }

   public void setupTable() {
      all.clear();
      collect("(global)", Globals.symbolTable);
      List<MIPSprogram> programs = RunAssembleAction.getMIPSprogramsToAssemble();
      if (programs != null) {
         programs.forEach(p -> collect(new File(p.getFilename()).getName(), p.getLocalSymbolTable()));
      }
      arrange();
   }

   private void collect(String file, SymbolTable symbols) {
      symbols.getAllSymbols().forEach(symbol -> all.add(new Entry(file, symbol)));
   }

   private void arrange() {
      Comparator<Entry> order = byLabel
         ? Comparator.comparing((Entry e) -> e.symbol().getName(), String.CASE_INSENSITIVE_ORDER)
         : (a, b) -> Integer.compareUnsigned(a.symbol().getAddress(), b.symbol().getAddress());
      entries = new ArrayList<>(all.stream()
         .filter(e -> e.symbol().getType() == Symbol.DATA_SYMBOL ? data.isSelected() : text.isSelected())
         .sorted(descending ? order.reversed() : order).toList());
      for (int i = 0; i < 2; i++) {
         table.getColumnModel().getColumn(i).setHeaderValue(model.getColumnName(i));
      }
      table.getTableHeader().repaint();
      model.fireTableDataChanged();
   }

   public void clearWindow() {
      all.clear();
      arrange();
   }

   public void updateLabelAddresses() {
      model.fireTableDataChanged();
   }

   private boolean severalFiles() {
      return RunAssembleAction.getMIPSprogramsToAssemble() instanceof List<MIPSprogram> programs && programs.size() > 1;
   }

   private final class Model extends AbstractTableModel {
      private static final long serialVersionUID = 1L;

      @Override public int getRowCount() { return entries.size(); }
      @Override public int getColumnCount() { return 2; }

      @Override
      public String getColumnName(int column) {
         boolean sorted = (column == LABEL_COLUMN) == byLabel;
         return (column == LABEL_COLUMN ? "Label" : "Address") + (sorted ? descending ? " \u2193" : " \u2191" : "");
      }

      @Override
      public Object getValueAt(int row, int column) {
         Entry entry = entries.get(row);
         return column == ADDRESS_COLUMN
            ? NumberDisplayBaseChooser.formatUnsignedInteger(entry.symbol().getAddress(),
               Globals.getGui().getMainPane().getExecutePane().getAddressDisplayBase())
            : entry.symbol().getName() + (severalFiles() ? "  \u00b7  " + entry.file() : "");
      }
   }
}
