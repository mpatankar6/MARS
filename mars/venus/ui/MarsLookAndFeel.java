package mars.venus.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.ButtonModel;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JSlider;
import javax.swing.JTabbedPane;
import javax.swing.LookAndFeel;
import javax.swing.UIManager;
import javax.swing.UnsupportedLookAndFeelException;
import javax.swing.UIDefaults;
import javax.swing.border.AbstractBorder;
import javax.swing.border.Border;
import javax.swing.plaf.BorderUIResource;
import javax.swing.plaf.ColorUIResource;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.FontUIResource;
import javax.swing.plaf.IconUIResource;
import javax.swing.plaf.InsetsUIResource;
import javax.swing.plaf.basic.BasicArrowButton;
import javax.swing.plaf.basic.BasicButtonUI;
import javax.swing.plaf.basic.BasicComboBoxUI;
import javax.swing.plaf.basic.BasicScrollBarUI;
import javax.swing.plaf.basic.BasicSliderUI;
import javax.swing.plaf.basic.BasicSplitPaneDivider;
import javax.swing.plaf.basic.BasicSplitPaneUI;
import javax.swing.plaf.basic.BasicTabbedPaneUI;
import javax.swing.plaf.basic.BasicTextAreaUI;
import javax.swing.plaf.basic.BasicTextFieldUI;
import javax.swing.plaf.basic.BasicToggleButtonUI;
import javax.swing.plaf.metal.DefaultMetalTheme;
import javax.swing.plaf.metal.MetalLookAndFeel;
import javax.swing.text.Caret;
import javax.swing.text.DefaultCaret;
import javax.swing.text.DefaultHighlighter;
import javax.swing.text.Highlighter;

/**
 * A flat look for everything, the MARS tools and settings dialogs included. Metal supplies the
 * plumbing; the parts people see are replaced here. Needs nothing outside the JDK.
 */
public final class MarsLookAndFeel extends MetalLookAndFeel {
   private static final long serialVersionUID = 1L;

   /** Client property: "primary" for the one filled button, "tool" for borderless icon buttons. */
   public static final String VARIANT = "mars.variant";

   public MarsLookAndFeel() {
      setCurrentTheme(new Colors());
   }

   @Override
   public String getName() {
      return "MARS";
   }

   @Override
   public String getID() {
      return "MARS";
   }

   @Override
   protected void initClassDefaults(UIDefaults table) {
      super.initClassDefaults(table);
      table.put("ClassLoader", MarsLookAndFeel.class.getClassLoader());
      String prefix = MarsLookAndFeel.class.getName() + "$";
      table.put("ButtonUI", prefix + "FlatButton");
      table.put("ToggleButtonUI", prefix + "FlatToggle");
      table.put("TabbedPaneUI", prefix + "FlatTabs");
      table.put("ScrollBarUI", prefix + "FlatScrollBar");
      table.put("ComboBoxUI", prefix + "FlatCombo");
      table.put("SliderUI", prefix + "FlatSlider");
      table.put("SplitPaneUI", prefix + "FlatSplit");
      table.put("TextFieldUI", prefix + "FlatField");
      table.put("TextAreaUI", prefix + "FlatArea");
      if (Theme.MAC && Boolean.getBoolean("apple.laf.useScreenMenuBar")) {
         useScreenMenuBar(table);
      }
   }

   /** Only the Mac's own menu bar delegate knows how to put a JMenuBar at the top of the screen. */
   private static void useScreenMenuBar(UIDefaults table) {
      try {
         LookAndFeel aqua = UIManager.createLookAndFeel("Mac OS X");
         aqua.initialize();
         Object delegate = aqua.getDefaults().get("MenuBarUI");
         if (delegate != null) {
            table.put("MenuBarUI", delegate);
         }
      }
      catch (UnsupportedLookAndFeelException e) {
         // The menus stay in the window.
      }
   }

