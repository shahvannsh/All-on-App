package com.allonapp.planner

import androidx.compose.ui.semantics.clearAndSetSemantics

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

// 18 numbers per pose: head, shoulder, hip, knee1, foot1, knee2, foot2, elbow, hand  (x,y in 0..100)
private val STAND = floatArrayOf(50f,18f, 50f,30f, 50f,56f, 50f,75f, 50f,94f, 50f,75f, 50f,94f, 52f,44f, 54f,58f)

private val POSES: Map<String, Pair<FloatArray, FloatArray>> = mapOf(
    "SQUAT" to (floatArrayOf(50f,18f, 50f,30f, 50f,56f, 50f,75f, 50f,94f, 50f,75f, 50f,94f, 56f,42f, 58f,34f) to
        floatArrayOf(59f,36f, 54f,48f, 40f,74f, 60f,76f, 50f,94f, 60f,76f, 50f,94f, 62f,56f, 64f,48f)),
    "PUSHUP" to (floatArrayOf(90f,54f, 80f,58f, 46f,75f, 29f,83f, 12f,92f, 29f,83f, 12f,92f, 81f,75f, 82f,92f) to
        floatArrayOf(90f,78f, 80f,80f, 46f,84f, 29f,88f, 12f,92f, 29f,88f, 12f,92f, 68f,86f, 82f,92f)),
    "LUNGE" to (floatArrayOf(50f,18f, 50f,30f, 50f,56f, 52f,75f, 54f,94f, 48f,75f, 46f,94f, 50f,44f, 50f,58f) to
        floatArrayOf(50f,34f, 50f,46f, 50f,72f, 68f,72f, 66f,94f, 36f,88f, 26f,94f, 50f,58f, 50f,70f)),
    "PLANK" to (floatArrayOf(90f,62f, 80f,66f, 46f,74f, 29f,83f, 12f,92f, 29f,83f, 12f,92f, 78f,90f, 92f,90f) to
        floatArrayOf(90f,62f, 80f,66f, 46f,69f, 29f,81f, 12f,92f, 29f,81f, 12f,92f, 78f,90f, 92f,90f)),
    "BRIDGE" to (floatArrayOf(14f,86f, 24f,86f, 52f,86f, 68f,64f, 70f,92f, 68f,64f, 70f,92f, 38f,88f, 54f,90f) to
        floatArrayOf(14f,86f, 24f,84f, 52f,66f, 70f,64f, 70f,92f, 70f,64f, 70f,92f, 38f,88f, 54f,90f)),
    "CLIMBER" to (floatArrayOf(90f,56f, 80f,60f, 46f,70f, 29f,82f, 12f,92f, 62f,76f, 56f,90f, 81f,76f, 82f,92f) to
        floatArrayOf(90f,56f, 80f,60f, 46f,70f, 62f,76f, 56f,90f, 29f,82f, 12f,92f, 81f,76f, 82f,92f)),
    "HIGHKNEES" to (floatArrayOf(50f,18f, 50f,30f, 50f,56f, 62f,60f, 58f,78f, 50f,75f, 50f,94f, 58f,44f, 66f,36f) to
        floatArrayOf(50f,18f, 50f,30f, 50f,56f, 50f,75f, 50f,94f, 62f,60f, 58f,78f, 42f,44f, 36f,36f)),
    "CURL" to (floatArrayOf(50f,18f, 50f,30f, 50f,56f, 50f,75f, 50f,94f, 50f,75f, 50f,94f, 52f,44f, 54f,60f) to
        floatArrayOf(50f,18f, 50f,30f, 50f,56f, 50f,75f, 50f,94f, 50f,75f, 50f,94f, 52f,44f, 64f,34f)),
    "PRESS" to (floatArrayOf(50f,18f, 50f,30f, 50f,56f, 50f,75f, 50f,94f, 50f,75f, 50f,94f, 60f,40f, 56f,26f) to
        floatArrayOf(50f,18f, 50f,30f, 50f,56f, 50f,75f, 50f,94f, 50f,75f, 50f,94f, 54f,20f, 52f,4f)),
    "CALF" to (STAND to
        floatArrayOf(50f,12f, 50f,24f, 50f,50f, 50f,71f, 50f,92f, 50f,71f, 50f,92f, 52f,38f, 54f,52f)),
    "ROW" to (floatArrayOf(72f,34f, 64f,40f, 36f,54f, 42f,74f, 44f,94f, 42f,74f, 44f,94f, 64f,58f, 64f,74f) to
        floatArrayOf(72f,34f, 64f,40f, 36f,54f, 42f,74f, 44f,94f, 42f,74f, 44f,94f, 50f,46f, 58f,52f)),
    "CHESTPRESS" to (floatArrayOf(14f,80f, 26f,80f, 58f,80f, 74f,62f, 76f,90f, 74f,62f, 76f,90f, 26f,64f, 26f,48f) to
        floatArrayOf(14f,80f, 26f,80f, 58f,80f, 74f,62f, 76f,90f, 74f,62f, 76f,90f, 36f,72f, 26f,66f)),
    "HINGE" to (floatArrayOf(50f,18f, 50f,30f, 50f,56f, 50f,75f, 50f,94f, 50f,75f, 50f,94f, 52f,44f, 54f,58f) to
        floatArrayOf(72f,40f, 62f,44f, 36f,56f, 40f,76f, 44f,94f, 40f,76f, 44f,94f, 63f,58f, 62f,72f)),
    "CRUNCH" to (floatArrayOf(24f,78f, 30f,84f, 56f,86f, 72f,66f, 74f,92f, 72f,66f, 74f,92f, 24f,72f, 22f,76f) to
        floatArrayOf(46f,62f, 42f,72f, 56f,86f, 72f,66f, 74f,92f, 72f,66f, 74f,92f, 50f,60f, 44f,62f)),
    "SUPERMAN" to (floatArrayOf(88f,86f, 76f,88f, 48f,88f, 30f,88f, 12f,88f, 30f,88f, 12f,88f, 88f,88f, 96f,88f) to
        floatArrayOf(88f,74f, 76f,80f, 48f,88f, 30f,82f, 12f,76f, 30f,82f, 12f,76f, 88f,76f, 96f,68f))
)

