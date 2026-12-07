package me.cortex.nvidium;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import it.unimi.dsi.fastutil.ints.IntAVLTreeSet;
import it.unimi.dsi.fastutil.ints.IntBidirectionalIterator;
import it.unimi.dsi.fastutil.ints.IntIterator;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.ints.IntSortedSet;
import java.util.BitSet;
import java.util.List;
import me.cortex.nvidium.config.StatisticsLoggingLevel;
import me.cortex.nvidium.config.TranslucencySortingLevel;
import me.cortex.nvidium.gl.RenderDevice;
import me.cortex.nvidium.gl.buffers.IDeviceMappedBuffer;
import me.cortex.nvidium.gl.buffers.PersistentSparseAddressableBuffer;
import me.cortex.nvidium.managers.RegionManager;
import me.cortex.nvidium.managers.RegionVisibilityTracker;
import me.cortex.nvidium.managers.SectionManager;
import me.cortex.nvidium.shaders.AtmosphereManager;
import me.cortex.nvidium.renderers.PrimaryTerrainRasterizer;
import me.cortex.nvidium.renderers.RegionRasterizer;
import me.cortex.nvidium.renderers.SectionRasterizer;
import me.cortex.nvidium.renderers.SortRegionSectionPhase;
import me.cortex.nvidium.renderers.TemporalTerrainRasterizer;
import me.cortex.nvidium.renderers.TranslucentTerrainRasterizer;
import me.cortex.nvidium.util.DownloadTaskStream;
import me.cortex.nvidium.util.TickableManager;
import me.cortex.nvidium.util.UploadingBufferStream;
import me.jellysquid.mods.sodium.client.SodiumClientMod;
import me.jellysquid.mods.sodium.client.render.chunk.ChunkRenderMatrices;
import me.jellysquid.mods.sodium.client.render.viewport.Viewport;
import net.minecraft.client.Minecraft;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector3i;
import org.joml.Vector4f;
import org.joml.Vector4i;
import org.lwjgl.opengl.ARBDirectStateAccess;
import org.lwjgl.opengl.GL42;
import org.lwjgl.opengl.NVVertexBufferUnifiedMemory;
import org.lwjgl.system.MemoryUtil;

public class RenderPipeline {
   public static final int GL_DRAW_INDIRECT_UNIFIED_NV = 36672;
   public static final int GL_DRAW_INDIRECT_ADDRESS_NV = 36673;
   private final RenderDevice device;
   private final UploadingBufferStream uploadStream;
   private final DownloadTaskStream downloadStream;
   private final SectionManager sectionManager;
   public final RegionVisibilityTracker regionVisibilityTracking;
   private PrimaryTerrainRasterizer terrainRasterizer;
   private RegionRasterizer regionRasterizer;
   private SectionRasterizer sectionRasterizer;
   private TemporalTerrainRasterizer temporalRasterizer;
   private TranslucentTerrainRasterizer translucencyTerrainRasterizer;
   private SortRegionSectionPhase regionSectionSorter;
   private final IDeviceMappedBuffer sceneUniform;
   private static final int SCENE_SIZE = (int) PersistentSparseAddressableBuffer.alignUp(299L, 2L);
   private final IDeviceMappedBuffer regionVisibility;
   private final IDeviceMappedBuffer sectionVisibility;
   private final IDeviceMappedBuffer terrainCommandBuffer;
   private final IDeviceMappedBuffer translucencyCommandBuffer;
   private final IDeviceMappedBuffer regionSortingList;
   private final IDeviceMappedBuffer statisticsBuffer;
   private final IDeviceMappedBuffer transformationArray;
   private final IDeviceMappedBuffer originOffsetArray;
   private final BitSet regionVisibilityTracker;
   private final IntSet regionsToSort = new IntOpenHashSet();
   private final RenderPipeline.Statistics stats;
   private int prevRegionCount;
   private int frameId;
   private boolean compiledForFog = false;

