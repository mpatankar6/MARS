package mars.util;

import java.util.ArrayList;
import java.util.List;

/**
 * Replaces the deprecated java.util.Observable with the same contract: observers are held once,
 * are notified only after {@link #setChanged}, and are called most recently added first, outside
 * the lock, from a snapshot.
 */
public class Observable {
   private final List<Observer> observers = new ArrayList<>();
   private boolean changed;

   public synchronized void addObserver(Observer observer) {
      if (observer == null) {
         throw new NullPointerException("observer");
      }
      if (!observers.contains(observer)) {
         observers.add(observer);
      }
   }

   public synchronized void deleteObserver(Observer observer) {
      observers.remove(observer);
   }

   public synchronized void deleteObservers() {
      observers.clear();
   }

   public synchronized int countObservers() {
      return observers.size();
   }

   public synchronized boolean hasChanged() {
      return changed;
   }

   protected synchronized void setChanged() {
      changed = true;
   }

   protected synchronized void clearChanged() {
      changed = false;
   }

   public void notifyObservers() {
      notifyObservers(null);
   }

   public void notifyObservers(Object notice) {
      Observer[] snapshot;
      synchronized (this) {
         if (!changed) {
            return;
         }
         snapshot = observers.toArray(Observer[]::new);
         changed = false;
      }
      for (int i = snapshot.length - 1; i >= 0; i--) {
         snapshot[i].update(this, notice);
      }
   }
}