   @Override
   protected void initComponentDefaults(UIDefaults table) {
      super.initComponentDefaults(table);
      Palette p = Theme.get();
      Border line = new BorderUIResource(BorderFactory.createLineBorder(p.border()));
      table.put("Button.border", new BorderUIResource(BorderFactory.createEmptyBorder(6, 14, 6, 14)));
      table.put("ToggleButton.border", table.get("Button.border"));
      table.put("TextField.border", new BorderUIResource(new FieldBorder()));
      table.put("TextField.background", color(p.field()));
      table.put("TextField.inactiveBackground", color(p.window()));
      table.put("FormattedTextField.border", table.get("TextField.border"));
      table.put("FormattedTextField.background", color(p.field()));
      table.put("TextArea.background", color(p.surface()));
      table.put("TextPane.background", color(p.surface()));
      table.put("EditorPane.background", color(p.surface()));
      for (String text : new String[] {"TextField", "TextArea", "TextPane", "EditorPane", "FormattedTextField"}) {
         table.put(text + ".foreground", color(p.text()));
         table.put(text + ".caretForeground", color(p.accent()));
         table.put(text + ".selectionBackground", color(p.selection()));
         table.put(text + ".selectionForeground", color(p.text()));
         table.put(text + ".inactiveForeground", color(p.muted()));
      }
      table.put("CheckBox.icon", new IconUIResource(new CheckIcon(false)));
      table.put("RadioButton.icon", new IconUIResource(new CheckIcon(true)));
      table.put("ScrollPane.border", line);
      table.put("ScrollBar.width", 12);
      table.put("SplitPane.dividerSize", 7);
      table.put("SplitPane.border", new BorderUIResource(BorderFactory.createEmptyBorder()));
      table.put("TabbedPane.contentBorderInsets", new InsetsUIResource(0, 0, 0, 0));
      table.put("TabbedPane.tabAreaInsets", new InsetsUIResource(0, 8, 0, 8));
      table.put("TabbedPane.tabInsets", new InsetsUIResource(8, 12, 8, 12));
      table.put("TabbedPane.selectedTabPadInsets", new InsetsUIResource(0, 0, 0, 0));
      table.put("TabbedPane.contentAreaColor", color(p.surface()));
      table.put("Table.background", color(p.surface()));
      table.put("Table.foreground", color(p.text()));
      table.put("Table.gridColor", color(p.surface()));
      table.put("Table.selectionBackground", color(p.selection()));
      table.put("Table.selectionForeground", color(p.text()));
      table.put("Table.focusCellHighlightBorder",
         new BorderUIResource(BorderFactory.createEmptyBorder(1, 1, 1, 1)));
      table.put("Table.scrollPaneBorder", line);
      table.put("TableHeader.background", color(p.surface()));
      table.put("TableHeader.foreground", color(p.muted()));
      table.put("TableHeader.font", new FontUIResource(Theme.ui(11)));
      table.put("TableHeader.cellBorder", new BorderUIResource(BorderFactory.createCompoundBorder(
         BorderFactory.createMatteBorder(0, 0, 1, 0, p.border()),
         BorderFactory.createEmptyBorder(5, 8, 5, 8))));
      table.put("List.background", color(p.surface()));
      table.put("List.selectionBackground", color(p.selection()));
      table.put("List.selectionForeground", color(p.text()));
      table.put("ComboBox.background", color(p.field()));
      table.put("ComboBox.foreground", color(p.text()));
      table.put("ComboBox.selectionBackground", color(p.selection()));
      table.put("ComboBox.selectionForeground", color(p.text()));
      table.put("ToolTip.background", color(p.dark() ? p.hover() : p.text()));
      table.put("ToolTip.foreground", color(p.dark() ? p.text() : p.surface()));
      table.put("ToolTip.font", new FontUIResource(Theme.ui(12)));
      table.put("ToolTip.border", new BorderUIResource(BorderFactory.createEmptyBorder(5, 8, 5, 8)));
      table.put("PopupMenu.border", new BorderUIResource(BorderFactory.createCompoundBorder(
         BorderFactory.createLineBorder(p.border()), BorderFactory.createEmptyBorder(4, 0, 4, 0))));
      table.put("PopupMenu.background", color(p.surface()));
      table.put("TitledBorder.border", line);
      table.put("TitledBorder.titleColor", color(p.muted()));
      table.put("OptionPane.errorIcon", new IconUIResource(new BadgeIcon("!", p.error())));
      table.put("OptionPane.warningIcon", new IconUIResource(new BadgeIcon("!", p.waiting())));
      table.put("OptionPane.questionIcon", new IconUIResource(new BadgeIcon("?", p.accent())));
      table.put("OptionPane.informationIcon", new IconUIResource(new BadgeIcon("i", p.accent())));
   }

   private static ColorUIResource color(Color color) {
      return new ColorUIResource(color);
   }

