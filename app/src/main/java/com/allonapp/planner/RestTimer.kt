package com.allonapp.planner

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow

/** App-wide rest timer. Stored as an end timestamp, so it survives tab
 * switches and can be started from anywhere (workout form, plan, voice). */
object RestTimer {
    val endAt = MutableStateFlow(0L)
    var lastSeconds = 90
        private set

    fun start(seconds: Int) {
        val s = seconds.coerceIn(5, 900)
        lastSeconds = s
        endAt.value = System.currentTimeMillis() + s * 1000L
    }

    fun stop() { endAt.value = 0L }
}

private fun buzz(context: Context) {
    runCatching {
        val v = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
        if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createOneShot(500, VibrationEffect.DEFAULT_AMPLITUDE))
        else @Suppress("DEPRECATION") v.vibrate(500)
    }
}

@Composable
fun RestTimerCard() {
    val context = LocalContext.current
    val endAt by RestTimer.endAt.collectAsState()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(endAt) {
        while (endAt > 0L) {
            now = System.currentTimeMillis()
            if (now >= endAt) {
                buzz(context)
                RestTimer.stop()
                break
            }
            delay(250)
        }
    }
    if (endAt <= 0L) return

    val left = ((endAt - now + 999) / 1000).toInt().coerceAtLeast(0)
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Rest: %d:%02d".format(left / 60, left % 60), style = MaterialTheme.typography.titleMedium)
            Row {
                TextButton(onClick = { RestTimer.endAt.value = endAt + 15_000L }) { Text(L.t("+15s")) }
                TextButton(onClick = { RestTimer.start(RestTimer.lastSeconds) }) { Text(L.t("Reset")) }
                TextButton(onClick = { RestTimer.stop() }) { Text(L.t("Skip")) }
            }
        }
    }
}
