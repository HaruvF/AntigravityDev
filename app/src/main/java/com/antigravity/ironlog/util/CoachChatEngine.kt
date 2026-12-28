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
    val bodyWeightKg: Double,
    val recentMessages: List<CoachChatMessage> = emptyList()
)

private enum class CoreLift(val displayName: String, val group: MuscleGroup, val defaultCatalogName: String) {
    SQUAT("Squat", MuscleGroup.LEGS, "Barbell Squat"),
    BENCH("Bench Press", MuscleGroup.CHEST, "Barbell Bench Press - Medium Grip"),
    DEADLIFT("Deadlift", MuscleGroup.BACK, "Barbell Deadlift"),
    OHP("Overhead Press", MuscleGroup.SHOULDERS, "Standing Military Press")
}

/**
 * Evidence-based RPE 11 Strength & Powerlifting Coach Engine.
 * Built on Prilepin's Chart, Tuchscherer/Helms RPE-to-%1RM tables, block periodization
 * (Hypertrophy -> Strength -> Peaking -> Taper), sticking-point diagnostics, and live user logs.
 */
object CoachChatEngine {

    val defaultPrompts: List<String> = listOf(
        "How do I improve my squat?",
        "Build a 1RM peaking workout",
        "Which muscles did I miss this week?",
        "Check my RPE % targets",
        "Check my calories & protein",
        "What should I train today?"
    )

    // Tuchscherer / Helms standard %1RM matrix: reps -> (RPE10, RPE9, RPE8, RPE7)
    private val rpeTable = mapOf(
        1 to listOf(1.00, 0.96, 0.92, 0.89),
        2 to listOf(0.96, 0.92, 0.89, 0.86),
        3 to listOf(0.92, 0.89, 0.86, 0.84),
        4 to listOf(0.89, 0.86, 0.84, 0.81),
        5 to listOf(0.86, 0.84, 0.81, 0.79),
        6 to listOf(0.84, 0.81, 0.79, 0.76),
        8 to listOf(0.79, 0.76, 0.74, 0.71),
        10 to listOf(0.74, 0.71, 0.68, 0.65)
    )

    fun welcomeMessage(athleteName: String): CoachChatMessage {
        val name = athleteName.ifBlank { "Athlete" }
        return CoachChatMessage(
            id = 1L,
            isUser = false,
            text = "RPE 11 Coach online, $name. Ask me how to improve a lift, fix sticking points, peak for a 1RM PR, calculate RPE loads, check missed muscles, or build a custom session.",
            quickReplies = defaultPrompts.take(4)
        )
    }

