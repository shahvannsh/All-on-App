package com.allonapp.planner

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FactCheckerViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = AppDatabase.get(app).chatDao()
    private val ctx get() = getApplication<Application>()

    val messages: StateFlow<List<ChatMessage>> = dao.getAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _settings = MutableStateFlow(FactSettingsStore.get(ctx))
    val settings: StateFlow<FactSettings> = _settings

    private val _sending = MutableStateFlow(false)
    val sending: StateFlow<Boolean> = _sending

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    fun setProvider(provider: FactProviderType) {
        FactSettingsStore.setProvider(ctx, provider)
        _settings.value = FactSettingsStore.get(ctx)
    }

    fun saveNvidia(key: String, model: String) {
        FactSettingsStore.setNvidia(ctx, key, model)
        _settings.value = FactSettingsStore.get(ctx)
    }

    fun clear() {
        viewModelScope.launch { dao.clear() }
    }

    fun ask(text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            _error.value = null
            _sending.value = true
            dao.insert(ChatMessage(role = "user", content = text))
            val history = dao.recent(NvidiaClient.MAX_HISTORY_MESSAGES).reversed()
            askFact(ctx, history, text)
                .onSuccess { answer -> dao.insert(ChatMessage(role = "assistant", content = answer)) }
                .onFailure { e -> _error.value = e.message ?: "Something went wrong." }
            _sending.value = false
        }
    }
}
