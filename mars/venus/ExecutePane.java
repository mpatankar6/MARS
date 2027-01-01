package mars.venus;
import mars.Settings;

import java.awt.BorderLayout;
import javax.swing.BorderFactory;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import mars.Globals;

/** The Execute tab: machine code above, memory below, and optionally the labels beside the code. */
@SuppressWarnings("this-escape")
public class ExecutePane extends JPanel {
   private static final long serialVersionUID = 1L;
   private static final double LABELS_SHARE = 0.72;

   private final RegistersWindow registers;
   private final Coprocessor1Window coprocessor1;
   private final Coprocessor0Window coprocessor0;
   private final TextSegmentWindow textSegment;
   private final DataSegmentWindow dataSegment;
   private final LabelsWindow labels;
   private final NumberDisplayBaseChooser valueDisplayBase;
   private final NumberDisplayBaseChooser addressDisplayBase;
   private final JSplitPane upper;
   private boolean cleared;

   public ExecutePane(VenusUI mainUI, RegistersWindow registers, Coprocessor1Window coprocessor1,
         Coprocessor0Window coprocessor0) {
      super(new BorderLayout());
      this.registers = registers;
      this.coprocessor1 = coprocessor1;
      this.coprocessor0 = coprocessor0;
      addressDisplayBase = new NumberDisplayBaseChooser("Hex addresses", Globals.getSettings().getBooleanSetting(Settings.DISPLAY_ADDRESSES_IN_HEX));
      addressDisplayBase.setToolTipText("Show memory addresses in hexadecimal, otherwise in decimal");
      valueDisplayBase = new NumberDisplayBaseChooser("Hex values", Globals.getSettings().getBooleanSetting(Settings.DISPLAY_VALUES_IN_HEX));
      valueDisplayBase.setToolTipText("Show memory and register contents in hexadecimal, otherwise in decimal");
      textSegment = new TextSegmentWindow();
      dataSegment = new DataSegmentWindow(addressDisplayBase, valueDisplayBase);
      labels = new LabelsWindow();

      upper = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, textSegment, labels);
      upper.setResizeWeight(LABELS_SHARE);
      JSplitPane halves = new JSplitPane(JSplitPane.VERTICAL_SPLIT, upper, dataSegment);
      halves.setResizeWeight(0.58);
      for (JSplitPane split : new JSplitPane[] {upper, halves}) {
         split.setContinuousLayout(true);
         split.setBorder(BorderFactory.createEmptyBorder());
      }
      add(halves, BorderLayout.CENTER);
      setLabelWindowVisibility(Globals.getSettings().getBooleanSetting(Settings.LABEL_WINDOW_VISIBILITY));
   }

   public void setLabelWindowVisibility(boolean visible) {
      labels.setVisible(visible);
      upper.setDividerSize(visible ? 7 : 0);
      upper.resetToPreferredSizes();
      if (visible && upper.getWidth() > 0) {
         upper.setDividerLocation(LABELS_SHARE);
      }
   }

   /** Empties every view. Does nothing if they are empty already. */
   public void clearPane() {
      if (cleared) {
         return;
      }
      textSegment.clearWindow();
      dataSegment.clearWindow();
      registers.clearWindow();
      coprocessor1.clearWindow();
      coprocessor0.clearWindow();
      labels.clearWindow();
      cleared = true;
   }

   void markDirty() {
      cleared = false;
   }

   public TextSegmentWindow getTextSegmentWindow() {
      return textSegment;
   }

   public DataSegmentWindow getDataSegmentWindow() {
      return dataSegment;
   }

   public RegistersWindow getRegistersWindow() {
      return registers;
   }

   public Coprocessor1Window getCoprocessor1Window() {
      return coprocessor1;
   }

   public Coprocessor0Window getCoprocessor0Window() {
      return coprocessor0;
   }

   public LabelsWindow getLabelsWindow() {
      return labels;
   }

   public int getValueDisplayBase() {
      return valueDisplayBase.getBase();
   }

   public int getAddressDisplayBase() {
      return addressDisplayBase.getBase();
   }

   public NumberDisplayBaseChooser getValueDisplayBaseChooser() {
      return valueDisplayBase;
   }

   public NumberDisplayBaseChooser getAddressDisplayBaseChooser() {
      return addressDisplayBase;
   }

   public void numberDisplayBaseChanged(NumberDisplayBaseChooser chooser) {
      if (chooser == valueDisplayBase) {
         registers.updateRegisters();
         coprocessor1.updateRegisters();
         coprocessor0.updateRegisters();
         dataSegment.updateValues();
      }
      else {
         dataSegment.updateDataAddresses();
         labels.updateLabelAddresses();
         textSegment.updateCodeAddresses();
      }
      textSegment.updateBasicStatements();
   }
}
