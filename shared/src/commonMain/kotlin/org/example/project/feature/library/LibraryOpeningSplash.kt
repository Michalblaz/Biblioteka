package org.example.project.feature.library

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private val Midnight = Color(0xFF10091D)
private val Plum = Color(0xFF261134)
private val Violet = Color(0xFFAD65F3)
private val Lavender = Color(0xFFE6B8FF)
private val Gold = Color(0xFFF2C68D)
private val Cream = Color(0xFFFFEFD9)

/**
 * Original illustrated Compose animation rather than a launcher icon or a
 * slideshow. Both the leather-bound book and individual butterflies are
 * vector paths and actually move. Shared by Android and Windows.
 */
@Composable
internal fun LibraryOpeningSplash(
    libraryName: String,
    onFinished: () -> Unit,
) {
    val opened = remember { Animatable(0f) }
    val butterflies = remember { Animatable(0f) }
    val nameAlpha = remember { Animatable(0f) }
    val finish by rememberUpdatedState(onFinished)
    val hasTitle = remember(libraryName) { libraryName.isNotBlank() }

    // Timing multiplied by 1.30 compared with M15, preserving all relative phases.
    LaunchedEffect(Unit) {
        delay(156)
        coroutineScope {
            launch {
                opened.animateTo(
                    1f,
                    animationSpec = tween(2015, easing = FastOutSlowInEasing),
                )
            }
            launch {
                delay(1027)
                butterflies.animateTo(
                    1f,
                    animationSpec = tween(2210, easing = LinearOutSlowInEasing),
                )
            }
        }
        if (hasTitle) {
            nameAlpha.animateTo(1f, animationSpec = tween(494))
            delay(442)
        } else {
            delay(364)
        }
        finish()
    }

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize().background(
            Brush.verticalGradient(
                listOf(Midnight, Color(0xFF21112F), Midnight),
            )
        ),
        contentAlignment = Alignment.Center,
    ) {
        val illustrationSize = minOf(maxWidth * 0.94f, maxHeight * 0.78f, 540.dp)
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Canvas(Modifier.size(illustrationSize)) {
                // All parts share the same coordinate space so nothing pops in
                // as a separate square launcher icon.
                val u = size.minDimension / 520f
                withTransform({
                    translate(left = size.width / 2f, top = size.height * 0.77f)
                    scale(scaleX = u, scaleY = u, pivot = Offset.Zero)
                }) {
                    drawNightSky()
                    drawMagicAura(opened.value)
                    drawOrnateBook(opened.value)
                    drawButterflyFlight(butterflies.value)
                }
            }

            if (hasTitle) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = libraryName,
                    modifier = Modifier.fillMaxWidth(0.88f).alpha(nameAlpha.value),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    color = Cream,
                    fontSize = 24.sp,
                    lineHeight = 30.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

private fun DrawScope.drawNightSky() {
    // Deterministic decorative stars: no random jitter between frames.
    for (i in 0 until 72) {
        val x = sin(i * 12.989f) * 244f
        val y = -355f + ((i * 97) % 420).toFloat()
        val radius = if (i % 11 == 0) 2.1f else if (i % 3 == 0) 1.15f else 0.7f
        val brightness = if (i % 7 == 0) 0.78f else 0.34f
        drawCircle(
            color = if (i % 4 == 0) Gold.copy(alpha = brightness)
                else Lavender.copy(alpha = brightness),
            radius = radius,
            center = Offset(x, y),
        )
        if (i % 13 == 0) drawSpark(x, y, 5f, 0.60f)
    }
    drawOval(
        brush = Brush.radialGradient(
            listOf(Color(0xFF9B4FD8).copy(alpha = 0.23f), Color.Transparent),
            center = Offset(0f, 70f), radius = 215f,
        ),
        topLeft = Offset(-215f, -145f),
        size = androidx.compose.ui.geometry.Size(430f, 430f),
    )
}

private fun DrawScope.drawMagicAura(open: Float) {
    if (open <= 0.03f) return
    val power = ((open - 0.03f) / 0.97f).coerceIn(0f, 1f)
    val glow = Brush.radialGradient(
        listOf(
            Color(0xFFFFF7D7).copy(alpha = 0.42f * power),
            Color(0xFFBE73FF).copy(alpha = 0.40f * power),
            Color(0xFF71339C).copy(alpha = 0.15f * power),
            Color.Transparent,
        ),
        center = Offset(0f, -12f),
        radius = 230f,
    )
    drawCircle(brush = glow, radius = 230f, center = Offset(0f, -12f))
    // Curved ribbons flow upward from the book's spine.
    for (i in 0 until 5) {
        val side = if (i % 2 == 0) 1f else -1f
        val trail = Path().apply {
            moveTo(0f, 28f)
            cubicTo(
                side * (35f + i * 9f), -26f,
                -side * (45f + i * 7f), -135f,
                side * (65f + i * 21f), -260f,
            )
        }
        drawPath(
            path = trail,
            brush = Brush.verticalGradient(
                listOf(Cream.copy(alpha = 0.65f * power),
                    Violet.copy(alpha = 0.30f * power),
                    Color.Transparent),
                startY = -10f, endY = -260f,
            ),
            style = Stroke(width = if (i == 0) 2.5f else 1.3f),
        )
    }
}

private fun DrawScope.drawOrnateBook(progress: Float) {
    val p = progress.coerceIn(0f, 1f)
    val opening = ((p - 0.08f) / 0.72f).coerceIn(0f, 1f)
    val closedOpacity = ((0.52f - p) / 0.36f).coerceIn(0f, 1f)

    // Deep velvet-like shadow beneath the volume.
    drawOval(
        brush = Brush.radialGradient(
            listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent),
            center = Offset(0f, 94f), radius = 233f,
        ),
        topLeft = Offset(-233f, 53f),
        size = androidx.compose.ui.geometry.Size(466f, 82f),
    )

    // Closed book is a real separate drawn cover, not a pasted-in app icon.
    if (closedOpacity > 0f) {
        val cover = Path().apply {
            moveTo(-76f, -118f)
            lineTo(73f, -110f)
            quadraticTo(83f, -109f, 83f, -100f)
            lineTo(83f, 72f)
            quadraticTo(83f, 84f, 71f, 85f)
            lineTo(-78f, 80f)
            close()
        }
        val pages = Path().apply {
            moveTo(-76f, 76f)
            lineTo(80f, 78f)
            lineTo(77f, 97f)
            lineTo(-73f, 93f)
            close()
        }
        drawPath(pages, Cream.copy(alpha = closedOpacity))
        for (i in 0..4) {
            drawLine(Gold.copy(alpha = closedOpacity * 0.65f),
                Offset(-72f, 80f + i * 3f),
                Offset(76f, 82f + i * 3f), strokeWidth = 0.9f)
        }
        drawPath(
            cover,
            Brush.linearGradient(
                listOf(Color(0xFF3C2457), Color(0xFF150E2A), Color(0xFF563074)),
                start = Offset(-76f, -118f), end = Offset(83f, 85f),
            ),
        )
        drawPath(cover, Gold.copy(alpha = closedOpacity), style = Stroke(width = 2.8f))
        val inner = Path().apply {
            moveTo(-62f, -102f)
            lineTo(61f, -96f)
            lineTo(66f, 60f)
            lineTo(-63f, 57f)
            close()
        }
        drawPath(inner, Gold.copy(alpha = closedOpacity * 0.77f), style = Stroke(1.25f))
        for (corner in listOf(
            Offset(-55f, -94f), Offset(55f, -88f),
            Offset(-54f, 51f), Offset(54f, 53f),
        )) {
            drawSpark(corner.x, corner.y, 6f, closedOpacity * 0.85f)
        }
        // Jewel and delicate wing engravings in the cover.
        val jewel = Path().apply {
            moveTo(0f, -65f)
            cubicTo(25f, -24f, 19f, 8f, 0f, 23f)
            cubicTo(-19f, 8f, -25f, -24f, 0f, -65f)
        }
        drawPath(jewel, Violet.copy(alpha = closedOpacity * 0.8f))
        drawPath(jewel, Gold.copy(alpha = closedOpacity), style = Stroke(1.6f))
        drawCircle(Cream.copy(alpha = closedOpacity), 4f, Offset(0f, -19f))
        drawLine(Gold.copy(alpha = closedOpacity), Offset(-35f, -21f),
            Offset(-13f, -13f), 1.2f)
        drawLine(Gold.copy(alpha = closedOpacity), Offset(35f, -21f),
            Offset(13f, -13f), 1.2f)
    }

    if (opening < 0.005f) return
    // Two raised dark-purple leather covers below the stack of parchment.
    val width = 18f + 172f * opening
    for (side in listOf(-1f, 1f)) {
        val leather = Path().apply {
            moveTo(0f, -29f)
            cubicTo(side * 65f, -39f, side * (width * 0.74f), -70f,
                side * (width + 10f), -69f)
            lineTo(side * (width + 17f), 75f)
            quadraticTo(side * (width * 0.48f), 57f, 0f, 106f)
            close()
        }
        drawPath(
            leather,
            Brush.linearGradient(
                listOf(Color(0xFF1A0D2B), Color(0xFF51316C),
                    Color(0xFF160D27)),
                Offset(-width, -50f), Offset(width, 110f),
            ),
        )
        drawPath(leather, Gold.copy(alpha = 0.88f * opening),
            style = Stroke(3.1f))
        // Carved gilded border at the tips of the leather covers.
        val ornaments = Path().apply {
            moveTo(side * (width * 0.97f), -43f)
            cubicTo(side * (width * 0.78f), -14f,
                side * (width * 0.82f), 45f,
                side * (width * 0.94f), 59f)
            quadraticTo(side * (width * 0.59f), 43f,
                side * (width * 0.37f), 77f)
        }
        drawPath(ornaments, Gold.copy(alpha = 0.42f * opening),
            style = Stroke(1.25f))
        for (i in 0..2) {
            val x = side * (width * (0.67f + i * 0.09f))
            drawCircle(Gold.copy(alpha = 0.7f * opening), 1.5f,
                Offset(x, 59f - i * 2f))
        }
    }

    // Many offset page edges create a stacked, three-dimensional book block.
    for (layer in 8 downTo 0) {
        val layerWidth = width - layer * 0.9f
        val layerOffset = layer * 2.05f
        val shade = if (layer % 2 == 0) Color(0xFFE6C4A3)
            else Color(0xFFFFE4C0)
        for (side in listOf(-1f, 1f)) {
            val leaf = bookLeaf(side, layerWidth, layerOffset)
            drawPath(leaf, shade.copy(alpha = opening))
            if (layer % 2 == 0) {
                drawPath(leaf, Gold.copy(alpha = 0.22f * opening),
                    style = Stroke(0.9f))
            }
        }
    }

    // Warm paper surface with curved illuminated leading edges.
    for (side in listOf(-1f, 1f)) {
        val top = bookLeaf(side, width - 9f, 0f)
        drawPath(
            top,
            Brush.linearGradient(
                listOf(Color(0xFFF1D1F8), Cream, Color(0xFFF9E1C9)),
                start = Offset(0f, -42f), end = Offset(side * width, 64f),
            ),
        )
        drawPath(top, Gold.copy(alpha = opening * 0.65f),
            style = Stroke(1.9f))
        // Fine engraved lines suggest written spells without rendering fake words.
        for (i in 0..5) {
            val path = Path().apply {
                moveTo(side * (23f + i * 2f), -14f + i * 10f)
                quadraticTo(side * width * 0.54f, -36f + i * 11f,
                    side * (width * 0.80f), -37f + i * 11f)
            }
            drawPath(path, Color(0xFFBD8A9D).copy(alpha = opening * 0.22f),
                style = Stroke(0.9f))
        }
        // Gold corner florets and page ornaments.
        val outerX = side * (width * 0.86f)
        drawSpark(outerX, -43f, 5f, opening * 0.65f)
        drawSpark(side * (width * 0.72f), 38f, 3f, opening * 0.43f)
    }
    drawLine(
        Brush.verticalGradient(
            listOf(Cream.copy(alpha = opening), Gold.copy(alpha = opening)),
            startY = -30f, endY = 95f,
        ),
        Offset(0f, -33f), Offset(0f, 95f), strokeWidth = 3.4f,
    )
    if (opening > 0.35f) {
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Cream.copy(alpha = 0.80f * opening),
                    Lavender.copy(alpha = 0.28f * opening), Color.Transparent),
                center = Offset.Zero, radius = 95f,
            ),
            radius = 95f,
            center = Offset.Zero,
        )
    }
}

