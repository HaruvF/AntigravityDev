package com.antigravity.ironlog.util

import com.antigravity.ironlog.data.local.ExerciseCatalogEntity
import com.antigravity.ironlog.data.model.BodyHeatmapRegion
import com.antigravity.ironlog.data.model.CalorieGoalMode
import com.antigravity.ironlog.data.model.MuscleGroup
import com.antigravity.ironlog.data.model.TemplateExerciseDraft
import com.antigravity.ironlog.data.model.WeightUnit
import java.util.Locale
import kotlin.math.roundToInt

data class CoachWorkoutBlueprint(
    val title: String,
    val subtitle: String,
    val folder: String,
    val exercises: List<TemplateExerciseDraft>
)

data class CoachChatMessage(
    val id: Long,
    val isUser: Boolean,
    val text: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val workoutBlueprint: CoachWorkoutBlueprint? = null,
    val quickReplies: List<String> = emptyList()
)

data class CoachChatContext(
    val athleteName: String,
    val stats: WorkoutStatsSummary,
    val suggestions: List<OverloadSuggestion>,
    val dailyMaintenance: DailyMaintenanceSummary,
    val catalog: List<ExerciseCatalogEntity>,
    val weightUnit: WeightUnit,
    val calorieGoalMode: CalorieGoalMode,
    val bodyWeightKg: Double
)

object CoachChatEngine {

    val defaultPrompts: List<String> = listOf(
        "What should I train today?",
        "Which muscles did I miss this week?",
        "Build a heavy powerlifting bench day",
        "High-volume chest & triceps workout",
        "Check my calories & protein",
        "Suggest alternatives for squat"
    )

    fun welcomeMessage(athleteName: String): CoachChatMessage {
        val name = athleteName.ifBlank { "Athlete" }
        return CoachChatMessage(
            id = 1L,
            isUser = false,
            text = "RPE 11 Coach online, $name. Ask me what to train today, missed muscles, exercise swaps, plateau fixes, or calorie targets — I read your live logs.",
            quickReplies = defaultPrompts.take(4)
        )
    }

