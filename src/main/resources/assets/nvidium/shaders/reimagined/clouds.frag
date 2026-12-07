#version 460
#extension GL_ARB_shading_language_include : enable

#import <nvidium:reimagined/common.glsl>

layout(location = 0) out vec4 fragColor;
noperspective in vec2 texCoord;

layout(binding = 0) uniform sampler2D noisetex;
layout(binding = 1) uniform sampler2D depthtex0;

float EvaluateFluffyDensity(vec3 pos, float cloudBottom, float cloudTop, float rain, float fineFade) {
    float hNorm = clamp01((pos.y - cloudBottom) / (cloudTop - cloudBottom));
    if (hNorm <= 0.001 || hNorm >= 0.999) return 0.0;

    float windT = atmSyncedTime();
    vec2 wind = vec2(windT * 1.4, -windT * 0.75);
    vec2 pXZ = pos.xz + wind;
    vec2 shear = vec2(hNorm * 10.0, -hNorm * 6.0);

    float nMacro = textureLod(noisetex, pXZ * 0.00052, 0.0).r;
    float nMid   = textureLod(noisetex, (pXZ + wind * 0.25 + shear) * 0.00125 + vec2(0.31, 0.57), 0.0).g;
    float nFine  = textureLod(noisetex, (pXZ - wind * 0.35 + vec2(pos.y * 0.45, -pos.y * 0.35)) * 0.0026 + vec2(0.13, 0.81), 0.0).r;

    float baseRound = smoothstep(0.0, 0.16, hNorm) * smoothstep(1.0, 0.24, hNorm);
    float fineWeight = 0.14 * fineFade;
    float fbm = nMacro * (0.56 + (0.14 - fineWeight) * 0.5) + nMid * (0.30 + (0.14 - fineWeight) * 0.5) + nFine * fineWeight;
    float coverage = mix(0.54, 0.28, rain);
    return smoothstep(coverage, coverage + 0.30, fbm * (0.45 + 0.55 * baseRound)) * baseRound * mix(1.05, 1.40, rain);
}

bool EvaluateBlockyMask(vec3 pos, float cloudBottom, float cloudTop, float rain) {
    float centerY = 0.5 * (cloudBottom + cloudTop);
    float halfH = 0.5 * (cloudTop - cloudBottom);
    float vDist = abs(pos.y - centerY) / halfH;
    if (vDist >= 1.0) return false;

    const float cellSize = 8.0;
    vec2 shifted = pos.xz + vec2(atmSyncedTime() * 1.1, -atmSyncedTime() * 0.5);
    vec2 cellIdx = floor(shifted / cellSize);
    vec2 cellCenter = (cellIdx + 0.5) * cellSize;

    float macro = textureLod(noisetex, cellCenter * 0.00072, 0.0).b;
    vec2 rotCell = mat2(0.8, 0.6, -0.6, 0.8) * cellCenter;
    float breakup = smoothstep(0.28, 0.82, textureLod(noisetex, rotCell * 0.00145 + vec2(0.37, 0.19), 0.0).r);
    float field = macro * breakup;
    float thresh = mix(0.46, 0.14, rain) + pow(vDist, 4.0) * 0.40;
    return field > thresh;
}

