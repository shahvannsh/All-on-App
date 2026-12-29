package com.allonapp.planner

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class WorkoutViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = AppDatabase.get(app).workoutDao()

    val entries: StateFlow<List<WorkoutEntry>> = dao.getAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _lastForExercise = MutableStateFlow<WorkoutEntry?>(null)
    val lastForExercise: StateFlow<WorkoutEntry?> = _lastForExercise

    private val _justLoggedPr = MutableStateFlow(false)
    val justLoggedPr: StateFlow<Boolean> = _justLoggedPr

    /** Call as the exercise name field changes, so "last time" can be shown live. */
    fun lookupLast(exercise: String) {
        if (exercise.isBlank()) {
            _lastForExercise.value = null
            return
        }
        viewModelScope.launch {
            _lastForExercise.value = dao.lastFor(exercise.trim())
        }
    }

    fun add(
        exercise: String, sets: Int, reps: Int, weightKg: Double,
        durationMin: Int = 0, distanceKm: Double = 0.0, note: String = "",
        whenMs: Long = System.currentTimeMillis()
    ) {
        if (exercise.isBlank() || (durationMin <= 0 && (sets <= 0 || reps <= 0))) return
        viewModelScope.launch {
            val isPr = entries.value
                .filter { it.exercise.equals(exercise.trim(), ignoreCase = true) }
                .maxOfOrNull { it.weightKg } ?.let { weightKg > it } ?: (weightKg > 0)
            dao.insert(
                WorkoutEntry(
                    exercise = exercise.trim(),
                    sets = sets,
                    reps = reps,
                    weightKg = weightKg,
                    createdAt = whenMs,
                    durationMin = durationMin,
                    distanceKm = distanceKm,
                    note = note
                )
            )
            _justLoggedPr.value = isPr && weightKg > 0
            PlanApplier.completeTodayWorkoutTodo(getApplication<Application>())
        }
    }

    fun clearPrFlag() {
        _justLoggedPr.value = false
    }

    fun update(entry: WorkoutEntry, exercise: String, sets: Int, reps: Int, weightKg: Double) {
        if (exercise.isBlank() || (entry.durationMin <= 0 && (sets <= 0 || reps <= 0))) return
        viewModelScope.launch {
            dao.update(entry.copy(exercise = exercise.trim(), sets = sets, reps = reps, weightKg = weightKg))
        }
    }

    fun remove(entry: WorkoutEntry) {
        viewModelScope.launch { dao.delete(entry) }
    }

    /** Personal record = heaviest weight ever logged for this exercise. */
    fun personalRecord(exercise: String): Double =
        entries.value.filter { it.exercise.equals(exercise, ignoreCase = true) }
            .maxOfOrNull { it.weightKg } ?: 0.0
}
