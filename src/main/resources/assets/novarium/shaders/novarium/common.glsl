#ifndef NOVARIUM_COMMON_GLSL
#define NOVARIUM_COMMON_GLSL

#define MAT_DEFAULT          0u
#define MAT_WATER            1u
#define MAT_LAVA             2u
#define MAT_LEAVES           3u
#define MAT_FOLIAGE          4u
#define MAT_GLOWING_ORE      5u
#define MAT_EMISSIVE         6u
#define MAT_GLASS_ICE        7u
#define MAT_MAGMA            8u
#define MAT_CRYING_OBSIDIAN  9u
#define MAT_SOUL_EMISSIVE    10u
#define MAT_OBSIDIAN         11u
#define MAT_PURPUR           12u
#define MAT_CHORUS_FLOWER    13u
#define MAT_END_PORTAL_FRAME 14u
#define MAT_DRAGON_EGG       15u
#define MAT_NETHER_PORTAL    16u

layout(std140, binding = 1) uniform AtmosphereData {
    mat4 invProjMat;
    mat4 invViewMat;
    vec4 sunDirAndVis;
    vec4 lightDirAndNoon;
    vec4 skyColorAndRain;
    vec4 cameraPosAndTime;
    vec4 worldParams;
    vec4 flagsAndEnv;
    vec4 screenAndFar;
    vec4 extraParams;
    vec4 waterFogAndNear;
    uvec4 featureFlags;
    vec4 dragonLight;
    vec4 portalLight0;
    vec4 portalLight1;
    vec4 heldLightPosAndStr;
    vec4 heldLightColorAndFlash;
    vec4 weatherExtras;
};

bool atmEnabled() { return extraParams.x > 0.5; }
bool atmIsOverworld() { return extraParams.x > 0.5 && extraParams.x < 1.5; }
bool atmIsNether() { return extraParams.x > 1.5 && extraParams.x < 2.5; }
bool atmIsEnd() { return extraParams.x > 2.5; }
vec3 atmSunDir() { return sunDirAndVis.xyz; }
float atmSunVisibility() { return sunDirAndVis.w; }
vec3 atmLightDir() { return lightDirAndNoon.xyz; }
float atmNoonFactor() { return lightDirAndNoon.w; }
vec3 atmSkyColor() { return skyColorAndRain.xyz; }
vec3 atmNetherColor() { return skyColorAndRain.xyz; }
float atmRainFactor() { return skyColorAndRain.w; }
float atmEndDragonFactor() { return skyColorAndRain.w; }
vec3 atmCameraPos() { return cameraPosAndTime.xyz; }
float atmTime() { return cameraPosAndTime.w; }
float atmSunFactor() { return worldParams.x; }
float atmNightFactor() { return worldParams.y; }
float atmShadowTime() { return worldParams.z; }
float atmEyeBrightnessM() { return worldParams.w; }
bool atmIsEyeInWater() { return flagsAndEnv.x > 0.5 && flagsAndEnv.x < 1.5; }
bool atmIsEyeInLava() { return flagsAndEnv.x > 1.5; }
float atmInSnowy() { return flagsAndEnv.y; }
float atmMoonBrightness() { return flagsAndEnv.z; }
float atmNightVision() { return flagsAndEnv.w; }
vec2 atmScreenSize() { return screenAndFar.xy; }
float atmRenderDistance() { return screenAndFar.z; }
float atmVsBrightness() { return screenAndFar.w; }
float atmGlowingOreMult() { return extraParams.y; }
float atmSyncedTime() { return extraParams.z; }
float atmDarknessFactor() { return extraParams.w; }
vec3 atmWaterFogColor() { return waterFogAndNear.xyz; }
float atmRainbowStrength() { return waterFogAndNear.w; }
float atmEndFlash() { return waterFogAndNear.w; }
uint atmMoonPhase() { return featureFlags.x; }
bool atmNebulaEnabled() { return (featureFlags.y & 1u) != 0u; }
bool atmRoundSunMoon() { return (featureFlags.y & 2u) != 0u; }
bool atmRealisticFluids() { return (featureFlags.y & 4u) != 0u; }
bool atmRealisticClouds() { return (featureFlags.y & 8u) != 0u; }
bool atmBloomEnabled() { return (featureFlags.y & 16u) != 0u; }
bool atmMeteorsEnabled() { return (featureFlags.y & 32u) != 0u; }
uint atmAuroraMode() { return featureFlags.z; }
bool atmAuroraEnabled() { return featureFlags.z != 0u; }
bool atmCloudsEnabled() { return featureFlags.w != 0u; }
bool atmNetherStormEnabled() { return featureFlags.w != 0u; }
bool atmEndMistEnabled() { return featureFlags.w != 0u; }
vec4 atmDragonLight() { return dragonLight; }
vec4 atmPortalLight0() { return portalLight0; }
vec4 atmPortalLight1() { return portalLight1; }
vec4 atmHeldLightPos() { return heldLightPosAndStr; }
vec3 atmHeldLightColor() { return heldLightColorAndFlash.rgb; }
float atmStormFlash() { return heldLightColorAndFlash.w; }
float atmWetness() { return weatherExtras.x; }

const float NV_PI = 3.14159265359;
const float NV_GOLDEN_RATIO = 1.61803398875;

