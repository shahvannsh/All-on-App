package com.allonapp.planner

import android.app.Activity
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun prettyName(n: String): String = runCatching {
    val d = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).parse(n.removePrefix("allonapp-backup-").removeSuffix(".json"))
    SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault()).format(d!!)
}.getOrDefault(n)

/** Optional Google sign-in + hidden Drive-folder backup. Hidden entirely when the build has no Google client id. */
@Composable
fun GoogleBackupCard() {
    if (!GoogleAccount.configured()) return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf(GoogleAccount.email(context)) }
    var auto by remember { mutableStateOf(GoogleAccount.autoOn(context)) }
    var last by remember { mutableStateOf(GoogleAccount.lastBackup(context)) }
    var msg by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var found by remember { mutableStateOf<String?>(null) }
    var confirmRestore by remember { mutableStateOf(false) }
    var retry by remember { mutableStateOf<(suspend (String) -> Unit)?>(null) }
    val holder = remember { arrayOfNulls<ManagedActivityResultLauncher<IntentSenderRequest, ActivityResult>>(1) }

    suspend fun withToken(block: suspend (String) -> Unit) {
        busy = true
        when (val t = GoogleDrive.accessToken(context)) {
            is DriveToken.Ok -> { block(t.token); busy = false }
            is DriveToken.NeedsConsent -> { retry = block; holder[0]?.launch(IntentSenderRequest.Builder(t.intent).build()) }
            is DriveToken.Fail -> { msg = t.message; busy = false }
        }
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { res ->
        val r = retry
        retry = null
        if (res.resultCode == Activity.RESULT_OK && r != null) scope.launch { withToken(r) }
        else { busy = false; msg = "Google Drive permission was not granted" }
    }
    holder[0] = launcher

    suspend fun enableAutoAndBackup(token: String) {
        GoogleAccount.setAuto(context, true)
        auto = true
        msg = GoogleDrive.backupNow(context, token)
        last = GoogleAccount.lastBackup(context)
    }

    Text(L.t("Google account backup"), style = MaterialTheme.typography.titleMedium)
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(L.t("Optional. Sign in with Google to keep a private backup in your own Google Drive, so your data is not lost if you change or lose your phone. Only this app can see the backup. Your other Drive files are never touched."),
                style = MaterialTheme.typography.bodySmall
            )
            val current = email
            if (current == null) {
                Button(
                    enabled = !busy,
                    onClick = {
                        val act = context.findActivity()
                        if (act == null) { msg = "Could not start Google sign-in"; return@Button }
                        scope.launch {
                            busy = true; msg = ""
                            GoogleAccount.signIn(act).fold(
                                onSuccess = { who ->
                                    email = who
                                    withToken { tok ->
                                        val files = GoogleDrive.list(tok).getOrNull().orEmpty()
                                        if (files.isEmpty()) enableAutoAndBackup(tok) else found = files.first().name
                                    }
                                },
                                onFailure = { msg = it.message ?: "Sign-in failed"; busy = false }
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(L.t("Sign in with Google")) }
            } else {
                Text("Signed in as $current", style = MaterialTheme.typography.bodyMedium)
                val f = found
                if (f != null) {
                    Text("A backup from ${prettyName(f)} already exists in this Google account. What do you want to do?", style = MaterialTheme.typography.bodySmall)
                    Button(enabled = !busy, modifier = Modifier.fillMaxWidth(), onClick = {
                        scope.launch {
                            withToken { tok ->
                                msg = GoogleDrive.restoreNewest(context, tok)
                                found = null
                                GoogleAccount.setAuto(context, true); auto = true
                            }
                        }
                    }) { Text(L.t("Restore that backup on this phone")) }
                    OutlinedButton(enabled = !busy, modifier = Modifier.fillMaxWidth(), onClick = {
                        scope.launch { withToken { tok -> found = null; enableAutoAndBackup(tok) } }
                    }) { Text(L.t("Keep this phone's data and back it up")) }
                } else {
                    if (last > 0L) Text("Last backup: " + SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault()).format(Date(last)), style = MaterialTheme.typography.bodySmall)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(L.t("Back up automatically every day"), Modifier.weight(1f))
                        Switch(checked = auto, onCheckedChange = { on -> GoogleAccount.setAuto(context, on); auto = on })
                    }
                    Button(enabled = !busy, modifier = Modifier.fillMaxWidth(), onClick = {
                        scope.launch { withToken { tok -> msg = GoogleDrive.backupNow(context, tok); last = GoogleAccount.lastBackup(context) } }
                    }) { Text("Back up now") }
                    OutlinedButton(enabled = !busy, modifier = Modifier.fillMaxWidth(), onClick = {
                        if (!confirmRestore) {
                            confirmRestore = true
                            msg = "Tap again to restore the newest Google Drive backup. This replaces the data on this phone."
                        } else {
                            confirmRestore = false
                            scope.launch { withToken { tok -> msg = GoogleDrive.restoreNewest(context, tok) } }
                        }
                    }) { Text(if (confirmRestore) "Confirm restore" else "Restore newest backup") }
                }
                OutlinedButton(enabled = !busy, modifier = Modifier.fillMaxWidth(), onClick = {
                    scope.launch {
                        runCatching { CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest()) }
                        GoogleAccount.signOut(context)
                        email = null; auto = false; found = null; last = 0L; msg = "Signed out. Your Drive backups stay in your account."
                    }
                }) { Text(L.t("Sign out")) }
            }
            if (msg.isNotBlank()) Text(msg, style = MaterialTheme.typography.bodySmall)
        }
    }
}