   public RenderPipeline(RenderDevice device, UploadingBufferStream uploadStream, DownloadTaskStream downloadStream, SectionManager sectionManager) {
      this.device = device;
      this.uploadStream = uploadStream;
      this.downloadStream = downloadStream;
      this.sectionManager = sectionManager;
      this.compiledForFog = Nvidium.config.render_fog;
      this.terrainRasterizer = new PrimaryTerrainRasterizer();
      this.regionRasterizer = new RegionRasterizer();
      this.sectionRasterizer = new SectionRasterizer();
      this.temporalRasterizer = new TemporalTerrainRasterizer();
      this.translucencyTerrainRasterizer = new TranslucentTerrainRasterizer();
      this.regionSectionSorter = new SortRegionSectionPhase();
      int maxRegions = sectionManager.getRegionManager().maxRegions();
      this.sceneUniform = device.createDeviceOnlyMappedBuffer((long) SCENE_SIZE + (long) maxRegions * 2L);
      this.regionVisibility = device.createDeviceOnlyMappedBuffer((long) maxRegions);
      this.sectionVisibility = device.createDeviceOnlyMappedBuffer((long) maxRegions * 256L);
      this.terrainCommandBuffer = device.createDeviceOnlyMappedBuffer((long) maxRegions * 8L);
      this.translucencyCommandBuffer = device.createDeviceOnlyMappedBuffer((long) maxRegions * 8L);
      this.regionSortingList = device.createDeviceOnlyMappedBuffer((long) maxRegions * 2L);
      this.transformationArray = device.createDeviceOnlyMappedBuffer(65536L);
      this.originOffsetArray = device.createDeviceOnlyMappedBuffer(8192L);
      this.regionVisibilityTracker = new BitSet(maxRegions);
      this.regionVisibilityTracking = new RegionVisibilityTracker(downloadStream, maxRegions);
      this.statisticsBuffer = device.createDeviceOnlyMappedBuffer(16L);
      this.stats = new RenderPipeline.Statistics();
      long ptr = this.uploadStream.upload(this.transformationArray, 0L, 65536L);
      Matrix4f identity = (new Matrix4f()).identity();

      for (int i = 0; i < 1024; ++i) {
         identity.getToAddress(ptr);
         ptr += 64L;
      }

      ARBDirectStateAccess.nglClearNamedBufferData(this.originOffsetArray.getId(), 33330, 36244, 5121, 0L);
   }

   public void setTransformation(int id, Matrix4fc transform) {
      if (id >= 0 && id < 1024) {
         long ptr = this.uploadStream.upload(this.transformationArray, (long) (id * 64), 64L);
         transform.getToAddress(ptr);
      } else {
         throw new IllegalArgumentException("Id out of bounds: " + id);
      }
   }

   public void setOrigin(int id, int x, int y, int z) {
      if (id >= 0 && id < 1024) {
         long ptr = this.uploadStream.upload(this.originOffsetArray, (long) (id * 8), 8L);
         long pos = 0L;
         pos |= (long) (x & 33554431);
         pos |= (long) (z & 33554431) << 25;
         pos |= (long) (y & 16383) << 50;
         MemoryUtil.memPutLong(ptr, pos);
      } else {
         throw new IllegalArgumentException("Id out of bounds: " + id);
      }
   }

