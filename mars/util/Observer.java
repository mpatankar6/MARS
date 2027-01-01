package mars.util;

/** Receives notifications from an {@link Observable}. Replaces the deprecated java.util.Observer. */
@FunctionalInterface
public interface Observer {
   void update(Observable source, Object notice);
}
