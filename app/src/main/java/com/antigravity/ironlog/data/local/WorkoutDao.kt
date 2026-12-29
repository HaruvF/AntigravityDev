package com.antigravity.ironlog.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface WorkoutDao {
    @Query("SELECT EXISTS(SELECT 1 FROM workouts WHERE exchangeId=:link)")
    suspend fun hasLink(link:String):Boolean

    @Query("SELECT * FROM training_blocks")
    fun blocks(): Flow<List<BlockRecord>>

    @Query("SELECT * FROM training_blocks WHERE id=:id")
    suspend fun block(id:String):BlockRecord?

    @Query("SELECT id FROM training_blocks WHERE status IN ('active','paused') LIMIT 1")
    suspend fun runningBlock():String?

    @Insert(onConflict=OnConflictStrategy.REPLACE)
    suspend fun writeBlock(record:BlockRecord)

    @Query("SELECT exchangeId FROM workouts WHERE exchangeId LIKE 'block:%'")
    suspend fun linkedDays():List<String>

    @Query("SELECT dateIso FROM scheduled_workouts")
    suspend fun manualDates():List<String>

    @Query("SELECT id FROM workouts WHERE finishedAtEpochMs IS NULL ORDER BY startedAtEpochMs DESC LIMIT 1")
    suspend fun activeId(): Long?

    @Query("SELECT id FROM workouts WHERE finishedAtEpochMs IS NOT NULL ORDER BY finishedAtEpochMs DESC,id DESC LIMIT 1")
    suspend fun latestFinish(): Long?

    @Query("UPDATE workouts SET excludedMs=:gap,finishedAtEpochMs=NULL WHERE id=:id AND finishedAtEpochMs IS NOT NULL")
    suspend fun reopenRow(id:Long,gap:Long)

    @Transaction
    suspend fun reopen(id:Long, now:Long):Boolean {
        val active=activeId()
        if(active!=null) return active==id
        if(latestFinish()!=id) return false
        val w=getWorkout(id).workout
        reopenRow(id,(now-w.startedAtEpochMs-w.durationSeconds*1000).coerceAtLeast(0))
        refreshActiveRecords(id)
        return true
    }

    @Transaction
    suspend fun startOnce(parent: WorkoutEntity, rows: List<ExerciseSetEntity>): Long {
        activeId()?.let { return it }
        val id = insertWorkout(parent)
        insertSets(rows.map { it.copy(workoutId = id) })
        return id
    }

    @Transaction
    suspend fun reorderWorkout(workoutId: Long, orderedNames: List<String>) {
        orderedNames.forEachIndexed { index, name -> updateExerciseOrder(workoutId, name, index) }
    }

    @Transaction
    suspend fun applyRecommendation(id: Long, suggestion: com.antigravity.ironlog.util.OverloadSuggestion): Boolean {
        val workout = activeById(id) ?: return false
        val engine = com.antigravity.ironlog.util.ProgressiveOverloadEngine
        if (engine.special.containsMatchIn(workout.name)) return false
        val rows = engine.applicable(suggestion, getSetsForExercise(id, suggestion.exerciseName),
            workout.sourceTemplateId != null)
        val batch=java.util.UUID.randomUUID().toString()
        rows.forEachIndexed { i, row ->
            updateSet(row.copy(intent=com.antigravity.ironlog.util.AcceptedTarget.encode(suggestion,row,i,batch),
                weightKg = suggestion.suggestedWeightKg, reps = suggestion.targets[i],
                targetReps = suggestion.targets[i], manualTarget = true))
        }
        return rows.isNotEmpty()
    }

    @Transaction
    suspend fun applySetCount(workoutId: Long, name: String, kg: Double, reps: Int, count: Int) {
        if (activeById(workoutId) == null) return
        val rows = getSetsForExercise(workoutId, name)
        com.antigravity.ironlog.util.SessionRules.addSetTargets(rows, kg, reps, count).forEach {
            if (it.id == 0L) insertSet(it) else updateSet(it)
        }
    }

    @Query("SELECT * FROM equipment WHERE id = 1")
    fun equipment(): Flow<Equipment?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveEquipment(value: Equipment)

    @Query("""UPDATE workouts SET restEndsAt=:end, restTotal=:total, restPaused=:paused, restAnchor=:anchor
        WHERE id=:id AND finishedAtEpochMs IS NULL""")
    suspend fun saveRest(id: Long, end: Long?, total: Int, paused: Int, anchor: Long?)


    @Transaction
    @Query("SELECT * FROM workouts WHERE finishedAtEpochMs IS NULL ORDER BY startedAtEpochMs DESC LIMIT 1")
    fun observeActiveWorkout(): Flow<WorkoutWithSets?>

    @Query("SELECT * FROM workouts WHERE id = :id AND finishedAtEpochMs IS NULL")
    suspend fun activeById(id: Long): WorkoutEntity?

    @Transaction
    @Query("SELECT * FROM workouts WHERE finishedAtEpochMs IS NOT NULL ORDER BY startedAtEpochMs DESC")
    fun observeCompletedWorkouts(): Flow<List<WorkoutWithSets>>

    @Transaction
    @Query("SELECT * FROM workouts ORDER BY startedAtEpochMs DESC")
    suspend fun getAllWorkoutsOnce(): List<WorkoutWithSets>

    @Query("SELECT startedAtEpochMs FROM workouts")
    suspend fun getAllWorkoutStartTimestamps(): List<Long>

    @Query("SELECT * FROM exercise_catalog ORDER BY name ASC")
    fun observeExerciseCatalog(): Flow<List<ExerciseCatalogEntity>>

    @Query("SELECT * FROM exercise_catalog")
    suspend fun getExerciseCatalogOnce(): List<ExerciseCatalogEntity>

    @Query("SELECT COUNT(*) FROM exercise_catalog")
    suspend fun getCatalogCount(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCatalogExercises(exercises: List<ExerciseCatalogEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCatalogExercise(exercise: ExerciseCatalogEntity): Long

    @Query("UPDATE exercise_catalog SET equipment = 'strength' WHERE LOWER(equipment) LIKE '%import%'")
    suspend fun clearImportedEquipmentTags()

    @Query("UPDATE exercise_catalog SET equipment = :equipment WHERE id = :id")
    suspend fun updateCatalogEquipment(id: Long, equipment: String)

    @Query("DELETE FROM exercise_catalog WHERE id = :id")
    suspend fun deleteCatalogExerciseById(id: Long)

    @Query("UPDATE exercise_sets SET exerciseName = :newName WHERE exerciseName = :oldName")
    suspend fun renameExerciseInSets(oldName: String, newName: String)

    @Query("UPDATE template_exercises SET exerciseName = :newName WHERE exerciseName = :oldName")
    suspend fun renameExerciseInTemplates(oldName: String, newName: String)

    @Query("SELECT DISTINCT exerciseName FROM exercise_sets")
    suspend fun getDistinctSetExerciseNames(): List<String>

    @Query("SELECT DISTINCT exerciseName FROM template_exercises")
    suspend fun getDistinctTemplateExerciseNames(): List<String>

    @Insert
    suspend fun insertWorkout(workout: WorkoutEntity): Long

    @Query("UPDATE workouts SET name = :name WHERE id = :id")
    suspend fun renameWorkout(id: Long, name: String)

    @Query("UPDATE workouts SET notes = :notes WHERE id = :id AND finishedAtEpochMs IS NULL")
    suspend fun saveSessionNotes(id: Long, notes: String)

    @Query("UPDATE workouts SET restEndsAt=NULL, restPaused=0, restAnchor=NULL, restTotal=0, finishedAtEpochMs = :now, durationSeconds = :duration WHERE id = :id")
    suspend fun markFinished(id: Long, now: Long, duration: Long)

    @Transaction
    @Query("SELECT * FROM workouts WHERE id = :id")
    suspend fun getWorkout(id: Long): WorkoutWithSets

    @Transaction
    suspend fun refreshActiveRecords(id: Long) {
        if (activeById(id) == null) return
        getWorkout(id).completedSets.map { it.exerciseName }.distinct().forEach { refreshRecords(id, it) }
    }

    @Transaction
    suspend fun finishWorkout(id: Long, now: Long, duration: Long): WorkoutWithSets {
        if (activeById(id) == null) return getWorkout(id)
        require(getSetsForWorkout(id).any { it.isCompleted && it.validAttempt })
        refreshActiveRecords(id)
        markFinished(id, now, duration)
        return getWorkout(id)
    }

    @Delete
    suspend fun deleteWorkout(workout: WorkoutEntity)

    @Query("DELETE FROM workouts WHERE id = :workoutId")
    suspend fun deleteWorkoutById(workoutId: Long)

    @Insert
    suspend fun insertSet(set: ExerciseSetEntity): Long

    @Insert
    suspend fun insertSets(sets: List<ExerciseSetEntity>)

    @Update
    suspend fun updateSet(set: ExerciseSetEntity)

    @Query("""SELECT s.* FROM exercise_sets s JOIN workouts w ON s.workoutId=w.id
        WHERE w.finishedAtEpochMs IS NOT NULL AND s.exerciseName = :name COLLATE NOCASE
        AND s.isCompleted=1 AND s.reps>0 AND s.weightKg>=0
        ORDER BY w.finishedAtEpochMs DESC, w.id DESC, s.setNumber, s.id""")
    suspend fun replacementHistory(name: String): List<ExerciseSetEntity>

    @Query("SELECT * FROM exercise_sets WHERE id=:id")
    suspend fun findSet(id: Long): ExerciseSetEntity?

    @Query("SELECT DISTINCT exerciseName FROM exercise_sets WHERE isCompleted=1")
    suspend fun performedNames(): List<String>

    @Query("""SELECT s.* FROM exercise_sets s JOIN workouts w ON s.workoutId=w.id
        WHERE s.exerciseName IN (:names) AND s.isCompleted=1 AND
        (w.finishedAtEpochMs IS NOT NULL OR w.id=:workoutId)
        ORDER BY w.startedAtEpochMs, w.id, s.completedAtEpochMs IS NULL, s.completedAtEpochMs,
        s.exerciseOrder, s.setNumber, s.id""")
    suspend fun recordRows(names: List<String>, workoutId: Long): List<ExerciseSetEntity>

    @Query("SELECT formula FROM equipment WHERE id=1")
    suspend fun formula(): String?

    @Transaction
    suspend fun refreshRecords(workoutId: Long, name: String) {
        val key = com.antigravity.ironlog.util.StatsCalculator.profileKey(name)
        val names = performedNames().filter { com.antigravity.ironlog.util.StatsCalculator.profileKey(it) == key }
        if (names.isEmpty()) return
        val index = com.antigravity.ironlog.util.PrEvaluator.Index(formula() ?: "Auto")
        for (row in recordRows(names, workoutId)) {
            val rated = index.rate(row)
            if (row.workoutId == workoutId && row != rated) updateSet(rated)
        }
    }

    @Query(
        """
        SELECT COUNT(*) FROM exercise_sets es
        INNER JOIN workouts w ON w.id = es.workoutId
        WHERE w.finishedAtEpochMs IS NOT NULL
          AND es.isCompleted = 1 AND (es.tags & 1) = 0
          AND LOWER(es.exerciseName) = LOWER(:exerciseName)
        """
    )
    suspend fun getCompletedHistoryCountForExercise(exerciseName: String): Int

    @Query("DELETE FROM exercise_sets WHERE id = :setId")
    suspend fun deleteSetById(setId: Long)

    @Query("DELETE FROM exercise_sets WHERE workoutId = :workoutId AND exerciseName = :exerciseName")
    suspend fun deleteExerciseFromWorkout(workoutId: Long, exerciseName: String)

    @Query("SELECT * FROM exercise_sets WHERE workoutId = :workoutId AND exerciseName = :exerciseName ORDER BY setNumber ASC")
    suspend fun getSetsForExercise(workoutId: Long, exerciseName: String): List<ExerciseSetEntity>

    @Query("SELECT * FROM exercise_sets WHERE workoutId = :workoutId ORDER BY exerciseOrder ASC, id ASC")
    suspend fun getSetsForWorkout(workoutId: Long): List<ExerciseSetEntity>

    @Query("UPDATE exercise_sets SET notes = :notes WHERE workoutId = :workoutId AND exerciseName = :exerciseName")
    suspend fun updateExerciseNotes(workoutId: Long, exerciseName: String, notes: String)

    @Query("UPDATE exercise_sets SET exerciseOrder = :order WHERE workoutId = :workoutId AND exerciseName = :exerciseName")
    suspend fun updateExerciseOrder(workoutId: Long, exerciseName: String, order: Int)

    @Query("DELETE FROM workouts")
    suspend fun clearAllWorkouts()

    @Transaction
    suspend fun replaceAllWorkouts(items: List<WorkoutWithSets>) {
        clearAllWorkouts()
        insertWorkoutsWithSets(items)
    }

    @Transaction
    suspend fun insertWorkoutsWithSets(items: List<WorkoutWithSets>): Int {
        var inserted = 0
        for (item in items) {
            val newWorkoutId = insertWorkout(item.workout.copy(id = 0))
            if (item.sets.isNotEmpty()) {
                val mappedSets = item.sets.map { set ->
                    set.copy(id = 0, workoutId = newWorkoutId)
                }
                insertSets(mappedSets)
            }
            inserted++
        }
        return inserted
    }

    // --- Workout Templates ---
    @Transaction
    @Query("SELECT * FROM workout_templates ORDER BY folderName ASC, isCustom DESC, createdAtEpochMs DESC")
    fun observeTemplates(): Flow<List<WorkoutTemplateWithExercises>>

    @Query("SELECT COUNT(*) FROM workout_templates")
    suspend fun getTemplateCount(): Int

    @Query("SELECT title FROM workout_templates")
    suspend fun getAllTemplateTitles(): List<String>

    @Query("UPDATE workout_templates SET folderName = :folderName WHERE id = :templateId")
    suspend fun updateTemplateFolder(templateId: Long, folderName: String)

    @Query("UPDATE workout_templates SET folderName = :newName WHERE folderName = :oldName")
    suspend fun renameTemplateFolder(oldName: String, newName: String)

    @Query("UPDATE workout_templates SET folderName = '' WHERE folderName = :folderName")
    suspend fun clearTemplateFolder(folderName: String)

    @Query("UPDATE workout_templates SET folderName = :folderName WHERE title = :title AND folderName = ''")
    suspend fun assignFolderIfEmpty(title: String, folderName: String)

    @Insert
    suspend fun insertTemplate(template: WorkoutTemplateEntity): Long

    @Insert
    suspend fun insertTemplateExercises(exercises: List<TemplateExerciseEntity>)

    @Query("DELETE FROM scheduled_workouts WHERE templateId = :templateId")
    suspend fun clearAssignments(templateId: Long)

    @Transaction
    suspend fun deleteWithSchedule(templateId:Long){
        clearAssignments(templateId)
        deleteTemplateById(templateId)
    }

    @Query("DELETE FROM workout_templates WHERE id = :templateId")
    suspend fun deleteTemplateById(templateId: Long)

    @Query("DELETE FROM template_exercises WHERE id = :exerciseId")
    suspend fun deleteTemplateExerciseById(exerciseId: Long)

    @Query("DELETE FROM template_exercises WHERE templateId = :templateId")
    suspend fun deleteTemplateExercisesForTemplate(templateId: Long)

    @Query("UPDATE workout_templates SET title = :title, subtitle = :subtitle, folderName = :folderName WHERE id = :templateId")
    suspend fun updateTemplateMeta(templateId: Long, title: String, subtitle: String, folderName: String)

    @Transaction
    suspend fun createTemplateWithExercises(
        template: WorkoutTemplateEntity,
        exercises: List<TemplateExerciseEntity>
    ): Long {
        val templateId = insertTemplate(template)
        if (exercises.isNotEmpty()) {
            insertTemplateExercises(
                exercises.mapIndexed { idx, ex ->
                    ex.copy(id = 0, templateId = templateId, orderIndex = idx)
                }
            )
        }
        return templateId
    }

    @Transaction
    suspend fun updateTemplateWithExercises(
        templateId: Long,
        title: String,
        subtitle: String,
        folderName: String,
        exercises: List<TemplateExerciseEntity>
    ) {
        updateTemplateMeta(templateId, title, subtitle, folderName)
        deleteTemplateExercisesForTemplate(templateId)
        if (exercises.isNotEmpty()) {
            insertTemplateExercises(
                exercises.mapIndexed { idx, ex ->
                    ex.copy(id = 0, templateId = templateId, orderIndex = idx)
                }
            )
        }
    }

    // --- Scheduled Workout Calendar ---
    @Query("SELECT * FROM scheduled_workouts ORDER BY dateIso ASC")
    fun observeScheduledWorkouts(): Flow<List<ScheduledWorkoutEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertScheduledWorkout(entry: ScheduledWorkoutEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertScheduledWorkouts(entries: List<ScheduledWorkoutEntity>)

    @Query("DELETE FROM scheduled_workouts WHERE dateIso = :dateIso")
    suspend fun deleteScheduledWorkout(dateIso: String)

    // --- Body Measurements ---
    @Query("SELECT * FROM body_measurements ORDER BY recordedAtEpochMs DESC")
    fun observeBodyMeasurements(): Flow<List<BodyMeasurementEntity>>

    @Insert
    suspend fun insertBodyMeasurement(measurement: BodyMeasurementEntity): Long

    @Query("DELETE FROM body_measurements WHERE id = :id")
    suspend fun deleteBodyMeasurementById(id: Long)

    // --- Daily / Weekly Weight Logs ---
    @Query("SELECT * FROM weight_logs ORDER BY recordedAtEpochMs DESC")
    fun observeWeightLogs(): Flow<List<WeightLogEntity>>

    @Insert
    suspend fun insertWeightLog(log: WeightLogEntity): Long

    @Query("DELETE FROM weight_logs WHERE id = :id")
    suspend fun deleteWeightLogById(id: Long)
}
