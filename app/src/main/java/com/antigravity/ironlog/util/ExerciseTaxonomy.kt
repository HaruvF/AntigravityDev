package com.antigravity.ironlog.util

import com.antigravity.ironlog.data.local.ExerciseCatalogEntity
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive

/** Classification is a derived view. Never use these keys for performance or persistence. */
object ExerciseTaxonomy {
    data class Traits(val family: String, val movement: String, val primary: String, val secondary: String,
        val equipment: String, val angle: String, val grip: String, val stance: String,
        val unilateral: Boolean, val compound: Boolean, val variation: String, val alias: String)
    private val rules by lazy {
        val raw = checkNotNull(javaClass.getResourceAsStream("/movements.json")).bufferedReader().use { it.readText() }
        Json.parseToJsonElement(raw).jsonArray.map { row ->
            val fields = row.jsonArray.map { it.jsonPrimitive.content }
            Regex("(^| )(" + fields[4] + ")( |$)") to fields
        }
    }
    fun classify(x: ExerciseCatalogEntity): Traits {
        val n = ExerciseSearchEngine.tokenize(x.name).joinToString(" ")
        val tokens = n.split(" ").toSet()
        fun pick(options: String, fallback: String = "") = options.split(' ').firstOrNull { it in tokens } ?: fallback
        val rule = rules.firstOrNull { it.first.containsMatchIn(n) }?.second
        val movement = rule?.get(1).orEmpty()
        return Traits(rule?.get(0) ?: "unknown", movement,
            x.primaryMuscle.ifBlank { rule?.get(2).orEmpty().ifBlank { x.muscleGroup } }.lowercase(),
            x.secondaryMuscles, pick("smith dumbbell kettlebell machine cable barbell band", x.equipment.lowercase()),
            pick("incline decline floor", if (movement == "horizontal press") "flat" else ""),
            pick("close narrow wide medium neutral reverse hammer","standard"), pick("sumo conventional staggered"),
            pick("one single alternating").isNotEmpty(), rule?.get(3)?.takeIf { it.isNotEmpty() }?.let { it=="compound" } ?: x.isCompound,
            pick("front hack box paused pause deficit rack sumo reverse chains bands band powerlifting partial pin board pushdown"),
            n.split(' ').sorted().joinToString(" "))
    }
    data class Weights(val family: Int=30, val pattern: Int=25, val muscle: Int=20,
        val mechanics: Int=10, val equipment: Int=5, val history: Int=10)

    fun rank(source: ExerciseCatalogEntity, candidates: List<ExerciseCatalogEntity>, history: Set<String>,
             weights: Weights=Weights()): List<ExerciseCatalogEntity> {
        val a = classify(source)
        val seen = mutableSetOf(a.alias)
        return candidates.mapNotNull { x ->
            val b = classify(x)
            if (a.movement.isEmpty()) {
                if (source.muscleGroup != x.muscleGroup) return@mapNotNull null
            } else if (a.movement != b.movement || a.compound != b.compound) return@mapNotNull null
            val same = a.family == b.family && a.movement.isNotEmpty()
            val muscle = when {
                a.primary == b.primary -> 1.0
                same -> 0.8
                a.primary.isNotBlank() && b.secondary.contains(a.primary,true) -> 0.65
                else -> 0.5
            }
            val mechanics = (if (a.angle == b.angle) .5 else 0.0) + (if (a.stance == b.stance) .05 else 0.0) + (if (a.grip == b.grip) .1 else 0.0) +
                (if (a.unilateral == b.unilateral) .15 else 0.0) + (if (a.variation == b.variation) .2 else 0.0)
            val score = with(weights) {
                (if (same) family else 0) + pattern + this.muscle * muscle + this.mechanics * mechanics +
                    (if (a.equipment == b.equipment) equipment else 0) + (if (x.name in history) this.history else 0) -
                    (if (b.variation in listOf("bands","chains","band") && b.variation != a.variation) 12 else 0)
            }
            Triple(x, b.alias, score)
        }.sortedWith(compareByDescending<Triple<ExerciseCatalogEntity,String,Double>> { it.third }.thenBy { it.first.name.lowercase() })
            .filter { seen.add(it.second) }.take(7).map { it.first }
    }
}
