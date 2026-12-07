package me.cortex.nvidium.shaders;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import me.cortex.nvidium.Nvidium;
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
import org.lwjgl.opengl.GL43C;
import org.lwjgl.opengl.GL45C;

public final class ReimaginedPostRenderer {
   private static final ReimaginedPostRenderer INSTANCE = new ReimaginedPostRenderer();
   private Shader shader;
   private int linearSamplerId = 0;
   private int depthSamplerId = 0;
   private int copyTexId = 0;
   private int copyWidth = 0;
   private int copyHeight = 0;

   private ReimaginedPostRenderer() {
   }

   public static ReimaginedPostRenderer getInstance() {
      return INSTANCE;
   }

   private void ensureResources(int width, int height) {
      if (this.shader == null) {
         this.shader = Shader.make()
               .addSource(ShaderType.VERTEX, ShaderLoader.parse(new ResourceLocation("novarium", "novarium/fullscreen.vert")))
               .addSource(ShaderType.FRAGMENT, ShaderLoader.parse(new ResourceLocation("novarium", "novarium/post.frag")))
               .compile();
      }
      if (this.linearSamplerId == 0) {
         this.linearSamplerId = GL33C.glGenSamplers();
         GL33C.glSamplerParameteri(this.linearSamplerId, GL11C.GL_TEXTURE_MIN_FILTER, GL11C.GL_LINEAR_MIPMAP_LINEAR);
         GL33C.glSamplerParameteri(this.linearSamplerId, GL11C.GL_TEXTURE_MAG_FILTER, GL11C.GL_LINEAR);
         GL33C.glSamplerParameteri(this.linearSamplerId, GL11C.GL_TEXTURE_WRAP_S, GL12C.GL_CLAMP_TO_EDGE);
         GL33C.glSamplerParameteri(this.linearSamplerId, GL11C.GL_TEXTURE_WRAP_T, GL12C.GL_CLAMP_TO_EDGE);
      }
      if (this.depthSamplerId == 0) {
         this.depthSamplerId = GL33C.glGenSamplers();
         GL33C.glSamplerParameteri(this.depthSamplerId, GL11C.GL_TEXTURE_MIN_FILTER, GL11C.GL_NEAREST);
         GL33C.glSamplerParameteri(this.depthSamplerId, GL11C.GL_TEXTURE_MAG_FILTER, GL11C.GL_NEAREST);
         GL33C.glSamplerParameteri(this.depthSamplerId, GL11C.GL_TEXTURE_WRAP_S, GL12C.GL_CLAMP_TO_EDGE);
         GL33C.glSamplerParameteri(this.depthSamplerId, GL11C.GL_TEXTURE_WRAP_T, GL12C.GL_CLAMP_TO_EDGE);
      }
      if (this.copyTexId == 0 || this.copyWidth != width || this.copyHeight != height) {
         if (this.copyTexId != 0) {
            GL11C.glDeleteTextures(this.copyTexId);
         }
         this.copyTexId = GL45C.glCreateTextures(GL11C.GL_TEXTURE_2D);
         GL45C.glTextureStorage2D(this.copyTexId, 5, GL11C.GL_RGBA8, width, height);
         this.copyWidth = width;
         this.copyHeight = height;
      }
   }

   public void render() {
      Minecraft mc = Minecraft.getInstance();
      RenderTarget mainTarget = mc.getMainRenderTarget();
      if (mainTarget == null || mainTarget.width <= 0 || mainTarget.height <= 0 || mainTarget.getColorTextureId() <= 0) {
         return;
      }

      AtmosphereManager atm = AtmosphereManager.getInstance();
      atm.ensureInitialized();
      this.ensureResources(mainTarget.width, mainTarget.height);

      GL43C.glCopyImageSubData(
            mainTarget.getColorTextureId(),
            GL11C.GL_TEXTURE_2D,
            0,
            0,
            0,
            0,
            this.copyTexId,
            GL11C.GL_TEXTURE_2D,
            0,
            0,
            0,
            0,
            this.copyWidth,
            this.copyHeight,
            1
      );
      if (Nvidium.config.reimagined_bloom) {
         GL45C.glGenerateTextureMipmap(this.copyTexId);
      }

      mainTarget.bindWrite(false);

      int prevProgram = GL11C.glGetInteger(GL20C.GL_CURRENT_PROGRAM);
      int prevVao = GL11C.glGetInteger(GL30C.GL_VERTEX_ARRAY_BINDING);
      int prevActiveTex = GL11C.glGetInteger(GL13C.GL_ACTIVE_TEXTURE);

      GL13C.glActiveTexture(GL13C.GL_TEXTURE0);
      int prevTex0 = GL11C.glGetInteger(GL11C.GL_TEXTURE_BINDING_2D);
      int prevSampler0 = GL11C.glGetInteger(GL33C.GL_SAMPLER_BINDING);

      GL13C.glActiveTexture(GL13C.GL_TEXTURE1);
      int prevTex1 = GL11C.glGetInteger(GL11C.GL_TEXTURE_BINDING_2D);
      int prevSampler1 = GL11C.glGetInteger(GL33C.GL_SAMPLER_BINDING);

      GL13C.glActiveTexture(GL13C.GL_TEXTURE2);
      int prevTex2 = GL11C.glGetInteger(GL11C.GL_TEXTURE_BINDING_2D);
      int prevSampler2 = GL11C.glGetInteger(GL33C.GL_SAMPLER_BINDING);

      RenderSystem.disableDepthTest();
      RenderSystem.depthMask(false);
      RenderSystem.disableCull();
      RenderSystem.disableBlend();

      this.shader.bind();
      atm.bindStandard(1);
      GL45C.glBindTextureUnit(0, this.copyTexId);
      GL33C.glBindSampler(0, this.linearSamplerId);
      GL45C.glBindTextureUnit(1, atm.getNoiseTexId());
      GL33C.glBindSampler(1, atm.getNoiseSamplerId());
      int depthTexId = mainTarget.getDepthTextureId();
      if (depthTexId > 0) {
         GL45C.glBindTextureUnit(2, depthTexId);
         GL33C.glBindSampler(2, this.depthSamplerId);
      }

      GL30C.glBindVertexArray(atm.getEmptyVaoId());
      GL11C.glDrawArrays(GL11C.GL_TRIANGLES, 0, 3);

      GL33C.glBindSampler(0, prevSampler0);
      GL33C.glBindSampler(1, prevSampler1);
      GL33C.glBindSampler(2, prevSampler2);
      GL13C.glActiveTexture(GL13C.GL_TEXTURE0);
      GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, prevTex0);
      GL13C.glActiveTexture(GL13C.GL_TEXTURE1);
      GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, prevTex1);
      GL13C.glActiveTexture(GL13C.GL_TEXTURE2);
      GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, prevTex2);
      GL13C.glActiveTexture(prevActiveTex);

      GL30C.glBindVertexArray(prevVao);
      GL20C.glUseProgram(prevProgram);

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
      if (this.copyTexId != 0) {
         GL11C.glDeleteTextures(this.copyTexId);
         this.copyTexId = 0;
         this.copyWidth = 0;
         this.copyHeight = 0;
      }
      if (this.linearSamplerId != 0) {
         GL33C.glDeleteSamplers(this.linearSamplerId);
         this.linearSamplerId = 0;
      }
      if (this.depthSamplerId != 0) {
         GL33C.glDeleteSamplers(this.depthSamplerId);
         this.depthSamplerId = 0;
      }
   }
}
