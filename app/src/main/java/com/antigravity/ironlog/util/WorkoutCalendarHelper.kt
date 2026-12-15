package com.antigravity.ironlog.util

import com.antigravity.ironlog.data.local.ScheduledWorkoutEntity
import com.antigravity.ironlog.data.local.WorkoutWithSets
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/**
 * Pure date-scheduling utilities for the Workout Calendar:
 * - Repeating a newly assigned workout in +X days (once or for the rest of the month)
 * - Copying the current week's scheduled workouts to next week (+7 days)
 * - Copying the previous month's routine calendar into a new month while preserving weekdays
 * - Checking whether the user has already completed a workout on a given day
 */
object WorkoutCalendarHelper {

    fun buildRepeatDates(
        startDate: LocalDate,
        intervalDays: Int,
        repeatForWholeMonth: Boolean
    ): List<LocalDate> {
        val step = intervalDays.coerceIn(1, 31)
        val result = mutableListOf<LocalDate>()
        var next = startDate.plusDays(step.toLong())
        if (!repeatForWholeMonth) {
            result.add(next)
            return result
        }
        val monthEnd = YearMonth.from(startDate).atEndOfMonth()
        while (!next.isAfter(monthEnd)) {
            result.add(next)
            next = next.plusDays(step.toLong())
        }
        return result
    }

    fun buildCopyWeekToNextWeek(
        scheduledWorkouts: List<ScheduledWorkoutEntity>,
        referenceDate: LocalDate = LocalDate.now()
    ): List<ScheduledWorkoutEntity> {
        val weekStart = referenceDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val weekEnd = weekStart.plusDays(6)
        return scheduledWorkouts.mapNotNull { entry ->
            val date = runCatching { LocalDate.parse(entry.dateIso) }.getOrNull() ?: return@mapNotNull null
            if (!date.isBefore(weekStart) && !date.isAfter(weekEnd)) {
                ScheduledWorkoutEntity(
                    dateIso = date.plusDays(7).toString(),
                    templateId = entry.templateId
                )
            } else {
                null
            }
        }
    }

    /**
     * Copies a previous month's scheduled workouts into [targetMonth], keeping each workout
     * aligned to the same weekday & week-of-month occurrence (e.g. 1st Mon -> 1st Mon, 2nd Wed -> 2nd Wed).
     * If [targetMonth] has a 5th occurrence of a weekday that had an entry on week 4 of the previous month,
     * it carries that weekday's template forward so the weekly cadence stays unbroken.
     */
    fun buildCopiedMonthSchedule(
        scheduledWorkouts: List<ScheduledWorkoutEntity>,
        sourceMonth: YearMonth,
        targetMonth: YearMonth
    ): List<ScheduledWorkoutEntity> {
        val sourceEntries = scheduledWorkouts.mapNotNull { entry ->
            val date = runCatching { LocalDate.parse(entry.dateIso) }.getOrNull() ?: return@mapNotNull null
            if (YearMonth.from(date) == sourceMonth) date to entry.templateId else null
        }
        if (sourceEntries.isEmpty()) return emptyList()

        // Map (dayOfWeek, occurrenceIndex 0-based) -> templateId
        val byWeekdayAndOcc = mutableMapOf<Pair<DayOfWeek, Int>, Long>()
        val lastByWeekday = mutableMapOf<DayOfWeek, Long>()
        for ((date, tplId) in sourceEntries.sortedBy { it.first }) {
            val occ = (date.dayOfMonth - 1) / 7
            byWeekdayAndOcc[date.dayOfWeek to occ] = tplId
            lastByWeekday[date.dayOfWeek] = tplId
        }

        val result = mutableListOf<ScheduledWorkoutEntity>()
        val daysInTarget = targetMonth.lengthOfMonth()
        for (day in 1..daysInTarget) {
            val targetDate = targetMonth.atDay(day)
            val occ = (day - 1) / 7
            val tplId = byWeekdayAndOcc[targetDate.dayOfWeek to occ]
                ?: if (occ >= 4) lastByWeekday[targetDate.dayOfWeek] else null
            if (tplId != null) {
                result.add(ScheduledWorkoutEntity(dateIso = targetDate.toString(), templateId = tplId))
            }
        }
        return result
    }

    fun countInMonth(
        scheduledWorkouts: List<ScheduledWorkoutEntity>,
        month: YearMonth
    ): Int = scheduledWorkouts.count { entry ->
        val date = runCatching { LocalDate.parse(entry.dateIso) }.getOrNull()
        date != null && YearMonth.from(date) == month
    }

    /**
     * Returns true if at least one completed workout occurred on [date] (checking finishedAtEpochMs
     * when available, falling back to startedAtEpochMs).
     */
    fun hasCompletedWorkoutOnDate(
        completedWorkouts: List<WorkoutWithSets>,
        date: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Boolean = completedWorkouts.any { session ->
        val epochMs = session.workout.finishedAtEpochMs ?: session.workout.startedAtEpochMs
        val sessionDate = Instant.ofEpochMilli(epochMs).atZone(zoneId).toLocalDate()
        sessionDate == date
    }
}
