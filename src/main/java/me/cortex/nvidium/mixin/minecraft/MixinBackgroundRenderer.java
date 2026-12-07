package me.cortex.nvidium.mixin.minecraft;

import me.cortex.nvidium.Nvidium;
import net.minecraft.client.renderer.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(FogRenderer.class)
public class MixinBackgroundRenderer {
   @ModifyConstant(
      method = "setupFog",
      constant = @Constant(floatValue = 192.0F)
   )
   private static float changeFog(float fog) {
      return Nvidium.IS_ENABLED ? 9999999.0F : fog;
   }
}
