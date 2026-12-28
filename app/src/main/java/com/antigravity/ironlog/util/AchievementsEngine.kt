package com.antigravity.ironlog.util

import com.antigravity.ironlog.data.local.WeightLogEntity
import com.antigravity.ironlog.data.local.WorkoutWithSets
import com.antigravity.ironlog.data.model.CalorieGoalMode
import com.antigravity.ironlog.data.model.WeightUnit
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import kotlin.math.abs
import kotlin.math.roundToInt

enum class TrophyTier(val label: String, val accentHex: Long, val rank: Int) {
    BRONZE("Bronze", 0xFFCD7F32, 1),
    SILVER("Silver", 0xFFD0D8E4, 2),
    GOLD("Gold", 0xFFFFD700, 3),
    PLATINUM("Platinum", 0xFF8BE9FD, 4)
}

enum class AchievementCategory(val label: String) {
    WEEKLY_GOAL("Weekly Goal"),
    STRENGTH("Strength"),
    BODY_AND_STEPS("Steps & Cut/Bulk"),
    CONSISTENCY("Volume & Sessions")
}

data class AchievementItem(
    val id: String,
    val title: String,
    val description: String,
    val category: AchievementCategory,
    val tier: TrophyTier,
    val currentValueLabel: String,
    val targetValueLabel: String,
    val progress: Float,
    val isUnlocked: Boolean,
    val acquiredAt: Long? = null,
    val remaining:String=""
)

data class AchievementsOverview(
    val weeklyGoalTarget: Int,
    val workoutsThisWeek: Int,
    val consecutiveGoalWeeks: Int,
    val goalPhaseWeeksAdhered: Int,
    val unlockedCount: Int,
    val totalCount: Int,
    val platinumCount: Int,
    val goldCount: Int,
    val silverCount: Int,
    val bronzeCount: Int,
    val items: List<AchievementItem>
) {
    fun withTrophyDates(dates: Map<String, Long>): AchievementsOverview {
        val count=items.count { it.id!=AchievementsEngine.META_ID && (it.id in dates || it.isUnlocked) }
        val saved = items.map { raw ->
            val item=if(raw.id==AchievementsEngine.META_ID)raw.copy(currentValueLabel=count.toString(),
                progress=(count.toFloat()/AchievementsEngine.META_TARGET).coerceAtMost(1f),remaining="${(AchievementsEngine.META_TARGET-count).coerceAtLeast(0)} trophies") else raw
            val date = dates[item.id] ?: return@map item
            item.copy(isUnlocked = true, progress = 1f, acquiredAt = date.takeIf { it > 0 })
        }
        val earned = saved.filter { it.isUnlocked }
        return copy(items = saved, unlockedCount = earned.size,
            platinumCount = earned.count { it.tier == TrophyTier.PLATINUM },
            goldCount = earned.count { it.tier == TrophyTier.GOLD },
            silverCount = earned.count { it.tier == TrophyTier.SILVER },
            bronzeCount = earned.count { it.tier == TrophyTier.BRONZE })
    }
}

enum class WeightGoalStatus(val badge: String) {
    ON_GOAL("ON GOAL"),
    OFF_GOAL("OFF GOAL"),
    NEED_DATA("LOG 2+ WEIGHTS")
}

data class WeightGoalEvaluation(
    val status: WeightGoalStatus,
    val deltaKg: Double,
    val weeklyRateKg: Double,
    val headline: String,
    val detail: String
)

object AchievementsEngine {
    const val META_ID = "rpe11_platinum"
    const val META_TARGET = 12

    fun newlyEarned(previous: Set<String>, current: Set<String>): Set<String> {
        val total = (previous + current) - META_ID
        return (if (total.size >= META_TARGET) total + META_ID else total) - previous
    }


