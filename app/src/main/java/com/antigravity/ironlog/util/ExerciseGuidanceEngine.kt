package com.antigravity.ironlog.util

import com.antigravity.ironlog.data.local.ExerciseCatalogEntity
import com.antigravity.ironlog.data.model.MuscleGroup
import com.antigravity.ironlog.data.model.WeightUnit
import java.util.Locale
import kotlin.math.roundToInt

enum class ExerciseLoadTier(val label: String) {
    HEAVY_COMPOUND("Heavy Compound"),
    MODERATE_COMPOUND("Compound"),
    ISOLATION("Isolation / Small Muscle")
}

data class ExerciseGuidance(
    val tier: ExerciseLoadTier,
    val repRangeLabel: String,
    val lightLoadLabel: String,
    val heavyLoadLabel: String,
    val loadAdvice: String,
    val defaultCues: List<String>,
    val formulaUsed: OneRepMaxFormula
)

object ExerciseGuidanceEngine {

    private val heavyCompoundKeywords = listOf(
        "squat", "deadlift", "bench press", "overhead press", "military press",
        "barbell row", "bent over row", "pendlay", "leg press", "hack squat",
        "romanian deadlift", "rdl", "clean", "snatch", "pull-up", "pull up", "chin-up", "dip"
    )

    private val smallIsolationKeywords = listOf(
        "curl", "bicep", "tricep", "pushdown", "lateral raise", "front raise",
        "rear delt", "reverse fly", "face pull", "fly", "crossover", "calf",
        "forearm", "wrist", "kickback", "skull", "extension", "crunch", "plank", "twist", "leg raise"
    )

    fun buildGuidance(
        exercise: ExerciseCatalogEntity,
        userBodyWeightKg: Double,
        userPr: ExercisePersonalRecord?,
        weightUnit: WeightUnit
    ): ExerciseGuidance {
        val n = exercise.name.lowercase(Locale.US)
        val group = MuscleGroup.fromNameOrDefault(exercise.muscleGroup)
        val formula = StatsCalculator.selectOneRepMaxFormula(exercise.name, exercise)

        val tier = when {
            heavyCompoundKeywords.any { n.contains(it) } -> ExerciseLoadTier.HEAVY_COMPOUND
            smallIsolationKeywords.any { n.contains(it) } -> ExerciseLoadTier.ISOLATION
            exercise.isCompound && group in setOf(MuscleGroup.LEGS, MuscleGroup.BACK, MuscleGroup.CHEST) ->
                ExerciseLoadTier.HEAVY_COMPOUND
            exercise.isCompound -> ExerciseLoadTier.MODERATE_COMPOUND
            else -> ExerciseLoadTier.ISOLATION
        }

        val isLateralOrCore = n.contains("lateral raise") || group == MuscleGroup.CORE || n.contains("face pull")

        val repRangeLabel = when (tier) {
            ExerciseLoadTier.HEAVY_COMPOUND -> "3–8 reps"
            ExerciseLoadTier.MODERATE_COMPOUND -> "6–10 reps"
            ExerciseLoadTier.ISOLATION -> if (isLateralOrCore) "10–15 reps" else "8–12 reps"
        }

        val lastWeight = userPr?.lastWeightKg ?: 0.0
        val lastReps = userPr?.lastReps ?: 0
        val lastSession1Rm = userPr?.lastEstimatedOneRepMaxKg
        val (lightKg, heavyKg, basisNote) = if (userPr != null && lastWeight > 0.0 && lastReps > 0) {
            val lastRef = "${weightUnit.format(lastWeight)} × $lastReps"
            val step = plateStep(lastWeight)
            val (rawLight, rawHeavy, note) = when (tier) {
                ExerciseLoadTier.HEAVY_COMPOUND -> {
                    val heavy = if (lastReps >= 6) roundPlate(lastWeight + step) else roundPlate(lastWeight)
                    val light = roundPlate(lastWeight * 0.85)
                    Triple(light, heavy, "Based on your last session ($lastRef • est. 1RM ${weightUnit.format(lastSession1Rm ?: lastWeight)})")
                }
                ExerciseLoadTier.MODERATE_COMPOUND -> {
                    val heavy = if (lastReps >= 9) roundPlate(lastWeight + step) else roundPlate(lastWeight)
                    val light = roundPlate(lastWeight * 0.85)
                    Triple(light, heavy, "Based on your last session ($lastRef • est. 1RM ${weightUnit.format(lastSession1Rm ?: lastWeight)})")
                }
                ExerciseLoadTier.ISOLATION -> {
                    val heavy = if (lastReps >= 12) roundPlate(lastWeight + step) else roundPlate(lastWeight)
                    val light = roundPlate(lastWeight * 0.82)
                    Triple(light, heavy, "Controlled hypertrophy load from your last session ($lastRef)")
                }
            }
            val safeHeavy = maxOf(rawHeavy, roundPlate(lastWeight))
            val safeLight = if (rawLight >= safeHeavy) {
                (safeHeavy - step).coerceAtLeast(1.25)
            } else {
                rawLight
            }
            Triple(safeLight, safeHeavy, note)
        } else {
            val bw = userBodyWeightKg.coerceIn(45.0, 140.0)
            val isBodyweightOnly = exercise.equipment.lowercase() in setOf("body only", "bodyweight", "none")
            if (isBodyweightOnly) {
                Triple(0.0, 0.0, "Bodyweight movement — focus on strict full range of motion")
            } else {
                when (tier) {
                    ExerciseLoadTier.HEAVY_COMPOUND -> Triple(
                        roundPlate(bw * 0.55),
                        roundPlate(bw * 0.85),
                        "Starting heavy compound benchmark for ${weightUnit.format(bw)} bodyweight"
                    )
                    ExerciseLoadTier.MODERATE_COMPOUND -> Triple(
                        roundPlate(bw * 0.35),
                        roundPlate(bw * 0.55),
                        "Moderate compound benchmark for ${weightUnit.format(bw)} bodyweight"
                    )
                    ExerciseLoadTier.ISOLATION -> Triple(
                        roundPlate(bw * 0.10),
                        roundPlate(bw * 0.20),
                        "Keep light-to-moderate load with strict tempo (no swinging)"
                    )
                }
            }
        }

        val lightLabel = if (lightKg <= 0.0) "Bodyweight" else weightUnit.format(lightKg)
        val heavyLabel = if (heavyKg <= 0.0) "Weighted" else weightUnit.format(heavyKg)

        val shortBasis = if (userPr != null && lastWeight > 0.0 && lastReps > 0) {
            "Last: ${weightUnit.format(lastWeight)} × $lastReps"
        } else {
            basisNote
        }

        val advice = when (tier) {
            ExerciseLoadTier.HEAVY_COMPOUND ->
                "Heavy compound • 3–8 reps • 2–3 min rest • $shortBasis"
            ExerciseLoadTier.MODERATE_COMPOUND ->
                "Compound • 6–10 reps • 90–120s rest • $shortBasis"
            ExerciseLoadTier.ISOLATION ->
                "Isolation • $repRangeLabel • 60–90s rest • Strict control • $shortBasis"
        }

        val cues = buildConciseCues(exercise.name, exercise.instructions, group, tier)

        return ExerciseGuidance(
            tier = tier,
            repRangeLabel = repRangeLabel,
            lightLoadLabel = lightLabel,
            heavyLoadLabel = heavyLabel,
            loadAdvice = advice,
            defaultCues = cues,
            formulaUsed = formula
        )
    }