float pow2(float x) { return x * x; }
vec2 pow2(vec2 x) { return x * x; }
vec3 pow2(vec3 x) { return x * x; }
float pow3(float x) { return x * x * x; }
float max0(float x) { return max(x, 0.0); }
vec3 max0(vec3 x) { return max(x, vec3(0.0)); }
float min1(float x) { return min(x, 1.0); }
float clamp01(float x) { return clamp(x, 0.0, 1.0); }
vec3 clamp01(vec3 x) { return clamp(x, vec3(0.0), vec3(1.0)); }
float smoothstep1(float x) { float t = clamp01(x); return t * t * (3.0 - 2.0 * t); }
float sqrt1(float x) { return sqrt(max(x, 0.0)); }
float sqrt2(float x) { return sqrt(sqrt(max(x, 0.0))); }
float GetLuminance(vec3 c) { return dot(c, vec3(0.299, 0.587, 0.114)); }

float Bayer4(vec2 coord) {
    vec2 p = floor(mod(coord, 4.0));
    float b = mod(p.x + p.y * 2.0, 4.0) * 0.25;
    float f = mod(floor(p.x * 0.5) + floor(p.y * 0.5) * 2.0, 4.0) * 0.0625;
    return clamp(b + f + 0.03125, 0.0, 1.0);
}

float Bayer8(vec2 coord) {
    return (Bayer4(coord * 0.5) * 0.25 + Bayer4(coord) * 0.75);
}

float GetHorizonFactor(float XdotU) {
    float horizon = clamp((XdotU + 0.1) * 10.0, 0.0, 1.0);
    horizon *= horizon;
    return horizon * horizon * (3.0 - 2.0 * horizon);
}

struct NovariumPalette {
    vec3 noonZenithCol;
    vec3 dayZenithCol;
    vec3 dayHorizonCol;
    vec3 dayLowerCol;
    vec3 sunsetGlowCol;
    vec3 nightZenithCol;
    vec3 nightHorizonCol;
    vec3 nightLowerCol;
    vec3 sunLightCol;
    vec3 ambientSkyCol;
    vec3 caveTintCol;
    vec3 cloudShadowCol;
    vec3 cloudSunCol;
    vec3 specTintCol;
};

NovariumPalette BuildNovariumPalette() {
    NovariumPalette p;

    float noonFactor = atmNoonFactor();
    float twilightFactor = pow2(1.0 - noonFactor);
    float sunFactor = atmSunFactor();
    float sunVis = atmSunVisibility();
    float sunVis2 = sunVis * sunVis;
    float rain = atmRainFactor();
    float rain2 = rain * rain;
    float clearSky = 1.0 - rain;
    float gammaBoost = atmVsBrightness();
    vec3 biomeSky = max(atmSkyColor(), vec3(0.02));

    // Overworld Day Sky (Rayleigh azure zenith -> crisp sunlit horizon)
    vec3 baseSkyGamma = sqrt(biomeSky);
    vec3 noonAzure = mix(baseSkyGamma * vec3(0.42, 0.68, 1.18), vec3(0.18, 0.44, 0.96), 0.34);
    noonAzure = mix(noonAzure, vec3(dot(noonAzure, vec3(0.30, 0.59, 0.11))) * vec3(0.78, 0.85, 0.94), rain * 0.58);
    p.noonZenithCol = max0(pow(max(noonAzure, vec3(0.001)), vec3(1.55)) * (0.92 - 0.18 * rain));

    vec3 noonMid = mix(p.noonZenithCol * 1.38, vec3(0.58, 0.79, 1.04), 0.44 * clearSky);
    noonMid = mix(noonMid, vec3(0.42, 0.46, 0.52), rain * 0.55);
    vec3 noonLow = mix(noonMid * 0.86, vec3(0.46, 0.62, 0.84), 0.35 * clearSky);

    // Sunrise / Sunset Twilight Palette (indigo-lavender zenith -> coral amber horizon)
    vec3 sunsetZenith = mix(vec3(0.19, 0.25, 0.54), biomeSky * vec3(0.65, 0.58, 0.92), 0.40);
    sunsetZenith = mix(sunsetZenith, vec3(0.24, 0.28, 0.36), rain * 0.65);
    vec3 sunsetMid = mix(vec3(0.68, 0.42, 0.40), vec3(0.36, 0.38, 0.44), rain * 0.72);
    p.sunsetGlowCol = mix(vec3(1.58, 0.74, 0.32), vec3(0.54, 0.46, 0.44), rain * 0.78);
    vec3 sunsetLow = p.sunsetGlowCol * 0.44 + sunsetMid * 0.32;

    p.dayZenithCol = mix(p.noonZenithCol, sunsetZenith, twilightFactor);
    p.dayHorizonCol = mix(noonMid, sunsetMid, twilightFactor);
    p.dayLowerCol = mix(noonLow, sunsetLow, twilightFactor);

    // Night Sky (deep midnight indigo so aurora, nebulae, and stars remain crisp)
    vec3 nightBase = vec3(0.016, 0.028, 0.064) + biomeSky * vec3(0.04, 0.06, 0.11) * clearSky;
    p.nightZenithCol = nightBase * (0.90 + 0.15 * gammaBoost);
    p.nightHorizonCol = p.nightZenithCol * 1.75 + vec3(0.014, 0.022, 0.040);
    p.nightLowerCol = p.nightHorizonCol * 0.78;

    // Scene Direct & Ambient Lighting
    vec3 daySunNoon = vec3(0.98, 0.90, 0.74);
    vec3 daySunGolden = vec3(1.18, 0.58, 0.28);
    vec3 clearDaySun = mix(daySunGolden, daySunNoon, noonFactor);

    vec3 dayAmbNoon = mix(vec3(0.40, 0.52, 0.72), biomeSky * 0.64 + vec3(0.28, 0.36, 0.50), 0.45);
    vec3 dayAmbGolden = vec3(0.54, 0.43, 0.50);
    vec3 clearDayAmb = mix(dayAmbGolden, dayAmbNoon, noonFactor);

    vec3 moonDirect = vec3(0.125, 0.155, 0.24) * (0.55 + 0.45 * gammaBoost);
    vec3 moonAmb = vec3(0.11, 0.145, 0.22) * (0.95 + 0.55 * gammaBoost);

    vec3 clearDirect = mix(moonDirect, clearDaySun, sunVis2);
    vec3 clearAmb = mix(moonAmb, clearDayAmb, sunVis2);

    vec3 stormDirect = mix(vec3(0.075, 0.09, 0.13), vec3(0.32, 0.35, 0.42), sunVis2);
    vec3 stormAmb = mix(vec3(0.13, 0.16, 0.22), vec3(0.42, 0.46, 0.54), sunVis2) * (0.92 + 0.30 * gammaBoost);

    p.sunLightCol = mix(clearDirect, stormDirect, rain);
    p.ambientSkyCol = mix(clearAmb, stormAmb, rain);
    p.caveTintCol = vec3(0.10, 0.11, 0.14) * (0.70 + 0.35 * gammaBoost);

    // Cloud Lighting
    vec3 rainCloudCol = mix(p.nightHorizonCol * 1.15, p.dayHorizonCol * 0.75 + p.dayZenithCol * 0.25, sunFactor);
    p.cloudShadowCol = mix(p.ambientSkyCol * (sunVis2 * 0.65 + 0.32), rainCloudCol * 0.52, rain2 * 0.85 + rain * 0.15);
    p.cloudSunCol = mix(p.sunLightCol * 1.18, rainCloudCol * 0.50, noonFactor * rain);

    p.specTintCol = normalize(max(p.sunLightCol, vec3(0.001))) * (0.35 + 1.40 * sunVis2) * (1.0 - 0.82 * rain);
    return p;
}

