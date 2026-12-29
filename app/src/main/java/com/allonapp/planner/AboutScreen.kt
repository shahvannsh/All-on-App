package com.allonapp.planner

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private data class Credit(val name: String, val what: String, val license: String, val url: String)

private val credits = listOf(
    Credit("Google Weather", "Weather data for the wake-up alarm briefing (Google Maps Platform Weather API)", "Google Maps Platform terms", "https://developers.google.com/maps/documentation/weather"),
    Credit("Open-Meteo.com", "Weather data when the Google weather key is not set (development builds)", "CC BY 4.0", "https://open-meteo.com/"),
    Credit("Wikipedia", "Article summaries in the Fact Checker (text from Wikipedia contributors)", "CC BY-SA 4.0", "https://creativecommons.org/licenses/by-sa/4.0/"),
    Credit("Poppins font", "Copyright 2014-2019 Indian Type Foundry", "SIL Open Font License 1.1", "https://openfontlicense.org/"),
    Credit("Material icons", "Google", "Apache License 2.0", "https://www.apache.org/licenses/LICENSE-2.0"),
    Credit("Jetpack Compose, Material 3, Navigation, Room, WorkManager, Health Connect client, Kotlin", "Google and JetBrains", "Apache License 2.0", "https://www.apache.org/licenses/LICENSE-2.0"),
    Credit("Google Mobile Ads and User Messaging Platform", "Ads and consent", "Google terms", "https://developers.google.com/admob/terms")
)

@Composable
fun AboutScreen() {
    val context = LocalContext.current
    var showOfl by remember { mutableStateOf(false) }
    var showApache by remember { mutableStateOf(false) }

    fun raw(id: Int): String = runCatching { context.resources.openRawResource(id).bufferedReader().use { it.readText() } }.getOrDefault("License text unavailable.")

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(L.t("About and licenses"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Version " + BuildConfig.VERSION_NAME, style = MaterialTheme.typography.bodyMedium)
        Text(L.t("All on App is built with the open data and software below. Thank you to everyone who makes them available."),
            style = MaterialTheme.typography.bodySmall
        )
        credits.forEach { c ->
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(c.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(c.what, style = MaterialTheme.typography.bodySmall)
                    Text(c.license, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    OutlinedButton(onClick = { openUrl(context, c.url) }) { Text(L.t("Open link")) }
                }
            }
        }
        OutlinedButton(onClick = { showOfl = !showOfl }, modifier = Modifier.fillMaxWidth()) {
            Text(if (showOfl) "Hide Poppins license text" else "Show Poppins license text")
        }
        if (showOfl) Text(raw(R.raw.license_ofl), style = MaterialTheme.typography.bodySmall)
        Text(L.t("Spotify is a trademark of Spotify AB. All on App is not affiliated with or endorsed by Spotify. Music plays in the Spotify app and needs your own Spotify account."),
            style = MaterialTheme.typography.bodySmall
        )
        OutlinedButton(onClick = { showApache = !showApache }, modifier = Modifier.fillMaxWidth()) {
            Text(if (showApache) "Hide Apache 2.0 license text" else "Show Apache 2.0 license text")
        }
        if (showApache) Text(raw(R.raw.license_apache2), style = MaterialTheme.typography.bodySmall)
    }
}
