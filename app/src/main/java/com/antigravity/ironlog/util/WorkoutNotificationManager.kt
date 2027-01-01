package com.antigravity.ironlog.util

import android.Manifest
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.antigravity.ironlog.data.model.ThemeMode
import com.antigravity.ironlog.ui.theme.logoResForTheme
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.antigravity.ironlog.MainActivity
import com.antigravity.ironlog.R
import com.antigravity.ironlog.data.local.WorkoutWithSets
import com.antigravity.ironlog.data.model.WeightUnit
import com.antigravity.ironlog.viewmodel.RestTimerState

/**
 * Manages:
 * 1. Ongoing rest notification showing workout name,
 *    next set (exercise, weight, reps), and a depleting progress bar for active rest timers.
 * 2. Rest completion alert cleared when the log changes or another rest starts.
 */
object WorkoutNotificationManager {

    private const val CHANNEL_ACTIVE_WORKOUT = "rpe11_active_workout"
    private const val CHANNEL_REST_DONE = "rpe11_rest_complete_v3"
    private const val NOTIF_ID_ACTIVE_WORKOUT = 1101
    private const val NOTIF_ID_REST_DONE = 1102

    private const val REMINDER_ID = 1103
    private const val REMINDER_CHANNEL = "workout_inactivity"

    // Android masks status icons to alpha. Keep the full-color brand in the
    // large icon, sampling the 512px source only when the logo changes.
    private var cachedLogo: Pair<Int, Bitmap>? = null

    @Synchronized private fun logo(context: Context, theme: ThemeMode): Bitmap {
        val id = logoResForTheme(theme)
        cachedLogo?.takeIf { it.first == id }?.let { return it.second }
        val bitmap = BitmapFactory.decodeResource(context.resources, id, BitmapFactory.Options().apply { inSampleSize = 4 })
        cachedLogo = id to bitmap
        return bitmap
    }

    private fun NotificationCompat.Builder.restBrand(context: Context, theme: ThemeMode) =
        setSmallIcon(R.drawable.ic_rest_timer)
            .setLargeIcon(logo(context, theme))
            .setColor(theme.swatchHex.toInt())

    fun dismissReminder(context: Context) {
        NotificationManagerCompat.from(context).cancel(REMINDER_ID)
    }

    // Permission may be revoked between building a notification and handing it to Android.
    private fun post(context: Context, id: Int, notification: android.app.Notification) {
        try {
            if (canPostNotifications(context)) NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
            // Timers and reminders remain independent of notification permission.
        }
    }

