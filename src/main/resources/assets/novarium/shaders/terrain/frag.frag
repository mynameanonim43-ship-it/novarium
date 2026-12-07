#version 460
#extension GL_ARB_shading_language_include : enable
#pragma optionNV(unroll all)
#define UNROLL_LOOP
#extension GL_NV_gpu_shader5 : require
#extension GL_NV_bindless_texture : require
#extension GL_NV_shader_buffer_load : require

//#extension GL_NV_conservative_raster_underestimation : enable

#extension GL_NV_fragment_shader_barycentric : require


#import <novarium:occlusion/scene.glsl>
#import <novarium:terrain/vertex_format.glsl>
#ifdef REIMAGINED_SHADERS
#import <novarium:novarium/common.glsl>
#endif




layout(location = 0) out vec4 colour;
#if defined(RENDER_FOG) || defined(TRANSLUCENT_PASS) || defined(REIMAGINED_SHADERS)
layout(location = 1) in Interpolants {
    #ifdef RENDER_FOG
    float fogLerp;
    #endif
    #ifdef TRANSLUCENT_PASS
    vec2 uv;
    vec3 v_colour;
    #endif
    #ifdef REIMAGINED_SHADERS
    vec3 playerPos;
    #ifdef TRANSLUCENT_PASS
    vec3 faceNormal;
    vec3 lmAndMat;
    #endif
    #endif
};
#endif


layout(binding = 1) uniform sampler2D tex_light;

vec4 sampleLight(vec2 uv) {
    //Its divided by 16 to match sodium/vanilla (it can never be 1 which is funny)
    return vec4(texture(tex_light, uv).rgb, 1);
}

vec3 computeMultiplier(Vertex V) {
    vec4 tint = decodeVertexColour(V);
    tint *= sampleLight(decodeLightUV(V));
    tint *= tint.w;
    return tint.xyz;
}


Vertex V0;
Vertex Vp;
Vertex V2;
void computeOutputColour(inout vec3 colour) {
    vec3 multiplier = gl_BaryCoordNV.x*computeMultiplier(V0) + gl_BaryCoordNV.y*computeMultiplier(Vp) + gl_BaryCoordNV.z*computeMultiplier(V2);
    colour *= multiplier;
}

#ifdef RENDER_FOG
//2 ways to do it, either use an interpolation, or screenspace reversal, screenspace reversal is better when many many vertices
// however interpolation increases ISBE
void applyFog(inout vec3 colour) {
    /*
    //Reverse the transformation and compute the original position
    vec4 clip = (MVPInv * vec4((gl_FragCoord.xy/screenSize)-1, gl_FragCoord.z*2-1, 1));
    vec3 pos = clip.xyz/clip.w;
    float fogLerp = clamp(computeFogLerp(pos, isCylindricalFog, fogStart, fogEnd) * fogColour.a, 0,1);
    colour = mix(colour, fogColour.rgb, fogLerp);
    */
    colour = mix(colour, fogColour.rgb, fogLerp);
}
#endif


