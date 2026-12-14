#version 460
#extension GL_ARB_shading_language_include : enable

#import <novarium:novarium/common.glsl>

layout(location = 0) out vec4 fragColor;
noperspective in vec2 texCoord;

layout(binding = 0) uniform sampler2D sceneTex;
layout(binding = 1) uniform sampler2D noisetex;
layout(binding = 2) uniform sampler2D depthtex0;

vec3 GetPortalVolumetricAura(vec3 camPos, vec3 rayDir, float maxDist, vec4 portal, float dither) {
    if (portal.w < 0.5) return vec3(0.0);
    vec3 rel = portal.xyz - camPos;
    float along = dot(rel, rayDir);
    if (along <= 0.0) return vec3(0.0);

    float camDist = length(rel);
    float closeFade = smoothstep(0.6, 2.4, camDist);
    float occFade = smoothstep(along - 0.85, along + 0.15, maxDist);
    if (closeFade <= 0.001 || occFade <= 0.001) return vec3(0.0);

    float proj = clamp(along, 0.0, min(maxDist, camDist + 1.5));
    vec3 closest = camPos + rayDir * proj;
    float dPerp = length(closest - portal.xyz);
    float pathVis = smoothstep(0.0, 2.5, maxDist) * occFade;
    float shimmer = 0.85 + 0.15 * sin(atmTime() * 2.2 + dither * 1.5);

    if (portal.w < 1.5) {
        // Nether Portal: soft pulsing purple-magenta volumetric halo in air
        float halo = exp(-dPerp * 0.72) * smoothstep(5.2, 0.6, dPerp);
        return vec3(0.68, 0.16, 0.92) * halo * closeFade * pathVis * shimmer * 0.20;
    }

    // End Portal (Option 4B Indigo-Cyan) & End Gateway (Violet-Cyan): halo + rising cosmic aura
    float baseHalo = exp(-dPerp * 0.58) * smoothstep(7.2, 0.8, dPerp);
    vec3 auraCenter = portal.xyz + vec3(0.0, 2.2, 0.0);
    float alongA = dot(auraCenter - camPos, rayDir);
    float projA = clamp(alongA, 0.0, maxDist);
    vec3 closestA = camPos + rayDir * projA;
    vec3 diffA = closestA - auraCenter;
    float auraDist = length(vec3(diffA.x, diffA.y * 0.45, diffA.z));
    float riseNoise = textureLod(noisetex, vec2(closestA.x + closestA.z, closestA.y * 0.4 - atmTime() * 0.35) * 0.08, 0.0).r;
    float risingAura = exp(-auraDist * 0.52) * smoothstep(6.8, 0.6, auraDist) * (0.55 + 0.45 * riseNoise);

    vec3 col = (portal.w < 2.5)
        ? mix(vec3(0.14, 0.48, 0.96), vec3(0.20, 0.86, 1.02), riseNoise)
        : mix(vec3(0.45, 0.24, 1.05), vec3(0.22, 0.82, 1.05), riseNoise);
    return col * (baseHalo * 0.24 + risingAura * 0.28) * closeFade * pathVis * shimmer;
}

void ApplyDragonCosmicLighting(inout vec3 color, vec3 camPos, vec3 playerPos, vec3 nPlayerPos, float lViewPos, float depth, vec3 dpx, vec3 dpy) {
    vec4 dl = atmDragonLight();
    if (dl.w <= 0.01) return;
    float flash = atmEndFlash();

    if (depth < 0.999999) {
        vec3 wp = camPos + playerPos;
        float distToDragon = length(wp - dl.xyz);
        float dragonZone = smoothstep(9.5, 2.5, distToDragon) * clamp01(dl.w);
        if (dragonZone > 0.001) {
            vec3 surfN = -nPlayerPos;
            if (dot(dpx, dpx) < 4.0 && dot(dpy, dpy) < 4.0) {
                vec3 rawCross = cross(dpx, dpy);
                if (dot(rawCross, rawCross) > 1e-10) {
                    surfN = normalize(rawCross);
                    if (dot(surfN, -nPlayerPos) < 0.0) surfN = -surfN;
                }
            }
            float darkMask = smoothstep(0.55, 0.14, GetLuminance(color));
            float bhLit = max(dot(surfN, atmSunDir()) * 0.65 + 0.35, 0.18);
            float rim = pow(1.0 - max0(dot(surfN, -nPlayerPos)), 2.2);

            vec3 cosmicTone = vec3(0.42, 0.36, 0.68) * (1.0 + flash * 0.85);
            vec3 rimTone = vec3(0.68, 0.56, 1.05) * (1.0 + flash * 1.0);
            float w = dragonZone * darkMask;
            color = color * (1.0 + w * (0.85 + 0.75 * bhLit))
                  + (cosmicTone * (0.22 + 0.32 * bhLit) + rimTone * rim * 0.48) * w;
        }
    }

    vec3 rel = dl.xyz - camPos;
    float closeFade = smoothstep(2.0, 7.0, length(rel));
    if (closeFade > 0.001) {
        float proj = clamp(dot(rel, nPlayerPos), 0.0, lViewPos);
        float dPerp = length((camPos + nPlayerPos * proj) - dl.xyz);
        float auraMask = exp(-dPerp * 0.28) * smoothstep(11.0, 1.5, dPerp) * closeFade * clamp01(dl.w);
        color = clamp01(color + vec3(0.18, 0.12, 0.34) * (1.0 + flash * 0.9) * auraMask * 0.35);
    }
}

