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

    @Transaction
    @Query("SELECT * FROM workouts WHERE finishedAtEpochMs IS NULL ORDER BY startedAtEpochMs DESC LIMIT 1")
    fun observeActiveWorkout(): Flow<WorkoutWithSets?>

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

    @Update
    suspend fun updateWorkout(workout: WorkoutEntity)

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

    @Query("UPDATE exercise_sets SET rpe = :rpe WHERE id = :setId")
    suspend fun updateSetRpe(setId: Long, rpe: Double)

    @Query("UPDATE exercise_sets SET isPr = :isPr WHERE id = :setId")
    suspend fun updateSetPr(setId: Long, isPr: Boolean)

    @Query("SELECT COUNT(*) FROM exercise_sets WHERE isPr = 1")
    suspend fun getPrSetCount(): Int

    @Query(
        """
        SELECT COUNT(*) FROM exercise_sets es
        INNER JOIN workouts w ON w.id = es.workoutId
        WHERE w.finishedAtEpochMs IS NOT NULL
          AND es.isCompleted = 1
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
