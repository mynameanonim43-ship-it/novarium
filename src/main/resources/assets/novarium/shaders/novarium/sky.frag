#version 460
#extension GL_ARB_shading_language_include : enable

#import <novarium:novarium/common.glsl>

layout(location = 0) out vec4 fragColor;
noperspective in vec2 texCoord;

layout(binding = 0) uniform sampler2D noisetex;

float skyHash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

vec2 skyHash22(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * vec3(0.1031, 0.1030, 0.0973));
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.xx + p3.yz) * p3.zy);
}

float skyValueNoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = skyHash12(i);
    float b = skyHash12(i + vec2(1.0, 0.0));
    float c = skyHash12(i + vec2(0.0, 1.0));
    float d = skyHash12(i + vec2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

vec3 EvaluateNightStars(vec3 nPlayerPos, float VdotU, float VdotS) {
    if (VdotU <= 0.01) return vec3(0.0);

    float nightFactor = atmNightFactor();
    float rainClear = 1.0 - atmRainFactor();
    float sunVis = atmSunVisibility();
    float starVis = smoothstep(0.02, 0.32, VdotU)
                  * smoothstep(0.0, 0.45, nightFactor)
                  * rainClear
                  * (1.0 - 0.65 * sunVis)
                  * (1.0 - pow(min1(abs(VdotS) * 1.01), 64.0))
                  * (1.0 - GetCaveFactor())
                  * (1.0 - atmDarknessFactor());
    if (starVis <= 0.001) return vec3(0.0);

    vec2 skyProj = nPlayerPos.xz / (nPlayerPos.y + length(nPlayerPos.xz) * 0.72 + 0.08);
    skyProj.x += atmSyncedTime() * 0.0035;
    float t = atmTime();

    // Primary crisp varied-magnitude star layer
    vec2 g1 = skyProj * 42.0;
    vec2 c1 = floor(g1);
    vec2 l1 = fract(g1) - 0.5;
    vec2 rnd1 = skyHash22(c1 + 11.7);
    vec2 off1 = (rnd1 - 0.5) * 0.65;
    float d1 = length(l1 - off1);
    float prob1 = skyHash12(c1 * 1.73 + 3.1);
    float mask1 = smoothstep(0.84, 0.995, prob1);
    float rad1 = mix(0.04, 0.14, rnd1.x);
    float star1 = (smoothstep(rad1, 0.0, d1) * 1.25 + exp(-d1 * 16.0) * 0.45) * mask1;
    float tw1 = 0.76 + 0.24 * sin(t * (1.8 + rnd1.y * 3.4) + rnd1.x * 42.0);
    vec3 col1 = mix(vec3(0.68, 0.84, 1.25), vec3(1.22, 0.96, 0.72), fract(rnd1.x * 7.3));

    // Fine dense star dust layer
    vec2 g2 = skyProj * 88.0 + 19.3;
    vec2 c2 = floor(g2);
    vec2 l2 = fract(g2) - 0.5;
    vec2 rnd2 = skyHash22(c2 + 5.9);
    float d2 = length(l2 - (rnd2 - 0.5) * 0.60);
    float mask2 = step(0.82, skyHash12(c2 * 1.37 + 7.7));
    float star2 = smoothstep(0.14, 0.02, d2) * 0.65 * mask2;
    vec3 col2 = mix(vec3(0.60, 0.72, 1.05), vec3(0.88, 0.84, 1.12), rnd2.y);

    return (col1 * star1 * tw1 * 1.45 + col2 * star2) * starVis;
}

vec3 EvaluateOverworldMeteors(vec3 nPlayerPos, float VdotU, float VdotS) {
    if (VdotU <= 0.04) return vec3(0.0);

    float meteorVis = smoothstep(0.04, 0.22, VdotU)
                    * smoothstep(0.08, 0.45, atmNightFactor())
                    * (1.0 - atmRainFactor())
                    * (1.0 - 0.85 * atmSunVisibility())
                    * (1.0 - pow(min1(abs(VdotS) * 1.01), 64.0))
                    * (1.0 - GetCaveFactor())
                    * (1.0 - atmDarknessFactor());
    if (meteorVis <= 0.001) return vec3(0.0);

    float t = atmTime();
    vec3 meteors = vec3(0.0);
    const float PERIODS[6] = float[6](9.5, 12.5, 15.5, 19.0, 23.5, 28.0);

    for (int i = 0; i < 6; i++) {
        float fi = float(i);
        float periodLen = PERIODS[i];
        float shiftedT = t + fi * 5.7;
        float phaseSec = mod(shiftedT, periodLen);
        float cycleIdx = floor(shiftedT / periodLen);

        if (skyHash12(vec2(cycleIdx, fi + 19.1)) > 0.78) continue;

        float activeWindow = mix(2.25, 3.25, skyHash12(vec2(cycleIdx, fi + 27.4)));
        if (phaseSec >= activeWindow) continue;

        float prog = phaseSec / activeWindow;

        float az = skyHash12(vec2(cycleIdx, fi + 1.7)) * 6.2831853;
        float startY = mix(0.26, 0.72, skyHash12(vec2(cycleIdx, fi + 4.3)));
        float startHoriz = sqrt(max(1.0 - startY * startY, 0.0001));
        vec3 startDir = normalize(vec3(cos(az) * startHoriz, startY, sin(az) * startHoriz));

        vec3 tangH = normalize(vec3(-sin(az), 0.0, cos(az)));
        vec3 tangDown = normalize(cross(tangH, startDir));
        if (tangDown.y > 0.0) tangDown = -tangDown;

        float sideSign = (skyHash12(vec2(cycleIdx, fi + 8.9)) > 0.5) ? 1.0 : -1.0;
        float slope = mix(0.45, 0.85, skyHash12(vec2(cycleIdx, fi + 12.4)));
        float horizAmt = mix(0.55, 0.95, skyHash12(vec2(cycleIdx, fi + 15.2)));
        vec3 velDir = normalize(tangDown * slope + tangH * (sideSign * horizAmt));

        float travel = mix(0.36, 0.56, skyHash12(vec2(cycleIdx, fi + 23.5)));
        vec3 headDir = normalize(startDir + velDir * (prog * travel));
        if (dot(nPlayerPos, headDir) < 0.25) continue;

        vec3 localVel = normalize(velDir - headDir * dot(velDir, headDir));
        vec3 planeN = normalize(cross(headDir, localVel));
        float perp = abs(dot(nPlayerPos, planeN));
        float along = atan(dot(nPlayerPos, -localVel), dot(nPlayerPos, headDir));

        float tailLen = mix(0.28, 0.46, skyHash12(vec2(cycleIdx, fi + 29.1))) * (0.65 + 0.35 * prog);
        float alongNorm = clamp01(along / max(tailLen, 0.001));
        float inTail = smoothstep(-0.003, 0.002, along) * (1.0 - smoothstep(0.84, 1.0, alongNorm));

        float flareEnv = smoothstep(0.0, 0.22, prog)
                       * (0.45 + 0.85 * exp(-pow2((prog - 0.68) * 4.2)))
                       * (1.0 - smoothstep(0.76, 1.0, prog));

        float sparkle = 0.82 + 0.18 * sin(along * 140.0 - prog * 34.0 + fi * 9.0);
        float tailCore = inTail * exp(-perp * mix(900.0, 310.0, alongNorm)) * pow(max(1.0 - alongNorm, 0.0001), 1.40) * sparkle;
        float tailHalo = inTail * exp(-perp * mix(250.0, 120.0, alongNorm)) * pow(max(1.0 - alongNorm, 0.0001), 1.9) * 0.40;
        float headDist = length(nPlayerPos - headDir);
        float headCore = exp(-headDist * 560.0) * 4.2 + exp(-headDist * 165.0) * 0.65;

        float colSeed = skyHash12(vec2(cycleIdx, fi + 33.7));
        vec3 headCol;
        vec3 midCol;
        vec3 tipCol;
        if (colSeed < 0.42) {
            headCol = vec3(2.40, 2.75, 2.95);
            midCol  = vec3(0.45, 1.95, 2.25);
            tipCol  = vec3(1.55, 0.85, 0.35);
        } else if (colSeed < 0.76) {
            headCol = vec3(2.85, 2.55, 1.95);
            midCol  = vec3(2.35, 1.30, 0.42);
            tipCol  = vec3(1.35, 0.52, 0.48);
        } else {
            headCol = vec3(2.50, 2.70, 3.05);
            midCol  = vec3(0.72, 1.28, 2.45);
            tipCol  = vec3(1.15, 0.72, 1.85);
        }

        vec3 trailCol = mix(headCol, midCol, smoothstep(0.0, 0.38, alongNorm));
        trailCol = mix(trailCol, tipCol, smoothstep(0.38, 0.92, alongNorm));

        vec3 mCol = headCol * headCore + trailCol * (tailCore * 1.65 + tailHalo);
        meteors += mCol * flareEnv;
    }

    return meteors * meteorVis;
}

vec3 EvaluateNightNebula(vec3 nPlayerPos, float VdotU, float VdotS) {
    if (VdotU <= 0.04) return vec3(0.0);
    float vis = smoothstep(0.04, 0.36, VdotU)
              * smoothstep(0.05, 0.50, atmNightFactor())
              * (1.0 - atmRainFactor())
              * (1.0 - pow(min1(abs(VdotS)), 6.0))
              * (1.0 - GetCaveFactor())
              * (1.0 - atmDarknessFactor());
    if (vis <= 0.001) return vec3(0.0);

    vec2 p = nPlayerPos.xz / (nPlayerPos.y + length(nPlayerPos.xz) * 0.65 + 0.12);
    float t = atmSyncedTime() * 0.0018;
    float galBelt = exp(-pow2(p.x * 0.52 + p.y * 0.84 + 0.15) * 2.4);

    vec2 warp = vec2(
        textureLod(noisetex, p * 0.04 + vec2(t, -t * 0.6), 0.0).r,
        textureLod(noisetex, p * 0.045 + vec2(-t * 0.5, t * 0.8 + 0.37), 0.0).g
    );
    float nA = textureLod(noisetex, p * 0.065 + warp * 0.18 + vec2(t * 0.8, 0.12), 0.0).r;
    float nB = textureLod(noisetex, p * 0.115 - warp * 0.14 + vec2(-t * 0.6, 0.51), 0.0).g;

    float dustCloud = smoothstep(0.26, 0.82, nA * 0.62 + nB * 0.38) * (0.28 + 0.72 * galBelt);
    float riftFilaments = smoothstep(0.45, 0.85, nB * galBelt);

    vec3 col = mix(vec3(0.08, 0.16, 0.38), vec3(0.24, 0.14, 0.44), smoothstep(0.32, 0.76, nB)) * dustCloud * 0.48
             + vec3(0.28, 0.46, 0.72) * riftFilaments * 0.24;
    return max0(col) * vis;
}

vec3 GetAuroraBorealis(vec3 nPlayerPos, float VdotU, float dither) {
    if (VdotU <= 0.24) return vec3(0.0);

    uint auroraMode = atmAuroraMode();
    if (auroraMode == 0u) return vec3(0.0);

    float nightClear = max0(1.0 - atmSunVisibility() * 1.4 - atmRainFactor() - atmDarknessFactor());
    float elevFade = smoothstep(0.24, 0.42, VdotU) * (1.0 - smoothstep(0.86, 0.995, VdotU) * 0.20);
    float visibility = elevFade * nightClear * (1.0 - GetCaveFactor());
    if (auroraMode == 1u) {
        visibility *= atmInSnowy() * 1.3;
    } else {
        visibility *= mix(1.0, 1.25, atmInSnowy());
    }
    if (visibility <= 0.001) return vec3(0.0);

    vec3 aurora = vec3(0.0);
    vec2 skyXZ = nPlayerPos.xz / max(nPlayerPos.y, 0.08);
    float t = atmTime() * 0.16 + atmSyncedTime() * 0.004;
    float bayer = Bayer8(gl_FragCoord.xy);

    const int sampleCount = 32;
    for (int i = 0; i < sampleCount; i++) {
        float h = (float(i) + bayer) / float(sampleCount);
        float planeHeight = 1.38 + h * 1.85;
        vec2 flowP = skyXZ * planeHeight * 0.38;

        // 3 taller high-altitude slender winding ribbons along North-South meridian
        float sharedCurve = sin(flowP.y * 2.45 + t * 0.28) * 0.46
                          + sin(flowP.y * 4.60 - t * 0.21) * 0.24
                          + sin(flowP.y * 7.20 + t * 0.34) * 0.09;

        float w0 = sharedCurve + sin(flowP.y * 3.20 + t * 0.32) * 0.07;
        float w1 = sharedCurve + sin(flowP.y * 2.85 - t * 0.28 + 2.1) * 0.08;
        float w2 = sharedCurve + sin(flowP.y * 3.45 + t * 0.30 + 4.2) * 0.07;

        float d0 = flowP.x + 0.48 - w0;
        float d1 = flowP.x        - w1;
        float d2 = flowP.x - 0.48 - w2;

        float b0 = exp(-pow2(d0) * 210.0) + exp(-pow2(d0) * 62.0) * 0.05;
        float b1 = exp(-pow2(d1) * 210.0) + exp(-pow2(d1) * 62.0) * 0.05;
        float b2 = exp(-pow2(d2) * 210.0) + exp(-pow2(d2) * 62.0) * 0.05;
        float curtain = max(max(b0, b1), b2);

        if (curtain > 0.002) {
            float rays = 0.72 + 0.28 * sin(flowP.y * 26.0 + sharedCurve * 5.0 + t * 1.4)
                       * (0.75 + 0.25 * sin(flowP.y * 56.0 - t * 1.9));

            float vertProfile = smoothstep(0.0, 0.08, h) * pow(1.0 - h, 1.05);

            vec3 colEmerald = vec3(0.50, 6.8, 3.6);
            vec3 colTeal    = vec3(0.35, 4.2, 5.2);
            vec3 colViolet  = vec3(3.6, 1.1, 6.2);

            vec3 col = mix(colEmerald, colTeal, smoothstep(0.18, 0.50, h));
            col = mix(col, colViolet, smoothstep(0.42, 0.82, h));

            aurora += curtain * rays * vertProfile * col;
        }
    }

    return aurora * (0.44 / float(sampleCount)) * visibility;
}

vec3 GetRainbow(vec3 nPlayerPos, vec3 sunDir, float VdotU, float dither) {
    float rainbowStrength = atmRainbowStrength();
    if (rainbowStrength <= 0.001 || VdotU <= 0.0) return vec3(0.0);

    vec3 antiSun = -sunDir;
    vec2 antiHoriz = antiSun.xz;
    float hLen = length(antiHoriz);
    vec2 ah = (hLen > 0.001) ? (antiHoriz / hLen) : vec2(0.0, -1.0);
    float centerY = clamp(antiSun.y, -0.40, -0.08);
    float centerHoriz = sqrt(max(1.0 - centerY * centerY, 0.0001));
    vec3 rainbowCenter = normalize(vec3(ah.x * centerHoriz, centerY, ah.y * centerHoriz));

    float cosAngle = dot(nPlayerPos, rainbowCenter);
    float rainbowCoord = clamp01((cosAngle - 0.715) / 0.056);
    float arch = pow2(sin(rainbowCoord * NV_PI)) * smoothstep(0.0, 0.09, VdotU) * (1.0 - GetCaveFactor()) * rainbowStrength;
    if (arch <= 0.001) return vec3(0.0);

    float rc = smoothstep(0.0, 1.0, pow(rainbowCoord, 1.25)) * 0.85;
    rc += (dither - 0.5) * 0.04;
    vec3 spec = clamp(abs(mod(rc * 6.0 + vec3(-0.55, 4.3, 2.2), 6.0) - 3.0) - 1.0, 0.0, 1.0);
    spec += clamp(abs(mod((rc + 0.07) * 6.0 + vec3(-0.55, 4.3, 2.2), 6.0) - 3.0) - 1.0, 0.0, 1.0);
    spec += clamp(abs(mod((rc - 0.07) * 6.0 + vec3(-0.55, 4.3, 2.2), 6.0) - 3.0) - 1.0, 0.0, 1.0);
    spec /= 3.0;
    spec = pow(max0(spec), vec3(1.6)) * vec3(1.05, 0.92, 1.05) * 0.85;
    return spec * arch;
}

vec3 GetStylizedSunAndMoon(vec3 nPlayerPos, vec3 sunDir, float VdotU, float dither) {
    vec3 refAxis = (abs(sunDir.y) < 0.99) ? vec3(0.0, 1.0, 0.0) : vec3(0.0, 0.0, 1.0);
    vec3 right = normalize(cross(refAxis, sunDir));
    vec3 up = cross(sunDir, right);

    float rainFactor = atmRainFactor();
    float noonFactor = atmNoonFactor();
    float sunVisibility2 = pow2(atmSunVisibility());
    float envFade = GetHorizonFactor(VdotU) * (1.0 - 0.75 * GetCaveFactor()) * (atmIsEyeInWater() ? 0.25 : 1.0);
    float rainFade = 1.0 - 0.8 * rainFactor;

    vec3 outCol = vec3(0.0);

    if (atmRoundSunMoon()) {
        float sunLow = 1.0 - smoothstep(0.0, 0.42, max0(sunDir.y));
        float moonLow = 1.0 - smoothstep(0.0, 0.42, max0(-sunDir.y));

        // Round Sun Disc with limb darkening, two-layer corona, subtle rotating rays & horizon illusion
        float sd = dot(nPlayerPos, sunDir);
        if (sd > 0.0) {
            vec2 suv = vec2(dot(nPlayerPos, right), dot(nPlayerPos, up)) / sd;
            float r = length(suv);
            if (r < 0.28) {
                float sunRadius = 0.068 * (1.0 + 0.14 * sunLow);
                float nr = r / sunRadius;
                float disc = 1.0 - smoothstep(0.95, 1.03, nr);
                float mu = sqrt(max0(1.0 - min1(nr * nr)));
                float limb = mix(0.62, 1.0, pow(mu, 0.55));

                vec3 coreHigh = mix(vec3(2.9, 1.95, 1.10), vec3(3.6, 3.20, 2.55), noonFactor);
                vec3 coreHorizon = vec3(3.4, 1.55, 0.55);
                vec3 sunCoreCol = mix(coreHigh, coreHorizon, sunLow * 0.72);
                vec3 sunLimbTint = mix(vec3(1.0, 0.80, 0.56), vec3(1.0, 0.52, 0.22), sunLow);
                vec3 sunDiscCol = sunCoreCol * mix(sunLimbTint, vec3(1.0), pow(mu, 0.65)) * limb * (1.0 - 0.65 * rainFactor);

                float innerCorona = exp(-max0(nr - 0.96) * 8.0) * 0.22;
                float outerHalo = exp(-r * 28.0) * 0.10;
                float ang = (r > 1e-4) ? atan(suv.y, suv.x) : 0.0;
                float rotT = atmTime() * 0.055;
                float ray1 = pow(0.5 + 0.5 * cos(ang * 6.0 + rotT), 4.0);
                float ray2 = pow(0.5 + 0.5 * cos(ang * 10.0 - rotT * 0.7 + 1.1), 5.0);
                float rayMask = smoothstep(0.85, 1.15, nr) * exp(-max0(nr - 1.0) * 1.35) * (1.0 - smoothstep(0.20, 0.28, r));
                float coronaRays = (ray1 * 0.65 + ray2 * 0.35) * rayMask * 0.24 * (1.0 - rainFactor);

                vec3 coronaCol = mix(vec3(1.15, 0.58, 0.14), vec3(1.35, 0.42, 0.08), sunLow);
                coronaCol = mix(coronaCol, vec3(0.40), rainFactor * 0.75) * 1.15;
                coronaCol *= 0.35 + 0.65 * sunVisibility2 + 0.25 * noonFactor;

                outCol += (sunDiscCol * disc + coronaCol * (innerCorona + outerHalo + coronaRays) * 0.34) * envFade * rainFade;
            }
        }

        // 3D Round Moon Disc with curved lunar phases, maria + craters, earthshine & horizon warmth
        float md = dot(nPlayerPos, -sunDir);
        if (md > 0.0) {
            vec2 muv = vec2(dot(nPlayerPos, right), dot(nPlayerPos, up)) / md;
            float r = length(muv);
            if (r < 0.20) {
                float moonRadius = 0.055 * (1.0 + 0.14 * moonLow);
                float nr = r / moonRadius;
                float disc = 1.0 - smoothstep(0.95, 1.03, nr);
                float phaseAngle = float(atmMoonPhase()) * (NV_PI * 0.25);
                vec3 phaseLightDir = normalize(vec3(sin(phaseAngle), 0.14 * sin(phaseAngle), cos(phaseAngle)));
                float phaseIllum = 0.5 + 0.5 * cos(phaseAngle);

                vec3 moonSurface = vec3(0.0);
                if (disc > 0.001) {
                    vec2 sp = muv / moonRadius;
                    float z = sqrt(max0(1.0 - min1(dot(sp, sp))));
                    vec3 moonNormal = normalize(vec3(sp.x, sp.y, max(z, 0.001)));
                    vec2 sphereUV = vec2(atan(moonNormal.x, moonNormal.z) / NV_PI, asin(clamp(moonNormal.y, -1.0, 1.0)) / (NV_PI * 0.5)) * 0.5 + 0.5;

                    float n1 = textureLod(noisetex, sphereUV * 1.45 + vec2(0.17, 0.31), 0.0).r;
                    float n2 = textureLod(noisetex, sphereUV * 3.10 + vec2(0.62, 0.19), 0.0).r;
                    float mariaMask = smoothstep(0.36, 0.68, n1 * 0.68 + n2 * 0.32);
                    float albedo = mix(0.54, 1.08, mariaMask);

                    float c1 = textureLod(noisetex, sphereUV * 6.8 + vec2(0.11, 0.77), 0.0).r;
                    float c2 = textureLod(noisetex, sphereUV * 13.5 + vec2(0.43, 0.28), 0.0).g;
                    albedo = clamp(albedo + (c1 - 0.5) * 0.24 + (c2 - 0.5) * 0.12, 0.42, 1.18);

                    float cX = textureLod(noisetex, sphereUV * 6.8 + vec2(0.125, 0.77), 0.0).r - c1;
                    float cY = textureLod(noisetex, sphereUV * 6.8 + vec2(0.11, 0.785), 0.0).r - c1;
                    vec3 bumpedNormal = normalize(moonNormal + vec3(cX, cY, 0.0) * 1.35);

                    float ndl = dot(bumpedNormal, phaseLightDir);
                    float lit = smoothstep(-0.08, 0.22, ndl) * (0.72 + 0.28 * max0(ndl));
                    vec3 earthshine = vec3(0.065, 0.088, 0.135) * (0.85 + 0.35 * albedo);
                    vec3 moonLightCol = mix(vec3(1.18, 1.30, 1.62) * 1.95, vec3(1.55, 1.28, 0.92) * 1.85, moonLow * 0.78);
                    moonSurface = (moonLightCol * albedo * lit + earthshine * (1.0 - lit)) * pow(max(z, 0.001), 0.20);
                }

                float moonHalo = (exp(-max0(nr - 0.90) * 3.8) * 0.24 + exp(-r * 19.0) * 0.18) * (0.18 + 0.82 * phaseIllum);
                vec3 moonHaloCol = mix(vec3(0.45, 0.58, 0.88), vec3(0.75, 0.58, 0.40), moonLow * 0.65);
                outCol += (moonSurface * disc + moonHaloCol * moonHalo) * envFade * rainFade * (1.0 - sunVisibility2 * 0.85);
            }
        }
    } else {
        // Classic Square Sun Disc
        float sd = dot(nPlayerPos, sunDir);
        if (sd > 0.0) {
            vec2 suv = vec2(dot(nPlayerPos, right), dot(nPlayerPos, up)) / sd;
            float cheb = max(abs(suv.x), abs(suv.y));
            if (cheb < 0.18) {
                float disc = 1.0 - smoothstep(0.066, 0.073, cheb);
                float halo = pow2(clamp01(1.0 - cheb / 0.16)) * 0.26;
                vec3 sunBase = mix(vec3(1.1, 0.55, 0.12), vec3(0.35), rainFactor * 0.75) * 1.45;
                sunBase *= 0.25 + 0.75 * sunVisibility2 + 0.30 * noonFactor;
                vec3 sunCore = mix(vec3(2.9, 2.0, 1.15), vec3(3.7, 3.3, 2.65), noonFactor) * (1.0 - 0.65 * rainFactor);
                outCol += (sunCore * disc + sunBase * halo * 0.32) * envFade * rainFade;
            }
        }

        // Classic Square Moon Disc
        float md = dot(nPlayerPos, -sunDir);
        if (md > 0.0) {
            vec2 muv = vec2(dot(nPlayerPos, right), dot(nPlayerPos, up)) / md;
            float cheb = max(abs(muv.x), abs(muv.y));
            if (cheb < 0.13) {
                float disc = 1.0 - smoothstep(0.052, 0.058, cheb);
                uint phase = atmMoonPhase();
                float phaseMask = 1.0;
                if (phase == 4u) {
                    phaseMask = 0.08;
                } else if (phase != 0u) {
                    float pNorm = muv.x / 0.055;
                    float dirSign = (phase < 4u) ? -1.0 : 1.0;
                    float fill = abs(float(phase) - 4.0) * 0.5 - 1.0;
                    phaseMask = smoothstep(-0.15, 0.15, pNorm * dirSign + fill);
                    phaseMask = mix(0.12, 1.0, phaseMask);
                }
                float moonHalo = pow2(clamp01(1.0 - cheb / 0.13)) * 0.30 * phaseMask;
                float crater = 0.85 + 0.3 * textureLod(noisetex, muv * 3.5 + 0.5, 0.0).r;
                vec3 moonCol = vec3(1.15, 1.30, 1.65) * 1.9 * crater * phaseMask;
                outCol += (moonCol * disc + vec3(0.45, 0.58, 0.85) * moonHalo) * envFade * rainFade * (1.0 - sunVisibility2 * 0.85);
            }
        }
    }

    return outCol;
}

vec3 GetEndStars360(vec3 dir) {
    vec3 ad = abs(dir);
    vec2 faceUV;
    float faceSeed;
    if (ad.x >= ad.y && ad.x >= ad.z) {
        faceUV = dir.yz / max(ad.x, 1e-4);
        faceSeed = (dir.x > 0.0) ? 1.13 : 2.27;
    } else if (ad.y >= ad.x && ad.y >= ad.z) {
        faceUV = dir.xz / max(ad.y, 1e-4);
        faceSeed = (dir.y > 0.0) ? 3.41 : 4.57;
    } else {
        faceUV = dir.xy / max(ad.z, 1e-4);
        faceSeed = (dir.z > 0.0) ? 5.73 : 6.89;
    }

    vec3 galAxis = normalize(vec3(0.45, 0.68, -0.58));
    float galBand = exp(-pow2(dot(dir, galAxis)) * 16.0);
    float time = atmTime();

    vec2 guv1 = faceUV * 62.0;
    vec2 cell1 = floor(guv1);
    vec2 loc1 = fract(guv1) - 0.5;
    float h1 = skyHash12(cell1 + faceSeed * 19.3);
    float h1b = skyHash12(cell1 + faceSeed * 37.7 + 11.4);
    vec2 p1 = loc1 - (vec2(h1, h1b) - 0.5) * 0.52;
    float d1 = length(p1);
    float mask1 = step(mix(0.968, 0.925, galBand), skyHash12(cell1 * 1.37 + faceSeed * 5.9));
    float heroCore = smoothstep(0.14, 0.03, d1) * 1.45 + exp(-d1 * 18.0) * 0.85;
    float spike = (exp(-abs(p1.x) * 48.0) * exp(-abs(p1.y) * 9.0) + exp(-abs(p1.y) * 48.0) * exp(-abs(p1.x) * 9.0)) * step(0.80, h1) * 0.65;
    float star1 = (heroCore + spike) * mask1;

    float hue = skyHash12(cell1 * 2.13 + 3.1);
    vec3 starCol1 = mix(vec3(0.76, 0.90, 1.25), mix(vec3(1.02, 0.74, 1.20), vec3(1.20, 0.98, 0.74), smoothstep(0.45, 0.9, hue)), smoothstep(0.2, 0.7, hue));
    float tw1 = 0.78 + 0.22 * sin(time * (1.8 + h1 * 3.0) + h1b * 40.0);

    vec2 guv2 = faceUV * 125.0 + 13.7;
    vec2 cell2 = floor(guv2);
    vec2 loc2 = fract(guv2) - 0.5;
    float h2 = skyHash12(cell2 + faceSeed * 29.1);
    float h2b = skyHash12(cell2 + faceSeed * 43.3 + 5.2);
    vec2 p2 = loc2 - (vec2(h2, h2b) - 0.5) * 0.55;
    float d2 = length(p2);
    float mask2 = step(mix(0.968, 0.915, galBand), skyHash12(cell2 * 1.71 + faceSeed * 8.3));
    float star2 = smoothstep(0.20, 0.04, d2) * 0.85 * mask2;
    vec3 starCol2 = mix(vec3(0.68, 0.80, 1.12), vec3(0.96, 0.82, 1.15), h2);

    vec3 bandDust = vec3(0.09, 0.07, 0.19) * galBand * (0.55 + 0.45 * skyValueNoise(faceUV * 4.5 + faceSeed));
    return starCol1 * star1 * tw1 * 1.55 + starCol2 * star2 * 1.15 + bandDust;
}

vec3 GetEndShootingComets(vec3 dir, float t) {
    vec3 comets = vec3(0.0);
    for (int i = 0; i < 2; i++) {
        float fi = float(i);
        float cycle = t * (0.14 + fi * 0.05) + fi * 3.7;
        float period = floor(cycle);
        float phase = fract(cycle);
        if (phase < 0.32) {
            float prog = phase / 0.32;
            float s0 = skyHash12(vec2(period, fi + 1.3)) * 6.28318;
            float s1 = skyHash12(vec2(period, fi + 7.9)) * 0.55 + 0.12;
            vec3 startPos = normalize(vec3(cos(s0), s1, sin(s0)));
            vec3 randUp = normalize(vec3(skyHash12(vec2(period, fi + 3.1)) - 0.5, 0.8, skyHash12(vec2(period, fi + 5.7)) - 0.5));
            vec3 velDir = normalize(cross(startPos, randUp));
            vec3 headDir = normalize(startPos + velDir * (prog * 0.95));

            vec3 d = dir - headDir;
            float along = dot(d, -velDir);
            vec3 perpVec = d + velDir * along;
            float perp = length(perpVec);
            float fadeEnv = sin(prog * NV_PI);
            float tail = smoothstep(0.14, 0.0, along) * step(-0.004, along) * exp(-perp * 720.0) * pow2(clamp01(1.0 - max0(along) / 0.14));
            float head = exp(-length(d) * 520.0);
            vec3 cCol = (i == 0) ? vec3(0.85, 0.95, 1.35) : vec3(1.10, 0.65, 1.35);
            comets += cCol * (head * 3.6 + tail * 1.45) * fadeEnv;
        }
    }
    return comets;
}

vec3 GetEndNebula360(vec3 dir, float t, float dragonF, float flash) {
    vec3 w = pow(abs(dir), vec3(4.0));
    w /= (w.x + w.y + w.z + 1e-5);
    vec2 uvX = dir.yz * 0.42;
    vec2 uvY = dir.xz * 0.42;
    vec2 uvZ = dir.xy * 0.42;

    vec2 drift1 = vec2(t * 0.008, -t * 0.005);
    float n1 = textureLod(noisetex, uvX + drift1, 0.0).r * w.x
             + textureLod(noisetex, uvY + drift1, 0.0).r * w.y
             + textureLod(noisetex, uvZ + drift1, 0.0).r * w.z;

    vec2 drift2 = vec2(-t * 0.006, t * 0.011);
    float n2 = textureLod(noisetex, uvX * 2.1 + drift2, 0.0).g * w.x
             + textureLod(noisetex, uvY * 2.1 + drift2, 0.0).g * w.y
             + textureLod(noisetex, uvZ * 2.1 + drift2, 0.0).g * w.z;

    vec3 baseSpace = mix(vec3(0.015, 0.010, 0.035), vec3(0.026, 0.009, 0.040), dragonF);
    float cloud = smoothstep(0.28, 0.78, n1 * 0.65 + n2 * 0.35);
    vec3 sereneCol = mix(vec3(0.08, 0.04, 0.18), vec3(0.06, 0.14, 0.28), smoothstep(0.38, 0.80, n2));
    vec3 stormCol  = mix(vec3(0.18, 0.04, 0.24), vec3(0.30, 0.06, 0.18), smoothstep(0.38, 0.80, n2));
    vec3 col = baseSpace + mix(sereneCol, stormCol, dragonF) * cloud * (0.85 + 0.35 * dragonF);

    float flashKnot = pow2(smoothstep(0.46, 0.76, n1 * 0.6 + n2 * 0.4)) * flash;
    col += mix(vec3(0.55, 0.35, 1.15), vec3(0.95, 0.40, 1.25), dragonF) * flashKnot * 1.45;
    return col;
}

vec3 GetVoidMaelstrom(vec3 dir, float t, float dragonF) {
    float below = smoothstep(0.06, -0.32, dir.y);
    if (below <= 0.001) return vec3(0.0);

    vec2 abyssUV = dir.xz / max(-dir.y, 0.14);
    float ar = length(abyssUV);
    float ang = (ar > 1e-4) ? atan(abyssUV.y, abyssUV.x) : 0.0;
    float logR = log(max(ar, 0.04) + 0.15);

    float spinSpeed = 0.28 + 0.22 * dragonF;
    float spiral1 = 0.5 + 0.5 * sin(ang * 3.0 - logR * 4.5 + t * spinSpeed);
    float spiral2 = 0.5 + 0.5 * sin(ang * 5.0 - logR * 7.0 - t * 0.18);
    float swirlTex = textureLod(noisetex, vec2(logR * 0.35 - t * 0.03, ang / (2.0 * NV_PI) + logR * 0.15), 0.0).r;
    float arms = smoothstep(0.25, 0.92, spiral1 * 0.65 + spiral2 * 0.35) * (0.45 + 0.55 * swirlTex);
    float ringFade = smoothstep(7.0, 0.5, ar);

    vec3 armCol = mix(vec3(0.14, 0.06, 0.34), vec3(0.26, 0.07, 0.32), dragonF);
    vec3 accentCol = mix(vec3(0.08, 0.24, 0.42), vec3(0.34, 0.10, 0.45), dragonF);
    return mix(armCol, accentCol, spiral2) * arms * below * (0.28 + 0.72 * ringFade);
}

vec3 GetEndSky(vec3 nPlayerPos, float dither) {
    float t = atmTime();
    float dragonF = atmEndDragonFactor();
    float flash = atmEndFlash();

    vec3 bhDir = normalize(vec3(0.22, 0.62, -0.75));
    vec3 upRef = vec3(0.0, 1.0, 0.0);
    vec3 bhRight = normalize(cross(upRef, bhDir));
    vec3 bhUp = cross(bhDir, bhRight);

    float bd = dot(nPlayerPos, bhDir);
    vec3 sampleDir = nPlayerPos;
    float bhShadow = 0.0;
    float rAng = 1e6;
    float rEH = 0.105;
    vec2 bhUV = vec2(10.0);

    if (bd > 0.0) {
        bhUV = vec2(dot(nPlayerPos, bhRight), dot(nPlayerPos, bhUp)) / bd;
        rAng = length(bhUV);
        if (rAng > 1e-4 && rAng < 0.75) {
            // Gravitational lensing: deflect background stars and nebula outward around the event horizon
            float einstein = (rEH * rEH * 1.9) / max(rAng, rEH * 0.55);
            vec2 deflectedUV = bhUV - normalize(bhUV) * min(einstein, rAng * 0.95);
            sampleDir = normalize(bhDir + bhRight * deflectedUV.x + bhUp * deflectedUV.y);
        }
        bhShadow = smoothstep(rEH * 1.04, rEH * 0.92, rAng);
    }

    // Background 360 cosmos sampled along gravitationally bent rays
    vec3 bgCol = GetEndNebula360(sampleDir, t, dragonF, flash)
               + GetEndStars360(sampleDir)
               + GetEndShootingComets(sampleDir, t)
               + GetVoidMaelstrom(sampleDir, t, dragonF);
    bgCol *= (1.0 - bhShadow);

    // Gargantua Black Hole: Photon Ring + Warped Upper/Lower Lensing Arch + Doppler Accretion Disk + Polar Jets
    if (bd > 0.0 && rAng < 0.65) {
        float nr = rAng / rEH;
        float doppler = clamp(bhUV.x / max(rAng, 0.01), -1.0, 1.0);
        float dopplerGain = mix(0.68, 1.52, doppler * 0.5 + 0.5);

        vec3 approachingCol = mix(vec3(0.68, 0.92, 1.65), vec3(1.15, 0.90, 1.75), dragonF);
        vec3 recedingCol    = mix(vec3(0.62, 0.18, 1.28), vec3(0.95, 0.16, 1.15), dragonF);
        vec3 diskHue = mix(recedingCol, approachingCol, doppler * 0.5 + 0.5);

        float spinSpeed = 0.25 + 0.22 * dragonF;

        // Sharp photon ring & Einstein halo around event horizon
        float photonRing = exp(-pow2((nr - 1.04) * 14.0)) * 2.15 + exp(-pow2((nr - 1.24) * 5.2)) * 0.52;
        vec3 photonCol = diskHue * photonRing * dopplerGain;

        // Gravitationally lensed upper & lower halo arch over the black hole shadow
        float archBand = exp(-pow2((nr - 1.38) * 3.1)) * (1.0 - smoothstep(0.0, 0.22, abs(bhUV.y) / max(rAng, 0.01)));
        float aAng = (rAng > 1e-4) ? atan(bhUV.y, bhUV.x) : 0.0;
        float swirlArch = textureLod(noisetex, vec2(nr * 0.22 - t * 0.04, aAng / (2.0 * NV_PI) + t * spinSpeed * 0.12), 0.0).r;
        vec3 archCol = diskHue * archBand * (0.48 + 0.65 * swirlArch) * dopplerGain * 0.95;

        // Twin relativistic polar jets perpendicular to accretion plane
        float jetAxis = abs(bhUV.x) / rEH;
        float jetLen = max0(abs(bhUV.y) / rEH - 0.85);
        float jetProfile = exp(-pow2(jetAxis) * mix(16.0, 6.5, min1(jetLen * 0.35))) * exp(-jetLen * 0.42) * smoothstep(0.0, 0.45, jetLen);
        vec3 jetCol = mix(vec3(0.32, 0.62, 1.35), vec3(0.75, 0.35, 1.45), dragonF) * jetProfile * 0.68;

        // Foreground & equatorial 3D accretion disk passing in front of the black hole sphere
        vec2 eqUV = vec2(bhUV.x, bhUV.y / 0.24);
        float eqR = length(eqUV) / rEH;
        float eqBand = smoothstep(1.12, 1.52, eqR) * exp(-max0(eqR - 1.52) * 0.58) * smoothstep(5.8, 3.5, eqR);
        float eqAng = (eqR > 0.01) ? atan(eqUV.y, eqUV.x) : 0.0;
        float swirlA = textureLod(noisetex, vec2(eqR * 0.14 - t * 0.04, eqAng / (2.0 * NV_PI) + t * spinSpeed * 0.15 + eqR * 0.06), 0.0).r;
        float swirlB = textureLod(noisetex, vec2(eqR * 0.32 + t * 0.03, eqAng / NV_PI - t * spinSpeed * 0.22), 0.0).g;
        float plasmaEq = 0.48 + 0.85 * pow(swirlA * 0.65 + swirlB * 0.35, 1.15);
        float frontPass = smoothstep(0.18 * rEH, -0.08 * rEH, bhUV.y);
        float eqVis = mix(1.0 - bhShadow, 1.0, frontPass);
        vec3 eqCol = diskHue * eqBand * plasmaEq * dopplerGain * 1.75;

        // Soft attenuation behind glowing foreground plasma ribbon, then add disk
        bgCol += archCol + photonCol + jetCol;
        bgCol = mix(bgCol * (1.0 - clamp01(eqBand * eqVis * 0.65)) + eqCol * eqVis, bgCol + eqCol * eqVis, 0.35);
    }

    return bgCol;
}

void main() {
    vec4 viewPos = invProjMat * vec4(texCoord * 2.0 - 1.0, 1.0, 1.0);
    viewPos /= viewPos.w;
    vec3 nPlayerPos = normalize((invViewMat * vec4(viewPos.xyz, 0.0)).xyz);

    float dither = textureLod(noisetex, texCoord * atmScreenSize() / 256.0, 0.0).a;
    if (atmIsNether()) {
        vec3 color = atmNetherColor() * (1.0 + 0.18 * exp(-abs(nPlayerPos.y) * 5.0));
        ApplyNovariumTonemap(color);
        color = clamp01(color + (dither - 0.5) / 255.0);
        fragColor = vec4(color, 1.0);
        return;
    }
    if (atmIsEnd()) {
        vec3 color = GetEndSky(nPlayerPos, dither);
        ApplyNovariumTonemap(color);
        color = clamp01(color + (dither - 0.5) / 255.0);
        fragColor = vec4(color, 1.0);
        return;
    }

    NovariumPalette pal = BuildNovariumPalette();

    float VdotU = nPlayerPos.y;
    float VdotS = dot(nPlayerPos, atmSunDir());

    vec3 color = EvaluateAtmosphereSky(pal, VdotU, VdotS, dither, true, true);
    color += GetStylizedSunAndMoon(nPlayerPos, atmSunDir(), VdotU, dither);
    color += EvaluateNightStars(nPlayerPos, VdotU, VdotS);

    if (atmMeteorsEnabled()) {
        color += EvaluateOverworldMeteors(nPlayerPos, VdotU, VdotS);
    }
    if (atmNebulaEnabled()) {
        color += EvaluateNightNebula(nPlayerPos, VdotU, VdotS);
    }
    if (atmAuroraMode() != 0u) {
        color += GetAuroraBorealis(nPlayerPos, VdotU, dither);
    }
    color += GetRainbow(nPlayerPos, atmSunDir(), VdotU, dither);

    ApplyNovariumTonemap(color);
    color = clamp01(color + (dither - 0.5) / 255.0);
    fragColor = vec4(color, 1.0);
}
