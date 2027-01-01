package mars.venus;

import javax.swing.JTabbedPane;

/** The register tables, one tab for the processor and one for each coprocessor. */
@SuppressWarnings("this-escape")
public class RegistersPane extends JTabbedPane {
   private static final long serialVersionUID = 1L;

   private final RegistersWindow registers;
   private final Coprocessor1Window coprocessor1;
   private final Coprocessor0Window coprocessor0;

   public RegistersPane(VenusUI mainUI, RegistersWindow registers, Coprocessor1Window coprocessor1,
         Coprocessor0Window coprocessor0) {
      this.registers = registers;
      this.coprocessor1 = coprocessor1;
      this.coprocessor0 = coprocessor0;
      addTab("Registers", registers);
      addTab("Coproc 1", coprocessor1);
      addTab("Coproc 0", coprocessor0);
      setToolTipTextAt(0, "Processor registers");
      setToolTipTextAt(1, "Coprocessor 1, the floating point unit");
      setToolTipTextAt(2, "Coprocessor 0, exceptions and interrupts");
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
}
