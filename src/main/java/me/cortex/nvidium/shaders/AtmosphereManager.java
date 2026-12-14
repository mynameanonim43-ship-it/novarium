package me.cortex.nvidium.shaders;

import com.mojang.blaze3d.systems.RenderSystem;
import me.cortex.nvidium.Nvidium;
import me.cortex.nvidium.config.CloudStyle;
import me.cortex.nvidium.config.SunMoonStyle;
import me.cortex.nvidium.config.WaterLavaStyle;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.TheEndGatewayBlockEntity;
import net.minecraft.world.level.block.entity.TheEndPortalBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.material.FogType;
import java.util.function.Predicate;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL12C;
import org.lwjgl.opengl.GL15C;
import org.lwjgl.opengl.GL21C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL31C;
import org.lwjgl.opengl.GL33C;
import org.lwjgl.opengl.GL44C;
import org.lwjgl.opengl.GL45C;
import org.lwjgl.opengl.NVShaderBufferLoad;
import org.lwjgl.opengl.NVVertexBufferUnifiedMemory;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.Arrays;

public final class AtmosphereManager {
   public static final int UBO_SIZE = 384;
   public static final int DIM_NONE = 0;
   public static final int DIM_OVERWORLD = 1;
   public static final int DIM_NETHER = 2;
   public static final int DIM_END = 3;
   private static final Predicate<BlockState> IS_NETHER_PORTAL = state -> state.getBlock() == Blocks.NETHER_PORTAL;
   private static final int NOISE_SIZE = 256;
   private static final AtmosphereManager INSTANCE = new AtmosphereManager();

   private boolean initialized = false;
   private int uboId = 0;
   private long uboGpuAddr = 0L;
   private int noiseTexId = 0;
   private int noiseSamplerId = 0;
   private int emptyVaoId = 0;
   private ByteBuffer stagingBuffer;

   private final Matrix4f invProj = new Matrix4f();
   private final Matrix4f invView = new Matrix4f();

   private long lastNanoTime = System.nanoTime();
   private long lastUpdateFrameId = -1L;
   private float smoothEyeSky = 1.0F;
   private float smoothInSnowy = 0.0F;
   private float smoothNightVision = 0.0F;
   private float smoothDarkness = 0.0F;
   private float smoothNetherR = 0.40F;
   private float smoothNetherG = 0.14F;
   private float smoothNetherB = 0.06F;
   private ClientLevel lastLevel = null;
   private float smoothWetness = 0.0F;
   private float frameTimeCounter = 0.0F;
   private float smoothDragonPresence = 0.0F;
   private float dragonFlash = 0.0F;
   private float flashTimer = 5.0F;
   private float dragonPosX = 0.0F;
   private float dragonPosY = 0.0F;
   private float dragonPosZ = 0.0F;
   private float dragonLightStrength = 0.0F;
   private float smoothHeldStrength = 0.0F;
   private float smoothHeldR = 1.0F;
   private float smoothHeldG = 0.56F;
   private float smoothHeldB = 0.18F;
   private float heldPosX = 0.0F;
   private float heldPosY = 0.0F;
   private float heldPosZ = 0.0F;
   private float smoothStormFlash = 0.0F;

   private final float[] portalData = new float[8];
   private float portalScanCooldown = 0.0F;
   private double lastScanX = Double.NaN;
   private double lastScanY = Double.NaN;
   private double lastScanZ = Double.NaN;
   private int lastScanDim = DIM_NONE;

   private final float[] clusterSumX = new float[10];
   private final float[] clusterSumY = new float[10];
   private final float[] clusterSumZ = new float[10];
   private final float[] clusterType = new float[10];
   private final int[] clusterCount = new int[10];

   private AtmosphereManager() {
   }

   public static AtmosphereManager getInstance() {
      return INSTANCE;
   }

   public static int getActiveDimensionId() {
      if (!Nvidium.IS_ENABLED || !Nvidium.config.enable_novarium_shaders) {
         return DIM_NONE;
      }
      Minecraft mc = Minecraft.getInstance();
      ClientLevel level = mc.level;
      if (level == null) {
         return DIM_NONE;
      }
      if (level.dimension() == Level.OVERWORLD) {
         return DIM_OVERWORLD;
      }
      if (level.dimension() == Level.NETHER && Nvidium.config.novarium_nether_shaders) {
         return DIM_NETHER;
      }
      if (level.dimension() == Level.END && Nvidium.config.novarium_end_shaders) {
         return DIM_END;
      }
      return DIM_NONE;
   }

   public static boolean isActive() {
      return getActiveDimensionId() != DIM_NONE;
   }

   public static boolean isOverworld() {
      Minecraft mc = Minecraft.getInstance();
      ClientLevel level = mc.level;
      return level != null && level.dimension() == Level.OVERWORLD;
   }

   public static boolean isActiveOverworld() {
      return getActiveDimensionId() == DIM_OVERWORLD;
   }

   public static boolean isActiveNether() {
      return getActiveDimensionId() == DIM_NETHER;
   }

   public static boolean isActiveEnd() {
      return getActiveDimensionId() == DIM_END;
   }

   public float getDragonFlash() {
      return this.dragonFlash;
   }

   /**
    * Boosts packed light block-light channel to match the player's held dynamic light for first-person hand and held items.
    */
   public int applyHeldLightFull(int packedLight) {
      if (!isActive() || this.smoothHeldStrength <= 0.02F) {
         return packedLight;
      }
      int dynBlock = Mth.clamp(Math.round(this.smoothHeldStrength * 14.0F), 0, 15);
      int curBlock = LightTexture.block(packedLight);
      if (dynBlock <= curBlock) {
         return packedLight;
      }
      int curSky = LightTexture.sky(packedLight);
      return LightTexture.pack(dynBlock, curSky);
   }