float GetCaveFactor() {
    float cameraY = atmCameraPos().y;
    return clamp(1.0 - cameraY / 62.0, 0.0, 1.0 - atmEyeBrightnessM());
}

vec3 EvaluateAtmosphereSky(NovariumPalette p, float VdotU, float VdotS, float dither, bool doGlare, bool doGround) {
    float sunFactor = atmSunFactor();
    float sunVis = atmSunVisibility();
    float nightFactor = atmNightFactor();
    float rain = atmRainFactor();
    float rain2 = rain * rain;
    float clearSky = 1.0 - rain;
    float noonFactor = atmNoonFactor();

    float sunAlign = clamp01(VdotS);
    float sunAlignSq = sunAlign * sunAlign;
    float skyUp = max0(VdotU);
    float underMask = 1.0 - skyUp * skyUp;

    vec3 zenithCol = mix(p.nightZenithCol, p.dayZenithCol, sunFactor);
    vec3 horizonCol = mix(p.nightHorizonCol * (1.25 - 0.25 * sqrt1(nightFactor)), p.dayHorizonCol * (1.0 + sunAlignSq * 0.22), sunFactor);
    vec3 lowerCol = mix(p.nightLowerCol, p.dayLowerCol, (sunFactor + sunVis) * 0.5);

    // Smooth Rayleigh zenith-to-horizon transition
    float horizonBlend = pow(max(1.0 - skyUp, 0.0001), (1.35 - 0.35 * sunAlignSq) * (1.10 - 0.15 * rain2));
    horizonBlend = mix(horizonBlend, 0.88, rain2 * 0.14);
    vec3 skyCol = mix(zenithCol, horizonCol, clamp01(horizonBlend));

    // Sunrise / Sunset directional warm band near horizon
    float absElev = pow2(1.0 - abs(VdotU));
    float horizonBand = pow2(absElev) * (1.0 - noonFactor) * sunFactor * clearSky;
    float azimuthGlow = 0.55 + 0.45 * sunAlign;
    skyCol = mix(skyCol, p.sunsetGlowCol * (1.0 + sunAlignSq * 0.25), clamp01(horizonBand * azimuthGlow));

    // Smooth transition toward lower hemisphere scatter
    float lowerBlend = smoothstep(-0.28, 0.08, -VdotU);
    skyCol = mix(skyCol, lowerCol, lowerBlend * (0.70 - 0.35 * rain));

    if (doGround) {
        skyCol *= smoothstep1(pow2(1.0 + min(VdotU, 0.0)));
    }

    if (atmIsEyeInWater()) {
        skyCol = mix(skyCol * 2.6, atmWaterFogColor(), underMask);
    }

    // Forward-scattering solar/lunar aureole glow (tight & balanced so sun disc remains crisp)
    if (doGlare) {
        float activeDot = (sunVis > 0.5) ? VdotS : -VdotS;
        if (activeDot > 0.0) {
            float scatterCore = pow(activeDot, mix(48.0, 36.0, sunVis)) * 0.16;
            float scatterWide = pow(activeDot, 12.0) * 0.055;
            float mieGlow = (scatterCore + scatterWide) * clearSky;
            vec3 glowHue = mix(vec3(0.18, 0.24, 0.40), mix(vec3(1.25, 0.58, 0.22), vec3(1.05, 0.92, 0.72), noonFactor), sunVis);
            if (atmIsEyeInWater()) {
                glowHue += vec3(0.2, 0.5, 0.6) * sunVis;
            }
            skyCol += glowHue * mieGlow * (0.35 + 0.65 * atmShadowTime());
        }
    }

    skyCol += vec3(0.45, 0.58, 0.88) * (atmStormFlash() * 0.65 * (0.25 + 0.75 * smoothstep(-0.15, 0.45, VdotU)) * (1.0 - GetCaveFactor()));
    skyCol = mix(skyCol, p.caveTintCol, GetCaveFactor() * underMask);
    return max0(skyCol + (dither - 0.5) / 128.0);
}

