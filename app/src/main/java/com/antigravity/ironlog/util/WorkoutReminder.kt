package com.antigravity.ironlog.util

import android.app.AlarmManager
import android.content.Context
import com.antigravity.ironlog.IronLogApplication
import com.antigravity.ironlog.data.local.WorkoutWithSets
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

object WorkoutReminder {
    const val ACTION = "com.antigravity.ironlog.FINISH_REMINDER"
    private const val TIMEOUT = 10 * 60_000L
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var timer: Job? = null

    private fun prefs(app: Context) = app.getSharedPreferences("workout_reminder", Context.MODE_PRIVATE)

    // Keep the original deadline across process restarts. A zero deadline means already notified.
    @Synchronized
    fun observe(app: IronLogApplication, session: WorkoutWithSets?, edited: Boolean = false) {
        val saved = prefs(app)
        val alarm = app.getSystemService(AlarmManager::class.java)
        val operation = RestActions.action(app, ACTION, 0)
        timer?.cancel()
        if (session == null) {
            saved.edit().clear().apply()
            alarm.cancel(operation)
            WorkoutNotificationManager.dismissReminder(app)
            return
        }
        val key = SessionRules.activityKey(session)
        val deadline = if (!edited && saved.getString("key", null) == key) {
            saved.getLong("deadline", 0L)
        } else {
            WorkoutNotificationManager.dismissReminder(app)
            val next = System.currentTimeMillis() + TIMEOUT
            saved.edit().putString("key", key).putLong("deadline", next).apply()
            next
        }
        if (deadline == 0L) return
        alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, deadline, operation)
        // Inexact Android alarms can be batched. Also run on time while the process is awake.
        timer = scope.launch {
            delay((deadline - System.currentTimeMillis()).coerceAtLeast(0))
            checkDue(app)
        }
    }

    suspend fun checkDue(app: IronLogApplication) {
        val session = app.database.workoutDao().observeActiveWorkout().first() ?: return
        synchronized(this) {
            val saved = prefs(app)
            val deadline = saved.getLong("deadline", 0L)
            if (deadline == 0L || deadline > System.currentTimeMillis()) return
            if (saved.getString("key", null) != SessionRules.activityKey(session)) {
                observe(app, session)
                return
            }
            saved.edit().putLong("deadline", 0L).apply()
            WorkoutNotificationManager.postReminder(app, session)
        }
    }
}
