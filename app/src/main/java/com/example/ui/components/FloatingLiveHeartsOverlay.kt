package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

val FloatingLiveHeartPalette: List<Long> = listOf(
    0xFFFF4D6D,
    0xFFFF758F,
    0xFFFB7185,
    0xFFF43F5E,
    0xFFFFB703,
    0xFFFF85A1
)

data class FloatingHeartParticle(
    val id: Long,
    val colorHex: Long,
    val startXFraction: Float,
    val driftDirection: Float,
    val driftAmplitudeDp: Float,
    val wobbleCycles: Float,
    val riseFraction: Float,
    val peakScale: Float,
    val sizeDp: Float,
    val rotationDeg: Float,
    val durationMs: Int
)

fun createFloatingHeartParticle(seed: Long): FloatingHeartParticle {
    // Deterministic mixing hash so rapid taps vary smoothly in color, curve, scale, and speed.
    val mixed = ((seed * 6364136223846793005L) + 1442695040888963407L) ushr 16
    val colorIndex = ((seed.coerceAtLeast(0L) + (mixed and 0xFFL)) % FloatingLiveHeartPalette.size).toInt()

    fun unitFloat(shift: Int): Float {
        val bits = ((mixed ushr shift) and 0xFFL).toFloat() / 255f
        return bits.coerceIn(0f, 1f)
    }

    val startXFraction = 0.28f + unitFloat(0) * 0.54f
    val driftDirection = if ((mixed and 1L) == 0L) 1f else -1f
    val driftAmplitudeDp = 14f + unitFloat(8) * 20f
    val wobbleCycles = 1.25f + unitFloat(16) * 1.35f
    val riseFraction = 0.74f + unitFloat(24) * 0.24f
    val peakScale = 1.14f + unitFloat(32) * 0.30f
    val sizeDp = 24f + unitFloat(40) * 12f
    val rotationDeg = (unitFloat(12) - 0.5f) * 34f
    val durationMs = (1380 + (unitFloat(20) * 520f).roundToInt()).coerceIn(1380, 1900)

    return FloatingHeartParticle(
        id = seed,
        colorHex = FloatingLiveHeartPalette[colorIndex],
        startXFraction = startXFraction,
        driftDirection = driftDirection,
        driftAmplitudeDp = driftAmplitudeDp,
        wobbleCycles = wobbleCycles,
        riseFraction = riseFraction,
        peakScale = peakScale,
        sizeDp = sizeDp,
        rotationDeg = rotationDeg,
        durationMs = durationMs
    )
}

/**
 * Computes how many remote hearts should spawn when [currentCount] changes, absorbing any
 * optimistic increments already triggered locally by [localTapCredit].
 * Returns Pair(remoteSpawnsToEmit, remainingLocalCredit).
 */
fun computeRemoteHeartDelta(
    previousCount: Long?,
    currentCount: Long,
    localTapCredit: Int
): Pair<Int, Int> {
    if (previousCount == null) return 0 to localTapCredit.coerceAtLeast(0)
    if (currentCount <= previousCount) return 0 to localTapCredit.coerceAtLeast(0)
    val diff = (currentCount - previousCount).coerceAtMost(24L).toInt()
    val absorbed = minOf(diff, localTapCredit.coerceAtLeast(0))
    val remoteSpawns = (diff - absorbed).coerceIn(0, 6)
    val remainingCredit = (localTapCredit - absorbed).coerceAtLeast(0)
    return remoteSpawns to remainingCredit
}

private val HeartFloatEasing = CubicBezierEasing(0.20f, 0.65f, 0.32f, 1.0f)