private fun bookLeaf(side: Float, width: Float, depth: Float): Path = Path().apply {
    val top = -41f + depth
    val bottom = 78f + depth
    moveTo(0f, top + 14f)
    cubicTo(side * width * 0.25f, top - 13f,
        side * width * 0.82f, top - 29f,
        side * width, top - 17f)
    lineTo(side * (width + 2f), bottom - 16f)
    cubicTo(side * width * 0.70f, bottom - 25f,
        side * width * 0.31f, bottom - 26f, 0f, bottom)
    close()
}

private fun DrawScope.drawButterflyFlight(progress: Float) {
    val positions = listOf(
        Offset(-78f, -211f), Offset(87f, -268f),
        Offset(154f, -151f), Offset(-163f, -150f),
        Offset(22f, -337f), Offset(-15f, -125f),
    )
    for (i in positions.indices) {
        val delayed = ((progress - i * 0.072f) / (1f - i * 0.072f))
            .coerceIn(0f, 1f)
        if (delayed <= 0f) continue
        val fadeIn = (delayed * 7f).coerceIn(0f, 1f)
        val fadeOut = ((1f - delayed) * 6f).coerceIn(0f, 1f)
        val alpha = fadeIn * fadeOut
        val goal = positions[i]
        val bend = if (i % 2 == 0) -1f else 1f
        val flightX = goal.x * delayed +
            bend * sin(delayed * PI.toFloat() * 2f) * 32f
        val flightY = -20f + (goal.y + 20f) * delayed
        val path = Path().apply {
            moveTo(0f, -10f)
            quadraticTo(bend * 47f, flightY * 0.7f, flightX, flightY)
        }
        drawPath(
            path,
            color = Violet.copy(alpha = 0.10f * alpha),
            style = Stroke(width = 1.1f),
        )
        val phase = abs(sin(delayed * 31f + i * 0.91f))
        drawGlowingButterfly(
            x = flightX, y = flightY,
            scale = (if (i == 0) 1.35f else 0.62f + i * 0.11f),
            wingBeat = phase, alpha = alpha,
        )
        for (j in 0..4) {
            val t = (delayed - j * 0.065f).coerceIn(0f, 1f)
            if (t > 0f && t < 1f) {
                val x = flightX - bend * j * 6f
                val y = flightY + j * 10f
                drawCircle(
                    if (j % 2 == 0) Gold.copy(alpha = alpha * 0.6f)
                        else Lavender.copy(alpha = alpha * 0.54f),
                    radius = 1.4f + j * 0.1f, center = Offset(x, y),
                )
            }
        }
    }
    for (i in 0 until 45) {
        val p = ((progress - i * 0.009f) / (1f - i * 0.009f))
            .coerceIn(0f, 1f)
        if (p <= 0f) continue
        val x = sin(i * 2.399f) * (19f + p * 155f)
        val y = 10f - p * (103f + i % 9 * 23f)
        val fade = p * (1f - p) * 2.9f
        drawCircle(
            if (i % 3 == 0) Gold.copy(alpha = fade * 0.8f)
                else Lavender.copy(alpha = fade * 0.74f),
            radius = if (i % 7 == 0) 2.5f else 1.15f,
            center = Offset(x, y),
        )
    }
}

