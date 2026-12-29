package com.allonapp.planner

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

class AlarmViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = AppDatabase.get(app).reverseAlarmDao()
    private val ctx get() = getApplication<Application>()

    val alarms: StateFlow<List<ReverseAlarm>> = dao.getAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _geocoding = MutableStateFlow(false)
    val geocoding: StateFlow<Boolean> = _geocoding
    private val _checking = MutableStateFlow<Int?>(null) // alarm id currently checking
    val checking: StateFlow<Int?> = _checking
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    fun addAlarm() {
        viewModelScope.launch {
            dao.insert(ReverseAlarm(label = "New alarm", enabled = false))
        }
    }

    fun delete(alarm: ReverseAlarm) {
        viewModelScope.launch {
            AlarmScheduler.cancel(ctx, alarm)
            dao.delete(alarm)
            refreshWorkerSchedule()
            alarm.customSoundPath?.let { runCatching { File(it).delete() } }
        }
    }

    fun setLabel(alarm: ReverseAlarm, label: String) {
        viewModelScope.launch { dao.update(alarm.copy(label = label)) }
    }

    fun setEnabled(alarm: ReverseAlarm, enabled: Boolean) {
        viewModelScope.launch {
            dao.update(alarm.copy(enabled = enabled))
            if (enabled) AlarmScheduler.scheduleAt(ctx, alarm, alarm.wakeHour, alarm.wakeMinute)
            else AlarmScheduler.cancel(ctx, alarm)
            refreshWorkerSchedule()
        }
    }

    fun setCity(alarm: ReverseAlarm, city: String) {
        viewModelScope.launch {
            _geocoding.value = true
            _error.value = null
            WeatherApi.geocode(city).onSuccess { geo ->
                dao.update(alarm.copy(cityName = geo.name, lat = geo.lat, lon = geo.lon))
            }.onFailure {
                _error.value = it.message ?: "Could not find that city"
            }
            _geocoding.value = false
        }
    }

    fun setWakeTime(alarm: ReverseAlarm, hour: Int, minute: Int) {
        viewModelScope.launch {
            val updated = alarm.copy(wakeHour = hour, wakeMinute = minute)
            dao.update(updated)
            if (updated.enabled) AlarmScheduler.scheduleAt(ctx, updated, hour, minute)
        }
    }

    fun setSoundDefault(alarm: ReverseAlarm) {
        viewModelScope.launch {
            alarm.customSoundPath?.let { runCatching { File(it).delete() } }
            dao.update(alarm.copy(soundType = AlarmSoundType.DEFAULT.name, customSoundPath = null))
        }
    }

    fun setSoundCustom(alarm: ReverseAlarm, uri: Uri) {
        viewModelScope.launch {
            val dir = File(ctx.filesDir, "alarm_sounds").apply { mkdirs() }
            val dest = File(dir, "alarm_${alarm.id}.audio")
            try {
                ctx.contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { output -> input.copyTo(output) }
                }
                dao.update(
                    alarm.copy(
                        soundType = AlarmSoundType.CUSTOM.name,
                        customSoundPath = dest.absolutePath
                    )
                )
            } catch (e: Exception) {
                _error.value = "Could not use that audio file."
            }
        }
    }

    fun setMathDismiss(alarm: ReverseAlarm, enabled: Boolean) {
        viewModelScope.launch { dao.update(alarm.copy(requireMathDismiss = enabled)) }
    }

    fun checkNow(alarm: ReverseAlarm) {
        if (alarm.lat == 0.0 && alarm.lon == 0.0) {
            _error.value = "Set a city first."
            return
        }
        viewModelScope.launch {
            _checking.value = alarm.id
            _error.value = null
            WeatherApi.forecastForHour(alarm.lat, alarm.lon, alarm.wakeHour).onSuccess { forecast ->
                val (hour, minute) = decideWakeTime(alarm, forecast)
                if (alarm.enabled) AlarmScheduler.scheduleAt(ctx, alarm, hour, minute)
                val summary = if (hour != alarm.wakeHour || minute != alarm.wakeMinute) {
                    "Would move earlier to %02d:%02d - %s (%d%% rain)".format(
                        hour, minute, forecast.description, forecast.precipProbPercent
                    )
                } else {
                    "Stays at %02d:%02d - %s (%d%% rain)".format(
                        hour, minute, forecast.description, forecast.precipProbPercent
                    )
                }
                dao.update(alarm.copy(lastCheckSummary = summary))
            }.onFailure {
                _error.value = it.message ?: "Could not fetch forecast"
            }
            _checking.value = null
        }
    }

    private suspend fun refreshWorkerSchedule() {
        if (dao.getEnabled().isNotEmpty()) AlarmWorker.schedule(ctx) else AlarmWorker.cancel(ctx)
    }
}
