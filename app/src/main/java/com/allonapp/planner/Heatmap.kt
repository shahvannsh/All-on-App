package com.allonapp.planner

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp

/** 12 weeks x 7 days grid; brighter = more of today's habits completed that day. */
@Composable
fun HabitHeatmap(counts: Map<Long, Int>, totalHabits: Int) {
    val on = MaterialTheme.colorScheme.primary
    val off = MaterialTheme.colorScheme.outline
    Canvas(Modifier.fillMaxWidth().height(104.dp).semantics { contentDescription = "Heatmap of your habit check-ins over the last 12 weeks" }) {
        val cols = 12
        val gap = 4.dp.toPx()
        val cell = ((size.width - gap * (cols - 1)) / cols).coerceAtMost((size.height - gap * 6) / 7)
        val today = todayEpochDay()
        val todayRow = ((today + 3) % 7).toInt()
        val startX = (size.width - (cell * cols + gap * (cols - 1))) / 2f
        for (c in 0 until cols) for (r in 0 until 7) {
            val day = today - (cols - 1 - c) * 7L + (r - todayRow)
            if (day > today) continue
            val frac = if (totalHabits > 0) ((counts[day] ?: 0).toFloat() / totalHabits).coerceIn(0f, 1f) else 0f
            val color = if (frac == 0f) off.copy(alpha = 0.15f) else on.copy(alpha = 0.25f + 0.75f * frac)
            drawRoundRect(color, Offset(startX + c * (cell + gap), r * (cell + gap)), Size(cell, cell), CornerRadius(cell / 4))
        }
    }
}