   public void renderFrame(Viewport frustum, ChunkRenderMatrices crm, double px, double py, double pz) {
      if (this.sectionManager.getRegionManager().regionCount() != 0) {
         Vector3i blockPos = new Vector3i((int) Math.floor(px), (int) Math.floor(py), (int) Math.floor(pz));
         Vector3i chunkPos = new Vector3i(blockPos.x >> 4, blockPos.y >> 4, blockPos.z >> 4);
         int screenWidth = Minecraft.getInstance().getWindow().getWidth();
         int screenHeight = Minecraft.getInstance().getWindow().getHeight();
         int visibleRegions = 0;
         RegionManager regionManager = this.sectionManager.getRegionManager();
         IntSortedSet regions = new IntAVLTreeSet();

         for (int i = 0; i < regionManager.maxRegionIndex(); ++i) {
            if (regionManager.regionExists(i)) {
               if (Nvidium.config.region_keep_distance != 256
                     && Nvidium.config.region_keep_distance != 32
                     && !regionManager.withinSquare(Nvidium.config.region_keep_distance + 4, i, chunkPos.x, chunkPos.y, chunkPos.z)) {
                  this.removeRegion(i);
               } else if (regionManager.isRegionVisible(frustum, i)) {
                  regions.add(regionManager.distance(i, chunkPos.x, chunkPos.y, chunkPos.z) << 16 | i);
                  ++visibleRegions;
                  this.regionVisibilityTracker.set(i);
                  if (regionManager.isRegionInACameraAxis(i, px, py, pz)) {
                     this.regionsToSort.add(i);
                  }
               } else {
                  if (this.regionVisibilityTracker.get(i) && Nvidium.config.enable_temporal_coherence) {
                     ARBDirectStateAccess.nglClearNamedBufferSubData(this.sectionVisibility.getId(), 33330, (long) i << 8, 255L, 36244, 5121, 0L);
                  }

                  this.regionVisibilityTracker.clear(i);
               }
            }
         }

         short[] regionMap = new short[regions.size()];
         if (visibleRegions != 0) {
            long addr = this.uploadStream.upload(this.sceneUniform, (long) SCENE_SIZE, (long) (visibleRegions * 2));
            int j = 0;

            for (IntBidirectionalIterator iterator = regions.iterator(); iterator.hasNext(); ++j) {
               int region = iterator.nextInt();
               regionMap[j] = (short) region;
               MemoryUtil.memPutShort(addr + ((long) j << 1), (short) region);
            }

            if (Nvidium.config.statistics_level != StatisticsLoggingLevel.NONE) {
               this.stats.frustumCount = regions.size();
            }

            Vector3f delta = new Vector3f(
                  (float) (px - (double) (chunkPos.x << 4)),
                  (float) (py - (double) (chunkPos.y << 4)),
                  (float) (pz - (double) (chunkPos.z << 4))
            );
            delta.negate();
            addr = this.uploadStream.upload(this.sceneUniform, 0L, (long) SCENE_SIZE);
            (new Matrix4f(crm.projection())).mul(crm.modelView()).translate(delta).getToAddress(addr);
            addr += 64L;
            if (this.compiledForFog) {
               (new Matrix4f(crm.projection())).mul(crm.modelView()).invert().getToAddress(addr);
               addr += 64L;
            }

            (new Vector4i(chunkPos.x, chunkPos.y, chunkPos.z, 0)).getToAddress(addr);
            addr += 16L;
            (new Vector4f(delta, 0.0F)).getToAddress(addr);
            addr += 16L;
            (new Vector4f(RenderSystem.getShaderFogColor())).getToAddress(addr);
            addr += 16L;
            MemoryUtil.memPutLong(addr, this.sceneUniform.getDeviceAddress() + (long) SCENE_SIZE);
            addr += 8L;
            MemoryUtil.memPutLong(addr, this.sectionManager.getRegionManager().getRegionBufferAddress());
            addr += 8L;
            MemoryUtil.memPutLong(addr, this.sectionManager.getRegionManager().getSectionBufferAddress());
            addr += 8L;
            MemoryUtil.memPutLong(addr, this.regionVisibility.getDeviceAddress());
            addr += 8L;
            MemoryUtil.memPutLong(addr, this.sectionVisibility.getDeviceAddress());
            addr += 8L;
            MemoryUtil.memPutLong(addr, this.terrainCommandBuffer.getDeviceAddress());
            addr += 8L;
            MemoryUtil.memPutLong(addr, this.translucencyCommandBuffer.getDeviceAddress());
            addr += 8L;
            MemoryUtil.memPutLong(addr, this.regionSortingList.getDeviceAddress());
            addr += 8L;
            MemoryUtil.memPutLong(addr, this.sectionManager.terrainAreana.buffer.getDeviceAddress());
            addr += 8L;
            MemoryUtil.memPutLong(addr, this.transformationArray.getDeviceAddress());
            addr += 8L;
            MemoryUtil.memPutLong(addr, this.originOffsetArray.getDeviceAddress());
            addr += 8L;
            MemoryUtil.memPutLong(addr, this.statisticsBuffer == null ? 0L : this.statisticsBuffer.getDeviceAddress());
            addr += 8L;
            MemoryUtil.memPutFloat(addr, (float) screenWidth / 2.0F);
            addr += 4L;
            MemoryUtil.memPutFloat(addr, (float) screenHeight / 2.0F);
            addr += 4L;
            MemoryUtil.memPutFloat(addr, RenderSystem.getShaderFogStart());
            addr += 4L;
            MemoryUtil.memPutFloat(addr, RenderSystem.getShaderFogEnd());
            addr += 4L;
            MemoryUtil.memPutInt(addr, RenderSystem.getShaderFogShape().getIndex());
            addr += 4L;
            int flags = 0;
            flags |= SodiumClientMod.options().performance.useBlockFaceCulling ? 1 : 0;
            MemoryUtil.memPutInt(addr, flags);
            addr += 4L;
            MemoryUtil.memPutShort(addr, (short) visibleRegions);
            addr += 2L;
            MemoryUtil.memPutByte(addr, (byte) (this.frameId++));
            if (Nvidium.config.translucency_sorting_level == TranslucencySortingLevel.NONE) {
               this.regionsToSort.clear();
            }

            int regionSortSize = this.regionsToSort.size();
            if (regionSortSize != 0) {
               addr = this.uploadStream.upload(this.regionSortingList, 0L, (long) (regionSortSize * 2));

               for (IntIterator iterator = this.regionsToSort.iterator(); iterator.hasNext(); addr += 2L) {
                  int regionId = iterator.nextInt();
                  MemoryUtil.memPutShort(addr, (short) regionId);
               }

               this.regionsToSort.clear();
            }

            this.sectionManager.commitChanges();
            this.uploadStream.commit();
            TickableManager.TickAll();
            if (Nvidium.config.enable_reimagined_shaders) {
               AtmosphereManager.getInstance().updateFrame(crm.projection(), crm.modelView(), px, py, pz, Minecraft.getInstance().getFrameTime(), -1L);
            }
            GL42.glEnableClientState(37742);
            GL42.glEnableClientState(36638);
            GL42.glEnableClientState(36639);
            GL42.glEnableClientState(36672);
            NVVertexBufferUnifiedMemory.glBufferAddressRangeNV(37743, 0, this.sceneUniform.getDeviceAddress(), (long) SCENE_SIZE);
            if (Nvidium.config.enable_reimagined_shaders) {
               AtmosphereManager.getInstance().bindUnified(1);
            }
            if (this.prevRegionCount != 0) {
               GL42.glEnable(2929);
               this.terrainRasterizer.raster(this.prevRegionCount, this.terrainCommandBuffer.getDeviceAddress());
               GL42.glMemoryBarrier(1024);
            }

            GL42.glEnable(2929);
            GL42.glDepthFunc(515);
            GL42.glDepthMask(false);
            GL42.glColorMask(false, false, false, false);
            GL42.glEnable(37759);
            this.regionRasterizer.raster(visibleRegions);
            GL42.glMemoryBarrier(8192);
            this.sectionRasterizer.raster(visibleRegions);
            GL42.glDisable(37759);
            GL42.glDepthMask(true);
            GL42.glColorMask(true, true, true, true);
            GL42.glMemoryBarrier(8192);
            this.prevRegionCount = visibleRegions;
            if (Nvidium.config.enable_temporal_coherence) {
               GL42.glMemoryBarrier(64);
               this.temporalRasterizer.raster(visibleRegions, this.terrainCommandBuffer.getDeviceAddress());
            }

            GL42.glDepthMask(false);
            GL42.glColorMask(false, false, false, false);
            GL42.glEnable(37759);
            this.regionVisibilityTracking.computeVisibility(visibleRegions, this.regionVisibility, regionMap);
            GL42.glDisable(37759);
            GL42.glDepthMask(true);
            GL42.glColorMask(true, true, true, true);
            if (regionSortSize != 0) {
               GL42.glMemoryBarrier(8192);
               this.regionSectionSorter.dispatch(regionSortSize);
               GL42.glMemoryBarrier(8192);
            }

            GL42.glDisableClientState(37742);
            GL42.glDisableClientState(36638);
            GL42.glDisableClientState(36639);
            GL42.glDisableClientState(36672);
            GL42.glDepthFunc(515);
            GL42.glDisable(2929);
         }
      }
   }