void main() {
    if (!atmCloudsEnabled() || !atmIsOverworld()) discard;

    float z0 = texelFetch(depthtex0, ivec2(gl_FragCoord.xy), 0).r;
    float lViewPosM = 1e6;
    if (z0 < 0.999999) {
        vec4 zView = invProjMat * vec4(texCoord * 2.0 - 1.0, z0 * 2.0 - 1.0, 1.0);
        zView /= zView.w;
        lViewPosM = length(zView.xyz);
    }

    vec4 viewRay = invProjMat * vec4(texCoord * 2.0 - 1.0, 1.0, 1.0);
    viewRay /= viewRay.w;
    vec3 nPlayerPos = normalize((invViewMat * vec4(viewRay.xyz, 0.0)).xyz);
    if (abs(nPlayerPos.y) < 0.003) discard;

    bool realistic = atmRealisticClouds();
    float cloudBottom = realistic ? 248.0 : 252.0;
    float cloudTop    = realistic ? 296.0 : 261.0;

    vec3 cameraPos = atmCameraPos();
    float tA = (cloudBottom - cameraPos.y) / nPlayerPos.y;
    float tB = (cloudTop - cameraPos.y) / nPlayerPos.y;
    float tMin = max(min(tA, tB), 0.0);
    float tMax = max(tA, tB);
    if (tMax <= 0.0 || tMin > lViewPosM) discard;

    float renderDist = max(atmRenderDistance(), 128.0);
    float maxHorizDist = realistic ? max(renderDist * 3.5, 1280.0) : max(renderDist * 2.2, 680.0);
    float tHorizonCap = maxHorizDist / max(length(nPlayerPos.xz), 0.01);
    float tEnd = min(min(tMax, lViewPosM), tHorizonCap);
    if (tEnd <= tMin) discard;

    // Interleaved Gradient Noise jitter eliminates card-stacking and Bayer grid slices
    float ign = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    float dither = ign;
    float rain = atmRainFactor();
    float sunVis = atmSunVisibility();
    float noon = atmNoonFactor();
    float VdotU = nPlayerPos.y;
    float VdotS = dot(nPlayerPos, atmSunDir());
    float VdotL = dot(nPlayerPos, atmLightDir());
    NovariumPalette pal = BuildNovariumPalette();

    float isSky = (z0 >= 0.999999) ? 1.0 : 0.0;
    float aboveLayer = clamp01((cameraPos.y - cloudBottom) * 0.04);
    float blendMask = mix(isSky, 1.0, 0.45 * max(aboveLayer, rain * rain));
    vec3 skyBacking = EvaluateAtmosphereSky(pal, VdotU, VdotS, dither, !atmIsEyeInWater(), false);

    if (realistic) {
        float span = tEnd - tMin;
        int steps = clamp(int(span / 2.6), 24, 34);
        float stepLen = span / float(steps);
        float fineFade = smoothstep(14.0, 4.0, stepLen);
        vec3 rayStep = nPlayerPos * stepLen;
        vec3 pos = cameraPos + nPlayerPos * (tMin + stepLen * ign);

        vec3 sunDir = atmLightDir();
        float fwd = clamp01(VdotL * 0.5 + 0.5);
        float silverLining = pow(clamp01(VdotL), 6.0) * 1.15 + pow(fwd, 2.0) * 0.25;
        vec3 rimTint = mix(
            vec3(0.32, 0.44, 0.72),
            mix(vec3(1.65, 0.85, 0.42), vec3(1.45, 1.38, 1.24), noon),
            sunVis
        ) * (1.0 - 0.72 * rain);

        vec3 sunlitBase = pal.cloudSunCol * 1.10;
        vec3 shadowBase = mix(pal.cloudShadowCol * 0.88, vec3(0.14, 0.16, 0.22), rain * 0.65);

        vec3 accumCol = vec3(0.0);
        float transmittance = 1.0;

        for (int i = 0; i < steps; i++) {
            float horizDist = length((pos - cameraPos).xz);
            if (horizDist > maxHorizDist) break;

            float d = EvaluateFluffyDensity(pos, cloudBottom, cloudTop, rain, fineFade);
            if (d > 0.004) {
                float hNorm = clamp01((pos.y - cloudBottom) / (cloudTop - cloudBottom));
                float sunOcc = EvaluateFluffyDensity(pos + sunDir * 14.0, cloudBottom, cloudTop, rain, fineFade);
                float lightTrans = exp(-sunOcc * 2.5) * (0.32 + 0.68 * smoothstep(0.0, 0.85, hNorm));

                vec3 sampleCol = mix(shadowBase, sunlitBase, clamp01(lightTrans));
                sampleCol += rimTint * silverLining * exp(-sunOcc * 1.5) * (0.4 + 0.6 * (1.0 - d));

                float distRatio = clamp01((maxHorizDist - horizDist) / (maxHorizDist * 0.45));
                float fadeFactor = smoothstep(0.0, 1.0, distRatio);
                sampleCol = mix(skyBacking, sampleCol, fadeFactor * mix(0.92, 0.78, 1.0 - blendMask));

                float sampleExt = 1.0 - exp(-d * stepLen * 0.088);
                float weight = transmittance * sampleExt;
                accumCol += sampleCol * weight;
                transmittance *= (1.0 - sampleExt);
                if (transmittance < 0.03) break;
            }
            pos += rayStep;
        }

        float cloudAlpha = clamp01(1.0 - transmittance);
        cloudAlpha *= (1.0 - GetCaveFactor()) * (0.55 + 0.45 * blendMask);
        if (cloudAlpha <= 0.004) discard;

        vec3 finalRgb = accumCol / max(1.0 - transmittance, 1e-4);
        finalRgb *= pow2(1.0 - atmDarknessFactor());
        ApplyNovariumTonemap(finalRgb);
        fragColor = vec4(finalRgb, cloudAlpha);
    } else {
        float span = tEnd - tMin;
        int steps = clamp(int(span / 4.0), 12, 24);
        float stepLen = span / float(steps);
        vec3 rayStep = nPlayerPos * stepLen;
        vec3 pos = cameraPos + nPlayerPos * (tMin + stepLen * ign);

        vec4 blocky = vec4(0.0);
        for (int i = 0; i < steps; i++) {
            float horizDist = length((pos - cameraPos).xz);
            if (horizDist > maxHorizDist) break;
            if (EvaluateBlockyMask(pos, cloudBottom, cloudTop, rain)) {
                float topShade = pow(clamp01((pos.y - cloudBottom) / (cloudTop - cloudBottom)), 0.75);
                vec3 col = pal.cloudShadowCol * (0.94 - 0.30 * topShade) + pal.cloudSunCol * (0.14 + 0.86 * topShade);
                float distRatio = clamp01((maxHorizDist - horizDist) / maxHorizDist);
                col = mix(skyBacking, col, pow2(distRatio) * 0.80);
                col *= pow2(1.0 - atmDarknessFactor());
                blocky.rgb = col;
                blocky.a = sqrt1(clamp01(distRatio * 1.4)) * (0.55 + 0.45 * blendMask) * (1.0 - GetCaveFactor());
                break;
            }
            pos += rayStep;
        }

        if (blocky.a <= 0.003) discard;
        ApplyNovariumTonemap(blocky.rgb);
        fragColor = vec4(blocky.rgb, clamp01(blocky.a));
    }
}