    /**
     * Produces 3–4 short, high-signal cues (no walls of text).
     * Uses sharp curated cues for core lifts and condenses long DB paragraphs into scannable steps.
     */
    private fun buildConciseCues(
        name: String,
        rawInstructions: String,
        group: MuscleGroup,
        tier: ExerciseLoadTier
    ): List<String> {
        val n = name.lowercase(Locale.US)
        val curated: List<String>? = when {
            n.contains("bulgarian") || n.contains("split squat") -> listOf(
                "Elevate back foot, keep front shin nearly vertical, torso slightly leaned.",
                "Drop straight down until back knee nears floor; drive through front midfoot.",
                "Squeeze glute and quad at the top without locking the knee."
            )
            n.contains("front squat") -> listOf(
                "Rack bar across front delts with elbows high and torso upright.",
                "Brace core hard, break at knees and hips to full depth.",
                "Drive elbows up out of the hole to keep the bar over midfoot."
            )
            n.contains("squat") -> listOf(
                "Brace 360° core, grip the bar tight, keep weight balanced over midfoot.",
                "Sit between your hips to parallel or deeper; knees track over toes.",
                "Drive hard through full foot, extending hips and knees together."
            )
            n.contains("romanian deadlift") || n.contains("rdl") -> listOf(
                "Soft knee bend; push hips straight back keeping bar shaved against thighs.",
                "Stop once hamstrings hit a deep stretch — never round your lower back.",
                "Drive hips forward explosively to lock out and squeeze glutes."
            )
            n.contains("deadlift") -> listOf(
                "Bar over midfoot; pull slack out of the bar with lats locked down.",
                "Brace hard and push the floor away with your legs off the ground.",
                "Snap hips through once the bar passes your knees — don't hyperextend."
            )
            n.contains("incline") && (n.contains("bench") || n.contains("press")) -> listOf(
                "Set bench 25–35°, pin shoulder blades back and down.",
                "Lower with control to upper chest; elbows ~45° from torso.",
                "Press up smoothly to full lockout without losing upper-back tightness."
            )
            n.contains("bench press") -> listOf(
                "Retract shoulder blades, light arch, feet planted firmly for leg drive.",
                "Lower bar under control to lower chest with elbows ~45°.",
                "Drive bar up and slightly back toward the rack until locked out."
            )
            n.contains("overhead press") || n.contains("military press") -> listOf(
                "Squeeze glutes and brace abs tight — avoid leaning back.",
                "Press straight up past your face, pushing head slightly through at top.",
                "Lower with control to collarbone height before the next rep."
            )
            n.contains("pull-up") || n.contains("pull up") || n.contains("chin-up") -> listOf(
                "Start from a full dead hang with shoulders pulled down away from ears.",
                "Drive elbows down to your ribs until chin clears the bar.",
                "Lower under control for 2 seconds — no kipping or swinging."
            )
            n.contains("lat pulldown") -> listOf(
                "Slight lean back, chest proud, pull shoulders down first.",
                "Pull bar to upper chest by driving elbows down toward your hips.",
                "Control the stretch all the way up without shrugging."
            )
            n.contains("row") -> listOf(
                "Brace torso flat and still — zero lower-back jerking.",
                "Pull weight toward lower ribs/hips by driving elbows back.",
                "Pause 1 second at peak squeeze, then stretch fully on the way down."
            )
            n.contains("lateral raise") -> listOf(
                "Slight forward lean, soft elbows; raise dumbbells slightly in front of torso.",
                "Lead with elbows up to shoulder height — keep traps relaxed.",
                "Lower slowly for 2–3 seconds to keep tension on side delts."
            )
            n.contains("bicep") || (n.contains("curl") && group == MuscleGroup.ARMS) -> listOf(
                "Pin elbows at your sides and keep torso completely still.",
                "Curl smoothly and squeeze hard at peak flexion.",
                "Lower slowly to a full stretch at the bottom."
            )
            n.contains("pushdown") || n.contains("tricep") || n.contains("skull") -> listOf(
                "Lock upper arms in place so only your elbows hinge.",
                "Extend to a full, hard tricep lockout and brief pause.",
                "Control the return until forearms hit full stretch."
            )
            n.contains("dip") -> listOf(
                "Depress shoulders; lean slightly forward for chest or stay upright for triceps.",
                "Lower smoothly until upper arms reach at least parallel.",
                "Press back to lockout while keeping core braced."
            )
            n.contains("leg press") -> listOf(
                "Keep lower back and hips glued flat against the pad the entire set.",
                "Lower sled deeply under control without butt lifting off.",
                "Drive through midfoot to near-lockout (never snap knees straight)."
            )
            else -> null
        }
        if (curated != null) return curated

        // Condense raw database instructions into <= 4 short, clean cues
        val fillerRegex = Regex(
            "(?i)(this will be your starting position\\.?|repeat for the recommended.*|this exercise is best performed.*|tip:.*|caution:.*|variation:.*|to begin,?\\s*)"
        )
        val condensed = rawInstructions
            .lines()
            .flatMap { it.split(Regex("(?<=[.!?])\\s+")) }
            .map { it.replace(fillerRegex, "").trim() }
            .filter { it.length >= 16 }
            .map { sentence ->
                val clean = sentence.replaceFirstChar { c -> c.uppercaseChar() }
                if (clean.length <= 105) clean
                else clean.take(102).substringBeforeLast(' ').trimEnd(',', ';') + "."
            }
            .distinct()
            .take(4)

        return condensed.ifEmpty { fallbackCuesFor(group, tier) }
    }

