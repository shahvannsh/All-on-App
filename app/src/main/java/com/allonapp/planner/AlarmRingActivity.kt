package com.allonapp.planner

import android.app.KeyguardManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.random.Random

class AlarmRingActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        L.init(this)

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val km = getSystemService(KeyguardManager::class.java)
            km?.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
            )
        }

        val label = intent.getStringExtra("label") ?: "All on App alarm"
        val requireMathDismiss = intent.getBooleanExtra("require_math_dismiss", false)

        // The service does the ringing. Start it here only if it could not start from the background.
        if (savedInstanceState == null && AlarmService.ringing == null) AlarmService.start(this, intent)

        setContent {
            // Back must not skip the math challenge.
            androidx.activity.compose.BackHandler(enabled = requireMathDismiss) {}
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AlarmRingScreen(
                        label = label,
                        requireMath = requireMathDismiss,
                        onDismiss = { stopAndFinish() }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        recreate()
    }

    private fun stopAndFinish() {
        // A math alarm may have started while this simpler screen was open.
        val current = AlarmService.ringing
        if (current != null && AlarmService.needsMath(current) && !AlarmService.needsMath(intent)) {
            setIntent(current)
            recreate()
            return
        }
        AlarmService.stop(this)
        finish()
    }
}

@Composable
private fun AlarmRingScreen(label: String, requireMath: Boolean, onDismiss: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("\u23F0", fontSize = 64.sp)
        Text(L.t("Wake up!"), fontSize = 28.sp)
        Text(label, fontSize = 16.sp)

        if (requireMath) {
            MathDismissChallenge(onSolved = onDismiss)
        } else {
            Button(onClick = onDismiss, modifier = Modifier.padding(top = 24.dp)) {
                Text(L.t("Dismiss"))
            }
        }
    }
}

/**
 * Mission-based dismiss - a short math problem the person has to actually
 * solve before the alarm stops, so a groggy half-asleep tap can't silence
 * it. This is the single most-cited differentiating feature among popular
 * third-party alarm apps.
 */
@Composable
private fun MathDismissChallenge(onSolved: () -> Unit) {
    var a by remember { mutableStateOf(Random.nextInt(2, 20)) }
    var b by remember { mutableStateOf(Random.nextInt(2, 20)) }
    var answer by remember { mutableStateOf("") }
    var wrongAttempt by remember { mutableStateOf(false) }

    Text(
        "Solve to dismiss: $a + $b = ?",
        fontSize = 20.sp,
        modifier = Modifier.padding(top = 24.dp)
    )
    OutlinedTextField(
        value = answer,
        onValueChange = { answer = it.filter { c -> c.isDigit() } },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.padding(top = 12.dp)
    )
    if (wrongAttempt) {
        Text(L.t("Not quite - try again"), color = MaterialTheme.colorScheme.error)
    }
    Button(
        onClick = {
            if (answer.toIntOrNull() == a + b) {
                onSolved()
            } else {
                wrongAttempt = true
                answer = ""
                // New numbers each wrong attempt, so it can't be guessed by repetition
                a = Random.nextInt(2, 20)
                b = Random.nextInt(2, 20)
            }
        },
        modifier = Modifier.padding(top = 12.dp),
        enabled = answer.isNotBlank()
    ) { Text(L.t("Submit")) }
}