   /**
    * Boosts packed light block-light channel for an entity or particle near the active held dynamic light.
    */
   public int applyHeldLightToPacked(double wx, double wy, double wz, int packedLight) {
      if (!isActive() || this.smoothHeldStrength <= 0.02F) {
         return packedLight;
      }
      double dx = wx - (double) this.heldPosX;
      double dy = wy - (double) this.heldPosY;
      double dz = wz - (double) this.heldPosZ;
      double distSq = dx * dx + dy * dy + dz * dz;
      if (distSq >= 196.0) {
         return packedLight;
      }
      float atten = 1.0F - (float) (Math.sqrt(distSq) / 14.0);
      atten = atten * atten;
      int dynBlock = Mth.clamp(Math.round(this.smoothHeldStrength * atten * 14.0F), 0, 15);
      int curBlock = LightTexture.block(packedLight);
      if (dynBlock <= curBlock) {
         return packedLight;
      }
      int curSky = LightTexture.sky(packedLight);
      return LightTexture.pack(dynBlock, curSky);
   }

   public void ensureInitialized() {
      if (this.initialized) {
         return;
      }

      this.stagingBuffer = MemoryUtil.memAlloc(UBO_SIZE);

      this.uboId = GL45C.glCreateBuffers();
      GL45C.glNamedBufferStorage(this.uboId, UBO_SIZE, GL44C.GL_DYNAMIC_STORAGE_BIT);
      long[] addrOut = new long[1];
      NVShaderBufferLoad.glGetNamedBufferParameterui64vNV(this.uboId, NVShaderBufferLoad.GL_BUFFER_GPU_ADDRESS_NV, addrOut);
      this.uboGpuAddr = addrOut[0];
      if (this.uboGpuAddr == 0L) {
         throw new IllegalStateException("Failed to obtain GPU address for Atmosphere UBO");
      }
      NVShaderBufferLoad.glMakeNamedBufferResidentNV(this.uboId, GL15C.GL_READ_ONLY);

      this.noiseTexId = createProceduralNoiseTexture();
      this.noiseSamplerId = GL33C.glGenSamplers();
      GL33C.glSamplerParameteri(this.noiseSamplerId, GL11C.GL_TEXTURE_MIN_FILTER, GL11C.GL_LINEAR);
      GL33C.glSamplerParameteri(this.noiseSamplerId, GL11C.GL_TEXTURE_MAG_FILTER, GL11C.GL_LINEAR);
      GL33C.glSamplerParameteri(this.noiseSamplerId, GL11C.GL_TEXTURE_WRAP_S, GL11C.GL_REPEAT);
      GL33C.glSamplerParameteri(this.noiseSamplerId, GL11C.GL_TEXTURE_WRAP_T, GL11C.GL_REPEAT);

      this.emptyVaoId = GL30C.glGenVertexArrays();
      this.initialized = true;
   }

