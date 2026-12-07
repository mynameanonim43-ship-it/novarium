package me.cortex.nvidium.mixin.sodium;

import me.cortex.nvidium.sodiumCompat.IRenderSectionExtension;
import me.jellysquid.mods.sodium.client.render.chunk.RenderSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(
   value = {RenderSection.class},
   remap = false
)
public class MixinRenderSection implements IRenderSectionExtension {
   @Unique
   private volatile boolean isEnqueued;
   @Unique
   private volatile boolean isSeen;

   public boolean isSubmittedRebuild() {
      return this.isEnqueued;
   }

   public void isSubmittedRebuild(boolean state) {
      this.isEnqueued = state;
   }

   public boolean isSeen() {
      return this.isSeen;
   }

   public void isSeen(boolean state) {
      this.isSeen = state;
   }
}