    fun generateReply(userInput: String, ctx: CoachChatContext): CoachChatMessage {
        val q = userInput.trim()
        val lower = q.lowercase(Locale.US)
        val now = System.currentTimeMillis()
        val unit = ctx.weightUnit

        // 1. Calorie / Cut / Bulk / Protein / Steps check
        if (listOf("calor", "kcal", "macro", "protein", "cut", "bulk", "maintain", "diet", "step", "bmr", "tdee")
                .any { lower.contains(it) }
        ) {
            val dm = ctx.dailyMaintenance
            val proteinG = (ctx.bodyWeightKg * 2.0).roundToInt().coerceIn(100, 260)
            val deltaSign = if (dm.selectedCalorieDelta >= 0) "+" else ""
            val phaseAdvice = when {
                ctx.calorieGoalMode.isCut -> "Keep lifting heavy to retain muscle, hit 8k–10k+ steps, and stay consistent."
                ctx.calorieGoalMode.isBulk -> "Push progressive overload hard while aiming for +0.2–0.4 kg/week."
                else -> "Hold intake steady around maintenance and chase rep PRs."
            }
            return CoachChatMessage(
                id = now,
                isUser = false,
                text = buildString {
                    appendLine("Phase: ${ctx.calorieGoalMode.label} ($deltaSign${dm.selectedCalorieDelta} kcal)")
                    appendLine("• Target: ${dm.selectedTargetKcal} kcal/day (Maint: ${dm.totalMaintenanceKcal} kcal)")
                    appendLine("• Breakdown: Base ${dm.baseDailyKcal} + Steps ${dm.stepCaloriesKcal} + Workout ${dm.workoutCaloriesKcal}")
                    appendLine("• Protein floor: ~${proteinG}g/day (${unit.format(ctx.bodyWeightKg)} BW)")
                    append(phaseAdvice)
                },
                quickReplies = listOf("What should I train today?", "Which muscles did I miss this week?")
            )
        }

        // 2. Missed / Weak / Lagging Muscles this week
        if (listOf("miss", "lag", "weak", "skip", "untrained", "balance", "heatmap").any { lower.contains(it) }) {
            val thisWeek = ctx.stats.weeklyMuscleRecords.firstOrNull()
            val missed = BodyHeatmapRegion.entries.filter { (thisWeek?.setsByRegion?.get(it) ?: 0) == 0 }
            val undertrained = BodyHeatmapRegion.entries.filter {
                val sets = thisWeek?.setsByRegion?.get(it) ?: 0
                sets in 1..4
            }
            val targets = (missed + undertrained).take(4)

            if (targets.isEmpty()) {
                return CoachChatMessage(
                    id = now,
                    isUser = false,
                    text = "Every major muscle group has 5+ sets this week — solid coverage. Focus on beating your last session's top sets or run a heavy power day.",
                    quickReplies = listOf("Next session targets", "Build a heavy powerlifting bench day")
                )
            }

            val draftExercises = targets.flatMap { region ->
                pickCatalogExercisesForRegion(region, ctx.catalog, count = 2)
            }.distinctBy { it.name }.take(6)

            val blueprint = CoachWorkoutBlueprint(
                title = "Lagging Muscles Catch-Up",
                subtitle = targets.joinToString(" • ") { it.displayName },
                folder = "Hypertrophy",
                exercises = draftExercises
            )

            return CoachChatMessage(
                id = now,
                isUser = false,
                text = buildString {
                    if (missed.isNotEmpty()) {
                        appendLine("Zero sets this week: ${missed.joinToString(", ") { it.displayName }}.")
                    }
                    if (undertrained.isNotEmpty()) {
                        appendLine("Low volume (<5 sets): ${undertrained.joinToString(", ") { it.displayName }}.")
                    }
                    appendLine("Hit this catch-up session:")
                    draftExercises.forEach { ex ->
                        appendLine("• ${ex.name} — ${ex.defaultSets}×${ex.defaultReps}")
                    }
                }.trim(),
                workoutBlueprint = blueprint,
                quickReplies = listOf("Check my calories & protein", "Next session targets")
            )
        }

        // 3. Alternatives / Swaps / More exercises for a lift or muscle
        if (listOf("alternative", "swap", "replace", "instead", "more exercise", "other exercise", "variation")
                .any { lower.contains(it) }
        ) {
            val targetGroup = detectMuscleGroup(lower)
            val mentionedRegion = detectRegion(lower)
            val picks = when {
                mentionedRegion != null -> pickCatalogExercisesForRegion(mentionedRegion, ctx.catalog, count = 5)
                targetGroup != null -> pickCatalogExercisesForGroup(targetGroup, ctx.catalog, count = 5)
                else -> pickCatalogExercisesForGroup(MuscleGroup.CHEST, ctx.catalog, count = 5)
            }
            val label = mentionedRegion?.displayName ?: targetGroup?.displayName ?: "strength"
            return CoachChatMessage(
                id = now,
                isUser = false,
                text = buildString {
                    appendLine("Top $label alternatives from your database:")
                    picks.forEach { ex ->
                        appendLine("• ${ex.name} (${ex.defaultSets}×${ex.defaultReps})")
                    }
                    append("Pick one that feels smooth on your joints and overload it for 4+ weeks.")
                },
                quickReplies = listOf("Build a $label workout", "What should I train today?")
            )
        }

        // 4. Build / Suggest a specific workout (Powerlifting, High Volume, Today, or Muscle focus)
        val asksForWorkout = listOf(
            "workout", "session", "routine", "plan", "train today", "what should i",
            "build", "powerlifting", "high volume", "high-volume", "pump", "heavy"
        ).any { lower.contains(it) }

        val detectedGroup = detectMuscleGroup(lower)
        val isPowerStyle = listOf("power", "heavy", "strength", "1rm", "3x3", "5x3", "5x5").any { lower.contains(it) }
        val isHighVolume = listOf("volume", "pump", "hypertrophy", "burn", "size").any { lower.contains(it) }

        if (asksForWorkout || (detectedGroup != null && lower.split(" ").size <= 6)) {
            val focusGroup = detectedGroup ?: pickLeastTrainedGroupThisWeek(ctx.stats)
            val blueprint = buildCoachWorkout(
                focusGroup = focusGroup,
                isPowerStyle = isPowerStyle,
                isHighVolume = isHighVolume,
                lowerQuery = lower,
                ctx = ctx
            )
            return CoachChatMessage(
                id = now,
                isUser = false,
                text = buildString {
                    appendLine("${blueprint.title} (${blueprint.subtitle}):")
                    blueprint.exercises.forEach { ex ->
                        val load = if (ex.defaultWeightKg > 0.0) " @ ~${unit.format(ex.defaultWeightKg)}" else ""
                        appendLine("• ${ex.name} — ${ex.defaultSets}×${ex.defaultReps}$load")
                    }
                    append("Tap below to launch it now or save it to your Templates.")
                },
                workoutBlueprint = blueprint,
                quickReplies = listOf("Make it heavier (powerlifting)", "Make it higher volume", "Which muscles did I miss this week?")
            )
        }

        // 5. Plateau / Specific lift lookup & next-session targets
        val matchedSuggestion = ctx.suggestions.firstOrNull { sug ->
            lower.contains(sug.exerciseName.lowercase(Locale.US)) ||
                ProgressiveOverloadEngine.normalizeExerciseTokens(sug.exerciseName)
                    .filter { it.length >= 4 }
                    .any { token -> lower.contains(token) }
        }
        if (matchedSuggestion != null) {
            val pr = ctx.stats.personalRecords.firstOrNull {
                it.exerciseName.equals(matchedSuggestion.exerciseName, ignoreCase = true)
            }
            return CoachChatMessage(
                id = now,
                isUser = false,
                text = buildString {
                    appendLine("${matchedSuggestion.exerciseName} // ${matchedSuggestion.actionType.badge}")
                    appendLine("• ${matchedSuggestion.lastSummary}")
                    appendLine("• Next target: ${matchedSuggestion.headline}")
                    if (pr != null) {
                        appendLine("• Conservative 1RM: ${unit.format(pr.lastEstimatedOneRepMaxKg)} (Best: ${unit.format(pr.maxWeightKg)}×${pr.repsAtMaxWeight})")
                    }
                    append("To break plateaus: sleep 7.5h+, rest 2–3 min on top sets, and film your last rep.")
                },
                quickReplies = listOf("Alternatives for ${matchedSuggestion.exerciseName}", "What should I train today?")
            )
        }

        // 6. Next session overload targets summary
        if (listOf("next", "target", "overload", "suggest", "pr", "progress", "hit").any { lower.contains(it) }) {
            if (ctx.suggestions.isEmpty()) {
                return CoachChatMessage(
                    id = now,
                    isUser = false,
                    text = "Log or import your first workout and I'll calculate aggressive next-session targets for every lift.",
                    quickReplies = listOf("Build a heavy powerlifting bench day", "High-volume chest & triceps workout")
                )
            }
            return CoachChatMessage(
                id = now,
                isUser = false,
                text = buildString {
                    appendLine("Your top next-session targets (from your last logs):")
                    ctx.suggestions.take(4).forEach { s ->
                        appendLine("• ${s.exerciseName} [${s.actionType.badge}]: ${s.headline}")
                    }
                }.trim(),
                quickReplies = listOf("What should I train today?", "Which muscles did I miss this week?")
            )
        }

        // 7. Default concise coach response
        return CoachChatMessage(
            id = now,
            isUser = false,
            text = "Tell me what you want to crush — e.g. \"heavy squat day\", \"high-volume chest\", \"missed muscles this week\", \"alternatives for bench\", or \"calorie check\".",
            quickReplies = defaultPrompts.take(4)
        )
    }