   /** Metal's own color roles, filled from the palette. */
   private static final class Colors extends DefaultMetalTheme {
      private final Palette p = Theme.get();
      private final FontUIResource font = new FontUIResource(Theme.ui(13));
      private final FontUIResource small = new FontUIResource(Theme.ui(11));

      @Override public String getName() { return "MARS"; }
      @Override protected ColorUIResource getPrimary1() { return color(p.accent()); }
      @Override protected ColorUIResource getPrimary2() { return color(p.selection()); }
      @Override protected ColorUIResource getPrimary3() { return color(p.selection()); }
      @Override protected ColorUIResource getSecondary1() { return color(p.border()); }
      @Override protected ColorUIResource getSecondary2() { return color(p.border()); }
      @Override protected ColorUIResource getSecondary3() { return color(p.window()); }
      @Override protected ColorUIResource getBlack() { return color(p.text()); }
      @Override protected ColorUIResource getWhite() { return color(p.surface()); }
      @Override public ColorUIResource getInactiveControlTextColor() { return color(p.faint()); }
      @Override public ColorUIResource getMenuDisabledForeground() { return color(p.faint()); }
      @Override public FontUIResource getControlTextFont() { return font; }
      @Override public FontUIResource getSystemTextFont() { return font; }
      @Override public FontUIResource getUserTextFont() { return font; }
      @Override public FontUIResource getMenuTextFont() { return font; }
      @Override public FontUIResource getWindowTitleFont() { return font; }
      @Override public FontUIResource getSubTextFont() { return small; }
   }

   private static void paintButton(Graphics graphics, AbstractButton b) {
      Palette p = Theme.get();
      ButtonModel model = b.getModel();
      Object variant = b.getClientProperty(VARIANT);
      boolean down = model.isArmed() && model.isPressed();
      Color fill;
      Color edge = null;
      if ("primary".equals(variant) && b.isEnabled()) {
         fill = down || model.isRollover() ? p.accentHover() : p.accent();
      }
      else if ("tool".equals(variant)) {
         fill = !b.isEnabled() ? null : down ? p.pressed() : model.isRollover() || model.isSelected() ? p.hover() : null;
      }
      else {
         fill = down || model.isSelected() ? p.pressed() : model.isRollover() && b.isEnabled() ? p.hover() : p.field();
         edge = p.border();
      }
      Graphics2D g = Theme.smooth(graphics);
      var shape = new RoundRectangle2D.Double(.5, .5, b.getWidth() - 1, b.getHeight() - 1, 10, 10);
      if (fill != null && b.isContentAreaFilled()) {
         g.setColor(fill);
         g.fill(shape);
      }
      if (edge != null && b.isContentAreaFilled()) {
         g.setColor(edge);
         g.draw(shape);
      }
      if (b.isFocusOwner() && b.isFocusPainted()) {
         g.setColor(p.accent());
         g.setStroke(new BasicStroke(1.5f));
         g.draw(shape);
      }
      g.dispose();
   }

   private static void paintButtonText(Graphics graphics, AbstractButton b, Rectangle r, String text) {
      Palette p = Theme.get();
      Graphics2D g = Theme.smooth(graphics);
      FontMetrics metrics = g.getFontMetrics(b.getFont());
      g.setFont(b.getFont());
      g.setColor(b.isEnabled() ? b.getForeground() : p.faint());
      g.drawString(text, r.x, r.y + metrics.getAscent());
      g.dispose();
   }

   public static final class FlatButton extends BasicButtonUI {
      public static ComponentUI createUI(JComponent c) {
         return new FlatButton();
      }

      @Override
      protected void installDefaults(AbstractButton b) {
         super.installDefaults(b);
         b.setOpaque(false);
         b.setRolloverEnabled(true);
      }

      @Override
      public void paint(Graphics g, JComponent c) {
         AbstractButton b = (AbstractButton) c;
         if ("primary".equals(b.getClientProperty(VARIANT))) {
            b.setForeground(Theme.get().onAccent());
         }
         paintButton(g, b);
         super.paint(g, c);
      }

      @Override
      protected void paintButtonPressed(Graphics g, AbstractButton b) {
      }

      @Override
      protected void paintText(Graphics g, AbstractButton b, Rectangle r, String text) {
         paintButtonText(g, b, r, text);
      }
   }

   public static final class FlatToggle extends BasicToggleButtonUI {
      public static ComponentUI createUI(JComponent c) {
         return new FlatToggle();
      }

