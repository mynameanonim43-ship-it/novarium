package me.cortex.nvidium.shaders;

import com.mojang.blaze3d.systems.RenderSystem;
import me.cortex.nvidium.gl.shader.Shader;
import me.cortex.nvidium.gl.shader.ShaderType;
import me.cortex.nvidium.sodiumCompat.ShaderLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL12C;
import org.lwjgl.opengl.GL13C;
import org.lwjgl.opengl.GL20C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL33C;
import org.lwjgl.opengl.GL45C;

public final class ReimaginedCloudRenderer {
   private static final ReimaginedCloudRenderer INSTANCE = new ReimaginedCloudRenderer();
   private Shader shader;
   private int depthSamplerId = 0;

   private ReimaginedCloudRenderer() {
   }

   public static ReimaginedCloudRenderer getInstance() {
      return INSTANCE;
   }

   private void ensureResources() {
      if (this.shader == null) {
         this.shader = Shader.make()
               .addSource(ShaderType.VERTEX, ShaderLoader.parse(new ResourceLocation("nvidium", "reimagined/fullscreen.vert")))
               .addSource(ShaderType.FRAGMENT, ShaderLoader.parse(new ResourceLocation("nvidium", "reimagined/clouds.frag")))
               .compile();
      }
      if (this.depthSamplerId == 0) {
         this.depthSamplerId = GL33C.glGenSamplers();
         GL33C.glSamplerParameteri(this.depthSamplerId, GL11C.GL_TEXTURE_MIN_FILTER, GL11C.GL_NEAREST);
         GL33C.glSamplerParameteri(this.depthSamplerId, GL11C.GL_TEXTURE_MAG_FILTER, GL11C.GL_NEAREST);
         GL33C.glSamplerParameteri(this.depthSamplerId, GL11C.GL_TEXTURE_WRAP_S, GL12C.GL_CLAMP_TO_EDGE);
         GL33C.glSamplerParameteri(this.depthSamplerId, GL11C.GL_TEXTURE_WRAP_T, GL12C.GL_CLAMP_TO_EDGE);
      }
   }

   public void render() {
      AtmosphereManager atm = AtmosphereManager.getInstance();
      atm.ensureInitialized();
      this.ensureResources();

      int depthTexId = Minecraft.getInstance().getMainRenderTarget().getDepthTextureId();
      if (depthTexId <= 0) {
         return;
      }

      int prevProgram = GL11C.glGetInteger(GL20C.GL_CURRENT_PROGRAM);
      int prevVao = GL11C.glGetInteger(GL30C.GL_VERTEX_ARRAY_BINDING);
      int prevActiveTex = GL11C.glGetInteger(GL13C.GL_ACTIVE_TEXTURE);

      GL13C.glActiveTexture(GL13C.GL_TEXTURE0);
      int prevTex0 = GL11C.glGetInteger(GL11C.GL_TEXTURE_BINDING_2D);
      int prevSampler0 = GL11C.glGetInteger(GL33C.GL_SAMPLER_BINDING);

      GL13C.glActiveTexture(GL13C.GL_TEXTURE1);
      int prevTex1 = GL11C.glGetInteger(GL11C.GL_TEXTURE_BINDING_2D);
      int prevSampler1 = GL11C.glGetInteger(GL33C.GL_SAMPLER_BINDING);

      RenderSystem.disableDepthTest();
      RenderSystem.depthMask(false);
      RenderSystem.disableCull();
      RenderSystem.enableBlend();
      RenderSystem.defaultBlendFunc();

      this.shader.bind();
      atm.bindStandard(1);
      GL45C.glBindTextureUnit(0, atm.getNoiseTexId());
      GL33C.glBindSampler(0, atm.getNoiseSamplerId());
      GL45C.glBindTextureUnit(1, depthTexId);
      GL33C.glBindSampler(1, this.depthSamplerId);

      GL30C.glBindVertexArray(atm.getEmptyVaoId());
      GL11C.glDrawArrays(GL11C.GL_TRIANGLES, 0, 3);

      GL33C.glBindSampler(0, prevSampler0);
      GL33C.glBindSampler(1, prevSampler1);
      GL13C.glActiveTexture(GL13C.GL_TEXTURE0);
      GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, prevTex0);
      GL13C.glActiveTexture(GL13C.GL_TEXTURE1);
      GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, prevTex1);
      GL13C.glActiveTexture(prevActiveTex);

      GL30C.glBindVertexArray(prevVao);
      GL20C.glUseProgram(prevProgram);

      RenderSystem.disableBlend();
      RenderSystem.enableCull();
      RenderSystem.depthMask(true);
      RenderSystem.enableDepthTest();
   }

   public void reload() {
      if (this.shader != null) {
         this.shader.delete();
         this.shader = null;
      }
   }

   public void delete() {
      this.reload();
      if (this.depthSamplerId != 0) {
         GL33C.glDeleteSamplers(this.depthSamplerId);
         this.depthSamplerId = 0;
      }
   }
}
