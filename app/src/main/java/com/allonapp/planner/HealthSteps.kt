package com.allonapp.planner

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.flow.first
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Optional, read-only link to Health Connect, which Samsung Health, Google Fit, Fitbit, Garmin and others
 * write into. All Health Connect API use lives in this file, so removing the feature means deleting this file
 * and its few call sites. Health data is never uploaded and never used for ads. */
object HealthSteps {
    val STEPS: String = HealthPermission.getReadPermission(StepsRecord::class)
    val CALORIES: String = HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class)
    val SLEEP: String = HealthPermission.getReadPermission(SleepSessionRecord::class)
    val WEIGHT: String = HealthPermission.getReadPermission(WeightRecord::class)
    val ALL: Set<String> = setOf(STEPS, CALORIES, SLEEP, WEIGHT)

    /** Kept for older call sites. */
    val PERMISSION: String get() = STEPS

    fun available(context: Context): Boolean =
        runCatching { HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE }.getOrDefault(false)

    fun permissionContract() = PermissionController.createRequestPermissionResultContract()

    suspend fun grantedSet(context: Context): Set<String> = runCatching {
        if (!available(context)) emptySet() else HealthConnectClient.getOrCreate(context).permissionController.getGrantedPermissions()
    }.getOrDefault(emptySet())

    suspend fun granted(context: Context): Boolean = STEPS in grantedSet(context)

    fun settingsIntent(): Intent = Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS)

    fun installIntent(): Intent = Intent(
        Intent.ACTION_VIEW,
        Uri.parse("https://play.google.com/store/apps/details?id=com.google.android.apps.healthdata")
    )

    private fun startOfToday(): Instant = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant()

    suspend fun today(context: Context): Long? = runCatching {
        val client = HealthConnectClient.getOrCreate(context)
        val res = client.aggregate(AggregateRequest(setOf(StepsRecord.COUNT_TOTAL), TimeRangeFilter.between(startOfToday(), Instant.now())))
        res[StepsRecord.COUNT_TOTAL]
    }.getOrNull()

    suspend fun activeKcalToday(context: Context): Int? = runCatching {
        val client = HealthConnectClient.getOrCreate(context)
        val res = client.aggregate(
            AggregateRequest(setOf(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL), TimeRangeFilter.between(startOfToday(), Instant.now()))
        )
        res[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]?.inKilocalories?.toInt()
    }.getOrNull()

    /** Sleep recorded since 6 pm yesterday, in minutes. */
    suspend fun sleepMinutes(context: Context): Long? = runCatching {
        val client = HealthConnectClient.getOrCreate(context)
        val from = LocalDate.now().minusDays(1).atTime(18, 0).atZone(ZoneId.systemDefault()).toInstant()
        val res = client.aggregate(AggregateRequest(setOf(SleepSessionRecord.SLEEP_DURATION_TOTAL), TimeRangeFilter.between(from, Instant.now())))
        res[SleepSessionRecord.SLEEP_DURATION_TOTAL]?.toMinutes()?.takeIf { it > 0 }
    }.getOrNull()

    /** Average sleep per night (minutes) over the last 7 days, counting only nights that have data. */
    suspend fun sleepWeekAvgMinutes(context: Context): Int? = runCatching {
        val client = HealthConnectClient.getOrCreate(context)
        val now = Instant.now()
        val res = client.readRecords(
            ReadRecordsRequest(
                recordType = SleepSessionRecord::class,
                timeRangeFilter = TimeRangeFilter.between(now.minus(Duration.ofDays(7)), now),
                pageSize = 200
            )
        )
        val zone = ZoneId.systemDefault()
        val perNight = res.records.groupBy { it.endTime.atZone(zone).toLocalDate() }
            .map { (_, list) -> list.sumOf { Duration.between(it.startTime, it.endTime).toMinutes() } }
            .filter { it > 0 }
        if (perNight.isEmpty()) null else perNight.average().toInt()
    }.getOrNull()

    /** Latest weight (kg) recorded in the last 2 days, or null. */
    suspend fun recentWeightKg(context: Context): Double? = runCatching {
        val client = HealthConnectClient.getOrCreate(context)
        val now = Instant.now()
        val res = client.readRecords(
            ReadRecordsRequest(
                recordType = WeightRecord::class,
                timeRangeFilter = TimeRangeFilter.between(now.minus(Duration.ofDays(2)), now),
                ascendingOrder = false,
                pageSize = 1
            )
        )
        res.records.firstOrNull()?.weight?.inKilograms
    }.getOrNull()

    /** Copies today's steps into the first habit whose unit is "steps" and logs it as done at the target. */
    suspend fun syncWalkHabit(context: Context, steps: Long) {
        val db = AppDatabase.get(context.applicationContext)
        val habit = db.habitDao().habits().first().firstOrNull { it.unit == "steps" && it.targetAmount > 0 } ?: return
        HabitProgress.set(context, habit.id, steps.toInt())
        if (steps >= habit.targetAmount) db.habitDao().insertLog(HabitLog(habitId = habit.id, day = todayEpochDay()))
    }
}

data class HealthToday(val steps: Long?, val kcal: Int?, val sleepMin: Long?)
