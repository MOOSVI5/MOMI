package com.example.ui.screens.Games

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

enum class LudoParticleShape {
    SPARK,
    STAR,
    RING,
    CONFETTI
}

data class LudoParticleSpec(
    var xNorm: Float,
    var yNorm: Float,
    var vxNorm: Float,
    var vyNorm: Float,
    var sizeRatio: Float,
    var color: Color,
    var ageSec: Float = 0f,
    val maxLifeSec: Float,
    var rotationDeg: Float = 0f,
    var rotSpeedDeg: Float = 0f,
    val gravityNorm: Float = 0f,
    val drag: Float = 1.6f,
    val shape: LudoParticleShape = LudoParticleShape.SPARK,
    val ringMaxRadiusRatio: Float = 0.14f
) {
    val progress: Float
        get() = (ageSec / maxLifeSec).coerceIn(0f, 1f)

    val alpha: Float
        get() {
            val t = progress
            return when (shape) {
                LudoParticleShape.RING -> (1f - t) * (1f - t) * 0.85f
                else -> {
                    val fadeIn = (t / 0.12f).coerceIn(0f, 1f)
                    val fadeOut = (1f - ((t - 0.35f) / 0.65f).coerceIn(0f, 1f))
                    fadeIn * fadeOut
                }
            }
        }
}

