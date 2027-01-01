package mars.venus;
import mars.Settings;

import mars.Globals;
import mars.mips.hardware.Coprocessor0;
import mars.mips.hardware.Register;
import mars.util.Binary;

/** Coprocessor 0: the registers describing exceptions and interrupts. */
@SuppressWarnings("this-escape")
public class Coprocessor0Window extends RegisterTable {
   private static final long serialVersionUID = 1L;
   private static final int VALUE_COLUMN = 2;

   public Coprocessor0Window() {
      super(new String[] {"Name", "No.", "Value"},
         new String[] {"Hover over a register to see what it is for",
            "The register's number. In your program, put $ before it", "Its 32-bit value"},
         new String[] {"Memory address at which address exception occurred", "Interrupt mask and enable bits",
            "Exception type and pending interrupt bits", "Address of instruction that caused exception"},
         VALUE_COLUMN, 100, 40, 110);
      fill(NumberDisplayBaseChooser.getBase(Globals.getSettings().getBooleanSetting(Settings.DISPLAY_VALUES_IN_HEX)));
   }

   @Override
   void fill(int base) {
      Register[] registers = Coprocessor0.getRegisters();
      for (int row = 0; row < registers.length; row++) {
         set(row, 0, registers[row].getName());
         set(row, 1, registers[row].getNumber());
         set(row, VALUE_COLUMN, NumberDisplayBaseChooser.formatNumber(registers[row].getValue(), base));
      }
   }

   @Override
   void observeRegisters(boolean observe) {
      if (observe) {
         Coprocessor0.addRegistersObserver(this);
      }
      else {
         Coprocessor0.deleteRegistersObserver(this);
      }
   }

   @Override
   int rowOf(Register register) {
      return Coprocessor0.getRegisterPosition(register);
   }

   @Override
   void resetRegisters() {
      Coprocessor0.resetRegisters();
   }

   @Override
   boolean isEditable(int row, int column) {
      return column == VALUE_COLUMN;
   }

   @Override
   void store(String value, int row, int column) {
      int word = Binary.stringToInt(value);
      synchronized (Globals.memoryAndRegistersLock) {
         Coprocessor0.updateRegister(Coprocessor0.getRegisters()[row].getNumber(), word);
      }
   }
}