   public void updateFrame(Matrix4fc projection, Matrix4fc modelView, double px, double py, double pz, float partialTick, long frameId) {
      this.ensureInitialized();
      if (frameId >= 0L && frameId == this.lastUpdateFrameId) {
         return;
      }
      this.lastUpdateFrameId = frameId;

      Minecraft mc = Minecraft.getInstance();
      ClientLevel level = mc.level;
      if (level == null) {
         return;
      }
      if (level != this.lastLevel) {
         this.lastLevel = level;
         this.smoothWetness = 0.0F;
         this.smoothStormFlash = 0.0F;
         this.dragonLightStrength = 0.0F;
         this.smoothDragonPresence = 0.0F;
         this.portalScanCooldown = 0.0F;
         this.lastScanX = Double.NaN;
         this.lastScanY = Double.NaN;
         this.lastScanZ = Double.NaN;
         this.lastScanDim = DIM_NONE;
         Arrays.fill(this.portalData, 0.0F);
      }

      long now = System.nanoTime();
      float dt = Math.min(0.25F, Math.max(0.0F, (float) ((now - this.lastNanoTime) * 1.0E-9)));
      this.lastNanoTime = now;
      this.frameTimeCounter = (this.frameTimeCounter + dt) % 36000.0F;

      this.invProj.set(projection).invert();
      this.invView.set(modelView).invert();

      int activeDim = getActiveDimensionId();

      long rawDayTime = level.getDayTime();
      double dayTicks = (double) Math.floorMod(rawDayTime, 24000L) + (double) partialTick;
      float timeAngle = (float) ((dayTicks / 24000.0) % 1.0);
      if (timeAngle < 0.0F) {
         timeAngle += 1.0F;
      }

      float noonFactorRaw = Math.max((float) Math.sin(timeAngle * (Math.PI * 2.0)), 0.0F);
      float noonFactor = (float) Math.sqrt(noonFactorRaw);
      float nightFactor = Math.max((float) Math.sin(timeAngle * (-Math.PI * 2.0)), 0.0F);

      float overworldAngleRaw = (timeAngle - 0.25F) - (float) Math.floor(timeAngle - 0.25F);
      double overworldAngle = (overworldAngleRaw + (Math.cos(overworldAngleRaw * Math.PI) * -0.5 + 0.5 - overworldAngleRaw) / 3.0) * (Math.PI * 2.0);
      double sunPathRotRad = Math.toRadians(-40.0);
      float sx = (float) (-Math.sin(overworldAngle));
      float sy = (float) (Math.cos(overworldAngle) * Math.cos(sunPathRotRad));
      float sz = (float) (-Math.cos(overworldAngle) * Math.sin(sunPathRotRad));
      float invSunLen = 1.0F / (float) Math.sqrt(sx * sx + sy * sy + sz * sz);
      sx *= invSunLen;
      sy *= invSunLen;
      sz *= invSunLen;

      float sdotU = sy;
      float sunFactor = sdotU < 0.0F ? Mth.clamp(sdotU + 0.375F, 0.0F, 0.75F) * 1.3333334F : Mth.clamp(sdotU + 0.03125F, 0.0F, 0.0625F) * 16.0F;
      float sunVisibility = Mth.clamp(sdotU + 0.0625F, 0.0F, 0.125F) * 8.0F;
      float shadowTimeVar1 = Math.abs(sunVisibility - 0.5F) * 2.0F;
      float shadowTimeVar2 = shadowTimeVar1 * shadowTimeVar1;
      float shadowTime = shadowTimeVar2 * shadowTimeVar2;

      float lightSign = (timeAngle < 0.5325F || timeAngle > 0.9675F) ? 1.0F : -1.0F;
      float lx = sx * lightSign;
      float ly = sy * lightSign;
      float lz = sz * lightSign;

      Camera camera = mc.gameRenderer.getMainCamera();
      Vec3 camPos = camera.getPosition();
      Vec3 skyCol = level.getSkyColor(camPos, partialTick);

      float rain = Mth.clamp(level.getRainLevel(partialTick), 0.0F, 1.0F);
      float thunder = Mth.clamp(level.getThunderLevel(partialTick), 0.0F, 1.0F);
      float rainFactor = Mth.clamp(rain * 0.8F + thunder * 0.4F, 0.0F, 1.0F);
      if (activeDim == DIM_OVERWORLD) {
         if (rain > 0.1F) {
            this.smoothWetness = Math.min(1.0F, this.smoothWetness + dt * 0.12F);
         } else {
            this.smoothWetness = Math.max(0.0F, this.smoothWetness - dt / 32.0F);
         }
         if (level.getSkyFlashTime() > 0) {
            this.smoothStormFlash = Math.min(1.0F, this.smoothStormFlash + dt * 32.0F);
         } else {
            this.smoothStormFlash = Math.max(0.0F, this.smoothStormFlash - dt * 6.5F);
         }
      } else {
         this.smoothWetness = 0.0F;
         this.smoothStormFlash = 0.0F;
      }

      float targetHeldStr = 0.0F;
      float targetHeldR = 1.0F;
      float targetHeldG = 0.56F;
      float targetHeldB = 0.18F;
      this.heldPosX = (float) camPos.x;
      this.heldPosY = (float) camPos.y;
      this.heldPosZ = (float) camPos.z;
      if (mc.player != null) {
         Vec3 look = mc.player.getLookAngle();
         this.heldPosX = (float) (camPos.x + look.x * 0.45);
         this.heldPosY = (float) (camPos.y - 0.22 + look.y * 0.45);
         this.heldPosZ = (float) (camPos.z + look.z * 0.45);
         if (Nvidium.config.novarium_held_light) {
            float[] best = new float[4];
            evaluateHeldItemLight(mc.player.getMainHandItem(), best);
            float[] off = new float[4];
            evaluateHeldItemLight(mc.player.getOffhandItem(), off);
            if (off[3] > best[3]) {
               best = off;
            }
            targetHeldR = best[0];
            targetHeldG = best[1];
            targetHeldB = best[2];
            targetHeldStr = best[3];
         }
      }
      float heldAlpha = 1.0F - (float) Math.exp(-dt * 11.0);
      this.smoothHeldStrength = Mth.lerp(heldAlpha, this.smoothHeldStrength, targetHeldStr);
      if (targetHeldStr > 0.01F) {
         this.smoothHeldR = Mth.lerp(heldAlpha, this.smoothHeldR, targetHeldR);
         this.smoothHeldG = Mth.lerp(heldAlpha, this.smoothHeldG, targetHeldG);
         this.smoothHeldB = Mth.lerp(heldAlpha, this.smoothHeldB, targetHeldB);
      }
      float rainbowStrength = 0.0F;
      if (activeDim == DIM_OVERWORLD && Nvidium.config.novarium_rainbow) {
         float w = Mth.clamp(this.smoothWetness, 0.0F, 1.0F);
         float smoothW = w * w * (3.0F - 2.0F * w);
         rainbowStrength = smoothW * (1.0F - rainFactor) * sunVisibility;
      }

      BlockPos camBlockPos = BlockPos.containing(camPos);
      int skyLight = level.getBrightness(LightLayer.SKY, camBlockPos);
      float targetEyeSky = Mth.clamp((float) skyLight / 15.0F, 0.0F, 1.0F);
      float smoothAlpha = 1.0F - (float) Math.exp(-dt * 3.0);
      this.smoothEyeSky = Mth.lerp(smoothAlpha, this.smoothEyeSky, targetEyeSky);

      Holder<Biome> biomeHolder = level.getBiome(camBlockPos);
      Biome biome = biomeHolder.value();
      float targetSnowy = biome.coldEnoughToSnow(camBlockPos) ? 1.0F : 0.0F;
      this.smoothInSnowy = Mth.lerp(1.0F - (float) Math.exp(-dt * 1.5), this.smoothInSnowy, targetSnowy);

      float outColorR = (float) skyCol.x;
      float outColorG = (float) skyCol.y;
      float outColorB = (float) skyCol.z;
      if (activeDim == DIM_NETHER) {
         float targetNR;
         float targetNG;
         float targetNB;
         if (biomeHolder.is(Biomes.NETHER_WASTES)) {
            targetNR = 0.40F;
            targetNG = 0.14F;
            targetNB = 0.06F;
         } else if (biomeHolder.is(Biomes.CRIMSON_FOREST)) {
            targetNR = 0.36F;
            targetNG = 0.07F;
            targetNB = 0.05F;
         } else if (biomeHolder.is(Biomes.WARPED_FOREST)) {
            targetNR = 0.18F;
            targetNG = 0.10F;
            targetNB = 0.25F;
         } else if (biomeHolder.is(Biomes.BASALT_DELTAS)) {
            targetNR = 0.25F;
            targetNG = 0.235F;
            targetNB = 0.23F;
         } else if (biomeHolder.is(Biomes.SOUL_SAND_VALLEY)) {
            targetNR = 0.10F;
            targetNG = 0.24F;
            targetNB = 0.24F;
         } else {
            int fogPacked = biome.getFogColor();
            float fr = ((fogPacked >> 16) & 255) / 255.0F;
            float fg = ((fogPacked >> 8) & 255) / 255.0F;
            float fb = (fogPacked & 255) / 255.0F;
            float len = (float) Math.sqrt(fr * fr + fg * fg + fb * fb) + 1.0E-4F;
            targetNR = fr * 0.6F + 0.2F * (fr / len);
            targetNG = fg * 0.6F + 0.2F * (fg / len);
            targetNB = fb * 0.6F + 0.2F * (fb / len);
         }
         float netherAlpha = 1.0F - (float) Math.exp(-dt * 2.5);
         this.smoothNetherR = Mth.lerp(netherAlpha, this.smoothNetherR, targetNR);
         this.smoothNetherG = Mth.lerp(netherAlpha, this.smoothNetherG, targetNG);
         this.smoothNetherB = Mth.lerp(netherAlpha, this.smoothNetherB, targetNB);
         outColorR = this.smoothNetherR;
         outColorG = this.smoothNetherG;
         outColorB = this.smoothNetherB;
      } else if (activeDim == DIM_END) {
         float targetDragon = 0.0F;
         boolean foundDragon = false;
         for (Entity e : level.entitiesForRendering()) {
            if (e instanceof EnderDragon dragon && dragon.isAlive() && dragon.getHealth() > 0.0F) {
               double distSq = dragon.distanceToSqr(camPos.x, camPos.y, camPos.z);
               targetDragon = distSq < 260.0 * 260.0 ? 1.0F : 0.65F;
               this.dragonPosX = (float) Mth.lerp(partialTick, dragon.xo, dragon.getX());
               this.dragonPosY = (float) Mth.lerp(partialTick, dragon.yo, dragon.getY()) + 1.5F;
               this.dragonPosZ = (float) Mth.lerp(partialTick, dragon.zo, dragon.getZ());
               foundDragon = true;
               break;
            }
         }
         this.smoothDragonPresence = Mth.lerp(1.0F - (float) Math.exp(-dt * 1.2), this.smoothDragonPresence, targetDragon);
         this.flashTimer -= dt;
         if (this.flashTimer <= 0.0F) {
            boolean stormMode = this.smoothDragonPresence > 0.25F;
            this.dragonFlash = stormMode ? (0.72F + 0.28F * (float) Math.random()) : (0.28F + 0.18F * (float) Math.random());
            this.flashTimer = stormMode ? (5.0F + 6.5F * (float) Math.random()) : (16.0F + 14.0F * (float) Math.random());
         }
         this.dragonFlash *= (float) Math.exp(-dt * 5.8);
         this.dragonLightStrength = foundDragon ? (1.0F + this.dragonFlash * 0.65F) * this.smoothDragonPresence : 0.0F;

         float bhLen = (float) Math.sqrt(0.46F * 0.46F + 0.56F * 0.56F + 0.69F * 0.69F);
         sx = -0.46F / bhLen;
         sy = 0.56F / bhLen;
         sz = -0.69F / bhLen;
         lx = sx;
         ly = sy;
         lz = sz;

         outColorR = Mth.lerp(this.smoothDragonPresence, 0.085F, 0.145F);
         outColorG = Mth.lerp(this.smoothDragonPresence, 0.052F, 0.048F);
         outColorB = Mth.lerp(this.smoothDragonPresence, 0.165F, 0.190F);
         rainFactor = this.smoothDragonPresence;
         rainbowStrength = this.dragonFlash;
      } else {
         this.dragonLightStrength = 0.0F;
      }

      this.updateNearestPortals(level, camPos, dt, activeDim);

      FogType fogType = camera.getFluidInCamera();
      float eyeFluid = (fogType == FogType.WATER) ? 1.0F : (fogType == FogType.LAVA ? 2.0F : 0.0F);
      float isEyeInWater = (fogType == FogType.WATER) ? 1.0F : 0.0F;

      Entity camEntity = camera.getEntity();
      float targetNightVision = 0.0F;
      float targetDarkness = 0.0F;
      if (camEntity instanceof LivingEntity living) {
         if (living.hasEffect(MobEffects.NIGHT_VISION)) {
            targetNightVision = net.minecraft.client.renderer.GameRenderer.getNightVisionScale(living, partialTick);
         }
         if (living.hasEffect(MobEffects.DARKNESS)) {
            targetDarkness = 1.0F;
         }
      }
      this.smoothNightVision = Mth.lerp(1.0F - (float) Math.exp(-dt * 5.0), this.smoothNightVision, targetNightVision);
      this.smoothDarkness = Mth.lerp(1.0F - (float) Math.exp(-dt * 4.0), this.smoothDarkness, targetDarkness);

      int moonPhaseIdx = level.getMoonPhase();
      float moonBrightness = level.getMoonBrightness();

      float vsBrightness = Mth.clamp(mc.options.gamma().get().floatValue(), 0.0F, 1.0F);

      int waterFogPacked = biome.getWaterFogColor();
      float wfR = ((waterFogPacked >> 16) & 255) / 255.0F;
      float wfG = ((waterFogPacked >> 8) & 255) / 255.0F;
      float wfB = (waterFogPacked & 255) / 255.0F;
      if (isEyeInWater > 0.5F) {
         float[] fogArr = RenderSystem.getShaderFogColor();
         wfR = Math.max(0.01F, fogArr[0]);
         wfG = Math.max(0.01F, fogArr[1]);
         wfB = Math.max(0.01F, fogArr[2]);
      }
      float waterFogColorR = (float) Math.pow(wfR, 0.33) * (0.2F + 0.1F * vsBrightness);
      float waterFogColorG = (float) Math.pow(wfG, 0.21) * (0.2F + 0.1F * vsBrightness);
      float waterFogColorB = (float) Math.pow(wfB, 0.26) * (0.2F + 0.1F * vsBrightness);

      float screenWidth = Math.max(1.0F, (float) mc.getWindow().getWidth());
      float screenHeight = Math.max(1.0F, (float) mc.getWindow().getHeight());
      float renderDistBlocks = (float) (mc.options.getEffectiveRenderDistance() * 16);

      float syncedTime = (float) (((double) Math.floorMod(rawDayTime, 2400000L) + (double) partialTick) * 0.05);

      long ptr = MemoryUtil.memAddress(this.stagingBuffer);
      this.invProj.getToAddress(ptr);
      this.invView.getToAddress(ptr + 64L);

      MemoryUtil.memPutFloat(ptr + 128L, sx);
      MemoryUtil.memPutFloat(ptr + 132L, sy);
      MemoryUtil.memPutFloat(ptr + 136L, sz);
      MemoryUtil.memPutFloat(ptr + 140L, sunVisibility);

      MemoryUtil.memPutFloat(ptr + 144L, lx);
      MemoryUtil.memPutFloat(ptr + 148L, ly);
      MemoryUtil.memPutFloat(ptr + 152L, lz);
      MemoryUtil.memPutFloat(ptr + 156L, noonFactor);

      MemoryUtil.memPutFloat(ptr + 160L, outColorR);
      MemoryUtil.memPutFloat(ptr + 164L, outColorG);
      MemoryUtil.memPutFloat(ptr + 168L, outColorB);
      MemoryUtil.memPutFloat(ptr + 172L, rainFactor);

      MemoryUtil.memPutFloat(ptr + 176L, (float) px);
      MemoryUtil.memPutFloat(ptr + 180L, (float) py);
      MemoryUtil.memPutFloat(ptr + 184L, (float) pz);
      MemoryUtil.memPutFloat(ptr + 188L, this.frameTimeCounter);

      MemoryUtil.memPutFloat(ptr + 192L, sunFactor);
      MemoryUtil.memPutFloat(ptr + 196L, nightFactor);
      MemoryUtil.memPutFloat(ptr + 200L, shadowTime);
      MemoryUtil.memPutFloat(ptr + 204L, this.smoothEyeSky);

      MemoryUtil.memPutFloat(ptr + 208L, eyeFluid);
      MemoryUtil.memPutFloat(ptr + 212L, this.smoothInSnowy);
      MemoryUtil.memPutFloat(ptr + 216L, moonBrightness);
      MemoryUtil.memPutFloat(ptr + 220L, this.smoothNightVision);

      MemoryUtil.memPutFloat(ptr + 224L, screenWidth);
      MemoryUtil.memPutFloat(ptr + 228L, screenHeight);
      MemoryUtil.memPutFloat(ptr + 232L, renderDistBlocks);
      MemoryUtil.memPutFloat(ptr + 236L, vsBrightness);

      MemoryUtil.memPutFloat(ptr + 240L, (float) activeDim);
      MemoryUtil.memPutFloat(ptr + 244L, 1.20F);
      MemoryUtil.memPutFloat(ptr + 248L, syncedTime);
      MemoryUtil.memPutFloat(ptr + 252L, this.smoothDarkness);

      MemoryUtil.memPutFloat(ptr + 256L, waterFogColorR);
      MemoryUtil.memPutFloat(ptr + 260L, waterFogColorG);
      MemoryUtil.memPutFloat(ptr + 264L, waterFogColorB);
      MemoryUtil.memPutFloat(ptr + 268L, rainbowStrength);

      int auroraOrd = Nvidium.config.novarium_aurora_mode != null ? Nvidium.config.novarium_aurora_mode.ordinal() : 2;
      int cloudsOrStorm;
      if (activeDim == DIM_NETHER) {
         cloudsOrStorm = Nvidium.config.novarium_nether_storm ? 1 : 0;
      } else if (activeDim == DIM_END) {
         cloudsOrStorm = Nvidium.config.novarium_end_mist ? 1 : 0;
      } else {
         cloudsOrStorm = Nvidium.config.novarium_clouds ? 1 : 0;
      }
      boolean roundSunMoon = Nvidium.config.novarium_sun_moon_style == null || Nvidium.config.novarium_sun_moon_style == SunMoonStyle.ROUND;
      boolean realisticFluids = Nvidium.config.novarium_water_lava_style == WaterLavaStyle.REALISTIC;
      boolean realisticClouds = Nvidium.config.novarium_cloud_style == CloudStyle.REALISTIC;
      int skyFlags = (Nvidium.config.novarium_night_nebula ? 1 : 0)
            | (roundSunMoon ? 2 : 0)
            | (realisticFluids ? 4 : 0)
            | (realisticClouds ? 8 : 0)
            | (Nvidium.config.novarium_bloom ? 16 : 0)
            | (Nvidium.config.novarium_shooting_meteors ? 32 : 0);
      MemoryUtil.memPutInt(ptr + 272L, moonPhaseIdx);
      MemoryUtil.memPutInt(ptr + 276L, skyFlags);
      MemoryUtil.memPutInt(ptr + 280L, auroraOrd);
      MemoryUtil.memPutInt(ptr + 284L, cloudsOrStorm);

      MemoryUtil.memPutFloat(ptr + 288L, this.dragonPosX);
      MemoryUtil.memPutFloat(ptr + 292L, this.dragonPosY);
      MemoryUtil.memPutFloat(ptr + 296L, this.dragonPosZ);
      MemoryUtil.memPutFloat(ptr + 300L, this.dragonLightStrength);

      MemoryUtil.memPutFloat(ptr + 304L, this.portalData[0]);
      MemoryUtil.memPutFloat(ptr + 308L, this.portalData[1]);
      MemoryUtil.memPutFloat(ptr + 312L, this.portalData[2]);
      MemoryUtil.memPutFloat(ptr + 316L, this.portalData[3]);

      MemoryUtil.memPutFloat(ptr + 320L, this.portalData[4]);
      MemoryUtil.memPutFloat(ptr + 324L, this.portalData[5]);
      MemoryUtil.memPutFloat(ptr + 328L, this.portalData[6]);
      MemoryUtil.memPutFloat(ptr + 332L, this.portalData[7]);

      MemoryUtil.memPutFloat(ptr + 336L, this.heldPosX);
      MemoryUtil.memPutFloat(ptr + 340L, this.heldPosY);
      MemoryUtil.memPutFloat(ptr + 344L, this.heldPosZ);
      MemoryUtil.memPutFloat(ptr + 348L, this.smoothHeldStrength);

      MemoryUtil.memPutFloat(ptr + 352L, this.smoothHeldR);
      MemoryUtil.memPutFloat(ptr + 356L, this.smoothHeldG);
      MemoryUtil.memPutFloat(ptr + 360L, this.smoothHeldB);
      MemoryUtil.memPutFloat(ptr + 364L, this.smoothStormFlash);

      MemoryUtil.memPutFloat(ptr + 368L, this.smoothWetness);
      MemoryUtil.memPutFloat(ptr + 372L, 0.0F);
      MemoryUtil.memPutFloat(ptr + 376L, 0.0F);
      MemoryUtil.memPutFloat(ptr + 380L, 0.0F);

      this.stagingBuffer.position(0);
      this.stagingBuffer.limit(UBO_SIZE);
      GL45C.glNamedBufferSubData(this.uboId, 0L, this.stagingBuffer);
   }