#ifdef REIMAGINED_SHADERS
float nvHash(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

float nvNoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = nvHash(i);
    float b = nvHash(i + vec2(1.0, 0.0));
    float c = nvHash(i + vec2(0.0, 1.0));
    float d = nvHash(i + vec2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

float nvFbm(vec2 p) {
    const mat2 rot = mat2(0.8, 0.6, -0.6, 0.8);
    float v = 0.0;
    float a = 0.54;
    v += a * nvNoise(p);
    p = rot * p * 2.05;
    a = 0.30;
    v += a * nvNoise(p);
    p = rot * p * 2.08;
    a = 0.16;
    v += a * nvNoise(p);
    return v;
}

float nvWaterHeight(vec2 p, float t, float rainFactor) {
    float swellA = sin(p.x * 1.35 + p.y * 0.58 + t * 2.15) * 0.34;
    float swellB = sin(-p.x * 0.78 + p.y * 1.62 - t * 1.75) * 0.28;
    float n0 = (nvNoise(p * 1.65 + vec2(t * 0.78, -t * 0.58)) - 0.5) * 0.72;
    float n1 = (nvNoise((mat2(0.8, 0.6, -0.6, 0.8) * p) * 3.45 - vec2(t * 1.15, t * 0.82)) - 0.5) * 0.40;
    float rainChop = rainFactor * (nvNoise(p * 6.8 + vec2(t * 2.4, -t * 2.7)) - 0.5) * 0.42;
    return swellA + swellB + n0 + n1 + rainChop;
}

vec3 nvComputeRealisticLava(vec3 wp, vec3 nrm, float t, vec3 rawTex) {
    bool isTop = abs(nrm.y) > 0.5;
    vec2 p = isTop ? wp.xz : (abs(nrm.x) > 0.5 ? wp.zy : wp.xy);
    vec2 drift  = isTop ? vec2(t * 0.32, -t * 0.24) : vec2(t * 0.14, -t * 1.15);
    vec2 drift2 = isTop ? vec2(-t * 0.22, t * 0.28) : vec2(-t * 0.12, -t * 1.45);

    vec2 w0 = vec2(
        nvFbm(p * 0.78 + drift),
        nvFbm(p * 0.82 + vec2(4.7, 2.3) + drift2)
    );
    float body = nvFbm(p * 0.98 + w0 * 2.05 + drift * 1.25);
    float crackField = nvFbm(p * 1.65 - w0 * 1.85 + drift2 * 1.35);
    float crack = pow(clamp01(1.0 - abs(crackField * 2.0 - 1.0)), 2.25);

    float boil = nvNoise(p * 2.4 + w0 * 1.6 + vec2(0.0, t * 0.85));
    float bubble = smoothstep(0.62, 0.94, boil) * (0.55 + 0.45 * sin(t * 4.2 + p.x * 2.1 - p.y * 1.9));

    float texLum = GetLuminance(rawTex);
    float pulse = 0.90 + 0.10 * sin(t * 3.4 + body * 5.5 + p.x * 0.9 - p.y * 0.8);
    float heat = clamp01(body * 0.60 + crack * 0.36 + bubble * 0.22 + texLum * 0.14);

    vec3 basaltCrust   = vec3(0.11, 0.030, 0.018);
    vec3 crimsonEmber  = vec3(0.90, 0.11, 0.015);
    vec3 moltenOrange  = vec3(1.98, 0.58, 0.045);
    vec3 brightCore    = vec3(3.25, 1.75, 0.34);

    vec3 col = mix(basaltCrust, crimsonEmber, smoothstep(0.24, 0.52, heat));
    col = mix(col, moltenOrange, smoothstep(0.48, 0.76, heat));
    col = mix(col, brightCore, smoothstep(0.72, 0.95, heat));
    col += vec3(1.55, 0.55, 0.08) * (pow2(crack) * 0.60 + bubble * 0.38);
    return col * pulse;
}
#endif

layout(binding = 0) uniform sampler2D tex_diffuse;
void main() {
    #ifndef TRANSLUCENT_PASS
    uint quadId = uint(gl_PrimitiveID)>>1;
    bool triangle0 = uint((gl_PrimitiveID)&1)==0;
    uvec3 TRI_INDICIES = triangle0?uvec3(0,1,2):uvec3(2,3,0);
    V0 = terrainData[(quadId<<2)+TRI_INDICIES.x];
    Vp = terrainData[(quadId<<2)+TRI_INDICIES.y];
    V2 = terrainData[(quadId<<2)+TRI_INDICIES.z];
    #endif


    #ifdef TRANSLUCENT_PASS
    #ifdef REIMAGINED_SHADERS
    if (atmEnabled()) {
        vec3 nPlayerDir = normalize(playerPos);
        float lViewPos = length(playerPos);
        vec3 surfNormal = (dot(faceNormal, faceNormal) > 1e-6) ? normalize(faceNormal) : vec3(0.0, 1.0, 0.0);
        if (dot(surfNormal, nPlayerDir) > 0.0) surfNormal = -surfNormal;

        vec2 lmCoord = clamp(lmAndMat.xy, 0.0, 1.0);
        uint matId = uint(lmAndMat.z + 0.5);

        colour = texture(tex_diffuse, uv, 0);
        float dither = Bayer8(gl_FragCoord.xy);
        float fresnel = clamp(1.0 + dot(surfNormal, nPlayerDir), 0.0, 1.0);
        NovariumPalette pal = BuildNovariumPalette();

        float smoothnessG = 0.0;
        float highlightMult = 1.0;
        float emission = 0.0;
        float reflectMult = 0.0;
        float baseAlpha = colour.a;
        bool skipLighting = false;

        if (matId == MAT_WATER) {
            lmCoord.y = min(lmCoord.y * 1.07, 1.0);
            if (atmRealisticFluids()) {
                vec3 wpFull = playerPos + atmCameraPos();
                float rainF = atmRainFactor();
                float t = atmTime();

                vec3 biomeWater = max(v_colour, vec3(0.04)) * vec3(0.26, 0.62, 0.72) + vec3(0.03, 0.18, 0.28);
                colour.rgb = mix(vec3(0.06, 0.32, 0.44), biomeWater, 0.72);

                if (abs(surfNormal.y) > 0.7 && !atmIsEyeInWater()) {
                    const float e = 0.08;
                    float hC = nvWaterHeight(wpFull.xz, t, rainF);
                    float hX = nvWaterHeight(wpFull.xz + vec2(e, 0.0), t, rainF);
                    float hZ = nvWaterHeight(wpFull.xz + vec2(0.0, e), t, rainF);
                    vec2 grad = vec2(hC - hX, hC - hZ) / e;

                    float cVal = nvNoise(wpFull.xz * 2.0 + vec2(t * 0.72, -t * 0.56));
                    float caustic = pow(clamp01(1.0 - abs(cVal * 2.0 - 1.0)), 3.6);
                    float causticSun = smoothstep(0.35, 0.95, lmCoord.y) * atmSunVisibility() * (1.0 - 0.7 * rainF);
                    colour.rgb += vec3(0.10, 0.28, 0.34) * caustic * causticSun * 0.42;

                    float distFade = exp(-lViewPos * 0.014);
                    float rippleStr = (0.082 + 0.042 * rainF) * distFade * (1.0 - 0.55 * fresnel);
                    surfNormal = normalize(surfNormal + vec3(grad.x, 0.0, grad.y) * rippleStr);
                    fresnel = clamp(1.0 + dot(surfNormal, nPlayerDir), 0.0, 1.0);
                } else if (!atmIsEyeInWater()) {
                    vec2 pSide = (abs(surfNormal.x) > 0.5) ? wpFull.zy : wpFull.xy;
                    float s0 = nvNoise(vec2(pSide.x * 2.8, pSide.y * 1.4 - t * 2.35));
                    float s1 = nvNoise(vec2(pSide.x * 2.8 + 0.15, pSide.y * 1.4 - t * 2.35));
                    vec3 tanU = (abs(surfNormal.x) > 0.5) ? vec3(0.0, 0.0, 1.0) : vec3(1.0, 0.0, 0.0);
                    surfNormal = normalize(surfNormal + tanU * ((s0 - s1) * 0.35 * exp(-lViewPos * 0.02)));
                    fresnel = clamp(1.0 + dot(surfNormal, nPlayerDir), 0.0, 1.0);
                }

                smoothnessG = 0.95;
                highlightMult = 1.95;
                reflectMult = mix(0.92, 0.52, rainF);
                baseAlpha = mix(0.24, 0.90, clamp01(pow(fresnel, 2.2) * 0.88 + 0.06));
            } else {
                vec3 glColorM = v_colour;
                glColorM.g = max(glColorM.g, 0.39);
                glColorM = sqrt(max0(glColorM)) * vec3(1.0, 0.85, 0.8);
                colour.rgb = pow2(colour.rgb) * glColorM;
                colour.rgb *= (2.05 - 0.45 * lmCoord.y);

                if (abs(surfNormal.y) > 0.7 && !atmIsEyeInWater()) {
                    vec2 wp = floor((playerPos.xz + atmCameraPos().xz) * 16.0) * 0.0625;
                    float t = atmTime() * 1.6;
                    float w1 = sin(wp.x * 1.9 + wp.y * 0.7 + t * 1.15);
                    float w2 = sin(-wp.x * 0.8 + wp.y * 2.3 - t * 0.95);
                    float w3 = sin(wp.x * 1.4 - wp.y * 1.7 + t * 1.35);
                    float r1 = (w1 + w3 * 0.6) * 0.55;
                    float r2 = (w2 - w3 * 0.6) * 0.55;
                    float rippleStr = (0.032 + 0.020 * atmRainFactor()) * (1.0 - 0.65 * fresnel);
                    surfNormal = normalize(surfNormal + vec3(r1, 0.0, r2) * rippleStr);
                    fresnel = clamp(1.0 + dot(surfNormal, nPlayerDir), 0.0, 1.0);
                }

                smoothnessG = 0.88;
                highlightMult = 1.4;
                reflectMult = mix(0.82, 0.42, atmRainFactor());
                baseAlpha = mix(0.54, 0.88, clamp01(pow2(fresnel) * 0.78 + 0.12));
            }
        } else {
            colour.rgb *= v_colour;
            if (matId == MAT_GLASS_ICE) {
                smoothnessG = 0.72;
                highlightMult = 1.0;
                reflectMult = 0.38;
                baseAlpha = max(colour.a, 0.25);
            } else if (matId == MAT_LAVA) {
                if (atmRealisticFluids()) {
                    skipLighting = true;
                    colour.rgb = nvComputeRealisticLava(playerPos + atmCameraPos(), surfNormal, atmTime(), colour.rgb);
                } else {
                    emission = GetLuminance(colour.rgb) * 5.2 + 0.65;
                }
            } else if (matId == MAT_NETHER_PORTAL) {
                skipLighting = true;
                vec3 wp = playerPos + atmCameraPos();
                vec2 pUV = (abs(surfNormal.x) > 0.5) ? wp.zy : wp.xy;
                vec2 viewTan = (abs(surfNormal.x) > 0.5) ? nPlayerDir.zy : nPlayerDir.xy;
                float viewDot = max(abs(dot(nPlayerDir, surfNormal)), 0.28);
                vec2 pShift = viewTan / viewDot;

                float t = atmTime();
                vec2 warp = vec2(
                    nvFbm(pUV * 1.15 + vec2(0.0, -t * 0.42)),
                    nvFbm(pUV * 1.15 + vec2(5.2, 1.3 - t * 0.34))
                );
                float deepLayer = nvFbm((pUV + pShift * 0.42) * 1.45 + warp * 1.75 + vec2(t * 0.16, -t * 0.52));
                float surfLayer = nvFbm((pUV + pShift * 0.12) * 2.15 + warp * 2.40 + vec2(-t * 0.22, -t * 0.72));
                float ridge = 1.0 - abs(surfLayer * 2.0 - 1.0);
                float filaments = pow(clamp01(ridge), 3.0);
                float sparkVal = nvNoise((pUV + pShift * 0.58) * 6.2 + vec2(0.0, -t * 1.30) + warp * 1.35);
                float sparks = smoothstep(0.83, 0.96, sparkVal);

                float vanTex = smoothstep(0.35, 0.92, max(colour.b, colour.r));
                float energy = clamp01(deepLayer * 0.50 + surfLayer * 0.35 + vanTex * 0.18);

                vec3 deepVoid = vec3(0.032, 0.004, 0.13);
                vec3 royalViolet = vec3(0.30, 0.025, 0.76);
                vec3 arcaneMagenta = vec3(1.12, 0.12, 1.62);
                vec3 portalCol = mix(deepVoid, royalViolet, smoothstep(0.16, 0.58, energy));
                portalCol = mix(portalCol, arcaneMagenta, smoothstep(0.50, 0.88, energy));
                portalCol += vec3(1.55, 0.48, 2.15) * filaments * 0.85;
                portalCol += vec3(1.90, 0.95, 2.45) * sparks * 0.75;
                portalCol += vec3(0.36, 0.07, 0.82) * pow2(fresnel);

                float breathe = 0.92 + 0.08 * sin(t * 2.4 + pUV.y * 1.1);
                colour.rgb = portalCol * breathe;
                baseAlpha = clamp(0.66 + energy * 0.24 + filaments * 0.14 + pow2(fresnel) * 0.12, 0.65, 0.95);
            } else if (matId == MAT_EMISSIVE) {
                emission = GetLuminance(colour.rgb) * 1.8;
            }
        }

        vec3 shadowMult = vec3(0.0);
        if (skipLighting) {
            colour.rgb *= pow2(1.0 - atmDarknessFactor());
        } else {
            ApplyNovariumLighting(colour.rgb, pal, playerPos, lViewPos, surfNormal, lmCoord, 0, smoothnessG, highlightMult, emission, shadowMult);
        }

        if (reflectMult > 0.001) {
            vec3 reflectDir = reflect(nPlayerDir, surfNormal);
            reflectDir.y = max(reflectDir.y, 0.02);
            vec3 skyRef = atmIsEnd()
                ? mix(vec3(0.05, 0.03, 0.11), vec3(0.28, 0.16, 0.42), pow2(max0(dot(reflectDir, atmSunDir()))))
                : EvaluateAtmosphereSky(pal, reflectDir.y, dot(reflectDir, atmSunDir()), dither, true, false);
            float skyLightFactor = pow2(clamp((lmCoord.y - 0.7) * 3.33333, 0.0, 1.0));
            skyLightFactor = max(skyLightFactor, dot(shadowMult, shadowMult) * 0.333333);
            vec3 noSkyRef = mix(pal.caveTintCol * 0.35, pal.ambientSkyCol * 0.25, lmCoord.y);
            vec3 refCol = mix(noSkyRef, skyRef, skyLightFactor);
            float fresnelMix = clamp01((pow3(fresnel) * 0.72 + 0.08) * reflectMult);
            colour.rgb = mix(colour.rgb, refCol, fresnelMix);
        }

        float VdotU = nPlayerDir.y;
        float VdotS = dot(nPlayerDir, atmSunDir());
        #ifdef RENDER_FOG
        ApplyNovariumFog(colour.rgb, pal, playerPos, lViewPos, VdotU, VdotS, dither);
        #endif
        float bRatio = length(playerPos.xz) / max(atmRenderDistance(), 64.0);
        float bFog = clamp01(1.0 - exp(-3.0 * pow2(pow2(pow2(pow2(bRatio))))));
        colour.a = baseAlpha * (1.0 - bFog);

        ApplyNovariumTonemap(colour.rgb);
        return;
    }
    #endif
    colour = texture(tex_diffuse, uv, 0);
    colour.rgb *= v_colour;
    #else
    float lodBias = hasMipping(V0)?0.0f:-8.0f;
    uint alphaCutoff = rawVertexAlphaCutoff(V0);

    vec2 uv = gl_BaryCoordNV.x*decodeVertexUV(V0) + gl_BaryCoordNV.y*decodeVertexUV(Vp) + gl_BaryCoordNV.z*decodeVertexUV(V2);
    colour = texture(tex_diffuse, uv, lodBias);
    if (colour.a < getVertexAlphaCutoff(alphaCutoff)) discard;
    colour.a = 1;

    #ifdef REIMAGINED_SHADERS
    if (atmEnabled()) {
        vec3 nPlayerDir = normalize(playerPos);
        float lViewPos = length(playerPos);
        vec3 p0 = decodeVertexPosition(V0);
        vec3 p1 = decodeVertexPosition(Vp);
        vec3 p2 = decodeVertexPosition(V2);
        vec3 rawCross = cross(p1 - p0, p2 - p0);
        vec3 faceNormal = (dot(rawCross, rawCross) > 1e-10) ? normalize(rawCross) : vec3(0.0, 1.0, 0.0);
        if (!gl_FrontFacing) faceNormal = -faceNormal;
        if (dot(faceNormal, nPlayerDir) > 0.0) faceNormal = -faceNormal;

        vec3 rawTex = colour.rgb;
        vec3 tint = gl_BaryCoordNV.x * decodeVertexColour(V0).rgb + gl_BaryCoordNV.y * decodeVertexColour(Vp).rgb + gl_BaryCoordNV.z * decodeVertexColour(V2).rgb;
        colour.rgb *= tint;

        vec2 rawLm = gl_BaryCoordNV.x * decodeLightUV(V0) + gl_BaryCoordNV.y * decodeLightUV(Vp) + gl_BaryCoordNV.z * decodeLightUV(V2);
        vec2 lmCoord = clamp((rawLm - 0.03125) * 1.06667, 0.0, 1.0);
        uint matId = decodeMaterialId(V0);

        int subsurfaceMode = 0;
        float emission = 0.0;
        float smoothnessG = 0.0;
        float highlightMult = 1.0;
        vec3 rimBonus = vec3(0.0);
        float fresnelRim = pow3(1.0 - max0(dot(faceNormal, -nPlayerDir)));
        bool skipOpaqueLighting = false;

        if (matId == MAT_FOLIAGE) {
            subsurfaceMode = 1;
        } else if (matId == MAT_LEAVES) {
            subsurfaceMode = 2;
        } else if (matId == MAT_LAVA) {
            if (atmRealisticFluids()) {
                skipOpaqueLighting = true;
                colour.rgb = nvComputeRealisticLava(playerPos + atmCameraPos(), faceNormal, atmTime(), rawTex);
            } else {
                colour.rgb *= 0.84;
                vec2 lp = floor((playerPos.xz + atmCameraPos().xz) * 16.0) * 0.0625;
                float lPulse = sin(lp.x * 0.9 + atmTime() * 0.8) * cos(lp.y * 0.9 - atmTime() * 0.6) * 0.08;
                colour.rgb = pow(max(colour.rgb, vec3(0.001)), vec3(1.0 + lPulse));
                emission = GetLuminance(colour.rgb) * 5.2 + 0.65;
            }
        } else if (matId == MAT_MAGMA) {
            float magmaMask = smoothstep(0.24, 0.42, rawTex.r - rawTex.b) * smoothstep(0.45, 0.68, rawTex.r);
            emission = magmaMask * (2.6 + rawTex.g * 2.0);
        } else if (matId == MAT_CRYING_OBSIDIAN) {
            float cryMask = smoothstep(0.14, 0.30, rawTex.b - rawTex.g) * smoothstep(0.35, 0.55, rawTex.b);
            emission = cryMask * 2.8;
        } else if (matId == MAT_SOUL_EMISSIVE) {
            float soulMask = smoothstep(0.08, 0.25, rawTex.b - rawTex.r * 0.85) * smoothstep(0.35, 0.60, max(rawTex.g, rawTex.b));
            emission = max(soulMask * 3.0, GetLuminance(rawTex) * 1.2);
        } else if (matId == MAT_OBSIDIAN) {
            float grazing = pow(1.0 - max0(dot(faceNormal, -nPlayerDir)), 5.0);
            smoothnessG = 0.74;
            highlightMult = 1.25;
            rimBonus = grazing * (atmIsEnd()
                ? mix(vec3(0.05, 0.025, 0.10), vec3(0.08, 0.025, 0.11), atmEndDragonFactor())
                : vec3(0.02, 0.01, 0.03));
        } else if (matId == MAT_PURPUR) {
            float purpurFresnel = pow(1.0 - max0(dot(faceNormal, -nPlayerDir)), 4.0);
            smoothnessG = 0.48;
            highlightMult = 0.85;
            vec3 irid = mix(vec3(0.12, 0.05, 0.20), vec3(0.06, 0.16, 0.22), sin(fresnelRim * 4.5 + faceNormal.y * 2.0) * 0.5 + 0.5);
            rimBonus = purpurFresnel * irid * 0.48;
        } else if (matId == MAT_CHORUS_FLOWER) {
            float petalMask = smoothstep(0.45, 0.75, GetLuminance(rawTex));
            float pulse = 0.82 + 0.18 * sin(atmTime() * 1.9 + dot(floor(playerPos + atmCameraPos()), vec3(0.7, 1.1, 0.9)));
            emission = petalMask * 2.1 * pulse;
        } else if (matId == MAT_END_PORTAL_FRAME) {
            float eyeMask = smoothstep(0.08, 0.22, rawTex.g - rawTex.r) * smoothstep(0.25, 0.48, rawTex.g);
            emission = eyeMask * 3.4;
        } else if (matId == MAT_DRAGON_EGG) {
            float eggMask = smoothstep(0.05, 0.18, rawTex.r + rawTex.b - rawTex.g * 1.5);
            smoothnessG = 0.65;
            highlightMult = 1.2;
            emission = eggMask * (1.8 + 0.4 * sin(atmTime() * 2.6));
            rimBonus = fresnelRim * vec3(0.22, 0.05, 0.30);
        } else if (matId == MAT_EMISSIVE) {
            emission = GetLuminance(colour.rgb) * 2.2;
        }
        #ifdef REIMAGINED_GLOWING_ORES
        else if (matId == MAT_GLOWING_ORE) {
            vec2 uv0 = decodeVertexUV(terrainData[(quadId << 2) + 0u]);
            vec2 uv1 = decodeVertexUV(terrainData[(quadId << 2) + 1u]);
            vec2 uv2 = decodeVertexUV(terrainData[(quadId << 2) + 2u]);
            vec2 uv3 = decodeVertexUV(terrainData[(quadId << 2) + 3u]);
            vec2 uvMin = min(min(uv0, uv1), min(uv2, uv3));
            vec2 uvMax = max(max(uv0, uv1), max(uv2, uv3));
            vec2 uvMid = 0.5 * (uvMin + uvMax);
            vec2 halfSize = (uvMax - uvMin) * 0.45;
            vec3 rockCol = (
                textureLod(tex_diffuse, uvMid + vec2( halfSize.x,  halfSize.y), 0.0).rgb +
                textureLod(tex_diffuse, uvMid + vec2(-halfSize.x,  halfSize.y), 0.0).rgb +
                textureLod(tex_diffuse, uvMid + vec2( halfSize.x, -halfSize.y), 0.0).rgb +
                textureLod(tex_diffuse, uvMid + vec2(-halfSize.x, -halfSize.y), 0.0).rgb
            ) * 0.25;
            vec3 colDiff = abs(rawTex - rockCol);
            float maxDif = max(colDiff.r, max(colDiff.g, colDiff.b));
            float rockChroma = max(rockCol.r, max(rockCol.g, rockCol.b)) - min(rockCol.r, min(rockCol.g, rockCol.b));
            float texChroma = max(rawTex.r, max(rawTex.g, rawTex.b)) - min(rawTex.r, min(rawTex.g, rawTex.b));
            float chromaGain = max(texChroma - rockChroma, 0.0);
            float rawLum = GetLuminance(rawTex);
            float rockLum = GetLuminance(rockCol);
            float lumDiff = abs(rawLum - rockLum);
            float oreMetric = max(maxDif, max(chromaGain * 1.35, lumDiff * 1.15));
            float oreMask = smoothstep(0.13, 0.26, oreMetric);
            if (oreMask > 0.01) {
                float darkOre = smoothstep(0.26, 0.13, rawLum);
                vec3 brightOreCol = mix(
                    pow(max(colour.rgb, vec3(0.001)), vec3(1.15)) * 1.15,
                    max(colour.rgb * 2.4, vec3(0.42, 0.34, 0.24)),
                    darkOre
                );
                colour.rgb = mix(colour.rgb, brightOreCol, oreMask);
            }
            emission = oreMask * (1.85 + max(rawLum, 0.35) * 1.10) * atmGlowingOreMult();
        }
        #endif

        float dither = Bayer8(gl_FragCoord.xy);
        NovariumPalette pal = BuildNovariumPalette();

        float wetReflectMix = 0.0;
        vec3 wetReflectCol = vec3(0.0);

        if (!skipOpaqueLighting && atmIsOverworld()) {
            vec3 wp = playerPos + atmCameraPos();
            float t = atmTime();

            // 1. Underwater Caustics on submerged sunlit terrain blocks
            if (atmIsEyeInWater() && faceNormal.y > 0.15 && lmCoord.y > 0.20) {
                vec2 cUV = wp.xz - wp.y * (atmLightDir().xz / max(atmLightDir().y, 0.38));
                float cA = 1.0 - abs(nvNoise(cUV * 1.35 + vec2(t * 0.48, -t * 0.36)) * 2.0 - 1.0);
                float cB = 1.0 - abs(nvNoise((mat2(0.8, 0.6, -0.6, 0.8) * cUV) * 1.95 - vec2(t * 0.42, t * 0.54)) * 2.0 - 1.0);
                float caustics = pow(clamp01(cA * cB * 1.35), 2.6)
                               * smoothstep(0.20, 0.88, lmCoord.y)
                               * faceNormal.y
                               * (0.22 + 0.78 * atmSunVisibility())
                               * (1.0 - 0.60 * atmRainFactor())
                               * exp(-lViewPos * 0.032);
                rimBonus += vec3(0.34, 0.68, 0.78) * caustics * 0.75;
            }

            // 2. Wet Ground, Rain Puddles & Animated Raindrop Splash Rings (100% GPU)
            float wetF = max(atmRainFactor(), atmWetness());
            if (wetF > 0.004 && matId != MAT_LAVA && matId != MAT_MAGMA && matId != MAT_EMISSIVE) {
                float wetSmooth = smoothstep1(wetF);
                float outdoorWet = smoothstep(0.84, 0.96, lmCoord.y) * wetSmooth * (1.0 - atmInSnowy());
                if (outdoorWet > 0.002) {
                    colour.rgb *= mix(1.0, 0.78, outdoorWet * (0.45 + 0.55 * max0(faceNormal.y)));
                    if (faceNormal.y > 0.72) {
                        float puddleNoise = nvFbm(wp.xz * 0.38);
                        float dryEdge = mix(0.76, 0.44, wetSmooth);
                        float puddleMask = smoothstep(dryEdge, dryEdge + 0.22, puddleNoise) * smoothstep(0.0, 0.35, outdoorWet);
                        float puddle = puddleMask * outdoorWet;
                        smoothnessG = max(smoothnessG, mix(0.28 * outdoorWet, 0.90, puddle));
                        highlightMult = max(highlightMult, mix(1.0, 1.35, outdoorWet));

                        vec3 puddleNormal = faceNormal;
                        float rainSplash = atmRainFactor();
                        if (rainSplash > 0.02 && puddle > 0.04 && lViewPos < 26.0) {
                            vec2 rCell = floor(wp.xz * 1.9);
                            vec2 rLoc = fract(wp.xz * 1.9) - 0.5;
                            float rHash = nvHash(rCell);
                            float rPhase = fract(t * 1.45 + rHash);
                            vec2 rCenter = (vec2(rHash, nvHash(rCell + 7.3)) - 0.5) * 0.42;
                            vec2 diff = rLoc - rCenter;
                            float rDist = length(diff);
                            float rRing = exp(-pow2((rDist - rPhase * 0.36) * 24.0)) * (1.0 - rPhase) * smoothstep(26.0, 12.0, lViewPos);
                            puddleNormal = normalize(faceNormal + vec3(diff.x, 0.0, diff.y) * (rRing * 1.4 * puddle * rainSplash));
                        }

                        if (puddle > 0.005) {
                            vec3 reflDir = reflect(nPlayerDir, puddleNormal);
                            reflDir.y = max(reflDir.y, 0.03);
                            wetReflectCol = EvaluateAtmosphereSky(pal, reflDir.y, dot(reflDir, atmSunDir()), dither, true, false);
                            float wetFresnel = pow3(1.0 - max0(dot(puddleNormal, -nPlayerDir)));
                            wetReflectMix = clamp01(puddle * (0.14 + 0.44 * wetFresnel));
                        }
                    }
                }
            }
        }

        vec3 shadowMult = vec3(0.0);
        if (skipOpaqueLighting) {
            colour.rgb *= pow2(1.0 - atmDarknessFactor());
        } else {
            ApplyNovariumLighting(colour.rgb, pal, playerPos, lViewPos, faceNormal, lmCoord, subsurfaceMode, smoothnessG, highlightMult, emission, shadowMult);
            colour.rgb += rimBonus;
            if (wetReflectMix > 0.002) {
                colour.rgb = mix(colour.rgb, wetReflectCol, wetReflectMix);
            }
        }

        #ifdef RENDER_FOG
        ApplyNovariumFog(colour.rgb, pal, playerPos, lViewPos, nPlayerDir.y, dot(nPlayerDir, atmSunDir()), dither);
        #endif

        ApplyNovariumTonemap(colour.rgb);
        colour.rgb = clamp01(colour.rgb + (dither - 0.5) / 255.0);
        return;
    }
    #endif

    computeOutputColour(colour.rgb);
    #endif

    #ifdef RENDER_FOG
    applyFog(colour.rgb);
    #endif
}