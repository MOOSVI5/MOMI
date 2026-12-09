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
 * Custom hardware-accelerated Media3 video effects (color matrices + OpenGL ES 2.0 shaders)
 * used identically for live ExoPlayer preview and Transformer MP4 export.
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

    fun buildVideoEffects(
        filterTag: String,
        brightness: Float = 0f,
        contrast: Float = 1f,
        warmth: Float = 0f,
        includeCreativeShader: Boolean = true
    ): List<Effect> {
        val cleanTag = filterTag.trim().uppercase().ifBlank { "NONE" }
        val hasToneEdit = kotlin.math.abs(brightness) >= 0.01f ||
            kotlin.math.abs(contrast - 1f) >= 0.01f ||
            kotlin.math.abs(warmth) >= 0.01f
        val shaderMode = if (includeCreativeShader) shaderModeForFilter(cleanTag) else CreativeShaderMode.NONE
        if (cleanTag == "NONE" && !hasToneEdit && shaderMode == CreativeShaderMode.NONE) {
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
        if (shaderMode != CreativeShaderMode.NONE) {
            effects.add(MomiCreativeVideoShaderEffect(shaderMode))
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
    private val mode: MomiVideoEffects.CreativeShaderMode
) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return MomiCreativeShaderProgram(useHdr = useHdr, mode = mode)
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean =
        mode == MomiVideoEffects.CreativeShaderMode.NONE

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MomiCreativeVideoShaderEffect) return false
        return mode == other.mode
    }

    override fun hashCode(): Int = mode.hashCode()
}

@OptIn(UnstableApi::class)
private class MomiCreativeShaderProgram(
    useHdr: Boolean,
    private val mode: MomiVideoEffects.CreativeShaderMode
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
            val timeSec = ((presentationTimeUs % 60_000_000L) / 1_000_000f)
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
uniform float uTimeSec;
varying vec2 vTexSamplingCoord;

float randNoise(vec2 co) {
  return fract(sin(dot(co.xy, vec2(12.9898, 78.233))) * 43758.5453);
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

  gl_FragColor = vec4(clamp(rgb, 0.0, 1.0), baseColor.a);
}
"""
    }
}
