package me.cortex.nvidium.mixin.minecraft;

import me.cortex.nvidium.shaders.AtmosphereManager;
import net.minecraft.client.particle.Particle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Particle.class)
public abstract class MixinParticle {
   @Shadow
   protected double x;

   @Shadow
   protected double y;

   @Shadow
   protected double z;

   @Inject(
      method = "getLightColor",
      at = @At("RETURN"),
      cancellable = true
   )
   private void novarium$applyHeldDynamicLight(float partialTick, CallbackInfoReturnable<Integer> cir) {
      if (!AtmosphereManager.isActive()) {
         return;
      }
      int original = cir.getReturnValue();
      int boosted = AtmosphereManager.getInstance().applyHeldLightToPacked(this.x, this.y, this.z, original);
      if (boosted != original) {
         cir.setReturnValue(boosted);
      }
   }
}
