package mars.venus.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseEvent;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.DefaultCellEditor;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableModel;

/** The look shared by the code, memory, register and label tables. */
public final class Tables {
   private Tables() {
   }

   /** A table with tooltips on its column heads and a proper Mac field for editing cells. */
   @SuppressWarnings("this-escape")
   public static class Table extends JTable {
      private static final long serialVersionUID = 1L;
      private final String[] headTips;

      public Table(TableModel model, String... headTips) {
         super(model);
         this.headTips = headTips;
         setShowGrid(false);
         setIntercellSpacing(new java.awt.Dimension());
         setRowSelectionAllowed(false);
         setFillsViewportHeight(true);
         putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
         // Commands such as F7 should reach the menu instead of starting an edit.
         putClientProperty("JTable.autoStartsEdit", Boolean.FALSE);
         JTextField field = new JTextField();
         field.setFont(Theme.mono(12));
         field.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
         CocoaKeys.install(field, selector -> {
            if (selector.equals("cancelOperation:") && isEditing()) {
               getCellEditor().cancelCellEditing();
               return true;
            }
            return false;
         });
         DefaultCellEditor editor = new DefaultCellEditor(field);
         setDefaultEditor(Object.class, editor);
         setDefaultEditor(String.class, editor);
      }

      @Override
      public void updateUI() {
         super.updateUI();
         setRowHeight(23);
      }

      @Override
      protected JTableHeader createDefaultTableHeader() {
         JTableHeader header = new JTableHeader(columnModel) {
            private static final long serialVersionUID = 1L;

            @Override
            public String getToolTipText(MouseEvent e) {
               int column = columnModel.getColumnIndexAtX(e.getX());
               int model = column < 0 ? -1 : columnModel.getColumn(column).getModelIndex();
               return model >= 0 && model < headTips.length ? headTips[model] : null;
            }

            @Override
            public void updateUI() {
               super.updateUI();
               if (getDefaultRenderer() instanceof JLabel label) {
                  label.setHorizontalAlignment(SwingConstants.LEADING);
               }
            }
         };
         if (header.getDefaultRenderer() instanceof JLabel label) {
            label.setHorizontalAlignment(SwingConstants.LEADING);
         }
         return header;
      }
   }

   public static JScrollPane scroll(JTable table) {
      JScrollPane scroller = new JScrollPane(table);
      scroller.setBorder(BorderFactory.createEmptyBorder());
      return scroller;
   }

   /** Applies the row stripes, or the highlight. */
   public static void paint(JComponent cell, int row, Mark mark) {
      Palette p = Theme.get();
      cell.setOpaque(true);
      cell.setBackground(switch (mark) {
         case NONE -> row % 2 == 0 ? p.stripe() : p.surface();
         case STEP -> p.step();
         case DELAY_SLOT -> p.delaySlot();
         case REGISTER, MEMORY -> p.changed();
      });
      cell.setForeground(p.text());
      cell.setFont(Theme.mono(12));
      cell.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
   }

   public enum Mark {
      NONE, STEP, DELAY_SLOT, REGISTER, MEMORY
   }

   @FunctionalInterface
   public interface Marker {
      Mark mark(int row, int column);
   }

   /** Plain text cells. Muted ones are for addresses and other supporting columns. */
   public static TableCellRenderer text(boolean muted, Marker marker) {
      return new DefaultTableCellRenderer() {
         private static final long serialVersionUID = 1L;

         @Override
         public Component getTableCellRendererComponent(JTable table, Object value,
               boolean selected, boolean focus, int row, int column) {
            super.getTableCellRendererComponent(table, value, false, false, row, column);
            Mark mark = marker.mark(row, column);
            Tables.paint(this, row, mark);
            if ("INVALID".equals(value)) {
               setForeground(Theme.get().error());
            }
            else if (muted && mark == Mark.NONE) {
               setForeground(Theme.get().muted());
            }
            return this;
         }
      };
   }

   /** Cells holding assembly, colored like the editor. A leading line number may be set apart. */
   public static final class CodeCell extends JComponent implements TableCellRenderer {
      private static final long serialVersionUID = 1L;
      private final transient Marker marker;
      private final boolean numbered;
      private String text = "";
      private transient List<MipsSyntax.Span> spans = List.of();

      public CodeCell(boolean numbered, Marker marker) {
         this.numbered = numbered;
         this.marker = marker;
      }

      @Override
      public Component getTableCellRendererComponent(JTable table, Object value,
            boolean selected, boolean focus, int row, int column) {
         text = value == null ? "" : value.toString();
         spans = MipsSyntax.spans(text);
         Tables.paint(this, row, marker.mark(row, column));
         return this;
      }

      @Override
      protected void paintComponent(Graphics graphics) {
         Graphics2D g = Theme.smooth(graphics);
         g.setColor(getBackground());
         g.fillRect(0, 0, getWidth(), getHeight());
         Font font = getFont();
         float x = 8;
         float y = (getHeight() - getFontMetrics(font).getHeight()) / 2f + getFontMetrics(font).getAscent();
         int at = 0;
         int colon = numbered ? text.indexOf(':') : -1;
         if (colon > 0 && !text.substring(0, colon).isBlank()
               && text.substring(0, colon).strip().chars().allMatch(Character::isDigit)) {
            x = part(g, font, text.substring(0, colon) + "  ", Theme.get().faint(), x, y);
            at = colon + 1;
         }
         for (MipsSyntax.Span span : spans) {
            if (span.start() >= at) {
               x = part(g, font, text.substring(at, span.start()), getForeground(), x, y);
               x = part(g, font, text.substring(span.start(), span.end()), MipsSyntax.color(span.kind()), x, y);
               at = span.end();
            }
         }
         part(g, font, text.substring(at), getForeground(), x, y);
         g.dispose();
      }

      private static float part(Graphics2D g, Font font, String s, Color color, float x, float y) {
         g.setFont(font);
         g.setColor(color);
         g.drawString(s, x, y);
         return x + (float) font.getStringBounds(s, g.getFontRenderContext()).getWidth();
      }
   }

   /** A titled strip above a table, with optional controls on the right. */
   public static JPanel section(String title, JComponent body, JComponent controls) {
      JPanel head = new JPanel(new BorderLayout());
      head.setBorder(BorderFactory.createEmptyBorder(5, 12, 5, 8));
      JLabel label = new JLabel(title) {
         private static final long serialVersionUID = 1L;

         @Override
         public void updateUI() {
            super.updateUI();
            setFont(Theme.ui(12, Font.BOLD));
            setForeground(Theme.get().text());
         }
      };
      head.add(label, BorderLayout.WEST);
      if (controls != null) {
         head.add(controls, BorderLayout.EAST);
      }
      JPanel section = new JPanel(new BorderLayout());
      section.add(head, BorderLayout.NORTH);
      section.add(body, BorderLayout.CENTER);
      return section;
   }

   /** What a table's place shows before there is anything to put in it. */
   public static JComponent empty(String message) {
      return new JLabel(message, SwingConstants.CENTER) {
         private static final long serialVersionUID = 1L;

         @Override
         public void updateUI() {
            super.updateUI();
            setFont(Theme.ui(13));
            setForeground(Theme.get().muted());
            setBackground(Theme.get().surface());
            setOpaque(true);
         }
      };
   }
}
