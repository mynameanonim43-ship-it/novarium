package me.cortex.nvidium.mixin.minecraft;

import me.cortex.nvidium.shaders.AtmosphereManager;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderDispatcher.class)
public class MixinEntityRenderDispatcher {
   @Inject(
      method = "getPackedLightCoords",
      at = @At("RETURN"),
      cancellable = true
   )
   private void nvidium$boostEntityDragonLight(Entity entity, float partialTicks, CallbackInfoReturnable<Integer> cir) {
      if (AtmosphereManager.isActiveEnd() && entity instanceof EnderDragon) {
         cir.setReturnValue(LightTexture.FULL_BRIGHT);
      }
   }
}
