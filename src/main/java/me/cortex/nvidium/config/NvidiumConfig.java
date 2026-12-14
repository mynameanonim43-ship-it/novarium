package me.cortex.nvidium.config;

import com.google.gson.FieldNamingPolicy;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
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
   public boolean enable_novarium_shaders = true;
   public boolean novarium_sky_atmosphere = true;
   public SunMoonStyle novarium_sun_moon_style = SunMoonStyle.ROUND;
   public WaterLavaStyle novarium_water_lava_style = WaterLavaStyle.BLOCKY;
   public boolean novarium_clouds = true;
   public CloudStyle novarium_cloud_style = CloudStyle.BLOCKY;
   public boolean novarium_night_nebula = true;
   public boolean novarium_shooting_meteors = true;
   public AuroraMode novarium_aurora_mode = AuroraMode.ALL_BIOMES;
   public boolean novarium_rainbow = true;
   public boolean novarium_waving_blocks = true;
   public boolean novarium_glowing_ores = true;
   public boolean novarium_held_light = true;
   public boolean novarium_bloom = true;
   public boolean novarium_post_process = true;
   public boolean novarium_nether_shaders = true;
   public boolean novarium_nether_storm = true;
   public boolean novarium_end_shaders = true;
   public boolean novarium_end_mist = true;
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
         try {
            String raw = Files.readString(path);
            NvidiumConfig loaded = GSON.fromJson(raw, NvidiumConfig.class);
            if (loaded != null) {
               boolean updated = false;
               if (!raw.contains("\"novarium_shooting_meteors\"")) {
                  loaded.novarium_shooting_meteors = true;
                  updated = true;
               }
               if (loaded.novarium_aurora_mode == null) {
                  loaded.novarium_aurora_mode = AuroraMode.ALL_BIOMES;
               }
               if (loaded.novarium_sun_moon_style == null) {
                  loaded.novarium_sun_moon_style = SunMoonStyle.ROUND;
               }
               if (loaded.novarium_water_lava_style == null) {
                  loaded.novarium_water_lava_style = WaterLavaStyle.BLOCKY;
               }
               if (loaded.novarium_cloud_style == null) {
                  loaded.novarium_cloud_style = CloudStyle.BLOCKY;
               }
               if (updated) {
                  loaded.save();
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
