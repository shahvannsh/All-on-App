package com.allonapp.planner

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** First-run notice: plain-language data summary, 18+ confirmation, link to the privacy policy.
 * (Native apps have no cookies; this is the notice-and-consent step. Where the law requires it, the ads
 * consent form from Google's UMP SDK is shown separately.) Bump VERSION to ask everyone again. */
object Consent {
    private const val VERSION = 1
    private fun p(c: Context) = c.getSharedPreferences("autopilot_prefs", Context.MODE_PRIVATE)
    fun accepted(c: Context) = p(c).getInt("consent_version", 0) >= VERSION
    fun accept(c: Context) { p(c).edit().putInt("consent_version", VERSION).putLong("consent_time", System.currentTimeMillis()).apply() }
}

fun openUrl(context: Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

@Composable
fun ConsentGate(content: @Composable () -> Unit) {
    val context = LocalContext.current
    var accepted by remember { mutableStateOf(Consent.accepted(context)) }
    if (accepted) { content(); return }

    var adult by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(L.t("Before you start"), style = MaterialTheme.typography.headlineSmall)
        Text(L.t("Your tasks, habits, workouts and health data stay on this phone. All on App has no account and no server of its own."))
        Text(L.t("When something leaves your phone:"), style = MaterialTheme.typography.titleMedium)
        Text("\u2022 " + L.t("Weather: the city name you type goes to OpenWeather (or Open-Meteo) for the smart alarm."), style = MaterialTheme.typography.bodyMedium)
        Text("\u2022 " + L.t("Fact Checker: your question goes to Wikipedia, or to the AI service whose key you enter."), style = MaterialTheme.typography.bodyMedium)
        Text("\u2022 " + L.t("Voice: Android's speech service handles your microphone audio."), style = MaterialTheme.typography.bodyMedium)
        Text("\u2022 " + L.t("Saathi (optional): if you add an AI key, what you say and a short summary of your day are sent to that AI service."), style = MaterialTheme.typography.bodyMedium)
        Text("\u2022 " + L.t("Ads: the Play Store version shows ads from Google AdMob. You can change your choices in Settings."), style = MaterialTheme.typography.bodyMedium)
        Text(L.t("Permissions are only requested when you use a feature (notifications, microphone, health data)."), style = MaterialTheme.typography.bodySmall)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = adult, onCheckedChange = { adult = it })
            Text(L.t("I am 18 or older and I have read the privacy policy."), modifier = Modifier.weight(1f))
        }
        if (BuildConfig.PRIVACY_URL.isNotBlank()) {
            OutlinedButton(onClick = { openUrl(context, BuildConfig.PRIVACY_URL) }, modifier = Modifier.fillMaxWidth()) { Text(L.t("Read privacy policy")) }
        }
        Button(enabled = adult, onClick = {
            Consent.accept(context)
            accepted = true
            (context as? Activity)?.let { Ads.init(it) }
        }, modifier = Modifier.fillMaxWidth()) { Text(L.t("Agree and continue")) }
        TextButton(onClick = { (context as? Activity)?.finishAffinity() }, modifier = Modifier.fillMaxWidth()) { Text(L.t("Exit")) }
    }
}
