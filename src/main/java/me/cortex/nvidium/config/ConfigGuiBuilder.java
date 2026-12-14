package me.cortex.nvidium.config;

import com.google.common.collect.ImmutableList;
import java.util.ArrayList;
import java.util.List;
import me.cortex.nvidium.Nvidium;
import me.cortex.nvidium.sodiumCompat.NvidiumOptionFlags;
import me.jellysquid.mods.sodium.client.gui.options.OptionFlag;
import me.jellysquid.mods.sodium.client.gui.options.OptionGroup;
import me.jellysquid.mods.sodium.client.gui.options.OptionImpact;
import me.jellysquid.mods.sodium.client.gui.options.OptionImpl;
import me.jellysquid.mods.sodium.client.gui.options.OptionPage;
import me.jellysquid.mods.sodium.client.gui.options.control.ControlValueFormatter;
import me.jellysquid.mods.sodium.client.gui.options.control.CyclingControl;
import me.jellysquid.mods.sodium.client.gui.options.control.SliderControl;
import me.jellysquid.mods.sodium.client.gui.options.control.TickBoxControl;
import net.minecraft.network.chat.Component;
import org.embeddedt.embeddium.client.gui.options.OptionIdentifier;

public class ConfigGuiBuilder {
   private static final NvidiumConfigStore store = new NvidiumConfigStore();

