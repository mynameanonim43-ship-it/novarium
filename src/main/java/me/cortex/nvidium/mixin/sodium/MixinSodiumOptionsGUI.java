package me.cortex.nvidium.mixin.sodium;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import me.cortex.nvidium.NvidiumWorldRenderer;
import me.cortex.nvidium.config.ConfigGuiBuilder;
import me.cortex.nvidium.sodiumCompat.INvidiumWorldRendererGetter;
import me.cortex.nvidium.sodiumCompat.NvidiumOptionFlags;
import me.jellysquid.mods.sodium.client.gui.SodiumOptionsGUI;
import me.jellysquid.mods.sodium.client.gui.options.OptionFlag;
import me.jellysquid.mods.sodium.client.gui.options.OptionPage;
import me.jellysquid.mods.sodium.client.gui.options.storage.OptionStorage;
import me.jellysquid.mods.sodium.client.render.SodiumWorldRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

@Mixin(
   value = SodiumOptionsGUI.class,
   remap = false
)
public class MixinSodiumOptionsGUI {
   @Shadow
   @Final
   private List<OptionPage> pages;

   @Inject(
      method = "<init>",
      at = @At("TAIL")
   )
   private void addNvidiumOptions(Screen prevScreen, CallbackInfo ci) {
      ConfigGuiBuilder.addNvidiumGui(this.pages);
   }

   @Inject(
      method = "applyChanges",
      at = @At("RETURN"),
      locals = LocalCapture.CAPTURE_FAILSOFT
   )
   private void applyShaderReload(CallbackInfo ci, HashSet<OptionStorage<?>> dirtyStorages, EnumSet<OptionFlag> flags, Minecraft client) {
      if (client != null && client.level != null) {
         SodiumWorldRenderer swr = SodiumWorldRenderer.instanceNullable();
         if (swr != null) {
            NvidiumWorldRenderer pipeline = ((INvidiumWorldRendererGetter) ((SodiumWorldRendererAccessor) swr).getRenderSectionManager()).getRenderer();
            if (pipeline != null && flags.contains(NvidiumOptionFlags.REQUIRES_SHADER_RELOAD)) {
               pipeline.reloadShaders();
            }
         }
      }
   }
}
