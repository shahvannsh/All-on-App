package com.allonapp.planner

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableStateFlow

/** First-run tour. The "done" flag uses the study_ prefix, so a restored backup does not replay it. */
object Tutorial {
    val visible = MutableStateFlow(false)
    private fun prefs(c: Context) = c.getSharedPreferences("autopilot_prefs", Context.MODE_PRIVATE)

    fun initIfFirstRun(c: Context) {
        if (!prefs(c).getBoolean("study_tutorial_done", false)) visible.value = true
    }

    fun finish(c: Context) {
        prefs(c).edit().putBoolean("study_tutorial_done", true).apply()
        visible.value = false
    }

    fun replay() { visible.value = true }
}

/** Lets a screen outside the nav graph (the tutorial) ask the app to open a destination. */
object NavRequest {
    val flow = MutableStateFlow<String?>(null)
}

private data class TourPage(val icon: ImageVector, val title: String, val body: String)

private fun tourPages(): List<TourPage> = listOf(
    TourPage(AppIcons.forRoute("today"), "Welcome to All on App", "Your tasks, habits, workouts, alarms and study tools in one place. This short tour shows you where things are."),
    TourPage(AppIcons.forRoute("today"), "Today", "Your dashboard: today's workout, tasks, habits, water and next alarm. You can add widgets from your home screen."),
    TourPage(AppIcons.forRoute("todo"), "Tasks", "Add a task and type #project to file it, like #college. Filter by project or due date, and swipe left to delete."),
    TourPage(AppIcons.forRoute("habits"), "Habits", "Check habits off each day to build streaks. Missed a day? Use a streak freeze, you get 2 per month."),
    TourPage(AppIcons.forRoute("workout"), "Workouts", "Create your plan in Settings, then follow each session step by step. You can open your Spotify playlist from the Workout tab."),
    TourPage(Icons.Default.Notifications, "Alarm", "Set a wake time on the Alarm screen. Allow notifications and exact alarms, then test one alarm before you rely on it."),
    TourPage(AppIcons.forRoute("voice"), "Voice helper", "Open the Voice tab and say something like add task buy milk. Pick the voice you like in Settings."),
    TourPage(Icons.Default.Lock, "Keep your data safe", if (GoogleAccount.configured()) "Back up to Google Drive or to a folder in Settings, so you never lose your data when you change phones." else "Back up to a folder in Settings, so you never lose your data when you change phones.")
)

@Composable
fun TutorialHost() {
    val context = LocalContext.current
    LaunchedEffect(Unit) { Tutorial.initIfFirstRun(context) }
    val show by Tutorial.visible.collectAsState()
    if (show) {
        TutorialOverlay(onClose = { openBackup ->
            Tutorial.finish(context)
            if (openBackup) NavRequest.flow.value = "settings"
        })
    }
}

@Composable
private fun TutorialOverlay(onClose: (Boolean) -> Unit) {
    val pages = remember { tourPages() }
    var page by remember { mutableIntStateOf(0) }
    val last = page == pages.lastIndex
    BackHandler { if (page > 0) page-- else onClose(false) }

    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().systemBarsPadding().padding(24.dp), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 520.dp).fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    if (!last) TextButton(onClick = { onClose(false) }) { Text(L.t("Skip")) }
                }
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier.size(112.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(pages[page].icon, contentDescription = null, modifier = Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.height(32.dp))
                Text(L.t(pages[page].title), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                Text(L.t(pages[page].body), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
                Spacer(Modifier.weight(1f))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 16.dp)) {
                    pages.indices.forEach { i ->
                        Box(
                            Modifier.size(if (i == page) 12.dp else 8.dp).clip(CircleShape)
                                .background(if (i == page) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        )
                    }
                }
                if (last) {
                    Button(onClick = { onClose(true) }, modifier = Modifier.fillMaxWidth()) { Text(L.t("Set up backup")) }
                    OutlinedButton(onClick = { onClose(false) }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Text(L.t("Maybe later")) }
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (page > 0) OutlinedButton(onClick = { page-- }, modifier = Modifier.weight(1f)) { Text(L.t("Back")) }
                        Button(onClick = { page++ }, modifier = Modifier.weight(1f)) { Text(L.t("Next")) }
                    }
                }
            }
        }
    }
}
