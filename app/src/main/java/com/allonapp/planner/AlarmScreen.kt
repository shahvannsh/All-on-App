package com.allonapp.planner

import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.foundation.clickable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun AlarmScreen(vm: AlarmViewModel = viewModel()) {
    val alarms by vm.alarms.collectAsState()
    val error by vm.error.collectAsState()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
        Column {
        val activeAlarms = alarms.filter { it.enabled }
        if (activeAlarms.isNotEmpty()) {
            val next = activeAlarms.minByOrNull { it.wakeHour * 60 + it.wakeMinute }!!
            Text(
                "${activeAlarms.size} active \u00b7 next: %02d:%02d".format(next.wakeHour, next.wakeMinute),
                style = MaterialTheme.typography.titleMedium
            )
        }
        Text(L.t("Each alarm wakes you earlier if rain is likely. Checked automatically once an hour."),
            style = MaterialTheme.typography.bodyMedium
        )
        Text(
            "Not ringing? Settings (drawer) \u2192 \"Fix reminders/alarm not firing\".",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.secondary
        )
        Spacer(Modifier.height(8.dp))
        Button(onClick = { vm.addAlarm() }, modifier = Modifier.fillMaxWidth()) {
            Text(L.t("+ Add alarm"))
        }
        Spacer(Modifier.height(8.dp))

        if (error != null) {
            Text(error ?: "", color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodySmall)
        }
        if (alarms.isEmpty()) {
            Text(
                "No alarms yet. Tap \"Add alarm\" above to set one that adapts to the weather.",
                style = MaterialTheme.typography.bodyMedium
            )
        }

        }
        }
        run {
            items(alarms, key = { it.id }) { alarm ->
                AlarmCard(alarm = alarm, vm = vm)
            }
        }
    }
}