   private static void evaluateHeldItemLight(ItemStack stack, float[] outRgba) {
      if (stack.isEmpty()) {
         return;
      }
      Item item = stack.getItem();
      if (item == Items.TORCH || item == Items.LANTERN || item == Items.CAMPFIRE || item == Items.JACK_O_LANTERN) {
         outRgba[0] = 1.00F; outRgba[1] = 0.56F; outRgba[2] = 0.18F; outRgba[3] = 1.00F;
      } else if (item == Items.LAVA_BUCKET || item == Items.MAGMA_BLOCK || item == Items.BLAZE_ROD || item == Items.BLAZE_POWDER || item == Items.MAGMA_CREAM) {
         outRgba[0] = 1.00F; outRgba[1] = 0.36F; outRgba[2] = 0.08F; outRgba[3] = 1.10F;
      } else if (item == Items.SOUL_TORCH || item == Items.SOUL_LANTERN || item == Items.SOUL_CAMPFIRE) {
         outRgba[0] = 0.22F; outRgba[1] = 0.86F; outRgba[2] = 1.00F; outRgba[3] = 0.95F;
      } else if (item == Items.GLOWSTONE || item == Items.GLOWSTONE_DUST || item == Items.SHROOMLIGHT || item == Items.OCHRE_FROGLIGHT) {
         outRgba[0] = 1.00F; outRgba[1] = 0.78F; outRgba[2] = 0.36F; outRgba[3] = 1.05F;
      } else if (item == Items.SEA_LANTERN || item == Items.GLOW_INK_SAC || item == Items.GLOW_BERRIES || item == Items.PRISMARINE_CRYSTALS || item == Items.VERDANT_FROGLIGHT) {
         outRgba[0] = 0.36F; outRgba[1] = 0.94F; outRgba[2] = 0.88F; outRgba[3] = 0.95F;
      } else if (item == Items.END_ROD || item == Items.BEACON || item == Items.NETHER_STAR || item == Items.PEARLESCENT_FROGLIGHT) {
         outRgba[0] = 0.88F; outRgba[1] = 0.82F; outRgba[2] = 1.00F; outRgba[3] = 1.00F;
      } else if (item == Items.AMETHYST_CLUSTER || item == Items.CRYING_OBSIDIAN || item == Items.ENCHANTED_GOLDEN_APPLE) {
         outRgba[0] = 0.76F; outRgba[1] = 0.32F; outRgba[2] = 1.00F; outRgba[3] = 0.72F;
      } else if (item == Items.REDSTONE_TORCH || item == Items.REDSTONE_BLOCK) {
         outRgba[0] = 1.00F; outRgba[1] = 0.18F; outRgba[2] = 0.12F; outRgba[3] = 0.62F;
      } else if (item instanceof BlockItem bi) {
         int emit = bi.getBlock().defaultBlockState().getLightEmission();
         if (emit > 0) {
            outRgba[0] = 1.00F;
            outRgba[1] = 0.64F;
            outRgba[2] = 0.28F;
            outRgba[3] = Math.min(1.0F, (float) emit / 15.0F);
         }
      }
   }