    /**
     * Evaluates whether the user's recent logged weight trend matches their selected
     * Cutting / Maintaining / Bulking phase.
     */
    fun evaluateWeightGoal(
        weightLogs: List<WeightLogEntity>,
        goalMode: CalorieGoalMode,
        weightUnit: WeightUnit = WeightUnit.KG
    ): WeightGoalEvaluation {
        if (weightLogs.size < 2) {
            val phaseName = when {
                goalMode.isCut -> "Cutting"
                goalMode.isBulk -> "Bulking"
                else -> "Maintaining"
            }
            return WeightGoalEvaluation(
                status = WeightGoalStatus.NEED_DATA,
                deltaKg = 0.0,
                weeklyRateKg = 0.0,
                headline = "$phaseName goal active",
                detail = "Log at least 2 weigh-ins to see if your trend is on target."
            )
        }

        val sorted = weightLogs.sortedBy { it.recordedAtEpochMs }
        val latest = sorted.last()
        val targetBaselineMs = latest.recordedAtEpochMs - (7L * 86_400_000L)
        val earlierLogs = sorted.dropLast(1)
        val baseline = earlierLogs.minByOrNull { kotlin.math.abs(it.recordedAtEpochMs - targetBaselineMs) }
            ?: sorted.first()

        val deltaKg = latest.weightKg - baseline.weightKg
        val spanDays = ((latest.recordedAtEpochMs - baseline.recordedAtEpochMs) / 86_400_000.0)
            .coerceAtLeast(1.0)
        val weeklyRateKg = deltaKg / (spanDays / 7.0)

        fun fmtSigned(kg: Double): String {
            val converted = weightUnit.fromKg(kg)
            val rounded = (converted * 10.0).roundToInt() / 10.0
            val sign = if (rounded > 0) "+" else ""
            return "$sign$rounded ${weightUnit.symbol}"
        }

        val deltaText = fmtSigned(deltaKg)
        val rateText = "${fmtSigned(weeklyRateKg)}/wk"

        return when {
            goalMode.isCut -> {
                if (deltaKg <= -0.1) {
                    WeightGoalEvaluation(
                        status = WeightGoalStatus.ON_GOAL,
                        deltaKg = deltaKg,
                        weeklyRateKg = weeklyRateKg,
                        headline = "On track for your Cut ($deltaText)",
                        detail = "Trend: $rateText • Keep protein high and stay locked in."
                    )
                } else {
                    WeightGoalEvaluation(
                        status = WeightGoalStatus.OFF_GOAL,
                        deltaKg = deltaKg,
                        weeklyRateKg = weeklyRateKg,
                        headline = "Off Cut goal ($deltaText)",
                        detail = "Weight isn't dropping yet ($rateText). Tighten calories or bump daily steps."
                    )
                }
            }
            goalMode.isBulk -> {
                if (deltaKg >= 0.1) {
                    WeightGoalEvaluation(
                        status = WeightGoalStatus.ON_GOAL,
                        deltaKg = deltaKg,
                        weeklyRateKg = weeklyRateKg,
                        headline = "On track for your Bulk ($deltaText)",
                        detail = "Trend: $rateText • Fueling progressive overload cleanly."
                    )
                } else {
                    WeightGoalEvaluation(
                        status = WeightGoalStatus.OFF_GOAL,
                        deltaKg = deltaKg,
                        weeklyRateKg = weeklyRateKg,
                        headline = "Off Bulk goal ($deltaText)",
                        detail = "Weight isn't climbing yet ($rateText). Add 150–250 kcal/day."
                    )
                }
            }
            else -> {
                if (abs(deltaKg) <= 0.75) {
                    WeightGoalEvaluation(
                        status = WeightGoalStatus.ON_GOAL,
                        deltaKg = deltaKg,
                        weeklyRateKg = weeklyRateKg,
                        headline = "Holding Maintenance ($deltaText)",
                        detail = "Weight is steady within ±${weightUnit.format(0.75)} ($rateText)."
                    )
                } else {
                    val dir = if (deltaKg > 0) "above" else "below"
                    WeightGoalEvaluation(
                        status = WeightGoalStatus.OFF_GOAL,
                        deltaKg = deltaKg,
                        weeklyRateKg = weeklyRateKg,
                        headline = "Drifting $dir Maintenance ($deltaText)",
                        detail = "Trend: $rateText • Adjust intake slightly to stabilize."
                    )
                }
            }
        }
    }

