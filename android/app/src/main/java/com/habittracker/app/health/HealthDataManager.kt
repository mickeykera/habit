package com.habittracker.app.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

data class HealthMetricsSnapshot(
    val isAvailable: Boolean = false,
    val hasPermission: Boolean = false,
    val statusMessage: String = "Connect Health to sync moods & stress metrics.",
    val todayStressAverage: Int? = null,
    val yesterdayStressAverage: Int? = null,
    val restingHeartRateBpm: Int? = null,
    val hrvTrendPoints: List<Pair<LocalDate, Double>> = emptyList(),
    val stressCalendarByDate: Map<LocalDate, Int> = emptyMap(),
    val syncedMoodsByDate: Map<LocalDate, String> = emptyMap()
)

object HealthDataManager {
    val permissions: Set<String> = setOf(
        HealthPermission.getReadPermission(HeartRateRecord::class),
        HealthPermission.getReadPermission(RestingHeartRateRecord::class),
        HealthPermission.getReadPermission(HeartRateVariabilityRmssdRecord::class),
        HealthPermission.getReadPermission(SleepSessionRecord::class)
    )

    fun isAvailable(context: Context): Boolean {
        return try {
            HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun hasPermissions(context: Context): Boolean = withContext(Dispatchers.IO) {
        if (!isAvailable(context)) return@withContext false
        return@withContext try {
            val client = HealthConnectClient.getOrCreate(context)
            val granted = client.permissionController.getGrantedPermissions()
            granted.containsAll(permissions)
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun fetchMetrics(context: Context): HealthMetricsSnapshot = withContext(Dispatchers.IO) {
        if (!isAvailable(context)) {
            return@withContext HealthMetricsSnapshot(
                isAvailable = false,
                hasPermission = false,
                statusMessage = "Health Connect is not available on this device."
            )
        }

        val client = try {
            HealthConnectClient.getOrCreate(context)
        } catch (_: Throwable) {
            return@withContext HealthMetricsSnapshot(
                isAvailable = false,
                hasPermission = false,
                statusMessage = "Could not initialize Health Connect."
            )
        }

        val granted = try {
            client.permissionController.getGrantedPermissions()
        } catch (_: Throwable) {
            emptySet()
        }

        if (!granted.containsAll(permissions)) {
            return@withContext HealthMetricsSnapshot(
                isAvailable = true,
                hasPermission = false,
                statusMessage = "Tap Connect Health to grant permission for moods & stress metrics."
            )
        }

        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val yesterday = today.minusDays(1)
        val start30d = today.minusDays(29).atStartOfDay(zone).toInstant()
        val nowInstant = Instant.now()

        val hrvByDate = mutableMapOf<LocalDate, MutableList<Double>>()
        val hrByDate = mutableMapOf<LocalDate, MutableList<Long>>()
        var latestRestingHr: Int? = null
        val moodsByDate = mutableMapOf<LocalDate, String>()

        try {
            val hrvResponse = client.readRecords(
                ReadRecordsRequest(
                    recordType = HeartRateVariabilityRmssdRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(start30d, nowInstant)
                )
            )
            for (rec in hrvResponse.records) {
                val d = rec.time.atZone(zone).toLocalDate()
                hrvByDate.getOrPut(d) { mutableListOf() }.add(rec.heartRateVariabilityMillis)
            }
        } catch (_: Throwable) {
        }

        try {
            val rhrResponse = client.readRecords(
                ReadRecordsRequest(
                    recordType = RestingHeartRateRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(start30d, nowInstant)
                )
            )
            latestRestingHr = rhrResponse.records.maxByOrNull { it.time }?.beatsPerMinute?.toInt()
        } catch (_: Throwable) {
        }

        try {
            val hrResponse = client.readRecords(
                ReadRecordsRequest(
                    recordType = HeartRateRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(
                        yesterday.atStartOfDay(zone).toInstant(),
                        nowInstant
                    )
                )
            )
            for (rec in hrResponse.records) {
                for (sample in rec.samples) {
                    val d = sample.time.atZone(zone).toLocalDate()
                    hrByDate.getOrPut(d) { mutableListOf() }.add(sample.beatsPerMinute)
                }
            }
            if (latestRestingHr == null) {
                val allHrs = hrByDate.values.flatten()
                if (allHrs.isNotEmpty()) {
                    latestRestingHr = allHrs.sorted().take(maxOf(1, allHrs.size / 4)).average().roundToInt()
                }
            }
        } catch (_: Throwable) {
        }

        try {
            val sleepResponse = client.readRecords(
                ReadRecordsRequest(
                    recordType = SleepSessionRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(
                        today.minusDays(6).atStartOfDay(zone).toInstant(),
                        nowInstant
                    )
                )
            )
            for (session in sleepResponse.records) {
                val d = session.endTime.atZone(zone).toLocalDate()
                val hours = Duration.between(session.startTime, session.endTime).toMinutes() / 60.0
                val mood = when {
                    hours >= 7.5 -> "😊"
                    hours >= 6.5 -> "🙂"
                    hours >= 5.5 -> "😐"
                    hours >= 4.0 -> "😔"
                    else -> "😴"
                }
                moodsByDate[d] = mood
            }
        } catch (_: Throwable) {
        }

        fun stressFrom(date: LocalDate): Int? {
            val hrvValues = hrvByDate[date]
            if (!hrvValues.isNullOrEmpty()) {
                val avgHrv = hrvValues.average()
                // Higher HRV (RMSSD) corresponds to lower physiological stress
                return (100.0 - (avgHrv.coerceIn(10.0, 95.0) - 10.0) * (80.0 / 85.0)).roundToInt().coerceIn(12, 95)
            }
            val hrs = hrByDate[date]
            if (!hrs.isNullOrEmpty()) {
                val avgHr = hrs.average()
                val base = (latestRestingHr ?: 64).toDouble()
                return (25.0 + ((avgHr - base).coerceAtLeast(0.0) * 1.6)).roundToInt().coerceIn(15, 95)
            }
            return null
        }

        val calendarMap = mutableMapOf<LocalDate, Int>()
        val hrvPoints = mutableListOf<Pair<LocalDate, Double>>()
        for (offset in 0..29) {
            val d = today.minusDays(29L - offset)
            hrvByDate[d]?.takeIf { it.isNotEmpty() }?.let { vals ->
                hrvPoints.add(d to vals.average())
            }
            stressFrom(d)?.let { s ->
                calendarMap[d] = s
                if (!moodsByDate.containsKey(d) && offset >= 23) {
                    moodsByDate[d] = when {
                        s <= 30 -> "😊"
                        s <= 50 -> "🙂"
                        s <= 70 -> "😐"
                        else -> "😔"
                    }
                }
            }
        }

        val todayStress = stressFrom(today)
        val yesterdayStress = stressFrom(yesterday)

        val msg = if (todayStress == null && yesterdayStress == null && latestRestingHr == null && moodsByDate.isEmpty()) {
            "Connected to Health Connect. No recent heart rate, HRV, or sleep entries found yet."
        } else {
            "Synced with Health Connect"
        }

        return@withContext HealthMetricsSnapshot(
            isAvailable = true,
            hasPermission = true,
            statusMessage = msg,
            todayStressAverage = todayStress,
            yesterdayStressAverage = yesterdayStress,
            restingHeartRateBpm = latestRestingHr,
            hrvTrendPoints = hrvPoints,
            stressCalendarByDate = calendarMap,
            syncedMoodsByDate = moodsByDate
        )
    }
}