    fun postReminder(context: Context, session: WorkoutWithSets) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)
        val intent = Intent(context, MainActivity::class.java)
            .setAction(WorkoutReminder.ACTION).putExtra("id", session.workout.id)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val open = PendingIntent.getActivity(context, REMINDER_ID, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, REMINDER_CHANNEL)
            .setSmallIcon(R.drawable.rpe11_launcher_fg)
            .setContentTitle("Finish workout?")
            .setContentText(session.workout.name + " • Tap to review and finish")
            .setContentIntent(open)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .build()
        post(context, REMINDER_ID, notification)
    }

    fun ensureChannels(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val activeChannel = NotificationChannel(
            CHANNEL_ACTIVE_WORKOUT,
            "Active Workout Status",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Live workout progress, next set, and depleting rest timer bar"
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
        }
        nm.createNotificationChannel(activeChannel)

        val restChannel = NotificationChannel(
            CHANNEL_REST_DONE,
            "Rest Timer Complete",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Rest alerts with app-controlled theme audio"
            setSound(null, null)
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 220, 100, 260)
        }
        nm.createNotificationChannel(restChannel)
        nm.createNotificationChannel(NotificationChannel(REMINDER_CHANNEL, "Workout reminders", NotificationManager.IMPORTANCE_DEFAULT))
    }

    private fun canPostNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private fun openAppPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun formatNextSetLine(activeWorkout: WorkoutWithSets, weightUnit: WeightUnit): String {
        val anchor=activeWorkout.sets.firstOrNull { it.id==activeWorkout.workout.restAnchor }
        val nextSet = anchor?.supersetGroupId?.let { SessionRules.nextInGroup(activeWorkout.sets,it) } ?: activeWorkout.sets
            .sortedWith(compareBy({ it.exerciseOrder }, { it.setNumber }, { it.id }))
            .firstOrNull { !it.isCompleted }
            ?: return "All sets complete — tap Finish!"

        val loadText = if (nextSet.weightKg > 0.0) {
            "${weightUnit.format(nextSet.weightKg)} × ${nextSet.reps} reps"
        } else {
            "BW × ${nextSet.reps} reps"
        }
        return "Next: ${nextSet.exerciseName} • $loadText"
    }

    fun updateActiveWorkoutNotification(
        context: Context,
        activeWorkout: WorkoutWithSets?,
        restTimerState: RestTimerState,
        weightUnit: WeightUnit,
        theme: ThemeMode
    ) {
        if (activeWorkout == null) {
            cancelActiveWorkoutNotification(context)
            return
        }

        val isResting = restTimerState.isVisible && restTimerState.remainingSeconds > 0 && restTimerState.totalSeconds > 0
        if (!isResting) {
            cancelActiveWorkoutNotification(context)
            return
        }
        if (!canPostNotifications(context)) return
        val manager = context.getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ACTIVE_WORKOUT) == null) ensureChannels(context)
        val nextSetLine = formatNextSetLine(activeWorkout, weightUnit)
        val title = activeWorkout.workout.name
        val restClock = String.format(java.util.Locale.US, "%d:%02d",
            restTimerState.remainingSeconds / 60, restTimerState.remainingSeconds % 60)
        val body = "Rest $restClock • $nextSetLine"

        val builder = NotificationCompat.Builder(context, CHANNEL_ACTIVE_WORKOUT)
            .restBrand(context, theme)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openAppPendingIntent(context))

        restTimerState.endsAt?.takeIf { restTimerState.isRunning }?.let { end ->
            val id = activeWorkout.workout.id
            builder.setWhen(end).setUsesChronometer(true).setChronometerCountDown(true)
                .setTimeoutAfter((end - System.currentTimeMillis()).coerceAtLeast(1L))
                .setContentText(nextSetLine).setStyle(NotificationCompat.BigTextStyle().bigText(nextSetLine))
                .addAction(0, "+30s", RestActions.action(context, RestActions.ADD, id,end))
                .addAction(0, "Skip", RestActions.action(context, RestActions.SKIP, id,end))
                .addAction(0, "−30s", RestActions.action(context, RestActions.SUBTRACT, id,end))
        }
        builder.setProgress(restTimerState.totalSeconds, restTimerState.remainingSeconds, false)

        post(context, NOTIF_ID_ACTIVE_WORKOUT, builder.build())
    }

    fun dismissRestDone(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIF_ID_REST_DONE)
    }

    fun cancelActiveWorkoutNotification(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(NOTIF_ID_ACTIVE_WORKOUT)
        }
    }

    fun postRestTimerFinishedNotification(
        context: Context,
        activeWorkout: WorkoutWithSets?,
        weightUnit: WeightUnit,
        theme: ThemeMode
    ) {
        ensureChannels(context)
        if (!canPostNotifications(context)) return

        val nextLine = if (activeWorkout != null) {
            formatNextSetLine(activeWorkout, weightUnit)
        } else {
            "Get back under the bar!"
        }

        val notif = NotificationCompat.Builder(context, CHANNEL_REST_DONE)
            .restBrand(context, theme)
            .setContentTitle("LET'S GOOO! 🔥 Rest Complete")
            .setContentText(nextLine)
            .setStyle(NotificationCompat.BigTextStyle().bigText(nextLine))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setTimeoutAfter(120000L)
            .setAutoCancel(true)
            .setVibrate(longArrayOf(0, 220, 100, 260))
            .setContentIntent(openAppPendingIntent(context))
            .build()

        post(context, NOTIF_ID_REST_DONE, notif)
    }
}
