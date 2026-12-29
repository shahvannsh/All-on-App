package com.allonapp.planner

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import java.util.Locale

@Composable
fun VoiceScreen(nav: androidx.navigation.NavController, vm: VoiceViewModel = viewModel()) {
    val context = LocalContext.current
    val history by vm.history.collectAsState()

    var uiState by remember { mutableStateOf(VoiceUiState.IDLE) }
    var rms by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(vm) {
        vm.navigateTo.collect { route ->
            nav.navigate(route) {
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    val onResult = rememberUpdatedState { text: String -> vm.handleRecognizedText(text) }

    var recognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }
    var partial by remember { mutableStateOf("") }
    var handled by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            recognizer?.cancel()
            recognizer?.destroy()
            recognizer = null
        }
    }

    fun resetVoice() {
        recognizer?.cancel()
        uiState = VoiceUiState.IDLE
        rms = 0f
    }

    fun deliver(candidates: List<String>) {
        if (handled) return
        val best = candidates.firstOrNull { it.isNotBlank() && parseVoiceCommand(it) !is VoiceAction.AskFact }
            ?: candidates.firstOrNull { it.isNotBlank() }
        handled = true
        uiState = VoiceUiState.IDLE
        rms = 0f
        if (best != null) onResult.value(best)
    }

    fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            Toast.makeText(context, "Speech recognition isn't available on this device", Toast.LENGTH_SHORT).show()
            return
        }
        recognizer?.cancel()
        recognizer?.destroy()
        val r = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = r
        handled = false
        partial = ""
        rms = 0f
        uiState = VoiceUiState.LISTENING
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {
                rms = (rmsdB / 10f).coerceIn(0f, 1f)
            }
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                if (uiState == VoiceUiState.LISTENING) uiState = VoiceUiState.PROCESSING
            }
            override fun onError(error: Int) {
                if (handled) return
                if (partial.isNotBlank() &&
                    (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT)
                ) {
                    deliver(listOf(partial))
                    return
                }
                uiState = VoiceUiState.IDLE
                rms = 0f
                val msg = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Didn't catch that - tap and try again"
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Recognizer busy - tap again"
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission needed"
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Speech service needs a connection - try again"
                    else -> "Voice error ($error) - tap and try again"
                }
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }
            override fun onResults(results: Bundle?) {
                val list = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                deliver(if (list.isEmpty() && partial.isNotBlank()) listOf(partial) else list)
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
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
        }
        r.startListening(intent)
    }

    // Watchdogs: never get stuck in LISTENING / PROCESSING.
    LaunchedEffect(uiState) {
        when (uiState) {
            VoiceUiState.LISTENING -> {
                kotlinx.coroutines.delay(12_000)
                if (uiState == VoiceUiState.LISTENING) recognizer?.stopListening()
            }
            VoiceUiState.PROCESSING -> {
                kotlinx.coroutines.delay(5_000)
                if (uiState == VoiceUiState.PROCESSING) {
                    if (partial.isNotBlank()) deliver(listOf(partial)) else resetVoice()
                }
            }
            else -> {}
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> if (granted) startListening() }

    fun onMicTapped() {
        val hasPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        when {
            uiState == VoiceUiState.LISTENING -> recognizer?.stopListening()
            uiState == VoiceUiState.PROCESSING -> resetVoice()
            hasPermission -> startListening()
            else -> micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "Say things like:\n\u2022 \"add task buy milk\"\n\u2022 \"add habit meditation\"\n\u2022 \"done meditation\"\n\u2022 \"log workout squats 3 sets 10 reps 40 kg\"\n\u2022 \"rest 60 seconds\"\n\u2022 anything else is looked up in Fact Checker\n\nEach command jumps you to the tab it changed.",
            style = MaterialTheme.typography.bodyMedium
        )

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .padding(vertical = 8.dp)
                    .semantics { contentDescription = "Voice command. Double tap to speak, double tap again to stop."; role = Role.Button }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onMicTapped() },
                contentAlignment = Alignment.Center
            ) {
                VoiceOrb(state = uiState, rms = rms)
            }
            Text(
                when (uiState) {
                    VoiceUiState.IDLE -> "Tap to speak"
                    VoiceUiState.LISTENING -> "Listening..."
                    VoiceUiState.PROCESSING -> "Thinking... (tap to cancel)"
                },
                style = MaterialTheme.typography.bodyMedium
            )
        }

        if (partial.isNotBlank() && uiState != VoiceUiState.IDLE) {
            Text("Heard: \"$partial\"", style = MaterialTheme.typography.bodySmall)
        }

        if (history.isEmpty()) {
            Text(L.t("Nothing said yet."), style = MaterialTheme.typography.bodyMedium)
        }

        }
        }
        run {
            items(history) { item ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text("\"${item.heard}\"", style = MaterialTheme.typography.bodySmall)
                        Text(item.result, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
