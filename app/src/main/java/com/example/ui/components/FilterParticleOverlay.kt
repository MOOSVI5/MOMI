package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import com.example.util.MediaAssets
import com.example.util.MomiVideoEffects.FilterParticlePreset
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

internal data class ParticleSeed(
    val x0: Float,
    val y0: Float,
    val radiusFrac: Float,
    val speedY: Float,
    val speedX: Float,
    val swayAmp: Float,
    val swayFreq: Float,
    val phase: Float,
    val twinkleFreq: Float,
    val colorIndex: Int,
    val rotationDeg: Float,
    val spinSpeedDeg: Float
)

internal object ParticleOverlayEngine {
    fun baseCountFor(preset: FilterParticlePreset): Int = when (preset) {
        FilterParticlePreset.NONE -> 0
        FilterParticlePreset.VELVET_BOKEH, FilterParticlePreset.CINE_DUST -> 20
        FilterParticlePreset.SUN_MOTES, FilterParticlePreset.SILVER_DUST -> 24
        FilterParticlePreset.FILM_DUST, FilterParticlePreset.VHS_STATIC -> 26
        FilterParticlePreset.NOIR_RAIN -> 30
        FilterParticlePreset.SNOW_DRIFT, FilterParticlePreset.ROSE_PETALS -> 26
        FilterParticlePreset.GOLDEN_EMBERS, FilterParticlePreset.NEON_SPARKS,
        FilterParticlePreset.FIREFLIES, FilterParticlePreset.STARLIGHT,
        FilterParticlePreset.CONFETTI_GLINT -> 28
    }

    fun generateSeeds(preset: FilterParticlePreset, count: Int): List<ParticleSeed> {
        if (preset == FilterParticlePreset.NONE || count <= 0) return emptyList()
        val rng = Random(preset.ordinal * 7919 + 42)
        return List(count) {
            ParticleSeed(
                x0 = rng.nextFloat(),
                y0 = rng.nextFloat(),
                radiusFrac = 0.35f + rng.nextFloat() * 0.65f,
                speedY = when (preset) {
                    FilterParticlePreset.NOIR_RAIN -> 0.55f + rng.nextFloat() * 0.45f
                    FilterParticlePreset.SNOW_DRIFT, FilterParticlePreset.ROSE_PETALS -> 0.08f + rng.nextFloat() * 0.10f
                    FilterParticlePreset.GOLDEN_EMBERS, FilterParticlePreset.NEON_SPARKS -> -(0.09f + rng.nextFloat() * 0.12f)
                    FilterParticlePreset.VELVET_BOKEH, FilterParticlePreset.CINE_DUST,
                    FilterParticlePreset.SUN_MOTES, FilterParticlePreset.STARLIGHT -> -(0.025f + rng.nextFloat() * 0.045f)
                    FilterParticlePreset.FIREFLIES -> (rng.nextFloat() - 0.5f) * 0.06f
                    FilterParticlePreset.FILM_DUST, FilterParticlePreset.VHS_STATIC -> (rng.nextFloat() - 0.5f) * 0.04f
                    else -> -(0.04f + rng.nextFloat() * 0.06f)
                },
                speedX = when (preset) {
                    FilterParticlePreset.NOIR_RAIN -> -0.14f - rng.nextFloat() * 0.06f
                    FilterParticlePreset.VHS_STATIC -> 0.18f + rng.nextFloat() * 0.22f
                    FilterParticlePreset.FIREFLIES -> (rng.nextFloat() - 0.5f) * 0.06f
                    else -> (rng.nextFloat() - 0.5f) * 0.025f
                },
                swayAmp = when (preset) {
                    FilterParticlePreset.NOIR_RAIN, FilterParticlePreset.VHS_STATIC -> 0.004f
                    FilterParticlePreset.ROSE_PETALS, FilterParticlePreset.FIREFLIES -> 0.045f + rng.nextFloat() * 0.035f
                    else -> 0.015f + rng.nextFloat() * 0.025f
                },
                swayFreq = 0.6f + rng.nextFloat() * 1.4f,
                phase = rng.nextFloat() * (2f * PI.toFloat()),
                twinkleFreq = 1.4f + rng.nextFloat() * 2.6f,
                colorIndex = rng.nextInt(3),
                rotationDeg = rng.nextFloat() * 360f,
                spinSpeedDeg = (rng.nextFloat() - 0.5f) * 48f
            )
        }
    }

