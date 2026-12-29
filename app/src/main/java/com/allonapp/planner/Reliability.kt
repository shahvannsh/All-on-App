package com.allonapp.planner

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.flow.first
import java.util.Calendar

data class Check(
    val title: String,
    val ok: Boolean,
    val detail: String,
    val critical: Boolean = true,
    val fixLabel: String? = null,
    val fix: (() -> Intent)? = null
)

private const val TEST_TODO_ID = 999_999
private const val TEST_ALARM_ID = 999_998

object Reliability {
    private val CHANNELS = listOf(
        "autopilot_todo_reminders" to "Task reminders",
        "autopilot_habit_reminders" to "Habit reminders",
        "autopilot_alarm_ring" to "Alarm",
        "autopilot_daily_brief" to "Daily briefing"
    )

    fun checks(context: Context): List<Check> {
        val pkg = context.packageName
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val list = mutableListOf<Check>()

        val notifOn = NotificationManagerCompat.from(context).areNotificationsEnabled()
        list += Check(
            "Notifications allowed", notifOn,
            if (notifOn) "On" else "Off: reminders and alarms cannot show",
            true, "Open settings"
        ) { Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, pkg) }

        if (Build.VERSION.SDK_INT >= 31) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val ok = am.canScheduleExactAlarms()
            list += Check(
                "Exact alarms allowed", ok,
                if (ok) "On" else "Off: reminders can arrive late",
                true, "Allow"
            ) { Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$pkg")) }
        }

        if (Build.VERSION.SDK_INT >= 34) {
            val ok = nm.canUseFullScreenIntent()
            list += Check(
                "Alarm can show over the lock screen", ok,
                if (ok) "On" else "Off: the alarm screen may not appear when the phone is locked",
                true, "Allow"
            ) { Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:$pkg")) }
        }

        for ((id, label) in CHANNELS) {
            val ch = nm.getNotificationChannel(id)
            if (ch != null && ch.importance == NotificationManager.IMPORTANCE_NONE) {
                list += Check(
                    "$label turned off", false, "This category is silenced in Android settings",
                    true, "Open settings"
                ) {
                    Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, pkg).putExtra(Settings.EXTRA_CHANNEL_ID, id)
                }
            }
        }

        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val unrestricted = pm.isIgnoringBatteryOptimizations(pkg)
        list += Check(
            "Battery: unrestricted", unrestricted,
            if (unrestricted) "Unrestricted" else "Android may delay reminders to save battery (set to Unrestricted)",
            false, "Open battery list"
        ) { Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS) }

        val dndOff = nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALL
        list += Check(
            "Do Not Disturb off", dndOff,
            if (dndOff) "Off" else "On right now: task and habit reminders may be silenced (alarms usually still ring)",
            false, "Open settings"
        ) { Intent("android.settings.ZEN_MODE_PRIORITY_SETTINGS") }

        return list
    }

    fun criticalIssues(context: Context): List<Check> = checks(context).filter { it.critical && !it.ok }
}

@Composable
fun ReliabilityScreen() {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var tick by remember { mutableIntStateOf(0) }
    var testStatus by remember { mutableStateOf("") }
    var armed by remember { mutableStateOf("") }

    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) tick++ }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    val checks = remember(tick) { Reliability.checks(context) }
    val problems = checks.count { !it.ok && it.critical }

    LaunchedEffect(tick) {
        val db = AppDatabase.get(context.applicationContext)
        val now = System.currentTimeMillis()
        val todos = db.todoDao().getAll().first().count { !it.done && (it.reminderAt ?: 0L) > now }
        val habits = db.habitDao().habits().first().count { it.reminderHour != null }
        armed = "$todos task reminders, $habits habit reminders" +
            (if (UserProfile.isSetupDone(context)) ", daily briefing %02d:%02d".format(UserProfile.load(context).briefHour, UserProfile.load(context).briefMinute) else "")
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = if (problems == 0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(if (problems == 0) "Reminders are set up to fire" else "$problems thing(s) can stop your reminders", style = MaterialTheme.typography.titleMedium)
                if (armed.isNotBlank()) Text("Armed: $armed", style = MaterialTheme.typography.bodySmall)
            }
        }

        checks.forEach { c ->
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (c.ok) "\u2705" else if (c.critical) "\u26A0\uFE0F" else "\u2139\uFE0F")
                    Column(Modifier.weight(1f)) {
                        Text(c.title, fontWeight = FontWeight.SemiBold)
                        Text(c.detail, style = MaterialTheme.typography.bodySmall)
                    }
                    if (!c.ok && c.fix != null) {
                        OutlinedButton(onClick = { runCatching { context.startActivity(c.fix.invoke()) } }) { Text(c.fixLabel ?: "Fix") }
                    }
                }
            }
        }

        if (Build.MANUFACTURER.equals("samsung", ignoreCase = true)) {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(L.t("Samsung tip"), fontWeight = FontWeight.SemiBold)
                    Text(
                        "Settings > Battery > Background usage limits: make sure All on App is not in Sleeping apps or Deep sleeping apps. Adding it to Never auto sleeping apps is best. Android cannot tell us this setting, so test below.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedButton(onClick = {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
                        }
                    }) { Text(L.t("Open All on App app info")) }
                }
            }
        }

        Text(L.t("Test it for real"), style = MaterialTheme.typography.titleMedium)
        Text(L.t("Lock the phone after starting a test, to check it works the way it will in daily life."), style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                TodoReminderScheduler.schedule(context, TEST_TODO_ID, "Test reminder: it works!", System.currentTimeMillis() + 10_000L)
                testStatus = "Reminder arrives in about 10 seconds."
            }) { Text(L.t("Test reminder (10 s)")) }
            Button(onClick = {
                val c = Calendar.getInstance().apply { add(Calendar.MINUTE, 2) }
                AlarmScheduler.scheduleAt(context, ReverseAlarm(id = TEST_ALARM_ID, label = "Test alarm"), c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))
                testStatus = "Alarm rings at %02d:%02d.".format(c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))
            }) { Text(L.t("Test alarm (2 min)")) }
        }
        OutlinedButton(onClick = {
            AlarmScheduler.cancel(context, ReverseAlarm(id = TEST_ALARM_ID, label = "Test alarm"))
            testStatus = "Test alarm cancelled."
        }) { Text(L.t("Cancel test alarm")) }
        if (testStatus.isNotBlank()) Text(testStatus, style = MaterialTheme.typography.bodyMedium)
    }
}
