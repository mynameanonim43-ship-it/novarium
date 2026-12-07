package me.cortex.nvidium.mixin.sodium;

import me.cortex.nvidium.sodiumCompat.NvidiumOptionFlags;
import me.jellysquid.mods.sodium.client.gui.options.OptionFlag;
import org.apache.commons.lang3.ArrayUtils;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(
   value = {OptionFlag.class},
   remap = false
)
public class MixinOptionFlag {
   @Shadow(remap = false)
   @Final
   @Mutable
   private static OptionFlag[] $VALUES;

   @Invoker("<init>")
   public static OptionFlag optionFlagCreator(String internalName, int internalId) {
      throw new AssertionError();
   }

   static {
      NvidiumOptionFlags.REQUIRES_SHADER_RELOAD = optionFlagCreator("REQUIRES_SHADER_RELOAD", $VALUES.length);
      $VALUES = ArrayUtils.addAll($VALUES, NvidiumOptionFlags.REQUIRES_SHADER_RELOAD);
   }
}
