package com.allonapp.planner

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.togetherWith
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

private val quotes = listOf(
    "Small steps, repeated daily, beat big plans you never start.",
    "You don't have to be great to start, but you have to start to be great.",
    "Discipline is choosing between what you want now and what you want most.",
    "Progress, not perfection.",
    "The best time to start was yesterday. The next best time is now.",
    "Showing up is half the battle - you're already winning.",
    "Consistency turns effort into identity.",
    "A habit tracked is a habit kept.",
    "Every rep counts, even the ones that feel small.",
    "Done is better than perfect.",
    "Your future self is built by what you do today.",
    "One task at a time. One day at a time.",
    "Rest is part of the work, not a break from it.",
    "Motivation gets you started. Habit keeps you going.",
    "You're one streak away from a new normal.",
    "Small wins compound into big changes.",
    "Energy flows where attention goes.",
    "The hardest part is showing up - you just did.",
    "Today's effort is tomorrow's strength.",
    "Keep going. Future you is watching."
)

/** Rotating, offline, no-account motivation strip - lives in the app's
 * bottomBar slot, visible on every tab. Advances automatically; no
 * network call, no API key, just a curated local list. */
@OptIn(ExperimentalAnimationApi::class)
@Composable
fun QuoteBanner() {
    var index by remember { mutableIntStateOf((0 until quotes.size).random()) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(8000)
            index = (index + 1) % quotes.size
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = 2.dp
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = index,
                transitionSpec = {
                    (slideInVertically { it } + fadeIn()) togetherWith (slideOutVertically { -it } + fadeOut())
                },
                label = "quote"
            ) { i ->
                Text(
                    "\u201C${quotes[i]}\u201D",
                    style = MaterialTheme.typography.bodySmall,
                    fontStyle = FontStyle.Italic,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
