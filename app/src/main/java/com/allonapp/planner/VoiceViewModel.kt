package com.allonapp.planner

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class VoiceHistoryItem(val heard: String, val result: String)

class VoiceViewModel(app: Application) : AndroidViewModel(app) {
    private val db = AppDatabase.get(app)

    private val _history = MutableStateFlow<List<VoiceHistoryItem>>(emptyList())
    val history: StateFlow<List<VoiceHistoryItem>> = _history

    /** Emits the route to jump to right after a command is carried out, so
     * the person immediately sees the tab where it landed. */
    private val _navigateTo = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val navigateTo: SharedFlow<String> = _navigateTo

    fun handleRecognizedText(text: String) {
        if (text.isBlank()) return
        val action = parseVoiceCommand(text)
        viewModelScope.launch {
            when (action) {
                is VoiceAction.AddTodo -> {
                    val parsed = QuickDate.parse(action.title)
                    val newId = db.todoDao().insert(Todo(title = parsed.title, reminderAt = parsed.at)).toInt()
                    if (parsed.at != null) TodoReminderScheduler.schedule(getApplication<Application>(), newId, parsed.title, parsed.at)
                    _navigateTo.tryEmit("todo")
                }

                is VoiceAction.AddHabit -> {
                    val t = HabitTarget.parse(action.name)
                    db.habitDao().insertHabit(Habit(name = action.name, targetAmount = t?.target ?: 0, unit = t?.unit ?: ""))
                    _navigateTo.tryEmit("habits")
                }

                is VoiceAction.CompleteHabit -> {
                    val habit = db.habitDao().habitByNameLike(action.name)
                    if (habit != null) {
                        db.habitDao().insertLog(HabitLog(habitId = habit.id, day = todayEpochDay()))
                        if (habit.targetAmount > 0) HabitProgress.set(getApplication<Application>(), habit.id, habit.targetAmount)
                    }
                    _navigateTo.tryEmit("habits")
                }

                is VoiceAction.LogWorkout -> {
                    db.workoutDao().insert(
                        WorkoutEntry(
                            exercise = action.exercise,
                            sets = action.sets,
                            reps = action.reps,
                            weightKg = action.weightKg
                        )
                    )
                    PlanApplier.completeTodayWorkoutTodo(getApplication<Application>())
                    RestTimer.start(UserProfile.getRestSeconds(getApplication<Application>()))
                    _navigateTo.tryEmit("workout")
                }

                is VoiceAction.StartRest -> {
                    RestTimer.start(action.seconds)
                    _navigateTo.tryEmit("workout")
                }

                is VoiceAction.AskFact -> {
                    db.chatDao().insert(ChatMessage(role = "user", content = action.question))
                    val hist = db.chatDao().recent(NvidiaClient.MAX_HISTORY_MESSAGES).reversed()
                    val result = askFact(getApplication<Application>(), hist, action.question)
                    result.onSuccess { answer ->
                        db.chatDao().insert(ChatMessage(role = "assistant", content = answer))
                    }
                    val resultText = result.fold(
                        onSuccess = { "Asked Fact Checker - see that tab for the answer" },
                        onFailure = { "Fact Checker error: ${it.message}" }
                    )
                    _history.value = listOf(VoiceHistoryItem(text, resultText)) + _history.value
                    _navigateTo.tryEmit("facts")
                    return@launch
                }
            }
            val resultText = if (action is VoiceAction.CompleteHabit &&
                db.habitDao().habitByNameLike(action.name) == null
            ) {
                "No habit named \"${action.name}\" found - say \"add habit ${action.name}\" first"
            } else {
                describeAction(action)
            }
            _history.value = listOf(VoiceHistoryItem(text, resultText)) + _history.value
            Speaker.speak(getApplication<Application>(), resultText)
        }
    }
}
