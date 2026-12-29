package com.antigravity.ironlog

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import com.antigravity.ironlog.data.local.WorkoutEntity
import com.antigravity.ironlog.data.local.WorkoutWithSets
import com.antigravity.ironlog.data.model.WeightUnit
import com.antigravity.ironlog.util.WorkoutNotificationManager as Notifications
import com.antigravity.ironlog.viewmodel.RestTimerState
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],manifest=Config.NONE,application=Application::class)
class NotificationTest {
    @Test fun deniedGrantedAndRevoked() {
        val context=RuntimeEnvironment.getApplication()
        val manager=context.getSystemService(NotificationManager::class.java)
        val session=WorkoutWithSets(WorkoutEntity(id=9,name="Push",startedAtEpochMs=1),emptyList())
        val timer=RestTimerState(90,60,true,true,1,System.currentTimeMillis()+60000)
        fun send() {
            Notifications.postReminder(context,session)
            Notifications.updateActiveWorkoutNotification(context,session,timer,WeightUnit.KG)
            Notifications.postRestTimerFinishedNotification(context,session,WeightUnit.KG)
        }
        shadowOf(context).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        send()
        assertEquals(0,manager.activeNotifications.size)
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        send()
        assertEquals(3,manager.activeNotifications.size)
        assertEquals(3,manager.activeNotifications.first { it.id==1101 }.notification.actions.size)
        manager.cancelAll()
        shadowOf(context).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        send()
        assertEquals(0,manager.activeNotifications.size)
        assertEquals(60,timer.remainingSeconds)
    }
}
