package com.antigravity.ironlog.util

import com.antigravity.ironlog.data.local.ExerciseCatalogEntity
import com.antigravity.ironlog.data.local.ExerciseSetEntity
import com.antigravity.ironlog.data.local.WorkoutWithSets
import com.antigravity.ironlog.data.model.BodyHeatmapRegion
import com.antigravity.ironlog.data.model.MuscleGroup
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.exp

enum class OneRepMaxFormula(val label: String) {
    EPLEY("Epley"),
    WATHAN("Wathan")
}

data class WeeklyChartBucket(
    val label: String,
    val volumeKg: Double,
    val workoutCount: Int
)

data class MuscleGroupStat(
    val muscleGroup: MuscleGroup,
    val completedSets: Int,
    val volumeKg: Double,
    val shareFraction: Float
)

data class ExercisePersonalRecord(
    val exerciseName: String,
    val muscleGroup: MuscleGroup,
    val maxWeightKg: Double,
    val repsAtMaxWeight: Int,
    val estimatedOneRepMaxKg: Double,
    val formulaUsed: OneRepMaxFormula,
    val achievedAtEpochMs: Long,
    val lastWeightKg: Double = maxWeightKg,
    val lastReps: Int = repsAtMaxWeight,
    val lastEstimatedOneRepMaxKg: Double = estimatedOneRepMaxKg,
    val lastPerformedAtEpochMs: Long = achievedAtEpochMs
)

data class WeeklyMuscleRecord(
    val weekStart: LocalDate,
    val label: String,
    val workoutCount: Int,
    val setsByRegion: Map<BodyHeatmapRegion, Int>,
    val exercisesByRegion: Map<BodyHeatmapRegion, List<String>>
) {
    /** Normalized heat intensity 0f..1f for a muscle region (12+ sets/week = max glow). */
    fun heatIntensity(region: BodyHeatmapRegion): Float {
        val sets = setsByRegion[region] ?: 0
        if (sets <= 0) return 0f
        return (sets / 12f).coerceIn(0.2f, 1f)
    }
}

data class WorkoutStatsSummary(
    val totalWorkouts: Int,
    val totalCompletedSets: Int,
    val discardedOutlierCount: Int,
    val totalVolumeKg: Double,
    val averageDurationMinutes: Int,
    val currentWeeklyStreak: Int,
    val weeklyBuckets: List<WeeklyChartBucket>,
    val muscleGroupBreakdown: List<MuscleGroupStat>,
    val personalRecords: List<ExercisePersonalRecord>,
    val weeklyMuscleRecords: List<WeeklyMuscleRecord>
)

object StatsCalculator {

    private val powerliftingCompoundKeywords = listOf(
        "squat", "bench press", "deadlift", "overhead press", "military press",
        "barbell row", "bent over row", "pendlay", "leg press", "pull-up", "pull up",
        "chin-up", "chin up", "dip", "clean", "snatch", "hack squat", "romanian deadlift", "rdl"
    )

    fun selectOneRepMaxFormula(
        exerciseName: String,
        catalogEntry: ExerciseCatalogEntity? = null
    ): OneRepMaxFormula {
        val n = exerciseName.lowercase(Locale.US)
        val isPowerCompound = powerliftingCompoundKeywords.any { n.contains(it) } ||
            (catalogEntry?.isCompound == true && catalogEntry.equipment.lowercase() in setOf("barbell", "dumbbell", "kettlebells", "body only"))
        return if (isPowerCompound) OneRepMaxFormula.WATHAN else OneRepMaxFormula.EPLEY
    }

