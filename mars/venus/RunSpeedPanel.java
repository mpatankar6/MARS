package mars.venus;

import java.awt.BorderLayout;
import java.awt.Dimension;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import mars.Globals;
import mars.venus.ui.Theme;

/** How fast Go runs. Below full speed the tables follow along after every instruction. */
public class RunSpeedPanel extends JPanel {
   private static final long serialVersionUID = 1L;

   /** Special value meaning as fast as possible, not a real number of instructions a second. */
   public static final double UNLIMITED_SPEED = 40;

   private static final int FASTEST_LIMITED = 35;
   private static final int UNLIMITED = 36;

   private static RunSpeedPanel instance;

   private final JSlider slider = new JSlider(0, UNLIMITED, UNLIMITED);
   private final JLabel label = new JLabel();
   private volatile int index = UNLIMITED;

   /** The one speed control, shared with tools that run on their own. */
   public static RunSpeedPanel getInstance() {
      if (instance == null) {
         instance = new RunSpeedPanel();
         Globals.runSpeedPanelExists = true;
      }
      return instance;
   }

   private RunSpeedPanel() {
      super(new BorderLayout(8, 0));
      setOpaque(false);
      slider.setOpaque(false);
      slider.setPreferredSize(new Dimension(120, 24));
      slider.getAccessibleContext().setAccessibleName("Run speed");
      label.setPreferredSize(new Dimension(84, 20));
      slider.addChangeListener(e -> {
         index = slider.getValue();
         describe();
      });
      setToolTipText("How fast the program runs. At 30 a second or less, the tables update after every instruction");
      slider.setToolTipText(getToolTipText());
      describe();
      add(slider, BorderLayout.CENTER);
      add(label, BorderLayout.EAST);
   }

   @Override
   public void updateUI() {
      super.updateUI();
      if (label != null) {
         label.setFont(Theme.ui(12));
         label.setForeground(Theme.get().muted());
      }
   }

   public double getRunSpeed() {
      return speed(index);
   }

   /** 0.05 to 0.5 in six steps, then whole numbers from 1 to 30, then no limit. */
   private static double speed(int index) {
      return index > FASTEST_LIMITED ? UNLIMITED_SPEED
         : index == 0 ? 0.05 : index <= 5 ? index / 10.0 : index - 5;
   }

   private void describe() {
      double speed = speed(index);
      label.setText(index > FASTEST_LIMITED ? "Full speed"
         : (speed < 1 ? String.valueOf(speed) : String.valueOf((int) speed)) + " / second");
      updateUI();
   }
}
