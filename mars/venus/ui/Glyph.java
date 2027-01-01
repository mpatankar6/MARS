package mars.venus.ui;

import java.awt.BasicStroke;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import javax.swing.Icon;

/** Toolbar icons, drawn as vectors on an 18 by 18 grid in the component's own color. */
public enum Glyph implements Icon {
   ASSEMBLE, RUN, STEP, BACK, PAUSE, STOP, RESET, CLOSE, APPEARANCE, LEFT, RIGHT;

   @Override
   public int getIconWidth() {
      return this == CLOSE ? 10 : 18;
   }

   @Override
   public int getIconHeight() {
      return this == CLOSE ? 10 : 18;
   }

   @Override
   public void paintIcon(Component c, Graphics graphics, int x, int y) {
      Graphics2D g = Theme.smooth(graphics);
      g.translate(x, y);
      g.setColor(c.isEnabled() ? c.getForeground() : Theme.get().faint());
      g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
      switch (this) {
         case ASSEMBLE -> {
            g.draw(path(false, 6, 5, 2, 9, 6, 13));
            g.draw(path(false, 12, 5, 16, 9, 12, 13));
            g.draw(new Line2D.Double(10.2, 3.5, 7.8, 14.5));
         }
         case RUN -> g.fill(path(true, 5, 3, 15, 9, 5, 15));
         case STEP -> {
            g.fill(path(true, 4, 3.5, 12, 9, 4, 14.5));
            g.draw(new Line2D.Double(14, 4, 14, 14));
         }
         case BACK -> {
            g.fill(path(true, 14, 3.5, 6, 9, 14, 14.5));
            g.draw(new Line2D.Double(4, 4, 4, 14));
         }
         case PAUSE -> {
            g.fill(new RoundRectangle2D.Double(4.5, 3.5, 3, 11, 1.5, 1.5));
            g.fill(new RoundRectangle2D.Double(10.5, 3.5, 3, 11, 1.5, 1.5));
         }
         case STOP -> g.fill(new RoundRectangle2D.Double(4, 4, 10, 10, 2.5, 2.5));
         case RESET -> {
            g.draw(new Arc2D.Double(3.5, 3.5, 11, 11, 120, 290, Arc2D.OPEN));
            g.fill(path(true, 3.2, 2.4, 8.4, 3.2, 4.8, 7));
         }
         case CLOSE -> {
            g.draw(new Line2D.Double(2, 2, 8, 8));
            g.draw(new Line2D.Double(8, 2, 2, 8));
         }
         case APPEARANCE -> {
            g.draw(new Ellipse2D.Double(3, 3, 12, 12));
            g.fill(new Arc2D.Double(3, 3, 12, 12, 90, 180, Arc2D.PIE));
         }
         case LEFT -> g.draw(path(false, 11, 4.5, 6.5, 9, 11, 13.5));
         case RIGHT -> g.draw(path(false, 7, 4.5, 11.5, 9, 7, 13.5));
      }
      g.dispose();
   }

   private static Path2D path(boolean closed, double... points) {
      Path2D path = new Path2D.Double();
      path.moveTo(points[0], points[1]);
      for (int i = 2; i < points.length; i += 2) {
         path.lineTo(points[i], points[i + 1]);
      }
      if (closed) {
         path.closePath();
      }
      return path;
   }
}
