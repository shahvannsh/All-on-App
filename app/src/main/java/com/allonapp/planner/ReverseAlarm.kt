package com.allonapp.planner

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

enum class AlarmSoundType { DEFAULT, CUSTOM }

@Entity(tableName = "reverse_alarms")
data class ReverseAlarm(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val label: String,
    val enabled: Boolean = true,
    val cityName: String = "",
    val lat: Double = 0.0,
    val lon: Double = 0.0,
    val wakeHour: Int = 7,
    val wakeMinute: Int = 0,
    val earlyShiftMinutes: Int = 30,
    val rainThresholdPercent: Int = 50,
    val soundType: String = AlarmSoundType.DEFAULT.name,
    val customSoundPath: String? = null,
    val requireMathDismiss: Boolean = false,
    val lastCheckDate: String? = null,
    val lastCheckSummary: String? = null
)

@Dao
interface ReverseAlarmDao {
    @Query("SELECT * FROM reverse_alarms ORDER BY wakeHour ASC, wakeMinute ASC")
    fun getAll(): Flow<List<ReverseAlarm>>

    @Query("SELECT * FROM reverse_alarms WHERE enabled = 1")
    suspend fun getEnabled(): List<ReverseAlarm>

    @Query("SELECT * FROM reverse_alarms WHERE id = :id")
    suspend fun getById(id: Int): ReverseAlarm?

    @Insert
    suspend fun insert(alarm: ReverseAlarm): Long

    @Update
    suspend fun update(alarm: ReverseAlarm)

    @Delete
    suspend fun delete(alarm: ReverseAlarm)
}

/** Pure decision logic, same as before - which time to actually ring at. */
fun decideWakeTime(alarm: ReverseAlarm, forecast: WakeForecast): Pair<Int, Int> {
    val bad = forecast.precipProbPercent >= alarm.rainThresholdPercent
    if (!bad) return alarm.wakeHour to alarm.wakeMinute
    val totalMinutes = (alarm.wakeHour * 60 + alarm.wakeMinute - alarm.earlyShiftMinutes)
        .coerceAtLeast(0)
    return (totalMinutes / 60) to (totalMinutes % 60)
}