   private int addPortalSample(int clusterTotal, float x, float y, float z, float type) {
      for (int i = 0; i < clusterTotal; i++) {
         if (this.clusterType[i] == type) {
            float n = (float) this.clusterCount[i];
            float dx = (this.clusterSumX[i] / n) - x;
            float dy = (this.clusterSumY[i] / n) - y;
            float dz = (this.clusterSumZ[i] / n) - z;
            if (dx * dx + dy * dy + dz * dz < 36.0F) {
               this.clusterSumX[i] += x;
               this.clusterSumY[i] += y;
               this.clusterSumZ[i] += z;
               this.clusterCount[i]++;
               return clusterTotal;
            }
         }
      }
      if (clusterTotal < this.clusterCount.length) {
         this.clusterSumX[clusterTotal] = x;
         this.clusterSumY[clusterTotal] = y;
         this.clusterSumZ[clusterTotal] = z;
         this.clusterType[clusterTotal] = type;
         this.clusterCount[clusterTotal] = 1;
         return clusterTotal + 1;
      }
      return clusterTotal;
   }

   private void updateNearestPortals(ClientLevel level, Vec3 camPos, float dt, int activeDim) {
      this.portalScanCooldown -= dt;
      double dxCam = Double.isNaN(this.lastScanX) ? 100.0 : (camPos.x - this.lastScanX);
      double dyCam = Double.isNaN(this.lastScanY) ? 100.0 : (camPos.y - this.lastScanY);
      double dzCam = Double.isNaN(this.lastScanZ) ? 100.0 : (camPos.z - this.lastScanZ);
      boolean movedFar = (dxCam * dxCam + dyCam * dyCam + dzCam * dzCam) > 6.25;
      if (this.portalScanCooldown > 0.0F && !movedFar && this.lastScanDim == activeDim) {
         return;
      }

      this.portalScanCooldown = 0.25F;
      this.lastScanX = camPos.x;
      this.lastScanY = camPos.y;
      this.lastScanZ = camPos.z;
      this.lastScanDim = activeDim;

      int clusterTotal = 0;
      int baseBx = Mth.floor(camPos.x);
      int baseBy = Mth.floor(camPos.y);
      int baseBz = Mth.floor(camPos.z);
      int camCx = baseBx >> 4;
      int camCz = baseBz >> 4;

      int minSection = level.getMinSection();
      for (int cx = camCx - 2; cx <= camCx + 2; cx++) {
         for (int cz = camCz - 2; cz <= camCz + 2; cz++) {
            LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
            if (chunk == null) {
               continue;
            }
            for (BlockEntity be : chunk.getBlockEntities().values()) {
               float pType = 0.0F;
               if (be instanceof TheEndGatewayBlockEntity) {
                  pType = 3.0F;
               } else if (be instanceof TheEndPortalBlockEntity) {
                  pType = 2.0F;
               }
               if (pType > 0.0F) {
                  BlockPos bp = be.getBlockPos();
                  double px = bp.getX() + 0.5;
                  double py = bp.getY() + 0.5;
                  double pz = bp.getZ() + 0.5;
                  double d2 = (px - camPos.x) * (px - camPos.x) + (py - camPos.y) * (py - camPos.y) + (pz - camPos.z) * (pz - camPos.z);
                  if (d2 < 38.0 * 38.0) {
                     clusterTotal = this.addPortalSample(clusterTotal, (float) px, (float) py, (float) pz, pType);
                  }
               }
            }

            LevelChunkSection[] sections = chunk.getSections();
            int chunkBaseX = cx << 4;
            int chunkBaseZ = cz << 4;
            for (int si = 0; si < sections.length; si++) {
               LevelChunkSection section = sections[si];
               if (section == null || section.hasOnlyAir()) {
                  continue;
               }
               int secY = (minSection + si) << 4;
               if (secY + 15 < baseBy - 20 || secY > baseBy + 20) {
                  continue;
               }
               if (!section.maybeHas(IS_NETHER_PORTAL)) {
                  continue;
               }
               for (int ly = 0; ly < 16; ly++) {
                  int wy = secY + ly;
                  for (int lz = 0; lz < 16; lz++) {
                     int wz = chunkBaseZ + lz;
                     for (int lx = 0; lx < 16; lx++) {
                        if (section.getBlockState(lx, ly, lz).getBlock() == Blocks.NETHER_PORTAL) {
                           int wx = chunkBaseX + lx;
                           double dxP = (wx + 0.5) - camPos.x;
                           double dyP = (wy + 0.5) - camPos.y;
                           double dzP = (wz + 0.5) - camPos.z;
                           if (dxP * dxP + dyP * dyP + dzP * dzP < 26.0 * 26.0) {
                              clusterTotal = this.addPortalSample(clusterTotal, wx + 0.5F, wy + 0.5F, wz + 0.5F, 1.0F);
                           }
                        }
                     }
                  }
               }
            }
         }
      }

      int best0 = -1;
      int best1 = -1;
      float bestDist0 = Float.MAX_VALUE;
      float bestDist1 = Float.MAX_VALUE;
      for (int i = 0; i < clusterTotal; i++) {
         float n = (float) this.clusterCount[i];
         float cx = this.clusterSumX[i] / n;
         float cy = this.clusterSumY[i] / n;
         float cz = this.clusterSumZ[i] / n;
         float dx = cx - (float) camPos.x;
         float dy = cy - (float) camPos.y;
         float dz = cz - (float) camPos.z;
         float d2 = dx * dx + dy * dy + dz * dz;
         if (d2 < bestDist0) {
            best1 = best0;
            bestDist1 = bestDist0;
            best0 = i;
            bestDist0 = d2;
         } else if (d2 < bestDist1) {
            best1 = i;
            bestDist1 = d2;
         }
      }

      for (int i = 0; i < 8; i++) {
         this.portalData[i] = 0.0F;
      }
      if (best0 >= 0) {
         float n = (float) this.clusterCount[best0];
         this.portalData[0] = this.clusterSumX[best0] / n;
         this.portalData[1] = this.clusterSumY[best0] / n;
         this.portalData[2] = this.clusterSumZ[best0] / n;
         this.portalData[3] = this.clusterType[best0];
      }
      if (best1 >= 0) {
         float n = (float) this.clusterCount[best1];
         this.portalData[4] = this.clusterSumX[best1] / n;
         this.portalData[5] = this.clusterSumY[best1] / n;
         this.portalData[6] = this.clusterSumZ[best1] / n;
         this.portalData[7] = this.clusterType[best1];
      }
   }

