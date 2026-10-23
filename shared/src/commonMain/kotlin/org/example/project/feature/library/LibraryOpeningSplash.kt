package org.example.project.feature.library

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.example.project.resources.Res
import org.example.project.resources.biblioteka_icon
import org.jetbrains.compose.resources.painterResource
import kotlin.math.abs
import kotlin.math.sin

/**
 * Pure Compose artwork; no bundled video or network downloads.
 * Drawn on both Android and Windows, only once when App() is first mounted.
 * A blank library name intentionally produces no title at all.
 */
@Composable
internal fun LibraryOpeningSplash(
    libraryName: String,
    onFinished: () -> Unit,
) {
    val open = remember { Animatable(0f) }
    val flight = remember { Animatable(0f) }
    val titleOpacity = remember { Animatable(0f) }
    val latestFinished by rememberUpdatedState(onFinished)

    LaunchedEffect(Unit) {
        delay(180)
        open.animateTo(1f, animationSpec = tween(1120, easing = FastOutSlowInEasing))
        flight.animateTo(1f, animationSpec = tween(1350, easing = LinearOutSlowInEasing))
        if (libraryName.isNotBlank()) {
            titleOpacity.animateTo(1f, animationSpec = tween(430))
            delay(500)
        } else {
            delay(250)
        }
        latestFinished()
    }

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize().background(
            Brush.verticalGradient(
                listOf(Color(0xFF100B1A), Color(0xFF241331), Color(0xFF130E24))
            )
        ),
        contentAlignment = Alignment.Center,
    ) {
        val artSize = minOf(maxWidth * 0.90f, maxHeight * 0.67f, 410.dp)
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(artSize), contentAlignment = Alignment.Center) {
                // The chosen #3 butterfly/book illustration provides the detailed painted finish.
                // Reveal it as the simplified folded-page silhouette opens.
                Image(
                    painter = painterResource(Res.drawable.biblioteka_icon),
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize(0.92f)
                        .clip(RoundedCornerShape(46.dp))
                        .graphicsLayer {
                            scaleX = 0.46f + 0.54f * open.value
                            scaleY = 0.88f + 0.12f * open.value
                            rotationX = 8f * (1f - open.value)
                            alpha = ((open.value - 0.18f) / 0.72f).coerceIn(0f, 1f)
                        },
                )
                Canvas(Modifier.fillMaxSize()) {
                val unit = size.minDimension / 390f
                withTransform({
                    translate(left = size.width / 2f, top = size.height * 0.68f)
                    scale(scaleX = unit, scaleY = unit, pivot = Offset.Zero)
                }) {
                    val progress = open.value
                    val spread = 12f + 132f * progress
                    val closedAlpha = (1f - progress * 2.0f).coerceIn(0f, 1f)
                    val pageAlpha = (progress * 1.9f).coerceIn(0f, 1f) *
                        (1f - progress * 1.65f).coerceIn(0f, 1f)
                    val violet = Color(0xFFBA85E8)
                    val gold = Color(0xFFF2CFA8)

                    // Diffused lavender light emerging from the spine.
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFA86AF0).copy(alpha = 0.30f * progress),
                                Color(0xFF7E44BF).copy(alpha = 0.12f * progress),
                                Color.Transparent,
                            ),
                            center = Offset(0f, 7f),
                            radius = 146f,
                        ),
                        radius = 146f,
                        center = Offset(0f, 7f),
                    )

                    // The closed book dissolves into the unfolded pages.
                    if (closedAlpha > 0f) {
                        drawRoundRect(
                            color = Color(0xFF694487).copy(alpha = closedAlpha),
                            topLeft = Offset(-53f, -67f),
                            size = Size(106f, 145f),
                            cornerRadius = CornerRadius(9f),
                        )
                        drawRoundRect(
                            color = gold.copy(alpha = closedAlpha * 0.85f),
                            topLeft = Offset(-51f, -63f),
                            size = Size(5f, 137f),
                            cornerRadius = CornerRadius(2f),
                        )
                        drawCircle(gold.copy(alpha = closedAlpha), radius = 8f, center = Offset(4f, 1f))
                        drawCircle(violet.copy(alpha = closedAlpha), radius = 4f, center = Offset(4f, 1f))
                    }

                    if (pageAlpha > 0f) {
                        drawRoundRect(
                            color = Color(0xFF53346B).copy(alpha = pageAlpha),
                            topLeft = Offset(-spread - 9f, -48f),
                            size = Size(2f * spread + 18f, 138f),
                            cornerRadius = CornerRadius(10f),
                        )
                        drawPath(leftPage(spread), Color(0xFFEAD8F5).copy(alpha = pageAlpha))
                        drawPath(rightPage(spread), Color(0xFFFFF0FB).copy(alpha = pageAlpha))
                        drawPath(leftPage(spread), gold.copy(alpha = pageAlpha * 0.82f),
                            style = Stroke(width = 2.2f))
                        drawPath(rightPage(spread), gold.copy(alpha = pageAlpha * 0.82f),
                            style = Stroke(width = 2.2f))
                        drawLine(gold.copy(alpha = pageAlpha), Offset(0f, -22f),
                            Offset(0f, 78f), strokeWidth = 2.8f)
                        for (i in 1..3) {
                            val fraction = i / 4f
                            drawLine(violet.copy(alpha = pageAlpha * 0.38f),
                                Offset(-spread * fraction, -24f - 13f * fraction),
                                Offset(-spread * fraction, 57f + 9f * fraction),
                                strokeWidth = 1.1f)
                            drawLine(violet.copy(alpha = pageAlpha * 0.38f),
                                Offset(spread * fraction, -24f - 13f * fraction),
                                Offset(spread * fraction, 57f + 9f * fraction),
                                strokeWidth = 1.1f)
                        }
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(Color(0xFFE8B7FF).copy(alpha = 0.52f * pageAlpha),
                                    Color.Transparent), radius = 55f,
                            ),
                            center = Offset(0f, 10f),
                            radius = 55f,
                        )
                    }

                    // Small, staggered butterflies take slightly different flight paths.
                    val colors = listOf(
                        Color(0xFFEED4FF), Color(0xFFCDA4FF),
                        Color(0xFFFFDCFA), Color(0xFFAD8CF1),
                        Color(0xFFDFC4FF),
                    )
                    for (index in 0 until 5) {
                        val t = ((flight.value - index * 0.105f) /
                            (1f - index * 0.105f)).coerceIn(0f, 1f)
                        if (t > 0f) {
                            val direction = if (index % 2 == 0) 1f else -1f
                            val x = direction * (20f + index * 15f) * t +
                                sin(t * 6.5f + index.toFloat()) * 13f * t
                            val y = -13f - (155f + index * 10f) * t
                            val fadeIn = (t * 7f).coerceIn(0f, 1f)
                            val fadeOut = ((1f - t) * 6f).coerceIn(0f, 1f)
                            butterfly(
                                x = x, y = y,
                                scale = 0.75f + index * 0.105f,
                                flutter = abs(sin(t * 28f + index * 1.6f)),
                                color = colors[index],
                                alpha = fadeIn * fadeOut,
                            )
                        }
                    }
                    for (i in 0 until 14) {
                        val progressDust = ((flight.value - i * 0.028f) /
                            (1f - i * 0.028f)).coerceIn(0f, 1f)
                        val x = sin(i * 2.34f) * (17f + progressDust * 100f)
                        val y = -6f - progressDust * (90f + (i % 5) * 19f)
                        drawCircle(
                            color = Color(0xFFFFDAFF).copy(
                                alpha = progressDust * (1f - progressDust) * 1.8f
                            ),
                            radius = if (i % 3 == 0) 2.1f else 1.2f,
                            center = Offset(x, y),
                        )
                    }
                }
            }
            }
            if (libraryName.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = libraryName,
                    modifier = Modifier.fillMaxWidth(0.86f).alpha(titleOpacity.value),
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = Color(0xFFF5E6FF),
                    fontSize = 25.sp,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 32.sp,
                )
            }
        }
    }
}

