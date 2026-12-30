package com.example.game.engine

import android.opengl.GLES30
import android.util.Log

object GlShaders {
    const val WORLD_VERT = """#version 300 es
precision highp float;
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec2 aUv;
layout(location = 3) in vec3 aColor;

uniform mat4 uMVP;
uniform mat4 uModel;

out vec3 vWorldPos;
out vec3 vNormal;
out vec2 vUv;
out vec3 vColor;

void main() {
    vec4 wp = uModel * vec4(aPos, 1.0);
    vWorldPos = wp.xyz;
    vec3 wn = mat3(uModel) * aNormal;
    float nl = length(wn);
    vNormal = (nl > 0.0001) ? (wn / nl) : vec3(0.0, 1.0, 0.0);
    vUv = aUv;
    vColor = aColor;
    gl_Position = uMVP * vec4(aPos, 1.0);
}
"""

    // Stable high-precision mobile PBR shader:
    // - highp prevents FP16 shimmering/flicker at open-world distances on Adreno/Mali GPUs
    // - uTint & uAlpha let dynamic props/shadows tint cleanly without mutating static VAOs
    // - Distance-faded wet road puddles prevent distant specular sparkling
    const val WORLD_FRAG = """#version 300 es
precision highp float;
in vec3 vWorldPos;
in vec3 vNormal;
in vec2 vUv;
in vec3 vColor;

uniform sampler2D uTex;
uniform vec3 uCamPos;
uniform vec3 uSunDir;
uniform vec3 uSunColor;
uniform vec3 uSkyColor;
uniform vec3 uHorizonColor;
uniform vec3 uGroundColor;
uniform vec3 uFogColor;
uniform float uFogDensity;
uniform float uWetness;
uniform float uAmbientBoost;
uniform float uTime;
uniform vec3 uTint;
uniform float uAlpha;

// x=metallic (0..1), y=roughness (0.1..1.0), z=mode (0=standard, 1=wetRoad, 2=facadeGlass, 3=cloth, 4=shadow)
uniform vec3 uMatProps;

// Flashlight / vehicle headlights
uniform float uSpotOn;
uniform vec3 uSpotPos;
uniform vec3 uSpotDir;
uniform vec3 uSpotColor;

// Dynamic flash point light (muzzle / explosion / campfire)
uniform vec3 uFlashPos;
uniform vec3 uFlashColor;
uniform float uFlashStrength;

out vec4 fragColor;

void main() {
    float matMode = uMatProps.z;
    if (matMode > 3.5) {
        fragColor = vec4(uTint * vColor, uAlpha);
        return;
    }

    vec3 texSample = texture(uTex, vUv).rgb;
    vec3 albedo = texSample * vColor * uTint;

    float nLen = length(vNormal);
    vec3 N = (nLen > 0.0001) ? (vNormal / nLen) : vec3(0.0, 1.0, 0.0);
    vec3 toCam = uCamPos - vWorldPos;
    float viewDist = max(length(toCam), 0.001);
    vec3 V = toCam / viewDist;
    vec3 L = normalize(uSunDir);

    float metallic = uMatProps.x;
    float roughness = uMatProps.y;

    // ─── WET ROAD PUDDLE SYSTEM (mode == 1) ───
    float puddle = 0.0;
    if (matMode > 0.5 && matMode < 1.5 && N.y > 0.7) {
        vec2 wp = vWorldPos.xz;
        float w1 = sin(wp.x * 0.27 + wp.y * 0.19) * cos(wp.y * 0.23 - wp.x * 0.15);
        float w2 = sin(wp.x * 0.62 - wp.y * 0.51) * 0.45;
        puddle = smoothstep(0.08, 0.42, w1 + w2) * uWetness;
        albedo *= mix(1.0, 0.60, puddle * 0.80 + uWetness * 0.18);
        roughness = mix(roughness, 0.14, puddle);
        // Distance-faded raindrop ripples stop sub-pixel sparkling in the distance
        float rippleFade = 1.0 - smoothstep(10.0, 44.0, viewDist);
        if (puddle > 0.2 && uWetness > 0.5 && rippleFade > 0.01) {
            float rip = sin(length(fract(wp * 0.55) - 0.5) * 32.0 - uTime * 8.5);
            N = normalize(N + vec3(rip * 0.025 * puddle * rippleFade, 0.0, rip * 0.025 * puddle * rippleFade));
        }
    }

    // ─── GLASS FACADE SPECULAR BOOST (mode == 2) ───
    if (matMode > 1.5 && matMode < 2.5) {
        float lum = dot(texSample, vec3(0.299, 0.587, 0.114));
        float isGlass = 1.0 - smoothstep(0.18, 0.36, lum);
        roughness = mix(0.86, 0.18, isGlass);
        metallic = mix(0.02, 0.52, isGlass);
    }

    // Subtle ground-contact ambient occlusion near base of walls & curbs
    float baseAO = mix(0.66, 1.0, smoothstep(0.0, 2.4, vWorldPos.y));

    // Hemisphere ambient lighting
    float hemi = N.y * 0.5 + 0.5;
    vec3 ambient = mix(uGroundColor, uSkyColor, hemi) * (0.78 + uAmbientBoost) * baseAO;

    // Directional low-angle sun diffuse
    float ndl = max(dot(N, L), 0.0);
    float wrapDiff = max(dot(N, L) * 0.65 + 0.35, 0.0);
    vec3 diffuseCol = albedo * (1.0 - metallic * 0.72);
    vec3 diffuse = diffuseCol * uSunColor * (ndl * 0.90 + wrapDiff * 0.22);

    // Fresnel + clamped specular highlight
    float ndv = max(dot(N, V), 0.001);
    vec3 f0 = mix(vec3(0.04), albedo, metallic);
    float fresnel = pow(1.0 - ndv, 4.0);
    vec3 F = mix(f0, vec3(1.0), fresnel * (1.0 - roughness * 0.75));

    vec3 hVec = L + V;
    vec3 H = (length(hVec) > 0.0001) ? normalize(hVec) : N;
    float ndh = max(dot(N, H), 0.0);
    float specExp = mix(10.0, 72.0, (1.0 - roughness) * (1.0 - roughness));
    float specPow = pow(ndh, specExp);
    float specFade = 1.0 - smoothstep(85.0, 220.0, viewDist) * 0.5;
    vec3 specular = uSunColor * F * specPow * mix(0.16, 1.45, 1.0 - roughness) * (0.22 + 0.78 * ndl) * specFade;

    // Sky/horizon reflection on wet puddles & metallic steel/glass
    vec3 R = reflect(-V, N);
    vec3 envRefl = mix(uHorizonColor, uSkyColor, clamp(R.y, 0.0, 1.0));
    float reflStrength = max(puddle * 0.62, (1.0 - roughness) * (metallic * 0.52 + fresnel * 0.22));
    vec3 lit = diffuseCol * ambient + diffuse + specular + envRefl * F * reflStrength * 1.35;

    // Warm avenue streetlight reflection pools
    if (matMode > 0.5 && matMode < 1.5 && abs(vWorldPos.x) < 13.0 && vWorldPos.z > -60.0 && vWorldPos.z < 52.0) {
        float lampWave = max(cos((vWorldPos.z + 2.0) * 0.285), 0.0);
        float pool = pow(lampWave, 5.0) * smoothstep(13.0, 1.5, abs(vWorldPos.x));
        lit += vec3(1.0, 0.66, 0.28) * pool * (0.12 + puddle * 0.38);
    }

    // Soft grazing rim sheen for cloth fabric (mode == 3)
    if (matMode > 2.5 && matMode < 3.5) {
        lit += uSkyColor * albedo * pow(1.0 - ndv, 2.5) * 0.32;
    }

    // Flashlight / vehicle headlight cone
    if (uSpotOn > 0.5) {
        vec3 toFrag = vWorldPos - uSpotPos;
        float distSq = dot(toFrag, toFrag);
        if (distSq < 2200.0) {
            float dist = sqrt(max(distSq, 0.01));
            vec3 dirToFrag = toFrag / dist;
            float cone = dot(normalize(uSpotDir), dirToFrag);
            float spot = smoothstep(0.76, 0.94, cone);
            float atten = 1.0 / (1.0 + 0.028 * dist + 0.004 * distSq);
            float sDiff = max(dot(N, -dirToFrag), 0.2);
            lit += albedo * uSpotColor * spot * atten * sDiff * 2.4;
        }
    }

    // Dynamic point light (muzzle flash / explosion / campfire)
    if (uFlashStrength > 0.02) {
        vec3 toLight = uFlashPos - vWorldPos;
        float distSq = dot(toLight, toLight);
        if (distSq < 950.0) {
            float dist = sqrt(max(distSq, 0.01));
            float atten = uFlashStrength / (1.0 + 0.14 * dist + 0.035 * distSq);
            float pDiff = max(dot(N, toLight / dist), 0.25);
            lit += albedo * uFlashColor * atten * pDiff;
        }
    }

    // Clear-center distant atmospheric fog
    float fogDist = max(viewDist - 24.0, 0.0);
    float fogT = clamp(1.0 - exp(-(fogDist * uFogDensity) * (fogDist * uFogDensity) * 1.2), 0.0, 0.88);
    vec3 finalColor = mix(lit, uFogColor, fogT);

    // ACES Filmic Tone Mapping
    finalColor = (finalColor * (2.51 * finalColor + 0.03)) / (finalColor * (2.43 * finalColor + 0.59) + 0.14);
    fragColor = vec4(clamp(finalColor, 0.0, 1.0), uAlpha);
}
"""

