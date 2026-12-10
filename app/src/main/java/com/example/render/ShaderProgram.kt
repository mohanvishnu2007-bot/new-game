package com.example.render

import android.opengl.GLES30
import android.util.Log

class ShaderProgram(vertexCode: String, fragmentCode: String) {
    val programId: Int

    init {
        val vs = compileShader(GLES30.GL_VERTEX_SHADER, vertexCode)
        val fs = compileShader(GLES30.GL_FRAGMENT_SHADER, fragmentCode)
        programId = GLES30.glCreateProgram()
        GLES30.glAttachShader(programId, vs)
        GLES30.glAttachShader(programId, fs)
        GLES30.glLinkProgram(programId)
        val status = IntArray(1)
        GLES30.glGetProgramiv(programId, GLES30.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e("ShaderProgram", "Link error: ${GLES30.glGetProgramInfoLog(programId)}")
        }
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)
    }

    fun use() {
        GLES30.glUseProgram(programId)
    }

    fun uniform(name: String): Int = GLES30.glGetUniformLocation(programId, name)

    private fun compileShader(type: Int, code: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, code)
        GLES30.glCompileShader(shader)
        val status = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e("ShaderProgram", "Compile error: ${GLES30.glGetShaderInfoLog(shader)}")
        }
        return shader
    }

    companion object {
        const val WORLD_VERTEX = """#version 300 es
            precision highp float;
            layout(location = 0) in vec3 aPos;
            layout(location = 1) in vec3 aNormal;
            layout(location = 2) in vec3 aColor;

            uniform mat4 uMVP;
            uniform mat4 uModel;
            uniform mat3 uNormalMat;

            out vec3 vWorldPos;
            out vec3 vNormal;
            out vec3 vColor;

            void main() {
                vec4 wp = uModel * vec4(aPos, 1.0);
                vWorldPos = wp.xyz;
                vNormal = normalize(uNormalMat * aNormal);
                vColor = aColor;
                gl_Position = uMVP * vec4(aPos, 1.0);
            }
        """

        const val WORLD_FRAGMENT = """#version 300 es
            precision highp float;
            in vec3 vWorldPos;
            in vec3 vNormal;
            in vec3 vColor;

            uniform vec3 uSunDir;
            uniform vec3 uSunColor;
            uniform vec3 uAmbientSky;
            uniform vec3 uAmbientGround;
            uniform vec3 uCameraPos;
            uniform vec3 uFogColor;
            uniform float uFogDensity;
            uniform float uTime;
            uniform vec3 uTintOverride;
            uniform float uTintMix;
            uniform float uAlpha;

            out vec4 fragColor;

            void main() {
                vec3 baseColor = mix(vColor, uTintOverride, uTintMix);
                vec3 N = normalize(vNormal);
                vec3 L = normalize(uSunDir);
                vec3 V = normalize(uCameraPos - vWorldPos);

                float diff = max(dot(N, L), 0.0);
                float hemi = 0.5 + 0.5 * N.y;
                vec3 ambient = mix(uAmbientGround, uAmbientSky, hemi);

                vec3 H = normalize(L + V);
                float spec = pow(max(dot(N, H), 0.0), 28.0) * 0.22;

                // Underwater caustics shimmer below sea level
                float caustic = 0.0;
                if (vWorldPos.y < 0.05) {
                    float c1 = sin(vWorldPos.x * 1.4 + uTime * 2.1 + cos(vWorldPos.z * 1.1));
                    float c2 = cos(vWorldPos.z * 1.5 - uTime * 1.7 + sin(vWorldPos.x * 1.2));
                    caustic = pow(max(0.0, c1 * c2), 2.0) * 0.28 * clamp(1.0 + vWorldPos.y * 0.09, 0.15, 1.0);
                }

                // Soft shoreline wet darkening
                float wet = smoothstep(0.65, -0.1, vWorldPos.y) * step(-0.5, vWorldPos.y);
                baseColor *= mix(1.0, 0.82, wet * 0.5);

                vec3 lit = baseColor * (ambient + uSunColor * diff) + uSunColor * spec + vec3(0.35, 0.85, 0.95) * caustic;

                float dist = length(uCameraPos - vWorldPos);
                float fogFactor = 1.0 - exp(-pow(dist * uFogDensity, 1.6));
                fogFactor = clamp(fogFactor, 0.0, 1.0);

                vec3 finalRgb = mix(lit, uFogColor, fogFactor);
                fragColor = vec4(finalRgb, uAlpha);
            }
        """

        const val WATER_VERTEX = """#version 300 es
            precision highp float;
            layout(location = 0) in vec3 aPos;
            layout(location = 1) in float aGroundHeight;

            uniform mat4 uMVP;
            uniform float uTime;

            out vec3 vWorldPos;
            out vec3 vNormal;
            out float vGroundHeight;
            out float vWaveCrest;

            void main() {
                float x = aPos.x;
                float z = aPos.z;
                float w1 = 0.14 * sin(x * 0.38 + uTime * 1.9);
                float w2 = 0.10 * cos(z * 0.44 + uTime * 1.45);
                float w3 = 0.06 * sin((x + z) * 0.25 - uTime * 2.2);
                float y = w1 + w2 + w3;

                float dx = 0.14 * 0.38 * cos(x * 0.38 + uTime * 1.9) + 0.06 * 0.25 * cos((x + z) * 0.25 - uTime * 2.2);
                float dz = -0.10 * 0.44 * sin(z * 0.44 + uTime * 1.45) + 0.06 * 0.25 * cos((x + z) * 0.25 - uTime * 2.2);

                vNormal = normalize(vec3(-dx, 1.0, -dz));
                vWorldPos = vec3(x, y, z);
                vGroundHeight = aGroundHeight;
                vWaveCrest = (w1 + w2 + w3);
                gl_Position = uMVP * vec4(vWorldPos, 1.0);
            }
        """

        const val WATER_FRAGMENT = """#version 300 es
            precision highp float;
            in vec3 vWorldPos;
            in vec3 vNormal;
            in float vGroundHeight;
            in float vWaveCrest;

            uniform vec3 uSunDir;
            uniform vec3 uSunColor;
            uniform vec3 uSkyColor;
            uniform vec3 uCameraPos;
            uniform vec3 uFogColor;
            uniform float uFogDensity;
            uniform float uTime;

            out vec4 fragColor;

            void main() {
                vec3 N = normalize(vNormal);
                vec3 V = normalize(uCameraPos - vWorldPos);
                vec3 L = normalize(uSunDir);

                float depth = max(0.0, vWorldPos.y - vGroundHeight);
                vec3 shallowColor = vec3(0.11, 0.78, 0.80);
                vec3 deepColor = vec3(0.03, 0.24, 0.44);
                vec3 waterBase = mix(shallowColor, deepColor, clamp(depth / 5.0, 0.0, 1.0));

                float fresnel = pow(1.0 - max(dot(N, V), 0.0), 3.2);
                vec3 color = mix(waterBase, uSkyColor * 0.92, fresnel * 0.65);

                vec3 H = normalize(L + V);
                float spec = pow(max(dot(N, H), 0.0), 96.0) * 1.25;
                color += uSunColor * spec;

                // Animated foam along shoreline
                float foamWave = sin(depth * 9.0 - uTime * 3.2 + vWorldPos.x * 0.6) * 0.5 + 0.5;
                float shoreFoam = smoothstep(0.55, 0.02, depth) * (0.55 + 0.45 * foamWave);
                float crestFoam = smoothstep(0.19, 0.28, vWaveCrest) * 0.35;
                color = mix(color, vec3(0.92, 0.98, 1.0), clamp(shoreFoam + crestFoam, 0.0, 0.88));

                float alpha = mix(0.42, 0.88, clamp(depth / 3.5, 0.0, 1.0));
                alpha = max(alpha, shoreFoam * 0.9);

                float dist = length(uCameraPos - vWorldPos);
                float fogFactor = clamp(1.0 - exp(-pow(dist * uFogDensity, 1.6)), 0.0, 1.0);
                color = mix(color, uFogColor, fogFactor);

                fragColor = vec4(color, alpha);
            }
        """
    }
}