float EvaluateBlockLightCurve(float light) {
    float gammaBoost = atmVsBrightness();
    float scaled = light * (1.6 + 0.35 * gammaBoost);
    float burst = pow2(pow2(light)) * (2.6 - 0.45 * gammaBoost);
    return pow(max(scaled + burst, 0.0001), 2.15);
}

vec3 EvaluateAmbientFloor(float skyMask) {
    vec3 floorCol = vec3(0.0065 + atmVsBrightness() * 0.042) * vec3(0.50, 0.54, 0.68);
    floorCol *= 1.0 - skyMask;
    floorCol += atmNightVision() * vec3(0.48, 0.50, 0.74);
    return max0(floorCol);
}

float EvaluateBlinnGGXSpecular(vec3 normalM, vec3 nPlayerDir, vec3 lightDir, float NdotLmax0, float smoothnessG) {
    float roughnessLin = clamp(1.0 - smoothnessG * 0.88, 0.06, 0.95);
    float alpha = roughnessLin * roughnessLin;
    float alpha2 = alpha * alpha;

    vec3 halfVec = normalize(lightDir - nPlayerDir);
    float dotNH = clamp01(dot(normalM, halfVec));
    float dotLH = clamp(dot(halfVec, lightDir), 0.05, 1.0);

    float denom = dotNH * dotNH * (alpha2 - 1.0) + 1.0;
    float ndf = alpha2 / (NV_PI * pow2(denom) + 1e-4);
    float fresnel = 0.04 + 0.96 * pow(1.0 - dotLH, 5.0);

    float spec = max0(pow(max(NdotLmax0, 1e-4), 0.35) * ndf * fresnel / pow2(dotLH));
    return spec / (0.14 * spec + 1.0);
}

void AccumulatePortalLight(vec4 p, vec3 worldPos, vec3 normalM, inout vec3 blockLighting, inout vec3 dynamicGlow) {
    if (p.w < 0.5) return;
    vec3 toLight = p.xyz - worldPos;
    float d = length(toLight);
    vec3 dir = (d > 1e-4) ? (toLight / d) : vec3(0.0, 1.0, 0.0);
    float ndl = max(dot(normalM, dir), 0.22);
    float pulse = 0.88 + 0.12 * sin(atmTime() * 2.4 + p.x * 0.5 + p.z * 0.5);
    float blLum = GetLuminance(blockLighting);

    if (p.w < 1.5) {
        // Nether Portal: Arcane Purple-Violet light spill
        float atten = pow2(exp(-d * 0.14)) * smoothstep(13.0, 0.5, d);
        vec3 npHue = vec3(0.72, 0.10, 1.45);
        blockLighting = mix(blockLighting, npHue * blLum * 0.82, clamp01(atten * 1.65));
        dynamicGlow += vec3(3.4, 0.30, 6.8) * atten * ndl * pulse;
    } else if (p.w < 2.5) {
        // End Portal: Deep Space Indigo-Cyan light spill
        float atten = pow2(exp(-d * 0.125)) * smoothstep(15.0, 0.5, d);
        vec3 endCol = mix(vec3(0.08, 0.42, 1.28), vec3(0.14, 0.90, 1.28), 0.5 + 0.5 * sin(atmTime() * 1.8 - d * 0.4));
        blockLighting = mix(blockLighting, endCol * blLum * 0.80, clamp01(atten * 1.60));
        dynamicGlow += endCol * 5.2 * atten * ndl * pulse;
    } else {
        // End Gateway: Violet-Cyan cosmic beacon light
        float atten = pow2(exp(-d * 0.13)) * smoothstep(14.0, 0.5, d);
        vec3 gwCol = mix(vec3(0.48, 0.20, 1.30), vec3(0.16, 0.84, 1.25), 0.5 + 0.5 * sin(atmTime() * 2.2));
        blockLighting = mix(blockLighting, gwCol * blLum * 0.82, clamp01(atten * 1.60));
        dynamicGlow += gwCol * 4.8 * atten * ndl * pulse;
    }
}