      @Override
      protected void installDefaults(AbstractButton b) {
         super.installDefaults(b);
         b.setOpaque(false);
         b.setRolloverEnabled(true);
      }

      @Override
      public void paint(Graphics g, JComponent c) {
         paintButton(g, (AbstractButton) c);
         super.paint(g, c);
      }

      @Override
      protected void paintButtonPressed(Graphics g, AbstractButton b) {
      }

      @Override
      protected void paintText(Graphics g, AbstractButton b, Rectangle r, String text) {
         paintButtonText(g, b, r, text);
      }
   }

   public static final class FlatTabs extends BasicTabbedPaneUI {
      public static ComponentUI createUI(JComponent c) {
         return new FlatTabs();
      }

      @Override
      protected void installDefaults() {
         super.installDefaults();
         tabPane.setOpaque(true);
         tabPane.setBackground(new ColorUIResource(Theme.get().window()));
      }

      @Override
      protected int calculateTabHeight(int placement, int index, int fontHeight) {
         return placement == JTabbedPane.TOP || placement == JTabbedPane.BOTTOM
            ? 34 : super.calculateTabHeight(placement, index, fontHeight);
      }

      @Override
      protected int getTabLabelShiftY(int placement, int index, boolean selected) {
         return 0;
      }

      @Override
      protected int getTabLabelShiftX(int placement, int index, boolean selected) {
         return 0;
      }

      @Override
      protected void paintTabBackground(Graphics g, int placement, int index,
            int x, int y, int w, int h, boolean selected) {
      }

      @Override
      protected void paintTabBorder(Graphics graphics, int placement, int index,
            int x, int y, int w, int h, boolean selected) {
         Palette p = Theme.get();
         Graphics2D g = Theme.smooth(graphics);
         if (index == getRolloverTab() && !selected) {
            g.setColor(p.hover());
            g.fill(new RoundRectangle2D.Double(x + 2, y + 4, w - 4, h - 8, 10, 10));
         }
         if (selected) {
            g.setColor(p.accent());
            g.fill(new RoundRectangle2D.Double(x + 10, y + h - 3, w - 20, 2.5, 2.5, 2.5));
         }
         g.dispose();
      }

      @Override
      protected void paintText(Graphics graphics, int placement, Font font, FontMetrics metrics,
            int index, String title, Rectangle r, boolean selected) {
         Palette p = Theme.get();
         Graphics2D g = Theme.smooth(graphics);
         g.setFont(font);
         g.setColor(!tabPane.isEnabledAt(index) ? p.faint() : selected ? p.text() : p.muted());
         g.drawString(title, r.x, r.y + metrics.getAscent());
         g.dispose();
      }

      @Override
      protected void paintContentBorder(Graphics g, int placement, int selected) {
         if (placement == JTabbedPane.TOP && tabPane.getTabCount() > 0) {
            int y = calculateTabAreaHeight(placement, runCount, maxTabHeight) - 1;
            g.setColor(Theme.get().border());
            g.fillRect(0, y, tabPane.getWidth(), 1);
         }
      }

      @Override
      protected void paintFocusIndicator(Graphics graphics, int placement, Rectangle[] rects, int index,
            Rectangle icon, Rectangle text, boolean selected) {
         if (selected && tabPane.isFocusOwner()) {
            Graphics2D g = Theme.smooth(graphics);
            g.setColor(Theme.get().accent());
            Rectangle r = rects[index];
            g.draw(new RoundRectangle2D.Double(r.x + 2.5, r.y + 4.5, r.width - 5, r.height - 9, 10, 10));
            g.dispose();
         }
      }
   }

   public static final class FlatScrollBar extends BasicScrollBarUI {
      public static ComponentUI createUI(JComponent c) {
         return new FlatScrollBar();
      }

      @Override
      protected JButton createDecreaseButton(int orientation) {
         return none();
      }

      @Override
      protected JButton createIncreaseButton(int orientation) {
         return none();
      }

      private static JButton none() {
         JButton button = new JButton();
         button.setPreferredSize(new Dimension());
         button.setMinimumSize(new Dimension());
         button.setMaximumSize(new Dimension());
         return button;
      }

      @Override
      protected void paintTrack(Graphics g, JComponent c, Rectangle r) {
         g.setColor(Theme.get().surface());
         g.fillRect(r.x, r.y, r.width, r.height);
      }

