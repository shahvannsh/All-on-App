package com.allonapp.planner

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.random.Random

/** Fire from anywhere: Confetti.fire(). The overlay in MainActivity plays a short burst. */
object Confetti {
    val trigger = MutableStateFlow(0)
    fun fire() { trigger.value = trigger.value + 1 }
}

@Composable
fun ConfettiOverlay() {
    val n by Confetti.trigger.collectAsState()
    val progress = remember { Animatable(1f) }
    var seed by remember { mutableIntStateOf(0) }
    val scheme = MaterialTheme.colorScheme
    val colors = listOf(scheme.primary, scheme.secondary, scheme.tertiary, Color(0xFFFFB300), Color(0xFF00E5FF), Color(0xFFFF4081))

    LaunchedEffect(n) {
        if (n > 0) {
            seed = n
            progress.snapTo(0f)
            progress.animateTo(1f, tween(1900, easing = LinearEasing))
        }
    }
    if (progress.value < 1f) {
        Canvas(Modifier.fillMaxSize()) {
            val rnd = Random(seed)
            val t = progress.value
            repeat(80) { i ->
                val angle = rnd.nextFloat() * 6.2831f
                val speed = (0.25f + rnd.nextFloat() * 0.75f) * size.width * 0.9f
                val cx = size.width * (0.2f + rnd.nextFloat() * 0.6f)
                val cy = size.height * 0.3f
                val x = cx + kotlin.math.cos(angle) * speed * t
                val y = cy + kotlin.math.sin(angle) * speed * t * 0.6f + size.height * 0.9f * t * t
                val spin = (rnd.nextFloat() * 720f) * t
                val c = colors[i % colors.size].copy(alpha = (1f - t).coerceIn(0f, 1f))
                rotate(spin, Offset(x, y)) {
                    drawRect(c, Offset(x - 7f, y - 4f), Size(14f, 8f))
                }
            }
        }
    }
}
