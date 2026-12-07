package me.cortex.nvidium.renderers;

import com.mojang.blaze3d.platform.GlStateManager;
import me.cortex.nvidium.gl.shader.Shader;
import me.cortex.nvidium.gl.shader.ShaderType;
import me.cortex.nvidium.mixin.minecraft.LightMapAccessor;
import me.cortex.nvidium.sodiumCompat.ShaderLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.opengl.GL33;
import org.lwjgl.opengl.GL45;
import org.lwjgl.opengl.GL45C;
import org.lwjgl.opengl.NVMeshShader;
import org.lwjgl.opengl.NVVertexBufferUnifiedMemory;

public class TranslucentTerrainRasterizer extends Phase {
   private final int blockSampler = GL33.glGenSamplers();
   private final int lightSampler = GL33.glGenSamplers();
   private final Shader shader = Shader.make()
         .addSource(ShaderType.TASK, ShaderLoader.parse(new ResourceLocation("novarium", "terrain/translucent/task.glsl")))
         .addSource(ShaderType.MESH, ShaderLoader.parse(new ResourceLocation("novarium", "terrain/translucent/mesh.glsl")))
         .addSource(ShaderType.FRAGMENT, ShaderLoader.parse(new ResourceLocation("novarium", "terrain/frag.frag"), builder -> builder.add("TRANSLUCENT_PASS")))
         .compile();

   public TranslucentTerrainRasterizer() {
      GL45C.glSamplerParameteri(this.blockSampler, 10241, 9986);
      GL45C.glSamplerParameteri(this.blockSampler, 10240, 9728);
      GL45C.glSamplerParameteri(this.blockSampler, 33082, 0);
      GL45C.glSamplerParameteri(this.blockSampler, 33083, 4);
      GL45C.glSamplerParameteri(this.lightSampler, 10243, 33071);
      GL45C.glSamplerParameteri(this.lightSampler, 10242, 33071);
      GL45C.glSamplerParameteri(this.lightSampler, 10241, 9729);
      GL45C.glSamplerParameteri(this.lightSampler, 10240, 9729);
   }

   private static void setTexture(int textureId, int bindingPoint) {
      GlStateManager._activeTexture(33984 + bindingPoint);
      GlStateManager._bindTexture(textureId);
   }

   public void raster(int regionCount, long commandAddr) {
      this.shader.bind();
      int blockId = Minecraft.getInstance().getTextureManager().getTexture(new ResourceLocation("minecraft", "textures/atlas/blocks.png")).getId();
      int lightId = ((LightMapAccessor) Minecraft.getInstance().gameRenderer.lightTexture()).getTexture().getId();
      GL45C.glBindSampler(0, this.blockSampler);
      GL45C.glBindSampler(1, this.lightSampler);
      setTexture(blockId, 0);
      setTexture(lightId, 1);
      NVVertexBufferUnifiedMemory.glBufferAddressRangeNV(36673, 0, commandAddr, (long) regionCount * 8L);
      NVMeshShader.glMultiDrawMeshTasksIndirectNV(0L, regionCount, 0);
      GL45C.glBindSampler(0, 0);
      GL45C.glBindSampler(1, 0);
   }

   public void delete() {
      GL45.glDeleteSamplers(this.blockSampler);
      GL45.glDeleteSamplers(this.lightSampler);
      this.shader.delete();
   }
}
