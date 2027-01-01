package mars.venus;
import mars.Settings;

import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.util.stream.IntStream;
import javax.swing.BorderFactory;
import javax.swing.JCheckBox;
import javax.swing.JPanel;
import mars.Globals;
import mars.mips.hardware.Coprocessor1;
import mars.mips.hardware.InvalidRegisterAccessException;
import mars.mips.hardware.Register;
import mars.util.Binary;
import mars.venus.ui.Tables;

/** Coprocessor 1: floating point registers, alone and paired as doubles, and the condition flags. */
@SuppressWarnings("this-escape")
public class Coprocessor1Window extends RegisterTable {
   private static final long serialVersionUID = 1L;
   private static final int FLOAT_COLUMN = 1;
   private static final int DOUBLE_COLUMN = 2;

   private final JCheckBox[] flags = new JCheckBox[Coprocessor1.getConditionFlagCount()];

   public Coprocessor1Window() {
      super(new String[] {"Name", "Float", "Double"},
         new String[] {"Hover over a register to see what it is for", "32-bit single precision value",
            "64-bit double precision value, held in a pair of registers"},
         usage(), FLOAT_COLUMN, 50, 95, 165);
      JPanel checks = new JPanel(new GridLayout(2, flags.length / 2));
      checks.setBorder(BorderFactory.createEmptyBorder(0, 10, 8, 10));
      for (int i = 0; i < flags.length; i++) {
         int flag = i;
         flags[i] = new JCheckBox(String.valueOf(i));
         flags[i].addActionListener(e -> {
            if (flags[flag].isSelected()) {
               Coprocessor1.setConditionFlag(flag);
            }
            else {
               Coprocessor1.clearConditionFlag(flag);
            }
            Globals.getGui().getMainPane().getExecutePane().markDirty();
         });
         checks.add(flags[i]);
      }
      add(Tables.section("Condition flags", checks, null), BorderLayout.SOUTH);
      fill(NumberDisplayBaseChooser.getBase(Globals.getSettings().getBooleanSetting(Settings.DISPLAY_VALUES_IN_HEX)));
   }

   private static String[] usage() {
      return IntStream.range(0, 32).mapToObj(i -> i % 2 == 1 ? "should not be referenced explicitly in your program"
         : i <= 2 ? "floating point subprogram return value"
         : i == 12 ? "floating point subprogram argument 1"
         : i == 14 ? "floating point subprogram argument 2"
         : i >= 20 ? "saved temporary (preserved across call)"
         : "temporary (not preserved across call)").toArray(String[]::new);
   }

   @Override
   void fill(int base) {
      Register[] registers = Coprocessor1.getRegisters();
      for (int row = 0; row < registers.length; row++) {
         set(row, 0, registers[row].getName());
         set(row, FLOAT_COLUMN, NumberDisplayBaseChooser.formatFloatNumber(registers[row].getValue(), base));
         set(row, DOUBLE_COLUMN, row % 2 == 1 ? "" : NumberDisplayBaseChooser.formatDoubleNumber(pair(row), base));
      }
      for (int i = 0; i < flags.length; i++) {
         flags[i].setSelected(Coprocessor1.getConditionFlag(i) != 0);
      }
   }

   private static long pair(int evenRegister) {
      try {
         return Coprocessor1.getLongFromRegisterPair(evenRegister);
      }
      catch (InvalidRegisterAccessException e) {
         throw new IllegalStateException(e);
      }
   }

   @Override
   void observeRegisters(boolean observe) {
      if (observe) {
         Coprocessor1.addRegistersObserver(this);
      }
      else {
         Coprocessor1.deleteRegistersObserver(this);
      }
   }

   @Override
   int rowOf(Register register) {
      return register.getNumber();
   }

   @Override
   void resetRegisters() {
      Coprocessor1.resetRegisters();
      Coprocessor1.clearConditionFlags();
   }

   @Override
   boolean isEditable(int row, int column) {
      return column == FLOAT_COLUMN || column == DOUBLE_COLUMN && row % 2 == 0;
   }

   @Override
   void store(String value, int row, int column) {
      synchronized (Globals.memoryAndRegistersLock) {
         try {
            if (column == FLOAT_COLUMN) {
               if (Binary.isHex(value)) {
                  Coprocessor1.updateRegister(row, Binary.stringToInt(value));
               }
               else {
                  Coprocessor1.setRegisterToFloat(row, Float.parseFloat(value));
               }
            }
            else if (Binary.isHex(value)) {
               Coprocessor1.setRegisterPairToLong(row, Binary.stringToLong(value));
            }
            else {
               Coprocessor1.setRegisterPairToDouble(row, Double.parseDouble(value));
            }
         }
         catch (InvalidRegisterAccessException e) {
            throw new IllegalStateException(e);
         }
      }
   }
}
