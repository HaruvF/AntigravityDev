package com.antigravity.ironlog.util

import com.antigravity.ironlog.data.local.ExerciseCatalogEntity
import com.antigravity.ironlog.data.model.MuscleGroup
import java.util.Locale

/**
 * Smart order-independent exercise search & ranking engine:
 * - Keyword order does NOT matter ("bench press wide" matches "Wide-Grip Barbell Bench Press",
 *   "fly cable chest" matches "Cable Chest Fly", etc.).
 * - Supports common gym shorthand aliases ("db" -> "dumbbell", "bb" -> "barbell", "rdl", "ohp").
 * - Always boosts previously performed exercises to the very top of search & browse results.
 */
object ExerciseSearchEngine {

    private val NON_ALNUM = Regex("[^a-z0-9]+")

    fun tokenize(raw: String): List<String> {
        val rawTokens = raw.trim()
            .lowercase(Locale.US)
            .split(NON_ALNUM)
            .filter { it.isNotEmpty() }

        val expanded = mutableListOf<String>()
        for (tok in rawTokens) {
            when (tok) {
                "db" -> expanded.add("dumbbell")
                "bb" -> expanded.add("barbell")
                "kb" -> expanded.add("kettlebell")
                "ohp" -> {
                    expanded.add("overhead")
                    expanded.add("press")
                }
                "rdl" -> {
                    expanded.add("romanian")
                    expanded.add("deadlift")
                }
                else -> expanded.add(tok)
            }
        }
        return expanded
    }

    fun matchesAllTokens(query: String, vararg fields: String): Boolean {
        val tokens = tokenize(query)
        if (tokens.isEmpty()) return true
        val haystack = fields.joinToString(" ")
            .lowercase(Locale.US)
            .replace(NON_ALNUM, " ")
        return tokens.all { token -> haystack.contains(token) }
    }

    fun buildPerformedKeys(personalRecords: List<ExercisePersonalRecord>): Set<String> =
        personalRecords.map { ExerciseDeduplicator.canonicalKey(it.exerciseName) }.toSet()

    fun searchCatalog(
        catalog: List<ExerciseCatalogEntity>,
        query: String,
        selectedGroup: MuscleGroup? = null,
        performedKeys: Set<String> = emptySet()
    ): List<ExerciseCatalogEntity> {
        val tokens = tokenize(query)
        val rawQueryLower = query.trim().lowercase(Locale.US)

        return catalog
            .asSequence()
            .filter { ex ->
                val group = MuscleGroup.fromNameOrDefault(ex.muscleGroup)
                val groupMatch = selectedGroup == null || group == selectedGroup
                if (!groupMatch) return@filter false
                if (tokens.isEmpty()) return@filter true

                val cleanEquip = if (ex.equipment.contains("import", ignoreCase = true)) "" else ex.equipment
                val haystack = "${ex.name} ${ex.primaryMuscle} ${ex.secondaryMuscles} $cleanEquip ${group.displayName}"
                    .lowercase(Locale.US)
                    .replace(NON_ALNUM, " ")
                tokens.all { token -> haystack.contains(token) }
            }
            .sortedWith(
                compareBy<ExerciseCatalogEntity>(
                    // 1. Previously performed exercises ALWAYS appear first!
                    { ex -> if (ExerciseDeduplicator.canonicalKey(ex.name) in performedKeys) 0 else 1 },
                    // 2. Prefer matches where EVERY keyword is inside the exercise name itself
                    { ex ->
                        if (tokens.isEmpty()) 0
                        else {
                            val nameNorm = ex.name.lowercase(Locale.US).replace(NON_ALNUM, " ")
                            if (tokens.all { nameNorm.contains(it) }) 0 else 1
                        }
                    },
                    // 3. Exact or prefix name match tie-break
                    { ex ->
                        if (rawQueryLower.isEmpty()) 0
                        else {
                            val n = ex.name.lowercase(Locale.US)
                            when {
                                n == rawQueryLower -> 0
                                n.startsWith(rawQueryLower) -> 1
                                n.contains(rawQueryLower) -> 2
                                else -> 3
                            }
                        }
                    },
                    // 4. Shorter cleaner canonical names first when searching
                    { ex -> if (tokens.isEmpty()) 0 else ex.name.length },
                    // 5. Alphabetical order
                    { ex -> ex.name.lowercase(Locale.US) }
                )
            )
            .toList()
    }
}