    fun generateReply(userInput: String, ctx: CoachChatContext): CoachChatMessage {
        val q = userInput.trim()
        val lower = q.lowercase(Locale.US)
        val now = System.currentTimeMillis()
        val unit = ctx.weightUnit

        // Recover conversation context (last lift discussed & last generated blueprint)
        val lastCoachMsg = ctx.recentMessages.lastOrNull { !it.isUser }
        val lastBlueprint = ctx.recentMessages.lastOrNull { it.workoutBlueprint != null }?.workoutBlueprint
        val lastContextLift = detectCoreLift(lower)
            ?: ctx.recentMessages.asReversed().firstNotNullOfOrNull { detectCoreLift(it.text.lowercase(Locale.US)) }

        fun sanitizeQuickReplies(candidates: List<String>): List<String> {
            val recentUserTexts = ctx.recentMessages
                .filter { it.isUser }
                .takeLast(3)
                .map { it.text.trim().lowercase(Locale.US) }
                .toSet() + lower
            return candidates
                .distinct()
                .filterNot { it.trim().lowercase(Locale.US) in recentUserTexts }
                .take(4)
        }

        // Answer target questions before the general workout builder intercepts "next session".
        if (Regex("""\b(next target|next session|next workout|target|progression|overload|next weight|next load)\b""").containsMatchIn(lower) &&
            !lower.contains("calorie") && !lower.contains("protein") && !lower.contains("build")) {
            val requested = detectCoreLift(lower)
            val candidates = ctx.suggestions.filter { lower.contains(it.exerciseName.lowercase()) }
            val matches = when {
                candidates.isNotEmpty() -> listOf(candidates.maxBy { it.exerciseName.length })
                requested != null -> ctx.suggestions.filter {
                    StatsCalculator.profileKey(it.exerciseName) == StatsCalculator.profileKey(requested.defaultCatalogName)
                }
                else -> ctx.suggestions.take(4)
            }
            return CoachChatMessage(id=now, isUser=false, text=matches.joinToString("\n") {
                it.exerciseName + " · " + it.headline + " " + it.rationale
            }.ifEmpty { "Log comparable sessions to see next targets." })
        }

        // 0. Follow-up modifiers on a previously generated workout ("make it heavier", "higher volume", "back-off")
        val isModifierHeavy = listOf("make it heavier", "heavier", "more heavy", "lower rep", "more power").any { lower.contains(it) }
        val isModifierVolume = listOf("higher volume", "more volume", "more reps", "hypertrophy version", "pump version").any { lower.contains(it) }
        if (lastBlueprint != null && (isModifierHeavy || isModifierVolume) && lower.split(" ").size <= 6) {
            val focusGroup = detectMuscleGroup(lower)
                ?: detectMuscleGroup(lastBlueprint.title.lowercase(Locale.US))
                ?: lastBlueprint.exercises.firstOrNull()?.muscleGroup
                ?: MuscleGroup.LEGS
            val coreLift = detectCoreLift(lower) ?: detectCoreLift(lastBlueprint.title.lowercase(Locale.US))
            val updated = if (isModifierHeavy) {
                buildOneRmOrPowerWorkout(coreLift, focusGroup, isOneRmPeak = true, ctx = ctx)
            } else {
                buildHypertrophyWorkout(focusGroup, isHighVolume = true, ctx = ctx)
            }
            val nextPrompts = if (isModifierHeavy) {
                listOf("Warm-up ramp for 1RM", "Check my RPE % targets", "Which muscles did I miss this week?")
            } else {
                listOf("Build a 1RM peaking workout", "Check my calories & protein", "Which muscles did I miss this week?")
            }
            return CoachChatMessage(
                id = now,
                isUser = false,
                text = formatBlueprintMessage(updated, unit, intro = if (isModifierHeavy) "Dialed up to peak intensity (85–95% 1RM, 1–3 reps, 3–5 min rest):" else "Switched to high-volume hypertrophy (65–78%, 8–12 reps, 90s rest):"),
                workoutBlueprint = updated,
                quickReplies = sanitizeQuickReplies(nextPrompts)
            )
        }

        // 1. Multi-turn follow-up: user answers "1RM" vs "Rep strength" after Coach asked how they want to improve a lift
        val askedGoalFollowUp = lastCoachMsg?.text?.contains("1RM or", ignoreCase = true) == true ||
            lastCoachMsg?.text?.contains("rep strength", ignoreCase = true) == true
        val picks1Rm = listOf("1rm", "1 rm", "one rep", "single", "max out", "peak").any { lower.contains(it) } &&
            !listOf("workout", "build", "routine", "session").any { lower.contains(it) }
        val picksRepStrength = listOf("rep strength", "reps", "hypertrophy", "volume", "endurance", "more reps").any { lower.contains(it) } &&
            !listOf("workout", "build", "routine", "session").any { lower.contains(it) }

        if (askedGoalFollowUp && (picks1Rm || picksRepStrength)) {
            val lift = lastContextLift ?: CoreLift.SQUAT
            val e1Rm = estimate1RmForLift(lift, ctx)
            val text = if (picks1Rm) {
                buildString {
                    appendLine("${lift.displayName} — 1RM Peaking Strategy:")
                    appendLine("• Neural specificity: 1–3 reps at 85–95% 1RM (RPE 8–9), 3–5 min rest.")
                    appendLine("• Structure: Work up to 1 heavy top single/double (RPE 8–8.5), then 3×3 back-offs at ~80–82%.")
                    if (e1Rm != null) {
                        appendLine("• Your numbers (est. 1RM ${unit.format(e1Rm)}):")
                        appendLine("  – Heavy double (RPE 8.5): ~${unit.format(roundPlate(e1Rm * 0.90))}")
                        appendLine("  – Overwarm single (RPE 8): ~${unit.format(roundPlate(e1Rm * 0.92))}")
                        appendLine("  – Back-off triples: ~${unit.format(roundPlate(e1Rm * 0.81))}")
                    }
                    appendLine("• Frequency: 2×/week (1 heavy comp day + 1 technique/pause day at 72–78%).")
                    append("• Peak over 3 weeks, taper volume 50% in week 4, then test your new PR.")
                }
            } else {
                buildString {
                    appendLine("${lift.displayName} — Rep Strength & Base Building:")
                    appendLine("• Target zone: 4 sets × 6–8 reps at 72–80% 1RM (RPE 7–8.5), 2–3 min rest.")
                    appendLine("• Progression: Double progression — hold weight until you hit 4×8 cleanly, then add +2.5 kg.")
                    if (e1Rm != null) {
                        appendLine("• Your working zone (est. 1RM ${unit.format(e1Rm)}):")
                        appendLine("  – Base sets (4×8 @ ~74%): ~${unit.format(roundPlate(e1Rm * 0.74))}")
                        appendLine("  – Heavy rep sets (4×5 @ ~81%): ~${unit.format(roundPlate(e1Rm * 0.81))}")
                    }
                    append("• Pair with 2 hypertrophy accessories (8–12 reps) to grow the prime movers.")
                }
            }
            return CoachChatMessage(
                id = now,
                isUser = false,
                text = text,
                quickReplies = sanitizeQuickReplies(
                    listOf(
                        "Build a ${lift.displayName} 1RM peaking workout",
                        "Fix ${lift.displayName} sticking points",
                        "Warm-up ramp for ${lift.displayName} 1RM"
                    )
                )
            )
        }

        // 2. Explicit 1RM / Peaking / PR Test WORKOUT request (MUST run BEFORE generic workout builder!)
        val asksFor1RmPrWorkout = (
            listOf("1rm", "1 rm", "1 rep", "one rep", "pr day", "prs", "peak", "max out", "heavy single", "doubles", "triples")
                .any { lower.contains(it) } &&
                listOf("workout", "session", "routine", "plan", "build", "hit", "give me", "make", "day")
                    .any { lower.contains(it) }
            )
        if (asksFor1RmPrWorkout) {
            val lift = detectCoreLift(lower)
            val focusGroup = detectMuscleGroup(lower) ?: lift?.group ?: MuscleGroup.FULL_BODY
            val blueprint = buildOneRmOrPowerWorkout(lift, focusGroup, isOneRmPeak = true, ctx = ctx)
            return CoachChatMessage(
                id = now,
                isUser = false,
                text = formatBlueprintMessage(
                    blueprint,
                    unit,
                    intro = "True 1RM Peaking / PR Protocol — heavy 1–3 rep neural work (85–95% 1RM), 3–5 min rest, low accessory fatigue:"
                ),
                workoutBlueprint = blueprint,
                quickReplies = sanitizeQuickReplies(
                    listOf(
                        "Warm-up ramp for 1RM",
                        "Explain 12-week peaking block",
                        "Check my RPE % targets"
                    )
                )
            )
        }

        // 3. Coaching Q&A: "How do I improve / get stronger at [lift]?" (Advice FIRST, NOT a random template!)
        val asksHowToImprove = listOf(
            "how to", "how do i", "improve", "increase my", "get stronger", "better at",
            "tips for", "advice", "stuck on", "plateau", "bring up", "bigger squat", "bigger bench", "bigger deadlift"
        ).any { lower.contains(it) }

        if (asksHowToImprove) {
            val lift = detectCoreLift(lower)
            if (lift != null) {
                return buildLiftImprovementCoaching(lift, lower, ctx, now, ::sanitizeQuickReplies)
            }
            if (listOf("plateau", "stuck", "stall").any { lower.contains(it) }) {
                return CoachChatMessage(
                    id = now,
                    isUser = false,
                    text = buildString {
                        appendLine("Breaking a Strength Plateau (Powerlifting Checklist):")
                        appendLine("1. Check fatigue first: if bar speed feels sluggish for 2+ weeks, run a 5–7 day deload (cut sets 50%, drop load 10–15%).")
                        appendLine("2. Attack your sticking point with a targeted variation (pause, tempo, deficit, or close-grip) for 4–6 weeks.")
                        appendLine("3. Separate hypertrophy from peaking: build muscle in 6–10 rep blocks, then convert it to 1RM with 1–3 rep peaking blocks.")
                        appendLine("4. Audit recovery: 7.5h+ sleep, ~2g/kg protein, and 3–5 min rest between heavy compounds.")
                        append("Which lift is stalled? Tell me Squat, Bench, or Deadlift and whether you want 1RM or rep strength.")
                    },
                    quickReplies = sanitizeQuickReplies(
                        listOf("How do I improve my squat?", "How do I improve my bench?", "How do I improve my deadlift?", "How to deload properly?")
                    )
                )
            }
        }

        // 4. Sticking-Point Diagnostics (Squat / Bench / Deadlift)
        if (listOf("sticking point", "lockout", "out of the hole", "off the chest", "off the floor", "bottom of", "weak point", "good morning").any { lower.contains(it) }) {
            val lift = detectCoreLift(lower) ?: lastContextLift ?: CoreLift.SQUAT
            return buildStickingPointReply(lift, now, ::sanitizeQuickReplies)
        }

        // 5. Warm-Up Ramp for 1RM Testing
        if (listOf("warm up", "warmup", "warm-up", "ramp", "attempt selection", "test my max", "testing 1rm").any { lower.contains(it) }) {
            val lift = detectCoreLift(lower) ?: lastContextLift
            val e1Rm = lift?.let { estimate1RmForLift(it, ctx) }
            val title = lift?.displayName ?: "Competition Lift"
            return CoachChatMessage(
                id = now,
                isUser = false,
                text = buildString {
                    appendLine("$title — Optimal 1RM PR Warm-Up Ramp:")
                    if (e1Rm != null) {
                        appendLine("Calculated from your est. 1RM (${unit.format(e1Rm)}):")
                        appendLine("• Bar × 8–10 (groove bar path)")
                        appendLine("• 50% (${unit.format(roundPlate(e1Rm * 0.50))}) × 5 — fast & crisp")
                        appendLine("• 65% (${unit.format(roundPlate(e1Rm * 0.65))}) × 3 — full bracing")
                        appendLine("• 75% (${unit.format(roundPlate(e1Rm * 0.75))}) × 2 — 2 min rest")
                        appendLine("• 85% (${unit.format(roundPlate(e1Rm * 0.85))}) × 1 — 3 min rest")
                        appendLine("• 92% (${unit.format(roundPlate(e1Rm * 0.92))}) × 1 — opener feel, 4 min rest")
                        append("• 100–102.5% (${unit.format(roundPlate(e1Rm * 1.02))}) × 1 — NEW PR ATTEMPT (4–5 min rest)")
                    } else {
                        appendLine("• Bar × 8–10 → 50% × 5 → 65% × 3 → 75% × 2 → 85% × 1 → 92% × 1 (opener) → 100–102.5% PR attempt.")
                        append("Rest 3–5 minutes before singles above 85% so ATP/neural drive is 100%.")
                    }
                },
                quickReplies = sanitizeQuickReplies(
                    listOf("Build a 1RM peaking workout", "Check my RPE % targets", "How to deload properly?")
                )
            )
        }

        // 6. RPE / %1RM Chart & Prilepin's Chart Calculator (live numbers from user logs!)
        if (listOf("rpe", "percentage", "%1rm", "percent", "prilepin", "chart", "intensity zone").any { lower.contains(it) }) {
            val lift = detectCoreLift(lower) ?: lastContextLift
            val e1Rm = lift?.let { estimate1RmForLift(it, ctx) }
            return CoachChatMessage(
                id = now,
                isUser = false,
                text = buildString {
                    appendLine("Powerlifting RPE & Prilepin Intensity Guide:")
                    appendLine("• 1 rep: RPE 10 = 100% • RPE 9 = 96% • RPE 8 = 92%")
                    appendLine("• 3 reps: RPE 10 = 92% • RPE 9 = 89% • RPE 8 = 86%")
                    appendLine("• 5 reps: RPE 10 = 86% • RPE 9 = 84% • RPE 8 = 81%")
                    appendLine("• 8 reps: RPE 10 = 79% • RPE 9 = 76% • RPE 8 = 74%")
                    appendLine("Prilepin's Optimal Session Volume:")
                    appendLine("• 70–80%: 3–6 reps/set (~18 total reps) — base strength")
                    appendLine("• 80–90%: 2–4 reps/set (~15 total reps) — heavy strength")
                    appendLine("• 90%+: 1–2 reps/set (4–7 total reps) — peaking/PRs")
                    if (lift != null && e1Rm != null) {
                        appendLine("Your ${lift.displayName} (est. 1RM ${unit.format(e1Rm)}):")
                        append("• 1×1 @ RPE 8: ${unit.format(roundPlate(e1Rm * 0.92))} • 3×3 @ RPE 8: ${unit.format(roundPlate(e1Rm * 0.86))} • 4×5 @ RPE 8: ${unit.format(roundPlate(e1Rm * 0.81))}")
                    } else {
                        append("Tip: Train most sets at RPE 7–8.5 so technique stays sharp and recovery stays high.")
                    }
                },
                quickReplies = sanitizeQuickReplies(
                    listOf("Explain 12-week peaking block", "Build a 1RM peaking workout", "How do I improve my squat?")
                )
            )
        }

        // 7. Block Periodization / Peaking Cycle / Deload / Bracing / Frequency / Recovery
        if (listOf("periodization", "peaking block", "12-week", "12 week", "mesocycle", "program structure", "taper").any { lower.contains(it) }) {
            return CoachChatMessage(
                id = now,
                isUser = false,
                text = buildString {
                    appendLine("12-Week Powerlifting Block Periodization (Hypertrophy → Strength → Peak):")
                    appendLine("• Weeks 1–4 (Hypertrophy Base): 3–4×6–10 @ 65–75% (RPE 7–8). Build muscle mass & work capacity; keep 1 submax single @ RPE 7 to stay sharp.")
                    appendLine("• Weeks 5–8 (Strength Block): 4–5×3–5 @ 78–88% (RPE 8–8.5). Narrow exercise variations to competition lifts + sticking-point accessories.")
                    appendLine("• Weeks 9–11 (Peaking Block): Heavy singles/doubles/triples (1–3 reps @ 88–96%, RPE 8.5–9.5), cut accessory volume 40%.")
                    append("• Week 12 (Taper & PR Test): Cut volume 50–60% early week, rest 3–4 days, then smash new 1RM PRs.")
                },
                quickReplies = sanitizeQuickReplies(
                    listOf("Build a 1RM peaking workout", "How to deload properly?", "Check my RPE % targets")
                )
            )
        }

        if (listOf("deload", "overtrain", "fatigu", "burnout", "sore", "recovery", "rest day").any { lower.contains(it) }) {
            return CoachChatMessage(
                id = now,
                isUser = false,
                text = buildString {
                    appendLine("Smart Deload Protocol (Every 4–8 Hard Weeks):")
                    appendLine("• Keep intensity moderate (70–80% of normal working weight) so your nervous system stays primed.")
                    appendLine("• Cut total working sets in HALF (e.g. 4 sets → 2 sets) and stop every set at RPE 5–6.")
                    appendLine("• Drop heavy deadlift & spinal-loading accessories for 5–7 days.")
                    append("• Sleep 8h, hit maintenance calories & full protein — you come back stronger after fatigue clears.")
                },
                quickReplies = sanitizeQuickReplies(
                    listOf("Check my calories & protein", "Explain 12-week peaking block", "What should I train today?")
                )
            )
        }

        if (listOf("brace", "bracing", "valsalva", "breath", "belt", "core tight").any { lower.contains(it) }) {
            return CoachChatMessage(
                id = now,
                isUser = false,
                text = buildString {
                    appendLine("Powerlifting 360° Bracing (Valsalva) Checklist:")
                    appendLine("1. Stack ribs directly over pelvis before taking air.")
                    appendLine("2. Breathe deep into your belly, obliques, and lower back (360° expansion — not into your chest).")
                    appendLine("3. Lock air in against your abs/belt like bracing for a punch before unlocking hips/knees.")
                    append("4. Hold through the sticking point; exhale only near lockout or reset breath between heavy reps.")
                },
                quickReplies = sanitizeQuickReplies(
                    listOf("How do I improve my squat?", "How do I improve my deadlift?", "Build a 1RM peaking workout")
                )
            )
        }

        // 8. Calorie / Cut / Bulk / Protein / Steps check
        if (listOf("calor", "kcal", "macro", "protein", "cut", "bulk", "maintain", "diet", "step", "bmr", "tdee")
                .any { lower.contains(it) }
        ) {
            val dm = ctx.dailyMaintenance
            val proteinG = (ctx.bodyWeightKg * 2.0).roundToInt().coerceIn(100, 260)
            val deltaSign = if (dm.selectedCalorieDelta >= 0) "+" else ""
            val phaseAdvice = when {
                ctx.calorieGoalMode.isCut -> "Keep intensity high (heavy sets of 3–6) to preserve strength while cutting; trim excess junk volume."
                ctx.calorieGoalMode.isBulk -> "Fuel heavy sessions with carbs pre-workout and aim for +0.2–0.4 kg/week."
                else -> "Hold intake steady around maintenance and push progressive overload."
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
                quickReplies = sanitizeQuickReplies(listOf("What should I train today?", "Which muscles did I miss this week?", "Check my RPE % targets"))
            )
        }

        // 9. Missed / Weak / Lagging Muscles this week
        if (listOf("miss", "lag", "weak", "skip", "untrained", "balance", "heatmap").any { lower.contains(it) }) {
            val thisWeek = ctx.stats.weeklyMuscleRecords.firstOrNull()
            val missed = BodyHeatmapRegion.entries.filter { (thisWeek?.setsByRegion?.get(it) ?: 0.0) == 0.0 }
            val undertrained = BodyHeatmapRegion.entries.filter {
                val sets = thisWeek?.setsByRegion?.get(it) ?: 0.0
                sets > 0.0 && sets < 5.0
            }
            val targets = (missed + undertrained).take(4)

            if (targets.isEmpty()) {
                return CoachChatMessage(
                    id = now,
                    isUser = false,
                    text = "Every major muscle group has 5+ sets this week — solid coverage. Focus on beating your last session's top sets or run a heavy power day.",
                    quickReplies = sanitizeQuickReplies(listOf("Next session targets", "Build a 1RM peaking workout", "Check my RPE % targets"))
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
                quickReplies = sanitizeQuickReplies(listOf("Check my calories & protein", "Next session targets", "Build a 1RM peaking workout"))
            )
        }

        // 10. Alternatives / Swaps / Accessories for a lift or muscle
        if (listOf("alternative", "swap", "replace", "instead", "more exercise", "other exercise", "variation", "accessor")
                .any { lower.contains(it) }
        ) {
            val coreLift = detectCoreLift(lower)
            val source = ctx.catalog.filter { lower.contains(it.name.lowercase()) }.maxByOrNull { it.name.length }
                ?: ctx.catalog.firstOrNull { it.name == coreLift?.defaultCatalogName }
            if (source != null) {
                val alternatives = ExerciseTaxonomy.rank(source, ctx.catalog, ctx.stats.personalRecords.map { it.exerciseName }.toSet())
                if (alternatives.isNotEmpty()) return CoachChatMessage(id=now, isUser=false,
                    text="Alternatives for " + source.name + "\n" + alternatives.joinToString("\n") { "• " + it.name })
            }
            if (coreLift != null) {
                return buildLiftImprovementCoaching(coreLift, lower, ctx, now, ::sanitizeQuickReplies)
            }
            val targetGroup = detectMuscleGroup(lower)
            val mentionedRegion = detectRegion(lower)
            val picks = when {
                mentionedRegion != null -> pickCatalogExercisesForRegion(mentionedRegion, ctx.catalog, count = 5)
                targetGroup != null -> pickCatalogExercisesForGroup(targetGroup, ctx.catalog, count = 5)
                else -> pickCatalogExercisesForGroup(MuscleGroup.LEGS, ctx.catalog, count = 5)
            }
            val label = mentionedRegion?.displayName ?: targetGroup?.displayName ?: "strength"
            return CoachChatMessage(
                id = now,
                isUser = false,
                text = buildString {
                    appendLine("Top $label variations from your database:")
                    picks.forEach { ex ->
                        appendLine("• ${ex.name} (${ex.defaultSets}×${ex.defaultReps})")
                    }
                    append("Pick one that matches your leverage cleanly and overload it for 4–6 weeks.")
                },
                quickReplies = sanitizeQuickReplies(listOf("Build a $label workout", "What should I train today?"))
            )
        }

        // 11. Build / Suggest a specific workout (Powerlifting, High Volume, Today, or Muscle focus)
        val asksForWorkout = listOf(
            "workout", "session", "routine", "plan", "train today", "what should i",
            "build", "powerlifting", "high volume", "high-volume", "pump", "heavy"
        ).any { lower.contains(it) }

        val detectedLift = detectCoreLift(lower)
        val detectedGroup = detectMuscleGroup(lower) ?: detectedLift?.group
        val isPowerStyle = listOf("power", "heavy", "strength", "1rm", "1 rep", "pr", "3x3", "5x3", "5x5", "peaking").any { lower.contains(it) }
        val isHighVolume = listOf("volume", "pump", "hypertrophy", "burn", "size").any { lower.contains(it) }

        if (asksForWorkout || (detectedGroup != null && lower.split(" ").size <= 5)) {
            val focusGroup = detectedGroup ?: pickLeastTrainedGroupThisWeek(ctx.stats)
            val blueprint = if (isPowerStyle && !isHighVolume) {
                buildOneRmOrPowerWorkout(detectedLift, focusGroup, isOneRmPeak = lower.contains("1rm") || lower.contains("peak") || lower.contains("pr"), ctx = ctx)
            } else {
                buildHypertrophyWorkout(focusGroup, isHighVolume = isHighVolume, ctx = ctx)
            }
            val followUps = if (isPowerStyle) {
                listOf("Make it higher volume", "Warm-up ramp for 1RM", "Check my RPE % targets")
            } else {
                listOf("Make it heavier (powerlifting)", "Which muscles did I miss this week?", "Check my calories & protein")
            }
            return CoachChatMessage(
                id = now,
                isUser = false,
                text = formatBlueprintMessage(blueprint, unit),
                workoutBlueprint = blueprint,
                quickReplies = sanitizeQuickReplies(followUps)
            )
        }

        // 12. Specific logged lift lookup & next-session targets
        val terms = ProgressiveOverloadEngine.normalizeExerciseTokens(lower)
        val matchedSuggestion = ctx.suggestions.filter { sug ->
            terms.containsAll(ProgressiveOverloadEngine.normalizeExerciseTokens(sug.exerciseName))
        }.maxByOrNull { it.exerciseName.length } ?: ctx.suggestions.singleOrNull { sug ->
            ProgressiveOverloadEngine.normalizeExerciseTokens(sug.exerciseName).any { it.length >= 4 && it in terms }
        }
        if (matchedSuggestion != null) {
            val pr = StatsCalculator.findPersonalRecordFor(matchedSuggestion.exerciseName, ctx.stats.personalRecords)
            return CoachChatMessage(
                id = now,
                isUser = false,
                text = buildString {
                    appendLine("${matchedSuggestion.exerciseName} // ${matchedSuggestion.actionType.badge}")
                    appendLine("• ${matchedSuggestion.lastSummary}")
                    appendLine(matchedSuggestion.headline)
                    appendLine(matchedSuggestion.rationale)
                    if (pr != null && pr.maxWeightKg > 0.0) {
                        appendLine("• Est. 1RM: ${unit.format(pr.lastEstimatedOneRepMaxKg)} (Best: ${unit.format(pr.maxWeightKg)}×${pr.repsAtMaxWeight})")
                    }
                    append("Are you aiming to push a higher 1RM or build rep strength on this lift?")
                },
                quickReplies = sanitizeQuickReplies(
                    listOf("Improve 1RM", "Improve rep strength", "Alternatives for ${matchedSuggestion.exerciseName}")
                )
            )
        }

        // 13. Next session overload targets summary
        if (listOf("next", "target", "overload", "suggest", "progress", "hit").any { lower.contains(it) }) {
            if (ctx.suggestions.isEmpty()) {
                return CoachChatMessage(
                    id = now,
                    isUser = false,
                    text = "Log comparable sessions to see next targets.",
                    quickReplies = sanitizeQuickReplies(listOf("Build a 1RM peaking workout", "How do I improve my squat?", "Check my RPE % targets"))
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
                quickReplies = sanitizeQuickReplies(listOf("Build a 1RM peaking workout", "Which muscles did I miss this week?", "Check my RPE % targets"))
            )
        }

        // 14. Smart general coaching fallback (answers conversationally, lists capabilities)
        return CoachChatMessage(
            id = now,
            isUser = false,
            text = "I can coach you on lift technique & sticking points (\"How do I improve my squat?\"), calculate RPE & %1RM loads, design 1RM peaking or high-volume workouts, plan deloads, or audit your missed muscles and calories. What are you targeting?",
            quickReplies = sanitizeQuickReplies(defaultPrompts)
        )
    }

    private fun buildLiftImprovementCoaching(
        lift: CoreLift,
        lower: String,
        ctx: CoachChatContext,
        now: Long,
        sanitize: (List<String>) -> List<String>
    ): CoachChatMessage {
        val unit = ctx.weightUnit
        val e1Rm = estimate1RmForLift(lift, ctx)
        val wants1RmDirect = listOf("1rm", "1 rm", "one rep", "single", "max").any { lower.contains(it) }

        val text = when (lift) {
            CoreLift.SQUAT -> buildString {
                appendLine("How to Build a Stronger Squat:")
                appendLine("• Best accessories: Pause Squats (bottom control), Front Squats (quads & upper back), Bulgarian Split Squats, Romanian Deadlifts, and heavy weighted core bracing.")
                appendLine("• Key cues: 360° Valsalva brace before descending, root feet tripod-style, drive chest and hips up together out of the hole.")
                if (e1Rm != null) {
                    appendLine("• Your current est. Squat 1RM: ~${unit.format(e1Rm)}")
                }
                if (wants1RmDirect) {
                    appendLine("• For a higher 1RM: run 1–3 rep heavy sets at 85–95% (RPE 8–9) with 3–5 min rest, plus 1 lighter pause-squat day at 72–78%.")
                } else {
                    appendLine("• Do you want to improve your 1RM or rep strength?")
                    append("  – 1RM: heavy 1–3 reps @ 85–95% (RPE 8–9), 3–5 min rest, peaking singles/doubles.\n  – Rep strength: 4×5–8 @ 72–80% with steady weekly load/rep progression.")
                }
            }

            CoreLift.BENCH -> buildString {
                appendLine("How to Build a Bigger Bench Press:")
                appendLine("• Best accessories: Competition Pause Bench (off-chest power), Close-Grip Bench & Weighted Dips (lockout triceps), Incline Press, and heavy Barbell/Chest-Supported Rows (upper-back shelf).")
                appendLine("• Key cues: Retract & depress scapulae, maintain constant leg drive, touch consistent lower-chest spot, press up and slightly back.")
                if (e1Rm != null) {
                    appendLine("• Your current est. Bench 1RM: ~${unit.format(e1Rm)}")
                }
                if (wants1RmDirect) {
                    appendLine("• For a higher 1RM: bench 2–3×/week — 1 heavy day (1–3 reps @ 85–95%, RPE 8–9), 1 paused volume day (4×5 @ 75–80%), and 1 close-grip/accessory day.")
                } else {
                    appendLine("• Do you want to improve your 1RM or rep strength?")
                    append("  – 1RM: 2–3×/wk frequency with heavy singles/doubles/triples (85–95%) and competition pauses.\n  – Rep strength: 4×6–8 @ 72–80% + high-volume triceps & upper-back work.")
                }
            }

            CoreLift.DEADLIFT -> buildString {
                appendLine("How to Build a Heavier Deadlift:")
                appendLine("• Best accessories: Deficit Deadlifts (speed off floor), Pause Deadlifts at mid-shin (back position), Block/Rack Pulls & Hip Thrusts (lockout), RDLs, and heavy Rows/Lat Pulldowns.")
                appendLine("• Key cues: Bar over midfoot, pull all slack out with lats locked down before breaking floor, push the floor away with legs, snap hips at knees.")
                if (e1Rm != null) {
                    appendLine("• Your current est. Deadlift 1RM: ~${unit.format(e1Rm)}")
                }
                if (wants1RmDirect) {
                    appendLine("• For a higher 1RM: deadlift heavy 1×/week with 1–3 rep top sets @ 85–93% (RPE 8–8.5) + clean back-off triples at ~78–80% (avoid grinding RPE 10 weekly).")
                } else {
                    appendLine("• Do you want to improve your 1RM or rep strength?")
                    append("  – 1RM: crisp heavy singles/doubles/triples (85–95%, RPE 8–9), 4–5 min rest, manage CNS fatigue.\n  – Rep strength: dead-stop sets of 5–6 @ 72–80% + posterior-chain hypertrophy (RDLs, rows).")
                }
            }

            CoreLift.OHP -> buildString {
                appendLine("How to Build a Stronger Overhead Press:")
                appendLine("• Best accessories: Push Press (overload lockout), Z-Press or Seated DB Press, Close-Grip Bench, Lateral Raises, and Face Pulls.")
                appendLine("• Key cues: Squeeze glutes & quads tight, forearms vertical under bar, clear chin cleanly and push head through at lockout.")
                if (e1Rm != null) {
                    appendLine("• Your current est. OHP 1RM: ~${unit.format(e1Rm)}")
                }
                appendLine("• Do you want to improve your 1RM or rep strength?")
                append("  – 1RM: heavy 1–3 rep sets @ 85–93% + push-press overload.\n  – Rep strength: 4×6–10 @ 70–78% with micro-plates (+1.25 kg jumps).")
            }
        }

        return CoachChatMessage(
            id = now,
            isUser = false,
            text = text,
            quickReplies = sanitize(
                listOf(
                    "Focus on 1RM",
                    "Focus on rep strength",
                    "Fix ${lift.displayName} sticking points",
                    "Build a ${lift.displayName} 1RM peaking workout"
                )
            )
        )
    }

    private fun buildStickingPointReply(
        lift: CoreLift,
        now: Long,
        sanitize: (List<String>) -> List<String>
    ): CoachChatMessage {
        val text = when (lift) {
            CoreLift.SQUAT -> buildString {
                appendLine("Squat Sticking-Point Fixes:")
                appendLine("• Weak out of the hole: 2-sec Pause Squats (70–78%), Pin Squats from parallel, High-Bar / Front Squats for quad drive.")
                appendLine("• Hips shoot up / good-morning squat: Quad strength is lagging behind posterior chain — hit Front Squats, Hack Squats, Bulgarian Split Squats, and cue \"chest up into the bar\".")
                append("• Upper back rounds: Heavy Barbell Rows, Front Squat holds, and stronger 360° bracing.")
            }
            CoreLift.BENCH -> buildString {
                appendLine("Bench Press Sticking-Point Fixes:")
                appendLine("• Stuck off the chest: 2-sec Competition Pause Bench, Spoto Press (1 inch off chest), Dumbbell Bench for pec stretch.")
                appendLine("• Stuck mid-range: Larsen Press (builds raw stability), Pin Press at sticking height, Incline Press.")
                append("• Stuck at lockout: Close-Grip Bench Press, Weighted Dips, Board/Floor Press, and heavy Triceps Extensions.")
            }
            CoreLift.DEADLIFT -> buildString {
                appendLine("Deadlift Sticking-Point Fixes:")
                appendLine("• Slow off the floor: 1–2\" Deficit Deadlifts, Pause Deadlifts 1\" off floor, Front Squats & Leg Press for quad drive.")
                appendLine("• Back rounds past shins: Slow-eccentric RDLs, Bent-Over Rows, Pull-Ups, and pulling slack out before every rep.")
                append("• Weak lockout at knees/hips: Block/Rack Pulls from below knee, Heavy Hip Thrusts, Glute-Ham Raises, and cue \"hips through early\".")
            }
            CoreLift.OHP -> buildString {
                appendLine("Overhead Press Sticking-Point Fixes:")
                appendLine("• Stuck off shoulders: Paused OHP at collarbone, Incline Press, explosive leg-free start.")
                append("• Stuck at forehead/lockout: Pin Press at eye level, Push Press overload, Close-Grip Bench.")
            }
        }
        return CoachChatMessage(
            id = now,
            isUser = false,
            text = text,
            quickReplies = sanitize(
                listOf(
                    "Build a ${lift.displayName} 1RM peaking workout",
                    "Warm-up ramp for ${lift.displayName} 1RM",
                    "Check my RPE % targets"
                )
            )
        )
    }

    private fun buildOneRmOrPowerWorkout(
        coreLift: CoreLift?,
        focusGroup: MuscleGroup,
        isOneRmPeak: Boolean,
        ctx: CoachChatContext
    ): CoachWorkoutBlueprint {
        fun loadFor(name: String, pctOf1Rm: Double, fallbackKg: Double): Double {
            val pr = StatsCalculator.findPersonalRecordFor(name, ctx.stats.personalRecords)
            val e1Rm = pr?.lastEstimatedOneRepMaxKg?.takeIf { it > 0.0 }
                ?: pr?.estimatedOneRepMaxKg?.takeIf { it > 0.0 }
            if (e1Rm != null) return roundPlate(e1Rm * pctOf1Rm)
            val sug = ProgressiveOverloadEngine.findSuggestionFor(name, ctx.suggestions)
            return sug?.takeIf { it.canApply && it.variation == 0 }?.suggestedWeightKg?.takeIf { it > 0.0 }
                ?: StatsCalculator.findPersonalRecordFor(name, ctx.stats.personalRecords)?.lastWeightKg
                ?: fallbackKg
        }

        val targetPct = if (isOneRmPeak) 0.92 else 0.85
        val mainSets = if (isOneRmPeak) 4 else 5
        val mainReps = if (isOneRmPeak) 2 else 3

        return when {
            // Full SBD 1RM Peaking Day when user asks for "1 rep PRs" without naming a single lift
            isOneRmPeak && coreLift == null && focusGroup == MuscleGroup.FULL_BODY -> CoachWorkoutBlueprint(
                title = "1RM PR Peaking Day (SBD)",
                subtitle = "Heavy 1–2 Rep Top Sets @ 90–95% • 3–5 min rest",
                folder = "Powerlifting",
                exercises = listOf(
                    TemplateExerciseDraft("Barbell Squat", MuscleGroup.LEGS, 4, 1, loadFor("Barbell Squat", 0.92, 115.0)),
                    TemplateExerciseDraft("Barbell Bench Press - Medium Grip", MuscleGroup.CHEST, 4, 1, loadFor("Barbell Bench Press", 0.92, 90.0)),
                    TemplateExerciseDraft("Barbell Deadlift", MuscleGroup.BACK, 3, 1, loadFor("Barbell Deadlift", 0.92, 145.0)),
                    TemplateExerciseDraft("Romanian Deadlift", MuscleGroup.LEGS, 2, 6, loadFor("Romanian Deadlift", 0.72, 85.0)),
                    TemplateExerciseDraft("Face Pull", MuscleGroup.SHOULDERS, 3, 15, 25.0)
                )
            )

            coreLift == CoreLift.BENCH || focusGroup == MuscleGroup.CHEST -> CoachWorkoutBlueprint(
                title = if (isOneRmPeak) "Bench 1RM Peaking Day" else "Coach Power Bench Day",
                subtitle = if (isOneRmPeak) "Heavy Singles/Doubles (90–95%) • Pause & Lockout" else "Heavy 5×3 Bench • Triceps • Upper Back",
                folder = "Powerlifting",
                exercises = listOf(
                    TemplateExerciseDraft("Barbell Bench Press - Medium Grip", MuscleGroup.CHEST, mainSets, mainReps, loadFor("Barbell Bench Press", targetPct, 90.0)),
                    TemplateExerciseDraft("Close-Grip Barbell Bench Press", MuscleGroup.ARMS, 3, 4, loadFor("Close-Grip Bench Press", 0.80, 72.5)),
                    TemplateExerciseDraft("Bent Over Barbell Row", MuscleGroup.BACK, 3, 6, loadFor("Barbell Row", 0.78, 75.0)),
                    TemplateExerciseDraft("Dips - Chest Version", MuscleGroup.CHEST, 3, 6, 0.0),
                    TemplateExerciseDraft("Face Pull", MuscleGroup.SHOULDERS, 3, 15, 25.0)
                )
            )

            coreLift == CoreLift.SQUAT || focusGroup == MuscleGroup.LEGS -> CoachWorkoutBlueprint(
                title = if (isOneRmPeak) "Squat 1RM Peaking Day" else "Coach Power Squat Day",
                subtitle = if (isOneRmPeak) "Heavy Singles/Doubles (90–95%) • Quads & Brace" else "Heavy 5×3 Squat • Glutes • Core",
                folder = "Powerlifting",
                exercises = listOf(
                    TemplateExerciseDraft("Barbell Squat", MuscleGroup.LEGS, mainSets, mainReps, loadFor("Barbell Squat", targetPct, 115.0)),
                    TemplateExerciseDraft("Front Barbell Squat", MuscleGroup.LEGS, 3, 4, loadFor("Front Squat", 0.80, 80.0)),
                    TemplateExerciseDraft("Romanian Deadlift", MuscleGroup.LEGS, 3, 6, loadFor("Romanian Deadlift", 0.75, 90.0)),
                    TemplateExerciseDraft("Hanging Leg Raise", MuscleGroup.CORE, 3, 10, 0.0)
                )
            )

            coreLift == CoreLift.DEADLIFT || focusGroup == MuscleGroup.BACK -> CoachWorkoutBlueprint(
                title = if (isOneRmPeak) "Deadlift 1RM Peaking Day" else "Coach Power Deadlift & Back",
                subtitle = if (isOneRmPeak) "Heavy Singles/Doubles (90–95%) • Posterior Chain" else "Heavy 5×3 Deadlift • Rows • Pull-Ups",
                folder = "Powerlifting",
                exercises = listOf(
                    TemplateExerciseDraft("Barbell Deadlift", MuscleGroup.BACK, if (isOneRmPeak) 3 else 5, mainReps, loadFor("Barbell Deadlift", targetPct, 145.0)),
                    TemplateExerciseDraft("Romanian Deadlift", MuscleGroup.LEGS, 3, 5, loadFor("Romanian Deadlift", 0.78, 95.0)),
                    TemplateExerciseDraft("Bent Over Barbell Row", MuscleGroup.BACK, 4, 6, loadFor("Barbell Row", 0.78, 77.5)),
                    TemplateExerciseDraft("Pullups", MuscleGroup.BACK, 3, 6, 0.0)
                )
            )

            else -> CoachWorkoutBlueprint(
                title = if (isOneRmPeak) "OHP 1RM Peaking Day" else "Coach Power Overhead Day",
                subtitle = "Heavy 1–3 Rep Press • Lockout • Upper Back",
                folder = "Powerlifting",
                exercises = listOf(
                    TemplateExerciseDraft("Standing Military Press", MuscleGroup.SHOULDERS, mainSets, mainReps, loadFor("Overhead Press", targetPct, 55.0)),
                    TemplateExerciseDraft("Close-Grip Barbell Bench Press", MuscleGroup.ARMS, 3, 5, loadFor("Close-Grip Bench Press", 0.80, 70.0)),
                    TemplateExerciseDraft("Pullups", MuscleGroup.BACK, 4, 6, 0.0),
                    TemplateExerciseDraft("Face Pull", MuscleGroup.SHOULDERS, 3, 15, 25.0)
                )
            )
        }
    }

    private fun buildHypertrophyWorkout(
        focusGroup: MuscleGroup,
        isHighVolume: Boolean,
        ctx: CoachChatContext
    ): CoachWorkoutBlueprint {
        fun lastWeightFor(name: String, fallbackKg: Double): Double {
            val sug = ProgressiveOverloadEngine.findSuggestionFor(name, ctx.suggestions)
            return sug?.takeIf { it.canApply && it.variation == 0 }?.suggestedWeightKg?.takeIf { it > 0.0 }
                ?: StatsCalculator.findPersonalRecordFor(name, ctx.stats.personalRecords)?.lastWeightKg
                ?: fallbackKg
        }

        return when (focusGroup) {
            MuscleGroup.CHEST -> CoachWorkoutBlueprint(
                title = if (isHighVolume) "Coach High-Volume Chest" else "Coach Chest & Triceps",
                subtitle = "Hypertrophy • 8–12 Reps • Full Stretch",
                folder = "Hypertrophy",
                exercises = listOf(
                    TemplateExerciseDraft("Barbell Bench Press - Medium Grip", MuscleGroup.CHEST, 4, 8, lastWeightFor("Barbell Bench Press", 70.0)),
                    TemplateExerciseDraft("Incline Dumbbell Press", MuscleGroup.CHEST, 4, 10, lastWeightFor("Incline Dumbbell Press", 25.0)),
                    TemplateExerciseDraft("Cable Crossover", MuscleGroup.CHEST, 4, 12, 17.5),
                    TemplateExerciseDraft("Dips - Chest Version", MuscleGroup.CHEST, 3, 10, 0.0),
                    TemplateExerciseDraft("Triceps Pushdown", MuscleGroup.ARMS, 4, 12, lastWeightFor("Triceps Pushdown", 30.0))
                )
            )
            MuscleGroup.BACK -> CoachWorkoutBlueprint(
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
            MuscleGroup.LEGS -> CoachWorkoutBlueprint(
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
            MuscleGroup.SHOULDERS, MuscleGroup.ARMS -> CoachWorkoutBlueprint(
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

    private fun formatBlueprintMessage(
        blueprint: CoachWorkoutBlueprint,
        unit: WeightUnit,
        intro: String? = null
    ): String = buildString {
        if (!intro.isNullOrBlank()) {
            appendLine(intro)
        }
        appendLine("${blueprint.title} (${blueprint.subtitle}):")
        blueprint.exercises.forEach { ex ->
            val load = if (ex.defaultWeightKg > 0.0) " @ ~${unit.format(ex.defaultWeightKg)}" else ""
            appendLine("• ${ex.name} — ${ex.defaultSets}×${ex.defaultReps}$load")
        }
        append("Tap below to launch it now or save it to your Templates.")
    }

    private fun estimate1RmForLift(lift: CoreLift, ctx: CoachChatContext): Double? {
        val keywords = when (lift) {
            CoreLift.SQUAT -> listOf("barbell squat", "squat")
            CoreLift.BENCH -> listOf("barbell bench press", "bench press")
            CoreLift.DEADLIFT -> listOf("barbell deadlift", "deadlift")
            CoreLift.OHP -> listOf("overhead press", "military press")
        }
        for (kw in keywords) {
            val pr = StatsCalculator.findPersonalRecordFor(kw, ctx.stats.personalRecords)
            if (pr != null) {
                val est = pr.lastEstimatedOneRepMaxKg.takeIf { it > 0.0 }
                    ?: pr.estimatedOneRepMaxKg.takeIf { it > 0.0 }
                if (est != null) return est
            }
        }
        return null
    }

    private fun detectCoreLift(lower: String): CoreLift? = when {
        listOf("squat").any { lower.contains(it) } -> CoreLift.SQUAT
        listOf("bench").any { lower.contains(it) } -> CoreLift.BENCH
        listOf("deadlift").any { lower.contains(it) } -> CoreLift.DEADLIFT
        listOf("overhead press", "military press", "ohp", "shoulder press").any { lower.contains(it) } -> CoreLift.OHP
        else -> null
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
            MuscleGroup.CHEST to (thisWeek?.setsByRegion?.get(BodyHeatmapRegion.CHEST) ?: 0.0),
            MuscleGroup.BACK to ((thisWeek?.setsByRegion?.get(BodyHeatmapRegion.LATS) ?: 0.0) + (thisWeek?.setsByRegion?.get(BodyHeatmapRegion.UPPER_BACK) ?: 0.0)),
            MuscleGroup.LEGS to ((thisWeek?.setsByRegion?.get(BodyHeatmapRegion.QUADS) ?: 0.0) + (thisWeek?.setsByRegion?.get(BodyHeatmapRegion.GLUTES_HAMS) ?: 0.0)),
            MuscleGroup.SHOULDERS to (thisWeek?.setsByRegion?.get(BodyHeatmapRegion.SHOULDERS) ?: 0.0)
        )
        return counts.minByOrNull { it.value }?.key ?: MuscleGroup.LEGS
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

    private fun roundPlate(kg: Double): Double {
        if (kg <= 0.0) return 0.0
        val step = if (kg >= 20.0) 2.5 else 1.25
        return ((kg / step).roundToInt() * step).coerceAtLeast(1.25)
    }
}
