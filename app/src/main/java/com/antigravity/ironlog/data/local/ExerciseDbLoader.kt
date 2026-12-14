package com.antigravity.ironlog.data.local

import android.content.Context
import com.antigravity.ironlog.data.model.MuscleGroup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL

@Serializable
data class BundledExerciseDto(
    val name: String,
    val muscleGroup: String,
    val primaryMuscle: String = "",
    val secondaryMuscles: String = "",
    val equipment: String = "bodyweight",
    val category: String = "strength",
    val met: Double = 5.0,
    val isCompound: Boolean = true,
    val instructions: String = ""
)

@Serializable
private data class RemoteFreeExerciseDto(
    val name: String = "",
    val primaryMuscles: List<String> = emptyList(),
    val secondaryMuscles: List<String> = emptyList(),
    val equipment: String? = null,
    val category: String? = null,
    val mechanic: String? = null,
    val instructions: List<String> = emptyList()
)

object ExerciseDbLoader {

    private const val REMOTE_DB_URL =
        "https://raw.githubusercontent.com/yuhonas/free-exercise-db/main/dist/exercises.json"

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun loadBundledExercises(context: Context): List<ExerciseCatalogEntity> =
        withContext(Dispatchers.IO) {
            runCatching {
                val raw = context.assets.open("exercises_db.json")
                    .bufferedReader(Charsets.UTF_8)
                    .use { it.readText() }
                val dtos = json.decodeFromString<List<BundledExerciseDto>>(raw)
                dtos.map { dto ->
                    ExerciseCatalogEntity(
                        name = dto.name,
                        muscleGroup = MuscleGroup.fromNameOrDefault(dto.muscleGroup).name,
                        primaryMuscle = dto.primaryMuscle,
                        secondaryMuscles = dto.secondaryMuscles,
                        equipment = dto.equipment,
                        category = dto.category,
                        metValue = dto.met,
                        isCompound = dto.isCompound,
                        instructions = dto.instructions,
                        isCustom = false
                    )
                }
            }.getOrElse { emptyList() }
        }

    suspend fun fetchOnlineExercises(): Result<List<ExerciseCatalogEntity>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val conn = (URL(REMOTE_DB_URL).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10_000
                    readTimeout = 15_000
                    requestMethod = "GET"
                }
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                conn.disconnect()
                val remoteItems = json.decodeFromString<List<RemoteFreeExerciseDto>>(body)
                remoteItems.mapNotNull { item ->
                    val name = item.name.trim()
                    if (name.isEmpty()) return@mapNotNull null
                    val cat = (item.category ?: "strength").lowercase()
                    val prim = item.primaryMuscles.firstOrNull().orEmpty()
                    val group = mapRemoteMuscle(prim.ifEmpty { null }, cat)
                    val isCompound = (item.mechanic ?: "").equals("compound", ignoreCase = true)
                    val equip = (item.equipment ?: "bodyweight").trim()
                    val met = estimateMet(cat, isCompound, equip, group)
                    val instr = item.instructions.map { it.trim() }.filter { it.isNotEmpty() }.take(5).joinToString("\n")
                    val sec = item.secondaryMuscles.take(4).joinToString(", ") {
                        it.replaceFirstChar { c -> c.uppercase() }
                    }
                    ExerciseCatalogEntity(
                        name = name,
                        muscleGroup = group.name,
                        primaryMuscle = prim.replaceFirstChar { it.uppercase() },
                        secondaryMuscles = sec,
                        equipment = equip,
                        category = cat,
                        metValue = met,
                        isCompound = isCompound,
                        instructions = instr,
                        isCustom = false
                    )
                }
            }
        }

    private fun mapRemoteMuscle(primary: String?, category: String): MuscleGroup {
        if (category == "cardio") return MuscleGroup.CARDIO
        return when (primary?.lowercase()) {
            "chest" -> MuscleGroup.CHEST
            "lats", "middle back", "lower back", "traps", "neck" -> MuscleGroup.BACK
            "quadriceps", "hamstrings", "glutes", "calves", "abductors", "adductors" -> MuscleGroup.LEGS
            "shoulders" -> MuscleGroup.SHOULDERS
            "biceps", "triceps", "forearms" -> MuscleGroup.ARMS
            "abdominals" -> MuscleGroup.CORE
            else -> MuscleGroup.FULL_BODY
        }
    }

    private fun estimateMet(
        category: String,
        isCompound: Boolean,
        equipment: String,
        group: MuscleGroup
    ): Double {
        return when {
            category == "cardio" -> 8.5
            category == "plyometrics" -> 7.5
            category in setOf("olympic weightlifting", "strongman", "powerlifting") -> 6.5
            category == "stretching" -> 2.5
            group == MuscleGroup.LEGS && isCompound -> 6.0
            isCompound && equipment.lowercase() in setOf("barbell", "kettlebells", "dumbbell") -> 5.8
            isCompound -> 5.0
            group == MuscleGroup.CORE -> 4.0
            equipment.equals("body only", ignoreCase = true) -> 4.8
            else -> 3.8
        }
    }
}