   void enqueueRegionSort(int regionId) {
      this.regionsToSort.add(regionId);
   }

   private void removeRegion(int id) {
      this.sectionManager.removeRegionById(id);
      this.regionVisibilityTracking.resetRegion(id);
   }

   public void removeARegion() {
      this.removeRegion(this.regionVisibilityTracking.findMostLikelyLeastSeenRegion(this.sectionManager.getRegionManager().maxRegionIndex()));
   }

   public void renderTranslucent() {
      GL42.glEnableClientState(37742);
      GL42.glEnableClientState(36638);
      GL42.glEnableClientState(36639);
      GL42.glEnableClientState(36672);
      NVVertexBufferUnifiedMemory.glBufferAddressRangeNV(37743, 0, this.sceneUniform.getDeviceAddress(), (long) SCENE_SIZE);
      if (Nvidium.config.enable_reimagined_shaders) {
         AtmosphereManager.getInstance().bindUnified(1);
      }
      GL42.glEnable(2929);
      RenderSystem.enableBlend();
      RenderSystem.blendFuncSeparate(
            GlStateManager.SourceFactor.SRC_ALPHA,
            GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
            GlStateManager.SourceFactor.ONE,
            GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA
      );
      this.translucencyTerrainRasterizer.raster(this.prevRegionCount, this.translucencyCommandBuffer.getDeviceAddress());
      RenderSystem.disableBlend();
      RenderSystem.defaultBlendFunc();
      GL42.glDisable(2929);
      GL42.glDisableClientState(37742);
      GL42.glDisableClientState(36638);
      GL42.glDisableClientState(36639);
      GL42.glDisableClientState(36672);
      if (Nvidium.config.statistics_level.ordinal() > StatisticsLoggingLevel.FRUSTUM.ordinal()) {
         this.downloadStream.download(this.statisticsBuffer, 0L, 16, addr -> {
            this.stats.regionCount = MemoryUtil.memGetInt(addr);
            this.stats.sectionCount = MemoryUtil.memGetInt(addr + 4L);
            this.stats.quadCount = MemoryUtil.memGetInt(addr + 8L);
         });
      }

      if (Nvidium.config.statistics_level.ordinal() > StatisticsLoggingLevel.FRUSTUM.ordinal()) {
         long addr = this.uploadStream.upload(this.statisticsBuffer, 0L, 16L);
         MemoryUtil.memSet(addr, 0, 16L);
      }
   }

