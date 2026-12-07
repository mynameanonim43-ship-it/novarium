package me.cortex.nvidium.mixin.minecraft;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import me.cortex.nvidium.shaders.AtmosphereManager;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LightningBoltRenderer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LightningBolt;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LightningBoltRenderer.class)
public abstract class MixinLightningBoltRenderer {
   @Inject(
      method = "render(Lnet/minecraft/world/entity/LightningBolt;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
      at = @At("HEAD"),
      cancellable = true
   )
   private void novarium$renderThinLightning(
         LightningBolt bolt,
         float entityYaw,
         float partialTick,
         PoseStack poseStack,
         MultiBufferSource bufferSource,
         int packedLight,
         CallbackInfo ci
   ) {
      if (bolt == null || poseStack == null || bufferSource == null || !AtmosphereManager.isActive()) {
         return;
      }

      VertexConsumer vc = bufferSource.getBuffer(RenderType.lightning());
      Matrix4f poseMat = poseStack.last().pose();
      RandomSource rng = RandomSource.create(bolt.seed);

      float[] segX = new float[13];
      float[] segZ = new float[13];
      float curX = 0.0F;
      float curZ = 0.0F;
      segX[0] = 0.0F;
      segZ[0] = 0.0F;
      for (int i = 1; i <= 12; i++) {
         curX += (rng.nextFloat() - 0.5F) * 2.4F;
         curZ += (rng.nextFloat() - 0.5F) * 2.4F;
         segX[i] = curX;
         segZ[i] = curZ;
      }

      // 3 ultra-thin concentric plasma layers (white-hot core + cyan sheath + violet-blue glow)
      drawBoltChain(poseMat, vc, segX, segZ, 10.5F, 0.042F, 1.00F, 0.98F, 1.00F, 0.96F, true);
      drawBoltChain(poseMat, vc, segX, segZ, 10.5F, 0.110F, 0.50F, 0.80F, 1.00F, 0.42F, true);
      drawBoltChain(poseMat, vc, segX, segZ, 10.5F, 0.200F, 0.34F, 0.48F, 1.00F, 0.14F, false);

      // 2 forked thin secondary electrical branches splitting outward and downward
      for (int b = 0; b < 2; b++) {
         int forkSeg = 4 + b * 4;
         float bx = segX[forkSeg];
         float bz = segZ[forkSeg];
         float by = forkSeg * 10.5F;
         float dirX = (rng.nextFloat() - 0.5F) * 2.6F;
         float dirZ = (rng.nextFloat() - 0.5F) * 2.6F;

         for (int k = 0; k < 4; k++) {
            float nx = bx + dirX * (0.45F + 0.55F * rng.nextFloat());
            float nz = bz + dirZ * (0.45F + 0.55F * rng.nextFloat());
            float ny = by - 5.8F;
            float rCore = 0.025F * (1.0F - k * 0.16F);
            float rSheath = 0.070F * (1.0F - k * 0.16F);
            emitPrismSegment(poseMat, vc, bx, by, bz, nx, ny, nz, rCore, 0.95F, 0.97F, 1.00F, 0.86F);
            emitPrismSegment(poseMat, vc, bx, by, bz, nx, ny, nz, rSheath, 0.48F, 0.78F, 1.00F, 0.26F);
            bx = nx;
            bz = nz;
            by = ny;
         }
      }

      ci.cancel();
   }

   private static void drawBoltChain(
         Matrix4f mat,
         VertexConsumer vc,
         float[] segX,
         float[] segZ,
         float stepY,
         float radius,
         float r,
         float g,
         float b,
         float a,
         boolean taperTop
   ) {
      for (int i = 0; i < 12; i++) {
         float y0 = i * stepY;
         float y1 = y0 + stepY;
         float w = taperTop ? radius * (0.75F + 0.25F * (1.0F - i / 12.0F)) : radius;
         emitPrismSegment(mat, vc, segX[i], y0, segZ[i], segX[i + 1], y1, segZ[i + 1], w, r, g, b, a);
      }
   }

   private static void emitPrismSegment(
         Matrix4f mat,
         VertexConsumer vc,
         float x0, float y0, float z0,
         float x1, float y1, float z1,
         float w,
         float r, float g, float b, float a
   ) {
      vc.vertex(mat, x0 - w, y0, z0).color(r, g, b, a).endVertex();
      vc.vertex(mat, x0 + w, y0, z0).color(r, g, b, a).endVertex();
      vc.vertex(mat, x1 + w, y1, z1).color(r, g, b, a).endVertex();
      vc.vertex(mat, x1 - w, y1, z1).color(r, g, b, a).endVertex();

      vc.vertex(mat, x0, y0, z0 - w).color(r, g, b, a).endVertex();
      vc.vertex(mat, x0, y0, z0 + w).color(r, g, b, a).endVertex();
      vc.vertex(mat, x1, y1, z1 + w).color(r, g, b, a).endVertex();
      vc.vertex(mat, x1, y1, z1 - w).color(r, g, b, a).endVertex();
   }
}
