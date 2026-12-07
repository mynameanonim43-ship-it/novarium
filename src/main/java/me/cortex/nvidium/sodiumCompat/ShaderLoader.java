package me.cortex.nvidium.sodiumCompat;

import java.util.function.Consumer;
import me.cortex.nvidium.Nvidium;
import me.cortex.nvidium.config.StatisticsLoggingLevel;
import me.cortex.nvidium.config.TranslucencySortingLevel;
import me.jellysquid.mods.sodium.client.gl.shader.ShaderConstants;
import me.jellysquid.mods.sodium.client.gl.shader.ShaderParser;
import net.minecraft.resources.ResourceLocation;

public class ShaderLoader {
   public static String parse(ResourceLocation path) {
      return parse(path, shaderConstants -> {});
   }

   public static String parse(ResourceLocation path, Consumer<ShaderConstants.Builder> constantBuilder) {
      ShaderConstants.Builder builder = ShaderConstants.builder();
      if (Nvidium.IS_DEBUG) {
         builder.add("DEBUG");
      }

      for (int i = 1; i <= Nvidium.config.statistics_level.ordinal(); ++i) {
         builder.add("STATISTICS_" + StatisticsLoggingLevel.values()[i].name());
      }

      for (int j = 1; j <= Nvidium.config.translucency_sorting_level.ordinal(); ++j) {
         builder.add("TRANSLUCENCY_SORTING_" + TranslucencySortingLevel.values()[j].name());
      }

      if (Nvidium.config.render_fog) {
         builder.add("RENDER_FOG");
      }

      if (Nvidium.config.enable_reimagined_shaders) {
         builder.add("REIMAGINED_SHADERS");
         if (Nvidium.config.reimagined_waving_blocks) {
            builder.add("REIMAGINED_WAVING");
         }
         if (Nvidium.config.reimagined_glowing_ores) {
            builder.add("REIMAGINED_GLOWING_ORES");
         }
      }

      builder.add("TEXTURE_MAX_SCALE", String.valueOf(NvidiumCompactChunkVertex.TEXTURE_MAX_VALUE));
      constantBuilder.accept(builder);
      return ShaderParser.parseShader("#import <" + path.getNamespace() + ":" + path.getPath() + ">", builder.build());
   }
}