      @Override
      protected void paintThumb(Graphics graphics, JComponent c, Rectangle r) {
         if (r.isEmpty() || !scrollbar.isEnabled()) {
            return;
         }
         Graphics2D g = Theme.smooth(graphics);
         g.setColor(isDragging || isThumbRollover() ? Theme.get().faint() : Theme.get().pressed());
         g.fill(new RoundRectangle2D.Double(r.x + 3, r.y + 3, r.width - 6, r.height - 6, 6, 6));
         g.dispose();
      }
   }

   public static final class FlatSlider extends BasicSliderUI {
      public FlatSlider(JSlider slider) {
         super(slider);
      }

      public static ComponentUI createUI(JComponent c) {
         return new FlatSlider((JSlider) c);
      }

      @Override
      protected Dimension getThumbSize() {
         return new Dimension(14, 14);
      }

      @Override
      public void paintTrack(Graphics graphics) {
         if (slider.getOrientation() != JSlider.HORIZONTAL) {
            super.paintTrack(graphics);
            return;
         }
         Graphics2D g = Theme.smooth(graphics);
         double y = trackRect.getCenterY() - 2;
         g.setColor(Theme.get().pressed());
         g.fill(new RoundRectangle2D.Double(trackRect.x, y, trackRect.width, 4, 4, 4));
         g.setColor(Theme.get().accent());
         g.fill(new RoundRectangle2D.Double(trackRect.x, y, thumbRect.getCenterX() - trackRect.x, 4, 4, 4));
         g.dispose();
      }

      @Override
      public void paintThumb(Graphics graphics) {
         Graphics2D g = Theme.smooth(graphics);
         var knob = new Ellipse2D.Double(thumbRect.x + 1, thumbRect.y + 1, 12, 12);
         g.setColor(Color.WHITE);
         g.fill(knob);
         g.setColor(slider.isFocusOwner() ? Theme.get().accent() : Theme.get().faint());
         g.draw(knob);
         g.dispose();
      }

      @Override
      public void paintFocus(Graphics g) {
      }
   }

   public static final class FlatCombo extends BasicComboBoxUI {
      public static ComponentUI createUI(JComponent c) {
         return new FlatCombo();
      }

      @Override
      protected void installDefaults() {
         super.installDefaults();
         comboBox.setBorder(new BorderUIResource(new FieldBorder()));
      }

      @Override
      protected JButton createArrowButton() {
         return new ComboArrow();
      }

      @Override
      public void paintCurrentValueBackground(Graphics g, Rectangle bounds, boolean focus) {
      }
   }

   private static final class ComboArrow extends BasicArrowButton {
      private static final long serialVersionUID = 1L;

      ComboArrow() {
         super(SOUTH);
         setBorder(BorderFactory.createEmptyBorder());
      }

      @Override
      public void paint(Graphics graphics) {
         Graphics2D g = Theme.smooth(graphics);
         double x = getWidth() / 2.0;
         double y = getHeight() / 2.0;
         Path2D chevron = new Path2D.Double();
         chevron.moveTo(x - 3.5, y - 1.5);
         chevron.lineTo(x, y + 2);
         chevron.lineTo(x + 3.5, y - 1.5);
         g.setColor(isEnabled() ? Theme.get().muted() : Theme.get().faint());
         g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
         g.draw(chevron);
         g.dispose();
      }
   }

   public static final class FlatSplit extends BasicSplitPaneUI {
      public static ComponentUI createUI(JComponent c) {
         return new FlatSplit();
      }

      @Override
      public BasicSplitPaneDivider createDefaultDivider() {
         return new Divider(this);
      }
   }

   private static final class Divider extends BasicSplitPaneDivider {
      private static final long serialVersionUID = 1L;

      Divider(BasicSplitPaneUI ui) {
         super(ui);
         setBorder(null);
      }

      @Override
      public void paint(Graphics g) {
         g.setColor(Theme.get().window());
         g.fillRect(0, 0, getWidth(), getHeight());
         g.setColor(Theme.get().border());
         if (orientation == javax.swing.JSplitPane.HORIZONTAL_SPLIT) {
            g.fillRect(getWidth() / 2, 0, 1, getHeight());
         }
         else {
            g.fillRect(0, getHeight() / 2, getWidth(), 1);
         }
      }
   }

