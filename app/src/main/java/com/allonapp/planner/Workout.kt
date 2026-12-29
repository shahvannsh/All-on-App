package com.allonapp.planner

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "workout_entries")
data class WorkoutEntry(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val exercise: String,
    val sets: Int,
    val reps: Int,
    val weightKg: Double,
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "0") val durationMin: Int = 0,
    @ColumnInfo(defaultValue = "0") val distanceKm: Double = 0.0,
    @ColumnInfo(defaultValue = "''") val note: String = ""
)

@Dao
interface WorkoutDao {
    @Query("SELECT * FROM workout_entries ORDER BY createdAt DESC")
    fun getAll(): Flow<List<WorkoutEntry>>

    @Insert
    suspend fun insert(entry: WorkoutEntry)

    @Update
    suspend fun update(entry: WorkoutEntry)

    @Delete
    suspend fun delete(entry: WorkoutEntry)

    @Query("DELETE FROM workout_entries")
    suspend fun clear()

    @Query("SELECT * FROM workout_entries WHERE exercise = :exercise ORDER BY createdAt DESC LIMIT 1")
    suspend fun lastFor(exercise: String): WorkoutEntry?
}

/**
 * Rough calorie estimate - not medically precise. Uses a standard MET
 * (Metabolic Equivalent of Task) formula for resistance training:
 *   kcal/min = MET x 3.5 x bodyweight(kg) / 200
 * Duration is approximated as 1.5 minutes per set (work + rest), since we
 * don't track actual elapsed time.
 */
/** Rough calories for a timed/cardio entry: MET picked from the exercise name. */
fun estimateCardioCalories(name: String, minutes: Int, bodyWeightKg: Double): Double {
    val n = name.lowercase()
    val met = when {
        "run" in n || "jog" in n -> 9.8
        "walk" in n -> 3.5
        "cycl" in n || "bike" in n -> 7.5
        "swim" in n -> 7.0
        "yoga" in n -> 3.0
        "skip" in n || "rope" in n -> 11.0
        "hiit" in n -> 8.0
        else -> 6.0
    }
    return met * 3.5 * bodyWeightKg / 200.0 * minutes
}

fun estimateCalories(sets: Int, bodyWeightKg: Double, met: Double = 6.0): Double {
    val durationMin = sets * 1.5
    return (met * 3.5 * bodyWeightKg / 200.0) * durationMin
}

/** Simple, non-personalized rep-range guidance, shown as a label only. */
fun repRangeLabel(reps: Int): String = when {
    reps <= 5 -> "Strength range (1-5)"
    reps <= 12 -> "Hypertrophy range (6-12)"
    else -> "Endurance range (13+)"
}
