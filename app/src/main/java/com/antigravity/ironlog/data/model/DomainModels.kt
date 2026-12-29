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
         * Classifies an exercise into anatomically weighted muscle regions (0.0..1.0):
         *  - 0.85..1.00 = Primary mover (e.g. Quads 100% + Glutes 90% on Squats)
         *  - 0.55..0.84 = Synergist (e.g. Triceps 80% + Front Delts 70% on Bench)
         *  - <0.55      = Stabilizer
         * Movement-pattern rules run BEFORE generic single-muscle fallbacks so compound lifts
         * never downgrade prime movers like glutes or lats to stabilizers.
         */
        fun classifyWeighted(
            exerciseName: String,
            primaryMuscle: String = "",
            muscleGroup: MuscleGroup = MuscleGroup.inferFromExerciseName(exerciseName)
        ): List<Pair<BodyHeatmapRegion, Double>> {
            val n = exerciseName.lowercase()
            val pm = primaryMuscle.lowercase()

            val primary: MutableList<Pair<BodyHeatmapRegion, Double>> = when {
                // --- Lower Body Compounds ---
                n.contains("bulgarian") || n.contains("lunge") || n.contains("split squat") || n.contains("step-up") || n.contains("step up") ->
                    mutableListOf(QUADS to 1.0, GLUTES_HAMS to 0.95, ABS to 0.60, CALVES to 0.40)

                n.contains("front squat") || n.contains("hack squat") || n.contains("goblet squat") ->
                    mutableListOf(QUADS to 1.0, GLUTES_HAMS to 0.85, ABS to 0.70, CALVES to 0.40)

                n.contains("squat") ->
                    mutableListOf(QUADS to 1.0, GLUTES_HAMS to 0.90, ABS to 0.65, CALVES to 0.40)

                n.contains("leg press") ->
                    mutableListOf(QUADS to 1.0, GLUTES_HAMS to 0.85, CALVES to 0.40)

                n.contains("romanian deadlift") || n.contains("rdl") || n.contains("stiff-leg") || n.contains("stiff leg") || n.contains("good morning") ->
                    mutableListOf(GLUTES_HAMS to 1.0, LATS to 0.70, UPPER_BACK to 0.65, ABS to 0.65)

                n.contains("sumo deadlift") ->
                    mutableListOf(GLUTES_HAMS to 1.0, QUADS to 0.85, LATS to 0.80, UPPER_BACK to 0.80, ABS to 0.75)

                n.contains("deadlift") || n.contains("rack pull") ->
                    mutableListOf(GLUTES_HAMS to 1.0, LATS to 0.85, UPPER_BACK to 0.85, QUADS to 0.70, ABS to 0.75)

                n.contains("hip thrust") || n.contains("glute bridge") || n.contains("kickback") && n.contains("glute") ->
                    mutableListOf(GLUTES_HAMS to 1.0, QUADS to 0.55, ABS to 0.55)

                n.contains("leg extension") || n.contains("sissy squat") ->
                    mutableListOf(QUADS to 1.0, ABS to 0.35)

                n.contains("leg curl") || n.contains("hamstring curl") || n.contains("nordic") ->
                    mutableListOf(GLUTES_HAMS to 1.0, CALVES to 0.45)

                pm.contains("calf") || n.contains("calf") ->
                    mutableListOf(CALVES to 1.0)

                // --- Olympic / Full-Body Explosive ---
                listOf("clean", "snatch", "thruster", "kettlebell swing").any { n.contains(it) } ->
                    mutableListOf(GLUTES_HAMS to 0.95, QUADS to 0.90, UPPER_BACK to 0.85, SHOULDERS to 0.80, ABS to 0.75)

                // --- Chest & Pushing Compounds ---
                (n.contains("close-grip") || n.contains("close grip")) && n.contains("bench") ->
                    mutableListOf(TRICEPS to 1.0, CHEST to 0.85, SHOULDERS to 0.65)

                n.contains("incline") && (n.contains("bench") || n.contains("press")) ->
                    mutableListOf(CHEST to 1.0, SHOULDERS to 0.80, TRICEPS to 0.75)

                n.contains("bench") || n.contains("chest press") || n.contains("floor press") ->
                    mutableListOf(CHEST to 1.0, TRICEPS to 0.80, SHOULDERS to 0.70)

                n.contains("push-up") || n.contains("push up") || n.contains("pushup") ->
                    mutableListOf(CHEST to 1.0, TRICEPS to 0.80, SHOULDERS to 0.65, ABS to 0.60)

                n.contains("dip") ->
                    mutableListOf(TRICEPS to 0.95, CHEST to 0.90, SHOULDERS to 0.70)

                n.contains("chest fly") || n.contains("pec deck") || n.contains("cable crossover") || (n.contains("fly") && muscleGroup == MuscleGroup.CHEST) ->
                    mutableListOf(CHEST to 1.0, SHOULDERS to 0.55)

                // --- Overhead & Shoulders ---
                listOf("overhead press", "military press", "shoulder press", "arnold", "push press", "landmine press").any { n.contains(it) } ->
                    mutableListOf(SHOULDERS to 1.0, TRICEPS to 0.80, UPPER_BACK to 0.60, ABS to 0.65)

                listOf("face pull", "rear delt", "reverse fly", "band pull-apart", "pull apart").any { n.contains(it) } ->
                    mutableListOf(SHOULDERS to 1.0, UPPER_BACK to 0.85, LATS to 0.50)

                n.contains("lateral raise") || n.contains("front raise") || n.contains("upright row") ->
                    mutableListOf(SHOULDERS to 1.0, UPPER_BACK to 0.50)

                // --- Back & Pulling Compounds ---
                n.contains("chin-up") || n.contains("chin up") ->
                    mutableListOf(LATS to 1.0, BICEPS to 0.90, UPPER_BACK to 0.75, ABS to 0.60)

                n.contains("pull-up") || n.contains("pull up") || n.contains("pullup") ->
                    mutableListOf(LATS to 1.0, UPPER_BACK to 0.80, BICEPS to 0.80, ABS to 0.60)

                n.contains("pulldown") || n.contains("pullover") ->
                    mutableListOf(LATS to 1.0, UPPER_BACK to 0.70, BICEPS to 0.75)

                listOf("barbell row", "bent over", "pendlay", "t-bar", "t bar", "meadows").any { n.contains(it) } ->
                    mutableListOf(LATS to 1.0, UPPER_BACK to 0.90, BICEPS to 0.75, SHOULDERS to 0.65, ABS to 0.60)

                n.contains("row") ->
                    mutableListOf(LATS to 1.0, UPPER_BACK to 0.90, BICEPS to 0.75, SHOULDERS to 0.65)

                n.contains("shrug") ->
                    mutableListOf(UPPER_BACK to 1.0, SHOULDERS to 0.45)

                n.contains("back extension") || n.contains("hyperextension") ->
                    mutableListOf(GLUTES_HAMS to 0.90, LATS to 0.80, ABS to 0.55)

                // --- Arms Isolations ---
                listOf("tricep", "pushdown", "skull", "french press", "kickback", "overhead extension").any { n.contains(it) } ->
                    mutableListOf(TRICEPS to 1.0, SHOULDERS to 0.35)

                listOf("curl", "bicep", "hammer", "preacher", "forearm", "wrist").any { n.contains(it) } ->
                    mutableListOf(BICEPS to 1.0, SHOULDERS to 0.30)

                // --- Core ---
                listOf("plank", "ab wheel", "rollout", "hanging leg", "hanging knee", "dragon flag").any { n.contains(it) } ->
                    mutableListOf(ABS to 1.0, SHOULDERS to 0.45)

                listOf("crunch", "sit-up", "sit up", "leg raise", "russian twist", "woodchop", "pallof", "dead bug", "v-up", "oblique").any { n.contains(it) } ->
                    mutableListOf(ABS to 1.0)

                // --- Generic Primary Muscle / Group Fallbacks ---
                pm.contains("glute") || pm.contains("hamstring") -> mutableListOf(GLUTES_HAMS to 1.0, QUADS to 0.55)
                pm.contains("quad") -> mutableListOf(QUADS to 1.0, GLUTES_HAMS to 0.70)
                pm.contains("tricep") -> mutableListOf(TRICEPS to 1.0)
                pm.contains("bicep") || pm.contains("forearm") -> mutableListOf(BICEPS to 1.0)
                pm.contains("trap") || pm.contains("neck") -> mutableListOf(UPPER_BACK to 1.0, SHOULDERS to 0.50)
                pm.contains("lat") || pm.contains("middle back") || pm.contains("lower back") -> mutableListOf(LATS to 1.0, UPPER_BACK to 0.75)
                pm.contains("chest") || muscleGroup == MuscleGroup.CHEST -> mutableListOf(CHEST to 1.0, TRICEPS to 0.65, SHOULDERS to 0.60)
                pm.contains("shoulder") || muscleGroup == MuscleGroup.SHOULDERS -> mutableListOf(SHOULDERS to 1.0, TRICEPS to 0.55)
                pm.contains("abdom") || muscleGroup == MuscleGroup.CORE -> mutableListOf(ABS to 1.0)
                muscleGroup == MuscleGroup.LEGS -> mutableListOf(QUADS to 1.0, GLUTES_HAMS to 0.85)
                muscleGroup == MuscleGroup.BACK -> mutableListOf(LATS to 1.0, UPPER_BACK to 0.80, BICEPS to 0.65)
                muscleGroup == MuscleGroup.ARMS -> mutableListOf(BICEPS to 0.85, TRICEPS to 0.85)
                else -> mutableListOf(ABS to 0.8, QUADS to 0.8)
            }

            // Heavy compound bracing credit for Abs & Core if not already credited
            if (isHeavyCoreCompound(exerciseName) && primary.none { it.first == ABS }) {
                primary.add(ABS to 0.65)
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

enum class SetCompletionAnimationStyle(
    val key: String,
    val label: String,
    val stamp: String
) {
    HELLFIRE_SKULL(
        key = "hellfire-skull",
        label = "Hellfire Skull Rush",
        stamp = "CARNAGE"
    ),
    IRON_CRUSH(
        key = "iron-crush",
        label = "Iron Crush",
        stamp = "CRUSHED"
    ),
    SCREEN_IGNITION(
        key = "screen-ignition",
        label = "Screen Ignition",
        stamp = "IGNITED"
    ),
    CYBERPUNK_MELTDOWN(
        key = "cyberpunk-meltdown",
        label = "Cyberpunk Meltdown",
        stamp = "OVERDRIVE"
    ),
    SONIC_DETONATION(
        key = "sonic-detonation",
        label = "Sonic Detonation",
        stamp = "SONIC BOOM"
    ),
    PINK_SUPERNOVA(
        key = "pink-supernova",
        label = "Pink Supernova",
        stamp = "SUPERNOVA"
    ),
    ANIME_CHEER(
        key = "anime-cheer",
        label = "Anime Cheer",
        stamp = "YAY!"
    ),
    BLAST_DOOR(
        key = "blast-door",
        label = "Blast Door Containment",
        stamp = "SECURED"
    ),
    GAMIFIED_TOAST(
        key = "gamified",
        label = "Gamified Overdrive",
        stamp = "COMPLETE"
    ),
    LASER_X_OUT(
        key = "x-out",
        label = "Laser X-Out",
        stamp = "X-ED OUT"
    );

    /**
     * Each animation always plays the sound effect belonging to its own theme,
     * regardless of the user's active UI theme.
     */
    val soundTheme: ThemeMode
        get() = when (this) {
            HELLFIRE_SKULL, IRON_CRUSH, SCREEN_IGNITION -> ThemeMode.ABYSSAL_METAL
            PINK_SUPERNOVA, ANIME_CHEER -> ThemeMode.PASTEL_POP
            CYBERPUNK_MELTDOWN, SONIC_DETONATION, BLAST_DOOR, GAMIFIED_TOAST, LASER_X_OUT -> ThemeMode.CYBERPUNK
        }

    companion object {
        fun fromName(raw: String?): SetCompletionAnimationStyle = when (raw) {
            "HEAVY_SLAM", "heavy" -> IRON_CRUSH
            "FLAME_BOLT_BADGE", "flame-bolt" -> SCREEN_IGNITION
            "CYBERPUNK_OVERDRIVE", "cyberpunk-overdrive" -> CYBERPUNK_MELTDOWN
            "RIPPLE_HAPTIC", "ripple" -> SONIC_DETONATION
            "CONFETTI", "confetti" -> PINK_SUPERNOVA
            else -> entries.firstOrNull { it.name == raw || it.key == raw } ?: GAMIFIED_TOAST
        }
    }
}

enum class CompletionAnimationMode(val label: String) {
    THEME_DEFAULT("Theme Default"),
    RANDOM("Random All"),
    CUSTOM_POOL("Selected");

    companion object {
        fun fromName(raw: String?): CompletionAnimationMode = when (raw) {
            "SINGLE" -> CUSTOM_POOL
            else -> entries.firstOrNull { it.name == raw } ?: THEME_DEFAULT
        }
    }
}

enum class ThemeMode(
    val dataThemeId: String,
    val label: String,
    val tagline: String,
    val swatchHex: Long,
    val defaultAnimation: SetCompletionAnimationStyle
) {
    CYBERPUNK(
        dataThemeId = "cyberpunk",
        label = "Cyberpunk",
        tagline = "Neon dark HUD • Sharp cuts • Cyan & magenta",
        swatchHex = 0xFF00F0FF,
        defaultAnimation = SetCompletionAnimationStyle.GAMIFIED_TOAST
    ),
    PASTEL_POP(
        dataThemeId = "pastel-pop",
        label = "Pastel Pop",
        tagline = "Sleek retro window • Pink, cream & lavender • Hard shadows",
        swatchHex = 0xFFFF99C8,
        defaultAnimation = SetCompletionAnimationStyle.PINK_SUPERNOVA
    ),
    FORGE(
        dataThemeId = "forge",
        label = "Forge",
        tagline = "Brushed steel • Copper seams • Amber sparks",
        swatchHex = 0xFFFFB45C,
        defaultAnimation = SetCompletionAnimationStyle.IRON_CRUSH
    ),
    ABYSSAL_METAL(
        dataThemeId = "abyssal-metal",
        label = "Abyssal Metal",
        tagline = "Charred volcanic iron • Molten flames & occult runes",
        swatchHex = 0xFFFF4D00,
        defaultAnimation = SetCompletionAnimationStyle.HELLFIRE_SKULL
    );

    companion object {
        fun fromName(raw: String?): ThemeMode = when (raw) {
            "PASTEL_POP", "SOFT_BLUSH", "LIGHT" -> PASTEL_POP
            "FORGE", "forge" -> FORGE
            "ABYSSAL_METAL", "HELLFIRE_DEMON", "BLOOD_RED" -> ABYSSAL_METAL
            "CYBERPUNK", "CYBER_CYAN", "TOXIC_GREEN", "NEON_PURPLE", "SOLAR_GOLD", "DARK", "SYSTEM" -> CYBERPUNK
            else -> CYBERPUNK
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

enum class PrTimeRange(val label: String, val shortLabel: String) {
    LAST_YEAR("Last 12 Months", "Last Year"),
    ALL_TIME("All Time", "All Time");

    companion object {
        fun fromName(raw: String?): PrTimeRange =
            entries.firstOrNull { it.name == raw } ?: ALL_TIME
    }
}

enum class CoachSuggestionFrequency(
    val label: String,
    val description: String,
    val maxPerWorkout: Int
) {
    LOW("Low", "Once every workout", 1),
    MEDIUM("Medium", "2–3 times every workout", 3),
    HIGH("High", "Every exercise", Int.MAX_VALUE);

    companion object {
        fun fromName(raw: String?): CoachSuggestionFrequency =
            entries.firstOrNull { it.name == raw } ?: HIGH
    }
}

enum class SampleWorkoutPack(
    val label: String,
    val subtitle: String
) {
    HYPERTROPHY("Sample Hypertrophy", "High-volume Chest, Back & Legs pump sessions"),
    POWERLIFTING("Sample Powerlifting", "Heavy Squat, Bench & Deadlift 5×3–5 days"),
    UPPER_LOWER("Sample Upper / Lower", "4-day strength & volume Upper/Lower split"),
    FULL_BODY("Sample Full Body", "3-day heavy compound essentials"),
    ARMS_AND_DELTS("Sample Arms & Shoulders", "High-intensity specialization week");

    companion object {
        fun fromName(raw: String?): SampleWorkoutPack =
            entries.firstOrNull { it.name == raw } ?: HYPERTROPHY
    }
}

data class UserPreferences(
    val athleteName: String = "RPE 11 ATHLETE",
    val themeMode: ThemeMode = ThemeMode.CYBERPUNK,
    val cyberAccent: String = "Cyan",
    val weightUnit: WeightUnit = WeightUnit.KG,
    val defaultRestSeconds: Int = 90,
    val autoStartRestTimer: Boolean = true,
    val prTimeRange: PrTimeRange = PrTimeRange.ALL_TIME,
    val coachSuggestionsEnabled: Boolean = true,
    val coachSuggestionFrequency: CoachSuggestionFrequency = CoachSuggestionFrequency.HIGH,
    val rpe11ModeEnabled: Boolean = false,
    val completionAnimationsEnabled: Boolean = true,
    val completionAnimationMode: CompletionAnimationMode = CompletionAnimationMode.THEME_DEFAULT,
    val selectedCompletionAnimation: SetCompletionAnimationStyle = SetCompletionAnimationStyle.GAMIFIED_TOAST,
    val selectedCompletionAnimations: Set<SetCompletionAnimationStyle> = setOf(SetCompletionAnimationStyle.GAMIFIED_TOAST),
    val soundEffectsEnabled: Boolean = true,
    val restSound: String = "bell",
    val manualStepsToday: Int = 6500,
    val calorieGoalMode: CalorieGoalMode = CalorieGoalMode.MAINTENANCE,
    val customCalorieDelta: Int? = null,
    val weeklyWorkoutGoal: Int = 4,
    val profilePinnedLifts: List<String> = listOf(
        "Bench Press",
        "Squat",
        "Deadlift"
    ),
    val profilePinnedAchievements: List<String> = emptyList(),
    val templateFolders: List<String> = listOf(
        "Powerlifting",
        "Hypertrophy",
        "Classic Splits"
    ),
    val exerciseRestSeconds: Map<String, Int> = emptyMap(),
    val weeklySummaryDayOfWeek: Int = 7, // ISO 1=Mon .. 7=Sun
    val lastWeeklySummaryIsoWeek: String = "",
    val lastCalendarMonthPrompted: String = ""
) {
    fun restSecondsForExercise(exerciseName: String): Int {
        val key = exerciseName.trim().lowercase(java.util.Locale.US)
        return exerciseRestSeconds[key] ?: defaultRestSeconds
    }
}

data class TemplateSetPlan(
    val reps: Int = 10,
    val weightKg: Double = 0.0,
    val isWarmup: Boolean = false,
    val workTag: Int = 0
) {
    val tags get() = if (isWarmup) 1 else workTag
}

data class TemplateExerciseDraft(
    val name: String,
    val muscleGroup: MuscleGroup,
    val defaultSets: Int = 3,
    val defaultReps: Int = 10,
    val defaultWeightKg: Double = 0.0,
    val setPlans: List<TemplateSetPlan> = emptyList(),
    val notes: String = "",
    val linkGroup: String? = null
) {
    fun resolvedSetPlans(): List<TemplateSetPlan> =
        if (setPlans.isNotEmpty()) {
            setPlans
        } else {
            List(defaultSets.coerceIn(1, 12)) {
                TemplateSetPlan(
                    reps = defaultReps.coerceIn(1, 100),
                    weightKg = defaultWeightKg.coerceAtLeast(0.0)
                )
            }
        }
}
