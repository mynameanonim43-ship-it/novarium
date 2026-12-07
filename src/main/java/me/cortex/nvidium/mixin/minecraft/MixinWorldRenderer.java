package me.cortex.nvidium.mixin.minecraft;

import com.mojang.blaze3d.vertex.PoseStack;
import me.cortex.nvidium.Nvidium;
import me.cortex.nvidium.shaders.AtmosphereManager;
import me.cortex.nvidium.shaders.ReimaginedCloudRenderer;
import me.cortex.nvidium.shaders.ReimaginedSkyRenderer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public class MixinWorldRenderer {
   private static final ResourceLocation NOVARIUM_RAIN_TEXTURE = new ResourceLocation("novarium", "textures/environment/rain.png");
   @Redirect(
      method = "renderLevel",
      at = @At(
         value = "INVOKE",
         target = "Ljava/lang/Math;max(FF)F"
      ),
      require = 0
   )
   private float redirectMax(float a, float b) {
      return Nvidium.IS_ENABLED ? a : Math.max(a, b);
   }

   @Redirect(
      method = "renderLevel",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/GameRenderer;getRenderDistance()F"
      )
   )
   private float changeRD(GameRenderer instance) {
      float viewDistance = instance.getRenderDistance();
      if (Nvidium.IS_ENABLED) {
         int dist = Nvidium.config.region_keep_distance * 16;
         return dist == 512 ? viewDistance : (float) (dist == 4096 ? 9999999 : dist);
      } else {
         return viewDistance;
      }
   }

   @Inject(
      method = "renderSky",
      at = @At("HEAD"),
      cancellable = true
   )
   private void nvidium$renderReimaginedSky(
         PoseStack poseStack,
         Matrix4f projectionMatrix,
         float partialTick,
         Camera camera,
         boolean isFoggy,
         Runnable skyFogSetup,
         CallbackInfo ci
   ) {
      boolean isEndOrNether = AtmosphereManager.isActiveEnd() || AtmosphereManager.isActiveNether();
      if (!isEndOrNether && (isFoggy || !AtmosphereManager.isActiveOverworld() || !Nvidium.config.reimagined_sky_atmosphere)) {
         return;
      }
      FogType fogType = camera.getFluidInCamera();
      if (fogType == FogType.LAVA || fogType == FogType.POWDER_SNOW) {
         return;
      }

      skyFogSetup.run();
      Vec3 camPos = camera.getPosition();
      AtmosphereManager.getInstance().updateFrame(projectionMatrix, poseStack.last().pose(), camPos.x, camPos.y, camPos.z, partialTick, -1L);
      ReimaginedSkyRenderer.getInstance().render();
      ci.cancel();
   }

   @Inject(
      method = "renderClouds",
      at = @At("HEAD"),
      cancellable = true
   )
   private void nvidium$renderReimaginedClouds(
         PoseStack poseStack,
         Matrix4f projectionMatrix,
         float partialTick,
         double camX,
         double camY,
         double camZ,
         CallbackInfo ci
   ) {
      if (!AtmosphereManager.isActiveOverworld() || !Nvidium.config.reimagined_clouds) {
         return;
      }

      AtmosphereManager.getInstance().updateFrame(projectionMatrix, poseStack.last().pose(), camX, camY, camZ, partialTick, -1L);
      ReimaginedCloudRenderer.getInstance().render();
      ci.cancel();
   }

   @Redirect(
      method = "renderSnowAndRain",
      at = @At(
         value = "INVOKE",
         target = "Lcom/mojang/blaze3d/systems/RenderSystem;setShaderTexture(ILnet/minecraft/resources/ResourceLocation;)V"
      )
   )
   private void novarium$useRealisticRainTexture(int slot, ResourceLocation texture) {
      if (AtmosphereManager.isActiveOverworld() && texture != null && "textures/environment/rain.png".equals(texture.getPath())) {
         com.mojang.blaze3d.systems.RenderSystem.setShaderTexture(slot, NOVARIUM_RAIN_TEXTURE);
      } else {
         com.mojang.blaze3d.systems.RenderSystem.setShaderTexture(slot, texture);
      }
   }

   @ModifyConstant(
      method = "renderSnowAndRain",
      constant = @Constant(floatValue = 3.0F)
   )
   private float novarium$slowDownRainFall(float vanillaBaseSpeed) {
      if (!AtmosphereManager.isActiveOverworld()) {
         return vanillaBaseSpeed;
      }
      ClientLevel level = Minecraft.getInstance().level;
      boolean isThunder = level != null && level.getThunderLevel(1.0F) >= 0.25F;
      return isThunder ? 1.75F : 0.95F;
   }
}
