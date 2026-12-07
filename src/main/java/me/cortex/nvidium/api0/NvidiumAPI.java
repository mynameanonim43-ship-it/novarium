package me.cortex.nvidium.api0;

import me.cortex.nvidium.Nvidium;
import me.cortex.nvidium.NvidiumWorldRenderer;
import me.cortex.nvidium.sodiumCompat.INvidiumWorldRendererGetter;
import me.jellysquid.mods.sodium.client.render.SodiumWorldRenderer;
import org.joml.Matrix4fc;

public class NvidiumAPI {
   private final String modName;

   public NvidiumAPI(String modName) {
      this.modName = modName;
   }

   public void hideSection(int x, int y, int z) {
      if (Nvidium.IS_ENABLED) {
         NvidiumWorldRenderer nvidiumworldrenderer = ((INvidiumWorldRendererGetter)SodiumWorldRenderer.instance()).getRenderer();
         if (nvidiumworldrenderer != null) {
            nvidiumworldrenderer.getSectionManager().setHideBit(x, y, z, true);
         }
      }

   }

   public void showSection(int x, int y, int z) {
      if (Nvidium.IS_ENABLED) {
         NvidiumWorldRenderer nvidiumworldrenderer = ((INvidiumWorldRendererGetter)SodiumWorldRenderer.instance()).getRenderer();
         if (nvidiumworldrenderer != null) {
            nvidiumworldrenderer.getSectionManager().setHideBit(x, y, z, false);
         }
      }

   }

   public void setRegionTransformId(int id, int x, int y, int z) {
      if (Nvidium.IS_ENABLED) {
         NvidiumWorldRenderer nvidiumworldrenderer = ((INvidiumWorldRendererGetter)SodiumWorldRenderer.instance()).getRenderer();
         if (nvidiumworldrenderer != null) {
            nvidiumworldrenderer.getSectionManager().getRegionManager().setRegionTransformId(x, y, z, id);
         }
      }

   }

   public void setTransformation(int id, Matrix4fc transform) {
      if (Nvidium.IS_ENABLED) {
         NvidiumWorldRenderer nvidiumworldrenderer = ((INvidiumWorldRendererGetter)SodiumWorldRenderer.instance()).getRenderer();
         if (nvidiumworldrenderer != null) {
            nvidiumworldrenderer.setTransformation(id, transform);
         }
      }

   }

   public void setOrigin(int id, int x, int y, int z) {
      if (Nvidium.IS_ENABLED) {
         NvidiumWorldRenderer nvidiumworldrenderer = ((INvidiumWorldRendererGetter)SodiumWorldRenderer.instance()).getRenderer();
         if (nvidiumworldrenderer != null) {
            nvidiumworldrenderer.setOrigin(id, x, y, z);
         }
      }

   }
}
