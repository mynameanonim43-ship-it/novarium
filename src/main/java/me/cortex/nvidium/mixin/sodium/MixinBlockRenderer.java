package me.cortex.nvidium.mixin.sodium;

import me.cortex.nvidium.Nvidium;
import me.cortex.nvidium.shaders.NvidiumMaterialTracker;
import me.jellysquid.mods.sodium.client.render.chunk.compile.ChunkBuildBuffers;
import me.jellysquid.mods.sodium.client.render.chunk.compile.pipeline.BlockRenderContext;
import me.jellysquid.mods.sodium.client.render.chunk.compile.pipeline.BlockRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(
   value = BlockRenderer.class,
   remap = false
)
public class MixinBlockRenderer {
   @Inject(
      method = "renderModel",
      at = @At("HEAD")
   )
   private void nvidium$beginBlockMaterial(BlockRenderContext ctx, ChunkBuildBuffers buffers, CallbackInfo ci) {
      if (Nvidium.IS_ENABLED && Nvidium.config.enable_reimagined_shaders) {
         NvidiumMaterialTracker.set(NvidiumMaterialTracker.classifyBlock(ctx.state()));
      } else {
         NvidiumMaterialTracker.clear();
      }
   }

   @Inject(
      method = "renderModel",
      at = @At("RETURN")
   )
   private void nvidium$endBlockMaterial(BlockRenderContext ctx, ChunkBuildBuffers buffers, CallbackInfo ci) {
      NvidiumMaterialTracker.clear();
   }
}
