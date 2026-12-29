package com.allonapp.planner

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** Saved Jarvis voice choice (prefs use the study_ prefix so backups include them). */
object VoicePrefs {
    const val DEFAULT_PITCH = 0.92f
    const val DEFAULT_RATE = 1.02f
    private fun prefs(c: Context) = c.getSharedPreferences("autopilot_prefs", Context.MODE_PRIVATE)

    fun voiceName(c: Context): String? = prefs(c).getString("study_tts_voice", null)
    fun pitch(c: Context): Float = prefs(c).getFloat("study_tts_pitch", DEFAULT_PITCH)
    fun rate(c: Context): Float = prefs(c).getFloat("study_tts_rate", DEFAULT_RATE)

    fun save(c: Context, voice: String?, pitch: Float, rate: Float) {
        val e = prefs(c).edit().putFloat("study_tts_pitch", pitch).putFloat("study_tts_rate", rate)
        if (voice == null) e.remove("study_tts_voice") else e.putString("study_tts_voice", voice)
        e.apply()
    }

    /** Opens Android's text-to-speech settings so the user can download better voices; falls back to the main Settings screen. */
    fun openVoiceSettings(c: Context) {
        val attempts = listOf(
            android.content.Intent("com.android.settings.TTS_SETTINGS"),
            android.content.Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA),
            android.content.Intent(android.provider.Settings.ACTION_SETTINGS)
        )
        for (intent in attempts) {
            val ok = runCatching { c.startActivity(intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
            if (ok) return
        }
    }

    fun apply(engine: TextToSpeech, c: Context) {
        engine.setPitch(pitch(c))
        engine.setSpeechRate(rate(c))
        val name = voiceName(c) ?: return
        runCatching { engine.voices?.firstOrNull { it.name == name }?.let { engine.voice = it } }
    }
}

@Composable
fun JarvisVoiceCard() {
    val context = LocalContext.current
    var voices by remember { mutableStateOf<List<Voice>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(VoicePrefs.voiceName(context)) }
    var pitch by remember { mutableFloatStateOf(VoicePrefs.pitch(context)) }
    var rate by remember { mutableFloatStateOf(VoicePrefs.rate(context)) }

    LaunchedEffect(Unit) { Speaker.voices(context) { voices = it; loaded = true } }

    Text(L.t("Saathi voice"), style = MaterialTheme.typography.titleMedium)
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(L.t("Pick the voice Saathi speaks with. Voices come from your phone's text-to-speech engine. To get more or better voices, install them in Android Settings > Text-to-speech."),
                style = MaterialTheme.typography.bodySmall
            )
            if (voices.isEmpty()) {
                Text(if (loaded) "No extra voices found. Saathi will use the phone's default voice." else "Loading voices...", style = MaterialTheme.typography.bodySmall)
            } else {
                Column(Modifier.heightIn(max = 240.dp).verticalScroll(rememberScrollState())) {
                    Row(
                        Modifier.fillMaxWidth().clickable(role = androidx.compose.ui.semantics.Role.RadioButton) { selected = null; VoicePrefs.save(context, null, pitch, rate) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = selected == null, onClick = { selected = null; VoicePrefs.save(context, null, pitch, rate) })
                        Text(L.t("Phone default"))
                    }
                    voices.forEachIndexed { i, v ->
                        val label = v.locale.displayName + (if (v.isNetworkConnectionRequired) " (online)" else " (offline)") +
                            (if (v.quality >= 400) " HD" else "") + " #" + (i + 1)
                        Row(
                            Modifier.fillMaxWidth().clickable(role = androidx.compose.ui.semantics.Role.RadioButton) { selected = v.name; VoicePrefs.save(context, v.name, pitch, rate); Speaker.preview(context, v.name, pitch, rate) },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = selected == v.name, onClick = { selected = v.name; VoicePrefs.save(context, v.name, pitch, rate); Speaker.preview(context, v.name, pitch, rate) })
                            Text(label)
                        }
                    }
                }
            }
            Text("Speed: " + "%.2f".format(rate), style = MaterialTheme.typography.labelMedium)
            Slider(value = rate, onValueChange = { rate = it }, valueRange = 0.6f..1.6f, onValueChangeFinished = { VoicePrefs.save(context, selected, pitch, rate) })
            Text("Pitch: " + "%.2f".format(pitch), style = MaterialTheme.typography.labelMedium)
            Slider(value = pitch, onValueChange = { pitch = it }, valueRange = 0.6f..1.4f, onValueChangeFinished = { VoicePrefs.save(context, selected, pitch, rate) })
            Text(L.t("Tip: open the voice settings below, then download the high-quality (HD or offline) voices for your language. Come back here and pick one."),
                style = MaterialTheme.typography.bodySmall
            )
            OutlinedButton(onClick = { VoicePrefs.openVoiceSettings(context) }, modifier = Modifier.fillMaxWidth()) { Text(L.t("Get better voices")) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { Speaker.preview(context, selected, pitch, rate) }) { Text(L.t("Preview")) }
                OutlinedButton(onClick = {
                    selected = null; pitch = VoicePrefs.DEFAULT_PITCH; rate = VoicePrefs.DEFAULT_RATE
                    VoicePrefs.save(context, null, pitch, rate)
                }) { Text("Reset") }
            }
        }
    }
}