   public void delete() {
      this.regionVisibilityTracking.delete();
      this.sceneUniform.delete();
      this.regionVisibility.delete();
      this.sectionVisibility.delete();
      this.terrainCommandBuffer.delete();
      this.translucencyCommandBuffer.delete();
      this.regionSortingList.delete();
      this.terrainRasterizer.delete();
      this.regionRasterizer.delete();
      this.sectionRasterizer.delete();
      this.temporalRasterizer.delete();
      this.translucencyTerrainRasterizer.delete();
      this.regionSectionSorter.delete();
      this.transformationArray.delete();
      this.originOffsetArray.delete();
      if (this.statisticsBuffer != null) {
         this.statisticsBuffer.delete();
      }
   }

   public void addDebugInfo(List<String> info) {
      if (Nvidium.config.statistics_level != StatisticsLoggingLevel.NONE) {
         StringBuilder builder = new StringBuilder();
         builder.append("Statistics: ");
         if (Nvidium.config.statistics_level.ordinal() >= StatisticsLoggingLevel.FRUSTUM.ordinal()) {
            builder.append("F: ").append(this.stats.frustumCount);
         }

         if (Nvidium.config.statistics_level.ordinal() >= StatisticsLoggingLevel.REGIONS.ordinal()) {
            builder.append(", R: ").append(this.stats.regionCount);
         }

         if (Nvidium.config.statistics_level.ordinal() >= StatisticsLoggingLevel.SECTIONS.ordinal()) {
            builder.append(", S: ").append(this.stats.sectionCount);
         }

         if (Nvidium.config.statistics_level.ordinal() >= StatisticsLoggingLevel.QUADS.ordinal()) {
            builder.append(", Q: ").append(this.stats.quadCount);
         }

         info.addAll(List.of(builder.toString().split("\n")));
      }
   }

   public void reloadShaders() {
      this.compiledForFog = Nvidium.config.render_fog;
      this.terrainRasterizer.delete();
      this.regionRasterizer.delete();
      this.sectionRasterizer.delete();
      this.temporalRasterizer.delete();
      this.translucencyTerrainRasterizer.delete();
      this.regionSectionSorter.delete();
      this.terrainRasterizer = new PrimaryTerrainRasterizer();
      this.regionRasterizer = new RegionRasterizer();
      this.sectionRasterizer = new SectionRasterizer();
      this.temporalRasterizer = new TemporalTerrainRasterizer();
      this.translucencyTerrainRasterizer = new TranslucentTerrainRasterizer();
      this.regionSectionSorter = new SortRegionSectionPhase();
   }

   private static final class Statistics {
      public int frustumCount;
      public int regionCount;
      public int sectionCount;
      public int quadCount;
   }
}