    /**
     * Conservative 1RM estimate based on Epley (default) and Wathan (powerlifting/compounds).
     * Applies diminishing returns above 10 reps and a 0.80 conservative damping factor on the
     * rep-extrapolation bonus so high-rep sets don't overestimate true single-rep strength.
     */
    fun calculateOneRepMaxKg(
        weightKg: Double,
        reps: Int,
        formula: OneRepMaxFormula = OneRepMaxFormula.EPLEY
    ): Double {
        if (weightKg <= 0.0 || reps <= 0) return 0.0
        if (reps == 1) return weightKg
        val effectiveReps = if (reps <= 10) {
            reps.toDouble()
        } else {
            (10.0 + (reps - 10) * 0.45).coerceAtMost(16.0)
        }
        val raw1Rm = when (formula) {
            OneRepMaxFormula.EPLEY -> weightKg * (1.0 + effectiveReps / 30.0)
            OneRepMaxFormula.WATHAN -> {
                val denom = 48.8 + 53.8 * exp(-0.075 * effectiveReps)
                if (denom <= 0.0) weightKg else (100.0 * weightKg) / denom
            }
        }
        val conservativeGain = (raw1Rm - weightKg).coerceAtLeast(0.0) * 0.80
        return weightKg + conservativeGain
    }

    fun calculate(
        completedWorkouts: List<WorkoutWithSets>,
        catalogLookup: Map<String, ExerciseCatalogEntity> = emptyMap(),
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        weeksToShow: Int = 6
    ): WorkoutStatsSummary {
        val outliers = OutlierFilter.findOutlierSets(completedWorkouts)
        val cleanedWorkouts = if (outliers.isEmpty()) {
            completedWorkouts
        } else {
            completedWorkouts.map { w -> w.copy(sets = w.sets.filterNot { it in outliers }) }
        }

        val totalWorkouts = cleanedWorkouts.size
        val allCompletedSets = cleanedWorkouts.flatMap { it.completedSets }
        val totalCompletedSets = allCompletedSets.size
        val totalVolumeKg = allCompletedSets.sumOf { it.weightKg * it.reps }
        val avgDurationMin = if (cleanedWorkouts.isEmpty()) {
            0
        } else {
            (cleanedWorkouts.map { it.workout.durationSeconds }.average() / 60.0).toInt()
        }

        val currentWeekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val workoutsByWeekStart = cleanedWorkouts.groupBy { w ->
            Instant.ofEpochMilli(w.workout.startedAtEpochMs)
                .atZone(zoneId)
                .toLocalDate()
                .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        }

        var streak = 0
        var cursorWeek = if (workoutsByWeekStart.containsKey(currentWeekStart)) {
            currentWeekStart
        } else {
            currentWeekStart.minusWeeks(1)
        }
        while (workoutsByWeekStart.containsKey(cursorWeek)) {
            streak++
            cursorWeek = cursorWeek.minusWeeks(1)
        }

        val labelFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.US)
        val weeklyBuckets = (weeksToShow - 1 downTo 0).map { offset ->
            val weekStart = currentWeekStart.minusWeeks(offset.toLong())
            val sessions = workoutsByWeekStart[weekStart].orEmpty()
            WeeklyChartBucket(
                label = if (offset == 0) "This wk" else labelFormatter.format(weekStart),
                volumeKg = sessions.sumOf { it.totalVolumeKg },
                workoutCount = sessions.size
            )
        }

        val setsByMuscle = allCompletedSets.groupBy { MuscleGroup.fromNameOrDefault(it.muscleGroup) }
        val muscleBreakdown = setsByMuscle.entries
            .map { (group, sets) ->
                MuscleGroupStat(
                    muscleGroup = group,
                    completedSets = sets.size,
                    volumeKg = sets.sumOf { it.weightKg * it.reps },
                    shareFraction = if (totalCompletedSets > 0) {
                        sets.size.toFloat() / totalCompletedSets.toFloat()
                    } else {
                        0f
                    }
                )
            }
            .sortedByDescending { it.completedSets }