void main() {
    vec2 uv = texCoord;
    float voidDanger = 0.0;
    if (atmIsEyeInWater()) {
        uv += 0.0007 * sin((texCoord.x + texCoord.y) * 25.0 + atmTime() * 3.0);
        uv = clamp(uv, vec2(0.001), vec2(0.999));
    } else if (atmIsEyeInLava()) {
        uv.x += 0.0012 * sin(texCoord.y * 32.0 + atmTime() * 4.5);
        uv = clamp(uv, vec2(0.001), vec2(0.999));
    } else if (atmIsEnd() && atmEndMistEnabled()) {
        voidDanger = smoothstep(36.0, -4.0, atmCameraPos().y);
        if (voidDanger > 0.001) {
            vec2 toCenter = uv - 0.5;
            float edge = smoothstep(0.18, 0.72, length(toCenter));
            float ripple = sin(length(toCenter) * 28.0 - atmTime() * 4.2) * 0.0022;
            uv += normalize(toCenter + vec2(1e-5)) * (ripple * voidDanger * edge);
            uv = clamp(uv, vec2(0.001), vec2(0.999));
        }
    }

    vec3 color = texture(sceneTex, uv).rgb;
    if (voidDanger > 0.001) {
        vec2 toCenter = uv - 0.5;
        float ca = voidDanger * smoothstep(0.20, 0.72, length(toCenter)) * 0.0045;
        color.r = texture(sceneTex, clamp(uv + toCenter * ca, vec2(0.001), vec2(0.999))).r;
        color.b = texture(sceneTex, clamp(uv - toCenter * ca, vec2(0.001), vec2(0.999))).b;
    }
    float dither = textureLod(noisetex, texCoord * atmScreenSize() / 256.0, 0.0).a;

    bool doNetherStorm = atmIsNether() && atmNetherStormEnabled() && !atmIsEyeInLava();
    bool doEndMist = atmIsEnd() && atmEndMistEnabled();
    vec4 portal0 = atmPortalLight0();
    vec4 portal1 = atmPortalLight1();
    bool doPortalAura = (portal0.w > 0.5) || (portal1.w > 0.5);
    bool doDragonGlow = atmIsEnd() && atmDragonLight().w > 0.01;

    if (doNetherStorm || doEndMist || doPortalAura || doDragonGlow) {
        float depth = textureLod(depthtex0, uv, 0.0).r;
        vec4 viewPos = invProjMat * vec4(uv * 2.0 - 1.0, (depth >= 0.999999 ? 1.0 : depth * 2.0 - 1.0), 1.0);
        if (abs(viewPos.w) > 1e-6) viewPos /= viewPos.w;
        vec3 playerPos = (invViewMat * vec4(viewPos.xyz, 0.0)).xyz;
        vec3 dpx = dFdx(playerPos);
        vec3 dpy = dFdy(playerPos);
        float lViewPos = (depth >= 0.999999) ? 160.0 : length(playerPos);
        vec3 nPlayerPos = (dot(playerPos, playerPos) > 1e-6) ? normalize(playerPos) : vec3(0.0, 0.0, 1.0);
        vec3 camPos = atmCameraPos();

        if (doNetherStorm) {
            float maxDist = min(lViewPos, 150.0);
            if (maxDist > 2.0) {
                const int steps = 14;
                float stepLen = maxDist / float(steps);
                float bayer = Bayer8(gl_FragCoord.xy);
                float t = stepLen * bayer;
                float accum = 0.0;
                float tWind = atmTime() * 0.012;

                for (int i = 0; i < steps; i++) {
                    vec3 wp = camPos + nPlayerPos * t;
                    float n1 = textureLod(noisetex, wp.xz * 0.0055 + vec2(tWind, tWind * 0.45), 0.0).r;
                    float n2 = textureLod(noisetex, vec2(wp.x - wp.z, wp.y * 1.35) * 0.0045 - vec2(tWind * 0.6, tWind * 0.85), 0.0).g;
                    float ash = smoothstep(0.28, 0.86, n1 * n2);
                    float altBand = 1.0 - min1(abs(wp.y - 68.0) / 76.0);
                    float distFade = smoothstep(14.0, 52.0, t) * sqrt1(max0(1.0 - t / 150.0));
                    accum += ash * (0.35 + 0.65 * altBand) * distFade;
                    t += stepLen;
                }

                float stormAlpha = clamp(accum * 0.085, 0.0, 0.24);
                vec3 stormCol = atmNetherColor() * 1.45;
                ApplyNovariumTonemap(stormCol);
                color = mix(color, stormCol, stormAlpha);
            }
        } else if (doEndMist) {
            float maxDist = min(lViewPos, 160.0);
            if (maxDist > 2.5) {
                const int steps = 12;
                float stepLen = maxDist / float(steps);
                float bayer = Bayer8(gl_FragCoord.xy);
                float t = stepLen * bayer;
                float accum = 0.0;
                float dragonF = atmEndDragonFactor();
                float tDrift = atmTime() * (0.018 + dragonF * 0.010);

                for (int i = 0; i < steps; i++) {
                    vec3 wp = camPos + nPlayerPos * t;
                    float n1 = textureLod(noisetex, vec2(wp.x * 0.005 + wp.z * 0.003, wp.y * 0.006 - tDrift), 0.0).r;
                    float n2 = textureLod(noisetex, vec2(wp.z * 0.004 - wp.x * 0.003, wp.y * 0.005 - tDrift * 1.35 + 0.37), 0.0).g;
                    float mist = smoothstep(0.32, 0.85, n1 * n2);
                    float voidLift = 1.0 - smoothstep(20.0, 130.0, wp.y);
                    float distFade = smoothstep(14.0, 48.0, t) * sqrt1(max0(1.0 - t / 160.0));
                    accum += mist * (0.45 + 0.55 * voidLift) * distFade;
                    t += stepLen;
                }

                float mistAlpha = clamp(accum * 0.055, 0.0, 0.18);
                vec3 mistCol = mix(vec3(0.20, 0.14, 0.38), vec3(0.34, 0.12, 0.40), dragonF);
                ApplyNovariumTonemap(mistCol);
                color = mix(color, mistCol, mistAlpha);
            }

            if (voidDanger > 0.001) {
                vec2 dc = uv - 0.5;
                float abyssVig = clamp01(dot(dc, dc) * 2.2) * voidDanger;
                vec3 abyssCol = mix(vec3(0.06, 0.02, 0.14), vec3(0.14, 0.02, 0.18), atmEndDragonFactor());
                color = mix(color, abyssCol, abyssVig * 0.65);
            }
        }

        if (doPortalAura) {
            vec3 aura = GetPortalVolumetricAura(camPos, nPlayerPos, lViewPos, portal0, dither)
                      + GetPortalVolumetricAura(camPos, nPlayerPos, lViewPos, portal1, dither);
            if (dot(aura, aura) > 1e-6) {
                aura = aura / (1.0 + aura);
                color = clamp01(color + aura * 0.42);
            }
        }
        if (doDragonGlow) {
            ApplyDragonCosmicLighting(color, camPos, playerPos, nPlayerPos, lViewPos, depth, dpx, dpy);
        }
    }

    if (atmBloomEnabled()) {
        float depthVal = textureLod(depthtex0, uv, 0.0).r;
        bool isFg = depthVal < 0.999999;
        float fgDamp = (atmIsOverworld() && isFg)
            ? mix(0.72, 0.35, atmSunVisibility() * (1.0 - atmRainFactor()))
            : 1.0;

        vec2 texel = 1.0 / max(atmScreenSize(), vec2(1.0));
        vec3 bloomAcc = vec3(0.0);
        const vec2 DIAG[4] = vec2[4](vec2(-1.0, -1.0), vec2(1.0, -1.0), vec2(-1.0, 1.0), vec2(1.0, 1.0));
        const vec2 CARD[4] = vec2[4](vec2(-1.0, 0.0), vec2(1.0, 0.0), vec2(0.0, -1.0), vec2(0.0, 1.0));
        for (int i = 0; i < 4; i++) {
            vec2 uvA = clamp(uv + DIAG[i] * texel * 4.5, vec2(0.002), vec2(0.998));
            vec3 sA = textureLod(sceneTex, uvA, 0.0).rgb;
            float dA = textureLod(depthtex0, uvA, 0.0).r;
            float skyGuardA = (isFg && dA >= 0.999999) ? 0.10 : 1.0;
            float peakA = max(sA.r, max(sA.g, sA.b));
            float lumA = GetLuminance(sA);
            float wA = smoothstep(0.89, 0.995, peakA) * smoothstep(0.76, 0.99, lumA) * skyGuardA;
            bloomAcc += sA * (wA * 0.14);

            vec2 uvB = clamp(uv + CARD[i] * texel * 11.0, vec2(0.002), vec2(0.998));
            vec3 sB = textureLod(sceneTex, uvB, 0.0).rgb;
            float dB = textureLod(depthtex0, uvB, 0.0).r;
            float skyGuardB = (isFg && dB >= 0.999999) ? 0.10 : 1.0;
            float peakB = max(sB.r, max(sB.g, sB.b));
            float lumB = GetLuminance(sB);
            float wB = smoothstep(0.89, 0.995, peakB) * smoothstep(0.76, 0.99, lumB) * skyGuardB;
            bloomAcc += sB * (wB * 0.11);
        }
        color = clamp01(color + bloomAcc * (0.26 * fgDamp));
    }

    ApplyNovariumColorGrade(color);

    vec2 centered = uv - 0.5;
    float vignette = 1.0 - dot(centered, centered) * (1.0 - GetLuminance(color)) * 0.85;
    color *= clamp(vignette, 0.5, 1.0);

    color = clamp01(color + (dither - 0.5) / 255.0);

    fragColor = vec4(color, 1.0);
}
