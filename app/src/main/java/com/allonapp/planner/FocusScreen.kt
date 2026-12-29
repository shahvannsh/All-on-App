package com.allonapp.planner

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun FocusScreen() {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val haptic = rememberHaptic()

    val running by FocusTimer.running.collectAsState()
    val phase by FocusTimer.phase.collectAsState()
    val endAt by FocusTimer.endAt.collectAsState()
    val remaining by FocusTimer.remainingMs.collectAsState()
    val subject by FocusTimer.subject.collectAsState()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var entries by remember { mutableStateOf(StudyLog.all(context)) }
    var tick by remember { mutableLongStateOf(0L) }

    DisposableEffect(running) {
        view.keepScreenOn = running
        onDispose { view.keepScreenOn = false }
    }

    // ticker: finishes the phase when the clock hits zero (also if it ended while the screen was closed)
    LaunchedEffect(running, endAt) {
        while (running) {
            now = System.currentTimeMillis()
            if (now >= endAt) {
                FocusTimer.complete(context)
                entries = StudyLog.all(context)
                break
            }
            delay(250)
        }
    }
    LaunchedEffect(Unit) { entries = StudyLog.all(context) }

    val total = FocusTimer.lengthMs(context, phase).coerceAtLeast(1L)
    val left = if (running) (endAt - now).coerceAtLeast(0L) else remaining
    val fraction = (left.toFloat() / total).coerceIn(0f, 1f)
    val ringFraction = animatedFraction(fraction)
    val mm = (left + 999) / 60_000
    val ss = ((left + 999) / 1000) % 60

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(FocusPhase.FOCUS to "Focus", FocusPhase.SHORT_BREAK to "Short break", FocusPhase.LONG_BREAK to "Long break").forEach { (p, label) ->
                val on = p == phase
                Text(
                    label, style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                    color = if (on) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.clip(RoundedCornerShape(16.dp))
                        .background(if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }

        Box(Modifier.size(260.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(progress = { 1f }, modifier = Modifier.size(260.dp), strokeWidth = 14.dp, color = MaterialTheme.colorScheme.surfaceVariant)
            CircularProgressIndicator(progress = { ringFraction }, modifier = Modifier.size(260.dp), strokeWidth = 14.dp,
                color = if (phase == FocusPhase.FOCUS) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                trackColor = androidx.compose.ui.graphics.Color.Transparent)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("%02d:%02d".format(mm, ss), style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
                Text(if (subject.isBlank()) "No subject" else subject, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.outline)
            }
        }

        if (!running && phase == FocusPhase.FOCUS) {
            OutlinedTextField(
                value = subject, onValueChange = { FocusTimer.subject.value = it.take(30) },
                label = { Text("What are you studying?") }, singleLine = true, modifier = Modifier.fillMaxWidth()
            )
            val recent = StudyLog.recentSubjects(entries)
            if (recent.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(recent) { s -> OutlinedButton(onClick = { FocusTimer.subject.value = s }) { Text(s, maxLines = 1) } }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(Triple(25, 5, 15), Triple(50, 10, 20), Triple(15, 3, 10)).forEach { (f, b, l) ->
                    val cur = FocusTimer.preset(context)
                    val sel = cur.first == f
                    val pick: () -> Unit = { FocusTimer.setPreset(context, f, b, l); tick++ }
                    if (sel) Button(onClick = pick) { Text("$f / $b") } else OutlinedButton(onClick = pick) { Text("$f / $b") }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Button(onClick = { haptic(); if (running) FocusTimer.pause(context) else FocusTimer.start(context) }, modifier = Modifier.weight(2f).height(56.dp)) {
                Text(if (running) "Pause" else "Start")
            }
            OutlinedButton(onClick = { haptic(); FocusTimer.reset(context) }, modifier = Modifier.weight(1f).height(56.dp)) { Text("Reset") }
            OutlinedButton(onClick = { haptic(); scope.launch { FocusTimer.complete(context, skipped = true); entries = StudyLog.all(context) } }, modifier = Modifier.weight(1f).height(56.dp)) { Text("Skip") }
        }

        val today = todayEpochDay()
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Study time", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Today ${StudyLog.minutesOn(entries, today)} min  \u00b7  This week ${StudyLog.weekMinutes(entries)} min  \u00b7  Streak ${StudyLog.streakDays(entries)} days",
                    style = MaterialTheme.typography.bodyMedium
                )
                val mins = (6 downTo 0).map { StudyLog.minutesOn(entries, today - it) }
                val maxM = (mins.maxOrNull() ?: 0).coerceAtLeast(1)
                Row(Modifier.fillMaxWidth().height(90.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
                    mins.forEachIndexed { i, m ->
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier.fillMaxWidth().height((60f * m / maxM).dp.coerceAtLeast(4.dp)).clip(RoundedCornerShape(6.dp))
                                    .background(if (m > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                            )
                            Text(SimpleDateFormat("EEEEE", Locale.getDefault()).format(Date(System.currentTimeMillis() - (6 - i) * 86_400_000L)), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
        val last = entries.takeLast(5).reversed()
        if (last.isNotEmpty()) {
            Text("Recent sessions", style = MaterialTheme.typography.titleMedium, modifier = Modifier.fillMaxWidth())
            last.forEach { e ->
                Text(
                    SimpleDateFormat("d MMM, HH:mm", Locale.getDefault()).format(Date(e.at)) + "  \u00b7  ${e.minutes} min" + (if (e.subject.isNotBlank()) "  \u00b7  ${e.subject}" else ""),
                    style = MaterialTheme.typography.bodySmall, modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

