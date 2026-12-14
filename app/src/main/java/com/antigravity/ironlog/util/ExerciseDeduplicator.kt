package com.antigravity.ironlog.util

import com.antigravity.ironlog.data.local.ExerciseCatalogEntity
import java.util.Locale

/**
 * Canonical exercise name resolver & deduplicator.
 * Ensures variants like "Deadlift (Barbell)" vs "Barbell Deadlift" or
 * "Bench Press (Barbell)" vs "Barbell Bench Press - Medium Grip" map to a single
 * canonical exercise across the catalog, workout history, and templates.
 */
object ExerciseDeduplicator {

    /**
     * Explicit alias map (lowercased normalized input -> canonical bundled catalog name).
     * Only used when the canonical target actually exists in the user's catalog.
     */
    private val explicitAliases: Map<String, String> = mapOf(
        "deadlift (barbell)" to "Barbell Deadlift",
        "conventional deadlift" to "Barbell Deadlift",
        "deadlift" to "Barbell Deadlift",
        "bench press (barbell)" to "Barbell Bench Press - Medium Grip",
        "barbell bench press" to "Barbell Bench Press - Medium Grip",
        "flat barbell bench press" to "Barbell Bench Press - Medium Grip",
        "bench press" to "Barbell Bench Press - Medium Grip",
        "incline bench press (barbell)" to "Barbell Incline Bench Press - Medium Grip",
        "incline barbell bench press" to "Barbell Incline Bench Press - Medium Grip",
        "barbell incline bench press" to "Barbell Incline Bench Press - Medium Grip",
        "decline bench press (barbell)" to "Decline Barbell Bench Press",
        "close grip bench press (barbell)" to "Close-Grip Barbell Bench Press",
        "close-grip bench press (barbell)" to "Close-Grip Barbell Bench Press",
        "bench press (dumbbell)" to "Dumbbell Bench Press",
        "incline bench press (dumbbell)" to "Incline Dumbbell Press",
        "incline dumbbell bench press" to "Incline Dumbbell Press",
        "decline bench press (dumbbell)" to "Decline Dumbbell Bench Press",
        "squat (barbell)" to "Barbell Squat",
        "back squat (barbell)" to "Barbell Squat",
        "barbell back squat" to "Barbell Squat",
        "back squat" to "Barbell Squat",
        "squat" to "Barbell Squat",
        "front squat (barbell)" to "Front Barbell Squat",
        "front squat" to "Front Barbell Squat",
        "goblet squat (dumbbell)" to "Goblet Squat",
        "goblet squat (kettlebell)" to "Goblet Squat",
        "squats - with bands" to "Squat with Bands",
        "romanian deadlift (barbell)" to "Romanian Deadlift",
        "barbell romanian deadlift" to "Romanian Deadlift",
        "rdl (barbell)" to "Romanian Deadlift",
        "romanian deadlift (dumbbell)" to "Romanian Deadlift from Deficit",
        "sumo deadlift (barbell)" to "Sumo Deadlift",
        "overhead press (barbell)" to "Standing Military Press",
        "barbell overhead press" to "Standing Military Press",
        "military press (barbell)" to "Standing Military Press",
        "overhead press" to "Standing Military Press",
        "shoulder press (dumbbell)" to "Dumbbell Shoulder Press",
        "seated overhead press (dumbbell)" to "Seated Dumbbell Press",
        "bent over row (barbell)" to "Bent Over Barbell Row",
        "barbell row" to "Bent Over Barbell Row",
        "pendlay row (barbell)" to "Bent Over Barbell Row",
        "bent over one arm row (dumbbell)" to "One-Arm Dumbbell Row",
        "dumbbell row" to "One-Arm Dumbbell Row",
        "one arm dumbbell row" to "One-Arm Dumbbell Row",
        "lat pulldown (cable)" to "Wide-Grip Lat Pulldown",
        "lat pulldown" to "Wide-Grip Lat Pulldown",
        "seated row (cable)" to "Seated Cable Rows",
        "seated cable row" to "Seated Cable Rows",
        "cable row" to "Seated Cable Rows",
        "pull up" to "Pullups",
        "pull-up" to "Pullups",
        "pull-ups" to "Pullups",
        "pull up (bodyweight)" to "Pullups",
        "chin up" to "Chin-Up",
        "chin-ups" to "Chin-Up",
        "chin up (bodyweight)" to "Chin-Up",
        "chest dip" to "Dips - Chest Version",
        "dips" to "Dips - Chest Version",
        "dip (chest)" to "Dips - Chest Version",
        "triceps dip" to "Dips - Triceps Version",
        "tricep dip" to "Dips - Triceps Version",
        "bicep curl (barbell)" to "Barbell Curl",
        "bicep curl (dumbbell)" to "Dumbbell Bicep Curl",
        "dumbbell curl" to "Dumbbell Bicep Curl",
        "bicep curl (ez bar)" to "EZ-Bar Curl",
        "ez bar curl" to "EZ-Bar Curl",
        "hammer curl (dumbbell)" to "Hammer Curls",
        "hammer curl" to "Hammer Curls",
        "preacher curl (barbell)" to "Preacher Curl",
        "lateral raise (dumbbell)" to "Side Lateral Raise",
        "dumbbell lateral raise" to "Side Lateral Raise",
        "lateral raise" to "Side Lateral Raise",
        "triceps pushdown (cable)" to "Triceps Pushdown",
        "tricep pushdown (cable)" to "Triceps Pushdown",
        "tricep pushdown" to "Triceps Pushdown",
        "triceps pushdown (rope)" to "Triceps Pushdown - Rope Attachment",
        "skullcrusher (barbell)" to "Lying Triceps Press",
        "skullcrusher (ez bar)" to "EZ-Bar Skullcrusher",
        "face pull (cable)" to "Face Pull",
        "face pulls" to "Face Pull",
        "leg press (machine)" to "Leg Press",
        "leg extension (machine)" to "Leg Extensions",
        "leg extension" to "Leg Extensions",
        "seated leg curl (machine)" to "Seated Leg Curl",
        "lying leg curl (machine)" to "Lying Leg Curls",
        "standing calf raise (machine)" to "Standing Calf Raises",
        "standing calf raise" to "Standing Calf Raises",
        "seated calf raise (machine)" to "Seated Calf Raise",
        "lunge (dumbbell)" to "Dumbbell Lunges",
        "lunge (barbell)" to "Barbell Lunge",
        "bulgarian split squat (dumbbell)" to "Split Squat with Dumbbells",
        "hip thrust (barbell)" to "Barbell Hip Thrust",
        "chest fly (dumbbell)" to "Dumbbell Flyes",
        "chest fly (machine)" to "Butterfly",
        "pec deck (machine)" to "Butterfly",
        "cable fly" to "Cable Crossover",
        "cable crossover (cable)" to "Cable Crossover",
        "shrug (barbell)" to "Barbell Shrug",
        "shrug (dumbbell)" to "Dumbbell Shrug",
        "hanging leg raise (bodyweight)" to "Hanging Leg Raise",
        "push up" to "Pushups",
        "push-up" to "Pushups",
        "push-ups" to "Pushups"
    )

