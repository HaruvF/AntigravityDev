package com.antigravity.ironlog

import com.antigravity.ironlog.data.local.ExerciseSetEntity
import com.antigravity.ironlog.data.local.TemplateExerciseEntity
import com.antigravity.ironlog.data.local.WorkoutEntity
import com.antigravity.ironlog.data.local.WorkoutTemplateEntity
import com.antigravity.ironlog.data.local.WorkoutTemplateWithExercises
import com.antigravity.ironlog.data.local.WorkoutWithSets
import com.antigravity.ironlog.data.model.MuscleGroup
import com.antigravity.ironlog.data.model.TemplateSetPlan
import com.antigravity.ironlog.util.TemplateDefaultsHelper
import com.antigravity.ironlog.util.WorkoutPlans
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutPlansTest {
    private val first = ExerciseSetEntity(
        id = 1, workoutId = 1, exerciseName = "Bench Press", muscleGroup = "CHEST",
        setNumber = 1, reps = 8, weightKg = 45.359237, isCompleted = true
    )
    private val second = first.copy(id = 2, setNumber = 2, reps = 5, weightKg = 60.0)
    private val workout = WorkoutWithSets(
        WorkoutEntity(1, "Push", startedAtEpochMs = 10, finishedAtEpochMs = 20, sourceTemplateId = 7),
        listOf(second, first)
    )
    private val targets = listOf(TemplateSetPlan(8, 45.359237), TemplateSetPlan(5, 60.0))
    private val exercise = TemplateExerciseEntity(
        templateId = 7, orderIndex = 0, exerciseName = "Bench Press", muscleGroup = "CHEST",
        setPlanSpec = TemplateDefaultsHelper.encodeSetPlans(targets)
    )
    private val template = WorkoutTemplateWithExercises(WorkoutTemplateEntity(7, "Push"), listOf(exercise))

    @Test fun recoveryAndWarmupExclusions() {
        assertEquals(0, com.antigravity.ironlog.viewmodel.remaining(1000, 1001))
        assertEquals(2, com.antigravity.ironlog.viewmodel.remaining(2001, 1000))
        val session = workout.copy(sets = listOf(first.copy(tags = 1), second))
        assertEquals(300.0, session.totalVolumeKg, 0.001)
        assertEquals(listOf(second), session.completedSets)
        val tagged = listOf(targets.first().copy(isWarmup = true), targets.last())
        assertEquals(tagged, WorkoutPlans.drafts(session).single().setPlans)
        val saved = template.copy(exercises = listOf(exercise.copy(setPlanSpec = TemplateDefaultsHelper.encodeSetPlans(tagged))))
        assertFalse(WorkoutPlans.changed(session, saved))
        assertEquals(targets.takeLast(1), WorkoutPlans.history(listOf(session))["bench press"])
    }

    @Test fun warmupTemplateRoundTripAndLegacyPlans() {
        val ramp = com.antigravity.ironlog.util.LiftingMath.warmups(100.0, com.antigravity.ironlog.data.local.Equipment())
        val plans = TemplateDefaultsHelper.buildDefaultDraft("Bench Press", MuscleGroup.CHEST, true, 100.0, ramp).setPlans
        assertEquals(7, plans.size)
        assertTrue(plans.take(4).all { it.isWarmup })
        assertEquals(List(3) { TemplateSetPlan(5, 100.0) }, plans.drop(4))
        assertEquals(plans, TemplateDefaultsHelper.decodeSetPlans(TemplateDefaultsHelper.encodeSetPlans(plans), 3, 10, 0.0))
        assertEquals(targets, TemplateDefaultsHelper.decodeSetPlans("8:45.359237;5:60.0", 3, 10, 0.0))
    }

    @Test fun historyUsesOneLatestPerformanceInSetOrder() {
        val older = workout.copy(workout = workout.workout.copy(finishedAtEpochMs = 12), sets = listOf(first))
        val skipped = workout.copy(workout = workout.workout.copy(finishedAtEpochMs = 30),
            sets = listOf(first.copy(isCompleted = false)))
        val active = workout.copy(workout = workout.workout.copy(finishedAtEpochMs = null))
        val history = WorkoutPlans.history(listOf(skipped, older, active, workout))
        assertEquals(targets, history["bench press"])
        assertEquals(targets, WorkoutPlans.draft("Bench Press", MuscleGroup.CHEST, history.getValue("bench press")).setPlans)
        assertEquals(3, WorkoutPlans.draft("Bench Press", MuscleGroup.CHEST, emptyList()).defaultSets)
    }

    @Test fun skippedTargetsStayInTemplateButDoNotBecomePerformedDefaults() {
        val partial = workout.copy(sets = listOf(first, second.copy(isCompleted = false)))
        assertEquals(targets.take(1), WorkoutPlans.history(listOf(partial))["bench press"])
        assertEquals(targets, WorkoutPlans.drafts(partial).single().setPlans)
        assertFalse(WorkoutPlans.changed(partial, template))
    }

    @Test fun onlyPlanEditsTriggerAnUpdate() {
        assertFalse(WorkoutPlans.changed(workout, template))
        assertFalse(WorkoutPlans.changed(workout.copy(sets = listOf(first.copy(isPr = true, rpe = 9.0), second)), template))
        assertTrue(WorkoutPlans.changed(workout.copy(sets = listOf(first, second.copy(reps = 4))), template))
        assertTrue(WorkoutPlans.changed(workout.copy(sets = listOf(first.copy(weightKg = 55.0), second)), template))
        assertTrue(WorkoutPlans.changed(workout.copy(sets = listOf(first)), template))
        assertTrue(WorkoutPlans.changed(workout.copy(sets = emptyList()), template))
        assertTrue(WorkoutPlans.changed(workout.copy(workout = workout.workout.copy(name = "Heavy")), template))
    }

    @Test fun sessionNotesNeverOverwriteProgramInstructions() {
        val noted = workout.copy(sets = workout.sets.map { it.copy(notes = "Pause at the bottom") })
        val saved = template.copy(exercises = listOf(exercise.copy(notes = "Pause at the bottom")))
        assertFalse(WorkoutPlans.changed(noted, template))
        assertEquals("", WorkoutPlans.drafts(noted).single().notes)
        assertEquals("Pause at the bottom", WorkoutPlans.drafts(workout, saved).single().notes)
        assertFalse(WorkoutPlans.changed(noted, saved))
        assertFalse(WorkoutPlans.changed(workout, saved))
    }

    @Test fun todayOnlySwapNeverWritesSubstituteTargetsToOriginal() {
        val swapped = workout.copy(sets = listOf(first.copy(exerciseName = "Fly", weightKg = 10.0,
            originalExercise = first.exerciseName, originalMuscle = first.muscleGroup)))
        assertFalse(WorkoutPlans.changed(swapped, template))
        assertEquals(targets, WorkoutPlans.drafts(swapped, template).single().setPlans)
        assertEquals("Fly", WorkoutPlans.drafts(swapped).single().name)
    }

    @Test fun matchingExerciseInAnotherTemplateIsIndependent() {
        val other = WorkoutTemplateWithExercises(WorkoutTemplateEntity(8, "Push"),
            listOf(exercise.copy(templateId = 8, setPlanSpec = "", defaultSets = 1, defaultWeightKg = 30.0)))
        assertFalse(WorkoutPlans.changed(workout, other))
        val light = workout.copy(workout = workout.workout.copy(sourceTemplateId = 8),
            sets = listOf(first.copy(weightKg = 30.0, reps = 10)))
        assertFalse(WorkoutPlans.changed(light, other))
        assertFalse(WorkoutPlans.changed(workout, template))
    }

    @Test fun exerciseOrderIsPartOfThePlan() {
        val extra = exercise.copy(orderIndex = 1, exerciseName = "Fly")
        val two = template.copy(exercises = listOf(extra, exercise))
        val fly = workout.sets.map { it.copy(exerciseOrder = 1, exerciseName = "Fly") }
        assertFalse(WorkoutPlans.changed(workout.copy(sets = fly + workout.sets), two))
        val swapped = fly.map { it.copy(exerciseOrder = 0) } + workout.sets.map { it.copy(exerciseOrder = 1) }
        assertTrue(WorkoutPlans.changed(workout.copy(sets = swapped), two))
    }
}
