package me.cortex.nvidium.sodiumCompat;

import it.unimi.dsi.fastutil.longs.LongArrays;
import me.jellysquid.mods.sodium.client.gl.util.VertexRange;
import me.jellysquid.mods.sodium.client.render.chunk.compile.ChunkBuildOutput;
import me.jellysquid.mods.sodium.client.render.chunk.data.BuiltSectionMeshParts;
import me.jellysquid.mods.sodium.client.render.chunk.terrain.DefaultTerrainRenderPasses;
import me.jellysquid.mods.sodium.client.util.NativeBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3i;
import org.lwjgl.system.MemoryUtil;

public class SodiumResultCompatibility {
   public static RepackagedSectionOutput repackage(ChunkBuildOutput result) {
      int formatSize = 16;
      int geometryBytes = result.meshes.values().stream().mapToInt(a -> a.getVertexData().getLength()).sum();
      NativeBuffer output = new NativeBuffer(geometryBytes);
      short[] offsets = new short[8];
      Vector3i min = new Vector3i(2000);
      Vector3i max = new Vector3i(-2000);
      packageSectionGeometry(formatSize, output, offsets, result, min, max);
      min.x = Math.max(min.x, 0);
      min.y = Math.max(min.y, 0);
      min.z = Math.max(min.z, 0);
      min.x = Math.min(min.x, 15);
      min.y = Math.min(min.y, 15);
      min.z = Math.min(min.z, 15);
      max.x = Math.min(max.x, 16);
      max.y = Math.min(max.y, 16);
      max.z = Math.min(max.z, 16);
      max.x = Math.max(max.x, 0);
      max.y = Math.max(max.y, 0);
      max.z = Math.max(max.z, 0);
      Vector3i size = new Vector3i(max.x - min.x - 1, max.y - min.y - 1, max.z - min.z - 1);
      size.x = Math.min(15, Math.max(size.x, 0));
      size.y = Math.min(15, Math.max(size.y, 0));
      size.z = Math.min(15, Math.max(size.z, 0));
      return new RepackagedSectionOutput(geometryBytes / formatSize / 4, output, offsets, min, size);
   }

   private static void copyQuad(long from, long too) {
      for (long i = 0L; i < 64L; i += 8L) {
         MemoryUtil.memPutLong(too + i, MemoryUtil.memGetLong(from + i));
      }
   }

