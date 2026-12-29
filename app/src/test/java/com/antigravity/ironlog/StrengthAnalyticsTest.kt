package com.antigravity.ironlog

import com.antigravity.ironlog.data.local.*
import com.antigravity.ironlog.util.StrengthAnalytics as Strength
import org.junit.Assert.*
import org.junit.Test

class StrengthAnalyticsTest {
    private val old = ExerciseSetEntity(1,1,"Squat","LEGS",1,5,100.0,isCompleted=true)
    private val next = old.copy(id=2)
    private fun session(day: Long, vararg sets: ExerciseSetEntity) = WorkoutWithSets(
        WorkoutEntity(day, "A", startedAtEpochMs = day, finishedAtEpochMs = day + 1), sets.toList())

    @Test fun currentEstimatesUseLatestEligibleDayForEachLift() {
        val bench = old.copy(exerciseName = "Barbell Bench Press - Medium Grip", reps = 1)
        val history = listOf(session(1, old.copy(weightKg = 200.0), bench),
            session(3, old.copy(tags = 8), bench.copy(tags = 16, weightKg = 180.0),
                bench.copy(exerciseName = "Dumbbell Bench Press", weightKg = 55.0)),
            session(2, old, next.copy(weightKg = 90.0), old.copy(tags = 1, weightKg = 160.0),
                old.copy(exerciseName = "Barbell Deadlift", weightKg = 180.0, reps = 1)))
        val maxes = Strength.currentMaxes(history, "Epley")
        assertEquals(100.0, maxes.getValue("bench press"), .001)
        assertEquals(116.6667, maxes.getValue("squat"), .001)
        assertEquals(180.0, maxes.getValue("deadlift"), .001)
        assertTrue(Strength.currentMaxes(listOf(session(1, old.copy(isCompleted = false))), "Epley").isEmpty())
    }

    @Test fun achievementsRememberWhenTheyWereFirstEarned() {
        val engine = com.antigravity.ironlog.util.AchievementsEngine
        val history = (1L..11L).map { day -> session(day, old.copy(weightKg = if (day < 3) 90.0 else 105.0)) }
        val earned = engine.evaluate(history.reversed(), weeklyGoal = 4).items.associateBy { it.id }
        assertEquals(4L, earned.getValue("squat_100").acquiredAt)
        assertEquals(11L, earned.getValue("cnt_10").acquiredAt)
        val later = engine.evaluate(emptyList(), weeklyGoal = 4)
            .withTrophyDates(mapOf("steps_5k" to 1234L, "wk_this_week" to 0L))
        assertEquals(2, later.unlockedCount)
        assertEquals(1234L, later.items.first { it.id == "steps_5k" }.acquiredAt)
        assertNull(later.items.first { it.id == "wk_this_week" }.acquiredAt)
    }

    @Test fun popupOnlyForNewTrophiesAndLifetimeMilestone() {
        val engine = com.antigravity.ironlog.util.AchievementsEngine
        val seen = (1..11).map { "old_$it" }.toSet()
        val new = engine.newlyEarned(seen, setOf("old_1", "steps_5k"))
        assertEquals(setOf("steps_5k", engine.META_ID), new)
        assertTrue(engine.newlyEarned(seen + new, setOf("steps_5k")).isEmpty())
    }

    @Test fun repRecordsRespectHigherRepsAndCap() {
        fun mask(reps: Int, kg: Double) = Strength.records(next.copy(reps = reps, weightKg = kg),
            listOf(old.copy(reps = 12, weightKg = 100.0)), "Epley").mask
        assertEquals(0, mask(8, 100.0))
        assertEquals(0, Strength.records(next.copy(reps = 11, rpe = 6.0),
            listOf(old.copy(reps = 12)), "Epley").mask)
        assertEquals(2, mask(8, 101.0))
        assertEquals(7, mask(12, 101.0))
        assertEquals(5, mask(13, 101.0))
        assertEquals(listOf("e1RM PR", "Volume PR"), Strength.badges(7, 22))
    }

    @Test fun recordsAreIndependent() {
        fun mask(set: ExerciseSetEntity) = Strength.records(set,listOf(old),"Epley").mask
        assertEquals(0, mask(next))
        assertEquals(7, mask(next.copy(weightKg=105.0)))
        assertEquals(0, mask(next.copy(weightKg=90.0,reps=3)))
        assertEquals(6, mask(next.copy(weightKg=65.0,reps=10)))
        assertEquals(0, mask(next.copy(weightKg=200.0,tags=1)))
        assertEquals(0,Strength.records(next,listOf(old.copy(tags=1)),"Epley").mask)
    }

    @Test fun normalizedScores() {
        assertEquals(387.9605,Strength.dots(600.0,90.0,false),0.001)
        assertEquals(79.7653,Strength.gl(600.0,90.0,false,false),0.001)
        assertEquals(0.0,Strength.gl(200.0,0.0,true,false),0.0)
        assertTrue(Strength.gl(200.0,70.0,true,true) != Strength.gl(200.0,70.0,true,false))
    }

    @Test fun cyclesKeepTonnageButProtectTrends() {
        val history = (1L..4L).map { day ->
            WorkoutWithSets(WorkoutEntity(day,"A", startedAtEpochMs=day,finishedAtEpochMs=day+1,
                sourceTemplateId=if (day == 4L) null else 1),listOf(old,next.copy(tags=8,weightKg=125.0),next.copy(tags=1)))
        }
        val body = BodyMeasurementEntity(1,1,80.0,175.0,87.0,37.0,estimatedBodyFatPct=15.0,leanBodyMassKg=68.0)
        val prefs = Equipment(cycleLength=2,formula="Epley")
        val points = Strength.trends(history,listOf(body,body.copy(recordedAtEpochMs=99,weightKg=120.0)),prefs,true,"Squat",0)
        assertEquals(2,points.size)
        assertEquals(2250.0,points.first().tonnage,0.01)
        assertNull(points.first().hard["LEGS"]) // No recorded effort
        assertEquals(Strength.dots(100.0*7/6,80.0,false),points.first().dots!!,0.01)
        assertTrue(Strength.trends(history,emptyList(),prefs,true,"Squat",8).first().max!! > points.first().max!!)
        assertNull(Strength.trends(history,emptyList(),prefs,false,null,0).first().max)
    }
}
