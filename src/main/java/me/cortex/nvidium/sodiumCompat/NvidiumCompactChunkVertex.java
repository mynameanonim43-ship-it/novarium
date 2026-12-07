package me.cortex.nvidium.sodiumCompat;

import me.cortex.nvidium.shaders.NvidiumMaterialTracker;
import me.jellysquid.mods.sodium.client.gl.attribute.GlVertexFormat;
import me.jellysquid.mods.sodium.client.render.chunk.terrain.material.Material;
import me.jellysquid.mods.sodium.client.render.chunk.vertex.format.ChunkMeshAttribute;
import me.jellysquid.mods.sodium.client.render.chunk.vertex.format.ChunkVertexEncoder;
import me.jellysquid.mods.sodium.client.render.chunk.vertex.format.ChunkVertexType;
import net.caffeinemc.mods.sodium.api.util.ColorABGR;
import net.caffeinemc.mods.sodium.api.util.ColorU8;
import net.minecraft.util.Mth;
import org.lwjgl.system.MemoryUtil;

public class NvidiumCompactChunkVertex implements ChunkVertexType {
   public static final GlVertexFormat<ChunkMeshAttribute> VERTEX_FORMAT = new GlVertexFormat<>(ChunkMeshAttribute.class, null, 16);
   public static final int STRIDE = 16;
   public static final NvidiumCompactChunkVertex INSTANCE = new NvidiumCompactChunkVertex();
   private static final int POSITION_MAX_VALUE = 65536;
   public static final int TEXTURE_MAX_VALUE = 32768;
   private static final float MODEL_ORIGIN = 8.0F;
   private static final float MODEL_RANGE = 32.0F;
   private static final float MODEL_SCALE = 4.8828125E-4F;
   private static final float MODEL_SCALE_INV = 2048.0F;
   private static final float TEXTURE_SCALE = 3.0517578E-5F;

   @Override
   public float getTextureScale() {
      return TEXTURE_SCALE;
   }

   @Override
   public float getPositionScale() {
      return MODEL_SCALE;
   }

   @Override
   public float getPositionOffset() {
      return -MODEL_ORIGIN;
   }

   @Override
   public GlVertexFormat<ChunkMeshAttribute> getVertexFormat() {
      return VERTEX_FORMAT;
   }

   @Override
   public ChunkVertexEncoder getEncoder() {
      return (ptr, material, vertex, sectionIndex) -> {
         int light = compactLight(vertex.light);
         MemoryUtil.memPutInt(ptr + 0L, encodePosition(vertex.x) << 0 | encodePosition(vertex.y) << 16);
         MemoryUtil.memPutInt(ptr + 4L, encodePosition(vertex.z) << 0 | encodeDrawParameters(material) << 16 | (light & 255) << 24);
         MemoryUtil.memPutInt(ptr + 8L, encodeColor(vertex.color) << 0 | (light >> 8 & 255) << 24);
         MemoryUtil.memPutInt(ptr + 12L, encodeTexture(vertex.u, vertex.v));
         return ptr + 16L;
      };
   }

   private static int compactLight(int light) {
      int sky = Mth.clamp(light >>> 16 & 255, 8, 248);
      int block = Mth.clamp(light >>> 0 & 255, 8, 248);
      return block << 0 | sky << 8;
   }

   private static int encodePosition(float v) {
      return (int) ((MODEL_ORIGIN + v) * MODEL_SCALE_INV);
   }

   private static int encodeDrawParameters(Material material) {
      return (material.bits() & 7) | ((NvidiumMaterialTracker.get() & 31) << 3);
   }

   private static int encodeColor(int color) {
      float brightness = ColorU8.byteToNormalizedFloat(ColorABGR.unpackAlpha(color));
      int r = ColorU8.normalizedFloatToByte(ColorU8.byteToNormalizedFloat(ColorABGR.unpackRed(color)) * brightness);
      int g = ColorU8.normalizedFloatToByte(ColorU8.byteToNormalizedFloat(ColorABGR.unpackGreen(color)) * brightness);
      int b = ColorU8.normalizedFloatToByte(ColorU8.byteToNormalizedFloat(ColorABGR.unpackBlue(color)) * brightness);
      return ColorABGR.pack(r, g, b, 0);
   }

   private static int encodeTexture(float u, float v) {
      return (Math.round(u * TEXTURE_MAX_VALUE) & 0xFFFF) << 0 | (Math.round(v * TEXTURE_MAX_VALUE) & 0xFFFF) << 16;
   }
}