    fun wrapUnit(value: Float): Float {
        val m = value % 1f
        return if (m < 0f) m + 1f else m
    }
}

/**
 * High-performance Compose Canvas overlay that draws filter-matched animated particles
 * (bokeh, embers, starlight, rose petals, cyber sparks, fireflies, snow, noir rain, 35mm dust)
 * cleanly without triggering Compose recomposition per animation frame.
 */
@Composable
fun FilterParticleOverlay(
    filterTag: String,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
    densityScale: Float = 1f,
    opacityScale: Float = 1f
) {
    val preset = remember(filterTag) { MediaAssets.particlePresetForFilter(filterTag) }
    if (preset == FilterParticlePreset.NONE) return

    val targetCount = remember(preset, densityScale) {
        (ParticleOverlayEngine.baseCountFor(preset) * densityScale.coerceIn(0.25f, 1.5f))
            .toInt()
            .coerceAtLeast(6)
    }
    val seeds = remember(preset, targetCount) {
        ParticleOverlayEngine.generateSeeds(preset, targetCount)
    }
    var elapsedSec by remember(preset) { mutableFloatStateOf(0.4f) }

    LaunchedEffect(animate, preset) {
        if (!animate) return@LaunchedEffect
        var lastFrameMs = -1L
        while (isActive) {
            withFrameMillis { frameMs ->
                if (lastFrameMs >= 0L) {
                    val deltaSec = ((frameMs - lastFrameMs).coerceIn(0L, 50L)) / 1000f
                    elapsedSec += deltaSec
                }
                lastFrameMs = frameMs
            }
        }
    }

    val starPath = remember { Path() }

    Canvas(
        modifier = modifier
            .clipToBounds()
            .testTag("filter_particle_overlay_${preset.id}")
    ) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas
        val t = elapsedSec
        val minDim = minOf(w, h)
        val alphaClamp = opacityScale.coerceIn(0.15f, 1f)

        seeds.forEachIndexed { idx, p ->
            val rawX = p.x0 + p.speedX * t + sin(t * p.swayFreq + p.phase) * p.swayAmp
            val rawY = p.y0 + p.speedY * t +
                if (preset == FilterParticlePreset.FIREFLIES) cos(t * 0.9f + p.phase) * 0.03f else 0f
            val x = ParticleOverlayEngine.wrapUnit(rawX) * w
            val y = ParticleOverlayEngine.wrapUnit(rawY) * h
            val twinkle = 0.45f + 0.55f * (0.5f + 0.5f * sin(t * p.twinkleFreq + p.phase))
            val color = paletteColor(preset, p.colorIndex)

            when (preset) {
                FilterParticlePreset.STARLIGHT -> {
                    val radius = (minDim * 0.014f + minDim * 0.020f * p.radiusFrac).coerceIn(3f, 18f)
                    val a = (0.35f + 0.58f * twinkle) * alphaClamp
                    // Soft pastel halo
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(color.copy(alpha = a * 0.55f), Color.Transparent),
                            center = Offset(x, y),
                            radius = radius * 1.9f
                        ),
                        radius = radius * 1.9f,
                        center = Offset(x, y),
                        blendMode = BlendMode.Plus
                    )
                    // Crisp 4-point star sparkle
                    if (idx % 2 == 0) {
                        rotate(degrees = p.rotationDeg + t * 14f, pivot = Offset(x, y)) {
                            drawFourPointStar(starPath, Offset(x, y), radius * 1.25f, color.copy(alpha = a))
                        }
                    }
                }

                FilterParticlePreset.GOLDEN_EMBERS -> {
                    val radius = (minDim * 0.006f + minDim * 0.011f * p.radiusFrac).coerceIn(2.2f, 11f)
                    val a = (0.42f + 0.52f * twinkle) * alphaClamp
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(color.copy(alpha = a * 0.72f), Color.Transparent),
                            center = Offset(x, y),
                            radius = radius * 2.5f
                        ),
                        radius = radius * 2.5f,
                        center = Offset(x, y),
                        blendMode = BlendMode.Plus
                    )
                    drawCircle(
                        color = Color(0xFFFFF5D6).copy(alpha = a * 0.9f),
                        radius = radius * 0.55f,
                        center = Offset(x, y),
                        blendMode = BlendMode.Plus
                    )
                }

                FilterParticlePreset.NEON_SPARKS -> {
                    val radius = (minDim * 0.006f + minDim * 0.009f * p.radiusFrac).coerceIn(2f, 10f)
                    val a = (0.40f + 0.55f * twinkle) * alphaClamp
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(color.copy(alpha = a * 0.78f), Color.Transparent),
                            center = Offset(x, y),
                            radius = radius * 2.4f
                        ),
                        radius = radius * 2.4f,
                        center = Offset(x, y),
                        blendMode = BlendMode.Plus
                    )
                    rotate(degrees = 45f + t * p.spinSpeedDeg, pivot = Offset(x, y)) {
                        drawRect(
                            color = Color.White.copy(alpha = a * 0.85f),
                            topLeft = Offset(x - radius * 0.45f, y - radius * 0.45f),
                            size = Size(radius * 0.9f, radius * 0.9f)
                        )
                    }
                }

                FilterParticlePreset.FIREFLIES -> {
                    val pulse = sin(t * p.twinkleFreq * 0.75f + p.phase)
                    val glowAlpha = ((pulse * 0.5f + 0.5f).let { it * it } * 0.85f + 0.1f) * alphaClamp
                    val radius = (minDim * 0.008f + minDim * 0.014f * p.radiusFrac).coerceIn(3f, 15f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(color.copy(alpha = glowAlpha * 0.82f), Color.Transparent),
                            center = Offset(x, y),
                            radius = radius * 2.4f
                        ),
                        radius = radius * 2.4f,
                        center = Offset(x, y),
                        blendMode = BlendMode.Plus
                    )
                    drawCircle(
                        color = Color(0xFFECFCCB).copy(alpha = glowAlpha),
                        radius = radius * 0.42f,
                        center = Offset(x, y)
                    )
                }

                FilterParticlePreset.ROSE_PETALS -> {
                    val petalW = (minDim * 0.014f + minDim * 0.016f * p.radiusFrac).coerceIn(4f, 16f)
                    val petalH = petalW * 0.58f
                    val a = (0.38f + 0.40f * twinkle) * alphaClamp
                    rotate(degrees = p.rotationDeg + t * p.spinSpeedDeg, pivot = Offset(x, y)) {
                        drawOval(
                            color = color.copy(alpha = a),
                            topLeft = Offset(x - petalW * 0.5f, y - petalH * 0.5f),
                            size = Size(petalW, petalH)
                        )
                    }
                    if (idx % 3 == 0) {
                        drawCircle(
                            color = Color.White.copy(alpha = a * 0.55f),
                            radius = petalW * 0.18f,
                            center = Offset(x + petalW * 0.4f, y - petalH * 0.4f),
                            blendMode = BlendMode.Plus
                        )
                    }
                }

                FilterParticlePreset.CINE_DUST,
                FilterParticlePreset.VELVET_BOKEH,
                FilterParticlePreset.SUN_MOTES -> {
                    val isLargeOrb = idx % 3 == 0
                    val radius = if (isLargeOrb) {
                        (minDim * 0.018f + minDim * 0.028f * p.radiusFrac).coerceIn(6f, 28f)
                    } else {
                        (minDim * 0.005f + minDim * 0.008f * p.radiusFrac).coerceIn(2f, 9f)
                    }
                    val a = (if (isLargeOrb) 0.18f + 0.20f * twinkle else 0.35f + 0.45f * twinkle) * alphaClamp
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(color.copy(alpha = a), Color.Transparent),
                            center = Offset(x, y),
                            radius = radius * 1.8f
                        ),
                        radius = radius * 1.8f,
                        center = Offset(x, y),
                        blendMode = BlendMode.Plus
                    )
                    if (isLargeOrb) {
                        drawCircle(
                            color = color.copy(alpha = a * 0.65f),
                            radius = radius * 0.9f,
                            center = Offset(x, y),
                            style = Stroke(width = 1.1f)
                        )
                    }
                }

                FilterParticlePreset.NOIR_RAIN -> {
                    val len = (minDim * 0.032f + minDim * 0.045f * p.radiusFrac).coerceIn(10f, 38f)
                    val a = (0.20f + 0.35f * twinkle) * alphaClamp
                    drawLine(
                        color = color.copy(alpha = a),
                        start = Offset(x, y),
                        end = Offset(x - len * 0.24f, y + len),
                        strokeWidth = 1.2f + p.radiusFrac * 0.8f,
                        cap = StrokeCap.Round
                    )
                }

                FilterParticlePreset.SNOW_DRIFT,
                FilterParticlePreset.SILVER_DUST -> {
                    val radius = (minDim * 0.004f + minDim * 0.009f * p.radiusFrac).coerceIn(1.8f, 9f)
                    val a = (0.35f + 0.50f * twinkle) * alphaClamp
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(color.copy(alpha = a), Color.Transparent),
                            center = Offset(x, y),
                            radius = radius * 1.7f
                        ),
                        radius = radius * 1.7f,
                        center = Offset(x, y)
                    )
                    drawCircle(
                        color = color.copy(alpha = a),
                        radius = radius * 0.5f,
                        center = Offset(x, y)
                    )
                }

                FilterParticlePreset.FILM_DUST -> {
                    val flickerStep = ((t * 6f).toInt() + idx * 3) % 11
                    val jitterX = if (flickerStep == 0) (minDim * 0.012f) else 0f
                    val radius = (minDim * 0.0025f + minDim * 0.0045f * p.radiusFrac).coerceIn(1.2f, 4.5f)
                    val a = (0.24f + 0.38f * twinkle) * alphaClamp
                    drawCircle(
                        color = color.copy(alpha = a),
                        radius = radius,
                        center = Offset(x + jitterX, y)
                    )
                    if (idx % 7 == 0 && flickerStep < 3) {
                        val scratchLen = minDim * 0.045f
                        drawLine(
                            color = color.copy(alpha = a * 0.55f),
                            start = Offset(x, y),
                            end = Offset(x + 1.5f, y + scratchLen),
                            strokeWidth = 0.9f
                        )
                    }
                }

                FilterParticlePreset.VHS_STATIC -> {
                    val step = (t * 9f).toInt()
                    val snapY = ParticleOverlayEngine.wrapUnit(p.y0 + ((step * 17 + idx * 7) % 100) / 100f) * h
                    val barW = (minDim * 0.025f + minDim * 0.045f * p.radiusFrac).coerceIn(8f, 36f)
                    val barH = (1.5f + p.radiusFrac * 1.5f).coerceIn(1.5f, 3.2f)
                    val a = (0.25f + 0.42f * twinkle) * alphaClamp
                    drawRect(
                        color = color.copy(alpha = a),
                        topLeft = Offset(x - barW * 0.5f, snapY),
                        size = Size(barW, barH),
                        blendMode = BlendMode.Plus
                    )
                }

                FilterParticlePreset.CONFETTI_GLINT -> {
                    val radius = (minDim * 0.005f + minDim * 0.008f * p.radiusFrac).coerceIn(2f, 9f)
                    val a = (0.38f + 0.50f * twinkle) * alphaClamp
                    rotate(degrees = p.rotationDeg + t * p.spinSpeedDeg, pivot = Offset(x, y)) {
                        drawFourPointStar(starPath, Offset(x, y), radius * 1.25f, color.copy(alpha = a))
                    }
                }

                FilterParticlePreset.NONE -> Unit
            }
        }
    }
}