    private fun detectMuscleGroup(lower: String): MuscleGroup? = when {
        listOf("chest", "bench", "pec").any { lower.contains(it) } -> MuscleGroup.CHEST
        listOf("deadlift", "back", "lat", "row", "pull-up", "pull up", "pull").any { lower.contains(it) } -> MuscleGroup.BACK
        listOf("squat", "leg", "quad", "glute", "hamstring", "calf").any { lower.contains(it) } -> MuscleGroup.LEGS
        listOf("shoulder", "delt", "ohp", "overhead", "military").any { lower.contains(it) } -> MuscleGroup.SHOULDERS
        listOf("arm", "bicep", "tricep", "curl", "pushdown").any { lower.contains(it) } -> MuscleGroup.ARMS
        listOf("abs", "core", "plank").any { lower.contains(it) } -> MuscleGroup.CORE
        else -> null
    }

    private fun detectRegion(lower: String): BodyHeatmapRegion? = when {
        listOf("glute", "hamstring", "rdl").any { lower.contains(it) } -> BodyHeatmapRegion.GLUTES_HAMS
        listOf("quad", "squat", "leg press").any { lower.contains(it) } -> BodyHeatmapRegion.QUADS
        listOf("calf", "calves").any { lower.contains(it) } -> BodyHeatmapRegion.CALVES
        listOf("chest", "bench", "pec").any { lower.contains(it) } -> BodyHeatmapRegion.CHEST
        listOf("lat", "pulldown", "pull-up", "pull up").any { lower.contains(it) } -> BodyHeatmapRegion.LATS
        listOf("trap", "upper back", "rear delt").any { lower.contains(it) } -> BodyHeatmapRegion.UPPER_BACK
        listOf("shoulder", "delt", "lateral").any { lower.contains(it) } -> BodyHeatmapRegion.SHOULDERS
        listOf("bicep", "curl").any { lower.contains(it) } -> BodyHeatmapRegion.BICEPS
        listOf("tricep", "pushdown", "dip").any { lower.contains(it) } -> BodyHeatmapRegion.TRICEPS
        listOf("abs", "core").any { lower.contains(it) } -> BodyHeatmapRegion.ABS
        else -> null
    }

