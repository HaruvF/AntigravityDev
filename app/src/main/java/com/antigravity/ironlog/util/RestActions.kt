package com.antigravity.ironlog.util

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.room.withTransaction
import com.antigravity.ironlog.IronLogApplication
import com.antigravity.ironlog.viewmodel.RestTimerState
import com.antigravity.ironlog.viewmodel.remaining
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

class RestActions : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val token = goAsync()
        val app = context.applicationContext as IronLogApplication
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (intent.action == WorkoutReminder.ACTION) WorkoutReminder.checkDue(app)
                else handle(app, intent.action.orEmpty(), intent.getLongExtra("id", -1),intent.getLongExtra("deadline",0))
            } finally { token.finish() }
        }
    }

    companion object {
        const val SUBTRACT = "rest.subtract"
        const val ADD = "rest.add"
        const val SKIP = "rest.skip"
        const val EXPIRE = "rest.expire"

        fun action(context: Context, type: String, id: Long, deadline:Long=0): PendingIntent = PendingIntent.getBroadcast(
            context, id.hashCode(), Intent(context, RestActions::class.java).setAction(type)
                .setData(if(deadline==0L)null else android.net.Uri.parse("rpe11://rest/$id/$deadline"))
                .putExtra("deadline",deadline).putExtra("id", id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        fun schedule(context: Context, id: Long, end: Long?) {
            val alarm = context.getSystemService(AlarmManager::class.java)
            val operation = action(context, EXPIRE, id)
            if (end == null) alarm.cancel(operation)
            else alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, end, operation)
        }

        suspend fun handle(app: IronLogApplication, type: String, id: Long, deadline: Long=0) {
            val dao = app.database.workoutDao()
            val now = System.currentTimeMillis()
            val session = app.database.withTransaction {
                val current = dao.activeById(id) ?: return@withTransaction null
                if (current.id != id) return@withTransaction null
                val end = current.restEndsAt ?: return@withTransaction null
                if(type !in listOf(ADD,SUBTRACT,SKIP,EXPIRE))return@withTransaction null
                if (type == EXPIRE && end > now) return@withTransaction null
                if(type!=EXPIRE && (end<=now || deadline!=end))return@withTransaction null
                if (type == ADD || (type==SUBTRACT && end-now>30000)) {
                    val later = minOf(now + 600000, end + if(type==ADD) 30000 else -30000)
                    dao.saveRest(id, later, maxOf(current.restTotal, remaining(later, now)), 0, current.restAnchor)
                } else dao.saveRest(id, null, 0, 0, null)
                dao.getWorkout(id)
            } ?: return
            if (type != EXPIRE) WorkoutReminder.observe(app, session, edited = true)
            val w = session.workout
            if(dao.activeById(id)?.restEndsAt!=w.restEndsAt)return
            schedule(app, id, w.restEndsAt)
            val prefs = app.preferencesRepository.preferencesFlow.first()
            val end = w.restEndsAt
            if (end != null) {
                WorkoutNotificationManager.updateActiveWorkoutNotification(app, session,
                    RestTimerState(w.restTotal, remaining(end, now), true, true, w.restAnchor, end), prefs.weightUnit, prefs.themeMode)
            } else {
                WorkoutNotificationManager.cancelActiveWorkoutNotification(app)
                if (type == EXPIRE && dao.activeById(id) != null && dao.getWorkout(id) == session) {
                    WorkoutNotificationManager.postRestTimerFinishedNotification(app, session, prefs.weightUnit, prefs.themeMode)
                    if (prefs.soundEffectsEnabled) ThemeSoundEngine.timerCue(app, prefs.restSound)
                }
            }
        }
    }
}
