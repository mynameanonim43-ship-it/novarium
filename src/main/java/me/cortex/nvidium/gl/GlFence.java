package me.cortex.nvidium.gl;

import org.lwjgl.opengl.GL32;

public class GlFence extends TrackedObject {
   private final long fence = GL32.glFenceSync(37143, 0);
   private boolean signaled;

   public boolean signaled() {
      this.assertNotFreed();
      if (!this.signaled) {
         int i = GL32.glClientWaitSync(this.fence, 0, 0L);
         if (i != 37146 && i != 37148) {
            if (i != 37147) {
               throw new IllegalStateException("Poll for fence failed, ret: " + i + " glError: " + GL32.glGetError());
            }
         } else {
            this.signaled = true;
         }
      }

      return this.signaled;
   }

   public void free() {
      super.free0();
      GL32.glDeleteSync(this.fence);
   }
}