   private static void packageSectionGeometry(int formatSize, NativeBuffer output, short[] outOffsets, ChunkBuildOutput result, Vector3i min, Vector3i max) {
      int offset = 0;
      long outPtr = MemoryUtil.memAddress(output.getDirectBuffer());
      Vec3 cameraPos = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
      float cpx = (float) (cameraPos.x - (double) (result.render.getChunkX() << 4));
      float cpy = (float) (cameraPos.y - (double) (result.render.getChunkY() << 4));
      float cpz = (float) (cameraPos.z - (double) (result.render.getChunkZ() << 4));
      float len = (float) Math.sqrt(cpx * cpx + cpy * cpy + cpz * cpz);
      cpx *= 1.0F / len;
      cpy *= 1.0F / len;
      cpz *= 1.0F / len;
      len = Math.min(len, 32.0F);
      cpx *= len;
      cpy *= len;
      cpz *= len;
      BuiltSectionMeshParts translucentData = result.meshes.get(DefaultTerrainRenderPasses.TRANSLUCENT);
      if (translucentData != null) {
         int quadCount = 0;

         for (int i = 0; i < 7; ++i) {
            VertexRange part = translucentData.getVertexRanges()[i];
            quadCount += part != null ? part.vertexCount() / 4 : 0;
         }

         int quadId = 0;
         long[] sortingData = new long[quadCount];
         long[] srcs = new long[7];

         for (int i = 0; i < 7; ++i) {
            VertexRange part = translucentData.getVertexRanges()[i];
            if (part != null) {
               long src = MemoryUtil.memAddress(translucentData.getVertexData().getDirectBuffer()) + (long) part.vertexStart() * (long) formatSize;
               srcs[i] = src;
               float cx = 0.0F;
               float cy = 0.0F;
               float cz = 0.0F;

               for (int j = 0; j < part.vertexCount(); ++j) {
                  long base = src + (long) j * (long) formatSize;
                  int matBits = MemoryUtil.memGetByte(base + 6L) & 0xF8;
                  byte flags = (byte) (matBits | 4);
                  MemoryUtil.memPutByte(base + 6L, flags);
                  float x = decodePosition(MemoryUtil.memGetShort(base));
                  float y = decodePosition(MemoryUtil.memGetShort(base + 2L));
                  float z = decodePosition(MemoryUtil.memGetShort(base + 4L));
                  updateSectionBounds(min, max, x, y, z);
                  cx += x;
                  cy += y;
                  cz += z;
                  if ((j & 3) == 3) {
                     cx *= 0.25F;
                     cy *= 0.25F;
                     cz *= 0.25F;
                     float dx = cx - cpx;
                     float dy = cy - cpy;
                     float dz = cz - cpz;
                     float dist = dx * dx + dy * dy + dz * dz;
                     int sortDistance = (int) (dist * 4096.0F);
                     long packed = (long) sortDistance << 32 | (long) j >> 2 << 3 | (long) i;
                     sortingData[quadId++] = packed;
                     cx = 0.0F;
                     cy = 0.0F;
                     cz = 0.0F;
                  }
               }
            }
         }

         if (quadId != sortingData.length) {
            throw new IllegalStateException();
         }

         LongArrays.radixSort(sortingData);

         for (int i = 0; i < sortingData.length; ++i) {
            long data = sortingData[i];
            copyQuad(
                  srcs[(int) (data & 7L)] + (data >> 3 & 536870911L) * 4L * (long) formatSize,
                  outPtr + (long) (sortingData.length - 1 - i) * 4L * (long) formatSize
            );
         }

         offset += quadCount;
      }

      outOffsets[7] = (short) offset;
      BuiltSectionMeshParts solid = result.meshes.get(DefaultTerrainRenderPasses.SOLID);
      BuiltSectionMeshParts cutout = result.meshes.get(DefaultTerrainRenderPasses.CUTOUT);

      for (int i = 0; i < 7; ++i) {
         int poff = offset;
         if (solid != null) {
            VertexRange part = solid.getVertexRanges()[i];
            if (part != null) {
               long src = MemoryUtil.memAddress(solid.getVertexData().getDirectBuffer()) + (long) part.vertexStart() * (long) formatSize;
               long dst = outPtr + (long) offset * 4L * (long) formatSize;
               MemoryUtil.memCopy(src, dst, (long) part.vertexCount() * (long) formatSize);

               for (int j = 0; j < part.vertexCount(); ++j) {
                  long base = dst + (long) j * (long) formatSize;
                  int matBits = MemoryUtil.memGetByte(base + 6L) & 0xF8;
                  byte flags = (byte) (matBits | 4);
                  MemoryUtil.memPutByte(base + 6L, flags);
                  updateSectionBounds(min, max, base);
               }

               offset += part.vertexCount() / 4;
            }
         }

         if (cutout != null) {
            VertexRange part = cutout.getVertexRanges()[i];
            if (part != null) {
               long src = MemoryUtil.memAddress(cutout.getVertexData().getDirectBuffer()) + (long) part.vertexStart() * (long) formatSize;
               long dst = outPtr + (long) offset * 4L * (long) formatSize;
               MemoryUtil.memCopy(src, dst, (long) part.vertexCount() * (long) formatSize);

               for (int j = 0; j < part.vertexCount(); ++j) {
                  long base = dst + (long) j * (long) formatSize;
                  int sflags = MemoryUtil.memGetByte(base + 6L) & 0xFF;
                  int matBits = sflags & 0xF8;
                  int mipbits = (sflags & 6) >> 1;
                  if (mipbits == 2 && IrisCheck.IRIS_LOADED) {
                     mipbits = 1;
                  }

                  byte flags = (byte) (matBits | ((sflags & 1) << 2) | mipbits);
                  MemoryUtil.memPutByte(base + 6L, flags);
                  updateSectionBounds(min, max, base);
               }

               offset += part.vertexCount() / 4;
            }
         }

         outOffsets[i] = (short) (offset - poff);
      }

      if (offset * 4 * formatSize != output.getLength()) {
         throw new IllegalStateException();
      }
   }

   private static float decodePosition(short v) {
      return (float) Short.toUnsignedInt(v) * 4.8828125E-4F - 8.0F;
   }

   private static void updateSectionBounds(Vector3i min, Vector3i max, long vertex) {
      float x = decodePosition(MemoryUtil.memGetShort(vertex));
      float y = decodePosition(MemoryUtil.memGetShort(vertex + 2L));
      float z = decodePosition(MemoryUtil.memGetShort(vertex + 4L));
      updateSectionBounds(min, max, x, y, z);
   }

   private static void updateSectionBounds(Vector3i min, Vector3i max, float x, float y, float z) {
      min.x = (int) Math.min(min.x, Math.floor(x));
      min.y = (int) Math.min(min.y, Math.floor(y));
      min.z = (int) Math.min(min.z, Math.floor(z));
      max.x = (int) Math.max(max.x, Math.ceil(x));
      max.y = (int) Math.max(max.y, Math.ceil(y));
      max.z = (int) Math.max(max.z, Math.ceil(z));
   }
}
