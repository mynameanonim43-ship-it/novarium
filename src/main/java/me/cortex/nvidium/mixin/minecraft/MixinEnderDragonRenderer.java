package me.cortex.nvidium.mixin.minecraft;

import me.cortex.nvidium.shaders.AtmosphereManager;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.entity.EnderDragonRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(EnderDragonRenderer.class)
public class MixinEnderDragonRenderer {
   @ModifyVariable(
      method = "render(Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
      at = @At("HEAD"),
      argsOnly = true,
      ordinal = 0
   )
   private int nvidium$boostDragonLight(int packedLight) {
      if (!AtmosphereManager.isActiveEnd()) {
         return packedLight;
      }
      int block = Math.max(LightTexture.block(packedLight), 15);
      int sky = Math.max(LightTexture.sky(packedLight), 15);
      return LightTexture.pack(block, sky);
   }
}
