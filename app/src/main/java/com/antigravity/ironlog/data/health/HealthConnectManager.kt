package com.antigravity.ironlog.data.health

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.Period
import java.time.ZoneId
import kotlin.math.max

enum class HealthConnectStatus {
    AVAILABLE_CONNECTED,
    AVAILABLE_NEEDS_PERMISSION,
    UPDATE_REQUIRED,
    UNAVAILABLE
}

data class HealthStepsSnapshot(
    val status: HealthConnectStatus = HealthConnectStatus.UNAVAILABLE,
    val syncedStepsToday: Int? = null,
    val sourceLabel: String = "Manual",
    val samsungHealthInstalled: Boolean = false,
    val samsungHealthRecordsCount: Int = 0,
    val lastSyncedEpochMs: Long? = null,
    val diagnosticMessage: String? = null
)

class HealthConnectManager(private val context: Context) {

    companion object {
        const val SAMSUNG_HEALTH_PACKAGE = "com.sec.android.app.shealth"
    }

    val requiredPermissions: Set<String> = setOf(
        HealthPermission.getReadPermission(StepsRecord::class)
    )

    fun isSamsungHealthInstalled(): Boolean {
        return runCatching {
            context.packageManager.getLaunchIntentForPackage(SAMSUNG_HEALTH_PACKAGE) != null
        }.getOrDefault(false)
    }

    fun getSdkStatus(): Int {
        return runCatching {
            HealthConnectClient.getSdkStatus(context)
        }.getOrDefault(HealthConnectClient.SDK_UNAVAILABLE)
    }

