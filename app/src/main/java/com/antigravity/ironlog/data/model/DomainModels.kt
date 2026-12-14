package com.antigravity.ironlog.data.model

import kotlin.math.roundToInt

enum class MuscleGroup(val displayName: String, val accentHex: Long, val defaultMet: Double) {
    CHEST("Chest", 0xFF00F0FF, 5.2),
    BACK("Back", 0xFF3B82F6, 5.5),
    LEGS("Legs", 0xFFFCEE0A, 6.0),
    SHOULDERS("Shoulders", 0xFFA855F7, 4.5),
    ARMS("Arms", 0xFFFF2A85, 3.8),
    CORE("Core", 0xFF00FF9D, 4.0),
    CARDIO("Cardio", 0xFFFF5E3A, 8.5),
    FULL_BODY("Full Body", 0xFF22D3EE, 6.0);

    companion object {
        fun fromNameOrDefault(raw: String): MuscleGroup {
            return entries.firstOrNull {
                it.name.equals(raw, ignoreCase = true) ||
                    it.displayName.equals(raw, ignoreCase = true)
            } ?: FULL_BODY
        }

        fun inferFromExerciseName(name: String): MuscleGroup {
            val n = name.lowercase()
            return when {
                listOf("run", "treadmill", "cycling", "bike", "elliptical", "stair", "jump rope", "sprint", "rowing machine")
                    .any { n.contains(it) } -> CARDIO
                listOf("bench", "chest", "pec", "cable crossover", "push-up", "push up", "pushup", "chest dip", "dip (chest)", "incline press", "chest fly", "decline press")
                    .any { n.contains(it) } -> CHEST
                listOf("squat", "leg press", "leg curl", "leg extension", "lunge", "calf", "bulgarian", "hip thrust", "glute", "hamstring", "quad", "hack squat", "rdl", "romanian deadlift", "goblet", "adductor", "abductor", "step-up")
                    .any { n.contains(it) } -> LEGS
                listOf("deadlift", "row", "lat pulldown", "pulldown", "pull-up", "pull up", "pullup", "chin-up", "chin up", "shrug", "back extension", "rack pull", "pullover", "t-bar")
                    .any { n.contains(it) } -> BACK
                listOf("shoulder", "overhead press", "military press", "arnold", "lateral raise", "front raise", "rear delt", "reverse fly", "face pull", "upright row", "deltoid")
                    .any { n.contains(it) } -> SHOULDERS
                listOf("curl", "tricep", "bicep", "skull", "pushdown", "hammer", "preacher", "forearm", "wrist", "kickback", "french press", "close grip", "dip")
                    .any { n.contains(it) } -> ARMS
                listOf("plank", "crunch", "sit-up", "sit up", "leg raise", "russian twist", "ab ", "abs", "torso rotation", "woodchop", "pallof", "dead bug", "hanging knee", "v-up", "oblique")
                    .any { n.contains(it) } -> CORE
                else -> FULL_BODY
            }
        }
    }
}