    private val stopWords = setOf(
        "with", "on", "the", "a", "an", "of", "to", "in", "exercise", "using", "version", "machine"
    )

    /**
     * Order-independent, singular/plural & punctuation-normalized key so
     * "Deadlift (Barbell)" and "Barbell Deadlift" produce the exact same key.
     */
    fun canonicalKey(rawName: String): String {
        var s = rawName.trim().lowercase(Locale.US)
        explicitAliases[s]?.let { aliasTarget ->
            s = aliasTarget.lowercase(Locale.US)
        }
        s = s
            .replace(Regex("""\bdb\b"""), "dumbbell")
            .replace(Regex("""\bbb\b"""), "barbell")
            .replace(Regex("""\bez[\s-]*bar\b"""), "ezbar")
            .replace(Regex("""\bone[\s-]*arm\b"""), "singlearm")
            .replace(Regex("""\bsingle[\s-]*arm\b"""), "singlearm")
            .replace(Regex("""\bone[\s-]*leg(ged)?\b"""), "singleleg")
            .replace(Regex("""\bsingle[\s-]*leg(ged)?\b"""), "singleleg")
            .replace(Regex("""\bpull[\s-]*ups?\b"""), "pullup")
            .replace(Regex("""\bchin[\s-]*ups?\b"""), "chinup")
            .replace(Regex("""\bpush[\s-]*ups?\b"""), "pushup")
            .replace(Regex("""\bsit[\s-]*ups?\b"""), "situp")
            .replace(Regex("""\bstep[\s-]*ups?\b"""), "stepup")
            .replace(Regex("""\bmedium\s+grip\b"""), "")
            .replace(Regex("""\bstandard\b"""), "")
            .replace(Regex("""[^a-z0-9]+"""), " ")
            .trim()

        val tokens = s.split(" ")
            .filter { it.isNotEmpty() && it !in stopWords }
            .map { token ->
                val singular = when {
                    token in setOf("biceps", "bicep") -> "bicep"
                    token in setOf("triceps", "tricep") -> "tricep"
                    token in setOf("flyes", "flies", "fly") -> "fly"
                    token.endsWith("ies") && token.length > 4 -> token.dropLast(3) + "y"
                    token.endsWith("es") && token.length > 4 && token !in setOf("presses") -> token.dropLast(1)
                    token.endsWith("s") && token.length > 3 && token !in setOf("press", "abs", "pass", "cross", "glass", "plus") -> token.dropLast(1)
                    else -> token
                }
                singular
            }
            .toSortedSet()

        return tokens.joinToString(" ")
    }

