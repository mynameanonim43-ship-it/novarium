package me.cortex.nvidium.gl;

import java.lang.ref.Cleaner;
import me.cortex.nvidium.Nvidium;

public abstract class TrackedObject {
   private final TrackedObject.Ref ref = register(this);
   private static final Cleaner cleaner = Cleaner.create();

   protected void free0() {
      if (this.isFreed()) {
         throw new IllegalStateException("Object " + String.valueOf((Object)this) + " was double freed.");
      } else {
         this.ref.freedRef[0] = true;
         this.ref.cleanable.clean();
      }
   }

   public abstract void free();

   public void assertNotFreed() {
      if (this.isFreed()) {
         throw new IllegalStateException("Object " + String.valueOf((Object)this) + " should not be free, but is");
      }
   }

   public boolean isFreed() {
      return this.ref.freedRef[0];
   }

   public static TrackedObject.Ref register(Object obj) {
      String s = obj.getClass().getName();
      Throwable throwable;
      if (Nvidium.IS_DEBUG) {
         throwable = new Throwable();
      } else {
         throwable = null;
      }

      boolean[] aboolean = new boolean[1];
      Cleaner.Cleanable cleanable = cleaner.register(obj, () -> {
         if (!aboolean[0]) {
            System.err.println("Object named: " + s + " was not freed, location at:\n");
            if (throwable != null) {
               throwable.printStackTrace();
            } else {
               System.err.println("Unknown location, turn on debug mode");
            }

            System.err.flush();
         }

      });
      return new TrackedObject.Ref(cleanable, aboolean);
   }

   public static record Ref(Cleaner.Cleanable cleanable, boolean[] freedRef) {
   }
}