enum class BodyHeatmapRegion(
    val displayName: String,
    val parentGroup: MuscleGroup,
    val isFront: Boolean,
    val isBack: Boolean
) {
    CHEST("Chest", MuscleGroup.CHEST, isFront = true, isBack = false),
    SHOULDERS("Shoulders", MuscleGroup.SHOULDERS, isFront = true, isBack = true),
    BICEPS("Biceps", MuscleGroup.ARMS, isFront = true, isBack = false),
    TRICEPS("Triceps", MuscleGroup.ARMS, isFront = false, isBack = true),
    ABS("Abs & Core", MuscleGroup.CORE, isFront = true, isBack = false),
    UPPER_BACK("Upper Back / Traps", MuscleGroup.BACK, isFront = false, isBack = true),
    LATS("Lats / Mid Back", MuscleGroup.BACK, isFront = false, isBack = true),
    QUADS("Quads", MuscleGroup.LEGS, isFront = true, isBack = false),
    GLUTES_HAMS("Glutes & Hamstrings", MuscleGroup.LEGS, isFront = false, isBack = true),
    CALVES("Calves", MuscleGroup.LEGS, isFront = true, isBack = true);

    companion object {
        private val coreBracingCompounds = listOf(
            "squat", "deadlift", "romanian deadlift", "rdl", "overhead press",
            "military press", "barbell row", "bent over", "pendlay", "clean",
            "snatch", "pull-up", "pull up", "chin-up", "chin up", "kettlebell swing",
            "farmer", "thruster", "front squat", "good morning", "lunge"
        )

        fun isHeavyCoreCompound(exerciseName: String): Boolean {
            val n = exerciseName.lowercase()
            return coreBracingCompounds.any { n.contains(it) } &&
                !n.contains("machine") && !n.contains("smith")
        }

        /**
         * Classifies an exercise into weighted anatomical heatmap regions.
         * Heavy free-weight compound lifts (Squat, Deadlift, OHP, Barbell Rows, Pull-Ups)
         * also credit Abs & Core (0.5 set weight per working set) for heavy trunk bracing.
         */
        fun classifyWeighted(
            exerciseName: String,
            primaryMuscle: String = "",
            muscleGroup: MuscleGroup = MuscleGroup.inferFromExerciseName(exerciseName)
        ): List<Pair<BodyHeatmapRegion, Double>> {
            val n = exerciseName.lowercase()
            val pm = primaryMuscle.lowercase()
            val primary = when {
                pm.contains("calf") || n.contains("calf") -> listOf(CALVES to 1.0)
                pm.contains("hamstring") || pm.contains("glute") ||
                    listOf("leg curl", "romanian deadlift", "rdl", "hip thrust", "glute", "hamstring", "stiff-leg")
                        .any { n.contains(it) } -> listOf(GLUTES_HAMS to 1.0)
                pm.contains("quad") ||
                    listOf("leg extension", "front squat", "hack squat", "sissy squat", "lunge", "bulgarian")
                        .any { n.contains(it) } -> listOf(QUADS to 1.0)
                n.contains("squat") || n.contains("leg press") -> listOf(QUADS to 1.0, GLUTES_HAMS to 0.75)
                n.contains("deadlift") -> listOf(GLUTES_HAMS to 1.0, LATS to 0.75, UPPER_BACK to 0.75)
                pm.contains("tricep") ||
                    listOf("tricep", "pushdown", "skull", "french press", "kickback", "dip")
                        .any { n.contains(it) } -> listOf(TRICEPS to 1.0)
                pm.contains("bicep") || pm.contains("forearm") ||
                    listOf("curl", "bicep", "hammer", "preacher", "forearm", "wrist")
                        .any { n.contains(it) } -> listOf(BICEPS to 1.0)
                pm.contains("trap") || pm.contains("neck") ||
                    listOf("shrug", "face pull", "reverse fly", "rear delt", "upright row", "t-bar")
                        .any { n.contains(it) } -> listOf(UPPER_BACK to 1.0, SHOULDERS to 0.5)
                pm.contains("lat") || pm.contains("middle back") || pm.contains("lower back") ||
                    listOf("pulldown", "pull-up", "pull up", "chin-up", "row", "pullover")
                        .any { n.contains(it) } -> listOf(LATS to 1.0, UPPER_BACK to 0.6)
                muscleGroup == MuscleGroup.CHEST -> listOf(CHEST to 1.0)
                muscleGroup == MuscleGroup.SHOULDERS -> listOf(SHOULDERS to 1.0)
                muscleGroup == MuscleGroup.CORE -> listOf(ABS to 1.0)
                muscleGroup == MuscleGroup.LEGS -> listOf(QUADS to 1.0, GLUTES_HAMS to 0.75)
                muscleGroup == MuscleGroup.BACK -> listOf(LATS to 1.0, UPPER_BACK to 0.6)
                muscleGroup == MuscleGroup.ARMS -> listOf(BICEPS to 0.8, TRICEPS to 0.8)
                else -> listOf(ABS to 0.8, QUADS to 0.8)
            }.toMutableList()

            // Heavy compound bracing credit for Abs & Core
            if (isHeavyCoreCompound(exerciseName) && primary.none { it.first == ABS }) {
                primary.add(ABS to 0.6)
            }
            return primary
        }

        fun classify(
            exerciseName: String,
            primaryMuscle: String = "",
            muscleGroup: MuscleGroup = MuscleGroup.inferFromExerciseName(exerciseName)
        ): List<BodyHeatmapRegion> = classifyWeighted(exerciseName, primaryMuscle, muscleGroup).map { it.first }
    }
}

