package com.example.game.engine

import android.opengl.GLES30
import android.util.Log

object GlShaders {
    const val WORLD_VERT = """#version 300 es
precision mediump float;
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
    vNormal = normalize(mat3(uModel) * aNormal);
    vUv = aUv;
    vColor = aColor;
    gl_Position = uMVP * vec4(aPos, 1.0);
}
"""

    // Fast AAA-inspired mobile PBR shader:
    // - Metallic/Roughness Fresnel response (Steel, Glass Facades, Cloth, Matte Foliage)
    // - Wet Road Puddle reflection system with sky reflections, sun streaks & raindrop ripples
    // - Warm golden-hour streetlight pools along the avenue
    // - Clean distant atmospheric fog keeping near/mid city razor-sharp
    const val WORLD_FRAG = """#version 300 es
precision mediump float;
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

// x=metallic (0..1), y=roughness (0.1..1.0), z=mode (0=standard, 1=wetRoad, 2=facadeGlass, 3=cloth)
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
    vec3 texSample = texture(uTex, vUv).rgb;
    vec3 albedo = texSample * vColor;

    vec3 N = normalize(vNormal);
    vec3 V = normalize(uCamPos - vWorldPos);
    vec3 L = normalize(uSunDir);

    float metallic = uMatProps.x;
    float roughness = uMatProps.y;
    float matMode = uMatProps.z;

    // ─── WET ROAD PUDDLE SYSTEM (mode == 1) ───
    float puddle = 0.0;
    if (matMode > 0.5 && matMode < 1.5 && N.y > 0.7) {
        vec2 wp = vWorldPos.xz;
        float w1 = sin(wp.x * 0.27 + wp.y * 0.19) * cos(wp.y * 0.23 - wp.x * 0.15);
        float w2 = sin(wp.x * 0.62 - wp.y * 0.51) * 0.45;
        puddle = smoothstep(0.08, 0.42, w1 + w2) * uWetness;
        // Darken wet asphalt slightly like real porous tarmac absorbing water
        albedo *= mix(1.0, 0.58, puddle * 0.85 + uWetness * 0.2);
        roughness = mix(roughness, 0.10, puddle);
        // Subtle raindrop ripple shimmer inside puddles during wet weather
        if (puddle > 0.2 && uWetness > 0.5) {
            float rip = sin(length(fract(wp * 0.55) - 0.5) * 34.0 - uTime * 9.0);
            N = normalize(N + vec3(rip * 0.035 * puddle, 0.0, rip * 0.035 * puddle));
        }
    }

    // ─── GLASS FACADE SPECULAR BOOST (mode == 2) ───
    if (matMode > 1.5 && matMode < 2.5) {
        float lum = dot(texSample, vec3(0.299, 0.587, 0.114));
        // Dark glass panes get glossy low roughness; concrete mullions stay matte!
        float isGlass = 1.0 - smoothstep(0.18, 0.36, lum);
        roughness = mix(0.86, 0.16, isGlass);
        metallic = mix(0.02, 0.55, isGlass);
    }

    // Subtle ground-contact ambient occlusion near base of walls & curbs
    float baseAO = mix(0.62, 1.0, smoothstep(0.0, 2.6, vWorldPos.y));

    // Hemisphere ambient lighting (warm dusk sky bounce + cool shadow fill)
    float hemi = N.y * 0.5 + 0.5;
    vec3 ambient = mix(uGroundColor, uSkyColor, hemi) * (0.76 + uAmbientBoost) * baseAO;

    // Directional low-angle sun diffuse
    float ndl = max(dot(N, L), 0.0);
    float wrapDiff = max(dot(N, L) * 0.65 + 0.35, 0.0);
    vec3 diffuseCol = albedo * (1.0 - metallic * 0.72);
    vec3 diffuse = diffuseCol * uSunColor * (ndl * 0.92 + wrapDiff * 0.22);

    // Physically inspired Fresnel + Specular highlight
    float ndv = max(dot(N, V), 0.001);
    vec3 f0 = mix(vec3(0.04), albedo, metallic);
    float fresnel = pow(1.0 - ndv, 4.0);
    vec3 F = mix(f0, vec3(1.0), fresnel * (1.0 - roughness * 0.75));

    vec3 H = normalize(L + V);
    float ndh = max(dot(N, H), 0.0);
    float specExp = mix(10.0, 96.0, (1.0 - roughness) * (1.0 - roughness));
    float specPow = pow(ndh, specExp);
    vec3 specular = uSunColor * F * specPow * mix(0.18, 1.65, 1.0 - roughness) * (0.22 + 0.78 * ndl);

    // Cheap sky/horizon planar reflection on wet puddles & metallic steel/glass
    vec3 R = reflect(-V, N);
    vec3 envRefl = mix(uHorizonColor, uSkyColor, clamp(R.y, 0.0, 1.0));
    float reflStrength = max(puddle * 0.68, (1.0 - roughness) * (metallic * 0.55 + fresnel * 0.25));
    vec3 lit = diffuseCol * ambient + diffuse + specular + envRefl * F * reflStrength * 1.45;

    // Warm avenue streetlight reflection pools along the main boulevard (super cheap, super atmospheric!)
    if (matMode > 0.5 && matMode < 1.5 && abs(vWorldPos.x) < 13.0 && vWorldPos.z > -60.0 && vWorldPos.z < 52.0) {
        float lampWave = max(cos((vWorldPos.z + 2.0) * 0.285), 0.0);
        float pool = pow(lampWave, 5.0) * smoothstep(13.0, 1.5, abs(vWorldPos.x));
        lit += vec3(1.0, 0.66, 0.28) * pool * (0.12 + puddle * 0.42);
    }

    // Soft grazing rim sheen for cloth fabric (mode == 3)
    if (matMode > 2.5) {
        lit += uSkyColor * albedo * pow(1.0 - ndv, 2.5) * 0.35;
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

    // Clear-center distant atmospheric fog (keeps player, streets & near buildings crisp!)
    float viewDist = length(uCamPos - vWorldPos);
    float fogDist = max(viewDist - 24.0, 0.0);
    float fogT = clamp(1.0 - exp(-(fogDist * uFogDensity) * (fogDist * uFogDensity) * 1.2), 0.0, 0.88);
    vec3 finalColor = mix(lit, uFogColor, fogT);

    // ACES Filmic Tone Mapping for rich golden-hour highlights & grounded darks
    finalColor = (finalColor * (2.51 * finalColor + 0.03)) / (finalColor * (2.43 * finalColor + 0.59) + 0.14);
    fragColor = vec4(clamp(finalColor, 0.0, 1.0), 1.0);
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
