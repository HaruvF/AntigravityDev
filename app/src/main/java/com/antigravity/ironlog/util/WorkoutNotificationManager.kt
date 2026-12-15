package com.antigravity.ironlog.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.net.Uri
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
 * 1. Ongoing active-workout notification showing workout name, elapsed time,
 *    next set (exercise, weight, reps), and a depleting progress bar for active rest timers.
 * 2. High-priority "LET'S GOOO!" push notification with custom hype sound when rest finishes.
 */
object WorkoutNotificationManager {

    private const val CHANNEL_ACTIVE_WORKOUT = "rpe11_active_workout"
    private const val CHANNEL_REST_DONE = "rpe11_rest_done_lets_go_v2"
    private const val NOTIF_ID_ACTIVE_WORKOUT = 1101
    private const val NOTIF_ID_REST_DONE = 1102

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val activeChannel = NotificationChannel(
            CHANNEL_ACTIVE_WORKOUT,
            "Active Workout Status",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Live workout progress, elapsed time, next set, and depleting rest timer bar"
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
        }
        nm.createNotificationChannel(activeChannel)

        val soundUri = Uri.parse("android.resource://${context.packageName}/${R.raw.sfx_rest_lets_go}")
        val audioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val restChannel = NotificationChannel(
            CHANNEL_REST_DONE,
            "Rest Timer Complete (LET'S GOOO!)",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alerts you with a LET'S GOOO! sound when your rest timer finishes"
            setSound(soundUri, audioAttrs)
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 220, 100, 260)
        }
        nm.createNotificationChannel(restChannel)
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
        val nextSet = activeWorkout.sets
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
        weightUnit: WeightUnit
    ) {
        if (activeWorkout == null) {
            cancelActiveWorkoutNotification(context)
            return
        }
        ensureChannels(context)
        if (!canPostNotifications(context)) return

        val elapsedSec = ((System.currentTimeMillis() - activeWorkout.workout.startedAtEpochMs) / 1000L)
            .coerceAtLeast(0L)
        val elapsedStr = StatsCalculator.formatDuration(elapsedSec)
        val nextSetLine = formatNextSetLine(activeWorkout, weightUnit)

        val isResting = restTimerState.isVisible && restTimerState.remainingSeconds > 0 && restTimerState.totalSeconds > 0
        val title = "${activeWorkout.workout.name} • $elapsedStr"
        val body = if (isResting) {
            val m = restTimerState.remainingSeconds / 60
            val s = restTimerState.remainingSeconds % 60
            val restClock = String.format(java.util.Locale.US, "%d:%02d", m, s)
            "Rest $restClock • $nextSetLine"
        } else {
            nextSetLine
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_ACTIVE_WORKOUT)
            .setSmallIcon(R.drawable.rpe11_launcher_fg)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openAppPendingIntent(context))

        if (isResting) {
            // Depleting progress bar: starts full (totalSeconds) and drains down to 0
            builder.setProgress(restTimerState.totalSeconds, restTimerState.remainingSeconds, false)
        } else {
            builder.setProgress(0, 0, false)
        }

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIF_ID_ACTIVE_WORKOUT, builder.build())
        }
    }

    fun cancelActiveWorkoutNotification(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(NOTIF_ID_ACTIVE_WORKOUT)
        }
    }

    fun postRestTimerFinishedNotification(
        context: Context,
        activeWorkout: WorkoutWithSets?,
        weightUnit: WeightUnit
    ) {
        ensureChannels(context)
        if (!canPostNotifications(context)) return

        val nextLine = if (activeWorkout != null) {
            formatNextSetLine(activeWorkout, weightUnit)
        } else {
            "Get back under the bar!"
        }
        val soundUri = Uri.parse("android.resource://${context.packageName}/${R.raw.sfx_rest_lets_go}")

        val notif = NotificationCompat.Builder(context, CHANNEL_REST_DONE)
            .setSmallIcon(R.drawable.rpe11_launcher_fg)
            .setContentTitle("LET'S GOOO! 🔥 Rest Complete")
            .setContentText(nextLine)
            .setStyle(NotificationCompat.BigTextStyle().bigText(nextLine))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setSound(soundUri)
            .setVibrate(longArrayOf(0, 220, 100, 260))
            .setContentIntent(openAppPendingIntent(context))
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIF_ID_REST_DONE, notif)
        }
    }
}