    const val PARTICLE_VERT = """#version 300 es
precision mediump float;
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec4 aColor;
uniform mat4 uMVP;
out vec4 vColor;
void main() {
    vColor = aColor;
    gl_Position = uMVP * vec4(aPos, 1.0);
    gl_PointSize = 7.0;
}
"""

    const val PARTICLE_FRAG = """#version 300 es
precision mediump float;
in vec4 vColor;
out vec4 fragColor;
void main() {
    fragColor = vColor;
}
"""

    const val SKY_VERT = """#version 300 es
precision mediump float;
layout(location = 0) in vec3 aPos;
uniform mat4 uMVP;
out vec3 vDir;
void main() {
    vDir = normalize(aPos);
    gl_Position = uMVP * vec4(aPos, 1.0);
}
"""

    const val SKY_FRAG = """#version 300 es
precision mediump float;
in vec3 vDir;
uniform vec3 uZenithColor;
uniform vec3 uHorizonColor;
uniform vec3 uSunDir;
uniform vec3 uSunGlowColor;
uniform float uLightning;
out vec4 fragColor;
void main() {
    float h = clamp(vDir.y, 0.0, 1.0);
    vec3 col = mix(uHorizonColor, uZenithColor, pow(h, 0.48));
    // Soft golden-hour atmospheric cloud strata
    float cloud = sin(vDir.x * 6.8 + vDir.z * 4.5) * cos(vDir.z * 6.2 - vDir.x * 3.4);
    col += mix(uSunGlowColor * 0.14, vec3(0.05, 0.06, 0.07), h) * cloud * (1.0 - h * 0.8);
    float sunAmt = max(dot(normalize(vDir), normalize(uSunDir)), 0.0);
    col += uSunGlowColor * pow(sunAmt, 8.0) * 0.52;
    col += uSunGlowColor * pow(sunAmt, 90.0) * 1.15;
    col += vec3(0.7, 0.78, 0.9) * uLightning;
    fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}
"""

