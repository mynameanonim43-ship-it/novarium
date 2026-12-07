package me.cortex.nvidium.sodiumCompat;

import net.minecraftforge.fml.loading.FMLLoader;
import org.embeddedt.embeddium.render.ShaderModBridge;

public class IrisCheck {
   public static final boolean IRIS_LOADED = (FMLLoader.getLoadingModList() != null
         && (FMLLoader.getLoadingModList().getModFileById("oculus") != null
               || FMLLoader.getLoadingModList().getModFileById("iris") != null))
         || ShaderModBridge.isShaderModPresent();

   private static boolean checkIrisShaders() {
      return ShaderModBridge.areShadersEnabled();
   }

   public static boolean checkIrisShouldDisable() {
      return !IRIS_LOADED || !checkIrisShaders();
   }
}
