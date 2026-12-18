package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * Interactive-style frequency response visualizer rendering the combined
 * 10-band EQ + AutoEQ + Bass Boost curve on a smooth cubic Bezier path.
 */
@Composable
fun EqFrequencyCurve(
    gains10: List<Float>,
    bassBoostPercent: Int,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val primaryColor = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    val secondaryColor = if (enabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val bgColor = MaterialTheme.colorScheme.surfaceContainerLowest

    // Fold subtle visual representation of Bass Boost into lowest two bands for feedback
    val visualGains = List(10) { idx ->
        val base = gains10.getOrElse(idx) { 0f }
        val bassLift = when (idx) {
            0 -> bassBoostPercent * 0.045f
            1 -> bassBoostPercent * 0.025f
            2 -> bassBoostPercent * 0.01f
            else -> 0f
        }
        if (enabled) (base + bassLift).coerceIn(-12f, 12f) else 0f
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bgColor,
        modifier = modifier
            .fillMaxWidth()
            .height(128.dp),
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(128.dp)) {
            val w = size.width
            val h = size.height
            val padX = 16.dp.toPx()
            val padY = 16.dp.toPx()
            val usableW = (w - padX * 2).coerceAtLeast(1f)
            val usableH = (h - padY * 2).coerceAtLeast(1f)
            val midY = padY + usableH / 2f

            val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            // +12 / +6 / 0 / -6 / -12 dB reference lines
            listOf(0f, 0.25f, 0.5f, 0.75f, 1f).forEach { ratio ->
                val y = padY + ratio * usableH
                drawLine(
                    color = if (ratio == 0.5f) gridColor.copy(alpha = 0.9f) else gridColor.copy(alpha = 0.45f),
                    start = Offset(padX, y),
                    end = Offset(w - padX, y),
                    strokeWidth = if (ratio == 0.5f) 1.5.dp.toPx() else 1.dp.toPx(),
                    pathEffect = if (ratio == 0.5f) null else dash,
                )
            }

            val points = visualGains.mapIndexed { idx, db ->
                val x = padX + (idx.toFloat() / (visualGains.lastIndex.coerceAtLeast(1))) * usableW
                val norm = ((12f - db) / 24f).coerceIn(0f, 1f)
                val y = padY + norm * usableH
                Offset(x, y)
            }

            if (points.size >= 2) {
                val strokePath = Path().apply {
                    moveTo(points.first().x, points.first().y)
                    for (i in 0 until points.lastIndex) {
                        val p0 = points[i]
                        val p1 = points[i + 1]
                        val ctrlX = (p0.x + p1.x) / 2f
                        cubicTo(ctrlX, p0.y, ctrlX, p1.y, p1.x, p1.y)
                    }
                }

                val fillPath = Path().apply {
                    addPath(strokePath)
                    lineTo(points.last().x, midY)
                    lineTo(points.first().x, midY)
                    close()
                }

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = if (enabled) 0.34f else 0.1f),
                            secondaryColor.copy(alpha = if (enabled) 0.10f else 0.03f),
                            Color.Transparent,
                        ),
                    ),
                )

                drawPath(
                    path = strokePath,
                    brush = Brush.horizontalGradient(listOf(primaryColor, secondaryColor)),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                )

                points.forEach { pt ->
                    drawCircle(
                        color = primaryColor,
                        radius = 3.5.dp.toPx(),
                        center = pt,
                    )
                    drawCircle(
                        color = bgColor,
                        radius = 1.6.dp.toPx(),
                        center = pt,
                    )
                }
            }
        }
    }
}
