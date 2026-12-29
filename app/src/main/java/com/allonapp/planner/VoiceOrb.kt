package com.allonapp.planner

import androidx.compose.ui.semantics.clearAndSetSemantics

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

enum class VoiceUiState { IDLE, LISTENING, PROCESSING }

/**
 * Reactive listening indicator - the dominant pattern across voice-assistant
 * UI research: a visual that visibly moves with the user's own voice level
 * while listening, so there's no "is it even hearing me?" doubt, plus a
 * distinct calmer idle state and a processing state.
 *
 * @param rms normalized 0f..1f live input level, only meaningful while LISTENING
 */
@Composable
fun VoiceOrb(state: VoiceUiState, rms: Float, size: androidx.compose.ui.unit.Dp = 120.dp) {
    val reactiveScale = remember { Animatable(1f) }
    LaunchedEffect(rms, state) {
        if (state == VoiceUiState.LISTENING) {
            reactiveScale.animateTo(1f + (rms.coerceIn(0f, 1f) * 0.5f), tween(100))
        } else {
            reactiveScale.animateTo(1f, tween(200))
        }
    }

    val breathing = rememberInfiniteTransition(label = "orb-idle")
    val idlePulse by breathing.animateFloat(
        initialValue = 1f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(1200), repeatMode = RepeatMode.Reverse),
        label = "orb-idle-pulse"
    )
    val processingPulse by breathing.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(tween(500), repeatMode = RepeatMode.Reverse),
        label = "orb-processing-pulse"
    )

    val color = when (state) {
        VoiceUiState.IDLE -> MaterialTheme.colorScheme.outline
        VoiceUiState.LISTENING -> MaterialTheme.colorScheme.primary
        VoiceUiState.PROCESSING -> MaterialTheme.colorScheme.secondary
    }
    val fill = when (state) {
        VoiceUiState.IDLE -> MaterialTheme.colorScheme.surfaceVariant
        VoiceUiState.LISTENING -> MaterialTheme.colorScheme.primaryContainer
        VoiceUiState.PROCESSING -> MaterialTheme.colorScheme.secondaryContainer
    }

    val effectiveScale = when (state) {
        VoiceUiState.IDLE -> idlePulse
        VoiceUiState.LISTENING -> reactiveScale.value
        VoiceUiState.PROCESSING -> processingPulse
    }

    Canvas(modifier = Modifier.size(size).clearAndSetSemantics { }) {
        val radius = (this.size.minDimension / 2.2f) * effectiveScale
        drawCircle(color = fill, radius = radius)
        drawCircle(color = color, radius = radius, style = Stroke(width = 3.dp.toPx()))
    }
}
