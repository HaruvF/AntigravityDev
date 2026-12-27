package com.antigravity.ironlog

import com.antigravity.ironlog.data.local.*
import com.antigravity.ironlog.util.SessionRules
import com.antigravity.ironlog.util.LiftingMath
import org.junit.Assert.*
import org.junit.Test

class SessionRulesTest {
    private fun row(n: Int, kg: Double, done: Boolean = false, tags: Int = 0) =
        ExerciseSetEntity(n.toLong(), 1, "Squat", "LEGS", n, 5, kg, isCompleted = done, tags = tags)

    @Test fun historyUsesFirstCompletionThenSavedOrder() {
        val squat = row(1, 100.0, true).copy(completedAtEpochMs = 300)
        val bench = row(2, 80.0, true).copy(exerciseName = "Bench", exerciseOrder = 1, completedAtEpochMs = 100)
        val curl = row(3, 10.0, true).copy(exerciseName = "Curl", exerciseOrder = 3)
        val row = row(4, 60.0, true).copy(exerciseName = "Row", exerciseOrder = 2)
        val groups = SessionRules.historyExercises(listOf(squat, curl, row, bench.copy(id = 5, completedAtEpochMs = 500), bench))
        assertEquals(listOf("Bench", "Squat", "Row", "Curl"), groups.map { it.first })
        assertEquals(2, groups.first().second.size)
    }

    @Test fun reminderTracksEditsAndCompletionButNotBackgroundTimerChanges() {
        val w = WorkoutEntity(1, "Squat", startedAtEpochMs = 1)
        val first = row(1, 60.0)
        val session = WorkoutWithSets(w, listOf(first, row(2, 80.0)))
        val key = SessionRules.activityKey(session)
        assertEquals(key, SessionRules.activityKey(session.copy(workout = w.copy(restEndsAt = 900),
            sets = session.sets.reversed())))
        assertNotEquals(key, SessionRules.activityKey(session.copy(workout = w.copy(name = "Legs"))))
        for (edit in listOf(first.copy(isCompleted = true), first.copy(weightKg = 62.5),
            first.copy(reps = 6), first.copy(exerciseOrder = 3), first.copy(notes = "Pause"))) {
            assertNotEquals(key, SessionRules.activityKey(session.copy(sets = listOf(edit, session.sets.last()))))
        }
    }

    @Test fun addSetDoesNotOverwriteRestOfSession() {
        val rows = listOf(row(1, 20.0, true, 1), row(2, 60.0, true), row(3, 70.0), row(4, 80.0), row(5, 50.0, tags = 4))
        val writes = SessionRules.addSetTargets(rows, 60.0, 5, 2)
        assertEquals(listOf(row(3, 60.0).copy(targetReps = 5)), writes)
        assertTrue(SessionRules.addSetTargets(rows + row(6, 60.0), 60.0, 5, 2).isEmpty())
        val inserted = SessionRules.addSetTargets(rows.take(2), 60.0, 5, 2).single()
        assertEquals(3, inserted.setNumber)
        assertFalse(inserted.isCompleted)
    }

    @Test fun backoffOnlyFromHighestAndOnlyOnce() {
        val rows = listOf(row(1, 120.0, true, 1), row(2, 60.0, true), row(3, 80.0, true), row(4, 70.0))
        assertEquals(3L, SessionRules.backoffSource(rows))
        assertNull(SessionRules.backoffSource(rows + row(5, 65.0, tags = 4)))
        assertNull(SessionRules.backoffSource(rows + row(5, 90.0)))
        assertEquals(2, SessionRules.backoffCount(1, null))
        assertEquals(2, SessionRules.backoffCount(1, 1))
        assertEquals(3, SessionRules.backoffCount(3, null))
        for (drop in listOf(20,25)) {
            val plan = LiftingMath.rampPlan(100.0, 5, Equipment(), true, true, drop)
            assertEquals(listOf(100.0 - drop, 100.0 - drop), plan.takeLast(2).map { it.weightKg })
        }
    }

    private fun session(i: Long, effort: Double?, kg: Double = 60.0, name: String = "Squat") =
        WorkoutWithSets(WorkoutEntity(i, name, startedAtEpochMs = i, finishedAtEpochMs = i),
            listOf(row(1, 20.0, true, 1).copy(rpe = 6.0), row(2, kg, true).copy(rpe = effort, exerciseName = name)))

    @Test fun recoveryRequiresFourRatedStagnantSessions() {
        val hard = (1L..4L).map { session(it, 9.5) }
        assertTrue(SessionRules.effort(hard).recovery)
        assertFalse(SessionRules.effort(hard.take(3)).recovery)
        assertFalse(SessionRules.effort(hard + session(5, null)).recovery)
        assertFalse(SessionRules.effort(hard.take(3) + session(4, 10.0, 65.0)).recovery)
        assertFalse(SessionRules.effort((1L..4L).map { session(it, 10.0, name = "Lift $it") }).recovery)
        val result = SessionRules.effort(listOf(session(1, 7.5),session(2, 9.0),session(3, null),session(4, 10.0)))
        assertEquals(3, result.rated)
        assertEquals(2, result.productive)
    }
}
