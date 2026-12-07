#version 460
#extension GL_ARB_shading_language_include : enable

#import <nvidium:reimagined/common.glsl>

layout(location = 0) out vec4 fragColor;

in vec3 vWorldPos;
in vec3 vNormal;

layout(binding = 0) uniform sampler2D noisetex;

uniform vec4 uParams;

vec2 epHash22(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * vec3(0.1031, 0.1030, 0.0973));
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.xx + p3.yz) * p3.zy);
}

float epNoise(vec2 p) {
    // noisetex repeats 16-32 wave cycles per 1.0 UV, so scale p nicely into macro cosmic swirls
    vec2 uv0 = p * 0.045;
    vec2 uv1 = (mat2(0.8, 0.6, -0.6, 0.8) * p) * 0.095 + vec2(0.37, 0.71);
    float n0 = texture(noisetex, uv0).r;
    float n1 = texture(noisetex, uv1).g;
    return n0 * 0.62 + n1 * 0.38;
}

vec2 epSwirl(vec2 p, float swirlStrength, float t, float scale) {
    float r = length(p);
    float a = swirlStrength / (r + 0.42) - t;
    float cs = cos(a);
    float sn = sin(a);
    vec2 sp = vec2(p.x * cs - p.y * sn, p.x * sn + p.y * cs);
    // Add logarithmic inward radial flow so spiral arms visibly stream into the vortex core
    float theta = atan(p.y, p.x) + a;
    float logR = log(max(r, 0.04) + 0.35) * scale;
    return mix(sp, vec2(cos(theta), sin(theta)) * (0.45 + r) + vec2(logR * 0.35, -logR * 0.25), 0.35);
}

vec3 epStars(vec2 uv, float scale, float t, float seed, bool isGateway) {
    vec2 gv = fract(uv * scale) - 0.5;
    vec2 id = floor(uv * scale);
    vec3 col = vec3(0.0);

    for (int y = -1; y <= 1; y++) {
        for (int x = -1; x <= 1; x++) {
            vec2 offs = vec2(float(x), float(y));
            vec2 rnd = epHash22(id + offs + seed);
            if (rnd.x > 0.38) {
                vec2 starPos = offs + (rnd - 0.5) * 0.72;
                float d = length(gv - starPos);
                float size = mix(0.025, 0.095, fract(rnd.y * 17.3));
                float core = smoothstep(size, 0.0, d);
                float halo = exp(-d * 18.0) * 0.42;
                float twinkle = 0.62 + 0.38 * sin(t * (2.2 + rnd.x * 4.5) + rnd.y * 28.0);
                float tint = fract((rnd.x + rnd.y) * 11.7);
                vec3 sCol = isGateway
                    ? mix(vec3(0.55, 0.85, 1.45), vec3(1.15, 0.48, 1.55), tint)
                    : mix(vec3(0.32, 0.95, 1.45), vec3(0.85, 0.95, 1.55), tint);
                col += sCol * (core * core * 1.4 + halo) * twinkle;
            }
        }
    }
    return col;
}

