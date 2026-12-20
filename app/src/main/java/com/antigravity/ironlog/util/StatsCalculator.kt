package com.antigravity.ironlog.util

import com.antigravity.ironlog.data.local.ExerciseCatalogEntity
import com.antigravity.ironlog.data.local.ExerciseSetEntity
import com.antigravity.ironlog.data.local.WorkoutWithSets
import com.antigravity.ironlog.data.model.BodyHeatmapRegion
import com.antigravity.ironlog.data.model.MuscleGroup
import com.antigravity.ironlog.data.model.PrTimeRange
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.exp

enum class OneRepMaxFormula(val label: String) {
    BRZYCKI("Brzycki"),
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
    val heaviestSets: Map<String, ExerciseSetEntity>,
    val weeklyMuscleRecords: List<WeeklyMuscleRecord>
)

object StatsCalculator {

    // Only collapse spelling variants and equivalent lifts. Equipment and variations matter.
    fun profileKey(name: String): String {
        val key = name.trim().lowercase().replace(Regex("[() -]+"), " ").trim()
        return when (key) {
            "bench", "bench press barbell", "barbell bench press", "flat barbell bench press",
            "barbell bench press medium grip", "bench press powerlifting" -> "bench press"
            "back squat", "barbell back squat", "squat barbell", "back squat barbell", "barbell squat" -> "squat"
            "conventional deadlift", "barbell deadlift", "deadlift barbell" -> "deadlift"
            else -> key
        }
    }