void ApplyDynamicLights(vec3 worldPos, vec3 normalM, float heldDaySuppress, inout vec3 blockLighting, inout vec3 dynamicGlow) {
    if (atmIsEnd()) {
        vec4 dl = atmDragonLight();
        if (dl.w > 0.01) {
            vec3 toDragon = dl.xyz - worldPos;
            float d = length(toDragon);
            float atten = exp(-d * 0.058) * smoothstep(42.0, 3.0, d) * dl.w;
            vec3 dir = (d > 1e-4) ? (toDragon / d) : vec3(0.0, 1.0, 0.0);
            float ndl = max(dot(normalM, dir) * 0.7 + 0.3, 0.18);
            dynamicGlow += vec3(2.8, 0.85, 4.4) * atten * ndl;
        }
    }
    AccumulatePortalLight(atmPortalLight0(), worldPos, normalM, blockLighting, dynamicGlow);
    AccumulatePortalLight(atmPortalLight1(), worldPos, normalM, blockLighting, dynamicGlow);

    vec4 hl = atmHeldLightPos();
    if (hl.w > 0.01 && heldDaySuppress > 0.01) {
        vec3 toHeld = hl.xyz - worldPos;
        float d = length(toHeld);
        float atten = pow2(exp(-d * 0.13)) * smoothstep(13.5, 0.4, d) * hl.w * heldDaySuppress;
        vec3 dir = (d > 1e-4) ? (toHeld / d) : vec3(0.0, 1.0, 0.0);
        float ndl = max(dot(normalM, dir) * 0.65 + 0.35, 0.25);
        float shimmer = 0.95 + 0.05 * sin(atmTime() * 7.5);
        dynamicGlow += atmHeldLightColor() * 2.55 * atten * ndl * shimmer;
    }
}