@Composable
fun FloatingLiveHeartsOverlay(
    localBurstTick: Int,
    remoteBurstTick: Int = 0,
    remoteBurstCount: Int = 1,
    maxParticles: Int = 28,
    modifier: Modifier = Modifier
) {
    val particles = remember { mutableStateListOf<FloatingHeartParticle>() }
    var nextSeed by remember { mutableLongStateOf(1L) }

    fun spawnParticle() {
        if (particles.size >= maxParticles) {
            particles.removeAt(0)
        }
        val seed = nextSeed
        nextSeed += 1L
        particles.add(createFloatingHeartParticle(seed))
    }

    LaunchedEffect(localBurstTick) {
        if (localBurstTick > 0) {
            spawnParticle()
            // Subtle trailing accent heart for a richer burst feel on tap.
            delay(75L)
            spawnParticle()
        }
    }

    LaunchedEffect(remoteBurstTick) {
        if (remoteBurstTick > 0) {
            val count = remoteBurstCount.coerceIn(1, 6)
            repeat(count) { idx ->
                spawnParticle()
                if (idx < count - 1) {
                    delay(95L)
                }
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .width(140.dp)
            .height(320.dp)
    ) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }

        particles.forEach { particle ->
            key(particle.id) {
                FloatingHeartItem(
                    particle = particle,
                    containerWidthPx = widthPx,
                    containerHeightPx = heightPx,
                    onFinished = { finishedId ->
                        particles.removeAll { it.id == finishedId }
                    }
                )
            }
        }
    }
}

@Composable
private fun FloatingHeartItem(
    particle: FloatingHeartParticle,
    containerWidthPx: Float,
    containerHeightPx: Float,
    onFinished: (Long) -> Unit
) {
    val progress = remember(particle.id) { Animatable(0f) }
    val density = LocalDensity.current

    LaunchedEffect(particle.id) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = particle.durationMs,
                easing = HeartFloatEasing
            )
        )
        onFinished(particle.id)
    }

    val t = progress.value.coerceIn(0f, 1f)
    val sizePx = with(density) { particle.sizeDp.dp.toPx() }
    val driftPx = with(density) { particle.driftAmplitudeDp.dp.toPx() }

    val availableWidth = (containerWidthPx - sizePx).coerceAtLeast(0f)
    val availableHeight = (containerHeightPx - sizePx).coerceAtLeast(0f)

    val baseX = availableWidth * particle.startXFraction
    val swayX = sin(t * PI * particle.wobbleCycles).toFloat() * particle.driftDirection * driftPx
    val xPx = (baseX + swayX).coerceIn(0f, availableWidth)
    val yPx = (availableHeight - availableHeight * particle.riseFraction * t).coerceIn(0f, availableHeight)

    val scale = when {
        t < 0.14f -> {
            val k = t / 0.14f
            0.25f + (particle.peakScale - 0.25f) * k
        }
        t < 0.30f -> {
            val k = (t - 0.14f) / 0.16f
            particle.peakScale - (particle.peakScale - 1.0f) * k
        }
        else -> {
            val k = (t - 0.30f) / 0.70f
            1.0f - 0.14f * k
        }
    }

    val alpha = when {
        t < 0.08f -> (t / 0.08f).coerceIn(0f, 1f)
        t > 0.68f -> ((1f - t) / 0.32f).coerceIn(0f, 1f)
        else -> 1f
    }

    val rotation = cos(t * PI * particle.wobbleCycles).toFloat() * particle.rotationDeg

    androidx.compose.foundation.layout.Box(
        modifier = Modifier
            .offset { IntOffset(xPx.roundToInt(), yPx.roundToInt()) }
            .size(particle.sizeDp.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
                rotationZ = rotation
            },
        contentAlignment = androidx.compose.ui.Alignment.Center
    ) {
        val heartColor = Color(particle.colorHex)
        Icon(
            imageVector = Icons.Filled.Favorite,
            contentDescription = null,
            tint = heartColor.copy(alpha = 0.28f),
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = 1.24f
                    scaleY = 1.24f
                }
        )
        Icon(
            imageVector = Icons.Filled.Favorite,
            contentDescription = null,
            tint = heartColor,
            modifier = Modifier.fillMaxSize()
        )
    }
}