private fun leftPage(w: Float): Path = Path().apply {
    moveTo(0f, -22f)
    cubicTo(-w * 0.30f, -36f, -w * 0.77f, -56f, -w, -41f)
    lineTo(-w, 67f)
    cubicTo(-w * 0.68f, 51f, -w * 0.25f, 52f, 0f, 78f)
    close()
}

private fun rightPage(w: Float): Path = Path().apply {
    moveTo(0f, -22f)
    cubicTo(w * 0.30f, -36f, w * 0.77f, -56f, w, -41f)
    lineTo(w, 67f)
    cubicTo(w * 0.68f, 51f, w * 0.25f, 52f, 0f, 78f)
    close()
}

private fun DrawScope.butterfly(
    x: Float,
    y: Float,
    scale: Float,
    flutter: Float,
    color: Color,
    alpha: Float,
) {
    val wing = (10f + 9f * flutter) * scale
    val height = 19f * scale
    val left = Path().apply {
        moveTo(x, y)
        cubicTo(x - wing * 0.4f, y - height * 1.4f,
            x - wing * 1.7f, y - height * 1.1f, x - wing, y + height * 0.12f)
        cubicTo(x - wing * 0.95f, y + height * 0.85f,
            x - wing * 0.20f, y + height * 0.70f, x, y + 2f * scale)
        close()
    }
    val right = Path().apply {
        moveTo(x, y)
        cubicTo(x + wing * 0.4f, y - height * 1.4f,
            x + wing * 1.7f, y - height * 1.1f, x + wing, y + height * 0.12f)
        cubicTo(x + wing * 0.95f, y + height * 0.85f,
            x + wing * 0.20f, y + height * 0.70f, x, y + 2f * scale)
        close()
    }
    val glow = color.copy(alpha = 0.75f * alpha)
    val iridescent = Brush.linearGradient(
        colors = listOf(
            Color(0xFFFFFFFF).copy(alpha = 0.88f * alpha),
            glow,
            Color(0xFF8351C5).copy(alpha = 0.70f * alpha),
        ),
        start = Offset(x - wing, y - height),
        end = Offset(x + wing, y + height),
    )
    drawPath(left, iridescent)
    drawPath(right, iridescent)
    drawPath(left, Color.White.copy(alpha = 0.7f * alpha), style = Stroke(1.3f))
    drawPath(right, Color.White.copy(alpha = 0.7f * alpha), style = Stroke(1.3f))
    drawLine(Color(0xFFFAE4FF).copy(alpha = alpha),
        Offset(x, y - 4f * scale), Offset(x, y + 8f * scale), strokeWidth = 1.8f * scale)
}