    // GPU Skeletal Skinning shader for zombie_girl.glb (65 joints × 3 affine rows = 195 vec4 < ES 3.0 256 min)
    const val SKINNED_VERT = """#version 300 es
precision highp float;
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec2 aUv;
layout(location = 3) in uvec4 aJoints;
layout(location = 4) in vec4 aWeights;

uniform mat4 uMVP;
uniform mat4 uModel;
uniform vec4 uJointRows[195];

out vec3 vWorldPos;
out vec3 vNormal;
out vec2 vUv;

void main() {
    float wSum = aWeights.x + aWeights.y + aWeights.z + aWeights.w;
    vec4 w = (wSum > 0.0001) ? (aWeights / wSum) : vec4(1.0, 0.0, 0.0, 0.0);

    vec4 r0 = uJointRows[int(aJoints.x) * 3 + 0] * w.x
            + uJointRows[int(aJoints.y) * 3 + 0] * w.y
            + uJointRows[int(aJoints.z) * 3 + 0] * w.z
            + uJointRows[int(aJoints.w) * 3 + 0] * w.w;
    vec4 r1 = uJointRows[int(aJoints.x) * 3 + 1] * w.x
            + uJointRows[int(aJoints.y) * 3 + 1] * w.y
            + uJointRows[int(aJoints.z) * 3 + 1] * w.z
            + uJointRows[int(aJoints.w) * 3 + 1] * w.w;
    vec4 r2 = uJointRows[int(aJoints.x) * 3 + 2] * w.x
            + uJointRows[int(aJoints.y) * 3 + 2] * w.y
            + uJointRows[int(aJoints.z) * 3 + 2] * w.z
            + uJointRows[int(aJoints.w) * 3 + 2] * w.w;

    vec4 p = vec4(aPos, 1.0);
    vec3 skinnedPos = vec3(dot(r0, p), dot(r1, p), dot(r2, p));
    vec3 skinnedNorm = vec3(dot(r0.xyz, aNormal), dot(r1.xyz, aNormal), dot(r2.xyz, aNormal));

    vec4 wp = uModel * vec4(skinnedPos, 1.0);
    vWorldPos = wp.xyz;
    vec3 wn = mat3(uModel) * skinnedNorm;
    float nl = length(wn);
    vNormal = (nl > 0.0001) ? (wn / nl) : vec3(0.0, 1.0, 0.0);
    vUv = aUv;
    gl_Position = uMVP * vec4(skinnedPos, 1.0);
}
"""

