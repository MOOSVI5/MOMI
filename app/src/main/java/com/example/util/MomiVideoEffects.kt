package com.example.util

import android.content.Context
import android.opengl.GLES20
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import androidx.media3.effect.RgbMatrix

/**
 * Custom hardware-accelerated Media3 video effects (color matrices + OpenGL ES 2.0 shaders
 * with optional procedural animated particle baking for exported MP4s).
 */
@OptIn(UnstableApi::class)
object MomiVideoEffects {

    enum class CreativeShaderMode(val code: Int) {
        NONE(0),
        VIGNETTE(1),
        DREAMY_GLOW(2),
        CYBER_PRISM(3),
        VHS_TAPE(4),
        FILM_MATTE(5)
    }

    enum class FilterParticlePreset(
        val id: String,
        val label: String,
        val shaderCode: Int
    ) {
        NONE("NONE", "Clean", 0),
        SNOW_DRIFT("SNOW_DRIFT", "Frost Drift", 1),
        VELVET_BOKEH("VELVET_BOKEH", "Velvet Bokeh", 2),
        SUN_MOTES("SUN_MOTES", "Sun Motes", 3),
        FILM_DUST("FILM_DUST", "35mm Dust", 4),
        CONFETTI_GLINT("CONFETTI_GLINT", "Prism Glint", 5),
        CINE_DUST("CINE_DUST", "Anamorphic Dust", 6),
        ROSE_PETALS("ROSE_PETALS", "Petal Float", 7),
        SILVER_DUST("SILVER_DUST", "Silver Dust", 8),
        NOIR_RAIN("NOIR_RAIN", "Noir Rain", 9),
        GOLDEN_EMBERS("GOLDEN_EMBERS", "Golden Embers", 10),
        NEON_SPARKS("NEON_SPARKS", "Cyber Sparks", 11),
        FIREFLIES("FIREFLIES", "Fireflies", 12),
        STARLIGHT("STARLIGHT", "Starlight", 13),
        VHS_STATIC("VHS_STATIC", "VHS Glints", 14)
    }

    /**
     * Converts a 4x5 row-major Android/Compose ColorMatrix (RGB offsets in 0..255)
     * into a 16-element column-major OpenGL 4x4 RGBA matrix for Media3's [RgbMatrix].
     */
    fun toColumnMajor4x4(rowMajor4x5: FloatArray): FloatArray {
        require(rowMajor4x5.size >= 20) { "Expected 20-element 4x5 ColorMatrix" }
        return floatArrayOf(
            // Column 0 (R input -> R, G, B, A)
            rowMajor4x5[0], rowMajor4x5[5], rowMajor4x5[10], rowMajor4x5[15],
            // Column 1 (G input -> R, G, B, A)
            rowMajor4x5[1], rowMajor4x5[6], rowMajor4x5[11], rowMajor4x5[16],
            // Column 2 (B input -> R, G, B, A)
            rowMajor4x5[2], rowMajor4x5[7], rowMajor4x5[12], rowMajor4x5[17],
            // Column 3 (Translation -> R, G, B, A)
            rowMajor4x5[4] / 255f, rowMajor4x5[9] / 255f, rowMajor4x5[14] / 255f, rowMajor4x5[18]
        )
    }

    fun shaderModeForFilter(filterTag: String): CreativeShaderMode = when (filterTag.trim().uppercase()) {
        "TEAL_ORANGE", "CINEMA", "NOIR" -> CreativeShaderMode.VIGNETTE
        "DREAMY", "SUNSET", "ROSE" -> CreativeShaderMode.DREAMY_GLOW
        "CYBER" -> CreativeShaderMode.CYBER_PRISM
        "VHS" -> CreativeShaderMode.VHS_TAPE
        "MATTE_FILM", "VINTAGE" -> CreativeShaderMode.FILM_MATTE
        else -> CreativeShaderMode.NONE
    }

