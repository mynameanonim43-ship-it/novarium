package me.cortex.nvidium.mixin.sodium;

import me.cortex.nvidium.Nvidium;
import me.cortex.nvidium.shaders.NvidiumMaterialTracker;
import me.jellysquid.mods.sodium.client.render.chunk.compile.ChunkBuildBuffers;
import me.jellysquid.mods.sodium.client.render.chunk.compile.pipeline.FluidRenderer;
import me.jellysquid.mods.sodium.client.world.WorldSlice;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(
   value = FluidRenderer.class,
   remap = false
)
public class MixinFluidRenderer {
   @Inject(
      method = "render",
      at = @At("HEAD")
   )
   private void nvidium$beginFluidMaterial(WorldSlice world, FluidState fluidState, BlockPos pos, BlockPos offset, ChunkBuildBuffers buffers, CallbackInfo ci) {
      if (Nvidium.IS_ENABLED && Nvidium.config.enable_reimagined_shaders) {
         NvidiumMaterialTracker.set(NvidiumMaterialTracker.classifyFluid(fluidState));
      } else {
         NvidiumMaterialTracker.clear();
      }
   }

   @Inject(
      method = "render",
      at = @At("RETURN")
   )
   private void nvidium$endFluidMaterial(WorldSlice world, FluidState fluidState, BlockPos pos, BlockPos offset, ChunkBuildBuffers buffers, CallbackInfo ci) {
      NvidiumMaterialTracker.clear();
   }
}
