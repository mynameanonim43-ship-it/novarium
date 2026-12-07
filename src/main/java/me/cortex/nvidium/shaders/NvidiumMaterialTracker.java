package me.cortex.nvidium.shaders;

import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.AbstractGlassBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.HangingRootsBlock;
import net.minecraft.world.level.block.StainedGlassPaneBlock;
import net.minecraft.world.level.block.SugarCaneBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraftforge.common.Tags;

public final class NvidiumMaterialTracker {
   public static final int MAT_DEFAULT = 0;
   public static final int MAT_WATER = 1;
   public static final int MAT_LAVA = 2;
   public static final int MAT_LEAVES = 3;
   public static final int MAT_FOLIAGE = 4;
   public static final int MAT_GLOWING_ORE = 5;
   public static final int MAT_EMISSIVE = 6;
   public static final int MAT_GLASS_ICE = 7;
   public static final int MAT_MAGMA = 8;
   public static final int MAT_CRYING_OBSIDIAN = 9;
   public static final int MAT_SOUL_EMISSIVE = 10;
   public static final int MAT_OBSIDIAN = 11;
   public static final int MAT_PURPUR = 12;
   public static final int MAT_CHORUS_FLOWER = 13;
   public static final int MAT_END_PORTAL_FRAME = 14;
   public static final int MAT_DRAGON_EGG = 15;
   public static final int MAT_NETHER_PORTAL = 16;

   private static final ThreadLocal<int[]> CURRENT_MATERIAL = ThreadLocal.withInitial(() -> new int[1]);

   private NvidiumMaterialTracker() {
   }

   public static int get() {
      return CURRENT_MATERIAL.get()[0];
   }

   public static void set(int materialId) {
      CURRENT_MATERIAL.get()[0] = materialId & 31;
   }

   public static void clear() {
      CURRENT_MATERIAL.get()[0] = MAT_DEFAULT;
   }

   @SuppressWarnings("deprecation")
   public static int classifyBlock(BlockState state) {
      if (state == null || state.isAir()) {
         return MAT_DEFAULT;
      }

      Block block = state.getBlock();
      if (block == Blocks.MAGMA_BLOCK) {
         return MAT_MAGMA;
      }

      if (block == Blocks.CRYING_OBSIDIAN || block == Blocks.RESPAWN_ANCHOR) {
         return MAT_CRYING_OBSIDIAN;
      }

      if (block == Blocks.SOUL_FIRE
            || block == Blocks.SOUL_LANTERN
            || block == Blocks.SOUL_TORCH
            || block == Blocks.SOUL_WALL_TORCH
            || block == Blocks.SOUL_CAMPFIRE) {
         return MAT_SOUL_EMISSIVE;
      }

      if (state.is(Tags.Blocks.ORES)
            || state.is(Tags.Blocks.ORES_COAL)
            || state.is(BlockTags.COAL_ORES)
            || state.is(BlockTags.IRON_ORES)
            || state.is(BlockTags.GOLD_ORES)
            || state.is(BlockTags.DIAMOND_ORES)
            || state.is(BlockTags.EMERALD_ORES)
            || state.is(BlockTags.LAPIS_ORES)
            || state.is(BlockTags.REDSTONE_ORES)
            || state.is(BlockTags.COPPER_ORES)
            || block == Blocks.NETHER_QUARTZ_ORE
            || block == Blocks.NETHER_GOLD_ORE
            || block == Blocks.ANCIENT_DEBRIS
            || block == Blocks.GILDED_BLACKSTONE
            || block == Blocks.AMETHYST_CLUSTER
            || block == Blocks.LARGE_AMETHYST_BUD
            || block == Blocks.MEDIUM_AMETHYST_BUD
            || block == Blocks.SMALL_AMETHYST_BUD
            || block == Blocks.BUDDING_AMETHYST) {
         return MAT_GLOWING_ORE;
      }

      if (block == Blocks.OBSIDIAN) {
         return MAT_OBSIDIAN;
      }

      if (block == Blocks.PURPUR_BLOCK
            || block == Blocks.PURPUR_PILLAR
            || block == Blocks.PURPUR_SLAB
            || block == Blocks.PURPUR_STAIRS) {
         return MAT_PURPUR;
      }

      if (block == Blocks.CHORUS_FLOWER) {
         return MAT_CHORUS_FLOWER;
      }

      if (block == Blocks.END_PORTAL_FRAME) {
         return MAT_END_PORTAL_FRAME;
      }

      if (block == Blocks.DRAGON_EGG) {
         return MAT_DRAGON_EGG;
      }

      if (block == Blocks.NETHER_PORTAL) {
         return MAT_NETHER_PORTAL;
      }

      if (state.getLightEmission() >= 6 || block == Blocks.GLOW_LICHEN || block == Blocks.FIRE) {
         return MAT_EMISSIVE;
      }

      if (state.is(BlockTags.LEAVES)) {
         return MAT_LEAVES;
      }

      if (state.is(BlockTags.FLOWERS)
            || state.is(BlockTags.SAPLINGS)
            || state.is(BlockTags.CROPS)
            || block instanceof BushBlock
            || block instanceof DoublePlantBlock
            || block instanceof VineBlock
            || block instanceof SugarCaneBlock
            || block instanceof HangingRootsBlock
            || block == Blocks.CRIMSON_ROOTS
            || block == Blocks.WARPED_ROOTS
            || block == Blocks.NETHER_SPROUTS
            || block == Blocks.CRIMSON_FUNGUS
            || block == Blocks.WARPED_FUNGUS
            || block == Blocks.WEEPING_VINES
            || block == Blocks.WEEPING_VINES_PLANT
            || block == Blocks.TWISTING_VINES
            || block == Blocks.TWISTING_VINES_PLANT
            || block == Blocks.NETHER_WART) {
         return MAT_FOLIAGE;
      }

      if (state.is(Tags.Blocks.GLASS)
            || state.is(Tags.Blocks.GLASS_PANES)
            || state.is(Tags.Blocks.STAINED_GLASS)
            || state.is(Tags.Blocks.STAINED_GLASS_PANES)
            || block instanceof AbstractGlassBlock
            || block instanceof StainedGlassPaneBlock
            || block == Blocks.GLASS_PANE
            || block == Blocks.ICE
            || block == Blocks.PACKED_ICE
            || block == Blocks.BLUE_ICE) {
         return MAT_GLASS_ICE;
      }

      return MAT_DEFAULT;
   }

   public static int classifyFluid(FluidState state) {
      if (state == null || state.isEmpty()) {
         return MAT_DEFAULT;
      }
      if (state.is(FluidTags.WATER)) {
         return MAT_WATER;
      }
      if (state.is(FluidTags.LAVA)) {
         return MAT_LAVA;
      }
      return MAT_DEFAULT;
   }
}