private val WEIGHTED = setOf("CURL", "PRESS", "ROW", "CHESTPRESS", "HINGE")

@Composable
fun ExerciseAnimation(anim: String, modifier: Modifier = Modifier.size(130.dp)) {
    if (anim == "CUSTOM") {
        androidx.compose.foundation.layout.Box(modifier.clearAndSetSemantics { }, contentAlignment = androidx.compose.ui.Alignment.Center) {
            androidx.compose.material3.Icon(AppIcons.Fitness, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(72.dp))
        }
        return
    }
    val pair = POSES[anim] ?: POSES.getValue("SQUAT")
    val t by rememberInfiniteTransition(label = "ex").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "exT"
    )
    val body = MaterialTheme.colorScheme.primary
    val limb = MaterialTheme.colorScheme.secondary
    val ground = MaterialTheme.colorScheme.outline
    Canvas(modifier.clearAndSetSemantics { }) {
        val u = size.width / 100f
        val a = pair.first
        val b = pair.second
        fun pt(i: Int) = Offset((a[i * 2] + (b[i * 2] - a[i * 2]) * t) * u, (a[i * 2 + 1] + (b[i * 2 + 1] - a[i * 2 + 1]) * t) * u)
        val head = pt(0); val sh = pt(1); val hip = pt(2)
        val k1 = pt(3); val f1 = pt(4); val k2 = pt(5); val f2 = pt(6); val el = pt(7); val hd = pt(8)
        val w = 4f * u
        drawLine(ground, Offset(0f, 96f * u), Offset(100f * u, 96f * u), strokeWidth = 1.5f * u)
        drawLine(limb, hip, k2, w, StrokeCap.Round); drawLine(limb, k2, f2, w, StrokeCap.Round)
        drawLine(body, sh, hip, w * 1.3f, StrokeCap.Round)
        drawLine(body, hip, k1, w, StrokeCap.Round); drawLine(body, k1, f1, w, StrokeCap.Round)
        drawLine(body, sh, el, w, StrokeCap.Round); drawLine(body, el, hd, w, StrokeCap.Round)
        drawCircle(body, 6.5f * u, head)
        if (anim in WEIGHTED) drawCircle(limb, 4f * u, hd)
    }
}

fun openYoutube(context: Context, exercise: String) {
    val q = Uri.encode("$exercise proper form exercise animation")
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=$q"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

@Composable
fun ExerciseDemoCard(item: PlanItem, hint: String? = null, onSwap: (() -> Unit)? = null, onLog: (() -> Unit)? = null) {
    val context = LocalContext.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            ExerciseAnimation(item.anim)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(item.name, fontWeight = FontWeight.Bold)
                Text(
                    "${item.sets} x ${item.reps}${if (item.timed) " sec" else " reps"} \u00b7 rest ${item.restSec}s",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(item.cue, style = MaterialTheme.typography.bodySmall)
                if (hint != null) Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    androidx.compose.material3.OutlinedButton(onClick = { openYoutube(context, item.name) }) { Text(L.t("YouTube")) }
                    if (onSwap != null) androidx.compose.material3.OutlinedButton(onClick = onSwap) { Text(L.t("Swap")) }
                    if (onLog != null) Button(onClick = onLog) { Text(L.t("Log")) }
                }
            }
        }
    }
}