   public void bindUnified(int bindingPoint) {
      this.ensureInitialized();
      NVVertexBufferUnifiedMemory.glBufferAddressRangeNV(37743, bindingPoint, this.uboGpuAddr, (long) UBO_SIZE);
   }

   public void bindStandard(int bindingPoint) {
      this.ensureInitialized();
      GL30C.glBindBufferBase(GL31C.GL_UNIFORM_BUFFER, bindingPoint, this.uboId);
   }

   public int getNoiseTexId() {
      this.ensureInitialized();
      return this.noiseTexId;
   }

   public int getNoiseSamplerId() {
      this.ensureInitialized();
      return this.noiseSamplerId;
   }

   public int getEmptyVaoId() {
      this.ensureInitialized();
      return this.emptyVaoId;
   }

   public void delete() {
      if (!this.initialized) {
         return;
      }
      NVShaderBufferLoad.glMakeNamedBufferNonResidentNV(this.uboId);
      GL15C.glDeleteBuffers(this.uboId);
      GL11C.glDeleteTextures(this.noiseTexId);
      GL33C.glDeleteSamplers(this.noiseSamplerId);
      GL30C.glDeleteVertexArrays(this.emptyVaoId);
      if (this.stagingBuffer != null) {
         MemoryUtil.memFree(this.stagingBuffer);
         this.stagingBuffer = null;
      }
      this.uboId = 0;
      this.uboGpuAddr = 0L;
      this.noiseTexId = 0;
      this.noiseSamplerId = 0;
      this.emptyVaoId = 0;
      this.initialized = false;
   }