    private fun fallbackCuesFor(group: MuscleGroup, tier: ExerciseLoadTier): List<String> {
        val coreCue = if (tier == ExerciseLoadTier.HEAVY_COMPOUND) {
            "Brace core hard and keep a neutral spine every rep."
        } else {
            "Lock torso still — zero momentum or swinging."
        }
        val groupCue = when (group) {
            MuscleGroup.CHEST -> "Pin shoulder blades back; lower with a 2-sec controlled eccentric."
            MuscleGroup.BACK -> "Drive through elbows and pause 1 sec at peak squeeze."
            MuscleGroup.LEGS -> "Balance over midfoot, knees over toes, hit full depth."
            MuscleGroup.SHOULDERS -> "Keep traps relaxed; lead with elbows and control the negative."
            MuscleGroup.ARMS -> "Keep upper arms pinned; squeeze hard at top and stretch fully."
            MuscleGroup.CORE -> "Exhale hard on contraction and keep ribs tucked down."
            else -> "Use full range of motion and controlled tempo on every rep."
        }
        return listOf(coreCue, groupCue, "Leave 1–2 reps in reserve with clean form.")
    }

    private fun plateStep(kg: Double): Double = if (kg >= 20.0) 2.5 else 1.25

    private fun roundPlate(kg: Double): Double {
        if (kg <= 0.0) return 0.0
        val step = plateStep(kg)
        return ((kg / step).roundToInt() * step).coerceAtLeast(1.25)
    }
}