private fun DrawScope.drawFourPointStar(
    path: Path,
    center: Offset,
    outerRadius: Float,
    color: Color
) {
    val inner = outerRadius * 0.24f
    path.reset()
    path.moveTo(center.x, center.y - outerRadius)
    path.lineTo(center.x + inner, center.y - inner)
    path.lineTo(center.x + outerRadius, center.y)
    path.lineTo(center.x + inner, center.y + inner)
    path.lineTo(center.x, center.y + outerRadius)
    path.lineTo(center.x - inner, center.y + inner)
    path.lineTo(center.x - outerRadius, center.y)
    path.lineTo(center.x - inner, center.y - inner)
    path.close()
    drawPath(path = path, color = color, blendMode = BlendMode.Plus)
}

private fun paletteColor(preset: FilterParticlePreset, colorIndex: Int): Color = when (preset) {
    FilterParticlePreset.SNOW_DRIFT -> when (colorIndex) {
        0 -> Color(0xFFE0F2FE)
        1 -> Color(0xFFBAE6FD)
        else -> Color(0xFFFFFFFF)
    }
    FilterParticlePreset.VELVET_BOKEH -> when (colorIndex) {
        0 -> Color(0xFFFB7185)
        1 -> Color(0xFFFDE68A)
        else -> Color(0xFFFDA4AF)
    }
    FilterParticlePreset.SUN_MOTES -> when (colorIndex) {
        0 -> Color(0xFFFCD34D)
        1 -> Color(0xFFFBBF24)
        else -> Color(0xFFFEF3C7)
    }
    FilterParticlePreset.FILM_DUST -> when (colorIndex) {
        0 -> Color(0xFFFEF3C7)
        1 -> Color(0xFFFDE68A)
        else -> Color(0xFFE7E5E4)
    }
    FilterParticlePreset.CONFETTI_GLINT -> when (colorIndex) {
        0 -> Color(0xFF38BDF8)
        1 -> Color(0xFFF472B6)
        else -> Color(0xFFFACC15)
    }
    FilterParticlePreset.CINE_DUST -> when (colorIndex) {
        0 -> Color(0xFF22D3EE)
        1 -> Color(0xFFFB923C)
        else -> Color(0xFFFDE68A)
    }
    FilterParticlePreset.ROSE_PETALS -> when (colorIndex) {
        0 -> Color(0xFFF9A8D4)
        1 -> Color(0xFFFBCFE8)
        else -> Color(0xFFFFE4E6)
    }
    FilterParticlePreset.SILVER_DUST -> when (colorIndex) {
        0 -> Color(0xFFF3F4F6)
        1 -> Color(0xFFD1D5DB)
        else -> Color(0xFFFFFFFF)
    }
    FilterParticlePreset.NOIR_RAIN -> when (colorIndex) {
        0 -> Color(0xFFE5E7EB)
        1 -> Color(0xFFCBD5E1)
        else -> Color(0xFF94A3B8)
    }
    FilterParticlePreset.GOLDEN_EMBERS -> when (colorIndex) {
        0 -> Color(0xFFFB923C)
        1 -> Color(0xFFFBBF24)
        else -> Color(0xFFF97316)
    }
    FilterParticlePreset.NEON_SPARKS -> when (colorIndex) {
        0 -> Color(0xFF22D3EE)
        1 -> Color(0xFFE879F9)
        else -> Color(0xFF38BDF8)
    }
    FilterParticlePreset.FIREFLIES -> when (colorIndex) {
        0 -> Color(0xFF4ADE80)
        1 -> Color(0xFFA3E635)
        else -> Color(0xFF34D399)
    }
    FilterParticlePreset.STARLIGHT -> when (colorIndex) {
        0 -> Color(0xFFFEF9C3)
        1 -> Color(0xFFE0E7FF)
        else -> Color(0xFFFCE7F3)
    }
    FilterParticlePreset.VHS_STATIC -> when (colorIndex) {
        0 -> Color(0xFF22D3EE)
        1 -> Color(0xFFF43F5E)
        else -> Color(0xFFE2E8F0)
    }
    FilterParticlePreset.NONE -> Color.Transparent
}