void main() {
    bool isGateway = uParams.z > 0.5;
    vec3 camPos = atmCameraPos();
    vec3 playerPos = vWorldPos - camPos;
    float lViewPos = length(playerPos);
    vec3 rayDir = playerPos / max(lViewPos, 1e-4);

    vec3 N = normalize(vNormal);
    if (dot(N, rayDir) > 0.0) {
        N = -N;
    }

    vec3 T;
    vec3 B;
    if (abs(N.y) > 0.5) {
        T = vec3(1.0, 0.0, 0.0);
        B = vec3(0.0, 0.0, 1.0);
    } else if (abs(N.x) > 0.5) {
        T = vec3(0.0, 0.0, 1.0);
        B = vec3(0.0, 1.0, 0.0);
    } else {
        T = vec3(1.0, 0.0, 0.0);
        B = vec3(0.0, 1.0, 0.0);
    }

    float denom = max(abs(dot(rayDir, N)), 0.18);
    vec2 pStep = vec2(dot(rayDir, T), dot(rayDir, B)) / denom;

    // Locate matching portal cluster center (2.0 = End Portal, 3.0 = End Gateway)
    float targetType = isGateway ? 3.0 : 2.0;
    vec3 center = vec3(0.0);
    float hasCenter = 0.0;
    float bestDist = 5.5;
    vec4 pl0 = atmPortalLight0();
    if (abs(pl0.w - targetType) < 0.5) {
        float d0 = length(vWorldPos - pl0.xyz);
        if (d0 < bestDist) {
            bestDist = d0;
            center = pl0.xyz;
            hasCenter = 1.0;
        }
    }
    vec4 pl1 = atmPortalLight1();
    if (abs(pl1.w - targetType) < 0.5) {
        float d1 = length(vWorldPos - pl1.xyz);
        if (d1 < bestDist) {
            bestDist = d1;
            center = pl1.xyz;
            hasCenter = 1.0;
        }
    }

    vec2 baseUV = (hasCenter > 0.5)
        ? vec2(dot(vWorldPos - center, T), dot(vWorldPos - center, B))
        : vec2(dot(vWorldPos, T), dot(vWorldPos, B));

    // Palette tuned for linear HDR -> ApplyNovariumTonemap()
    vec3 abyssCol  = isGateway ? vec3(0.018, 0.006, 0.068) : vec3(0.006, 0.016, 0.062);
    vec3 deepCol   = isGateway ? vec3(0.24, 0.04, 0.78)    : vec3(0.032, 0.15, 0.70);
    vec3 midCol    = isGateway ? vec3(0.32, 0.24, 1.08)    : vec3(0.055, 0.58, 1.05);
    vec3 brightCol = isGateway ? vec3(0.18, 1.02, 1.48)    : vec3(0.22, 1.24, 1.50);
    vec3 coreCol   = isGateway ? vec3(1.05, 1.20, 1.98)    : vec3(0.82, 1.72, 2.08);

    float t = atmTime();
    float viewDot = max(dot(-rayDir, N), 0.0);

    // Layer 1: Deep Abyss Cosmic Nebula (parallax depth 1.65)
    vec2 p1 = baseUV + pStep * 1.65;
    vec2 s1 = (hasCenter > 0.5) ? epSwirl(p1, 2.2, t * 0.28, 1.0) : (p1 + vec2(t * 0.12, -t * 0.08));
    float neb1 = epNoise(s1 * 1.15);
    float ridge1 = 1.0 - abs(neb1 * 2.0 - 1.0);
    vec3 col = mix(abyssCol, deepCol, smoothstep(0.18, 0.78, neb1));
    col = mix(col, midCol, smoothstep(0.55, 0.94, ridge1) * 0.55);

    // Layer 2: Mid Swirling Vortex Arms & Luminous Cosmic Filaments (parallax depth 0.85)
    vec2 p2 = baseUV + pStep * 0.85;
    vec2 s2 = (hasCenter > 0.5) ? epSwirl(p2, 3.2, t * 0.48, 1.35) : (p2 + vec2(-t * 0.16, t * 0.12));
    vec2 warp = vec2(epNoise(s2 * 0.85 + vec2(1.4, -t * 0.12)), epNoise(s2 * 0.85 + vec2(-2.1, 3.7 + t * 0.10)));
    float neb2 = epNoise(s2 * 1.35 + warp * 1.6);
    float armMask = smoothstep(0.32, 0.85, neb2);
    float filMask = pow(clamp01(1.0 - abs(neb2 * 2.0 - 1.0)), 3.2);
    col = mix(col, brightCol, armMask * 0.72);
    col += coreCol * filMask * 0.75;

    // Layer 3: Multi-depth 3D Parallax Starfield (depths 0.50, 1.25, 2.35)
    vec2 st0UV = baseUV + pStep * 0.50 + vec2(t * 0.025, -t * 0.018);
    vec2 st1UV = baseUV + pStep * 1.25 + vec2(-t * 0.018, t * 0.014);
    vec2 st2UV = baseUV + pStep * 2.35;
    if (hasCenter > 0.5) {
        st1UV = epSwirl(baseUV + pStep * 1.25, 1.1, t * 0.14, 0.7);
        st2UV = epSwirl(baseUV + pStep * 2.35, 1.7, t * 0.22, 0.9);
    }
    col += epStars(st0UV, 3.2, t, 1.7, isGateway) * 0.95;
    col += epStars(st1UV, 4.8, t, 7.3, isGateway) * 0.85;
    col += epStars(st2UV, 6.8, t, 15.1, isGateway) * 0.70;

    // Layer 4: Vortex Singularity Core & Rim Shimmer
    if (hasCenter > 0.5) {
        vec2 cUV = baseUV + pStep * 0.65;
        float rC = length(cUV);
        float ringCenter = isGateway ? 0.34 : 0.72;
        float ringWidth = isGateway ? 0.22 : 0.44;
        float vortexRing = exp(-pow2((rC - ringCenter) / ringWidth));
        float eyeDark = smoothstep(0.06, isGateway ? 0.24 : 0.42, rC);
        float eyeHalo = exp(-rC * (isGateway ? 2.6 : 1.35)) * (0.45 + 0.55 * eyeDark);
        float pulse = 0.88 + 0.12 * sin(t * 2.4 - rC * 3.0);
        col *= mix(0.28, 1.0, eyeDark);
        col += mix(midCol, coreCol, 0.55) * (vortexRing * 0.48 + eyeHalo * 0.52) * pulse;
    }

    // Grazing surface shimmer
    float fresnel = pow3(1.0 - viewDot);
    col += mix(midCol, brightCol, 0.5) * fresnel * 0.42;

    col *= pow2(1.0 - atmDarknessFactor());

    float dither = Bayer8(gl_FragCoord.xy);
    NovariumPalette pal = BuildNovariumPalette();
    ApplyNovariumFog(col, pal, playerPos, lViewPos, rayDir.y, dot(rayDir, atmSunDir()), dither);
    ApplyNovariumTonemap(col);

    fragColor = vec4(col, 1.0);
}
