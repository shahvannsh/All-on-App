package com.allonapp.planner

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import java.util.TimeZone

@Entity(tableName = "habits")
data class Habit(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
    val reminderHour: Int? = null,
    val reminderMinute: Int? = null,
    @ColumnInfo(defaultValue = "127") val scheduleMask: Int = 127,
    @ColumnInfo(defaultValue = "0") val targetAmount: Int = 0,
    @ColumnInfo(defaultValue = "''") val unit: String = ""
)

@Entity(
    tableName = "habit_logs",
    indices = [Index(value = ["habitId", "day"], unique = true)]
)
data class HabitLog(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val habitId: Int,
    val day: Long
)

@Dao
interface HabitDao {
    @Query("SELECT * FROM habits ORDER BY createdAt ASC")
    fun habits(): Flow<List<Habit>>

    @Query("SELECT * FROM habit_logs")
    fun logs(): Flow<List<HabitLog>>

    @Insert
    suspend fun insertHabit(habit: Habit): Long

    @Update
    suspend fun updateHabit(habit: Habit)

    @Delete
    suspend fun deleteHabit(habit: Habit)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLog(log: HabitLog)

    @Query("DELETE FROM habit_logs WHERE habitId = :habitId AND day = :day")
    suspend fun deleteLog(habitId: Int, day: Long)

    @Query("DELETE FROM habit_logs WHERE habitId = :habitId")
    suspend fun deleteLogsFor(habitId: Int)

    @Query("DELETE FROM habits")
    suspend fun clearHabits()

    @Query("DELETE FROM habit_logs")
    suspend fun clearLogs()

    @Query("SELECT * FROM habits WHERE name LIKE '%' || :name || '%' LIMIT 1")
    suspend fun habitByNameLike(name: String): Habit?
}

fun todayEpochDay(): Long {
    val now = System.currentTimeMillis()
    return (now + TimeZone.getDefault().getOffset(now)) / 86_400_000L
}

fun currentStreak(days: Set<Long>, today: Long): Int {
    var d = if (today in days) today else today - 1
    var count = 0
    while (d in days) {
        count++
        d--
    }
    return count
}

fun bestStreak(days: Set<Long>): Int {
    var best = 0
    var run = 0
    var prev = Long.MIN_VALUE
    for (d in days.sorted()) {
        run = if (d == prev + 1) run + 1 else 1
        if (run > best) best = run
        prev = d
    }
    return best
}

/** scheduleMask: bit 0 = Sunday ... bit 6 = Saturday (127 = every day). */
fun isScheduled(mask: Int, epochDay: Long): Boolean {
    val dow = ((epochDay + 4) % 7).toInt()   // epoch day 0 was a Thursday
    return (mask shr dow) and 1 == 1
}

private fun latestScheduledOnOrBefore(mask: Int, from: Long): Long? {
    var d = from
    repeat(7) { if (isScheduled(mask, d)) return d; d-- }
    return null
}

fun currentStreakScheduled(days: Set<Long>, today: Long, mask: Int): Int {
    if (mask and 127 == 0) return 0
    var d = today
    if (isScheduled(mask, today) && today !in days) d = today - 1
    var count = 0
    var guard = 0
    while (guard++ < 4000) {
        if (!isScheduled(mask, d)) { d--; continue }
        if (d in days) { count++; d-- } else break
    }
    return count
}

fun bestStreakScheduled(days: Set<Long>, mask: Int, today: Long): Int {
    if (days.isEmpty() || mask and 127 == 0) return 0
    var best = 0
    var run = 0
    var d = days.min()
    while (d <= today) {
        if (isScheduled(mask, d)) {
            if (d in days) { run++; if (run > best) best = run } else run = 0
        } else if (d in days) { run++; if (run > best) best = run }
        d++
    }
    return best
}

/** Yesterday was a scheduled day that was missed, right after a completed scheduled day. */
fun habitAtRisk(days: Set<Long>, today: Long, mask: Int): Boolean {
    val y = today - 1
    if (!isScheduled(mask, y) || y in days) return false
    val prev = latestScheduledOnOrBefore(mask, y - 1) ?: return false
    return prev in days
}
