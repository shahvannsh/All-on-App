package com.allonapp.planner

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private fun fmt(v: Double) = if (v == Math.floor(v)) "%.0f".format(v) else "%.1f".format(v)

/**
 * Smooth area chart: animated curve with a gradient fill. Tap or drag across it to read each value.
 * (Name kept from the old bar version so existing screens use it unchanged.)
 */
@Composable
fun ExerciseProgressChart(exercise: String, points: List<Double>, unit: String = "kg", labels: List<String>? = null) {
    if (points.size < 2) return

    val progress = remember { Animatable(0f) }
    LaunchedEffect(exercise, points) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(900))
    }
    var selected by remember(points) { mutableStateOf<Int?>(null) }

    val primary = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)
    val surface = MaterialTheme.colorScheme.surface
    val minV = points.min()
    val maxV = points.max()
    val range = (maxV - minV).coerceAtLeast(maxOf(maxV * 0.05, 0.01))
    val n = points.size

    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Progress: $exercise", style = MaterialTheme.typography.labelMedium)
            val s = selected
            Text(
                if (s != null) (labels?.getOrNull(s) ?: "#${s + 1}") + ": " + fmt(points[s]) + " $unit"
                else {
                    val d = points.last() - points.first()
                    "Latest ${fmt(points.last())} $unit (" + (if (d >= 0) "+" else "") + fmt(d) + ")"
                },
                style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = primary
            )
        }
        Canvas(
            modifier = Modifier
                .semantics { contentDescription = "Chart for $exercise, from ${fmt(points.first())} to ${fmt(points.last())} $unit over ${points.size} entries" }
                .fillMaxWidth()
                .height(140.dp)
                .pointerInput(points) {
                    detectTapGestures { o ->
                        val pad = 14.dp.toPx()
                        selected = (((o.x - pad) / (size.width - 2 * pad)) * (n - 1)).let { Math.round(it).toInt().coerceIn(0, n - 1) }
                    }
                }
                .pointerInput(points) {
                    detectDragGestures(
                        onDragStart = { o ->
                            val pad = 14.dp.toPx()
                            selected = (((o.x - pad) / (size.width - 2 * pad)) * (n - 1)).let { Math.round(it).toInt().coerceIn(0, n - 1) }
                        },
                        onDrag = { change, _ ->
                            val pad = 14.dp.toPx()
                            selected = (((change.position.x - pad) / (size.width - 2 * pad)) * (n - 1)).let { Math.round(it).toInt().coerceIn(0, n - 1) }
                        }
                    )
                }
        ) {
            val pad = 14.dp.toPx()
            val w = size.width - 2 * pad
            val h = size.height - 2 * pad
            fun x(i: Int) = pad + w * i / (n - 1)
            fun y(v: Double) = (pad + h - (((v - minV) / range).toFloat() * h) * progress.value)

            for (g in 0..2) drawLine(grid, Offset(0f, pad + h * g / 2f), Offset(size.width, pad + h * g / 2f), strokeWidth = 1.dp.toPx())

            val line = Path().apply {
                moveTo(x(0), y(points[0]))
                for (i in 1 until n) {
                    val midX = (x(i - 1) + x(i)) / 2f
                    cubicTo(midX, y(points[i - 1]), midX, y(points[i]), x(i), y(points[i]))
                }
            }
            val area = Path().apply {
                addPath(line)
                lineTo(x(n - 1), pad + h)
                lineTo(x(0), pad + h)
                close()
            }
            drawPath(area, Brush.verticalGradient(listOf(primary.copy(alpha = 0.35f), Color.Transparent), startY = pad, endY = pad + h))
            drawPath(line, primary, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))

            points.forEachIndexed { i, v ->
                val isLast = i == n - 1
                val r = (if (isLast) 5.dp else 3.dp).toPx()
                drawCircle(surface, r + 1.5.dp.toPx(), Offset(x(i), y(v)))
                drawCircle(primary, r, Offset(x(i), y(v)))
            }
            selected?.let { s ->
                drawLine(primary.copy(alpha = 0.5f), Offset(x(s), pad), Offset(x(s), pad + h), strokeWidth = 1.5.dp.toPx())
                drawCircle(primary, 7.dp.toPx(), Offset(x(s), y(points[s])))
                drawCircle(surface, 3.dp.toPx(), Offset(x(s), y(points[s])))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Low ${fmt(minV)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
            Text("Tap or drag to inspect", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
            Text("High ${fmt(maxV)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
        }
    }
}