    /**
     * Scores a catalog entry so we consistently keep the cleanest, richest bundled entry as the winner.
     */
    private fun winnerScore(entry: ExerciseCatalogEntity): Int {
        var score = 0
        if (!entry.isCustom && !entry.equipment.equals("imported", ignoreCase = true)) score += 100
        if (entry.instructions.isNotBlank()) score += 40
        if (entry.primaryMuscle.isNotBlank()) score += 25
        if (!entry.name.contains("(")) score += 15
        if (entry.secondaryMuscles.isNotBlank()) score += 10
        score -= (entry.name.length / 10) // slight preference for concise clean names on tie
        return score
    }

    /**
     * Groups duplicate catalog entries and returns (winner, duplicatesToRemove) pairs.
     */
    fun findDuplicateGroups(
        catalog: List<ExerciseCatalogEntity>
    ): List<Pair<ExerciseCatalogEntity, List<ExerciseCatalogEntity>>> {
        if (catalog.size < 2) return emptyList()
        val byKey = catalog.groupBy { canonicalKey(it.name) }
        return byKey.values
            .filter { it.size > 1 }
            .map { group ->
                val sorted = group.sortedWith(
                    compareByDescending<ExerciseCatalogEntity> { winnerScore(it) }
                        .thenBy { it.id }
                )
                sorted.first() to sorted.drop(1)
            }
    }

    /**
     * Resolves an arbitrary exercise name (e.g. from CSV import or user input) against the
     * existing catalog so we reuse the canonical catalog name instead of creating a duplicate.
     */
    fun resolveCanonicalName(
        rawName: String,
        catalog: List<ExerciseCatalogEntity>
    ): String {
        val trimmed = rawName.trim()
        if (trimmed.isEmpty() || catalog.isEmpty()) return trimmed

        // 1. Exact case-insensitive match in catalog (prefer non-imported winner if any)
        catalog.firstOrNull { it.name.equals(trimmed, ignoreCase = true) && !it.equipment.equals("imported", ignoreCase = true) }
            ?.let { return it.name }

        // 2. Explicit alias target present in catalog
        val aliasTarget = explicitAliases[trimmed.lowercase(Locale.US)]
        if (aliasTarget != null) {
            catalog.firstOrNull { it.name.equals(aliasTarget, ignoreCase = true) }
                ?.let { return it.name }
        }

        // 3. Canonical token-key match against catalog (prefer highest-scoring bundled entry)
        val key = canonicalKey(trimmed)
        if (key.isNotEmpty()) {
            val best = catalog
                .filter { canonicalKey(it.name) == key }
                .maxByOrNull { winnerScore(it) }
            if (best != null) return best.name
        }

        return trimmed
    }
}