    fun particlePresetForFilter(filterTag: String): FilterParticlePreset = when (filterTag.trim().uppercase()) {
        "BLUE" -> FilterParticlePreset.SNOW_DRIFT
        "MAROON" -> FilterParticlePreset.VELVET_BOKEH
        "WARM" -> FilterParticlePreset.SUN_MOTES
        "VINTAGE", "MATTE_FILM" -> FilterParticlePreset.FILM_DUST
        "VIVID" -> FilterParticlePreset.CONFETTI_GLINT
        "CINEMA", "TEAL_ORANGE" -> FilterParticlePreset.CINE_DUST
        "PASTEL", "ROSE" -> FilterParticlePreset.ROSE_PETALS
        "MONO" -> FilterParticlePreset.SILVER_DUST
        "NOIR" -> FilterParticlePreset.NOIR_RAIN
        "SUNSET" -> FilterParticlePreset.GOLDEN_EMBERS
        "CYBER" -> FilterParticlePreset.NEON_SPARKS
        "EMERALD" -> FilterParticlePreset.FIREFLIES
        "DREAMY" -> FilterParticlePreset.STARLIGHT
        "VHS" -> FilterParticlePreset.VHS_STATIC
        else -> FilterParticlePreset.NONE
    }

    fun buildVideoEffects(
        filterTag: String,
        brightness: Float = 0f,
        contrast: Float = 1f,
        warmth: Float = 0f,
        includeCreativeShader: Boolean = true,
        includeParticles: Boolean = false
    ): List<Effect> {
        val cleanTag = filterTag.trim().uppercase().ifBlank { "NONE" }
        val hasToneEdit = kotlin.math.abs(brightness) >= 0.01f ||
            kotlin.math.abs(contrast - 1f) >= 0.01f ||
            kotlin.math.abs(warmth) >= 0.01f
        val shaderMode = if (includeCreativeShader) shaderModeForFilter(cleanTag) else CreativeShaderMode.NONE
        val particlePreset = if (includeParticles) particlePresetForFilter(cleanTag) else FilterParticlePreset.NONE
        if (cleanTag == "NONE" &&
            !hasToneEdit &&
            shaderMode == CreativeShaderMode.NONE &&
            particlePreset == FilterParticlePreset.NONE
        ) {
            return emptyList()
        }

        val matrix4x5 = MediaAssets.composeEditMatrixValues(
            filterTag = cleanTag,
            brightness = brightness,
            contrast = contrast,
            warmth = warmth
        )
        val effects = mutableListOf<Effect>()
        effects.add(MomiColorMatrixVideoEffect(toColumnMajor4x4(matrix4x5)))
        if (shaderMode != CreativeShaderMode.NONE || particlePreset != FilterParticlePreset.NONE) {
            effects.add(MomiCreativeVideoShaderEffect(shaderMode, particlePreset))
        }
        return effects
    }
}

@OptIn(UnstableApi::class)
private class MomiColorMatrixVideoEffect(
    private val columnMajorMatrix4x4: FloatArray
) : RgbMatrix {
    override fun getMatrix(presentationTimeUs: Long, useHdr: Boolean): FloatArray = columnMajorMatrix4x4

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MomiColorMatrixVideoEffect) return false
        return columnMajorMatrix4x4.contentEquals(other.columnMajorMatrix4x4)
    }

    override fun hashCode(): Int = columnMajorMatrix4x4.contentHashCode()
}

@OptIn(UnstableApi::class)
private class MomiCreativeVideoShaderEffect(
    private val mode: MomiVideoEffects.CreativeShaderMode,
    private val particlePreset: MomiVideoEffects.FilterParticlePreset
) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return MomiCreativeShaderProgram(
            useHdr = useHdr,
            mode = mode,
            particlePreset = particlePreset
        )
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean =
        mode == MomiVideoEffects.CreativeShaderMode.NONE &&
            particlePreset == MomiVideoEffects.FilterParticlePreset.NONE

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MomiCreativeVideoShaderEffect) return false
        return mode == other.mode && particlePreset == other.particlePreset
    }

    override fun hashCode(): Int = 31 * mode.hashCode() + particlePreset.hashCode()
}

