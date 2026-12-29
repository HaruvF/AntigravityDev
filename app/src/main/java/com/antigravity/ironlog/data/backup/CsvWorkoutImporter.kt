package com.antigravity.ironlog.data.backup

import com.antigravity.ironlog.data.local.ExerciseCatalogEntity
import com.antigravity.ironlog.data.local.ExerciseSetEntity
import com.antigravity.ironlog.data.local.WorkoutEntity
import com.antigravity.ironlog.data.local.WorkoutWithSets
import com.antigravity.ironlog.data.model.MuscleGroup
import com.antigravity.ironlog.data.model.WeightUnit
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

data class CsvImportResult(
    val workouts: List<WorkoutWithSets>,
    val totalSets: Int,
    val discoveredExercises: List<Pair<String, MuscleGroup>>
)

object CsvWorkoutImporter {

    private val dateFormats = listOf(
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.US),
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.US),
        DateTimeFormatter.ISO_LOCAL_DATE_TIME
    )

    private val offsetRegex = Regex("""\(([+-]\d{2}:\d{2})\)""")

    fun parse(
        rawCsv: String,
        catalogLookup: Map<String, ExerciseCatalogEntity> = emptyMap(),
        fallbackZoneId: ZoneId = ZoneId.systemDefault()
    ): Result<CsvImportResult> = runCatching {
        val cleaned = rawCsv.removePrefix("\uFEFF")
        val delimiter = detectDelimiter(cleaned)
        val rows = parseCsvRows(cleaned, delimiter)
        require(rows.size >= 2) { "CSV file is empty or has no data rows" }

        val headers = rows.first().map { it.trim().lowercase(Locale.US) }
        fun col(vararg aliases: String): Int {
            for (alias in aliases) {
                val idx = headers.indexOfFirst { it == alias || it.startsWith(alias) }
                if (idx >= 0) return idx
            }
            return -1
        }

        val dateIdx = col("date")
        val tzIdx = col("timezone")
        val workoutIdx = col("workout", "workout name")
        val workoutDurationIdx = col("workout duration (s)", "duration")
        val exerciseIdx = col("exercise", "exercise name")
        val setIdx = col("set", "set order")
        val weightKgIdx = col("weight (kg)")
        val weightLbIdx = col("weight (lb)", "weight (lbs)")
        val weightGenericIdx = col("weight", "kg")
        val unitIdx = col("unit")
        val tagsIdx = col("tags", "tag mask")
        val completedIdx = col("completed")
        val targetIdx = col("target_reps")
        val supersetIdx = col("superset")
        val notesIdx = col("notes")
        val repsIdx = col("reps")
        val rpeIdx = col("rpe")
        val rirIdx = col("rir")
        val setDurationIdx = col("duration (s)", "seconds")
        val workoutNotesIdx = col("workout notes")

        require(dateIdx >= 0 && exerciseIdx >= 0) {
            "Unrecognized CSV headers: ${rows.first().joinToString(", ")}"
        }

        val isPounds = weightKgIdx < 0 && weightLbIdx >= 0
        val effectiveWeightIdx = when {
            weightKgIdx >= 0 -> weightKgIdx
            weightLbIdx >= 0 -> weightLbIdx
            else -> weightGenericIdx
        }

        data class WorkoutBucket(
            val exchangeId: String?,
            val end: Long?,
            val name: String,
            val startedAtEpochMs: Long,
            var durationSeconds: Long,
            var notes: String,
            val sets: MutableList<ExerciseSetEntity> = mutableListOf()
        )

        val buckets = LinkedHashMap<String, WorkoutBucket>()
        val discoveredExercises = LinkedHashMap<String, MuscleGroup>()

        for (i in 1 until rows.size) {
            val row = rows[i]
            if (row.all { it.isBlank() }) continue

            fun cell(index: Int): String =
                if (index in row.indices) row[index].trim() else ""

            if (cell(completedIdx).lowercase() in listOf("false", "0")) continue
            val dateRaw = cell(dateIdx)
            val exerciseName = cell(exerciseIdx)
            if (dateRaw.isEmpty() || exerciseName.isEmpty()) continue

            val setRaw = cell(setIdx)
            if (setRaw.equals("Rest Timer", ignoreCase = true) ||
                setRaw.equals("Note", ignoreCase = true)
            ) {
                continue
            }

            val tzRaw = cell(tzIdx)
            val workoutName = cell(workoutIdx).ifEmpty { "Workout" }
            val startedAtMs = cell(col("start_ms")).toLongOrNull() ?: parseTimestampMs(dateRaw, tzRaw, fallbackZoneId)
            val workoutDurSec = cell(col("end_ms")).toLongOrNull()?.let { (it-startedAtMs)/1000 } ?: if (headers.getOrNull(workoutDurationIdx) == "duration_min")
                ((cell(workoutDurationIdx).toDoubleOrNull() ?: 0.0) * 60).toLong()
            else parseWorkoutDurationSeconds(cell(workoutDurationIdx))
            val workoutNote = cell(workoutNotesIdx)

            val bucketKey = cell(col("session_id")).ifBlank { "$startedAtMs|$workoutName" }
            val bucket = buckets.getOrPut(bucketKey) {
                WorkoutBucket(
                    exchangeId=cell(col("session_id")).ifBlank { null }, end=cell(col("end_ms")).toLongOrNull(),
                    name = workoutName,
                    startedAtEpochMs = startedAtMs,
                    durationSeconds = workoutDurSec,
                    notes = workoutNote
                )
            }
            require(bucket.startedAtEpochMs==startedAtMs && bucket.name==workoutName &&
                (bucket.end==null || bucket.end>=startedAtMs)) { "Conflicting CSV session identity or timestamp" }
            if (bucket.durationSeconds == 0L && workoutDurSec > 0L) {
                bucket.durationSeconds = workoutDurSec
            }
            if (bucket.notes.isBlank() && workoutNote.isNotBlank()) {
                bucket.notes = workoutNote
            }

            val rawWeight = cell(effectiveWeightIdx).replace(',', '.').toDoubleOrNull() ?: 0.0
            val weightKg = if (isPounds || cell(unitIdx).equals("lb", true)) WeightUnit.LB.toKg(rawWeight) else rawWeight
            val reps = cell(repsIdx).toDoubleOrNull()?.toInt() ?: 0
            val setDurSec = cell(setDurationIdx).toDoubleOrNull()?.toInt() ?: 0
            val rpe = if (cell(rpeIdx).isNotBlank()) cell(rpeIdx).replace(',', '.').toDoubleOrNull()
                else cell(rirIdx).replace(',', '.').toDoubleOrNull()?.takeIf { it in 0.0..5.0 }?.let { 10.0 - it }

            // For timed bodyweight sets (e.g. Plank 60s), keep setDurSec and fallback reps=0
            val existingCountForEx = bucket.sets.count { it.exerciseName == exerciseName }
            val parsedSetNumber = setRaw.toIntOrNull() ?: (existingCountForEx + 1)

            val catalogEntry = catalogLookup[exerciseName.lowercase(Locale.US)]
            val muscleGroup = catalogEntry?.let { MuscleGroup.fromNameOrDefault(it.muscleGroup) }
                ?: MuscleGroup.inferFromExerciseName(exerciseName)

            discoveredExercises.putIfAbsent(exerciseName, muscleGroup)

            bucket.sets.add(
                ExerciseSetEntity(
                    workoutId = 0,
                    exerciseName = exerciseName,
                    muscleGroup = muscleGroup.name,
                    setNumber = parsedSetNumber.coerceAtLeast(1),
                    reps = reps.coerceAtLeast(0),
                    weightKg = weightKg.coerceAtLeast(0.0),
                    durationSeconds = setDurSec.coerceAtLeast(0),
                    rpe = rpe?.takeIf { it.isFinite() },
                    targetReps = cell(targetIdx).toIntOrNull()?.takeIf { it > 0 },
                    tags = cell(tagsIdx).toIntOrNull() ?: 0,
                    notes = cell(notesIdx),
                    supersetGroupId = cell(supersetIdx).ifBlank { null },
                    isCompleted = true,
                    completedAtEpochMs = startedAtMs + workoutDurSec * 1000L
                )
            )
        }

        val workouts = buckets.values.map { b ->
            val durationSec = b.durationSeconds.coerceAtLeast(if(b.end!=null) 0L else 60L)
            val entity = WorkoutEntity(
                name = b.name,
                notes = b.notes,
                startedAtEpochMs = b.startedAtEpochMs,
                exchangeId = b.exchangeId,
                finishedAtEpochMs = b.end ?: b.startedAtEpochMs + durationSec * 1000L,
                durationSeconds = durationSec
            )
            WorkoutWithSets(workout = entity, sets = b.sets)
        }.sortedByDescending { it.workout.startedAtEpochMs }

        CsvImportResult(
            workouts = workouts,
            totalSets = workouts.sumOf { it.sets.size },
            discoveredExercises = discoveredExercises.entries.map { it.key to it.value }
        )
    }

    private fun detectDelimiter(content: String): Char {
        val firstLine = content.lineSequence().firstOrNull().orEmpty()
        val commas = firstLine.count { it == ',' }
        val semicolons = firstLine.count { it == ';' }
        return if (semicolons > commas) ';' else ','
    }

    internal fun parseTimestampMs(
        dateRaw: String,
        tzRaw: String,
        fallbackZoneId: ZoneId
    ): Long {
        val ldt = dateFormats.firstNotNullOfOrNull { fmt ->
            runCatching { LocalDateTime.parse(dateRaw.trim(), fmt) }.getOrNull()
        } ?: java.time.LocalDate.parse(dateRaw.trim()).atTime(12, 0)

        val zone = resolveZone(tzRaw, fallbackZoneId)
        return ldt.atZone(zone).toInstant().toEpochMilli()
    }

    private fun resolveZone(tzRaw: String, fallbackZoneId: ZoneId): ZoneId {
        if (tzRaw.isBlank()) return fallbackZoneId
        val offsetMatch = offsetRegex.find(tzRaw)
        if (offsetMatch != null) {
            runCatching { return ZoneOffset.of(offsetMatch.groupValues[1]) }
        }
        val firstToken = tzRaw.substringBefore(' ').trim()
        if (firstToken.isNotEmpty()) {
            runCatching { return ZoneId.of(firstToken) }
        }
        return fallbackZoneId
    }

    internal fun parseWorkoutDurationSeconds(raw: String): Long {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return 0L
        trimmed.toDoubleOrNull()?.let { return it.toLong().coerceAtLeast(0L) }

        var total = 0L
        val hourMatch = Regex("""(\d+)\s*h""").find(trimmed)
        val minMatch = Regex("""(\d+)\s*m""").find(trimmed)
        val secMatch = Regex("""(\d+)\s*s""").find(trimmed)
        if (hourMatch != null) total += hourMatch.groupValues[1].toLong() * 3600L
        if (minMatch != null) total += minMatch.groupValues[1].toLong() * 60L
        if (secMatch != null) total += secMatch.groupValues[1].toLong()
        return total
    }

    /**
     * RFC 4180 compliant CSV parser supporting quoted fields, escaped double-quotes, and embedded newlines.
     */
    internal fun parseCsvRows(content: String, delimiter: Char): List<List<String>> {
        val result = ArrayList<List<String>>(256)
        var currentRow = ArrayList<String>(16)
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        val len = content.length

        while (i < len) {
            val c = content[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < len && content[i + 1] == '"') {
                        field.append('"')
                        i += 2
                        continue
                    } else {
                        inQuotes = false
                    }
                } else {
                    field.append(c)
                }
            } else {
                when (c) {
                    '"' -> inQuotes = true
                    delimiter -> {
                        currentRow.add(field.toString())
                        field.setLength(0)
                    }
                    '\r' -> {
                        currentRow.add(field.toString())
                        field.setLength(0)
                        result.add(currentRow)
                        currentRow = ArrayList(16)
                        if (i + 1 < len && content[i + 1] == '\n') {
                            i++
                        }
                    }
                    '\n' -> {
                        currentRow.add(field.toString())
                        field.setLength(0)
                        result.add(currentRow)
                        currentRow = ArrayList(16)
                    }
                    else -> field.append(c)
                }
            }
            i++
        }

        if (field.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(field.toString())
            result.add(currentRow)
        }
        return result
    }
}