    private fun pickLeastTrainedGroupThisWeek(stats: WorkoutStatsSummary): MuscleGroup {
        val thisWeek = stats.weeklyMuscleRecords.firstOrNull()
        val counts = mapOf(
            MuscleGroup.CHEST to (thisWeek?.setsByRegion?.get(BodyHeatmapRegion.CHEST) ?: 0),
            MuscleGroup.BACK to ((thisWeek?.setsByRegion?.get(BodyHeatmapRegion.LATS) ?: 0) + (thisWeek?.setsByRegion?.get(BodyHeatmapRegion.UPPER_BACK) ?: 0)),
            MuscleGroup.LEGS to ((thisWeek?.setsByRegion?.get(BodyHeatmapRegion.QUADS) ?: 0) + (thisWeek?.setsByRegion?.get(BodyHeatmapRegion.GLUTES_HAMS) ?: 0)),
            MuscleGroup.SHOULDERS to (thisWeek?.setsByRegion?.get(BodyHeatmapRegion.SHOULDERS) ?: 0)
        )
        return counts.minByOrNull { it.value }?.key ?: MuscleGroup.CHEST
    }

    private fun buildCoachWorkout(
        focusGroup: MuscleGroup,
        isPowerStyle: Boolean,
        isHighVolume: Boolean,
        lowerQuery: String,
        ctx: CoachChatContext
    ): CoachWorkoutBlueprint {
        fun lastWeightFor(name: String, fallbackKg: Double): Double {
            val sug = ProgressiveOverloadEngine.findSuggestionFor(name, ctx.suggestions)
            return sug?.suggestedWeightKg?.takeIf { it > 0.0 } ?: fallbackKg
        }

        val folder = if (isPowerStyle) "Powerlifting" else "Hypertrophy"

        return when {
            isPowerStyle && (focusGroup == MuscleGroup.CHEST || lowerQuery.contains("bench")) -> CoachWorkoutBlueprint(
                title = "Coach Power Bench Day",
                subtitle = "Heavy 5×3–5 Bench • Triceps • Upper Back",
                folder = folder,
                exercises = listOf(
                    TemplateExerciseDraft("Barbell Bench Press - Medium Grip", MuscleGroup.CHEST, 5, 3, lastWeightFor("Barbell Bench Press", 85.0)),
                    TemplateExerciseDraft("Close-Grip Barbell Bench Press", MuscleGroup.ARMS, 4, 5, lastWeightFor("Close-Grip Bench Press", 70.0)),
                    TemplateExerciseDraft("Incline Barbell Bench Press", MuscleGroup.CHEST, 3, 6, lastWeightFor("Incline Bench Press", 65.0)),
                    TemplateExerciseDraft("Dips - Chest Version", MuscleGroup.CHEST, 3, 8, 0.0),
                    TemplateExerciseDraft("Face Pull", MuscleGroup.SHOULDERS, 3, 15, 25.0)
                )
            )
            isPowerStyle && (focusGroup == MuscleGroup.LEGS || lowerQuery.contains("squat")) -> CoachWorkoutBlueprint(
                title = "Coach Power Squat Day",
                subtitle = "Heavy 5×3–5 Squat • Glutes • Core",
                folder = folder,
                exercises = listOf(
                    TemplateExerciseDraft("Barbell Squat", MuscleGroup.LEGS, 5, 3, lastWeightFor("Barbell Squat", 110.0)),
                    TemplateExerciseDraft("Front Barbell Squat", MuscleGroup.LEGS, 3, 5, lastWeightFor("Front Squat", 75.0)),
                    TemplateExerciseDraft("Romanian Deadlift", MuscleGroup.LEGS, 4, 6, lastWeightFor("Romanian Deadlift", 90.0)),
                    TemplateExerciseDraft("Dumbbell Lunges", MuscleGroup.LEGS, 3, 8, 22.5),
                    TemplateExerciseDraft("Hanging Leg Raise", MuscleGroup.CORE, 3, 12, 0.0)
                )
            )
            isPowerStyle && (focusGroup == MuscleGroup.BACK || lowerQuery.contains("deadlift")) -> CoachWorkoutBlueprint(
                title = "Coach Power Deadlift & Back",
                subtitle = "Heavy 5×3 Deadlift • Rows • Pull-Ups",
                folder = folder,
                exercises = listOf(
                    TemplateExerciseDraft("Barbell Deadlift", MuscleGroup.BACK, 5, 3, lastWeightFor("Barbell Deadlift", 140.0)),
                    TemplateExerciseDraft("Bent Over Barbell Row", MuscleGroup.BACK, 4, 6, lastWeightFor("Barbell Row", 75.0)),
                    TemplateExerciseDraft("Pullups", MuscleGroup.BACK, 4, 6, 0.0),
                    TemplateExerciseDraft("Seated Cable Rows", MuscleGroup.BACK, 3, 8, lastWeightFor("Seated Cable Row", 70.0)),
                    TemplateExerciseDraft("Barbell Shrug", MuscleGroup.BACK, 3, 10, 90.0)
                )
            )
            focusGroup == MuscleGroup.CHEST -> CoachWorkoutBlueprint(
                title = if (isHighVolume) "Coach High-Volume Chest" else "Coach Chest & Triceps",
                subtitle = "Hypertrophy • 8–15 Reps • Full Stretch",
                folder = "Hypertrophy",
                exercises = listOf(
                    TemplateExerciseDraft("Barbell Bench Press - Medium Grip", MuscleGroup.CHEST, 4, 8, lastWeightFor("Barbell Bench Press", 70.0)),
                    TemplateExerciseDraft("Incline Dumbbell Press", MuscleGroup.CHEST, 4, 10, lastWeightFor("Incline Dumbbell Press", 25.0)),
                    TemplateExerciseDraft("Cable Crossover", MuscleGroup.CHEST, 4, 12, 17.5),
                    TemplateExerciseDraft("Dips - Chest Version", MuscleGroup.CHEST, 3, 10, 0.0),
                    TemplateExerciseDraft("Triceps Pushdown", MuscleGroup.ARMS, 4, 12, lastWeightFor("Triceps Pushdown", 30.0))
                )
            )
            focusGroup == MuscleGroup.BACK -> CoachWorkoutBlueprint(
                title = "Coach Back & Biceps Volume",
                subtitle = "Lats • Mid-Back • Arms",
                folder = "Hypertrophy",
                exercises = listOf(
                    TemplateExerciseDraft("Pullups", MuscleGroup.BACK, 4, 8, 0.0),
                    TemplateExerciseDraft("Bent Over Barbell Row", MuscleGroup.BACK, 4, 8, lastWeightFor("Barbell Row", 70.0)),
                    TemplateExerciseDraft("Wide-Grip Lat Pulldown", MuscleGroup.BACK, 4, 10, lastWeightFor("Lat Pulldown", 60.0)),
                    TemplateExerciseDraft("Seated Cable Rows", MuscleGroup.BACK, 3, 12, lastWeightFor("Seated Cable Row", 65.0)),
                    TemplateExerciseDraft("Barbell Curl", MuscleGroup.ARMS, 4, 10, lastWeightFor("Barbell Curl", 30.0))
                )
            )
            focusGroup == MuscleGroup.LEGS -> CoachWorkoutBlueprint(
                title = "Coach Legs & Glutes Builder",
                subtitle = "Quads • Glutes • Hamstrings • Calves",
                folder = "Hypertrophy",
                exercises = listOf(
                    TemplateExerciseDraft("Barbell Squat", MuscleGroup.LEGS, 4, 6, lastWeightFor("Barbell Squat", 90.0)),
                    TemplateExerciseDraft("Romanian Deadlift", MuscleGroup.LEGS, 4, 8, lastWeightFor("Romanian Deadlift", 80.0)),
                    TemplateExerciseDraft("Leg Press", MuscleGroup.LEGS, 4, 12, lastWeightFor("Leg Press", 150.0)),
                    TemplateExerciseDraft("Dumbbell Lunges", MuscleGroup.LEGS, 3, 10, 20.0),
                    TemplateExerciseDraft("Seated Leg Curl", MuscleGroup.LEGS, 3, 12, 50.0)
                )
            )
            focusGroup == MuscleGroup.SHOULDERS || focusGroup == MuscleGroup.ARMS -> CoachWorkoutBlueprint(
                title = "Coach Shoulders & Arms Pump",
                subtitle = "Delts • Biceps • Triceps",
                folder = "Hypertrophy",
                exercises = listOf(
                    TemplateExerciseDraft("Standing Military Press", MuscleGroup.SHOULDERS, 4, 6, lastWeightFor("Overhead Press", 45.0)),
                    TemplateExerciseDraft("Side Lateral Raise", MuscleGroup.SHOULDERS, 4, 15, lastWeightFor("Lateral Raise", 10.0)),
                    TemplateExerciseDraft("Face Pull", MuscleGroup.SHOULDERS, 4, 15, 25.0),
                    TemplateExerciseDraft("EZ-Bar Curl", MuscleGroup.ARMS, 4, 10, 30.0),
                    TemplateExerciseDraft("Triceps Pushdown", MuscleGroup.ARMS, 4, 12, 30.0)
                )
            )
            else -> CoachWorkoutBlueprint(
                title = "Coach Core & Conditioning",
                subtitle = "Bracing • Abs • Trunk Strength",
                folder = "Classic Splits",
                exercises = listOf(
                    TemplateExerciseDraft("Hanging Leg Raise", MuscleGroup.CORE, 4, 12, 0.0),
                    TemplateExerciseDraft("Cable Crunch", MuscleGroup.CORE, 4, 15, 35.0),
                    TemplateExerciseDraft("Plank", MuscleGroup.CORE, 3, 60, 0.0),
                    TemplateExerciseDraft("Russian Twist", MuscleGroup.CORE, 3, 20, 10.0)
                )
            )
        }
    }

