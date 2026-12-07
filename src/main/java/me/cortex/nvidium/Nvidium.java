package me.cortex.nvidium;

import me.cortex.nvidium.config.NvidiumConfig;
import net.minecraft.Util;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.IExtensionPoint;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.loading.FMLLoader;
import net.minecraftforge.fml.loading.moddiscovery.ModFileInfo;
import net.minecraftforge.network.NetworkConstants;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GLCapabilities;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod("novarium")
public class Nvidium {
   public static final String MOD_ID = "novarium";
   public static final String MOD_VERSION;
   public static final Logger LOGGER = LoggerFactory.getLogger("Novarium");
   public static boolean IS_COMPATIBLE = false;
   public static boolean IS_ENABLED = false;
   public static boolean IS_DEBUG = System.getProperty("novarium.isDebug", "false").equals("TRUE");
   public static boolean SUPPORTS_PERSISTENT_SPARSE_ADDRESSABLE_BUFFER = true;
   public static boolean FORCE_DISABLE = false;
   public static NvidiumConfig config = NvidiumConfig.loadOrCreate();

   public Nvidium() {
      ModLoadingContext.get().registerExtensionPoint(
            IExtensionPoint.DisplayTest.class,
            () -> new IExtensionPoint.DisplayTest(() -> NetworkConstants.IGNORESERVERONLY, (a, b) -> true)
      );
      if (FMLEnvironment.dist == Dist.CLIENT) {
         IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();
         modEventBus.addListener(this::onClientSetup);
      }
   }

   private void onClientSetup(final FMLClientSetupEvent event) {
      LOGGER.info("Novarium {} initialized on Forge 1.20.1 (IS_COMPATIBLE={}, IS_ENABLED={})", MOD_VERSION, IS_COMPATIBLE, IS_ENABLED);
   }

   public static void checkSystemIsCapable() {
      GLCapabilities glcapabilities = GL.getCapabilities();
      boolean flag = glcapabilities.GL_NV_mesh_shader
            && glcapabilities.GL_NV_uniform_buffer_unified_memory
            && glcapabilities.GL_NV_vertex_buffer_unified_memory
            && glcapabilities.GL_NV_representative_fragment_test
            && glcapabilities.GL_ARB_sparse_buffer
            && glcapabilities.GL_NV_bindless_multi_draw_indirect;
      IS_COMPATIBLE = flag;
      if (IS_COMPATIBLE) {
         LOGGER.info("All capabilities met");
      } else {
         LOGGER.warn("Not all requirements met, disabling Novarium");
      }

      if (IS_COMPATIBLE && Util.getPlatform() == Util.OS.LINUX) {
         LOGGER.warn("Linux currently uses fallback terrain buffer due to driver inconsistencies, expect increase vram usage");
         SUPPORTS_PERSISTENT_SPARSE_ADDRESSABLE_BUFFER = false;
      }

      if (IS_COMPATIBLE) {
         LOGGER.info("Enabling Novarium");
      }

      IS_ENABLED = IS_COMPATIBLE;
   }

   static {
      ModFileInfo modFile = FMLLoader.getLoadingModList() != null
            ? FMLLoader.getLoadingModList().getModFileById(MOD_ID)
            : null;
      MOD_VERSION = (modFile != null && !modFile.getMods().isEmpty())
            ? modFile.getMods().get(0).getVersion().toString()
            : "1.0.0";
   }
}
