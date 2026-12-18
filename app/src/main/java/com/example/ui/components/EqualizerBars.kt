package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun EqualizerBars(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    barColor: Color = MaterialTheme.colorScheme.primary,
    height: Dp = 20.dp,
    barCount: Int = 4,
) {
    val transition = rememberInfiniteTransition(label = "eq")
    val factors = List(barCount) { idx ->
        val animated by transition.animateFloat(
            initialValue = 0.22f,
            targetValue = 0.96f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = 360 + idx * 110,
                    easing = LinearEasing,
                ),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "bar_$idx",
        )
        if (isPlaying) animated else 0.18f + (idx % 2) * 0.10f
    }

    Row(
        modifier = modifier.height(height),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        factors.forEach { factor ->
            Box(
                modifier = Modifier
                    .width(3.5.dp)
                    .height(height * factor)
                    .clip(RoundedCornerShape(2.dp))
                    .background(barColor),
            )
        }
    }
}
