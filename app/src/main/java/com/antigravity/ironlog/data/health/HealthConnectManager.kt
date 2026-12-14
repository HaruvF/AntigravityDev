package com.antigravity.ironlog.data.health

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Instant
import java.time.LocalDate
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
     * Reads today's step count from Health Connect with explicit Samsung Health support:
     * 1. Queries Health Connect's system-aggregated StepsRecord.COUNT_TOTAL.
     * 2. Also queries raw StepsRecord entries across all pages and groups by dataOrigin package.
     *    Samsung Health (com.sec.android.app.shealth) writes step chunks that Health Connect's
     *    default aggregator can under-report or drop if app priority isn't set; reading raw
     *    Samsung Health records and deduplicating overlapping watch/phone windows fixes sync.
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
                    diagnosticMessage = "Grant Steps permission to read Samsung Health / Health Connect"
                )
            }

            val zone = ZoneId.systemDefault()
            val startOfDay = LocalDate.now(zone).atStartOfDay(zone).toInstant()
            val now = Instant.now()
            val range = TimeRangeFilter.between(startOfDay, now)

            // 1. Standard Health Connect aggregate
            val aggregatedSteps = runCatching {
                val agg = client.aggregate(
                    AggregateRequest(
                        metrics = setOf(StepsRecord.COUNT_TOTAL),
                        timeRangeFilter = range
                    )
                )
                (agg[StepsRecord.COUNT_TOTAL] ?: 0L).toInt()
            }.getOrDefault(0)

            // 2. Paginated raw StepsRecord read (specifically catches Samsung Health data origin)
            val rawRecords = mutableListOf<StepsRecord>()
            var pageToken: String? = null
            do {
                val response = client.readRecords(
                    ReadRecordsRequest(
                        recordType = StepsRecord::class,
                        timeRangeFilter = range,
                        pageToken = pageToken
                    )
                )
                rawRecords.addAll(response.records)
                pageToken = response.pageToken
            } while (pageToken != null && rawRecords.size < 2000)

            val byOrigin = rawRecords.groupBy { it.metadata.dataOrigin.packageName }
            val samsungRecords = byOrigin[SAMSUNG_HEALTH_PACKAGE].orEmpty()
            val samsungSteps = deduplicatedStepSum(samsungRecords)

            // Best single origin total (if another tracker like Google Fit / Fitbit wrote steps)
            val bestOriginEntry = byOrigin.entries
                .map { (pkg, recs) -> pkg to deduplicatedStepSum(recs) }
                .maxByOrNull { it.second }

            val finalSteps = max(aggregatedSteps, max(samsungSteps, bestOriginEntry?.second ?: 0))

            val sourceLabel = when {
                samsungSteps > 0 && samsungSteps >= aggregatedSteps -> "Samsung Health"
                aggregatedSteps > 0 && samsungRecords.isNotEmpty() -> "Samsung Health via Health Connect"
                aggregatedSteps > 0 -> "Health Connect"
                bestOriginEntry != null && bestOriginEntry.second > 0 ->
                    friendlyOriginName(bestOriginEntry.first)
                else -> "Health Connect (0 steps synced yet)"
            }

            val hint = if (finalSteps == 0 && samsungInstalled) {
                "0 steps from Samsung Health yet — open Samsung Health → Settings → Health Connect → Allow Steps, then pull to refresh."
            } else {
                null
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

    /**
     * Samsung Health can write overlapping records from phone + Galaxy Watch.
     * Deduplicates exact/overlapping time windows by keeping the higher-count record per overlapping cluster.
     */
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
                // Overlapping window (e.g. phone + watch recording same interval): take max count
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