    fun heaviestSets(history: List<WorkoutWithSets>): Map<String, ExerciseSetEntity> {
        val best = mutableMapOf<String, ExerciseSetEntity>()
        val keys = mutableMapOf<String, String>()
        for (session in history) {
            if (session.workout.finishedAtEpochMs == null) continue
            for (set in session.completedSets) {
                if (set.reps <= 0 || !set.weightKg.isFinite() || set.weightKg <= 0) continue
                val key = keys.getOrPut(set.exerciseName) { profileKey(set.exerciseName) }
                val record = best[key]
                if (record == null || set.weightKg > record.weightKg ||
                    (set.weightKg == record.weightKg && set.reps > record.reps)) best[key] = set
            }
        }
        return best
    }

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
            OneRepMaxFormula.BRZYCKI -> return weightKg * 36 / (37 - reps.coerceAtMost(30))
            OneRepMaxFormula.EPLEY -> weightKg * (1.0 + effectiveReps / 30.0)
            OneRepMaxFormula.WATHAN -> {
                val denom = 48.8 + 53.8 * exp(-0.075 * effectiveReps)
                if (denom <= 0.0) weightKg else (100.0 * weightKg) / denom
            }
        }
        val conservativeGain = (raw1Rm - weightKg).coerceAtLeast(0.0) * 0.80
        return weightKg + conservativeGain
    }

    fun findPersonalRecordFor(
        exerciseName: String,
        personalRecords: List<ExercisePersonalRecord>
    ): ExercisePersonalRecord? {
        if (personalRecords.isEmpty()) return null
        personalRecords.firstOrNull { it.exerciseName.equals(exerciseName, ignoreCase = true) }
            ?.let { return it }

        val targetTokens = ProgressiveOverloadEngine.normalizeExerciseTokens(exerciseName)
        if (targetTokens.isEmpty()) return null

        personalRecords.firstOrNull {
            ProgressiveOverloadEngine.normalizeExerciseTokens(it.exerciseName) == targetTokens
        }?.let { return it }

        val equipmentWords = setOf("barbell", "dumbbell", "cable", "machine", "smith", "kettlebell", "band", "bodyweight")
        val targetCore = targetTokens - equipmentWords
        if (targetCore.size >= 2) {
            personalRecords.firstOrNull { pr ->
                (ProgressiveOverloadEngine.normalizeExerciseTokens(pr.exerciseName) - equipmentWords) == targetCore
            }?.let { return it }
        }
        return null
    }

    fun calculate(
        completedWorkouts: List<WorkoutWithSets>,
        catalogLookup: Map<String, ExerciseCatalogEntity> = emptyMap(),
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        weeksToShow: Int = 6,
        prTimeRange: PrTimeRange = PrTimeRange.ALL_TIME,
        formulaPreference: String = "Auto"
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

        // Personal records (respecting prTimeRange) + last performed session per exercise
        val prCutoffEpochMs = if (prTimeRange == PrTimeRange.LAST_YEAR) {
            today.minusDays(365).atStartOfDay(zoneId).toInstant().toEpochMilli()
        } else {
            Long.MIN_VALUE
        }
        val prList = cleanedWorkouts
            .flatMap { workout ->
                workout.completedSets.map { set -> set to workout.workout.startedAtEpochMs }
            }
            .filter { (set, _) -> set.weightKg > 0.0 && set.reps > 0 }
            .groupBy { (set, _) -> set.exerciseName }
            .mapNotNull { (exerciseName, pairs) ->
                val windowPairs = if (prTimeRange == PrTimeRange.LAST_YEAR) {
                    pairs.filter { it.second >= prCutoffEpochMs }
                } else {
                    pairs
                }
                val bestByWeight = windowPairs.maxWithOrNull(
                    compareBy<Pair<ExerciseSetEntity, Long>> { it.first.weightKg }
                        .thenBy { it.first.reps }
                )

                val catalogEntry = catalogLookup[exerciseName.lowercase(Locale.US)]
                val formula = OneRepMaxFormula.entries.find { it.label == formulaPreference } ?: selectOneRepMaxFormula(exerciseName, catalogEntry)
                val best1RM = windowPairs.maxOfOrNull { (set, _) ->
                    LiftingMath.estimate(set, formulaPreference)
                } ?: 0.0

                // Most recent session for this exercise (always from full history for load guidance)
                val latestTimestamp = pairs.maxOf { it.second }
                val latestSessionSets = pairs.filter { it.second == latestTimestamp }.map { it.first }
                val latestTopSet = latestSessionSets.maxWithOrNull(
                    compareBy<ExerciseSetEntity> { it.weightKg }.thenBy { it.reps }
                ) ?: return@mapNotNull null
                val latest1RM = latestSessionSets.maxOf { set ->
                    LiftingMath.estimate(set, formulaPreference)
                }

                ExercisePersonalRecord(
                    exerciseName = exerciseName,
                    muscleGroup = MuscleGroup.fromNameOrDefault((bestByWeight?.first ?: latestTopSet).muscleGroup),
                    maxWeightKg = bestByWeight?.first?.weightKg ?: 0.0,
                    repsAtMaxWeight = bestByWeight?.first?.reps ?: 0,
                    estimatedOneRepMaxKg = best1RM,
                    formulaUsed = formula,
                    achievedAtEpochMs = bestByWeight?.second ?: latestTimestamp,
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
            totalCompletedSets = completedWorkouts.sumOf { it.performedSetCount },
            discardedOutlierCount = outliers.size,
            totalVolumeKg = totalVolumeKg,
            averageDurationMinutes = avgDurationMin,
            currentWeeklyStreak = streak,
            weeklyBuckets = weeklyBuckets,
            muscleGroupBreakdown = muscleBreakdown,
            personalRecords = prList,
            heaviestSets = heaviestSets(completedWorkouts),
            weeklyMuscleRecords = weeklyMuscleRecords
        )
    }

    fun buildPerformedLiftsIndex(
        completedWorkouts: List<WorkoutWithSets>,
        outlierSetIds: Set<Long> = emptySet(),
        prTimeRange: PrTimeRange = PrTimeRange.ALL_TIME,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        formulaPreference: String = "Auto"
    ): List<PerformedLiftSummary> {
        val prCutoffEpochMs = if (prTimeRange == PrTimeRange.LAST_YEAR) {
            today.minusDays(365).atStartOfDay(zoneId).toInstant().toEpochMilli()
        } else {
            Long.MIN_VALUE
        }
        val grouped = LinkedHashMap<String, MutableList<Pair<ExerciseSetEntity, Long>>>()
        completedWorkouts
            .sortedByDescending { it.workout.startedAtEpochMs }
            .forEach { w ->
                w.completedSets
                    .filter { it.reps > 0 && it.id !in outlierSetIds }
                    .forEach { set ->
                        grouped.getOrPut(set.exerciseName) { mutableListOf() }
                            .add(set to w.workout.startedAtEpochMs)
                    }
            }

        return grouped.entries.map { (name, entries) ->
            val sessionCount = entries.map { it.second }.distinct().size
            val lastEpoch = entries.maxOf { it.second }
            val latestSessionSets = entries.filter { it.second == lastEpoch }.map { it.first }
            val lastTop = latestSessionSets.maxWithOrNull(
                compareBy<ExerciseSetEntity> { it.weightKg }.thenBy { it.reps }
            ) ?: entries.first().first
            val prWindowEntries = if (prTimeRange == PrTimeRange.LAST_YEAR) {
                entries.filter { it.second >= prCutoffEpochMs }
            } else {
                entries
            }
            val bestInWindow = prWindowEntries.map { it.first }.maxWithOrNull(
                compareBy<ExerciseSetEntity> { it.weightKg }.thenBy { it.reps }
            )
            PerformedLiftSummary(
                exerciseName = name,
                muscleGroup = MuscleGroup.fromNameOrDefault(lastTop.muscleGroup),
                sessionCount = sessionCount,
                lastWeightKg = lastTop.weightKg,
                lastReps = lastTop.reps,
                bestWeightKg = bestInWindow?.weightKg ?: 0.0,
                bestReps = bestInWindow?.reps ?: 0,
                bestEstimated1RmKg = bestInWindow?.let { LiftingMath.estimate(it, formulaPreference) } ?: 0.0,
                lastPerformedAtEpochMs = lastEpoch
            )
        }.sortedByDescending { it.lastPerformedAtEpochMs }
    }

    /**
     * Computes a lift's 30-day best-set progression (one best set per session) and
     * the single best performed set within the last 365 days.
     */
    fun buildLiftProgress(
        exerciseName: String,
        completedWorkouts: List<WorkoutWithSets>,
        outlierSetIds: Set<Long> = emptySet(),
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        formulaPreference: String = "Auto"
    ): LiftProgressSummary {
        val formula = OneRepMaxFormula.entries.find { it.label == formulaPreference } ?: selectOneRepMaxFormula(exerciseName)
        val cutoff30d = today.minusDays(30)
        val cutoff1y = today.minusDays(365)

        var detectedGroup = MuscleGroup.inferFromExerciseName(exerciseName)
        val sessionBestPoints = mutableListOf<LiftSetPoint>()

        completedWorkouts
            .sortedBy { it.workout.startedAtEpochMs }
            .forEach { w ->
                val matching = w.completedSets.filter {
                    it.exerciseName.equals(exerciseName, ignoreCase = true) &&
                        it.reps > 0 &&
                        it.id !in outlierSetIds
                }
                if (matching.isEmpty()) return@forEach

                detectedGroup = MuscleGroup.fromNameOrDefault(matching.first().muscleGroup)
                val bestSet = matching.maxWithOrNull(
                    compareBy<ExerciseSetEntity> { it.weightKg }
                        .thenBy { it.reps }
                        .thenBy { LiftingMath.estimate(it, formulaPreference) }
                ) ?: return@forEach

                val date = Instant.ofEpochMilli(w.workout.startedAtEpochMs)
                    .atZone(zoneId)
                    .toLocalDate()
                sessionBestPoints.add(
                    LiftSetPoint(
                        date = date,
                        epochMs = w.workout.startedAtEpochMs,
                        weightKg = bestSet.weightKg,
                        reps = bestSet.reps,
                        estimatedOneRepMaxKg = LiftingMath.estimate(bestSet, formulaPreference),
                        isWeighted = bestSet.weightKg > 0.0
                    )
                )
            }

        val last30d = sessionBestPoints
            .filter { !it.date.isBefore(cutoff30d) }
            .sortedBy { it.epochMs }

        val bestComparator = compareBy<LiftSetPoint> { it.weightKg }
            .thenBy { it.reps }
            .thenBy { it.estimatedOneRepMaxKg }

        val bestLastYear = sessionBestPoints
            .filter { !it.date.isBefore(cutoff1y) }
            .maxWithOrNull(bestComparator)

        val bestAllTime = sessionBestPoints.maxWithOrNull(bestComparator)

        return LiftProgressSummary(
            exerciseName = exerciseName,
            muscleGroup = detectedGroup,
            formulaUsed = formula,
            last30DayPoints = last30d,
            bestSetLastYear = bestLastYear,
            bestSetAllTime = bestAllTime,
            totalSessionsLogged = sessionBestPoints.size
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

data class PerformedLiftSummary(
    val exerciseName: String,
    val muscleGroup: MuscleGroup,
    val sessionCount: Int,
    val lastWeightKg: Double,
    val lastReps: Int,
    val bestWeightKg: Double,
    val bestReps: Int,
    val bestEstimated1RmKg: Double,
    val lastPerformedAtEpochMs: Long
)

data class LiftSetPoint(
    val date: LocalDate,
    val epochMs: Long,
    val weightKg: Double,
    val reps: Int,
    val estimatedOneRepMaxKg: Double,
    val isWeighted: Boolean
)

data class LiftProgressSummary(
    val exerciseName: String,
    val muscleGroup: MuscleGroup,
    val formulaUsed: OneRepMaxFormula,
    val last30DayPoints: List<LiftSetPoint>,
    val bestSetLastYear: LiftSetPoint?,
    val bestSetAllTime: LiftSetPoint?,
    val totalSessionsLogged: Int
)
