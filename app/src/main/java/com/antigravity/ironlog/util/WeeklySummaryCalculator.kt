package com.antigravity.ironlog.util

import com.antigravity.ironlog.data.local.ExerciseCatalogEntity
import com.antigravity.ironlog.data.local.WorkoutWithSets
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.IsoFields
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

data class WeeklySummaryReport(
    val isoWeekKey: String,
    val weekStartDate: LocalDate,
    val weekEndDate: LocalDate,
    val workoutsCompleted: Int,
    val weeklyGoal: Int,
    val workoutCaloriesBurned: Int,
    val stepCaloriesBurned: Int,
    val totalCaloriesBurned: Int,
    val totalVolumeKg: Double,
    val prsHitCount: Int,
    val motivationMessage: String
)

object WeeklySummaryCalculator {

    val MOTIVATION_POOL: List<String> = listOf(
        "LET'S GOOO!! Every rep you stacked this week built a stronger version of you — keep pushing!",
        "UNSTOPPABLE ENERGY! Keep showing up, keep loading the bar, and dominate next week!",
        "LET'S GOOO!! Consistency beats everything — you're building real iron momentum!",
        "KEEP PUSHING! The weights don't get lighter, YOU just got stronger. Next week is yours!",
        "BEAST MODE ACTIVATED! Lock in, recover hard, and smash even bigger numbers next week!",
        "LET'S GOOO!! No excuses, just plates moving and goals falling — keep that fire lit!",
        "RELENTLESS! You put in the work when it counted — stay hungry and keep pushing!",
        "IRON DOESN'T LIE! Another week of grit in the books — LET'S GOOO even harder next week!",
        "KEEP PUSHING TO RPE 11! Every set you fought through is paying off right now!",
        "LET'S GOOO!! Champions are forged in weeks like this — reload, refuel, and crush the next one!"
    )

    fun isoWeekKey(date: LocalDate = LocalDate.now()): String {
        val weekYear = date.get(IsoFields.WEEK_BASED_YEAR)
        val weekNum = date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)
        return String.format(Locale.US, "%d-W%02d", weekYear, weekNum)
    }

    fun calculate(
        completedWorkouts: List<WorkoutWithSets>,
        weeklyGoal: Int,
        userWeightKg: Double,
        dailyStepsEstimate: Int,
        catalogLookup: Map<String, ExerciseCatalogEntity> = emptyMap(),
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        messageSeed: Int = abs(isoWeekKey(today).hashCode())
    ): WeeklySummaryReport {
        val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val weekEnd = weekStart.plusDays(6)
        val startMs = weekStart.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val endMs = weekEnd.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()

        val weekWorkouts = completedWorkouts.filter { w ->
            val ts = w.workout.finishedAtEpochMs ?: w.workout.startedAtEpochMs
            ts in startMs until endMs
        }

        val totalVolumeKg = weekWorkouts.sumOf { it.totalVolumeKg }
        val prsHit = weekWorkouts.sumOf { w -> w.completedSets.count { it.isPr } }

        // Workout calories via MET formula (MET * weightKg * durationHours)
        val effectiveWeight = userWeightKg.coerceIn(40.0, 200.0)
        val workoutKcal = weekWorkouts.sumOf { session ->
            val durationHours = (session.workout.durationSeconds.coerceAtLeast(300L)) / 3600.0
            val avgMet = if (session.completedSets.isNotEmpty()) {
                session.completedSets.map { s ->
                    catalogLookup[s.exerciseName.lowercase(Locale.US)]?.metValue ?: 5.2
                }.average()
            } else {
                5.0
            }
            (avgMet * effectiveWeight * durationHours).roundToInt()
        }

        // Steps calories across elapsed days in this week (1..7)
        val daysElapsedThisWeek = (today.dayOfWeek.value).coerceIn(1, 7)
        val dailyStepKcal = (dailyStepsEstimate.coerceAtLeast(0) * 0.04 * (effectiveWeight / 75.0)).roundToInt()
        val stepKcal = dailyStepKcal * daysElapsedThisWeek

        val msg = MOTIVATION_POOL[abs(messageSeed) % MOTIVATION_POOL.size]

        return WeeklySummaryReport(
            isoWeekKey = isoWeekKey(today),
            weekStartDate = weekStart,
            weekEndDate = weekEnd,
            workoutsCompleted = weekWorkouts.size,
            weeklyGoal = weeklyGoal.coerceIn(1, 7),
            workoutCaloriesBurned = workoutKcal,
            stepCaloriesBurned = stepKcal,
            totalCaloriesBurned = workoutKcal + stepKcal,
            totalVolumeKg = totalVolumeKg,
            prsHitCount = prsHit,
            motivationMessage = msg
        )
    }

    fun shouldAutoShowWeeklySummary(
        preferredDayOfWeek: Int,
        lastShownIsoWeek: String,
        today: LocalDate = LocalDate.now()
    ): Boolean {
        val currentKey = isoWeekKey(today)
        if (lastShownIsoWeek == currentKey) return false
        return today.dayOfWeek.value >= preferredDayOfWeek.coerceIn(1, 7)
    }

    fun countWorkoutsThisWeek(
        completedWorkouts: List<WorkoutWithSets>,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Int {
        val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val startMs = weekStart.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val endMs = weekStart.plusDays(7).atStartOfDay(zoneId).toInstant().toEpochMilli()
        return completedWorkouts.count { w ->
            val ts = w.workout.finishedAtEpochMs ?: w.workout.startedAtEpochMs
            ts in startMs until endMs
        }
    }
}
