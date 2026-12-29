package com.allonapp.planner

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class JarvisState { IDLE, LISTENING, THINKING, SPEAKING }

private val Cyan = Color(0xFF00E5FF)
private val Blue = Color(0xFF2979FF)
private val Amber = Color(0xFFFFB300)
private val Night = Color(0xFF050B1A)

@Composable
fun JarvisOrb(state: JarvisState, level: Float, modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "jarvis")
    val spin by t.animateFloat(0f, 360f, infiniteRepeatable(tween(16000, easing = LinearEasing)), label = "spin")
    val spin2 by t.animateFloat(360f, 0f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "spin2")
    val pulse by t.animateFloat(0.92f, 1.08f, infiniteRepeatable(tween(1300, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulse")
    val energy by animateFloatAsState(
        when (state) {
            JarvisState.LISTENING -> 0.6f + level.coerceIn(0f, 1f) * 0.9f
            JarvisState.SPEAKING -> 0.95f
            JarvisState.THINKING -> 0.75f
            JarvisState.IDLE -> 0.3f
        }, tween(300), label = "energy"
    )
    val core = if (state == JarvisState.THINKING) Amber else Cyan

    Canvas(modifier.clearAndSetSemanticsCompat()) {
        val c = center
        val r = size.minDimension / 2f
        drawCircle(brush = Brush.radialGradient(listOf(core.copy(alpha = 0.30f * energy), Color.Transparent), center = c, radius = r), radius = r)

        rotate(spin, c) {
            for (i in 0 until 72) {
                val a = (i * 5.0) * PI / 180.0
                val len = if (i % 6 == 0) r * 0.07f else r * 0.035f
                val outer = r * 0.95f
                drawLine(
                    Cyan.copy(alpha = if (i % 6 == 0) 0.95f else 0.55f),
                    Offset(c.x + cos(a).toFloat() * (outer - len), c.y + sin(a).toFloat() * (outer - len)),
                    Offset(c.x + cos(a).toFloat() * outer, c.y + sin(a).toFloat() * outer),
                    strokeWidth = 2f
                )
            }
        }
        rotate(spin2, c) {
            for (k in 0 until 3) {
                drawArc(
                    Blue, k * 120f + 10f, 80f, false,
                    topLeft = Offset(c.x - r * 0.78f, c.y - r * 0.78f), size = Size(r * 1.56f, r * 1.56f),
                    style = Stroke(width = r * 0.04f, cap = StrokeCap.Round)
                )
            }
        }
        rotate(spin, c) {
            drawArc(
                Cyan, 0f, 250f, false,
                topLeft = Offset(c.x - r * 0.6f, c.y - r * 0.6f), size = Size(r * 1.2f, r * 1.2f),
                style = Stroke(width = r * 0.03f, cap = StrokeCap.Round)
            )
        }
        for (i in 0 until 48) {
            val a = i * (2.0 * PI / 48.0)
            val wob = ((sin(a * 3.0 + spin * 0.05) + 1.0) / 2.0).toFloat()
            val len = r * 0.05f + r * 0.11f * energy * wob
            val inner = r * 0.45f
            drawLine(
                Amber.copy(alpha = 0.85f),
                Offset(c.x + cos(a).toFloat() * inner, c.y + sin(a).toFloat() * inner),
                Offset(c.x + cos(a).toFloat() * (inner + len), c.y + sin(a).toFloat() * (inner + len)),
                strokeWidth = 3f, cap = StrokeCap.Round
            )
        }
        val coreR = r * 0.30f * pulse * (0.85f + 0.3f * energy)
        drawCircle(brush = Brush.radialGradient(listOf(Color.White, core, Color.Transparent), center = c, radius = coreR * 1.25f), radius = coreR * 1.25f)
    }
}

private fun Modifier.clearAndSetSemanticsCompat(): Modifier =
    this.semantics { contentDescription = "Saathi" }

private val endPhrases = setOf("stop", "that's all", "thats all", "that is all", "goodbye", "bye", "thank you", "thanks", "never mind", "cancel", "go to sleep", "sleep")

@Composable
fun JarvisScreen(onNavigate: (String) -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    var state by remember { mutableStateOf(JarvisState.IDLE) }
    var level by remember { mutableFloatStateOf(0f) }
    var partial by remember { mutableStateOf("") }
    var lastUser by remember { mutableStateOf("") }
    var lastJarvis by remember { mutableStateOf("") }
    var typed by remember { mutableStateOf("") }
    var handsFree by remember { mutableStateOf(JarvisConfig.handsFree(context)) }
    var hud by remember { mutableStateOf<JarvisSnapshot?>(null) }
    var recognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }
    var handled by remember { mutableStateOf(false) }
    var session by remember { mutableStateOf(0) }          // bumps to invalidate stale callbacks
    val history = remember { mutableStateListOf<ChatMessage>() }
    var clock by remember { mutableStateOf("") }

    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose {
            view.keepScreenOn = false
            session++
            recognizer?.cancel(); recognizer?.destroy(); recognizer = null
            Speaker.stop()
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            clock = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
            hud = JarvisContext.build(context)
            delay(30_000)
        }
    }

    fun finishToIdle() { state = JarvisState.IDLE; level = 0f; partial = "" }

    lateinit var listen: () -> Unit

    fun speakAndContinue(text: String, nav: String?, endConversation: Boolean) {
        val mySession = session
        lastJarvis = text
        state = JarvisState.SPEAKING
        Speaker.speakWithCallback(context, text) {
            if (mySession != session) return@speakWithCallback
            scope.launch { hud = JarvisContext.build(context) }
            when {
                nav != null -> { finishToIdle(); onNavigate(nav) }
                handsFree && !endConversation -> listen()
                else -> finishToIdle()
            }
        }
    }

    fun handleUser(raw: String) {
        val text = raw.trim()
        if (text.isBlank()) { finishToIdle(); return }
        lastUser = text
        partial = ""
        val mySession = session
        val norm = JarvisBrain.cleanWake(text).lowercase().trim(' ', '.', '!', ',')
        if (norm in endPhrases) { speakAndContinue("Very good.", null, true); return }
        state = JarvisState.THINKING
        scope.launch {
            val reply = JarvisBrain.ask(context, text, history.toList())
            if (mySession != session) return@launch
            history.add(ChatMessage(role = "user", content = text))
            history.add(ChatMessage(role = "assistant", content = reply.say))
            while (history.size > 12) history.removeAt(0)
            val outcomes = reply.actions.map { JarvisActions.run(context, it) }
            val nav = outcomes.mapNotNull { it.navigate }.lastOrNull()
            val extra = outcomes.mapNotNull { it.feedback }.joinToString(" ")
            speakAndContinue((reply.say + " " + extra).trim(), nav, false)
        }
    }

    listen = {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            lastJarvis = "Speech recognition isn't available on this device. You can type instead."
            finishToIdle()
        } else {
            Speaker.stop()
            recognizer?.cancel(); recognizer?.destroy()
            val r = SpeechRecognizer.createSpeechRecognizer(context)
            recognizer = r
            handled = false
            partial = ""
            level = 0f
            state = JarvisState.LISTENING
            val mySession = session
            r.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) { level = (rmsdB / 10f).coerceIn(0f, 1f) }
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() { if (state == JarvisState.LISTENING) level = 0f }
                override fun onError(error: Int) {
                    if (handled || mySession != session) return
                    if (partial.isNotBlank() && (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT)) {
                        handled = true; handleUser(partial); return
                    }
                    handled = true
                    finishToIdle()
                    if (error != SpeechRecognizer.ERROR_NO_MATCH && error != SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                        lastJarvis = "I couldn't hear you (error $error). Tap the reactor to try again, or type."
                    }
                }
                override fun onResults(results: Bundle?) {
                    if (handled || mySession != session) return
                    val list = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                    handled = true
                    handleUser(list.firstOrNull { it.isNotBlank() } ?: partial)
                }
                override fun onPartialResults(partialResults: Bundle?) {
                    partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                        ?.takeIf { it.isNotBlank() }?.let { partial = it }
                }
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1400L)
            }
            r.startListening(intent)
        }
    }

    // watchdog: never stay stuck listening
    LaunchedEffect(state, session) {
        if (state == JarvisState.LISTENING) {
            delay(14_000)
            if (state == JarvisState.LISTENING) recognizer?.stopListening()
        }
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) listen() else lastJarvis = "I need microphone permission to hear you. You can also type."
    }
    fun onOrbTap() {
        when (state) {
            JarvisState.LISTENING -> recognizer?.stopListening()
            JarvisState.THINKING -> { session++; finishToIdle() }
            JarvisState.SPEAKING -> { session++; Speaker.stop(); listen() }
            JarvisState.IDLE -> {
                if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) listen()
                else permLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    Box(Modifier.fillMaxSize().background(Night)) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("J.A.R.V.I.S.", color = Cyan, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 18.sp, letterSpacing = 4.sp)
                Text(clock, color = Cyan.copy(alpha = 0.8f), fontFamily = FontFamily.Monospace, fontSize = 16.sp)
            }
            hud?.let { h ->
                Text(
                    "TASKS ${h.tasksLeft}  \u00b7  HABITS ${h.habitsDone}/${h.habitsTotal}  \u00b7  ${h.workoutLine.substringBefore(" at ").uppercase()}",
                    color = Cyan.copy(alpha = 0.7f), fontFamily = FontFamily.Monospace, fontSize = 11.sp, textAlign = TextAlign.Center
                )
            }

            Box(
                Modifier.size(300.dp)
                    .semantics { contentDescription = "Saathi orb. Double tap to talk."; role = Role.Button }
                    .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) { onOrbTap() },
                contentAlignment = Alignment.Center
            ) { JarvisOrb(state, level, Modifier.fillMaxSize()) }

            Text(
                when (state) {
                    JarvisState.IDLE -> "STANDING BY  \u00b7  TAP THE REACTOR"
                    JarvisState.LISTENING -> "LISTENING..."
                    JarvisState.THINKING -> "THINKING..."
                    JarvisState.SPEAKING -> "SPEAKING  \u00b7  TAP TO INTERRUPT"
                },
                color = if (state == JarvisState.THINKING) Amber else Cyan, fontFamily = FontFamily.Monospace, fontSize = 12.sp, letterSpacing = 2.sp
            )

            if (partial.isNotBlank() && state == JarvisState.LISTENING) Text("\u201c$partial\u201d", color = Color.White.copy(alpha = 0.8f), textAlign = TextAlign.Center)
            if (lastUser.isNotBlank() && state != JarvisState.LISTENING) Text("You: $lastUser", color = Color.White.copy(alpha = 0.55f), fontSize = 13.sp, textAlign = TextAlign.Center)
            if (lastJarvis.isNotBlank()) Text(lastJarvis, color = Color.White, fontSize = 17.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 4.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("What's my day?", "Start my workout", "Log 500 ml water", "What's left to do?", "Add a task")) { s ->
                    OutlinedButton(onClick = { if (state == JarvisState.IDLE) { if (s == "Add a task") { lastJarvis = "Say or type the task, for example: add task call mom tomorrow at 5pm." } else handleUser(s) } }) {
                        Text(s, color = Cyan, fontSize = 12.sp)
                    }
                }
            }

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = typed, onValueChange = { typed = it },
                    placeholder = { Text("Type to Saathi", color = Color.White.copy(alpha = 0.4f)) },
                    singleLine = true, modifier = Modifier.weight(1f),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                        focusedBorderColor = Cyan, unfocusedBorderColor = Cyan.copy(alpha = 0.4f), cursorColor = Cyan
                    )
                )
                TextButton(onClick = { val s = typed; typed = ""; if (state == JarvisState.IDLE || state == JarvisState.SPEAKING) { session++; Speaker.stop(); handleUser(s) } }, enabled = typed.isNotBlank()) {
                    Text("SEND", color = Cyan, fontFamily = FontFamily.Monospace)
                }
            }

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Switch(checked = handsFree, onCheckedChange = { handsFree = it; JarvisConfig.setHandsFree(context, it) })
                    Text("Keep listening after replies", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                }
                Text("Brain: " + JarvisConfig.brainName(context).substringBefore(" ("), color = Cyan.copy(alpha = 0.6f), fontFamily = FontFamily.Monospace, fontSize = 10.sp)
            }
        }
    }
}
