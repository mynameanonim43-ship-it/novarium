package me.cortex.nvidium.managers;

import com.mojang.blaze3d.systems.RenderSystem;
import it.unimi.dsi.fastutil.longs.Long2ReferenceMap;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicReference;
import me.cortex.nvidium.sodiumCompat.IRenderSectionExtension;
import me.jellysquid.mods.sodium.client.SodiumClientMod;
import me.jellysquid.mods.sodium.client.render.chunk.ChunkUpdateType;
import me.jellysquid.mods.sodium.client.render.chunk.RenderSection;
import me.jellysquid.mods.sodium.client.render.chunk.occlusion.OcclusionCuller;
import me.jellysquid.mods.sodium.client.render.viewport.Viewport;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public class AsyncOcclusionTracker {
   private final OcclusionCuller occlusionCuller;
   private final Thread cullThread;
   private final Level world;
   private volatile boolean running = true;
   private volatile int frame = 0;
   private volatile Viewport viewport = null;
   private final Semaphore framesAhead = new Semaphore(0);
   private final AtomicReference<List<RenderSection>> atomicBfsResult = new AtomicReference<>();
   private final AtomicReference<List<RenderSection>> blockEntitySectionsRef = new AtomicReference<>(new ArrayList<>());
   private final AtomicReference<TextureAtlasSprite[]> visibleAnimatedSpritesRef = new AtomicReference<>();
   private final Map<ChunkUpdateType, ArrayDeque<RenderSection>> outputRebuildQueue;
   private final float renderDistance;
   private volatile long iterationTimeMillis;
   private volatile boolean shouldUseOcclusionCulling = true;
   private volatile int chunkVisibilityCount = 0;

   public AsyncOcclusionTracker(
         int renderDistance,
         Long2ReferenceMap<RenderSection> sections,
         Level world,
         Map<ChunkUpdateType, ArrayDeque<RenderSection>> outputRebuildQueue
   ) {
      this.occlusionCuller = new OcclusionCuller(sections, world);
      this.cullThread = new Thread(this::run);
      this.cullThread.setName("Cull thread");
      this.cullThread.setPriority(10);
      this.cullThread.start();
      this.renderDistance = (float) renderDistance * 16.0F;
      this.outputRebuildQueue = outputRebuildQueue;
      this.world = world;
   }

   private void run() {
      while (this.running) {
         this.framesAhead.acquireUninterruptibly();
         if (!this.running) {
            break;
         }

         long startTime = System.currentTimeMillis();
         boolean animateVisibleOnly = SodiumClientMod.options().performance.animateOnlyVisibleTextures;
         List<RenderSection> rebuildQueue = new ArrayList<>();
         List<RenderSection> blockEntitySections = new ArrayList<>();
         Set<TextureAtlasSprite> animatedSpriteSet = animateVisibleOnly ? new HashSet<>() : null;
         int[] visibleGeometryCounter = new int[1];
         OcclusionCuller.Visitor visitor = (section, visible) -> {
            if (section.getPendingUpdate() != null
                  && section.getBuildCancellationToken() == null
                  && !((IRenderSectionExtension) section).isSubmittedRebuild()
                  && !((IRenderSectionExtension) section).isSeen()) {
               ((IRenderSectionExtension) section).isSeen(true);
               rebuildQueue.add(section);
            }

            if (visible) {
               if ((section.getFlags() & 1) != 0) {
                  visibleGeometryCounter[0]++;
               }

               if ((section.getFlags() & 2) != 0 && section.getPosition().closerThan(this.viewport.getChunkCoord(), 33.0D)) {
                  blockEntitySections.add(section);
               }

               if (animateVisibleOnly && (section.getFlags() & 4) != 0 && section.getPosition().closerThan(this.viewport.getChunkCoord(), 33.0D)) {
                  TextureAtlasSprite[] sprites = section.getAnimatedSprites();
                  if (sprites != null) {
                     animatedSpriteSet.addAll(List.of(sprites));
                  }
               }
            }
         };
         ++this.frame;
         float searchDistance = this.getSearchDistance();
         boolean useOcclusionCulling = this.shouldUseOcclusionCulling;

         try {
            this.occlusionCuller.findVisible(visitor, this.viewport, searchDistance, useOcclusionCulling, this.frame);
         } catch (Throwable throwable) {
            System.err.println("Error doing traversal");
            throwable.printStackTrace();
         }

         if (!rebuildQueue.isEmpty()) {
            List<RenderSection> previousQueue = this.atomicBfsResult.getAndSet(rebuildQueue);
            if (previousQueue != null) {
               for (RenderSection section : previousQueue) {
                  if (!section.isDisposed()) {
                     ((IRenderSectionExtension) section).isSeen(false);
                  }
               }
            }
         }

         this.chunkVisibilityCount = visibleGeometryCounter[0];
         this.blockEntitySectionsRef.set(blockEntitySections);
         this.visibleAnimatedSpritesRef.set(animatedSpriteSet == null ? null : animatedSpriteSet.toArray(new TextureAtlasSprite[0]));
         this.iterationTimeMillis = System.currentTimeMillis() - startTime;
      }
   }

   public final void update(Viewport viewport, Camera camera, boolean spectator) {
      this.shouldUseOcclusionCulling = this.shouldUseOcclusionCulling(camera, spectator);
      this.viewport = viewport;
      if (this.framesAhead.availablePermits() < 5) {
         this.framesAhead.release();
      }

      List<RenderSection> bfsResult = this.atomicBfsResult.getAndSet(null);
      if (bfsResult != null) {
         for (RenderSection section : bfsResult) {
            if (!section.isDisposed()) {
               ChunkUpdateType updateType = section.getPendingUpdate();
               if (updateType != null && section.getBuildCancellationToken() == null) {
                  ArrayDeque<RenderSection> queue = this.outputRebuildQueue.get(updateType);
                  if (queue.size() < updateType.getMaximumQueueSize()) {
                     ((IRenderSectionExtension) section).isSubmittedRebuild(true);
                     queue.add(section);
                  }
               }

               ((IRenderSectionExtension) section).isSeen(false);
            }
         }
      }
   }

   public void delete() {
      this.running = false;
      this.framesAhead.release(1000);

      try {
         this.cullThread.join();
      } catch (InterruptedException interruptedexception) {
         interruptedexception.printStackTrace();
      }
   }

   private float getSearchDistance() {
      return this.renderDistance;
   }

   private float getSearchDistance2() {
      float distance;
      if (SodiumClientMod.options().performance.useFogOcclusion) {
         distance = this.getEffectiveRenderDistance();
      } else {
         distance = this.getRenderDistance();
      }

      return distance;
   }

   private boolean shouldUseOcclusionCulling(Camera camera, boolean spectator) {
      BlockPos origin = camera.getBlockPosition();
      boolean useOcclusionCulling;
      if (spectator && this.world.getBlockState(origin).isSolidRender(this.world, origin)) {
         useOcclusionCulling = false;
      } else {
         useOcclusionCulling = Minecraft.getInstance().smartCull;
      }

      return useOcclusionCulling;
   }

   private float getEffectiveRenderDistance() {
      float[] color = RenderSystem.getShaderFogColor();
      float distance = RenderSystem.getShaderFogEnd();
      float renderDistance = this.getRenderDistance();
      return !Mth.equal(color[3], 1.0F) ? renderDistance : Math.min(renderDistance, distance + 0.5F);
   }

   private float getRenderDistance() {
      return this.renderDistance;
   }

   public int getFrame() {
      return this.frame;
   }

   public List<RenderSection> getLatestSectionsWithEntities() {
      return this.blockEntitySectionsRef.get();
   }

   public @Nullable TextureAtlasSprite[] getVisibleAnimatedSprites() {
      return this.visibleAnimatedSpritesRef.get();
   }

   public long getIterationTime() {
      return this.iterationTimeMillis;
   }

   public int[] getBuildQueueSizes() {
      int[] ret = new int[this.outputRebuildQueue.size()];

      for (ChunkUpdateType type : ChunkUpdateType.values()) {
         ret[type.ordinal()] = this.outputRebuildQueue.get(type).size();
      }

      return ret;
   }

   public int getLastVisibilityCount() {
      return this.chunkVisibilityCount;
   }
}