void ApplyNovariumLighting(
    inout vec3 colorRgb,
    NovariumPalette pal,
    vec3 playerPos,
    float lViewPos,
    vec3 normalM,
    vec2 lightmap,
    int subsurfaceMode,
    float smoothnessG,
    float highlightMult,
    float emission,
    out vec3 shadowMultOut
) {
    vec3 nPlayerDir = normalize(playerPos);
    vec3 worldPos = playerPos + atmCameraPos();
    vec3 dynamicGlow = vec3(0.0);
    vec3 lightDir = atmLightDir();
    float NdotU = normalM.y;
    float absNdotN = abs(normalM.z);
    float absNdotE = abs(normalM.x);
    float NdotL = dot(normalM, lightDir);

    if (subsurfaceMode == 1) {
        NdotU = 1.0;
        NdotL = lightDir.y;
    } else if (subsurfaceMode == 2) {
        highlightMult *= max(NdotL, 0.25);
        NdotL = mix(NdotL, 1.0, 0.35);
    }

    if (atmIsNether()) {
        vec3 netherColor = atmNetherColor();
        const vec3 lavaBounceCol = vec3(0.24, 0.11, 0.03);
        vec3 netherBase = max(netherColor, vec3(0.18, 0.14, 0.14));
        vec3 ambientColorM = (netherBase + 0.65 * lavaBounceCol) * (1.35 + 0.55 * atmVsBrightness());
        float NdotUM = 0.75 + abs(NdotU + 0.5) * 0.16666;
        float NdotNM = 1.0 + 0.075 * absNdotN;
        float NdotEM = 1.0 - 0.10 * pow2(absNdotE);
        float directionShade = (subsurfaceMode == 0) ? (NdotUM * NdotEM * NdotNM) : 1.0;
        ambientColorM += lavaBounceCol * pow2(absNdotN * 0.5 + max0(-NdotU)) * (1.0 + 0.45 * atmVsBrightness());

        float blockCurve = EvaluateBlockLightCurve(lightmap.x);
        vec3 blockLighting = blockCurve * vec3(0.18, 0.105, 0.075);
        ApplyDynamicLights(worldPos, normalM, 1.0, blockLighting, dynamicGlow);
        vec3 minLighting = vec3(0.038 + atmVsBrightness() * 0.055) * vec3(0.75, 0.70, 0.72) + atmNightVision() * vec3(0.5, 0.5, 0.75);

        vec3 finalDiffuse = pow2(directionShade) * (blockLighting + dynamicGlow + pow2(ambientColorM) + minLighting) + pow2(emission);
        finalDiffuse = sqrt(max0(finalDiffuse));

        colorRgb *= finalDiffuse;
        colorRgb *= pow2(1.0 - atmDarknessFactor());
        shadowMultOut = vec3(0.0);
        return;
    }

    if (atmIsEnd()) {
        float dragonF = atmEndDragonFactor();
        float flash = atmEndFlash();
        float NdotLM = (subsurfaceMode != 0) ? 1.0 : (0.35 + 0.65 * max0(NdotL * 0.75 + 0.25));
        vec3 endDirCol = mix(vec3(0.46, 0.40, 0.64), vec3(0.62, 0.34, 0.68), dragonF) + vec3(0.28, 0.22, 0.44) * flash;
        vec3 endAmbCol = mix(vec3(0.25, 0.21, 0.36), vec3(0.30, 0.18, 0.38), dragonF) * (1.05 + 0.40 * atmVsBrightness());
        vec3 voidBounce = mix(vec3(0.14, 0.08, 0.28), vec3(0.24, 0.06, 0.30), dragonF) * (0.25 + 0.75 * max0(-NdotU) + 0.25 * absNdotN);

        float NdotUM = 0.78 + abs(NdotU + 0.5) * 0.16;
        float NdotNM = 1.0 + 0.08 * absNdotN;
        float NdotEM = 1.0 - 0.09 * pow2(absNdotE);
        float directionShade = (subsurfaceMode == 0) ? (NdotUM * NdotEM * NdotNM) : 1.0;

        float blockCurve = EvaluateBlockLightCurve(lightmap.x);
        vec3 blockLighting = blockCurve * vec3(0.18, 0.125, 0.11);
        ApplyDynamicLights(worldPos, normalM, 1.0, blockLighting, dynamicGlow);
        vec3 minLighting = vec3(0.026 + atmVsBrightness() * 0.045) * vec3(0.68, 0.60, 0.85) + atmNightVision() * vec3(0.5, 0.5, 0.75);

        vec3 specCol = vec3(0.0);
        if (smoothnessG > 0.001) {
            float spec = EvaluateBlinnGGXSpecular(normalM, nPlayerDir, lightDir, max0(NdotL), smoothnessG) * highlightMult;
            specCol = spec * mix(vec3(0.55, 0.45, 0.85), vec3(0.85, 0.38, 0.90), dragonF);
        }

        vec3 finalDiffuse = pow2(directionShade) * (blockLighting + dynamicGlow + pow2(endDirCol * NdotLM + endAmbCol + voidBounce) + minLighting) + pow2(emission);
        finalDiffuse = sqrt(max0(finalDiffuse));

        colorRgb = colorRgb * finalDiffuse + specCol;
        colorRgb *= pow2(1.0 - atmDarknessFactor());
        shadowMultOut = vec3(NdotLM);
        return;
    }

    // Overworld Clean-Room PBR-inspired Diffuse + Blocklight + Specular
    float skyLin = clamp01(lightmap.y);
    float skyCurve = smoothstep1(skyLin);
    float skyQuad = skyLin * skyLin;
    float sunVis = atmSunVisibility();
    float rain = atmRainFactor();
    float noonFactor = atmNoonFactor();
    float shadowTime = atmShadowTime();

    float halfLambert = NdotL * 0.5 + 0.5;
    float sunWrap = (subsurfaceMode != 0) ? 1.0 : mix(0.16, 1.0, smoothstep(0.0, 1.0, pow(max(halfLambert, 0.0001), 1.25)));
    float skyDirectFalloff = skyQuad * sqrt1(skyLin);
    vec3 directVisibility = vec3(sunWrap * shadowTime * skyDirectFalloff);
    shadowMultOut = directVisibility;

    float daylightDecay = skyCurve * (1.0 - rain) * sunVis;
    float effectiveEmission = emission * (1.0 - 0.22 * daylightDecay);

    float blockCurve = EvaluateBlockLightCurve(lightmap.x);
    vec3 blockLighting = blockCurve * vec3(0.185, 0.106, 0.072);
    // Slightly compress blocklight warmth under bright sunlit areas
    float blockShadowAtten = mix(1.0, 0.68, daylightDecay * clamp01(GetLuminance(directVisibility)));
    blockLighting *= blockShadowAtten;

    float heldDaySuppress = 1.0 - 0.92 * daylightDecay;
    ApplyDynamicLights(worldPos, normalM, heldDaySuppress, blockLighting, dynamicGlow);

    float skyAmbWeight = mix(smoothstep(0.0, 0.04, skyLin) * pow(max(skyLin, 0.0001), 0.82), pow2(skyCurve) * 0.94, rain * 0.65);
    float hemisphereLift = 0.88 + 0.12 * (NdotU * 0.5 + 0.5);
    vec3 sunContrib = pal.sunLightCol * directVisibility;
    vec3 skyAmbContrib = pal.ambientSkyCol * skyAmbWeight * hemisphereLift;

    // Subtle warm sunlit ground bounce on shaded undersides and vertical walls
    float bounceFace = max0(-NdotU) * 0.58 + (1.0 - abs(NdotU)) * 0.32;
    vec3 groundBounce = mix(vec3(0.16, 0.17, 0.20), vec3(0.28, 0.25, 0.20), sunVis)
                      * (bounceFace * skyCurve * (0.35 + 0.65 * (1.0 - rain)) * (0.45 + 0.55 * sunVis));

    // Gentle directional face separation preserving baked AO/tint
    float faceContrast = 1.0;
    if (subsurfaceMode == 0) {
        faceContrast = (1.0 + 0.032 * absNdotN) * (1.0 + 0.045 * pow2(absNdotE));
        if (noonFactor < 0.85 && sunVis > 0.2) {
            sunContrib *= 1.0 + pow2(absNdotE) * 0.22;
        }
    }

    float closeLightLift = 1.0 + max0(88.0 - lViewPos) * (0.0016 * (1.0 - sunVis * sunVis) + 0.004 * rain);
    vec3 lightningTint = vec3(0.48, 0.60, 0.92) * (atmStormFlash() * 0.85 * skyCurve * (0.45 + 0.55 * max0(NdotU)));
    vec3 sceneLighting = (sunContrib + skyAmbContrib + groundBounce + lightningTint) * closeLightLift;
    vec3 ambientFloor = EvaluateAmbientFloor(skyCurve);

    vec3 lightHighlight = vec3(0.0);
    if (smoothnessG > 0.001 && (directVisibility.r + directVisibility.g + directVisibility.b) > 0.001) {
        float spec = EvaluateBlinnGGXSpecular(normalM, nPlayerDir, lightDir, max0(NdotL), smoothnessG) * highlightMult;
        float sssForward = (subsurfaceMode == 1 && !atmIsEyeInWater()) ? pow(max0(dot(nPlayerDir, lightDir)), 10.0) * 0.75 : 0.0;
        vec3 specGate = atmIsEyeInWater() ? pow(max(directVisibility, vec3(0.0001)), vec3(0.25)) * 0.35 : directVisibility;
        lightHighlight = specGate * (sssForward + spec) * pal.specTintCol;
    }

    vec3 finalDiffuse = pow2(faceContrast) * (blockLighting + dynamicGlow + pow2(sceneLighting) + ambientFloor) + pow2(effectiveEmission);
    finalDiffuse = sqrt(max0(finalDiffuse));

    colorRgb *= finalDiffuse;
    colorRgb += lightHighlight;
    colorRgb *= pow2(1.0 - atmDarknessFactor());
}