@OptIn(UnstableApi::class)
private class MomiCreativeShaderProgram(
    useHdr: Boolean,
    private val mode: MomiVideoEffects.CreativeShaderMode,
    private val particlePreset: MomiVideoEffects.FilterParticlePreset
) : BaseGlShaderProgram(useHdr, 1) {

    private val glProgram: GlProgram

    init {
        try {
            glProgram = GlProgram(VERTEX_SHADER, FRAGMENT_SHADER)
            glProgram.setBufferAttribute(
                "aFramePosition",
                GlUtil.getNormalizedCoordinateBounds(),
                4
            )
            val identity = GlUtil.create4x4IdentityMatrix()
            glProgram.setFloatsUniform("uTransformationMatrix", identity)
            glProgram.setFloatsUniform("uTexTransformationMatrix", identity)
            glProgram.setIntUniform("uEffectMode", mode.code)
            glProgram.setIntUniform("uParticleMode", particlePreset.shaderCode)
            glProgram.setFloatUniform("uTimeSec", 0f)
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        return Size(inputWidth.coerceAtLeast(1), inputHeight.coerceAtLeast(1))
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        try {
            glProgram.use()
            glProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            val timeSec = ((presentationTimeUs % 120_000_000L) / 1_000_000f)
            glProgram.setFloatUniform("uTimeSec", timeSec)
            glProgram.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e, presentationTimeUs)
        }
    }

    override fun release() {
        super.release()
        try {
            glProgram.delete()
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
    }

    private companion object {
        const val VERTEX_SHADER = """
#version 100
attribute vec4 aFramePosition;
uniform mat4 uTransformationMatrix;
uniform mat4 uTexTransformationMatrix;
varying vec2 vTexSamplingCoord;
void main() {
  gl_Position = uTransformationMatrix * aFramePosition;
  vec4 texturePosition = vec4(aFramePosition.x * 0.5 + 0.5,
                              aFramePosition.y * 0.5 + 0.5, 0.0, 1.0);
  vTexSamplingCoord = (uTexTransformationMatrix * texturePosition).xy;
}
"""

        const val FRAGMENT_SHADER = """
#version 100
precision mediump float;
uniform sampler2D uTexSampler;
uniform int uEffectMode;
uniform int uParticleMode;
uniform float uTimeSec;
varying vec2 vTexSamplingCoord;

float randNoise(vec2 co) {
  return fract(sin(dot(co.xy, vec2(12.9898, 78.233))) * 43758.5453);
}

float hash11(float p) {
  return fract(sin(p * 127.1 + 311.7) * 43758.5453123);
}

vec3 computeExportParticles(vec2 uv, float t, int pMode) {
  vec3 acc = vec3(0.0);
  for (int i = 0; i < 14; i++) {
    float fi = float(i);
    float h1 = hash11(fi * 1.37 + 0.13);
    float h2 = hash11(fi * 2.91 + 0.71);
    float h3 = hash11(fi * 5.13 + 1.19);
    float h4 = hash11(fi * 7.73 + 2.41);

    float px = h1;
    float py = h2;
    float radius = 0.008 + h3 * 0.016;
    float alpha = 0.25 + 0.45 * (0.5 + 0.5 * sin(t * (1.8 + h4 * 2.4) + fi * 1.9));
    vec3 pColor = vec3(1.0);

    if (pMode == 1 || pMode == 8) {
      // Frost Drift / Silver Dust (drifting down)
      px = fract(h1 + sin(t * 0.9 + fi) * 0.04 + t * 0.02);
      py = fract(h2 - t * (0.07 + h3 * 0.08));
      radius = 0.005 + h3 * 0.011;
      pColor = (pMode == 1) ? vec3(0.84, 0.94, 1.0) : vec3(0.92, 0.92, 0.92);
    } else if (pMode == 2 || pMode == 6 || pMode == 3) {
      // Velvet Bokeh / Cine Dust / Sun Motes
      px = fract(h1 + sin(t * 0.55 + fi * 1.3) * 0.05);
      py = fract(h2 + t * (0.03 + h3 * 0.04));
      radius = 0.012 + h3 * 0.026;
      alpha *= 0.55;
      if (pMode == 2) {
        pColor = (h4 > 0.5) ? vec3(0.95, 0.45, 0.58) : vec3(1.0, 0.86, 0.72);
      } else if (pMode == 6) {
        pColor = (h4 > 0.5) ? vec3(1.0, 0.74, 0.36) : vec3(0.32, 0.88, 0.95);
      } else {
        pColor = vec3(1.0, 0.85, 0.48);
      }
    } else if (pMode == 4) {
      // 35mm Dust (organic flickering film flecks)
      px = fract(h1 + hash11(floor(t * 7.0) + fi) * 0.015);
      py = fract(h2 + t * 0.02);
      radius = 0.003 + h3 * 0.006;
      pColor = vec3(0.98, 0.93, 0.82);
    } else if (pMode == 5) {
      // Prism Glint
      px = fract(h1 + cos(t * 1.1 + fi) * 0.04);
      py = fract(h2 + t * (0.05 + h3 * 0.06));
      radius = 0.006 + h3 * 0.010;
      pColor = (h4 < 0.33) ? vec3(1.0, 0.42, 0.72) : ((h4 < 0.66) ? vec3(0.35, 0.90, 1.0) : vec3(1.0, 0.92, 0.38));
    } else if (pMode == 7) {
      // Rose Petals
      px = fract(h1 + sin(t * 1.2 + fi * 2.0) * 0.06);
      py = fract(h2 - t * (0.08 + h3 * 0.07));
      radius = 0.008 + h3 * 0.013;
      pColor = (h4 > 0.45) ? vec3(1.0, 0.72, 0.82) : vec3(1.0, 0.90, 0.94);
    } else if (pMode == 9) {
      // Noir Rain (diagonal silver streaks)
      px = fract(h1 - t * 0.09);
      py = fract(h2 - t * (0.42 + h3 * 0.18));
      vec2 dRain = uv - vec2(px, py);
      float streak = smoothstep(0.004, 0.0, abs(dRain.x - dRain.y * 0.22)) *
                     smoothstep(0.045, 0.0, abs(dRain.y));
      acc += vec3(0.86, 0.89, 0.94) * streak * 0.32;
      continue;
    } else if (pMode == 10) {
      // Golden Embers (rising glow)
      px = fract(h1 + sin(t * 1.3 + fi) * 0.045);
      py = fract(h2 + t * (0.10 + h3 * 0.10));
      radius = 0.007 + h3 * 0.014;
      pColor = (h4 > 0.4) ? vec3(1.0, 0.65, 0.22) : vec3(1.0, 0.88, 0.45);
    } else if (pMode == 11) {
      // Cyber Sparks
      px = fract(h1 + t * (0.04 * (h4 - 0.5)));
      py = fract(h2 + t * (0.12 + h3 * 0.12));
      radius = 0.006 + h3 * 0.010;
      pColor = (h4 > 0.5) ? vec3(0.15, 0.96, 1.0) : vec3(1.0, 0.24, 0.82);
    } else if (pMode == 12) {
      // Fireflies
      px = fract(h1 + sin(t * 0.8 + fi * 1.7) * 0.07);
      py = fract(h2 + cos(t * 0.7 + fi * 1.3) * 0.07);
      radius = 0.008 + h3 * 0.014;
      pColor = vec3(0.48, 1.0, 0.62);
    } else if (pMode == 13) {
      // Dreamy Starlight (4-point star sparkles)
      px = fract(h1 + sin(t * 0.4 + fi) * 0.025);
      py = fract(h2 + t * 0.025);
      vec2 dStar = abs(uv - vec2(px, py));
      float crossArm = smoothstep(0.0035, 0.0, dStar.x) * smoothstep(0.024, 0.0, dStar.y) +
                       smoothstep(0.0035, 0.0, dStar.y) * smoothstep(0.024, 0.0, dStar.x);
      float core = smoothstep(0.010, 0.0, length(dStar));
      vec3 starCol = (h4 > 0.5) ? vec3(1.0, 0.94, 0.82) : vec3(0.84, 0.92, 1.0);
      acc += starCol * (crossArm * 0.45 + core * 0.40) * alpha;
      continue;
    } else if (pMode == 14) {
      // VHS Glints
      px = fract(h1 + t * 0.25);
      py = fract(h2 + floor(t * 5.0) * 0.13);
      vec2 dVhs = abs(uv - vec2(px, py));
      float bar = smoothstep(0.04, 0.0, dVhs.x) * smoothstep(0.0025, 0.0, dVhs.y);
      vec3 vhsCol = (h4 > 0.5) ? vec3(0.25, 0.95, 1.0) : vec3(1.0, 0.35, 0.55);
      acc += vhsCol * bar * 0.40;
      continue;
    }

    float d = length(uv - vec2(px, py));
    float orb = smoothstep(radius, radius * 0.15, d);
    acc += pColor * orb * alpha;
  }
  return clamp(acc, 0.0, 0.65);
}

void main() {
  vec2 uv = clamp(vTexSamplingCoord, 0.0, 1.0);
  vec4 baseColor = texture2D(uTexSampler, uv);
  vec3 rgb = baseColor.rgb;
  vec2 centered = uv - vec2(0.5, 0.5);
  float dist = length(centered);

  if (uEffectMode == 1) {
    // Cinematic Vignette (Teal & Orange / Cinema / Noir)
    float vig = smoothstep(0.38, 0.92, dist);
    rgb *= (1.0 - 0.34 * vig);
  } else if (uEffectMode == 2) {
    // Soft Dreamy Halation / Warm Glow (Dreamy / Sunset / Rose)
    vec2 px = vec2(0.0032, 0.0032);
    vec3 blurSum = (
      texture2D(uTexSampler, clamp(uv + vec2(px.x, 0.0), 0.0, 1.0)).rgb +
      texture2D(uTexSampler, clamp(uv - vec2(px.x, 0.0), 0.0, 1.0)).rgb +
      texture2D(uTexSampler, clamp(uv + vec2(0.0, px.y), 0.0, 1.0)).rgb +
      texture2D(uTexSampler, clamp(uv - vec2(0.0, px.y), 0.0, 1.0)).rgb
    ) * 0.25;
    float lum = dot(blurSum, vec3(0.299, 0.587, 0.114));
    vec3 glow = max(blurSum - vec3(0.55), vec3(0.0)) * 0.42;
    rgb = mix(rgb, blurSum, 0.18) + glow * smoothstep(0.35, 0.95, lum);
    float edgeWarm = smoothstep(0.30, 0.85, dist);
    rgb *= mix(1.0, 0.92, edgeWarm);
  } else if (uEffectMode == 3) {
    // Cyber Neon Prism Shift (Cyber Neon)
    float shift = 0.0045 * smoothstep(0.12, 0.72, dist);
    float rSplit = texture2D(uTexSampler, clamp(uv + vec2(shift, 0.0), 0.0, 1.0)).r;
    float bSplit = texture2D(uTexSampler, clamp(uv - vec2(shift, 0.0), 0.0, 1.0)).b;
    rgb = vec3(mix(rgb.r, rSplit, 0.75), rgb.g, mix(rgb.b, bSplit, 0.75));
    float vig = smoothstep(0.45, 0.95, dist);
    rgb = mix(rgb, rgb * vec3(0.78, 0.72, 1.08), vig * 0.45);
  } else if (uEffectMode == 4) {
    // Retro VHS Analog Scanlines + Chroma Bleed + Tape Grain (VHS)
    float jitter = sin(uTimeSec * 14.0 + uv.y * 42.0) * 0.0012;
    float rCh = texture2D(uTexSampler, clamp(uv + vec2(0.004 + jitter, 0.0), 0.0, 1.0)).r;
    float bCh = texture2D(uTexSampler, clamp(uv - vec2(0.004 - jitter, 0.0), 0.0, 1.0)).b;
    rgb = vec3(mix(rgb.r, rCh, 0.7), rgb.g, mix(rgb.b, bCh, 0.7));
    float scan = sin(uv.y * 340.0 + uTimeSec * 6.0) * 0.035;
    float grain = (randNoise(uv * 180.0 + vec2(uTimeSec * 3.1, uTimeSec * 1.7)) - 0.5) * 0.05;
    float vig = smoothstep(0.40, 0.94, dist);
    rgb = (rgb - scan + grain) * (1.0 - 0.25 * vig);
  } else if (uEffectMode == 5) {
    // Matte 35mm Film Grain + Soft Vignette (Matte Film / Vintage)
    float grain = (randNoise(uv * 220.0 + vec2(uTimeSec * 2.3, uTimeSec * 4.1)) - 0.5) * 0.038;
    float vig = smoothstep(0.42, 0.94, dist);
    rgb = (rgb + grain) * (1.0 - 0.22 * vig);
  }

  if (uParticleMode > 0) {
    rgb += computeExportParticles(uv, uTimeSec, uParticleMode);
  }

  gl_FragColor = vec4(clamp(rgb, 0.0, 1.0), baseColor.a);
}
"""
    }
}
