package me.cortex.nvidium.shaders;

import com.mojang.blaze3d.systems.RenderSystem;
import me.cortex.nvidium.gl.shader.Shader;
import me.cortex.nvidium.gl.shader.ShaderType;
import me.cortex.nvidium.sodiumCompat.ShaderLoader;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL13C;
import org.lwjgl.opengl.GL20C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL33C;
import org.lwjgl.opengl.GL45C;

public final class ReimaginedSkyRenderer {
   private static final ReimaginedSkyRenderer INSTANCE = new ReimaginedSkyRenderer();
   private Shader shader;

   private ReimaginedSkyRenderer() {
   }

   public static ReimaginedSkyRenderer getInstance() {
      return INSTANCE;
   }

   private void ensureShader() {
      if (this.shader == null) {
         this.shader = Shader.make()
               .addSource(ShaderType.VERTEX, ShaderLoader.parse(new ResourceLocation("nvidium", "reimagined/fullscreen.vert")))
               .addSource(ShaderType.FRAGMENT, ShaderLoader.parse(new ResourceLocation("nvidium", "reimagined/sky.frag")))
               .compile();
      }
   }

   public void render() {
      AtmosphereManager atm = AtmosphereManager.getInstance();
      atm.ensureInitialized();
      this.ensureShader();

      int prevProgram = GL11C.glGetInteger(GL20C.GL_CURRENT_PROGRAM);
      int prevVao = GL11C.glGetInteger(GL30C.GL_VERTEX_ARRAY_BINDING);
      int prevActiveTex = GL11C.glGetInteger(GL13C.GL_ACTIVE_TEXTURE);
      GL13C.glActiveTexture(GL13C.GL_TEXTURE0);
      int prevTex0 = GL11C.glGetInteger(GL11C.GL_TEXTURE_BINDING_2D);
      int prevSampler0 = GL11C.glGetInteger(GL33C.GL_SAMPLER_BINDING);

      RenderSystem.disableDepthTest();
      RenderSystem.depthMask(false);
      RenderSystem.disableCull();
      RenderSystem.disableBlend();

      this.shader.bind();
      atm.bindStandard(1);
      GL45C.glBindTextureUnit(0, atm.getNoiseTexId());
      GL33C.glBindSampler(0, atm.getNoiseSamplerId());

      GL30C.glBindVertexArray(atm.getEmptyVaoId());
      GL11C.glDrawArrays(GL11C.GL_TRIANGLES, 0, 3);

      GL33C.glBindSampler(0, prevSampler0);
      GL13C.glActiveTexture(GL13C.GL_TEXTURE0);
      GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, prevTex0);
      GL13C.glActiveTexture(prevActiveTex);

      GL30C.glBindVertexArray(prevVao);
      GL20C.glUseProgram(prevProgram);

      RenderSystem.enableCull();
      RenderSystem.depthMask(true);
      RenderSystem.enableDepthTest();
   }

   public void reload() {
      this.delete();
   }

   public void delete() {
      if (this.shader != null) {
         this.shader.delete();
         this.shader = null;
      }
   }
}