void ApplyNovariumFog(inout vec3 colorRgb, NovariumPalette pal, vec3 playerPos, float lViewPos, float VdotU, float VdotS, float dither) {
    if (atmIsNether()) {
        if (atmIsEyeInLava()) {
            float lFog = clamp01(1.0 - exp(-sqrt(max0(lViewPos * 0.35)) * 0.55));
            colorRgb = mix(colorRgb, vec3(0.95, 0.30, 0.04), lFog);
            return;
        }
        vec3 netherColor = atmNetherColor();
        float worldY = playerPos.y + atmCameraPos().y;
        float lavaHaze = exp(-abs(worldY - 32.0) * 0.045) * (1.0 - exp(-lViewPos * 0.018)) * 0.25;
        vec3 hazeColor = netherColor + vec3(0.28, 0.10, 0.02);
        colorRgb = mix(colorRgb, hazeColor, clamp01(lavaHaze));

        float farM = min(max(atmRenderDistance(), 64.0), 256.0);
        float lPos = max(length(playerPos.xz), abs(playerPos.y));
        float nFog = clamp01(mix(lPos / farM, min1(lPos / min(farM, 192.0)), 0.5));
        if (nFog > 0.005 + 0.0025 * dither) {
            colorRgb = mix(colorRgb, netherColor, nFog);
        }
        return;
    }

    if (atmIsEnd()) {
        float worldY = playerPos.y + atmCameraPos().y;
        float voidDepth = smoothstep(46.0, 2.0, worldY) * (1.0 - exp(-lViewPos * 0.016)) * 0.52;
        vec3 voidCol = mix(vec3(0.06, 0.035, 0.12), vec3(0.11, 0.032, 0.14), atmEndDragonFactor());
        colorRgb = mix(colorRgb, voidCol, clamp01(voidDepth));

        float renderDist = max(atmRenderDistance(), 64.0);
        float lPos = max(length(playerPos.xz), abs(playerPos.y));
        float endDistFog = 1.0 - exp(-pow2(lPos / renderDist) * 1.45);
        float bRatio = length(playerPos.xz) / renderDist;
        float bFog = 1.0 - exp(-3.0 * pow2(pow2(pow2(pow2(bRatio)))));
        float endFog = clamp01(max(endDistFog * 0.42, bFog));
        if (endFog > 0.005 + 0.0025 * dither) {
            vec3 horizonTarget = atmSkyColor() * 0.58 + vec3(0.02, 0.012, 0.04) * atmEndFlash();
            colorRgb = mix(colorRgb, horizonTarget, endFog);
        }
        return;
    }

    // 1. Underwater Depth Absorption
    if (atmIsEyeInWater()) {
        float waterFog = 1.0 - exp(-lViewPos / 32.0);
        colorRgb = mix(colorRgb, atmWaterFogColor(), clamp01(waterFog * 0.92));
    }

    // 2. Atmospheric Distance + Low-Altitude Haze
    float renderDist = max(atmRenderDistance(), 64.0);
    float rain = atmRainFactor();
    float worldY = playerPos.y + atmCameraPos().y;
    float lowMask = exp(-max0(worldY - 62.0) * 0.022);
    float hazeDensity = mix(0.0022, 0.0052, rain) * (0.35 + 0.65 * lowMask) * min1(192.0 / renderDist);
    float caveFactor = GetCaveFactor();
    float distHaze = (1.0 - exp(-lViewPos * hazeDensity)) * (0.28 + 0.72 * sqrt1(atmEyeBrightnessM())) * (1.0 - caveFactor);

    if (distHaze > 0.001) {
        float nightWeight = atmNightFactor();
        float sunBias = clamp01(VdotS * 0.5 + 0.5) * atmSunVisibility();
        vec3 hazeDayCol = mix(pal.dayHorizonCol, pal.sunsetGlowCol * 0.68, (1.0 - atmNoonFactor()) * sunBias);
        vec3 hazeNightCol = pal.nightHorizonCol * 1.35;
        vec3 hazeCol = mix(hazeNightCol, hazeDayCol, clamp01(1.0 - nightWeight * 0.92));
        colorRgb = mix(colorRgb, hazeCol, clamp01(distHaze * 0.78));
    }

    // 3. Cave Depth Fog
    if (caveFactor > 0.001) {
        float caveFog = caveFactor * (0.90 - 0.90 * exp(-lViewPos * 0.015));
        colorRgb = mix(colorRgb, pal.caveTintCol, clamp01(caveFog));
    }

    // 4. Seamless Chunk-Border Horizon Merge
    float borderRatio = length(playerPos.xz) / renderDist;
    float borderFog = 1.0 - exp(-3.0 * pow2(pow2(pow2(pow2(borderRatio)))));
    if (borderFog > 0.01 + 0.0025 * dither) {
        vec3 skyTarget = EvaluateAtmosphereSky(pal, VdotU, VdotS, dither, true, false);
        colorRgb = mix(colorRgb, skyTarget, clamp01(borderFog));
    }
}

