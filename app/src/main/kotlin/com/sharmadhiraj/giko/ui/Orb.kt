package com.sharmadhiraj.giko.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp

/** The face of the app: calm while it waits, lively while it listens or works. */
@Composable
fun Orb(size: Dp, @DrawableRes icon: Int?, modifier: Modifier = Modifier, colors: List<Color> = GLOW, isLively: Boolean = false) {
    val motion = rememberInfiniteTransition(label = "orb")
    val turn by motion.animateFloat(0f, 360f, infiniteRepeatable(tween(if (isLively) 2_400 else 14_000, easing = LinearEasing)), label = "turn")
    val breath by motion.animateFloat(0.94f, 1f, infiniteRepeatable(tween(if (isLively) 700 else 2_600), RepeatMode.Reverse), label = "breath")
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val radius = this.size.minDimension / 2 * breath
            drawCircle(Brush.radialGradient(listOf(colors[1].copy(alpha = 0.35f), Color.Transparent), center, radius), radius)
            rotate(turn) { drawCircle(Brush.sweepGradient(colors, center), radius * BODY) }
            drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.45f), Color.Transparent), center.copy(y = center.y - radius * 0.3f), radius * 0.6f), radius * BODY)
        }
        icon?.let { Icon(painterResource(it), contentDescription = null, Modifier.size(size * 0.26f), tint = Color.White) }
    }
}

private const val BODY = 0.72f
