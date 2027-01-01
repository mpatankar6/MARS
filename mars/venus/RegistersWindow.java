package mars.venus;
import mars.Settings;

import mars.Globals;
import mars.mips.hardware.Register;
import mars.mips.hardware.RegisterFile;
import mars.util.Binary;

/** The processor's general registers, with pc, hi and lo. */
@SuppressWarnings("this-escape")
public class RegistersWindow extends RegisterTable {
   private static final long serialVersionUID = 1L;
   private static final int ZERO = 0;
   private static final int RA = 31;
   private static final int PC = 32;
   private static final int HI = 33;
   private static final int LO = 34;
   private static final int VALUE_COLUMN = 2;

   private static final String TEMPORARY = "temporary (not preserved across call)";
   private static final String SAVED = "saved temporary (preserved across call)";
   private static final String RESULT = "expression evaluation and results of a function";
   private static final String KERNEL = "reserved for OS kernel";
   private static final String[] USAGE = {
      "constant 0", "reserved for assembler", RESULT, RESULT,
      "argument 1", "argument 2", "argument 3", "argument 4",
      TEMPORARY, TEMPORARY, TEMPORARY, TEMPORARY, TEMPORARY, TEMPORARY, TEMPORARY, TEMPORARY,
      SAVED, SAVED, SAVED, SAVED, SAVED, SAVED, SAVED, SAVED,
      TEMPORARY, TEMPORARY, KERNEL, KERNEL,
      "pointer to global area", "stack pointer", "frame pointer", "return address (used by function call)",
      "program counter", "high-order word of multiply product, or divide remainder",
      "low-order word of multiply product, or divide quotient"
   };

   public RegistersWindow() {
      super(new String[] {"Name", "No.", "Value"},
         new String[] {"Hover over a register to see what it is for", "The register's number", "Its 32-bit value"},
         USAGE, VALUE_COLUMN, 60, 40, 110);
      fill(NumberDisplayBaseChooser.getBase(Globals.getSettings().getBooleanSetting(Settings.DISPLAY_VALUES_IN_HEX)));
   }

   @Override
   void fill(int base) {
      for (Register register : RegisterFile.getRegisters()) {
         int row = register.getNumber();
         set(row, 0, register.getName());
         set(row, 1, register.getNumber());
         set(row, VALUE_COLUMN, NumberDisplayBaseChooser.formatNumber(register.getValue(), base));
      }
      special(PC, "pc", NumberDisplayBaseChooser.formatUnsignedInteger(RegisterFile.getProgramCounter(), base));
      special(HI, "hi", NumberDisplayBaseChooser.formatNumber(RegisterFile.getValue(HI), base));
      special(LO, "lo", NumberDisplayBaseChooser.formatNumber(RegisterFile.getValue(LO), base));
   }

   private void special(int row, String name, String value) {
      set(row, 0, name);
      set(row, 1, "");
      set(row, VALUE_COLUMN, value);
   }

   @Override
   void observeRegisters(boolean observe) {
      if (observe) {
         RegisterFile.addRegistersObserver(this);
      }
      else {
         RegisterFile.deleteRegistersObserver(this);
      }
   }

   @Override
   int rowOf(Register register) {
      return register.getNumber();
   }

   @Override
   void resetRegisters() {
      RegisterFile.resetRegisters();
   }

   @Override
   boolean isEditable(int row, int column) {
      return column == VALUE_COLUMN && row != ZERO && row != RA && row != PC;
   }

   @Override
   void store(String value, int row, int column) {
      int word = Binary.stringToInt(value);
      synchronized (Globals.memoryAndRegistersLock) {
         RegisterFile.updateRegister(row, word);
      }
   }
}