        // Personal records + last performed session per exercise
        val prList = cleanedWorkouts
            .flatMap { workout ->
                workout.completedSets.map { set -> set to workout.workout.startedAtEpochMs }
            }
            .filter { (set, _) -> set.weightKg > 0.0 && set.reps > 0 }
            .groupBy { (set, _) -> set.exerciseName }
            .mapNotNull { (exerciseName, pairs) ->
                val bestByWeight = pairs.maxWithOrNull(
                    compareBy<Pair<ExerciseSetEntity, Long>> { it.first.weightKg }
                        .thenBy { it.first.reps }
                ) ?: return@mapNotNull null

                val catalogEntry = catalogLookup[exerciseName.lowercase(Locale.US)]
                val formula = selectOneRepMaxFormula(exerciseName, catalogEntry)
                val best1RM = pairs.maxOf { (set, _) ->
                    calculateOneRepMaxKg(set.weightKg, set.reps, formula)
                }

                // Most recent session for this exercise (for last-session load recommendations)
                val latestTimestamp = pairs.maxOf { it.second }
                val latestSessionSets = pairs.filter { it.second == latestTimestamp }.map { it.first }
                val latestTopSet = latestSessionSets.maxWithOrNull(
                    compareBy<ExerciseSetEntity> { it.weightKg }.thenBy { it.reps }
                ) ?: bestByWeight.first
                val latest1RM = latestSessionSets.maxOf { set ->
                    calculateOneRepMaxKg(set.weightKg, set.reps, formula)
                }

                ExercisePersonalRecord(
                    exerciseName = exerciseName,
                    muscleGroup = MuscleGroup.fromNameOrDefault(bestByWeight.first.muscleGroup),
                    maxWeightKg = bestByWeight.first.weightKg,
                    repsAtMaxWeight = bestByWeight.first.reps,
                    estimatedOneRepMaxKg = best1RM,
                    formulaUsed = formula,
                    achievedAtEpochMs = bestByWeight.second,
                    lastWeightKg = latestTopSet.weightKg,
                    lastReps = latestTopSet.reps,
                    lastEstimatedOneRepMaxKg = latest1RM,
                    lastPerformedAtEpochMs = latestTimestamp
                )
            }
            .sortedByDescending { it.estimatedOneRepMaxKg }

        // Build weekly muscle heatmap records (including Abs/Core credit from heavy compounds)
        val weekFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)
        val allWeekStarts = (workoutsByWeekStart.keys + currentWeekStart).sortedDescending()
        val weeklyMuscleRecords = allWeekStarts.map { weekStart ->
            val sessions = workoutsByWeekStart[weekStart].orEmpty()
            val weightedSets = mutableMapOf<BodyHeatmapRegion, Double>()
            val exercisesMap = mutableMapOf<BodyHeatmapRegion, MutableSet<String>>()

            sessions.flatMap { it.completedSets }.forEach { set ->
                val cat = catalogLookup[set.exerciseName.lowercase(Locale.US)]
                val regionWeights = BodyHeatmapRegion.classifyWeighted(
                    exerciseName = set.exerciseName,
                    primaryMuscle = cat?.primaryMuscle.orEmpty(),
                    muscleGroup = MuscleGroup.fromNameOrDefault(set.muscleGroup)
                )
                regionWeights.forEach { (region, weight) ->
                    weightedSets[region] = (weightedSets[region] ?: 0.0) + weight
                    exercisesMap.getOrPut(region) { linkedSetOf() }.add(set.exerciseName)
                }
            }

            val setsMap = weightedSets.mapValues { (_, v) ->
                kotlin.math.ceil(v).toInt().coerceAtLeast(1)
            }

            val weekEnd = weekStart.plusDays(6)
            val label = if (weekStart == currentWeekStart) {
                "This Week (${labelFormatter.format(weekStart)} – ${labelFormatter.format(weekEnd)})"
            } else {
                "${labelFormatter.format(weekStart)} – ${weekFormatter.format(weekEnd)}"
            }

            WeeklyMuscleRecord(
                weekStart = weekStart,
                label = label,
                workoutCount = sessions.size,
                setsByRegion = setsMap,
                exercisesByRegion = exercisesMap.mapValues { it.value.toList() }
            )
        }

        return WorkoutStatsSummary(
            totalWorkouts = totalWorkouts,
            totalCompletedSets = totalCompletedSets,
            discardedOutlierCount = outliers.size,
            totalVolumeKg = totalVolumeKg,
            averageDurationMinutes = avgDurationMin,
            currentWeeklyStreak = streak,
            weeklyBuckets = weeklyBuckets,
            muscleGroupBreakdown = muscleBreakdown,
            personalRecords = prList,
            weeklyMuscleRecords = weeklyMuscleRecords
        )
    }

    fun formatDuration(seconds: Long): String {
        val safe = seconds.coerceAtLeast(0)
        val hours = safe / 3600
        val mins = (safe % 3600) / 60
        val secs = safe % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }
}