@Composable
private fun AlarmCard(alarm: ReverseAlarm, vm: AlarmViewModel) {
    var expanded by remember { mutableStateOf(false) }
    // Each of these only becomes an input field once the person taps
    // "Change" - already-known info is shown as plain text, never re-asked.
    var editingName by remember { mutableStateOf(alarm.label.isBlank()) }
    var editingCity by remember { mutableStateOf(alarm.cityName.isBlank()) }
    var editingTime by remember { mutableStateOf(false) }

    var labelField by remember { mutableStateOf(alarm.label) }
    var cityField by remember { mutableStateOf(alarm.cityName) }
    var hourField by remember { mutableStateOf(alarm.wakeHour.toString()) }
    var minuteField by remember { mutableStateOf(alarm.wakeMinute.toString().padStart(2, '0')) }

    val geocoding by vm.geocoding.collectAsState()
    val checkingId by vm.checking.collectAsState()
    val checking = checkingId == alarm.id

    val soundLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri -> if (uri != null) vm.setSoundCustom(alarm, uri) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(alarm.label.ifBlank { "New alarm" }, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "%02d:%02d \u00b7 %s".format(
                            alarm.wakeHour, alarm.wakeMinute,
                            alarm.cityName.ifBlank { "no city set" }
                        ),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Switch(checked = alarm.enabled, onCheckedChange = { vm.setEnabled(alarm, it) })
                IconButton(onClick = { vm.delete(alarm) }) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete")
                }
            }
            TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Hide details" else "Edit") }

            if (expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {

                    // Name
                    if (editingName) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = labelField,
                                onValueChange = { labelField = it },
                                label = { Text(L.t("Name")) },
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                            Spacer(Modifier.width(8.dp))
                            Button(onClick = {
                                vm.setLabel(alarm, labelField)
                                editingName = false
                            }, enabled = labelField.isNotBlank()) { Text(L.t("Save")) }
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Name: ${alarm.label}", modifier = Modifier.weight(1f))
                            TextButton(onClick = { editingName = true }) { Text(L.t("Change")) }
                        }
                    }

                    // City - already known once set, so just show it + a Change action
                    if (editingCity) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = cityField,
                                onValueChange = { cityField = it },
                                label = { Text(L.t("City")) },
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                            Spacer(Modifier.width(8.dp))
                            Button(onClick = {
                                vm.setCity(alarm, cityField)
                                editingCity = false
                            }, enabled = cityField.isNotBlank() && !geocoding) { Text(L.t("Find")) }
                        }
                        if (geocoding) CircularProgressIndicator()
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("City: ${alarm.cityName}", modifier = Modifier.weight(1f))
                            TextButton(onClick = {
                                cityField = alarm.cityName
                                editingCity = true
                            }) { Text(L.t("Change city")) }
                        }
                        val weatherCtx = androidx.compose.ui.platform.LocalContext.current
                        Text(
                            "Weather data by " + WeatherApi.providerName(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable(onClickLabel = "Open the weather provider website") { openUrl(weatherCtx, WeatherApi.creditUrl()) }
                        )
                    }

                    // Wake time - same pattern
                    if (editingTime) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = hourField,
                                onValueChange = { v -> hourField = v.filter { it.isDigit() }.take(2) },
                                label = { Text(L.t("Hour")) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                            Spacer(Modifier.width(8.dp))
                            OutlinedTextField(
                                value = minuteField,
                                onValueChange = { v -> minuteField = v.filter { it.isDigit() }.take(2) },
                                label = { Text(L.t("Minute")) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                            Spacer(Modifier.width(8.dp))
                            Button(onClick = {
                                val h = (hourField.toIntOrNull() ?: 7).coerceIn(0, 23)
                                val m = (minuteField.toIntOrNull() ?: 0).coerceIn(0, 59)
                                vm.setWakeTime(alarm, h, m)
                                editingTime = false
                            }) { Text(L.t("Set")) }
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Wake time: %02d:%02d".format(alarm.wakeHour, alarm.wakeMinute), modifier = Modifier.weight(1f))
                            TextButton(onClick = {
                                hourField = alarm.wakeHour.toString()
                                minuteField = alarm.wakeMinute.toString().padStart(2, '0')
                                editingTime = true
                            }) { Text(L.t("Change time")) }
                        }
                    }

                    // Sound - current choice shown plainly, only one action needed to change it
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val soundLabel = if (alarm.soundType == AlarmSoundType.CUSTOM.name)
                            "Sound: your uploaded sound" else "Sound: default alarm"
                        Text(soundLabel, modifier = Modifier.weight(1f))
                        TextButton(onClick = { soundLauncher.launch("audio/*") }) { Text(L.t("Upload sound")) }
                        if (alarm.soundType == AlarmSoundType.CUSTOM.name) {
                            TextButton(onClick = { vm.setSoundDefault(alarm) }) { Text(L.t("Reset")) }
                        }
                    }
                    SoundPreviewButton(alarm = alarm)

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(L.t("Require math to dismiss"), modifier = Modifier.weight(1f))
                        androidx.compose.material3.Switch(
                            checked = alarm.requireMathDismiss,
                            onCheckedChange = { vm.setMathDismiss(alarm, it) }
                        )
                    }
                    Text(L.t("Makes it harder to silence while half-asleep."),
                        style = MaterialTheme.typography.bodySmall
                    )

                    Button(onClick = { vm.checkNow(alarm) }, enabled = !checking, modifier = Modifier.fillMaxWidth()) {
                        Text(if (checking) "Checking..." else "Check weather now")
                    }
                    if (!alarm.lastCheckSummary.isNullOrBlank()) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Column(Modifier.padding(10.dp)) {
                                Text(L.t("Last check"), style = MaterialTheme.typography.labelMedium)
                                Text(alarm.lastCheckSummary ?: "")
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Lets you hear the alarm sound before saving it - plays for up to 10
 * seconds, or tap again to stop early. Uses the same playback path as the
 * real alarm (MediaPlayer for a custom file, Ringtone for the default).
 */
@Composable
private fun SoundPreviewButton(alarm: ReverseAlarm) {
    val context = LocalContext.current
    var playing by remember { mutableStateOf(false) }
    val mediaPlayer = remember { mutableStateOf<MediaPlayer?>(null) }
    val ringtone = remember { mutableStateOf<Ringtone?>(null) }

    fun stop() {
        mediaPlayer.value?.let { runCatching { it.stop(); it.release() } }
        mediaPlayer.value = null
        ringtone.value?.stop()
        ringtone.value = null
        playing = false
    }

    fun play() {
        stop()
        if (alarm.soundType == AlarmSoundType.CUSTOM.name && alarm.customSoundPath != null) {
            try {
                val mp = MediaPlayer().apply {
                    setDataSource(alarm.customSoundPath)
                    prepare()
                    setOnCompletionListener { playing = false }
                    start()
                }
                mediaPlayer.value = mp
                playing = true
            } catch (e: Exception) {
                playing = false
            }
        } else {
            val uri = RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_ALARM)
            val r = RingtoneManager.getRingtone(context, uri)
            r?.play()
            ringtone.value = r
            playing = true
        }
    }

    DisposableEffect(Unit) {
        onDispose { stop() }
    }

    TextButton(onClick = { if (playing) stop() else play() }) {
        Text(if (playing) "Stop preview" else "Play preview")
    }
}
