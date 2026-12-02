package app.vercel.newwaycommunity.ui.screen

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

private data class SpaceStar(
    var x: Float,
    var y: Float,
    val radius: Float,
    val baseOpacity: Float,
    val twinkleSpeed: Float,
    var phase: Float,
    val driftX: Float,
    val driftY: Float
)

private data class SpacePlanet(
    var x: Float,
    var y: Float,
    val radius: Float,
    val paletteIndex: Int,
    val hasRing: Boolean,
    val ringTiltDegrees: Float,
    val driftX: Float,
    val driftY: Float,
    val opacity: Float
)

private val DefaultStarColor = Color(0xFFEAE3F7)
private val DefaultPlanetShadowColor = Color(0xCC080412)
private val DefaultPlanetPalette = listOf(
    Color(0xFFB69CFF),
    Color(0xFF7C5CFF),
    Color(0xFFFF8FD1)
)

/**
 * Matches the New Way Community website spaceCanvas animation:
 * gently drifting & twinkling stars + floating shaded planets with tilted rings.
 * Adapts star & planet colors to Material You dynamic colors when enabled.
 */
@Composable
fun StarsEffectComponent(useDynamicColors: Boolean = false) {
    val colorScheme = MaterialTheme.colorScheme
    val starColor = if (useDynamicColors) colorScheme.onSurfaceVariant else DefaultStarColor
    val planetShadowColor = if (useDynamicColors) {
        colorScheme.surfaceContainerLowest.copy(alpha = 0.85f)
    } else {
        DefaultPlanetShadowColor
    }
    val planetPalette = if (useDynamicColors) {
        listOf(
            colorScheme.primary,
            colorScheme.tertiary,
            colorScheme.secondary
        )
    } else {
        DefaultPlanetPalette
    }

    val stars = remember { mutableListOf<SpaceStar>() }
    val planets = remember { mutableListOf<SpacePlanet>() }
    var frameTick by remember { mutableLongStateOf(0L) }

    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                val dtScale = if (lastNanos == 0L) {
                    1f
                } else {
                    ((now - lastNanos) / 16_666_666f).coerceIn(0.2f, 3f)
                }
                lastNanos = now

                stars.forEach { s ->
                    s.phase += s.twinkleSpeed * dtScale
                    s.x += s.driftX * dtScale
                    s.y += s.driftY * dtScale
                }
                planets.forEach { p ->
                    p.x += p.driftX * dtScale
                    p.y += p.driftY * dtScale
                }
                frameTick = now
            }
        }
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val unusedTick = frameTick
        if (size.width <= 0f || size.height <= 0f || unusedTick < 0L) return@Canvas

        val density = this.density
        val widthDp = size.width / density
        val heightDp = size.height / density

        if (stars.isEmpty()) {
            val count = ((widthDp * heightDp) / 2600f).toInt().coerceIn(80, 220)
            repeat(count) {
                stars.add(
                    SpaceStar(
                        x = Random.nextFloat() * size.width,
                        y = Random.nextFloat() * size.height,
                        radius = (Random.nextFloat() * 1.4f + 0.4f) * density,
                        baseOpacity = Random.nextFloat() * 0.5f + 0.35f,
                        twinkleSpeed = Random.nextFloat() * 0.015f + 0.004f,
                        phase = Random.nextFloat() * (PI.toFloat() * 2f),
                        driftX = (Random.nextFloat() - 0.5f) * 0.05f * density,
                        driftY = (Random.nextFloat() - 0.5f) * 0.05f * density
                    )
                )
            }
        }

        if (planets.isEmpty()) {
            val planetCount = if (widthDp < 700f) 2 else 3
            repeat(planetCount) { index ->
                val r = (Random.nextFloat() * 16f + 16f) * density
                val tiltRad = Random.nextFloat() * 0.5f - 0.55f
                planets.add(
                    SpacePlanet(
                        x = Random.nextFloat() * size.width,
                        y = Random.nextFloat() * size.height,
                        radius = r,
                        paletteIndex = index,
                        hasRing = Random.nextFloat() > 0.4f,
                        ringTiltDegrees = Math.toDegrees(tiltRad.toDouble()).toFloat(),
                        driftX = (Random.nextFloat() - 0.5f) * 0.06f * density,
                        driftY = (Random.nextFloat() - 0.5f) * 0.03f * density,
                        opacity = Random.nextFloat() * 0.25f + 0.55f
                    )
                )
            }
        }

        // Draw & wrap stars
        val starMargin = 5f * density
        for (s in stars) {
            if (s.x < -starMargin) s.x = size.width + starMargin
            if (s.x > size.width + starMargin) s.x = -starMargin
            if (s.y < -starMargin) s.y = size.height + starMargin
            if (s.y > size.height + starMargin) s.y = -starMargin

            val opacity = (s.baseOpacity * (0.5f + 0.5f * sin(s.phase))).coerceIn(0f, 1f)
            drawCircle(
                color = starColor.copy(alpha = opacity),
                radius = s.radius,
                center = Offset(s.x, s.y)
            )
        }

        // Draw & wrap planets
        for (p in planets) {
            val margin = p.radius * 3f
            if (p.x < -margin) p.x = size.width + margin
            if (p.x > size.width + margin) p.x = -margin
            if (p.y < -margin) p.y = size.height + margin
            if (p.y > size.height + margin) p.y = -margin

            val planetColor = planetPalette[p.paletteIndex % planetPalette.size]
            val center = Offset(p.x, p.y)
            val rx = p.radius * 1.9f
            val ry = p.radius * 0.55f
            val ringStroke = max(1.3f * density, p.radius * 0.08f)
            val ringTopLeft = Offset(p.x - rx, p.y - ry)
            val ringSize = Size(rx * 2f, ry * 2f)

            // Back half of ring
            if (p.hasRing) {
                rotate(degrees = p.ringTiltDegrees, pivot = center) {
                    drawArc(
                        color = planetColor.copy(alpha = (p.opacity * 0.5f).coerceIn(0f, 1f)),
                        startAngle = 189f,
                        sweepAngle = 162f,
                        useCenter = false,
                        topLeft = ringTopLeft,
                        size = ringSize,
                        style = Stroke(width = ringStroke, cap = StrokeCap.Round)
                    )
                }
            }

            // Planet body
            drawCircle(
                color = planetColor.copy(alpha = p.opacity.coerceIn(0f, 1f)),
                radius = p.radius,
                center = center
            )

            // Crescent shadow clipped inside planet
            val clipCircle = Path().apply {
                addOval(Rect(center = center, radius = p.radius))
            }
            clipPath(clipCircle) {
                drawCircle(
                    color = planetShadowColor.copy(alpha = (p.opacity * 0.4f).coerceIn(0f, 1f)),
                    radius = p.radius * 1.05f,
                    center = Offset(p.x + p.radius * 0.4f, p.y + p.radius * 0.35f)
                )
            }

            // Front half of ring
            if (p.hasRing) {
                rotate(degrees = p.ringTiltDegrees, pivot = center) {
                    drawArc(
                        color = planetColor.copy(alpha = (p.opacity * 0.9f).coerceIn(0f, 1f)),
                        startAngle = 9f,
                        sweepAngle = 162f,
                        useCenter = false,
                        topLeft = ringTopLeft,
                        size = ringSize,
                        style = Stroke(width = ringStroke, cap = StrokeCap.Round)
                    )
                }
            }
        }
    }
}
