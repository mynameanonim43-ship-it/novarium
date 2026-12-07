package me.cortex.nvidium.managers;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import me.cortex.nvidium.Nvidium;
import me.cortex.nvidium.NvidiumWorldRenderer;
import me.cortex.nvidium.gl.RenderDevice;
import me.cortex.nvidium.sodiumCompat.INvidiumWorldRendererGetter;
import me.cortex.nvidium.sodiumCompat.IRepackagedResult;
import me.cortex.nvidium.sodiumCompat.RepackagedSectionOutput;
import me.cortex.nvidium.util.BufferArena;
import me.cortex.nvidium.util.UploadingBufferStream;
import me.jellysquid.mods.sodium.client.render.SodiumWorldRenderer;
import me.jellysquid.mods.sodium.client.render.chunk.RenderSection;
import me.jellysquid.mods.sodium.client.render.chunk.compile.ChunkBuildOutput;
import net.minecraft.core.SectionPos;
import org.joml.Vector3i;
import org.joml.Vector4i;
import org.lwjgl.system.MemoryUtil;

public class SectionManager {
   public static final int SECTION_SIZE = 32;
   private final RegionManager regionManager;
   private final Long2IntOpenHashMap section2id = new Long2IntOpenHashMap();
   private final Long2IntOpenHashMap section2terrain = new Long2IntOpenHashMap();
   public final UploadingBufferStream uploadStream;
   public final BufferArena terrainAreana;
   private final RenderDevice device;
   private final LongSet hiddenSectionKeys = new LongOpenHashSet();

   public SectionManager(
         RenderDevice device,
         long fallbackMemorySize,
         UploadingBufferStream uploadStream,
         int quadVertexSize,
         NvidiumWorldRenderer worldRenderer
   ) {
      int maxRegions = 50000;
      this.device = device;
      this.uploadStream = uploadStream;
      this.terrainAreana = new BufferArena(device, fallbackMemorySize, quadVertexSize);
      this.regionManager = new RegionManager(device, maxRegions, maxRegions * 200, uploadStream, worldRenderer::enqueueRegionSort);
      this.section2id.defaultReturnValue(-1);
      this.section2terrain.defaultReturnValue(-1);
   }

   public void uploadChunkBuildResult(ChunkBuildOutput result) {
      RepackagedSectionOutput output = ((IRepackagedResult) result).getOutput();
      RenderSection section = result.render;
      long sectionKey = SectionPos.asLong(section.getChunkX(), section.getChunkY(), section.getChunkZ());
      if (output != null && output.quads() != 0) {
         int terrainAddress = this.section2terrain.get(sectionKey);
         if (terrainAddress != -1 && !this.terrainAreana.canReuse(terrainAddress, output.quads())) {
            this.section2terrain.remove(sectionKey);
            this.terrainAreana.free(terrainAddress);
            terrainAddress = -1;
         }

         if (terrainAddress == -1) {
            terrainAddress = this.terrainAreana.allocQuads(output.quads());
         }

         if ((long) terrainAddress == -1L) {
            Nvidium.LOGGER.error(
                  "Terrain arena critically out of memory, expect issues with chunks!!  quad_used: "
                        + this.terrainAreana.getUsedMB()
                        + " physically used: "
                        + this.terrainAreana.getMemoryUsed()
                        + " limit: "
                        + ((INvidiumWorldRendererGetter) SodiumWorldRenderer.instance()).getRenderer().getMaxGeometryMemory()
            );
            this.deleteSection(sectionKey);
         } else {
            this.section2terrain.put(sectionKey, terrainAddress);
            long geometryUpload = this.terrainAreana.upload(this.uploadStream, terrainAddress);
            MemoryUtil.memCopy(MemoryUtil.memAddress(output.geometry().getDirectBuffer()), geometryUpload, (long) output.geometry().getLength());
            int sectionIdx = this.section2id.computeIfAbsent(
                  sectionKey,
                  key -> this.regionManager.allocateSection(SectionPos.x(key), SectionPos.y(key), SectionPos.z(key))
            );
            long metadata = this.regionManager.setSectionData(sectionIdx);
            boolean hideSectionSet = this.hiddenSectionKeys.contains(sectionKey);
            Vector3i min = output.min();
            Vector3i size = output.size();
            int px = section.getChunkX() << 8 | size.x << 4 | min.x;
            int py = (section.getChunkY() & 511) << 8 | size.y << 4 | min.y | (hideSectionSet ? 131072 : 0) | this.regionManager.getSectionRefId(sectionIdx) << 18;
            int pz = section.getChunkZ() << 8 | size.z << 4 | min.z;
            (new Vector4i(px, py, pz, terrainAddress)).getToAddress(metadata);
            metadata += 16L;

            for (int i = 0; i < 4; ++i) {
               int geo = Short.toUnsignedInt(output.offsets()[i * 2]) | Short.toUnsignedInt(output.offsets()[i * 2 + 1]) << 16;
               MemoryUtil.memPutInt(metadata, geo);
               metadata += 4L;
            }
         }
      } else {
         this.deleteSection(sectionKey);
      }
   }

   public void setHideBit(int x, int y, int z, boolean hide) {
      long sectionKey = SectionPos.asLong(x, y, z);
      if (hide) {
         if (!this.hiddenSectionKeys.add(sectionKey)) {
            return;
         }
      } else if (!this.hiddenSectionKeys.remove(sectionKey)) {
         return;
      }

      int sectionId = this.section2id.get(sectionKey);
      if (sectionId != -1) {
         long metadata = this.regionManager.setSectionData(sectionId);
         MemoryUtil.memPutInt(metadata + 4L, MemoryUtil.memGetInt(metadata + 4L) & -131073 | (hide ? 1 : 0) << 17);
      }
   }

   public void deleteSection(RenderSection section) {
      this.deleteSection(SectionPos.asLong(section.getChunkX(), section.getChunkY(), section.getChunkZ()));
   }

   private void deleteSection(long sectionKey) {
      int sectionIdx = this.section2id.remove(sectionKey);
      if (sectionIdx != -1) {
         int terrainIndex = this.section2terrain.remove(sectionKey);
         if (terrainIndex != -1) {
            this.terrainAreana.free(terrainIndex);
         }

         this.regionManager.removeSection(sectionIdx);
      }
   }

   public void destroy() {
      this.regionManager.destroy();
      this.terrainAreana.delete();
   }

   public void commitChanges() {
      this.regionManager.commitChanges();
   }

   public RegionManager getRegionManager() {
      return this.regionManager;
   }

   public void removeRegionById(int regionId) {
      if (this.regionManager.regionExists(regionId)) {
         long rk = this.regionManager.regionIdToKey(regionId);
         int x = SectionPos.x(rk) << 3;
         int y = SectionPos.y(rk) << 2;
         int z = SectionPos.z(rk) << 3;

         for (int sx = x; sx < x + 8; ++sx) {
            for (int sy = y; sy < y + 4; ++sy) {
               for (int sz = z; sz < z + 8; ++sz) {
                  this.deleteSection(SectionPos.asLong(sx, sy, sz));
               }
            }
         }
      }
   }
}