class LudoParticleEngine(
    private val random: Random = Random.Default
) {
    private val particles = mutableListOf<LudoParticleSpec>()

    var triggerTick by mutableIntStateOf(0)
        private set

    private var frameVersion by mutableLongStateOf(0L)

    fun activeCount(): Int = particles.size

    fun hasActiveParticles(): Boolean = particles.isNotEmpty()

    fun snapshotParticles(): List<LudoParticleSpec> {
        // Read frameVersion so Compose Canvas observes frame advances cleanly
        @Suppress("UNUSED_VARIABLE")
        val v = frameVersion
        return particles.toList()
    }

    fun clear() {
        particles.clear()
        frameVersion += 1L
    }

    fun emitDiceRollBurst(
        player: Int,
        diceValue: Int,
        isInitialSpin: Boolean = false
    ) {
        val origin = if (player == 1) 0.20f to 0.20f else 0.80f to 0.80f
        val teamGlow = if (player == 1) GamesColors.PlayerRedGlow else GamesColors.PlayerBlueGlow
        val isSix = !isInitialSpin && diceValue == 6

        if (isInitialSpin) {
            emitSwirl(
                cx = origin.first,
                cy = origin.second,
                count = 14,
                primary = GamesColors.GoldLight,
                secondary = teamGlow,
                maxSpeed = 0.28f
            )
            emitRing(origin.first, origin.second, GamesColors.GoldLight.copy(alpha = 0.7f), 0.11f, 0.42f)
        } else if (isSix) {
            // Grand golden + team celebration on rolling 6
            emitBurst(
                cx = origin.first,
                cy = origin.second,
                count = 26,
                colors = listOf(GamesColors.GoldLight, GamesColors.Gold, Color.White, teamGlow),
                maxSpeed = 0.48f,
                lifeRange = 0.55f..0.95f,
                allowStars = true
            )
            emitBurst(
                cx = 0.50f,
                cy = 0.50f,
                count = 16,
                colors = listOf(GamesColors.GoldLight, Color(0xFFFFF4C2), teamGlow),
                maxSpeed = 0.38f,
                lifeRange = 0.50f..0.85f,
                allowStars = true
            )
            emitRing(origin.first, origin.second, GamesColors.GoldLight, 0.16f, 0.55f)
            emitRing(0.50f, 0.50f, teamGlow, 0.18f, 0.60f)
        } else {
            emitBurst(
                cx = origin.first,
                cy = origin.second,
                count = 18,
                colors = listOf(GamesColors.GoldLight, teamGlow, Color(0xFFFFF6DC)),
                maxSpeed = 0.34f,
                lifeRange = 0.42f..0.72f,
                allowStars = true
            )
            emitRing(origin.first, origin.second, teamGlow, 0.11f, 0.45f)
        }

        trimCap()
        triggerTick += 1
        frameVersion += 1L
    }

    fun emitCaptureExplosion(
        boardXNorm: Float,
        boardYNorm: Float,
        capturedPlayer: Int,
        capturingPlayer: Int
    ) {
        val cx = boardXNorm.coerceIn(0.05f, 0.95f)
        val cy = boardYNorm.coerceIn(0.05f, 0.95f)
        val capturedColor = if (capturedPlayer == 1) GamesColors.PlayerRedGlow else GamesColors.PlayerBlueGlow
        val attackerColor = if (capturingPlayer == 1) GamesColors.PlayerRedGlow else GamesColors.PlayerBlueGlow

        emitRing(cx, cy, GamesColors.Danger, 0.20f, 0.58f)
        emitRing(cx, cy, GamesColors.GoldLight, 0.14f, 0.44f)

        emitBurst(
            cx = cx,
            cy = cy,
            count = 36,
            colors = listOf(
                GamesColors.Danger,
                capturedColor,
                GamesColors.GoldLight,
                Color.White,
                attackerColor
            ),
            maxSpeed = 0.62f,
            lifeRange = 0.52f..0.95f,
            allowStars = true,
            gravity = 0.22f
        )

        trimCap()
        triggerTick += 1
        frameVersion += 1L
    }

    fun emitFinishCelebration(
        boardXNorm: Float = 0.50f,
        boardYNorm: Float = 0.50f,
        player: Int = 1,
        isMatchVictory: Boolean = false
    ) {
        val cx = boardXNorm.coerceIn(0.05f, 0.95f)
        val cy = boardYNorm.coerceIn(0.05f, 0.95f)
        val teamColor = if (player == 1) GamesColors.PlayerRedGlow else GamesColors.PlayerBlueGlow
        val count = if (isMatchVictory) 46 else 24

        emitRing(cx, cy, GamesColors.Success, if (isMatchVictory) 0.28f else 0.16f, 0.72f)
        emitRing(cx, cy, GamesColors.GoldLight, if (isMatchVictory) 0.20f else 0.11f, 0.54f)

        repeat(count) {
            val angle = random.nextFloat() * (2f * PI.toFloat())
            val speed = (0.14f + random.nextFloat() * if (isMatchVictory) 0.54f else 0.36f)
            val palette = listOf(GamesColors.GoldLight, GamesColors.Success, teamColor, Color.White)
            particles += LudoParticleSpec(
                xNorm = cx,
                yNorm = cy,
                vxNorm = cos(angle) * speed,
                vyNorm = sin(angle) * speed - 0.10f,
                sizeRatio = 0.010f + random.nextFloat() * 0.011f,
                color = palette[random.nextInt(palette.size)],
                maxLifeSec = 0.70f + random.nextFloat() * 0.55f,
                rotationDeg = random.nextFloat() * 360f,
                rotSpeedDeg = (random.nextFloat() - 0.5f) * 420f,
                gravityNorm = 0.32f,
                drag = 1.15f,
                shape = if (random.nextFloat() < 0.6f) LudoParticleShape.CONFETTI else LudoParticleShape.STAR
            )
        }

        trimCap()
        triggerTick += 1
        frameVersion += 1L
    }

    fun step(dtSec: Float) {
        val safeDt = dtSec.coerceIn(0.001f, 0.05f)
        if (particles.isEmpty()) return
        val iter = particles.iterator()
        while (iter.hasNext()) {
            val p = iter.next()
            p.ageSec += safeDt
            if (p.ageSec >= p.maxLifeSec) {
                iter.remove()
                continue
            }
            if (p.shape != LudoParticleShape.RING) {
                val damp = (1f - p.drag * safeDt).coerceIn(0.55f, 1f)
                p.vxNorm *= damp
                p.vyNorm = p.vyNorm * damp + p.gravityNorm * safeDt
                p.xNorm += p.vxNorm * safeDt
                p.yNorm += p.vyNorm * safeDt
                p.rotationDeg += p.rotSpeedDeg * safeDt
            }
        }
        frameVersion += 1L
    }

    private fun emitRing(
        cx: Float,
        cy: Float,
        color: Color,
        maxRadiusRatio: Float,
        maxLifeSec: Float
    ) {
        particles += LudoParticleSpec(
            xNorm = cx,
            yNorm = cy,
            vxNorm = 0f,
            vyNorm = 0f,
            sizeRatio = 0.02f,
            color = color,
            maxLifeSec = maxLifeSec,
            shape = LudoParticleShape.RING,
            ringMaxRadiusRatio = maxRadiusRatio
        )
    }

    private fun emitSwirl(
        cx: Float,
        cy: Float,
        count: Int,
        primary: Color,
        secondary: Color,
        maxSpeed: Float
    ) {
        repeat(count) { idx ->
            val angle = (idx.toFloat() / count) * (2f * PI.toFloat()) + random.nextFloat() * 0.25f
            val speed = maxSpeed * (0.45f + random.nextFloat() * 0.55f)
            particles += LudoParticleSpec(
                xNorm = cx + cos(angle) * 0.02f,
                yNorm = cy + sin(angle) * 0.02f,
                vxNorm = cos(angle + 0.55f) * speed,
                vyNorm = sin(angle + 0.55f) * speed,
                sizeRatio = 0.008f + random.nextFloat() * 0.008f,
                color = if (idx % 2 == 0) primary else secondary,
                maxLifeSec = 0.35f + random.nextFloat() * 0.25f,
                rotationDeg = random.nextFloat() * 360f,
                rotSpeedDeg = 220f,
                drag = 2.0f,
                shape = LudoParticleShape.SPARK
            )
        }
    }

    private fun emitBurst(
        cx: Float,
        cy: Float,
        count: Int,
        colors: List<Color>,
        maxSpeed: Float,
        lifeRange: ClosedFloatingPointRange<Float>,
        allowStars: Boolean,
        gravity: Float = 0.08f
    ) {
        val minLife = lifeRange.start
        val spanLife = (lifeRange.endInclusive - minLife).coerceAtLeast(0.05f)
        repeat(count) {
            val angle = random.nextFloat() * (2f * PI.toFloat())
            val speed = maxSpeed * (0.28f + random.nextFloat() * 0.72f)
            val isStar = allowStars && random.nextFloat() < 0.34f
            particles += LudoParticleSpec(
                xNorm = cx,
                yNorm = cy,
                vxNorm = cos(angle) * speed,
                vyNorm = sin(angle) * speed,
                sizeRatio = if (isStar) {
                    0.012f + random.nextFloat() * 0.011f
                } else {
                    0.007f + random.nextFloat() * 0.009f
                },
                color = colors[random.nextInt(colors.size)],
                maxLifeSec = minLife + random.nextFloat() * spanLife,
                rotationDeg = random.nextFloat() * 360f,
                rotSpeedDeg = (random.nextFloat() - 0.5f) * 320f,
                gravityNorm = gravity,
                drag = 1.85f,
                shape = if (isStar) LudoParticleShape.STAR else LudoParticleShape.SPARK
            )
        }
    }

    private fun trimCap() {
        if (particles.size > MAX_ACTIVE_PARTICLES) {
            val overflow = particles.size - MAX_ACTIVE_PARTICLES
            repeat(overflow) {
                if (particles.isNotEmpty()) particles.removeAt(0)
            }
        }
    }

    companion object {
        const val MAX_ACTIVE_PARTICLES = 180
    }
}