    const val SKINNED_FRAG = """#version 300 es
precision highp float;
in vec3 vWorldPos;
in vec3 vNormal;
in vec2 vUv;

uniform sampler2D uTex;
uniform vec3 uCamPos;
uniform vec3 uSunDir;
uniform vec3 uSunColor;
uniform vec3 uSkyColor;
uniform vec3 uGroundColor;
uniform vec3 uFogColor;
uniform float uFogDensity;
uniform float uAmbientBoost;
uniform vec3 uZombieTint;
uniform float uHitFlash;
uniform vec3 uFlashPos;
uniform vec3 uFlashColor;
uniform float uFlashStrength;

out vec4 fragColor;

void main() {
    vec3 texSample = texture(uTex, vUv).rgb;
    vec3 albedo = texSample * uZombieTint;

    float nLen = length(vNormal);
    vec3 N = (nLen > 0.0001) ? (vNormal / nLen) : vec3(0.0, 1.0, 0.0);
    vec3 toCam = uCamPos - vWorldPos;
    float viewDist = max(length(toCam), 0.001);
    vec3 V = toCam / viewDist;
    vec3 L = normalize(uSunDir);

    float hemi = N.y * 0.5 + 0.5;
    vec3 ambient = mix(uGroundColor, uSkyColor, hemi) * (0.86 + uAmbientBoost);
    float ndl = max(dot(N, L), 0.0);
    float wrapDiff = max(dot(N, L) * 0.6 + 0.4, 0.0);
    vec3 lit = albedo * (ambient + uSunColor * (ndl * 0.85 + wrapDiff * 0.25));

    // Rim highlight keeps dark silhouettes crisp against wet city streets
    float ndv = max(dot(N, V), 0.001);
    lit += uSkyColor * albedo * pow(1.0 - ndv, 2.8) * 0.42;

    if (uFlashStrength > 0.02) {
        vec3 toLight = uFlashPos - vWorldPos;
        float distSq = dot(toLight, toLight);
        if (distSq < 950.0) {
            float dist = sqrt(max(distSq, 0.01));
            float atten = uFlashStrength / (1.0 + 0.14 * dist + 0.035 * distSq);
            lit += albedo * uFlashColor * atten * max(dot(N, toLight / dist), 0.25);
        }
    }

    // Crisp crimson hit flash on bullet/melee impact
    lit = mix(lit, vec3(1.15, 0.28, 0.20), clamp(uHitFlash * 3.5, 0.0, 0.68));

    float fogDist = max(viewDist - 24.0, 0.0);
    float fogT = clamp(1.0 - exp(-(fogDist * uFogDensity) * (fogDist * uFogDensity) * 1.2), 0.0, 0.88);
    vec3 finalColor = mix(lit, uFogColor, fogT);
    finalColor = (finalColor * (2.51 * finalColor + 0.03)) / (finalColor * (2.43 * finalColor + 0.59) + 0.14);
    fragColor = vec4(clamp(finalColor, 0.0, 1.0), 1.0);
}
"""

    fun compileProgram(vertSrc: String, fragSrc: String): Int {
        val vs = compileShader(GLES30.GL_VERTEX_SHADER, vertSrc)
        val fs = compileShader(GLES30.GL_FRAGMENT_SHADER, fragSrc)
        val program = GLES30.glCreateProgram()
        GLES30.glAttachShader(program, vs)
        GLES30.glAttachShader(program, fs)
        GLES30.glLinkProgram(program)
        val status = IntArray(1)
        GLES30.glGetProgramiv(program, GLES30.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) Log.e("GlShaders", "Link error: ${GLES30.glGetProgramInfoLog(program)}")
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)
        return program
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, src)
        GLES30.glCompileShader(shader)
        val status = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) Log.e("GlShaders", "Compile error: ${GLES30.glGetShaderInfoLog(shader)}")
        return shader
    }
}
