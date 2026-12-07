package me.cortex.nvidium.mixin.minecraft;

import com.mojang.blaze3d.vertex.PoseStack;
import me.cortex.nvidium.Nvidium;
import me.cortex.nvidium.shaders.AtmosphereManager;
import me.cortex.nvidium.shaders.ReimaginedPostRenderer;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public class MixinGameRenderer {
   @Inject(method = "getDepthFar", at = @At("HEAD"), cancellable = true)
   public void modifyDepthFar(CallbackInfoReturnable<Float> cir) {
      if (Nvidium.IS_ENABLED) {
         cir.setReturnValue(8192.0F);
         cir.cancel();
      }
   }

   @Inject(
      method = "render",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/GameRenderer;renderLevel(FJLcom/mojang/blaze3d/vertex/PoseStack;)V",
         shift = At.Shift.AFTER
      )
   )
   private void nvidium$applyReimaginedPost(float partialTicks, long nanoTime, boolean renderLevel, CallbackInfo ci) {
      if (AtmosphereManager.isActive() && Nvidium.config.reimagined_post_process) {
         ReimaginedPostRenderer.getInstance().render();
      }
   }
}