   private static int createProceduralNoiseTexture() {
      int texId = GL45C.glCreateTextures(GL11C.GL_TEXTURE_2D);
      GL45C.glTextureStorage2D(texId, 1, GL11C.GL_RGBA8, NOISE_SIZE, NOISE_SIZE);

      ByteBuffer pixels = MemoryUtil.memAlloc(NOISE_SIZE * NOISE_SIZE * 4);
      try {
         for (int y = 0; y < NOISE_SIZE; y++) {
            for (int x = 0; x < NOISE_SIZE; x++) {
               float n12 = tiledValueNoise(x, y, 12, 1337);
               float n24 = tiledValueNoise(x, y, 24, 4242);
               float n48 = tiledValueNoise(x, y, 48, 9001);
               float rawCloud = n12 * 0.55F + n24 * 0.30F + n48 * 0.15F;
               // ~62-65% open clear sky (0.0), ~35% distinct puffy blocky cloud islands
               float nCloud = Mth.clamp((rawCloud - 0.52F) / 0.22F, 0.0F, 1.0F);

               float n16 = tiledValueNoise(x, y, 16, 2027);
               float n32 = tiledValueNoise(x, y, 32, 6151);
               float r = Mth.clamp((n16 * 0.65F + n32 * 0.35F - 0.20F) * 1.65F, 0.0F, 1.0F);
               float g = Mth.clamp((n12 * 0.60F + n32 * 0.40F - 0.20F) * 1.65F, 0.0F, 1.0F);
               float b = nCloud;
               float a = hash2D(x, y, 7777);

               pixels.put((byte) ((int) (r * 255.0F + 0.5F)));
               pixels.put((byte) ((int) (g * 255.0F + 0.5F)));
               pixels.put((byte) ((int) (b * 255.0F + 0.5F)));
               pixels.put((byte) ((int) (a * 255.0F + 0.5F)));
            }
         }
         pixels.flip();

         int prevUnpackBuf = GL11C.glGetInteger(GL21C.GL_PIXEL_UNPACK_BUFFER_BINDING);
         int prevRowLength = GL11C.glGetInteger(GL11C.GL_UNPACK_ROW_LENGTH);
         int prevSkipPixels = GL11C.glGetInteger(GL11C.GL_UNPACK_SKIP_PIXELS);
         int prevSkipRows = GL11C.glGetInteger(GL11C.GL_UNPACK_SKIP_ROWS);
         int prevAlignment = GL11C.glGetInteger(GL11C.GL_UNPACK_ALIGNMENT);
         try {
            GL15C.glBindBuffer(GL21C.GL_PIXEL_UNPACK_BUFFER, 0);
            GL11C.glPixelStorei(GL11C.GL_UNPACK_ROW_LENGTH, 0);
            GL11C.glPixelStorei(GL11C.GL_UNPACK_SKIP_PIXELS, 0);
            GL11C.glPixelStorei(GL11C.GL_UNPACK_SKIP_ROWS, 0);
            GL11C.glPixelStorei(GL11C.GL_UNPACK_ALIGNMENT, 4);
            GL45C.glTextureSubImage2D(texId, 0, 0, 0, NOISE_SIZE, NOISE_SIZE, GL11C.GL_RGBA, GL11C.GL_UNSIGNED_BYTE, pixels);
         } finally {
            GL11C.glPixelStorei(GL11C.GL_UNPACK_ALIGNMENT, prevAlignment);
            GL11C.glPixelStorei(GL11C.GL_UNPACK_SKIP_ROWS, prevSkipRows);
            GL11C.glPixelStorei(GL11C.GL_UNPACK_SKIP_PIXELS, prevSkipPixels);
            GL11C.glPixelStorei(GL11C.GL_UNPACK_ROW_LENGTH, prevRowLength);
            GL15C.glBindBuffer(GL21C.GL_PIXEL_UNPACK_BUFFER, prevUnpackBuf);
         }
      } finally {
         MemoryUtil.memFree(pixels);
      }
      return texId;
   }