    private fun pickCatalogExercisesForRegion(
        region: BodyHeatmapRegion,
        catalog: List<ExerciseCatalogEntity>,
        count: Int
    ): List<TemplateExerciseDraft> {
        val matches = catalog.filter { ex ->
            val map = BodyHeatmapRegion.classifyWeighted(
                ex.name,
                ex.primaryMuscle,
                MuscleGroup.fromNameOrDefault(ex.muscleGroup)
            )
            map.any { (r, w) -> r == region && w >= 0.85 }
        }.take(count)

        if (matches.isNotEmpty()) {
            return matches.map { ex ->
                val isHeavy = ex.isCompound && region in setOf(
                    BodyHeatmapRegion.QUADS, BodyHeatmapRegion.GLUTES_HAMS,
                    BodyHeatmapRegion.CHEST, BodyHeatmapRegion.LATS
                )
                TemplateExerciseDraft(
                    name = ex.name,
                    muscleGroup = MuscleGroup.fromNameOrDefault(ex.muscleGroup),
                    defaultSets = if (isHeavy) 4 else 3,
                    defaultReps = if (isHeavy) 8 else 12,
                    defaultWeightKg = if (ex.equipment.equals("body only", true)) 0.0 else if (isHeavy) 60.0 else 20.0
                )
            }
        }
        return listOf(
            TemplateExerciseDraft(
                name = "${region.displayName} Focus Lift",
                muscleGroup = region.parentGroup,
                defaultSets = 3,
                defaultReps = 10,
                defaultWeightKg = 30.0
            )
        )
    }

    private fun pickCatalogExercisesForGroup(
        group: MuscleGroup,
        catalog: List<ExerciseCatalogEntity>,
        count: Int
    ): List<TemplateExerciseDraft> {
        val matches = catalog.filter {
            MuscleGroup.fromNameOrDefault(it.muscleGroup) == group
        }.take(count)
        return matches.map { ex ->
            TemplateExerciseDraft(
                name = ex.name,
                muscleGroup = group,
                defaultSets = if (ex.isCompound) 4 else 3,
                defaultReps = if (ex.isCompound) 8 else 12,
                defaultWeightKg = if (ex.equipment.equals("body only", true)) 0.0 else 30.0
            )
        }
    }
}
