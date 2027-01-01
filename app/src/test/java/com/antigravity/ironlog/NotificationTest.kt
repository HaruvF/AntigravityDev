package com.antigravity.ironlog

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import com.antigravity.ironlog.data.local.WorkoutEntity
import com.antigravity.ironlog.data.local.WorkoutWithSets
import com.antigravity.ironlog.data.model.WeightUnit
import com.antigravity.ironlog.data.model.ThemeMode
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
            Notifications.updateActiveWorkoutNotification(context,session,timer,WeightUnit.KG,ThemeMode.PASTEL_POP)
            Notifications.postRestTimerFinishedNotification(context,session,WeightUnit.KG,ThemeMode.PASTEL_POP)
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

    @Test fun consecutiveTicksKeepTheDeadlineAndUseCurrentBrand() {
        val context=RuntimeEnvironment.getApplication()
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val manager=context.getSystemService(NotificationManager::class.java)
        val session=WorkoutWithSets(WorkoutEntity(id=9,name="Push",startedAtEpochMs=1),emptyList())
        val deadline=System.currentTimeMillis()+90000
        val timer=RestTimerState(90,90,true,true,1,deadline)
        for ((i,mode) in ThemeMode.entries.withIndex()) {
            val left=89-i
            Notifications.updateActiveWorkoutNotification(context,session,timer.copy(remainingSeconds=left),WeightUnit.KG,mode)
            val note=manager.activeNotifications.single { it.id==1101 }.notification
            assertEquals(left,note.extras.getInt(android.app.Notification.EXTRA_PROGRESS))
            assertEquals(90,note.extras.getInt(android.app.Notification.EXTRA_PROGRESS_MAX))
            assertEquals(deadline,note.`when`)
            assertEquals(mode.swatchHex.toInt(),note.color)
            assertNotNull(note.getLargeIcon())
            Notifications.postRestTimerFinishedNotification(context,session,WeightUnit.KG,mode)
            assertEquals(mode.swatchHex.toInt(),manager.activeNotifications.single{it.id==1102}.notification.color)
        }
        Notifications.updateActiveWorkoutNotification(context,session,RestTimerState(),WeightUnit.KG,ThemeMode.FORGE)
        assertFalse(manager.activeNotifications.any{it.id==1101})
    }
}