    fun createHealthConnectSettingsIntent(): Intent {
        val action = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            "android.health.connect.action.HEALTH_HOME_SETTINGS"
        } else {
            HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS
        }
        return Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun createSamsungHealthIntent(): Intent? {
        return context.packageManager
            .getLaunchIntentForPackage(SAMSUNG_HEALTH_PACKAGE)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    /**
     * Pulls today's daily steps from Health Connect using three complementary queries so Samsung Health
     * and every Android 14+/15+/16+ Health Connect provider work reliably:
     * 1. LocalDateTime day-bucketed aggregateGroupByPeriod(Period.ofDays(1)) [today 00:00 -> tomorrow 00:00]
     * 2. Instant-bounded aggregate(StepsRecord.COUNT_TOTAL) [today 00:00 -> tomorrow 00:00]
     * 3. Paginated raw readRecords(StepsRecord) grouped by dataOrigin (with Samsung Health overlap dedup)
     */
    suspend fun fetchTodaySteps(): HealthStepsSnapshot {
        val samsungInstalled = isSamsungHealthInstalled()
        val sdkStatus = getSdkStatus()
        if (sdkStatus == HealthConnectClient.SDK_UNAVAILABLE) {
            return HealthStepsSnapshot(
                status = HealthConnectStatus.UNAVAILABLE,
                samsungHealthInstalled = samsungInstalled,
                diagnosticMessage = "Health Connect is not available on this device"
            )
        }
        if (sdkStatus == HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED) {
            return HealthStepsSnapshot(
                status = HealthConnectStatus.UPDATE_REQUIRED,
                samsungHealthInstalled = samsungInstalled,
                diagnosticMessage = "Update Health Connect in Play Store"
            )
        }

        return runCatching {
            val client = HealthConnectClient.getOrCreate(context)
            val granted = client.permissionController.getGrantedPermissions()
            if (!granted.containsAll(requiredPermissions)) {
                return HealthStepsSnapshot(
                    status = HealthConnectStatus.AVAILABLE_NEEDS_PERMISSION,
                    samsungHealthInstalled = samsungInstalled,
                    diagnosticMessage = "Tap Grant Access or Refresh to allow reading Steps from Health Connect"
                )
            }

            val zone = ZoneId.systemDefault()
            val today = LocalDate.now(zone)
            val localStart = LocalDateTime.of(today, LocalTime.MIDNIGHT)
            val localEnd = LocalDateTime.of(today.plusDays(1), LocalTime.MIDNIGHT)
            val instantStart = today.atStartOfDay(zone).toInstant()
            val instantEnd = today.plusDays(1).atStartOfDay(zone).toInstant()

            // Query 1: Local-day Period aggregate (official HC recommendation for daily steps)
            val periodSteps = runCatching {
                val buckets = client.aggregateGroupByPeriod(
                    AggregateGroupByPeriodRequest(
                        metrics = setOf(StepsRecord.COUNT_TOTAL),
                        timeRangeFilter = TimeRangeFilter.between(localStart, localEnd),
                        timeRangeSlicer = Period.ofDays(1)
                    )
                )
                buckets.sumOf { it.result[StepsRecord.COUNT_TOTAL] ?: 0L }.toInt()
            }.getOrDefault(0)

            // Query 2: Instant aggregate across full local day
            val instantAggSteps = runCatching {
                val agg = client.aggregate(
                    AggregateRequest(
                        metrics = setOf(StepsRecord.COUNT_TOTAL),
                        timeRangeFilter = TimeRangeFilter.between(instantStart, instantEnd)
                    )
                )
                (agg[StepsRecord.COUNT_TOTAL] ?: 0L).toInt()
            }.getOrDefault(0)

            // Query 3: Raw paginated StepsRecords across full local day (catches Samsung Health even if priority drops it)
            val rawRecords = mutableListOf<StepsRecord>()
            runCatching {
                var pageToken: String? = null
                do {
                    val response = client.readRecords(
                        ReadRecordsRequest(
                            recordType = StepsRecord::class,
                            timeRangeFilter = TimeRangeFilter.between(instantStart, instantEnd),
                            pageToken = pageToken
                        )
                    )
                    rawRecords.addAll(response.records)
                    pageToken = response.pageToken
                } while (pageToken != null && rawRecords.size < 2000)
            }

            val byOrigin = rawRecords.groupBy { it.metadata.dataOrigin.packageName }
            val samsungRecords = byOrigin[SAMSUNG_HEALTH_PACKAGE].orEmpty()
            val samsungSteps = deduplicatedStepSum(samsungRecords)
            val bestOriginEntry = byOrigin.entries
                .map { (pkg, recs) -> pkg to deduplicatedStepSum(recs) }
                .maxByOrNull { it.second }

            val aggregatedBest = max(periodSteps, instantAggSteps)
            val finalSteps = max(aggregatedBest, max(samsungSteps, bestOriginEntry?.second ?: 0))

            // If today is 0, check recent 7-day presence so we can give actionable diagnostics
            var recentDaysSteps = 0
            if (finalSteps == 0) {
                recentDaysSteps = runCatching {
                    val weekAgg = client.aggregate(
                        AggregateRequest(
                            metrics = setOf(StepsRecord.COUNT_TOTAL),
                            timeRangeFilter = TimeRangeFilter.between(
                                today.minusDays(7).atStartOfDay(zone).toInstant(),
                                instantEnd
                            )
                        )
                    )
                    (weekAgg[StepsRecord.COUNT_TOTAL] ?: 0L).toInt()
                }.getOrDefault(0)
            }

            val sourceLabel = when {
                samsungSteps > 0 && samsungSteps >= aggregatedBest -> "Samsung Health"
                aggregatedBest > 0 && samsungRecords.isNotEmpty() -> "Samsung Health (HC)"
                aggregatedBest > 0 -> "Health Connect"
                bestOriginEntry != null && bestOriginEntry.second > 0 ->
                    friendlyOriginName(bestOriginEntry.first)
                else -> "Health Connect (0 today)"
            }

            val hint = when {
                finalSteps > 0 -> null
                recentDaysSteps > 0 && samsungInstalled ->
                    "Connected (%,d steps in last 7d), but Samsung Health hasn't pushed today's steps yet. Open Samsung Health & pull down to sync.".format(recentDaysSteps)
                samsungInstalled ->
                    "0 steps in Health Connect. Open Samsung Health → Settings → Health Connect → App permissions → Samsung Health → Allow ALL (read & write Steps)."
                else ->
                    "Health Connect connected, but no app has written steps for today yet."
            }

            HealthStepsSnapshot(
                status = HealthConnectStatus.AVAILABLE_CONNECTED,
                syncedStepsToday = finalSteps,
                sourceLabel = sourceLabel,
                samsungHealthInstalled = samsungInstalled,
                samsungHealthRecordsCount = samsungRecords.size,
                lastSyncedEpochMs = System.currentTimeMillis(),
                diagnosticMessage = hint
            )
        }.getOrElse { err ->
            HealthStepsSnapshot(
                status = HealthConnectStatus.UNAVAILABLE,
                samsungHealthInstalled = samsungInstalled,
                diagnosticMessage = "Sync error: ${err.localizedMessage ?: err.javaClass.simpleName}"
            )
        }
    }

    private fun deduplicatedStepSum(records: List<StepsRecord>): Int {
        if (records.isEmpty()) return 0
        val sorted = records.sortedWith(
            compareBy<StepsRecord> { it.startTime }.thenByDescending { it.count }
        )
        var total = 0L
        var currentEnd: Instant? = null
        var clusterMax = 0L

        for (rec in sorted) {
            if (currentEnd == null) {
                currentEnd = rec.endTime
                clusterMax = rec.count
            } else if (rec.startTime.isBefore(currentEnd)) {
                clusterMax = max(clusterMax, rec.count)
                if (rec.endTime.isAfter(currentEnd)) {
                    currentEnd = rec.endTime
                }
            } else {
                total += clusterMax
                currentEnd = rec.endTime
                clusterMax = rec.count
            }
        }
        total += clusterMax
        return total.toInt()
    }

    private fun friendlyOriginName(pkg: String): String {
        return when {
            pkg.contains("shealth") -> "Samsung Health"
            pkg.contains("fitness") -> "Google Fit"
            pkg.contains("garmin") -> "Garmin Connect"
            pkg.contains("fitbit") -> "Fitbit"
            else -> pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }
        }
    }
}
