package com.allonapp.planner

import androidx.compose.foundation.horizontalScroll

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun SettingsScreen(onOpenAbout: () -> Unit = {}, onOpenPlan: () -> Unit = {}, themeVm: ThemeViewModel = viewModel()) {
    val mode by themeVm.mode.collectAsState()
    val context = LocalContext.current

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(L.t("Fix reminders/alarm not firing"), style = MaterialTheme.typography.titleMedium)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Android needs two things turned on manually, outside the app, " +
                        "or alarms and reminders fire late or not at all - especially on Samsung.",
                    style = MaterialTheme.typography.bodySmall
                )
                Button(onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        context.startActivity(
                            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                                .setData(Uri.parse("package:${context.packageName}"))
                        )
                    }
                }, modifier = Modifier.fillMaxWidth()) { Text(L.t("1. Allow exact alarms")) }
                Button(onClick = {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                            .setData(Uri.parse("package:${context.packageName}"))
                    )
                }, modifier = Modifier.fillMaxWidth()) { Text(L.t("2. Open app battery settings")) }
                Text(
                    "In step 2, set Battery to \"Unrestricted\" (not Optimized/Restricted), " +
                        "and turn off \"Put app to sleep\" if Samsung shows it.",
                    style = MaterialTheme.typography.bodySmall
                )
                Button(onClick = {
                    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    context.startActivity(intent)
                }, modifier = Modifier.fillMaxWidth()) { Text(L.t("3. Check notifications are on")) }
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    Button(onClick = {
                        context.startActivity(
                            Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT)
                                .setData(Uri.parse("package:${context.packageName}"))
                        )
                    }, modifier = Modifier.fillMaxWidth()) { Text(L.t("4. Allow full-screen alarm display")) }
                    Text(L.t("Required on Android 14+ for the alarm ringing screen to show over your lock screen."),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        Text("Saathi", style = MaterialTheme.typography.titleMedium)
        var jKey by remember { mutableStateOf("") }
        var jBrain by remember { mutableStateOf(JarvisConfig.brainName(context)) }
        var jModel by remember { mutableStateOf(JarvisConfig.model(context)) }
        Text("Brain: $jBrain. Without a key, Saathi uses a built-in brain (tasks, habits, workouts, water, your day, Wikipedia). Add an Anthropic API key for open conversation. When a key is set, what you say plus a short summary of your tasks, habits, workout and water is sent to Anthropic to answer. Nothing is sent without a key.", style = MaterialTheme.typography.bodySmall)
        androidx.compose.material3.OutlinedTextField(
            value = jKey, onValueChange = { jKey = it.trim() },
            label = { Text(L.t("Anthropic API key (optional)")) }, singleLine = true,
            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth()
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { JarvisConfig.setAnthropicKey(context, jKey); jKey = ""; jBrain = JarvisConfig.brainName(context) }, modifier = Modifier.weight(1f)) { Text(L.t("Save key")) }
            androidx.compose.material3.OutlinedButton(onClick = { JarvisConfig.setAnthropicKey(context, ""); jBrain = JarvisConfig.brainName(context) }, modifier = Modifier.weight(1f)) { Text(L.t("Remove key")) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(JarvisConfig.MODEL_FAST to "Fast (Haiku)", JarvisConfig.MODEL_SMART to "Smart (Sonnet)").forEach { (m, label) ->
                val pick = { JarvisConfig.setModel(context, m); jModel = m }
                if (jModel == m) Button(onClick = pick, modifier = Modifier.weight(1f)) { Text(label, maxLines = 1) }
                else androidx.compose.material3.OutlinedButton(onClick = pick, modifier = Modifier.weight(1f)) { Text(label, maxLines = 1) }
            }
        }

        Text(L.t("Weather"), style = MaterialTheme.typography.titleMedium)
        var owKey by remember { mutableStateOf("") }
        var owProvider by remember { mutableStateOf(WeatherApi.providerName()) }
        Text("Weather data: $owProvider. Optional: paste your own OpenWeather API key (free plan works). Without one, All on App falls back to Open-Meteo.", style = MaterialTheme.typography.bodySmall)
        androidx.compose.material3.OutlinedTextField(
            value = owKey, onValueChange = { owKey = it.trim() },
            label = { Text(L.t("OpenWeather API key (optional)")) }, singleLine = true,
            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth()
        )
        Button(onClick = { WeatherApi.setUserKey(context, owKey); owKey = ""; owProvider = WeatherApi.providerName() }, modifier = Modifier.fillMaxWidth()) { Text(L.t("Save key")) }

        Text(L.t("Ads"), style = MaterialTheme.typography.titleMedium)
        Text(
            if (Ads.allowed(context)) "All on App is free and supported by ads on the Today and Progress screens. Ads never use your health data."
            else "This version of All on App shows no ads.",
            style = MaterialTheme.typography.bodySmall
        )
        if (Ads.privacyOptionsRequired(context)) {
            androidx.compose.material3.OutlinedButton(onClick = { (context as? android.app.Activity)?.let { Ads.showPrivacyOptions(it) } }, modifier = Modifier.fillMaxWidth()) { Text(L.t("Ad privacy choices")) }
        }

        Text(L.t("About"), style = MaterialTheme.typography.titleMedium)
        var showWipe by remember { mutableStateOf(false) }
        var updateMsg by remember { mutableStateOf("") }
        val wipeScope = rememberCoroutineScope()
        androidx.compose.material3.OutlinedButton(onClick = { Tutorial.replay() }, modifier = Modifier.fillMaxWidth()) { Text(L.t("Show the tutorial again")) }
        androidx.compose.material3.OutlinedButton(onClick = onOpenAbout, modifier = Modifier.fillMaxWidth()) { Text(L.t("About and licenses")) }
        if (BuildConfig.PRIVACY_URL.isNotBlank()) {
            androidx.compose.material3.OutlinedButton(onClick = { openUrl(context, BuildConfig.PRIVACY_URL) }, modifier = Modifier.fillMaxWidth()) { Text(L.t("Privacy policy")) }
        }
        if (BuildConfig.UPDATE_REPO.isNotBlank()) {
            androidx.compose.material3.OutlinedButton(onClick = {
                updateMsg = "Checking..."
                wipeScope.launch {
                    val r = Updates.check()
                    updateMsg = r.fold(
                        onSuccess = { v -> if (v == null) "You have the latest version." else "Version ${v.first} is available." },
                        onFailure = { "Could not check for updates." }
                    )
                    r.getOrNull()?.let { openUrl(context, it.second) }
                }
            }, modifier = Modifier.fillMaxWidth()) { Text(L.t("Check for updates")) }
            if (updateMsg.isNotBlank()) Text(updateMsg, style = MaterialTheme.typography.bodySmall)
        }
        androidx.compose.material3.OutlinedButton(onClick = { showWipe = true }, modifier = Modifier.fillMaxWidth()) { Text(L.t("Delete all my data")) }
        Text("Version ${BuildConfig.VERSION_NAME}. Font: Poppins, \u00a9 The Poppins Project Authors, SIL Open Font License 1.1. Weather data by OpenWeather. Saathi mode is inspired by the open-source J.A.R.V.I.S. project (MIT licence).", style = MaterialTheme.typography.bodySmall)
        if (showWipe) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { showWipe = false },
                title = { Text(L.t("Delete all my data")) },
                text = { Text(L.t("This erases your tasks, habits, workouts, alarms, settings and saved keys from this phone. It cannot be undone.")) },
                confirmButton = {
                    androidx.compose.material3.TextButton(onClick = {
                        showWipe = false
                        wipeScope.launch { DataWipe.wipeAll(context); (context as? android.app.Activity)?.recreate() }
                    }) { Text(L.t("Delete everything")) }
                },
                dismissButton = { androidx.compose.material3.TextButton(onClick = { showWipe = false }) { Text(L.t("Cancel")) } }
            )
        }

        Text(L.t("Colours"), style = MaterialTheme.typography.titleMedium)
        val palette by PaletteStore.flow(context).collectAsState()
        val glassOn by GlassStore.flow(context).collectAsState()
        val wall by WallpaperStore.flow(context).collectAsState()
        val wallScope = rememberCoroutineScope()
        var wallMsg by remember { mutableStateOf("") }
        val pickWall = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) wallScope.launch {
                wallMsg = if (WallpaperStore.import(context, uri)) "Background set" else "Could not use that picture"
            }
        }
        Text(L.t("Background picture"), style = MaterialTheme.typography.bodyLarge)
        Text(L.t("Use any photo from your phone as the app background. It stays on this phone and is not part of backups."), style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            androidx.compose.material3.Button(onClick = { pickWall.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                Text(if (wall.has) "Change picture" else "Choose a picture")
            }
            if (wall.has) androidx.compose.material3.OutlinedButton(onClick = { WallpaperStore.clear(context); wallMsg = "Background removed" }) { Text("Remove") }
        }
        if (wall.has) {
            Text("Dimming (higher is easier to read): " + (wall.dim * 100).toInt() + "%", style = MaterialTheme.typography.bodySmall)
            androidx.compose.material3.Slider(value = wall.dim, onValueChange = { WallpaperStore.setDim(context, it) }, valueRange = 0.25f..0.9f)
        }
        if (wallMsg.isNotBlank()) Text(wallMsg, style = MaterialTheme.typography.bodySmall)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(L.t("Glass effect"), style = MaterialTheme.typography.bodyLarge)
                Text(L.t("A frosted look over a coloured background. It looks fancy but is harder to read, so it is off by default."), style = MaterialTheme.typography.bodySmall)
            }
            androidx.compose.material3.Switch(checked = glassOn, onCheckedChange = { GlassStore.set(context, it) })
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val options = buildList {
                add("aurora" to "Aurora"); add("ocean" to "Ocean"); add("sunset" to "Sunset"); add("amoled" to "Black"); add("contrast" to "High contrast")
                if (android.os.Build.VERSION.SDK_INT >= 31) add("dynamic" to "System colors")
            }
            options.forEach { (id, label) ->
                if (palette == id) Button(onClick = { PaletteStore.set(context, id) }) { Text(label, maxLines = 1) }
                else androidx.compose.material3.OutlinedButton(onClick = { PaletteStore.set(context, id) }) { Text(label, maxLines = 1) }
            }
        }
        Text(L.t("Black saves battery on OLED screens (dark mode only). System colors follow your phone's Material You colours."), style = MaterialTheme.typography.bodySmall)

        Text(L.t("Language"), style = MaterialTheme.typography.titleMedium)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("system" to L.t("System"), "en" to "English", "hi" to "\u0939\u093F\u0928\u094D\u0926\u0940", "mr" to "\u092E\u0930\u093E\u0920\u0940").forEach { (code, label) ->
                val on = L.choice() == code
                val pick = { L.set(context, code); (context as? android.app.Activity)?.recreate(); Unit }
                if (on) Button(onClick = pick, modifier = Modifier.weight(1f)) { Text(label, maxLines = 1) }
                else androidx.compose.material3.OutlinedButton(onClick = pick, modifier = Modifier.weight(1f)) { Text(label, maxLines = 1) }
            }
        }

        Text(L.t("Privacy"), style = MaterialTheme.typography.titleMedium)
        var hideLock by remember { mutableStateOf(Privacy.hideOnLockScreen(context)) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(L.t("Hide details on lock screen"))
                Text(L.t("Shows \"Task reminder\" instead of the task name. Also set Android's lock screen notifications to \"Hide sensitive content\"."), style = MaterialTheme.typography.bodySmall)
            }
            androidx.compose.material3.Switch(checked = hideLock, onCheckedChange = { hideLock = it; Privacy.setHideOnLockScreen(context, it) })
        }
        var appLock by remember { mutableStateOf(Privacy.appLockEnabled(context)) }
        val lockOk = Privacy.lockSupported(context)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(L.t("Require unlock to open All on App"))
                Text(
                    if (lockOk) "Uses your fingerprint, face or screen lock. Also hides the app in recents and blocks screenshots. Alarms still ring while locked."
                    else "Needs Android 11 or newer and a screen lock set in Android settings.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            androidx.compose.material3.Switch(
                checked = appLock,
                enabled = lockOk,
                onCheckedChange = { want ->
                    val act = context as? android.app.Activity
                    if (!want) {
                        if (act != null) Privacy.authenticate(act) { ok ->
                            if (ok) { appLock = false; Privacy.setAppLock(context, false); Privacy.setSecureWindow(act, false); TodayWidget.refresh(context) }
                        }
                    } else if (act != null) {
                        Privacy.authenticate(act) { ok ->
                            if (ok) { appLock = true; Privacy.setAppLock(context, true); Privacy.setSecureWindow(act, true); TodayWidget.refresh(context) }
                        }
                    }
                }
            )
        }

        Text(L.t("Health Connect (optional)"), style = MaterialTheme.typography.titleMedium)
        var hcStatus by remember { mutableStateOf("") }
        val hcLauncher = rememberLauncherForActivityResult(HealthSteps.permissionContract()) { granted ->
            hcStatus = if (granted.isNotEmpty()) "Connected (${granted.size} of 4 allowed): steps, active calories, sleep and weight appear on Today. Steps also fill your walking habit." else "Permission not granted."
        }
        Text(L.t("Reads steps, active calories, sleep and weight from Health Connect, on this device only. Samsung Health, Google Fit, Fitbit and Garmin can feed it: turn on Health Connect sharing inside that app. Nothing is uploaded, shared or used for ads."), style = MaterialTheme.typography.bodySmall)
        Button(onClick = {
            if (HealthSteps.available(context)) hcLauncher.launch(HealthSteps.ALL)
            else {
                hcStatus = "Health Connect isn't installed. Opening Play Store."
                runCatching { context.startActivity(HealthSteps.installIntent()) }
            }
        }, modifier = Modifier.fillMaxWidth()) { Text(L.t("Connect health app")) }
        androidx.compose.material3.OutlinedButton(onClick = {
            runCatching { context.startActivity(HealthSteps.settingsIntent()) }
        }, modifier = Modifier.fillMaxWidth()) { Text(L.t("Manage data sources")) }
        if (hcStatus.isNotBlank()) Text(hcStatus, style = MaterialTheme.typography.bodySmall)

        Text(L.t("Voice"), style = MaterialTheme.typography.titleMedium)
        var speak by remember { mutableStateOf(UserProfile.getSpeakReplies(context)) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text(L.t("Speak replies aloud"), modifier = Modifier.weight(1f))
            androidx.compose.material3.Switch(checked = speak, onCheckedChange = { speak = it; UserProfile.setSpeakReplies(context, it) })
        }

        val crash = remember { CrashLogger.read(context) }
        if (crash != null) {
            Text(L.t("Crash report"), style = MaterialTheme.typography.titleMedium)
            Button(onClick = {
                val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(android.content.Intent.EXTRA_SUBJECT, "All on App crash report")
                    putExtra(android.content.Intent.EXTRA_TEXT, crash)
                }
                context.startActivity(android.content.Intent.createChooser(send, "Send crash report").addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
            }, modifier = Modifier.fillMaxWidth()) { Text(L.t("Share last crash report")) }
        }

        Text(L.t("Backup and restore"), style = MaterialTheme.typography.titleMedium)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            val scope = rememberCoroutineScope()
            var status by remember { mutableStateOf("") }
            val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
                if (uri != null) scope.launch {
                    status = runCatching {
                        val json = BackupCrypto.protect(context, Backup.export(context))
                        context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
                        "Backup saved"
                    }.getOrElse { "Backup failed: ${it.message}" }
                }
            }
            val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                if (uri != null) scope.launch {
                    status = runCatching {
                        val json = context.contentResolver.openInputStream(uri)?.use { Backup.readLimited(it) } ?: error("Can't read file")
                        Backup.import(context, BackupCrypto.unprotect(context, json)).getOrThrow()
                    }.getOrElse { "Restore failed: ${it.message}" }
                }
            }
            val importCsvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                if (uri != null) scope.launch {
                    status = runCatching {
                        val bytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            context.contentResolver.openInputStream(uri)?.use { TaskCsvImport.readCapped(it) }
                        }
                        if (bytes == null) "The file is too large or could not be read"
                        else {
                            val r = TaskCsvImport.import(context, String(bytes, Charsets.UTF_8))
                            runCatching { TodayWidget.refresh(context) }
                            r.message()
                        }
                    }.getOrElse { "Import failed" }
                }
            }
            val csvTasksLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
                if (uri != null) scope.launch {
                    status = runCatching {
                        val text = Csv.tasks(context)
                        context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
                        "Tasks exported (plain text, not encrypted)"
                    }.getOrElse { "Export failed: ${it.message}" }
                }
            }
            val csvHabitsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
                if (uri != null) scope.launch {
                    status = runCatching {
                        val text = Csv.habits(context)
                        context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
                        "Habit check-ins exported (plain text, not encrypted)"
                    }.getOrElse { "Export failed: ${it.message}" }
                }
            }
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(L.t("Save your tasks, habits, workouts and profile to a file. Restoring replaces current data."), style = MaterialTheme.typography.bodySmall)
                Button(onClick = { exportLauncher.launch("autopilot-backup.json") }, modifier = Modifier.fillMaxWidth()) { Text(L.t("Export backup")) }
                Button(onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }, modifier = Modifier.fillMaxWidth()) { Text(L.t("Restore from backup")) }
                androidx.compose.material3.OutlinedButton(onClick = { csvTasksLauncher.launch("autopilot-tasks.csv") }, modifier = Modifier.fillMaxWidth()) { Text(L.t("Export tasks as CSV")) }
                androidx.compose.material3.OutlinedButton(onClick = { csvHabitsLauncher.launch("autopilot-habits.csv") }, modifier = Modifier.fillMaxWidth()) { Text(L.t("Export habit check-ins as CSV")) }
                androidx.compose.material3.OutlinedButton(onClick = { importCsvLauncher.launch(arrayOf("text/*", "application/vnd.ms-excel", "application/octet-stream")) }, modifier = Modifier.fillMaxWidth()) { Text(L.t("Import tasks from CSV")) }
                if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodySmall)
            }
        }

        Text(L.t("Automatic backup"), style = MaterialTheme.typography.titleMedium)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            val scope2 = rememberCoroutineScope()
            var autoStatus by remember { mutableStateOf("") }
            var folder by remember { mutableStateOf(AutoBackup.folder(context)) }
            val treeLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
                if (uri != null) {
                    runCatching {
                        context.contentResolver.takePersistableUriPermission(
                            uri,
                            android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                        )
                    }
                    AutoBackup.setFolder(context, uri)
                    AutoBackup.enable(context)
                    folder = uri
                    scope2.launch { autoStatus = AutoBackup.runNow(context) }
                }
            }
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val last = AutoBackup.lastBackup(context)
                Text(
                    if (folder == null) "Pick a folder (for example in Google Drive) and All on App saves a backup there every day, keeping the last 7. Files are not encrypted, so choose a private folder."
                    else "Daily backup is on. Last backup: " + (if (last == 0L) "none yet" else java.text.SimpleDateFormat("d MMM, HH:mm", java.util.Locale.getDefault()).format(java.util.Date(last))),
                    style = MaterialTheme.typography.bodySmall
                )
                Button(onClick = { treeLauncher.launch(null) }, modifier = Modifier.fillMaxWidth()) { Text(if (folder == null) "Choose backup folder" else "Change folder") }
                if (folder != null) {
                    Button(onClick = { scope2.launch { autoStatus = AutoBackup.runNow(context) } }, modifier = Modifier.fillMaxWidth()) { Text(L.t("Back up now")) }
                    var confirmRestore by remember { mutableStateOf(false) }
                    androidx.compose.material3.OutlinedButton(
                        onClick = {
                            if (!confirmRestore) { confirmRestore = true; autoStatus = "Tap again to restore the newest backup from this folder. This replaces current data." }
                            else { confirmRestore = false; scope2.launch { autoStatus = AutoBackup.restoreLatest(context) } }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (confirmRestore) "Confirm restore" else "Restore newest from folder") }
                    androidx.compose.material3.OutlinedButton(onClick = { AutoBackup.disable(context); folder = null; autoStatus = "Automatic backup turned off" }, modifier = Modifier.fillMaxWidth()) { Text(L.t("Turn off")) }
                }
                if (autoStatus.isNotBlank()) Text(autoStatus, style = MaterialTheme.typography.bodySmall)
            }
        }

        JarvisVoiceCard()

        GoogleBackupCard()

        Text(L.t("Backup passphrase"), style = MaterialTheme.typography.titleMedium)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            var passSet by remember { mutableStateOf(PassStore.isSet(context)) }
            var pass by remember { mutableStateOf("") }
            var passMsg by remember { mutableStateOf("") }
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (passSet) "Backups are encrypted with your passphrase. To restore on another device, set the same passphrase there first. If you forget it, encrypted backups cannot be opened."
                    else "Set a passphrase to encrypt manual and automatic backups. Without one, backup files are plain text.",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (passSet) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error
                )
                androidx.compose.material3.OutlinedTextField(
                    value = pass,
                    onValueChange = { pass = it },
                    label = { Text(if (passSet) "New passphrase" else "Passphrase (8+ characters)") },
                    singleLine = true,
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        if (pass.length < 8) passMsg = "Use at least 8 characters"
                        else { PassStore.save(context, pass); pass = ""; passSet = true; passMsg = "Passphrase saved. New backups will be encrypted" }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (passSet) "Change passphrase" else "Save passphrase") }
                if (passSet) {
                    androidx.compose.material3.OutlinedButton(
                        onClick = { PassStore.clear(context); passSet = false; passMsg = "Passphrase removed. New backups will be plain text" },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(L.t("Remove passphrase")) }
                }
                if (passMsg.isNotBlank()) Text(passMsg, style = MaterialTheme.typography.bodySmall)
            }
        }

        Text(L.t("Personal plan"), style = MaterialTheme.typography.titleMedium)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (UserProfile.isSetupDone(context)) "Your answers drive workouts, habits, reminders and the daily briefing."
                    else "Answer a few questions to get a personalized plan.",
                    style = MaterialTheme.typography.bodySmall
                )
                Button(onClick = onOpenPlan, modifier = Modifier.fillMaxWidth()) {
                    Text(if (UserProfile.isSetupDone(context)) "Edit answers and rebuild plan" else "Create my plan")
                }
            }
        }

        Text(L.t("Workout calorie estimates"), style = MaterialTheme.typography.titleMedium)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                var weightField by remember { mutableStateOf(UserProfile.getBodyWeightKg(context).toInt().toString()) }
                OutlinedTextField(
                    value = weightField,
                    onValueChange = { v ->
                        weightField = v.filter { it.isDigit() }.take(3)
                        v.toDoubleOrNull()?.let { UserProfile.setBodyWeightKg(context, it) }
                    },
                    label = { Text(L.t("Your body weight (kg)")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Text(L.t("Used only to estimate calories burned per workout. Rough estimate, not medical advice."),
                    style = MaterialTheme.typography.bodySmall
                )
                var goalField by remember { mutableStateOf(UserProfile.getWeeklyWorkoutGoal(context).toString()) }
                OutlinedTextField(
                    value = goalField,
                    onValueChange = { v ->
                        goalField = v.filter { it.isDigit() }.take(2)
                        v.toIntOrNull()?.let { if (it in 1..14) UserProfile.setWeeklyWorkoutGoal(context, it) }
                    },
                    label = { Text(L.t("Weekly workout goal (sessions)")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }
        }

        Text(L.t("Appearance"), style = MaterialTheme.typography.titleMedium)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(Modifier.padding(8.dp)) {
                ThemeOption("Follow system", ThemeMode.SYSTEM, mode) { themeVm.setMode(it) }
                ThemeOption("Light", ThemeMode.LIGHT, mode) { themeVm.setMode(it) }
                ThemeOption("Dark", ThemeMode.DARK, mode) { themeVm.setMode(it) }
            }
        }

        Text(L.t("About"), style = MaterialTheme.typography.titleMedium)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("All on App", style = MaterialTheme.typography.titleMedium)
                Text("Version 1.0", style = MaterialTheme.typography.bodySmall)
                Text("\u00a9 ${java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)} All on App. All rights reserved.", style = MaterialTheme.typography.bodySmall)
                Text(
                    "All your tasks, habits, workouts, and logs stay only on this device. " +
                        "Fact Checker uses Wikipedia (free) or NVIDIA's API (your own key) when asked. " +
                        "Reverse Alarm uses Open-Meteo for weather. Voice input is transcribed by " +
                        "your phone's own system recognizer. Nothing is sent anywhere else.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
private fun ThemeOption(label: String, value: ThemeMode, current: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = current == value, onClick = { onSelect(value) })
        Text(label)
    }
}
