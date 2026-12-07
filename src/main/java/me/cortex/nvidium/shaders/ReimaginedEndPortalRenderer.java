package me.cortex.nvidium.shaders;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import me.cortex.nvidium.gl.shader.Shader;
import me.cortex.nvidium.gl.shader.ShaderType;
import me.cortex.nvidium.sodiumCompat.ShaderLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.TheEndGatewayBlockEntity;
import net.minecraft.world.level.block.entity.TheEndPortalBlockEntity;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL13C;
import org.lwjgl.opengl.GL20C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL33C;
import org.lwjgl.opengl.GL45C;

public final class ReimaginedEndPortalRenderer {
   private static final ReimaginedEndPortalRenderer INSTANCE = new ReimaginedEndPortalRenderer();

   private Shader shader;
   private int uMvpLoc = -1;
   private int uBlockPosLoc = -1;
   private int uParamsLoc = -1;
   private int uFaceMaskLoc = -1;

   private final Matrix4f mvp = new Matrix4f();
   private final float[] mvpBuf = new float[16];

   private ReimaginedEndPortalRenderer() {
   }

   public static ReimaginedEndPortalRenderer getInstance() {
      return INSTANCE;
   }

   private void ensureShader() {
      if (this.shader == null) {
         this.shader = Shader.make()
               .addSource(ShaderType.VERTEX, ShaderLoader.parse(new ResourceLocation("nvidium", "reimagined/end_portal.vert")))
               .addSource(ShaderType.FRAGMENT, ShaderLoader.parse(new ResourceLocation("nvidium", "reimagined/end_portal.frag")))
               .compile();
         int prog = this.shader.getId();
         this.uMvpLoc = GL20C.glGetUniformLocation(prog, "uMVP");
         this.uBlockPosLoc = GL20C.glGetUniformLocation(prog, "uBlockPos");
         this.uParamsLoc = GL20C.glGetUniformLocation(prog, "uParams");
         this.uFaceMaskLoc = GL20C.glGetUniformLocation(prog, "uFaceMask");
      }
   }

   public void render(TheEndPortalBlockEntity blockEntity, PoseStack poseStack, float yDown, float yUp) {
      int faceMask = 0;
      if (blockEntity.shouldRenderFace(Direction.UP)) {
         faceMask |= 1;
      }
      if (blockEntity.shouldRenderFace(Direction.DOWN)) {
         faceMask |= 2;
      }
      if (blockEntity.shouldRenderFace(Direction.NORTH)) {
         faceMask |= 4;
      }
      if (blockEntity.shouldRenderFace(Direction.SOUTH)) {
         faceMask |= 8;
      }
      if (blockEntity.shouldRenderFace(Direction.EAST)) {
         faceMask |= 16;
      }
      if (blockEntity.shouldRenderFace(Direction.WEST)) {
         faceMask |= 32;
      }
      if (faceMask == 0) {
         return;
      }

      AtmosphereManager atm = AtmosphereManager.getInstance();
      atm.ensureInitialized();
      this.ensureShader();

      int prevProgram = GL11C.glGetInteger(GL20C.GL_CURRENT_PROGRAM);
      int prevVao = GL11C.glGetInteger(GL30C.GL_VERTEX_ARRAY_BINDING);
      int prevActiveTex = GL11C.glGetInteger(GL13C.GL_ACTIVE_TEXTURE);
      GL13C.glActiveTexture(GL13C.GL_TEXTURE0);
      int prevTex0 = GL11C.glGetInteger(GL11C.GL_TEXTURE_BINDING_2D);
      int prevSampler0 = GL11C.glGetInteger(GL33C.GL_SAMPLER_BINDING);

      boolean wasBlend = GL11C.glIsEnabled(GL11C.GL_BLEND);
      boolean wasCull = GL11C.glIsEnabled(GL11C.GL_CULL_FACE);
      boolean wasDepth = GL11C.glIsEnabled(GL11C.GL_DEPTH_TEST);
      int prevDepthFunc = GL11C.glGetInteger(GL11C.GL_DEPTH_FUNC);
      boolean prevDepthMask = GL11C.glGetBoolean(GL11C.GL_DEPTH_WRITEMASK);

      try {
         RenderSystem.enableDepthTest();
         RenderSystem.depthFunc(GL11C.GL_LEQUAL);
         RenderSystem.depthMask(true);
         RenderSystem.disableBlend();
         RenderSystem.disableCull();

         this.shader.bind();
         atm.bindStandard(1);
         GL45C.glBindTextureUnit(0, atm.getNoiseTexId());
         GL33C.glBindSampler(0, atm.getNoiseSamplerId());

         this.mvp.set(RenderSystem.getProjectionMatrix())
               .mul(RenderSystem.getModelViewMatrix())
               .mul(poseStack.last().pose());
         this.mvp.get(this.mvpBuf);

         if (this.uMvpLoc >= 0) {
            GL20C.glUniformMatrix4fv(this.uMvpLoc, false, this.mvpBuf);
         }
         if (this.uBlockPosLoc >= 0) {
            BlockPos bp = blockEntity.getBlockPos();
            GL20C.glUniform3f(this.uBlockPosLoc, (float) bp.getX(), (float) bp.getY(), (float) bp.getZ());
         }
         if (this.uParamsLoc >= 0) {
            boolean isGateway = blockEntity instanceof TheEndGatewayBlockEntity;
            GL20C.glUniform4f(this.uParamsLoc, yDown, yUp, isGateway ? 1.0F : 0.0F, 0.0F);
         }
         if (this.uFaceMaskLoc >= 0) {
            GL20C.glUniform1i(this.uFaceMaskLoc, faceMask);
         }

         GL30C.glBindVertexArray(atm.getEmptyVaoId());
         GL11C.glDrawArrays(GL11C.GL_TRIANGLES, 0, 36);
      } finally {
         GL33C.glBindSampler(0, prevSampler0);
         GL13C.glActiveTexture(GL13C.GL_TEXTURE0);
         GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, prevTex0);
         GL13C.glActiveTexture(prevActiveTex);

         GL30C.glBindVertexArray(prevVao);
         GL20C.glUseProgram(prevProgram);

         RenderSystem.depthMask(prevDepthMask);
         RenderSystem.depthFunc(prevDepthFunc);
         if (wasDepth) {
            RenderSystem.enableDepthTest();
         } else {
            RenderSystem.disableDepthTest();
         }
         if (wasCull) {
            RenderSystem.enableCull();
         } else {
            RenderSystem.disableCull();
         }
         if (wasBlend) {
            RenderSystem.enableBlend();
         } else {
            RenderSystem.disableBlend();
         }
      }
   }

   public void reload() {
      this.delete();
   }

   public void delete() {
      if (this.shader != null) {
         this.shader.delete();
         this.shader = null;
      }
      this.uMvpLoc = -1;
      this.uBlockPosLoc = -1;
      this.uParamsLoc = -1;
      this.uFaceMaskLoc = -1;
   }
}
