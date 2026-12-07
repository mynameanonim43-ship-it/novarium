package me.cortex.nvidium.mixin.sodium;

import java.util.Collection;
import me.cortex.nvidium.Nvidium;
import me.cortex.nvidium.NvidiumWorldRenderer;
import me.cortex.nvidium.sodiumCompat.INvidiumWorldRendererSetter;
import me.jellysquid.mods.sodium.client.gl.device.CommandList;
import me.jellysquid.mods.sodium.client.render.chunk.compile.ChunkBuildOutput;
import me.jellysquid.mods.sodium.client.render.chunk.region.RenderRegion;
import me.jellysquid.mods.sodium.client.render.chunk.region.RenderRegionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(
   value = {RenderRegionManager.class},
   remap = false
)
public abstract class MixinRenderRegionManager implements INvidiumWorldRendererSetter {
   @Unique
   private NvidiumWorldRenderer renderer;

   @Shadow
   protected abstract void uploadMeshes(CommandList var1, RenderRegion var2, Collection<ChunkBuildOutput> var3);

   @Redirect(
      method = {"uploadMeshes(Lme/jellysquid/mods/sodium/client/gl/device/CommandList;Ljava/util/Collection;)V"},
      at = @At(
   value = "INVOKE",
   target = "Lme/jellysquid/mods/sodium/client/render/chunk/region/RenderRegionManager;uploadMeshes(Lme/jellysquid/mods/sodium/client/gl/device/CommandList;Lme/jellysquid/mods/sodium/client/render/chunk/region/RenderRegion;Ljava/util/Collection;)V"
)
   )
   private void redirectUpload(RenderRegionManager instance, CommandList cmdList, RenderRegion pass, Collection<ChunkBuildOutput> uploadQueue) {
      if (Nvidium.IS_ENABLED) {
         uploadQueue.forEach(this.renderer::uploadBuildResult);
      } else {
         this.uploadMeshes(cmdList, pass, uploadQueue);
      }

   }

   public void setWorldRenderer(NvidiumWorldRenderer renderer) {
      this.renderer = renderer;
   }
}