   /** Keeps its caret and selection through a change of theme: Swing only replaces ones marked as its own. */
   public static class FlatArea extends BasicTextAreaUI {
      public static ComponentUI createUI(JComponent c) {
         return new FlatArea();
      }

      @Override
      protected Caret createCaret() {
         return new DefaultCaret();
      }

      @Override
      protected Highlighter createHighlighter() {
         return new DefaultHighlighter();
      }
   }

   /** Keeps its caret as FlatArea does, and repaints its border on focus changes, which Swing's own fields do not. */
   public static final class FlatField extends BasicTextFieldUI implements FocusListener {
      @Override
      protected Caret createCaret() {
         return new DefaultCaret();
      }

      @Override
      protected Highlighter createHighlighter() {
         return new DefaultHighlighter();
      }

      public static ComponentUI createUI(JComponent c) {
         return new FlatField();
      }

      @Override
      protected void installListeners() {
         super.installListeners();
         getComponent().addFocusListener(this);
      }

      @Override
      protected void uninstallListeners() {
         getComponent().removeFocusListener(this);
         super.uninstallListeners();
      }

      @Override
      public void focusGained(FocusEvent e) {
         e.getComponent().repaint();
      }

      @Override
      public void focusLost(FocusEvent e) {
         e.getComponent().repaint();
      }
   }

   private static final class FieldBorder extends AbstractBorder {
      private static final long serialVersionUID = 1L;

      @Override
      public Insets getBorderInsets(Component c, Insets insets) {
         insets.set(5, 8, 5, 8);
         return insets;
      }

      @Override
      public void paintBorder(Component c, Graphics graphics, int x, int y, int w, int h) {
         Graphics2D g = Theme.smooth(graphics);
         g.translate(x, y);
         // Cover the square corners of the field's own background.
         var corners = new java.awt.geom.Area(new Rectangle(0, 0, w, h));
         var shape = new RoundRectangle2D.Double(.5, .5, w - 1, h - 1, 8, 8);
         corners.subtract(new java.awt.geom.Area(shape));
         Component parent = c.getParent();
         g.setColor(parent == null ? Theme.get().window() : parent.getBackground());
         g.fill(corners);
         boolean focused = c.isFocusOwner();
         g.setColor(focused ? Theme.get().accent() : Theme.get().border());
         g.setStroke(new BasicStroke(focused ? 1.5f : 1f));
         g.draw(shape);
         g.dispose();
      }
   }

   private record CheckIcon(boolean round) implements Icon {
      @Override public int getIconWidth() { return 16; }
      @Override public int getIconHeight() { return 16; }

      @Override
      public void paintIcon(Component c, Graphics graphics, int x, int y) {
         Palette p = Theme.get();
         boolean on = ((AbstractButton) c).isSelected();
         Graphics2D g = Theme.smooth(graphics);
         g.translate(x, y);
         var box = new RoundRectangle2D.Double(1.5, 1.5, 13, 13, round ? 13 : 5, round ? 13 : 5);
         g.setColor(on ? (c.isEnabled() ? p.accent() : p.faint()) : p.field());
         g.fill(box);
         g.setColor(on ? g.getColor() : c.isEnabled() ? p.faint() : p.border());
         g.draw(box);
         if (on && round) {
            g.setColor(p.onAccent());
            g.fill(new Ellipse2D.Double(5.5, 5.5, 5, 5));
         }
         else if (on) {
            Path2D tick = new Path2D.Double();
            tick.moveTo(4.8, 8.2);
            tick.lineTo(7, 10.5);
            tick.lineTo(11.2, 5.6);
            g.setColor(p.onAccent());
            g.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(tick);
         }
         g.dispose();
      }
   }

   private record BadgeIcon(String mark, Color color) implements Icon {
      @Override public int getIconWidth() { return 36; }
      @Override public int getIconHeight() { return 36; }

      @Override
      public void paintIcon(Component c, Graphics graphics, int x, int y) {
         Graphics2D g = Theme.smooth(graphics);
         g.setColor(color);
         g.fill(new Ellipse2D.Double(x + 1, y + 1, 34, 34));
         g.setColor(Theme.get().surface());
         g.setFont(Theme.ui(20, Font.BOLD));
         FontMetrics metrics = g.getFontMetrics();
         g.drawString(mark, x + 18 - metrics.stringWidth(mark) / 2f, y + 25);
         g.dispose();
      }
   }
}
