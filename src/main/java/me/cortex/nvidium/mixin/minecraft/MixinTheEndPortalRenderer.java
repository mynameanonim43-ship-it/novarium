package me.cortex.nvidium.mixin.minecraft;

import com.mojang.blaze3d.vertex.PoseStack;
import me.cortex.nvidium.shaders.AtmosphereManager;
import me.cortex.nvidium.shaders.ReimaginedEndPortalRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.TheEndPortalRenderer;
import net.minecraft.world.level.block.entity.TheEndPortalBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TheEndPortalRenderer.class)
public abstract class MixinTheEndPortalRenderer<T extends TheEndPortalBlockEntity> {
   @Shadow
   protected abstract float getOffsetUp();

   @Shadow
   protected abstract float getOffsetDown();

   @Inject(
      method = "render(Lnet/minecraft/world/level/block/entity/TheEndPortalBlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V",
      at = @At("HEAD"),
      cancellable = true
   )
   private void nvidium$renderReimaginedEndPortal(
         T blockEntity,
         float partialTick,
         PoseStack poseStack,
         MultiBufferSource bufferSource,
         int packedLight,
         int packedOverlay,
         CallbackInfo ci
   ) {
      if (!AtmosphereManager.isActive() || blockEntity.getLevel() == null) {
         return;
      }
      ReimaginedEndPortalRenderer.getInstance().render(
            blockEntity,
            poseStack,
            this.getOffsetDown(),
            this.getOffsetUp()
      );
      ci.cancel();
   }
}