void LinearToSRGB(inout vec3 color) {
    const vec3 k = vec3(0.055);
    color = max0(color);
    color = mix((vec3(1.0) + k) * pow(max(color, vec3(0.0001)), vec3(1.0 / 2.4)) - k, 12.92 * color, lessThan(color, vec3(0.0031308)));
}

void ApplyNovariumTonemap(inout vec3 color) {
    vec3 lin = pow(max0(color), vec3(2.2)) * 0.85;
    float lum = GetLuminance(lin);
    // Warm incandescent rolloff only on ultra-bright emitters (keeps neon portals rich)
    float coreDesat = smoothstep(3.2, 16.0, lum) * 0.35;
    lin = mix(lin, vec3(lum), coreDesat);

    // Narkowicz ACES Filmic curve
    vec3 mapped = (lin * (2.51 * lin + 0.03)) / (lin * (2.43 * lin + 0.59) + 0.14);
    mapped = clamp01(mapped);
    LinearToSRGB(mapped);
    color = clamp01(mapped);
}

void ApplyNovariumColorGrade(inout vec3 color) {
    float luma = GetLuminance(color);
    float cMax = max(color.r, max(color.g, color.b));
    float cMin = min(color.r, min(color.g, color.b));
    float sat = (cMax > 1e-4) ? ((cMax - cMin) / cMax) : 0.0;

    float lumaMask = smoothstep(0.03, 0.22, luma);
    float vibGain = 1.0 + (1.0 - sat) * 0.16 * lumaMask;
    vec3 graded = mix(vec3(luma), color, vibGain);
    graded = mix(graded, graded * graded * (3.0 - 2.0 * graded), 0.08);
    color = clamp01(graded);
}

vec3 ComputeWindSway(vec3 pos, float t) {
    float gust = 0.55 + 0.45 * sin(t * 0.55 + pos.x * 0.22 - pos.z * 0.18);
    float swayX = sin(t * 2.15 + pos.x * 1.45 + pos.y * 0.85) * 0.65
                + cos(t * 3.70 - pos.z * 1.85) * 0.35;
    float swayY = sin(t * 1.65 + pos.x * 0.90 + pos.z * 0.90) * 0.22;
    float swayZ = cos(t * 1.95 + pos.z * 1.55 - pos.x * 0.75 + pos.y * 0.60) * 0.65
                + sin(t * 3.30 + pos.x * 1.60) * 0.35;
    return vec3(swayX, swayY, swayZ) * (0.042 * gust);
}

void ApplyNovariumVertexWave(inout vec3 pos, vec3 worldPos, uint matId, float skyLightNorm) {
    float outdoorWeight = clamp((skyLightNorm - 0.86) * 9.0, 0.0, 1.0);
    float t = atmTime();
    if (matId == MAT_FOLIAGE) {
        float waveMask = atmIsNether() ? 0.72 : outdoorWeight;
        if (fract(worldPos.y) > 0.05 && waveMask > 0.001) {
            vec3 w = ComputeWindSway(worldPos * vec3(1.0, 0.55, 1.0), t * 1.35);
            pos.x += w.x * 1.85 * waveMask;
            pos.z += w.z * 2.15 * waveMask;
        }
    } else if (matId == MAT_LEAVES) {
        float snowStiff = 1.0 - atmInSnowy() * 0.65;
        if (outdoorWeight > 0.001) {
            vec3 w = ComputeWindSway(worldPos * 0.72, t * 1.15);
            pos += w * vec3(1.15, 0.75, 1.45) * (outdoorWeight * snowStiff);
        }
    } else if (matId == MAT_WATER) {
        if (fract(worldPos.y + 0.005) > 0.05) {
            float waterMask = smoothstep(0.45, 0.95, skyLightNorm);
            if (waterMask > 0.001) {
                float wt = t * 3.25;
                float wave = sin(wt * 1.35 + worldPos.x * 1.8 - worldPos.z * 1.2)
                           + cos(wt * 1.05 - worldPos.z * 2.1 + worldPos.x * 0.9) * 0.75;
                pos.y += wave * 0.023 * waterMask;
            }
        }
    } else if (matId == MAT_LAVA) {
        if (fract(worldPos.y + 0.005) > 0.06) {
            float lt = t * 2.75;
            float wave = sin(lt * 1.35 + worldPos.x * 1.65 - worldPos.z * 1.15) * 0.65
                       + cos(lt * 1.05 + worldPos.z * 1.95 + worldPos.x * 0.95) * 0.55
                       + sin(lt * 2.10 + (worldPos.x + worldPos.z) * 1.25) * 0.28;
            pos.y += wave * 0.036;
        }
    }
}

#endif