   public static void addNvidiumGui(List<OptionPage> pages) {
      List<OptionGroup> list = new ArrayList<>();
      list.add(OptionGroup.createBuilder()
            .add(OptionImpl.createBuilder(Boolean.TYPE, store)
                  .setName(Component.literal("Disable Novarium"))
                  .setTooltip(Component.literal("Temporarily disables Novarium Mesh Shaders (does not save; re-enables on relaunch)"))
                  .setControl(TickBoxControl::new)
                  .setImpact(OptionImpact.HIGH)
                  .setBinding((opts, value) -> Nvidium.FORCE_DISABLE = value, opts -> Nvidium.FORCE_DISABLE)
                  .setFlags(OptionFlag.REQUIRES_RENDERER_RELOAD)
                  .build())
            .add(OptionImpl.createBuilder(Boolean.TYPE, store)
                  .setName(Component.translatable("novarium.options.enable_novarium_shaders.name"))
                  .setTooltip(Component.translatable("novarium.options.enable_novarium_shaders.tooltip"))
                  .setControl(TickBoxControl::new)
                  .setImpact(OptionImpact.MEDIUM)
                  .setEnabled(Nvidium.IS_ENABLED)
                  .setBinding((opts, value) -> opts.enable_novarium_shaders = value, opts -> opts.enable_novarium_shaders)
                  .setFlags(OptionFlag.REQUIRES_RENDERER_RELOAD, NvidiumOptionFlags.REQUIRES_SHADER_RELOAD)
                  .build())
            .build());
      if (Nvidium.IS_COMPATIBLE && !Nvidium.IS_ENABLED && !Nvidium.FORCE_DISABLE) {
         list.add(OptionGroup.createBuilder()
               .add(OptionImpl.createBuilder(Boolean.TYPE, store)
                     .setName(Component.literal("Novarium disabled due to external shaders being loaded"))
                     .setTooltip(Component.literal("Novarium disabled due to external shaders being loaded"))
                     .setControl(TickBoxControl::new)
                     .setImpact(OptionImpact.VARIES)
                     .setBinding((opts, value) -> {}, opts -> false)
                     .setFlags()
                     .build())
               .build());
      }

      list.add(OptionGroup.createBuilder()
            .add(OptionImpl.createBuilder(Integer.TYPE, store)
                  .setName(Component.translatable("novarium.options.region_keep_distance.name"))
                  .setTooltip(Component.translatable("novarium.options.region_keep_distance.tooltip"))
                  .setControl(option -> new SliderControl(
                        option,
                        32,
                        256,
                        1,
                        x -> Component.literal(x == 32 ? "Vanilla" : (x == 256 ? "Keep All" : x + " chunks"))
                  ))
                  .setImpact(OptionImpact.VARIES)
                  .setEnabled(Nvidium.IS_ENABLED)
                  .setBinding((opts, value) -> opts.region_keep_distance = value, opts -> opts.region_keep_distance)
                  .setFlags()
                  .build())
            .add(OptionImpl.createBuilder(Boolean.TYPE, store)
                  .setName(Component.translatable("novarium.options.enable_temporal_coherence.name"))
                  .setTooltip(Component.translatable("novarium.options.enable_temporal_coherence.tooltip"))
                  .setControl(TickBoxControl::new)
                  .setImpact(OptionImpact.MEDIUM)
                  .setEnabled(Nvidium.IS_ENABLED)
                  .setBinding((opts, value) -> opts.enable_temporal_coherence = value, opts -> opts.enable_temporal_coherence)
                  .setFlags()
                  .build())
            .add(OptionImpl.createBuilder(Boolean.TYPE, store)
                  .setName(Component.translatable("novarium.options.async_bfs.name"))
                  .setTooltip(Component.translatable("novarium.options.async_bfs.tooltip"))
                  .setControl(TickBoxControl::new)
                  .setImpact(OptionImpact.HIGH)
                  .setEnabled(Nvidium.IS_ENABLED)
                  .setBinding((opts, value) -> opts.async_bfs = value, opts -> opts.async_bfs)
                  .setFlags(OptionFlag.REQUIRES_RENDERER_RELOAD)
                  .build())
            .add(OptionImpl.createBuilder(Boolean.TYPE, store)
                  .setName(Component.translatable("novarium.options.automatic_memory_limit.name"))
                  .setTooltip(Component.translatable("novarium.options.automatic_memory_limit.tooltip"))
                  .setControl(TickBoxControl::new)
                  .setImpact(OptionImpact.VARIES)
                  .setEnabled(Nvidium.IS_ENABLED)
                  .setBinding((opts, value) -> opts.automatic_memory = value, opts -> opts.automatic_memory)
                  .setFlags()
                  .build())
            .add(OptionImpl.createBuilder(Integer.TYPE, store)
                  .setName(Component.translatable("novarium.options.max_gpu_memory.name"))
                  .setTooltip(Component.translatable("novarium.options.max_gpu_memory.tooltip"))
                  .setControl(option -> new SliderControl(
                        option,
                        2048,
                        32768,
                        512,
                        ControlValueFormatter.translateVariable("novarium.options.mb")
                  ))
                  .setImpact(OptionImpact.VARIES)
                  .setEnabled(Nvidium.IS_ENABLED && !Nvidium.config.automatic_memory)
                  .setBinding((opts, value) -> opts.max_geometry_memory = value, opts -> opts.max_geometry_memory)
                  .setFlags(Nvidium.SUPPORTS_PERSISTENT_SPARSE_ADDRESSABLE_BUFFER ? new OptionFlag[0] : new OptionFlag[]{OptionFlag.REQUIRES_RENDERER_RELOAD})
                  .build())
            .add(OptionImpl.createBuilder(Boolean.TYPE, store)
                  .setName(Component.translatable("novarium.options.render_fog.name"))
                  .setTooltip(Component.translatable("novarium.options.render_fog.tooltip"))
                  .setControl(TickBoxControl::new)
                  .setBinding((opts, value) -> opts.render_fog = value, opts -> opts.render_fog)
                  .setEnabled(Nvidium.IS_ENABLED)
                  .setImpact(OptionImpact.MEDIUM)
                  .setFlags(OptionFlag.REQUIRES_RENDERER_RELOAD)
                  .build())
            .add(OptionImpl.createBuilder(TranslucencySortingLevel.class, store)
                  .setName(Component.translatable("novarium.options.translucency_sorting.name"))
                  .setTooltip(Component.translatable("novarium.options.translucency_sorting.tooltip"))
                  .setControl(opts -> new CyclingControl<>(
                        opts,
                        TranslucencySortingLevel.class,
                        new Component[]{
                              Component.translatable("novarium.options.translucency_sorting.none"),
                              Component.translatable("novarium.options.translucency_sorting.sections"),
                              Component.translatable("novarium.options.translucency_sorting.quads")
                        }
                  ))
                  .setBinding((opts, value) -> opts.translucency_sorting_level = value, opts -> opts.translucency_sorting_level)
                  .setEnabled(Nvidium.IS_ENABLED)
                  .setImpact(OptionImpact.MEDIUM)
                  .setFlags(OptionFlag.REQUIRES_RENDERER_RELOAD)
                  .build())
            .add(OptionImpl.createBuilder(StatisticsLoggingLevel.class, store)
                  .setName(Component.translatable("novarium.options.statistics_level.name"))
                  .setTooltip(Component.translatable("novarium.options.statistics_level.tooltip"))
                  .setControl(opts -> new CyclingControl<>(
                        opts,
                        StatisticsLoggingLevel.class,
                        new Component[]{
                              Component.translatable("novarium.options.statistics_level.none"),
                              Component.translatable("novarium.options.statistics_level.frustum"),
                              Component.translatable("novarium.options.statistics_level.regions"),
                              Component.translatable("novarium.options.statistics_level.sections"),
                              Component.translatable("novarium.options.statistics_level.quads")
                        }
                  ))
                  .setBinding((opts, value) -> opts.statistics_level = value, opts -> opts.statistics_level)
                  .setEnabled(Nvidium.IS_ENABLED)
                  .setImpact(OptionImpact.LOW)
                  .setFlags(NvidiumOptionFlags.REQUIRES_SHADER_RELOAD)
                  .build())
            .build());
      list.add(OptionGroup.createBuilder()
            .add(OptionImpl.createBuilder(Boolean.TYPE, store)
                  .setName(Component.translatable("novarium.options.novarium_sky_atmosphere.name"))
                  .setTooltip(Component.translatable("novarium.options.novarium_sky_atmosphere.tooltip"))
                  .setControl(TickBoxControl::new)
                  .setImpact(OptionImpact.LOW)
                  .setEnabled(Nvidium.IS_ENABLED)
                  .setBinding((opts, value) -> opts.novarium_sky_atmosphere = value, opts -> opts.novarium_sky_atmosphere)
                  .setFlags()
                  .build())
            .add(OptionImpl.createBuilder(SunMoonStyle.class, store)
                  .setName(Component.translatable("novarium.options.novarium_sun_moon_style.name"))
                  .setTooltip(Component.translatable("novarium.options.novarium_sun_moon_style.tooltip"))
                  .setControl(opts -> new CyclingControl<>(
                        opts,
                        SunMoonStyle.class,
                        new Component[]{
                              Component.translatable("novarium.options.novarium_sun_moon_style.round"),
                              Component.translatable("novarium.options.novarium_sun_moon_style.square")
                        }
                  ))
                  .setImpact(OptionImpact.LOW)
                  .setEnabled(Nvidium.IS_ENABLED)
                  .setBinding((opts, value) -> opts.novarium_sun_moon_style = value, opts -> opts.novarium_sun_moon_style)
                  .setFlags()
                  .build())
            .add(OptionImpl.createBuilder(WaterLavaStyle.class, store)
                  .setName(Component.translatable("novarium.options.water_lava_style.name"))
                  .setTooltip(Component.translatable("novarium.options.water_lava_style.tooltip"))
                  .setControl(opts -> new CyclingControl<>(
                        opts,
                        WaterLavaStyle.class,
                        new Component[]{
                              Component.translatable("novarium.options.water_lava_style.realistic"),
                              Component.translatable("novarium.options.water_lava_style.blocky")
                        }
                  ))
                  .setImpact(OptionImpact.LOW)
                  .setEnabled(Nvidium.IS_ENABLED)
                  .setBinding((opts, value) -> opts.novarium_water_lava_style = value, opts -> opts.novarium_water_lava_style)
                  .setFlags()
                  .build())
            .add(OptionImpl.createBuilder(Boolean.TYPE, store)
                  .setName(Component.translatable("novarium.options.novarium_clouds.name"))
                  .setTooltip(Component.translatable("novarium.options.novarium_clouds.tooltip"))
                  .setControl(TickBoxControl::new)
                  .setImpact(OptionImpact.MEDIUM)
                  .setEnabled(Nvidium.IS_ENABLED)
                  .setBinding((opts, value) -> opts.novarium_clouds = value, opts -> opts.novarium_clouds)
                  .setFlags()
                  .build())
            .add(OptionImpl.createBuilder(CloudStyle.class, store)
                  .setName(Component.translatable("novarium.options.cloud_style.name"))
                  .setTooltip(Component.translatable("novarium.options.cloud_style.tooltip"))
                  .setControl(opts -> new CyclingControl<>(
                        opts,
                        CloudStyle.class,
                        new Component[]{
                              Component.translatable("novarium.options.cloud_style.realistic"),
                              Component.translatable("novarium.options.cloud_style.blocky")
                        }
                  ))
                  .setImpact(OptionImpact.LOW)
                  .setEnabled(Nvidium.IS_ENABLED)
                  .setBinding((opts, value) -> opts.novarium_cloud_style = value, opts -> opts.novarium_cloud_style)
                  .setFlags()
                  .build())
            .add(OptionImpl.createBuilder(Boolean.TYPE, store)
                  .setName(Component.translatable("novarium.options.novarium_night_nebula.name"))
                  .setTooltip(Component.translatable("novarium.options.novarium_night_nebula.tooltip"))
                  .setControl(TickBoxControl::new)
                  .setImpact(OptionImpact.LOW)
                  .setEnabled(Nvidium.IS_ENABLED)
                  .setBinding((opts, value) -> opts.novarium_night_nebula = value, opts -> opts.novarium_night_nebula)
                  .setFlags()
                  .build())
            .add(OptionImpl.createBuilder(Boolean.TYPE, store)
                  .setName(Component.translatable("novarium.options.novarium_shooting_meteors.name"))
                  .setTooltip(Component.translatable("novarium.options.novarium_shooting_meteors.tooltip"))
                  .setControl(TickBoxControl::new)
                  .setImpact(OptionImpact.LOW)
                  .setEnabled(Nvidium.IS_ENABLED)
                  .setBinding((opts, value) -> opts.novarium_shooting_meteors = value, opts -> opts.novarium_shooting_meteors)
                  .setFlags()
                  .build())
            .add(OptionImpl.createBuilder(AuroraMode.class, store)
                  .setName(Component.translatable("novarium.options.novarium_aurora_mode.name"))
                  .setTooltip(Component.translatable("novarium.options.novarium_aurora_mode.tooltip"))
                  .setControl(opts -> new CyclingControl<>(
                        opts,
                        AuroraMode.class,
                        new Component[]{
                              Component.translatable("novarium.options.novarium_aurora_mode.off"),
                              Component.translatable("novarium.options.novarium_aurora_mode.snowy_only"),
                              Component.translatable("novarium.options.novarium_aurora_mode.all_biomes")
                        }
                  ))
                  .setImpact(OptionImpact.LOW)
                  .setEnabled(Nvidium.IS_ENABLED)
                  .setBinding((opts, value) -> opts.novarium_aurora_mode = value, opts -> opts.novarium_aurora_mode)
                  .setFlags()
                  .build())
            .add(OptionImpl.createBuilder(Boolean.TYPE, store)
                  .setName(Component.translatable("novarium.options.novarium_rainbow.name"))
                  .setTooltip(Component.translatable("novarium.options.novarium_rainbow.tooltip"))
                  .setControl(TickBoxControl::new)
                  .setImpact(OptionImpact.LOW)
                  .setEnabled(Nvidium.IS_ENABLED)
                  .setBinding((opts, value) -> opts.novarium_rainbow = value, opts -> opts.novarium_rainbow)
                  .setFlags()
                  .build())
            .add(OptionImpl.createBuilder(Boolean.TYPE, store)
                  .setName(Component.translatable("novarium.options.novarium_nether_shaders.name"))
                  .setTooltip(Component.translatable("novarium.options.novarium_nether_shaders.tooltip"))
                  .setControl(TickBoxControl::new)
                  .setImpact(OptionImpact.LOW)
                  .setEnabled(Nvidium.IS_ENABLED)
                  .setBinding((opts, value) -> opts.novarium_nether_shaders = value, opts -> opts.novarium_nether_shaders)
                  .setFlags()
                  .build())
            .add(OptionImpl.createBuilder(Boolean.TYPE, store)
                  .setName(Component.translatable("novarium.options.novarium_nether_storm.name"))
                  .setTooltip(Component.translatable("novarium.options.novarium_nether_storm.tooltip"))
                  .setControl(TickBoxControl::new)
                  .setImpact(OptionImpact.LOW)
                  .setEnabled(Nvidium.IS_ENABLED)
                  .setBinding((opts, value) -> opts.novarium_nether_storm = value, opts -> opts.novarium_nether_storm)
                  .setFlags()
                  .build())
            .add(OptionImpl.createBuilder(Boolean.TYPE, store)
                  .setName(Component.translatable("novarium.options.novarium_end_shaders.name"))
                  .setTooltip(Component.translatable("novarium.options.novarium_end_shaders.tooltip"))
                  .setControl(TickBoxControl::new)
                  .setImpact(OptionImpact.LOW)
                  .setEnabled(Nvidium.IS_ENABLED)
                  .setBinding((opts, value) -> opts.novarium_end_shaders = value, opts -> opts.novarium_end_shaders)
                  .setFlags()
                  .build())
            .add(OptionImpl.createBuilder(Boolean.TYPE, store)
                  .setName(Component.translatable("novarium.options.novarium_end_mist.name"))
                  .setTooltip(Component.translatable("novarium.options.novarium_end_mist.tooltip"))
                  .setControl(TickBoxControl::new)
                  .setImpact(OptionImpact.LOW)
                  .setEnabled(Nvidium.IS_ENABLED)
                  .setBinding((opts, value) -> opts.novarium_end_mist = value, opts -> opts.novarium_end_mist)
                  .setFlags()
                  .build())
            .add(OptionImpl.createBuilder(Boolean.TYPE, store)
                  .setName(Component.translatable("novarium.options.novarium_waving_blocks.name"))
                  .setTooltip(Component.translatable("novarium.options.novarium_waving_blocks.tooltip"))
                  .setControl(TickBoxControl::new)
                  .setImpact(OptionImpact.LOW)
                  .setEnabled(Nvidium.IS_ENABLED)
                  .setBinding((opts, value) -> opts.novarium_waving_blocks = value, opts -> opts.novarium_waving_blocks)
                  .setFlags(NvidiumOptionFlags.REQUIRES_SHADER_RELOAD)
                  .build())
            .add(OptionImpl.createBuilder(Boolean.TYPE, store)
                  .setName(Component.translatable("novarium.options.novarium_glowing_ores.name"))
                  .setTooltip(Component.translatable("novarium.options.novarium_glowing_ores.tooltip"))
                  .setControl(TickBoxControl::new)
                  .setImpact(OptionImpact.LOW)
                  .setEnabled(Nvidium.IS_ENABLED)
                  .setBinding((opts, value) -> opts.novarium_glowing_ores = value, opts -> opts.novarium_glowing_ores)
                  .setFlags(NvidiumOptionFlags.REQUIRES_SHADER_RELOAD)
                  .build())
            .add(OptionImpl.createBuilder(Boolean.TYPE, store)
                  .setName(Component.translatable("novarium.options.held_light.name"))
                  .setTooltip(Component.translatable("novarium.options.held_light.tooltip"))
                  .setControl(TickBoxControl::new)
                  .setImpact(OptionImpact.LOW)
                  .setEnabled(Nvidium.IS_ENABLED)
                  .setBinding((opts, value) -> opts.novarium_held_light = value, opts -> opts.novarium_held_light)
                  .setFlags()
                  .build())
            .add(OptionImpl.createBuilder(Boolean.TYPE, store)
                  .setName(Component.translatable("novarium.options.bloom.name"))
                  .setTooltip(Component.translatable("novarium.options.bloom.tooltip"))
                  .setControl(TickBoxControl::new)
                  .setImpact(OptionImpact.LOW)
                  .setEnabled(Nvidium.IS_ENABLED)
                  .setBinding((opts, value) -> opts.novarium_bloom = value, opts -> opts.novarium_bloom)
                  .setFlags()
                  .build())
            .add(OptionImpl.createBuilder(Boolean.TYPE, store)
                  .setName(Component.translatable("novarium.options.novarium_post_process.name"))
                  .setTooltip(Component.translatable("novarium.options.novarium_post_process.tooltip"))
                  .setControl(TickBoxControl::new)
                  .setImpact(OptionImpact.LOW)
                  .setEnabled(Nvidium.IS_ENABLED)
                  .setBinding((opts, value) -> opts.novarium_post_process = value, opts -> opts.novarium_post_process)
                  .setFlags()
                  .build())
            .build());
      if (Nvidium.IS_COMPATIBLE) {
         pages.add(new OptionPage(
               OptionIdentifier.create("novarium", "novarium"),
               Component.translatable("novarium.options.pages.novarium"),
               ImmutableList.copyOf(list)
         ));
      }
   }
}
