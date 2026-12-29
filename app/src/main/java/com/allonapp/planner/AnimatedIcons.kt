package com.allonapp.planner

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.layout.padding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * Animated checkmark toggle (replaces a plain Checkbox). Tapping draws the
 * check stroke in and bounces the circle, mirroring the "CheckedIcon" web
 * component's path-draw effect, done with Compose's native Canvas instead
 * of an SVG pathLength animation (which doesn't exist on this platform).
 */
@Composable
fun AnimatedCheck(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    size: androidx.compose.ui.unit.Dp = 28.dp
) {
    val scale = remember { Animatable(1f) }
    val progress = remember { Animatable(if (checked) 1f else 0f) }
    val scope = rememberCoroutineScopeCompat()

    LaunchedEffect(checked) {
        progress.animateTo(if (checked) 1f else 0f, tween(250))
    }

    val color = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline

    Canvas(
        modifier = Modifier
            .semantics { role = Role.Checkbox; stateDescription = if (checked) "Done" else "Not done" }
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                scope.launch {
                    scale.animateTo(1.2f, tween(80))
                    scale.animateTo(1f, tween(120))
                }
                onCheckedChange(!checked)
            }
            .padding(10.dp)
            .size(size)
    ) {
        val s = scale.value
        withTransformScaled(s) {
            val strokeWidth = 2.5.dp.toPx()
            drawCircle(color = color, style = Stroke(width = strokeWidth))
            if (progress.value > 0f) {
                val w = this.size.width
                val h = this.size.height
                val p1 = Offset(w * 0.28f, h * 0.52f)
                val p2 = Offset(w * 0.45f, h * 0.68f)
                val p3 = Offset(w * 0.74f, h * 0.34f)
                val t = progress.value
                if (t <= 0.5f) {
                    val segT = t / 0.5f
                    drawLine(color, p1, lerp(p1, p2, segT), strokeWidth, cap = StrokeCap.Round)
                } else {
                    drawLine(color, p1, p2, strokeWidth, cap = StrokeCap.Round)
                    val segT = (t - 0.5f) / 0.5f
                    drawLine(color, p2, lerp(p2, p3, segT), strokeWidth, cap = StrokeCap.Round)
                }
            }
        }
    }
}

private fun lerp(a: Offset, b: Offset, t: Float) = Offset(
    a.x + (b.x - a.x) * t,
    a.y + (b.y - a.y) * t
)

private fun androidx.compose.ui.graphics.drawscope.DrawScope.withTransformScaled(
    scale: Float,
    block: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit
) {
    scale(scale, pivot = Offset(size.width / 2f, size.height / 2f)) { block() }
}

/**
 * Settings gear that spins once when tapped - mirrors the "GearIcon" web
 * component's hover-rotate, triggered by tap/press instead since mobile
 * has no hover state.
 */
@Composable
fun AnimatedGearIcon(
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.TextUnit = 22.sp,
    playWhen: Boolean = false
) {
    val rotation = remember { Animatable(0f) }

    // No clickable here on purpose - this icon lives inside an already-
    // clickable row (a drawer item). An inner clickable would intercept the
    // tap before the row's own onClick fires. Instead it animates reactively
    // when playWhen flips to true (e.g. this item becoming selected).
    LaunchedEffect(playWhen) {
        if (!playWhen) return@LaunchedEffect
        rotation.snapTo(0f)
        rotation.animateTo(360f, tween(500))
    }

    Text(
        "\u2699",
        fontSize = size,
        fontWeight = FontWeight.Bold,
        modifier = modifier.rotate(rotation.value)
    )
}

@Composable
private fun rememberCoroutineScopeCompat() = androidx.compose.runtime.rememberCoroutineScope()

/**
 * Bell that wiggles when tapped - same idea as the web "FilledBellIcon"
 * (rotate back and forth), rebuilt natively and tap-triggered.
 */
@Composable
fun AnimatedBellIcon(
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.TextUnit = 18.sp,
    playWhen: Boolean = false
) {
    val rotation = remember { Animatable(0f) }

    // Same reasoning as AnimatedGearIcon - no internal clickable, since
    // every place this is used already sits inside another clickable
    // element (a drawer item, a toggle button). Animates when playWhen
    // flips to true instead of listening for its own tap.
    LaunchedEffect(playWhen) {
        if (!playWhen) return@LaunchedEffect
        val steps = listOf(0f, -18f, 14f, -10f, 6f, 0f)
        for (angle in steps) {
            rotation.animateTo(angle, tween(70))
        }
    }

    Text("\uD83D\uDD14", fontSize = size, modifier = modifier.rotate(rotation.value))
}

/**
 * Trophy that pops with a bounce - same bounce-then-settle feel as the web
 * "CheckedIcon"/"FilledCheckedIcon" scale animation, shown for a new PR.
 */
@Composable
fun AnimatedTrophyBadge(
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.TextUnit = 20.sp,
    autoPlay: Boolean = true
) {
    val scale = remember { Animatable(if (autoPlay) 0f else 1f) }

    LaunchedEffect(Unit) {
        if (!autoPlay) return@LaunchedEffect
        scale.animateTo(1.3f, tween(180))
        scale.animateTo(1f, tween(140))
    }

    Text(
        "\uD83C\uDFC6",
        fontSize = size,
        fontWeight = FontWeight.Bold,
        modifier = modifier.graphicsLayerScale(scale.value)
    )
}

private fun Modifier.graphicsLayerScale(scale: Float): Modifier =
    this.scale(scale)

/**
 * Gentle continuous "breathing" pulse (no tap needed to start it - it's
 * always inviting) for the primary mic button. Purely decorative, no click
 * handling of its own, so it's safe to nest inside the surrounding Button.
 */
@Composable
fun PulsingMicIcon(size: androidx.compose.ui.unit.TextUnit = 20.sp) {
    val transition = rememberInfiniteTransition(label = "mic-pulse")
    val scale by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(700),
            repeatMode = RepeatMode.Reverse
        ),
        label = "mic-scale"
    )
    Text("\uD83C\uDFA4", fontSize = size, modifier = Modifier.graphicsLayerScale(scale))
}
