package me.cortex.nvidium.config;

import com.google.gson.FieldNamingPolicy;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.FileReader;
import java.io.IOException;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import me.cortex.nvidium.Nvidium;
import net.minecraftforge.fml.loading.FMLPaths;

public class NvidiumConfig {
   public boolean enable_temporal_coherence = true;
   public int max_geometry_memory = 2048;
   public boolean automatic_memory = true;
   public boolean async_bfs = true;
   public int region_keep_distance = 32;
   public boolean render_fog = true;
   public TranslucencySortingLevel translucency_sorting_level = TranslucencySortingLevel.QUADS;
   public StatisticsLoggingLevel statistics_level = StatisticsLoggingLevel.NONE;
   public boolean enable_reimagined_shaders = true;
   public boolean reimagined_sky_atmosphere = true;
   public SunMoonStyle reimagined_sun_moon_style = SunMoonStyle.ROUND;
   public WaterLavaStyle reimagined_water_lava_style = WaterLavaStyle.BLOCKY;
   public boolean reimagined_clouds = true;
   public CloudStyle reimagined_cloud_style = CloudStyle.BLOCKY;
   public boolean reimagined_night_nebula = true;
   public AuroraMode reimagined_aurora_mode = AuroraMode.ALL_BIOMES;
   public boolean reimagined_rainbow = true;
   public boolean reimagined_waving_blocks = true;
   public boolean reimagined_glowing_ores = true;
   public boolean reimagined_held_light = true;
   public boolean reimagined_bloom = true;
   public boolean reimagined_post_process = true;
   public boolean reimagined_nether_shaders = true;
   public boolean reimagined_nether_storm = true;
   public boolean reimagined_end_shaders = true;
   public boolean reimagined_end_mist = true;
   private static final Gson GSON = (new GsonBuilder())
         .setFieldNamingPolicy(FieldNamingPolicy.LOWER_CASE_WITH_UNDERSCORES)
         .setPrettyPrinting()
         .excludeFieldsWithModifiers(Modifier.PRIVATE)
         .create();

   private NvidiumConfig() {
   }

   public static NvidiumConfig loadOrCreate() {
      Path path = getConfigPath();
      if (Files.exists(path)) {
         try (FileReader filereader = new FileReader(path.toFile())) {
            NvidiumConfig loaded = GSON.fromJson(filereader, NvidiumConfig.class);
            if (loaded != null) {
               if (loaded.reimagined_aurora_mode == null) {
                  loaded.reimagined_aurora_mode = AuroraMode.ALL_BIOMES;
               }
               if (loaded.reimagined_sun_moon_style == null) {
                  loaded.reimagined_sun_moon_style = SunMoonStyle.ROUND;
               }
               if (loaded.reimagined_water_lava_style == null) {
                  loaded.reimagined_water_lava_style = WaterLavaStyle.BLOCKY;
               }
               if (loaded.reimagined_cloud_style == null) {
                  loaded.reimagined_cloud_style = CloudStyle.BLOCKY;
               }
               return loaded;
            }
         } catch (IOException ioexception) {
            Nvidium.LOGGER.error("Could not parse config", ioexception);
         }
      }

      return new NvidiumConfig();
   }

   public void save() {
      try {
         Files.writeString(getConfigPath(), GSON.toJson(this));
      } catch (IOException ioexception) {
         Nvidium.LOGGER.error("Failed to write config file", ioexception);
      }
   }

   private static Path getConfigPath() {
      return FMLPaths.CONFIGDIR.get().resolve("novarium-config.json");
   }
}
