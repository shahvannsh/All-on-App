package com.allonapp.planner

import android.content.Context

enum class FactProviderType { WIKIPEDIA, NVIDIA }

data class FactSettings(
    val provider: FactProviderType,
    val nvidiaKey: String,
    val nvidiaModel: String
)

object FactSettingsStore {
    private const val NAME = "autopilot_prefs"
    private fun p(context: Context) = context.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    fun get(context: Context): FactSettings {
        val pr = p(context)
        val legacy = pr.getString("nvidia_api_key", null)
        if (!legacy.isNullOrBlank()) {
            SecretStore.put(context, "nvidia_api_key", legacy)
            pr.edit().remove("nvidia_api_key").apply()
        }
        val providerName = pr.getString("fact_provider", FactProviderType.WIKIPEDIA.name)
            ?: FactProviderType.WIKIPEDIA.name
        return FactSettings(
            provider = runCatching { FactProviderType.valueOf(providerName) }
                .getOrDefault(FactProviderType.WIKIPEDIA),
            nvidiaKey = SecretStore.get(context, "nvidia_api_key"),
            nvidiaModel = pr.getString("nvidia_model", "nvidia/nemotron-3-ultra-550b-a55b")
                ?: "nvidia/nemotron-3-ultra-550b-a55b"
        )
    }

    fun setProvider(context: Context, provider: FactProviderType) {
        p(context).edit().putString("fact_provider", provider.name).apply()
    }

    fun setNvidia(context: Context, key: String, model: String) {
        SecretStore.put(context, "nvidia_api_key", key.trim())
        p(context).edit().remove("nvidia_api_key").putString("nvidia_model", model).apply()
    }
}

/** Single entry point both FactCheckerViewModel and VoiceViewModel call
 * through - keeps "which backend, is it ready, what's the answer" in one place. */
suspend fun askFact(context: Context, history: List<ChatMessage>, text: String): Result<String> {
    val settings = FactSettingsStore.get(context)
    return when (settings.provider) {
        FactProviderType.WIKIPEDIA -> FactCheckerClient.lookup(text)
        FactProviderType.NVIDIA -> {
            if (settings.nvidiaKey.isBlank()) {
                return Result.failure(Exception("Set your NVIDIA API key in Fact Checker settings first."))
            }
            NvidiaClient.send(settings.nvidiaKey, settings.nvidiaModel, history, text).map { it.text }
        }
    }
}