    /**
     * Evaluates consecutive weeks where reported body weight moved in line with
     * the user's selected goal mode (Cut -> weekly avg weight dropping, Bulk -> rising,
     * Maintenance -> staying within +/- 1.0 kg).
     */
    fun calculateGoalAdherenceWeeks(
        weightLogs: List<WeightLogEntity>,
        goalMode: CalorieGoalMode,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Int {
        if (weightLogs.size < 2) return 0

        val avgByWeek = weightLogs
            .groupBy { log ->
                Instant.ofEpochMilli(log.recordedAtEpochMs)
                    .atZone(zoneId)
                    .toLocalDate()
                    .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            }
            .mapValues { (_, entries) -> entries.map { it.weightKg }.average() }
            .toSortedMap()

        if (avgByWeek.size < 2) {
            // Multiple weigh-ins in the same week spanning >= 5 days count as 1 week if trending on goal
            val sorted = weightLogs.sortedBy { it.recordedAtEpochMs }
            val spanDays = (sorted.last().recordedAtEpochMs - sorted.first().recordedAtEpochMs) / (1000L * 86400L)
            if (spanDays >= 5) {
                val delta = sorted.last().weightKg - sorted.first().weightKg
                return if (isDeltaOnGoal(delta, goalMode)) 1 else 0
            }
            return 0
        }

        val weeks = avgByWeek.entries.toList()
        var streak = 0
        for (i in weeks.lastIndex downTo 1) {
            if(weeks[i-1].key.plusWeeks(1)!=weeks[i].key) break
            val prevWeight = weeks[i - 1].value
            val currWeight = weeks[i].value
            val delta = currWeight - prevWeight
            if (isDeltaOnGoal(delta, goalMode)) {
                streak++
            } else {
                break
            }
        }
        return streak
    }

    private fun isDeltaOnGoal(deltaKg: Double, goalMode: CalorieGoalMode): Boolean {
        return when {
            goalMode.isCut -> deltaKg <= -0.1+1e-9
            goalMode.isBulk -> deltaKg >= 0.1-1e-9
            else -> abs(deltaKg) <= 1.0
        }
    }

    fun evaluate(
        completedWorkouts: List<WorkoutWithSets>,
        weeklyGoal: Int,
        weightUnit: WeightUnit = WeightUnit.KG,
        stepsToday: Int = 0,
        weightLogs: List<WeightLogEntity> = emptyList(),
        goalMode: CalorieGoalMode = CalorieGoalMode.MAINTENANCE,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): AchievementsOverview {
        val goal = weeklyGoal.coerceIn(1, 7)
        val cleaned = OutlierFilter.cleanWorkouts(completedWorkouts)

        val currentWeekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val countsByWeek = cleaned.groupBy { w ->
            Instant.ofEpochMilli(w.workout.startedAtEpochMs)
                .atZone(zoneId)
                .toLocalDate()
                .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        }.mapValues { it.value.size }

        val workoutsThisWeek = countsByWeek[currentWeekStart] ?: 0

        var goalStreak = 0
        var cursor = if (workoutsThisWeek >= goal) currentWeekStart else currentWeekStart.minusWeeks(1)
        while ((countsByWeek[cursor] ?: 0) >= goal) {
            goalStreak++
            cursor = cursor.minusWeeks(1)
        }

        val goalPhaseWeeks = calculateGoalAdherenceWeeks(weightLogs, goalMode, zoneId)
        val phaseWord = when {
            goalMode.isCut -> "Cut"
            goalMode.isBulk -> "Bulk"
            else -> "Maintenance"
        }

        val ordered = cleaned.sortedBy { it.workout.finishedAtEpochMs ?: it.workout.startedAtEpochMs }
        val allCompletedSets = ordered.flatMap { it.completedSets }
        fun matches(lift: String, name: String): Boolean {
            val n = name.lowercase()
            return when (lift) {
                "bench" -> "bench press" in n && "dumbbell" !in n
                "squat" -> "squat" in n && listOf("goblet","dumbbell","bulgarian","split").none { it in n }
                "deadlift" -> "deadlift" in n && listOf("dumbbell","romanian","rdl").none { it in n }
                "ohp" -> ("overhead press" in n || "military press" in n) && "dumbbell" !in n
                else -> false
            }
        }
        fun best(lift: String) = allCompletedSets.asSequence()
            .filter { it.reps > 0 && matches(lift, it.exerciseName) }.maxOfOrNull { it.weightKg } ?: 0.0
        val bestBench = best("bench")
        val bestSquat = best("squat")
        val bestDeadlift = best("deadlift")
        val bestOhp = best("ohp")

        val totalWorkouts = cleaned.size
        val totalVolumeKg = allCompletedSets.sumOf { it.weightKg * it.reps }

        val baseItems = buildList {
            // --- 1. Weekly Goal Tiered Trophies ---
            add(
                AchievementItem(
                    id = "wk_this_week",
                    title = "Weekly Protocol I",
                    description = "Hit your target of $goal workouts this week.",
                    category = AchievementCategory.WEEKLY_GOAL,
                    tier = TrophyTier.BRONZE,
                    currentValueLabel = "$workoutsThisWeek",
                    targetValueLabel = "$goal wkts",
                    progress = (workoutsThisWeek.toFloat() / goal).coerceIn(0f, 1f),
                    remaining = "${goal-workoutsThisWeek} workouts", isUnlocked = workoutsThisWeek >= goal
                )
            )
            add(
                AchievementItem(
                    id = "wk_streak_2",
                    title = "Weekly Protocol II (2 Wks)",
                    description = "Hit $goal+ workouts/week for 2 straight weeks.",
                    category = AchievementCategory.WEEKLY_GOAL,
                    tier = TrophyTier.SILVER,
                    currentValueLabel = "$goalStreak wk",
                    targetValueLabel = "2 wk",
                    progress = (goalStreak / 2f).coerceIn(0f, 1f),
                    remaining = "${2-goalStreak} weeks", isUnlocked = goalStreak >= 2
                )
            )
            add(
                AchievementItem(
                    id = "wk_streak_4",
                    title = "Monthly Machine (4 Wks)",
                    description = "Hit $goal+ workouts/week for 4 straight weeks.",
                    category = AchievementCategory.WEEKLY_GOAL,
                    tier = TrophyTier.GOLD,
                    currentValueLabel = "$goalStreak wk",
                    targetValueLabel = "4 wk",
                    progress = (goalStreak / 4f).coerceIn(0f, 1f),
                    remaining = "${4-goalStreak} weeks", isUnlocked = goalStreak >= 4
                )
            )
            add(
                AchievementItem(
                    id = "wk_streak_12",
                    title = "Unbreakable Discipline (12 Wks)",
                    description = "Hit $goal+ workouts/week for 12 straight weeks.",
                    category = AchievementCategory.WEEKLY_GOAL,
                    tier = TrophyTier.PLATINUM,
                    currentValueLabel = "$goalStreak wk",
                    targetValueLabel = "12 wk",
                    progress = (goalStreak / 12f).coerceIn(0f, 1f),
                    remaining = "${12-goalStreak} weeks", isUnlocked = goalStreak >= 12
                )
            )

            // --- 2. Daily Steps & Cut/Bulk Goal Execution Trophies ---
            listOf(
                Triple("steps_5k", "Street Runner (5k Steps)", 5_000 to TrophyTier.BRONZE),
                Triple("steps_10k", "10K Daily Steps Club", 10_000 to TrophyTier.SILVER),
                Triple("steps_15k", "Relentless Pace (15k Steps)", 15_000 to TrophyTier.GOLD),
                Triple("steps_20k", "Cyber Marathoner (20k Steps)", 20_000 to TrophyTier.PLATINUM)
            ).forEach { (id, title, spec) ->
                val (targetSteps, tier) = spec
                add(
                    AchievementItem(
                        id = id,
                        title = title,
                        description = "Hit %,d steps in a single day.".format(targetSteps),
                        category = AchievementCategory.BODY_AND_STEPS,
                        tier = tier,
                        currentValueLabel = "%,d".format(stepsToday),
                        targetValueLabel = "%,d".format(targetSteps),
                        progress = (stepsToday.toFloat() / targetSteps).coerceIn(0f, 1f),
                        remaining = "${targetSteps-stepsToday} steps", isUnlocked = stepsToday >= targetSteps
                    )
                )
            }

            // Cut / Bulk / Maintain goal weeks adhered based on logged weight!
            listOf(
                Triple("phase_1w", "$phaseWord Locked In (1 Wk)", 1 to TrophyTier.BRONZE),
                Triple("phase_2w", "$phaseWord Momentum (2 Wks)", 2 to TrophyTier.SILVER),
                Triple("phase_4w", "$phaseWord Master (4 Wks)", 4 to TrophyTier.GOLD),
                Triple("phase_8w", "$phaseWord Apex (8 Wks)", 8 to TrophyTier.PLATINUM)
            ).forEach { (id, title, spec) ->
                val (reqWeeks, tier) = spec
                add(
                    AchievementItem(
                        id = id,
                        title = title,
                        description = "Stay on track with your $phaseWord weight goal for $reqWeeks week(s).",
                        category = AchievementCategory.BODY_AND_STEPS,
                        tier = tier,
                        currentValueLabel = "$goalPhaseWeeks wk",
                        targetValueLabel = "$reqWeeks wk",
                        progress = (goalPhaseWeeks.toFloat() / reqWeeks).coerceIn(0f, 1f),
                        remaining = "${reqWeeks-goalPhaseWeeks} weeks", isUnlocked = goalPhaseWeeks >= reqWeeks
                    )
                )
            }

            listOf(
                Triple("wlog_3", "Scale Tracker I", 3 to TrophyTier.BRONZE),
                Triple("wlog_7", "Scale Tracker II", 7 to TrophyTier.SILVER),
                Triple("wlog_14", "Scale Discipline", 14 to TrophyTier.GOLD),
                Triple("wlog_30", "Bio-Log Veteran", 30 to TrophyTier.PLATINUM)
            ).forEach { (id, title, spec) ->
                val (req, tier) = spec
                add(
                    AchievementItem(
                        id = id,
                        title = title,
                        description = "Report your daily or weekly weight $req times.",
                        category = AchievementCategory.BODY_AND_STEPS,
                        tier = tier,
                        currentValueLabel = "${weightLogs.size} logs",
                        targetValueLabel = "$req logs",
                        progress = (weightLogs.size.toFloat() / req).coerceIn(0f, 1f),
                        remaining = "${req-weightLogs.size} entries", isUnlocked = weightLogs.size >= req,
                        acquiredAt = weightLogs.sortedBy { it.recordedAtEpochMs }.getOrNull(req - 1)?.recordedAtEpochMs
                    )
                )
            }

            // --- 3. Tiered Strength Weight Milestones ---
            data class LiftTrophy(
                val id: String,
                val title: String,
                val liftName: String,
                val currentKg: Double,
                val targetKg: Double,
                val tier: TrophyTier
            )
            val liftTrophies = listOf(
                LiftTrophy("bench_60", "1-Plate Bench", "Bench Press", bestBench, 60.0, TrophyTier.BRONZE),
                LiftTrophy("bench_80", "Heavy Bench", "Bench Press", bestBench, 80.0, TrophyTier.SILVER),
                LiftTrophy("bench_100", "100 kg Bench Club", "Bench Press", bestBench, 100.0, TrophyTier.GOLD),
                LiftTrophy("bench_120", "120 kg Bench Warlord", "Bench Press", bestBench, 120.0, TrophyTier.PLATINUM),
                LiftTrophy("squat_100", "100 kg Squat", "Squat", bestSquat, 100.0, TrophyTier.BRONZE),
                LiftTrophy("squat_120", "120 kg Iron Quads", "Squat", bestSquat, 120.0, TrophyTier.SILVER),
                LiftTrophy("squat_150", "150 kg Squat Club", "Squat", bestSquat, 150.0, TrophyTier.GOLD),
                LiftTrophy("squat_180", "180 kg Squat Titan", "Squat", bestSquat, 180.0, TrophyTier.PLATINUM),
                LiftTrophy("deadlift_100", "100 kg Pull", "Deadlift", bestDeadlift, 100.0, TrophyTier.BRONZE),
                LiftTrophy("deadlift_140", "3-Plate Deadlift", "Deadlift", bestDeadlift, 140.0, TrophyTier.SILVER),
                LiftTrophy("deadlift_180", "4-Plate Deadlift", "Deadlift", bestDeadlift, 180.0, TrophyTier.GOLD),
                LiftTrophy("deadlift_200", "200 kg Deadlift Apex", "Deadlift", bestDeadlift, 200.0, TrophyTier.PLATINUM),
                LiftTrophy("ohp_40", "Overhead Initiate", "Overhead Press", bestOhp, 40.0, TrophyTier.BRONZE),
                LiftTrophy("ohp_60", "1-Plate Overhead Press", "Overhead Press", bestOhp, 60.0, TrophyTier.GOLD),
                LiftTrophy("ohp_80", "80 kg Overhead Monster", "Overhead Press", bestOhp, 80.0, TrophyTier.PLATINUM)
            )
            liftTrophies.forEach { m ->
                add(
                    AchievementItem(
                        id = m.id,
                        title = m.title,
                        description = "Hit ${weightUnit.format(m.targetKg)} on ${m.liftName}.",
                        category = AchievementCategory.STRENGTH,
                        tier = m.tier,
                        currentValueLabel = weightUnit.format(m.currentKg),
                        targetValueLabel = weightUnit.format(m.targetKg),
                        progress = (m.currentKg / m.targetKg).toFloat().coerceIn(0f, 1f),
                        remaining = "${weightUnit.format((m.targetKg-m.currentKg).coerceAtLeast(0.0))}", isUnlocked = m.currentKg >= m.targetKg,
                        acquiredAt = if (m.currentKg < m.targetKg) null else ordered.firstOrNull { session ->
                            session.completedSets.any { it.reps > 0 && it.weightKg >= m.targetKg && matches(m.id.substringBefore('_'), it.exerciseName) }
                        }?.workout?.finishedAtEpochMs
                    )
                )
            }

            // --- 4. Consistency & Volume Tiered Trophies ---
            listOf(
                Triple("cnt_10", "First 10 Sessions", 10 to TrophyTier.BRONZE),
                Triple("cnt_50", "50 Sessions Logged", 50 to TrophyTier.SILVER),
                Triple("cnt_100", "Centurion (100 Sessions)", 100 to TrophyTier.GOLD),
                Triple("cnt_250", "RPE 11 Veteran (250 Sessions)", 250 to TrophyTier.PLATINUM)
            ).forEach { (id, title, spec) ->
                val (target, tier) = spec
                add(
                    AchievementItem(
                        id = id,
                        title = title,
                        description = "Complete $target total workouts.",
                        category = AchievementCategory.CONSISTENCY,
                        tier = tier,
                        currentValueLabel = "$totalWorkouts",
                        targetValueLabel = "$target",
                        progress = (totalWorkouts.toFloat() / target).coerceIn(0f, 1f),
                        remaining = "${target-totalWorkouts} sessions", isUnlocked = totalWorkouts >= target,
                        acquiredAt = ordered.getOrNull(target - 1)?.workout?.finishedAtEpochMs
                    )
                )
            }

            listOf(
                Triple("vol_50k", "50-Ton Mover", 50_000.0 to TrophyTier.BRONZE),
                Triple("vol_250k", "Quarter-Million Lifter", 250_000.0 to TrophyTier.SILVER),
                Triple("vol_500k", "Half-Million Club", 500_000.0 to TrophyTier.GOLD),
                Triple("vol_1m", "Million-Kilo Titan", 1_000_000.0 to TrophyTier.PLATINUM)
            ).forEach { (id, title, spec) ->
                val (targetKg, tier) = spec
                val curK = weightUnit.format(totalVolumeKg)
                val tgtK = (weightUnit.fromKg(targetKg) / 1000.0).roundToInt()
                add(
                    AchievementItem(
                        id = id,
                        title = title,
                        description = "Move ${tgtK}k ${weightUnit.symbol} total cumulative iron.",
                        category = AchievementCategory.CONSISTENCY,
                        tier = tier,
                        currentValueLabel = curK,
                        targetValueLabel = weightUnit.format(targetKg),
                        progress = (totalVolumeKg / targetKg).toFloat().coerceIn(0f, 1f),
                        remaining = "${weightUnit.format((targetKg-totalVolumeKg).coerceAtLeast(0.0))}", isUnlocked = totalVolumeKg >= targetKg,
                        acquiredAt = if (totalVolumeKg < targetKg) null else {
                            var sum = 0.0
                            ordered.firstOrNull { sum += it.totalVolumeKg; sum >= targetKg }?.workout?.finishedAtEpochMs
                        }
                    )
                )
            }
        }

        // Meta Platinum Trophy
        val unlockedBase = baseItems.count { it.isUnlocked }
        val metaTarget = META_TARGET
        val allItems = baseItems + AchievementItem(
            id = META_ID,
            title = "RPE 11 Platinum",
            description = "Unlock at least $metaTarget trophies across RPE 11.",
            category = AchievementCategory.CONSISTENCY,
            tier = TrophyTier.PLATINUM,
            currentValueLabel = "$unlockedBase",
            targetValueLabel = "$metaTarget",
            progress = (unlockedBase.toFloat() / metaTarget).coerceIn(0f, 1f),
            isUnlocked = unlockedBase >= metaTarget
        )

        val unlocked = allItems.filter { it.isUnlocked }
        return AchievementsOverview(
            weeklyGoalTarget = goal,
            workoutsThisWeek = workoutsThisWeek,
            consecutiveGoalWeeks = goalStreak,
            goalPhaseWeeksAdhered = goalPhaseWeeks,
            unlockedCount = unlocked.size,
            totalCount = allItems.size,
            platinumCount = unlocked.count { it.tier == TrophyTier.PLATINUM },
            goldCount = unlocked.count { it.tier == TrophyTier.GOLD },
            silverCount = unlocked.count { it.tier == TrophyTier.SILVER },
            bronzeCount = unlocked.count { it.tier == TrophyTier.BRONZE },
            items = allItems
        )
    }
}
