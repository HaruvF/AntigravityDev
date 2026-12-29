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
            .replace(NON_ALNUM," ").replace("pull down","pulldown")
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
        return Index(catalog, performedKeys).search(query, selectedGroup)
    }

    class Index(catalog: List<ExerciseCatalogEntity>, performedKeys: Set<String>, aliases:Map<String,String> = emptyMap()) {
        private class Entry(val exercise: ExerciseCatalogEntity, performedKeys: Set<String>, val aliases:String) {
            val group = MuscleGroup.fromNameOrDefault(exercise.muscleGroup)
            val name = exercise.name.lowercase(Locale.US)
            val normalized = tokenize(name).joinToString(" ")
            val performed = performedKeys.isNotEmpty() && ExerciseDeduplicator.canonicalKey(name) in performedKeys
            val fields = with(exercise) {
                val equip = equipment.takeUnless { it.contains("import", ignoreCase = true) }.orEmpty()
                "$normalized $name $aliases $primaryMuscle $secondaryMuscles $equip ${group.displayName}"
                    .lowercase(Locale.US).replace(NON_ALNUM, " ")
            }
        }

        private val entries = catalog.map { Entry(it, performedKeys,aliases[it.name].orEmpty()) }
            .sortedWith(compareByDescending<Entry> { it.performed }.thenBy { it.name })

        fun search(query: String, selectedGroup: MuscleGroup?): List<ExerciseCatalogEntity> {
            val tokens = tokenize(query)
            val raw = query.trim().lowercase(Locale.US)
            val matches = entries.filter { entry ->
                (selectedGroup == null || entry.group == selectedGroup) && tokens.all { it in entry.fields }
            }
            if (tokens.isEmpty()) return matches.map { it.exercise }
            // Stable sorting preserves alphabetical order within equal ranks.
            return matches.map { entry ->
                val proximity = when {
                    entry.name == raw -> 0
                    entry.name.startsWith(raw) -> 1
                    raw in entry.name -> 2
                    else -> 3
                }
                val rank = if(entry.name==raw || entry.normalized==tokens.joinToString(" ")) -2 else if(entry.aliases.isNotBlank() && tokenize(entry.aliases)==tokens) -1 else (if (entry.performed) 0 else 2) +
                    (if (tokens.all { it in entry.normalized }) 0 else 4) + proximity
                rank to entry.exercise
            }.sortedWith(compareBy({ it.first }, { it.second.name.length })).map { it.second }
        }
    }
}