@Composable
fun LudoParticleOverlay(
    engine: LudoParticleEngine,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(engine.triggerTick) {
        if (!engine.hasActiveParticles()) return@LaunchedEffect
        var lastNanos = 0L
        while (engine.hasActiveParticles()) {
            withFrameNanos { frameNanos ->
                val dt = if (lastNanos == 0L) {
                    1f / 60f
                } else {
                    ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                }
                lastNanos = frameNanos
                engine.step(dt)
            }
        }
    }

    Canvas(modifier = modifier) {
        val active = engine.snapshotParticles()
        if (active.isEmpty()) return@Canvas
        val minDim = size.minDimension
        if (minDim <= 0f) return@Canvas

        active.forEach { p ->
            val a = p.alpha
            if (a <= 0.01f) return@forEach
            val center = Offset(p.xNorm * size.width, p.yNorm * size.height)
            when (p.shape) {
                LudoParticleShape.RING -> {
                    val radius = minDim * (0.018f + p.progress * p.ringMaxRadiusRatio)
                    drawCircle(
                        color = p.color.copy(alpha = a),
                        radius = radius,
                        center = center,
                        style = Stroke(width = (minDim * 0.011f) * (1f - p.progress * 0.6f))
                    )
                }
                LudoParticleShape.SPARK -> {
                    val r = (p.sizeRatio * minDim) * (1f - p.progress * 0.35f)
                    drawCircle(
                        color = p.color.copy(alpha = a * 0.30f),
                        radius = r * 2.1f,
                        center = center
                    )
                    drawCircle(
                        color = p.color.copy(alpha = a),
                        radius = r,
                        center = center
                    )
                }
                LudoParticleShape.STAR -> {
                    val r = (p.sizeRatio * minDim) * (1f - p.progress * 0.25f)
                    drawFourPointStar(
                        center = center,
                        radius = r * 1.45f,
                        rotationDeg = p.rotationDeg,
                        color = p.color.copy(alpha = a)
                    )
                }
                LudoParticleShape.CONFETTI -> {
                    val w = p.sizeRatio * minDim * 1.55f
                    val h = w * 0.52f
                    rotate(degrees = p.rotationDeg, pivot = center) {
                        drawRoundRect(
                            color = p.color.copy(alpha = a),
                            topLeft = Offset(center.x - w / 2f, center.y - h / 2f),
                            size = Size(w, h),
                            cornerRadius = CornerRadius(h * 0.3f, h * 0.3f)
                        )
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawFourPointStar(
    center: Offset,
    radius: Float,
    rotationDeg: Float,
    color: Color
) {
    val inner = radius * 0.36f
    val path = Path()
    for (i in 0 until 8) {
        val rad = ((i * 45.0) * PI / 180.0)
        val r = if (i % 2 == 0) radius else inner
        val px = center.x + (cos(rad) * r).toFloat()
        val py = center.y + (sin(rad) * r).toFloat()
        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    path.close()
    rotate(degrees = rotationDeg, pivot = center) {
        drawPath(path = path, color = color)
    }
}