enum class CalorieGoalMode(val label: String, val deltaKcal: Int) {
    AGGRESSIVE_CUT("Hard Cut", -500),
    CUT("Cut", -300),
    MAINTENANCE("Maintain", 0),
    LEAN_BULK("Lean Bulk", 250),
    BULK("Bulk", 500);

    val isCut: Boolean get() = deltaKcal < 0
    val isBulk: Boolean get() = deltaKcal > 0

    companion object {
        fun fromName(raw: String?): CalorieGoalMode =
            entries.firstOrNull { it.name == raw } ?: MAINTENANCE
    }
}

enum class ThemeMode(val label: String, val swatchHex: Long) {
    BLOOD_RED("Crimson Red", 0xFFFF1E3C),
    CYBER_CYAN("Cyber Cyan", 0xFF00F0FF),
    TOXIC_GREEN("Toxic Green", 0xFF00FF66),
    NEON_PURPLE("Royal Purple", 0xFFA855F7),
    SOLAR_GOLD("Solar Gold", 0xFFFFB800),
    LIGHT("Cyber Light", 0xFF007A8C),
    SYSTEM("System", 0xFF64748B);

    companion object {
        fun fromName(raw: String?): ThemeMode {
            if (raw == "DARK") return CYBER_CYAN
            return entries.firstOrNull { it.name == raw } ?: BLOOD_RED
        }
    }
}

enum class WeightUnit(val symbol: String, val kgToUnitFactor: Double) {
    KG("kg", 1.0),
    LB("lb", 2.2046226218);

    fun fromKg(kg: Double): Double = kg * kgToUnitFactor

    fun toKg(value: Double): Double = value / kgToUnitFactor

    fun format(kg: Double): String {
        val converted = fromKg(kg)
        val rounded = (converted * 10.0).roundToInt() / 10.0
        return if (rounded % 1.0 == 0.0) {
            "${rounded.toInt()} $symbol"
        } else {
            "$rounded $symbol"
        }
    }

    fun formatInput(kg: Double): String {
        if (kg == 0.0) return ""
        val converted = fromKg(kg)
        val rounded = (converted * 10.0).roundToInt() / 10.0
        return if (rounded % 1.0 == 0.0) rounded.toInt().toString() else rounded.toString()
    }

    companion object {
        fun fromName(raw: String?): WeightUnit =
            entries.firstOrNull { it.name == raw } ?: KG
    }
}

data class UserPreferences(
    val athleteName: String = "RPE 11 ATHLETE",
    val themeMode: ThemeMode = ThemeMode.BLOOD_RED,
    val weightUnit: WeightUnit = WeightUnit.KG,
    val defaultRestSeconds: Int = 90,
    val autoStartRestTimer: Boolean = true,
    val manualStepsToday: Int = 6500,
    val calorieGoalMode: CalorieGoalMode = CalorieGoalMode.MAINTENANCE,
    val customCalorieDelta: Int? = null,
    val weeklyWorkoutGoal: Int = 4,
    val profilePinnedLifts: List<String> = listOf(
        "Bench Press",
        "Squat",
        "Deadlift"
    ),
    val profilePinnedAchievements: List<String> = emptyList()
)

data class TemplateExerciseDraft(
    val name: String,
    val muscleGroup: MuscleGroup,
    val defaultSets: Int = 3,
    val defaultReps: Int = 10,
    val defaultWeightKg: Double = 20.0
)