private fun DrawScope.drawGlowingButterfly(
    x: Float,
    y: Float,
    scale: Float,
    wingBeat: Float,
    alpha: Float,
) {
    withTransform({
        translate(left = x, top = y)
    }) {
        val span = (12f + 13f * wingBeat) * scale
        val height = 25f * scale
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Violet.copy(alpha = alpha * 0.30f), Color.Transparent),
                center = Offset.Zero, radius = 34f * scale,
            ),
            radius = 34f * scale, center = Offset.Zero,
        )
        for (side in listOf(-1f, 1f)) {
            val upper = Path().apply {
                moveTo(0f, 0f)
                cubicTo(side * span * 0.20f, -height * 1.26f,
                    side * span * 1.25f, -height * 1.23f,
                    side * span, -height * 0.35f)
                cubicTo(side * span * 1.64f, -height * 0.05f,
                    side * span * 1.05f, height * 0.28f, 0f, 2f * scale)
                close()
            }
            val lower = Path().apply {
                moveTo(0f, 0f)
                cubicTo(side * span * 1.41f, height * 0.08f,
                    side * span * 1.11f, height * 1.10f,
                    side * span * 0.40f, height * 0.91f)
                quadraticTo(side * span * 0.08f, height * 0.77f, 0f, 1f * scale)
                close()
            }
            val shading = Brush.linearGradient(
                listOf(
                    Cream.copy(alpha = alpha * 0.91f),
                    Color(0xFFD3A0FF).copy(alpha = alpha * 0.91f),
                    Color(0xFF7C3CD3).copy(alpha = alpha * 0.70f),
                ),
                start = Offset(0f, 0f),
                end = Offset(side * span * 1.3f, -height),
            )
            drawPath(upper, shading)
            drawPath(lower, shading)
            drawPath(upper, Gold.copy(alpha = alpha * 0.95f), style = Stroke(1.2f * scale))
            drawPath(lower, Lavender.copy(alpha = alpha * 0.85f), style = Stroke(0.95f * scale))
            for (j in 1..3) {
                val vein = Path().apply {
                    moveTo(side * 1.5f * scale, 0f)
                    quadraticTo(side * span * 0.56f, -height * 0.53f,
                        side * span * (0.46f + j * 0.17f),
                        -height * (0.92f - j * 0.17f))
                }
                drawPath(vein, Cream.copy(alpha = alpha * 0.57f),
                    style = Stroke(0.72f * scale))
            }
            drawCircle(Cream.copy(alpha = alpha * 0.82f),
                radius = 1.7f * scale,
                center = Offset(side * span * 0.77f, -height * 0.58f))
        }
        drawLine(Cream.copy(alpha = alpha), Offset(0f, -height * 0.25f),
            Offset(0f, height * 0.47f), strokeWidth = 1.75f * scale)
        for (side in listOf(-1f, 1f)) {
            val antenna = Path().apply {
                moveTo(0f, -height * 0.24f)
                quadraticTo(side * 3.5f * scale, -height * 0.71f,
                    side * 7f * scale, -height * 0.79f)
            }
            drawPath(antenna, Gold.copy(alpha = alpha * 0.77f),
                style = Stroke(0.8f * scale))
        }
    }
}

private fun DrawScope.drawSpark(x: Float, y: Float, radius: Float, opacity: Float) {
    drawLine(Cream.copy(alpha = opacity),
        Offset(x - radius, y), Offset(x + radius, y), strokeWidth = 0.8f)
    drawLine(Gold.copy(alpha = opacity),
        Offset(x, y - radius * 1.5f),
        Offset(x, y + radius * 1.5f), strokeWidth = 0.8f)
    drawCircle(Cream.copy(alpha = opacity), 1.1f, Offset(x, y))
}