   private static float hash2D(int x, int y, int seed) {
      int h = x * 374761393 + y * 668265263 + seed * 1442695041;
      h = (h ^ (h >>> 13)) * 1274126177;
      h ^= (h >>> 16);
      return (h & 0xFFFFFF) / (float) 0x1000000;
   }

   private static float tiledValueNoise(int px, int py, int period, int seed) {
      float fx = (float) px * period / (float) NOISE_SIZE;
      float fy = (float) py * period / (float) NOISE_SIZE;
      int ix = (int) Math.floor(fx);
      int iy = (int) Math.floor(fy);
      float tx = fx - ix;
      float ty = fy - iy;
      float ux = tx * tx * (3.0F - 2.0F * tx);
      float uy = ty * ty * (3.0F - 2.0F * ty);

      int x0 = Math.floorMod(ix, period);
      int x1 = Math.floorMod(ix + 1, period);
      int y0 = Math.floorMod(iy, period);
      int y1 = Math.floorMod(iy + 1, period);

      float v00 = hash2D(x0, y0, seed);
      float v10 = hash2D(x1, y0, seed);
      float v01 = hash2D(x0, y1, seed);
      float v11 = hash2D(x1, y1, seed);

      float nx0 = Mth.lerp(ux, v00, v10);
      float nx1 = Mth.lerp(ux, v01, v11);
      return Mth.lerp(uy, nx0, nx1);
   }
}
