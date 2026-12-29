package com.allonapp.planner

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HabitUi(
    val habit: Habit,
    val doneToday: Boolean,
    val streak: Int,
    val best: Int,
    val atRisk: Boolean = false,
    val scheduledToday: Boolean = true
)

class HabitViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = AppDatabase.get(app).habitDao()
    private val ctx get() = getApplication<Application>()

    val habits: StateFlow<List<HabitUi>> = combine(dao.habits(), dao.logs()) { hs, logs ->
        val today = todayEpochDay()
        val byHabit = logs.groupBy({ it.habitId }, { it.day })
        hs.map { h ->
            val days = byHabit[h.id]?.toSet() ?: emptySet()
            HabitUi(
                h, today in days,
                currentStreakScheduled(days, today, h.scheduleMask),
                bestStreakScheduled(days, h.scheduleMask, today),
                atRisk = habitAtRisk(days, today, h.scheduleMask),
                scheduledToday = isScheduled(h.scheduleMask, today)
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dayCounts: StateFlow<Map<Long, Int>> = dao.logs()
        .map { l -> l.groupingBy { it.day }.eachCount() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    fun add(name: String) {
        if (name.isBlank()) return
        val t = HabitTarget.parse(name)
        viewModelScope.launch { dao.insertHabit(Habit(name = name.trim(), targetAmount = t?.target ?: 0, unit = t?.unit ?: "")) }
    }

    fun toggleToday(ui: HabitUi) {
        viewModelScope.launch {
            val today = todayEpochDay()
            if (ui.doneToday) {
                dao.deleteLog(ui.habit.id, today)
                if (ui.habit.targetAmount > 0) HabitProgress.set(ctx, ui.habit.id, 0)
            } else {
                dao.insertLog(HabitLog(habitId = ui.habit.id, day = today))
                if (ui.habit.targetAmount > 0) HabitProgress.set(ctx, ui.habit.id, ui.habit.targetAmount)
            }
        }
    }

    fun addProgress(habit: Habit, delta: Int) {
        if (habit.targetAmount <= 0) return
        viewModelScope.launch {
            val next = (HabitProgress.get(ctx, habit.id) + delta).coerceAtLeast(0)
            HabitProgress.set(ctx, habit.id, next)
            val today = todayEpochDay()
            if (next >= habit.targetAmount) dao.insertLog(HabitLog(habitId = habit.id, day = today))
            else dao.deleteLog(habit.id, today)
        }
    }

    fun setSchedule(habit: Habit, mask: Int) {
        if (mask and 127 == 0) return
        viewModelScope.launch { dao.updateHabit(habit.copy(scheduleMask = mask)) }
    }

    fun freeze(ui: HabitUi) {
        if (UserProfile.freezesLeft(ctx) <= 0) return
        viewModelScope.launch {
            dao.insertLog(HabitLog(habitId = ui.habit.id, day = todayEpochDay() - 1))
            UserProfile.useFreeze(ctx)
        }
    }

    fun setReminder(habit: Habit, hour: Int, minute: Int) {
        viewModelScope.launch {
            dao.updateHabit(habit.copy(reminderHour = hour, reminderMinute = minute))
            HabitReminderScheduler.schedule(ctx, habit.id, habit.name, hour, minute)
        }
    }

    fun clearReminder(habit: Habit) {
        viewModelScope.launch {
            dao.updateHabit(habit.copy(reminderHour = null, reminderMinute = null))
            HabitReminderScheduler.cancel(ctx, habit.id, habit.name)
        }
    }

    fun remove(ui: HabitUi) {
        viewModelScope.launch {
            dao.deleteLogsFor(ui.habit.id)
            dao.deleteHabit(ui.habit)
            if (ui.habit.reminderHour != null) {
                HabitReminderScheduler.cancel(ctx, ui.habit.id, ui.habit.name)
            }
        }
    }
}
