package com.antigravity.ironlog

import android.app.Application
import com.antigravity.ironlog.data.WorkoutRepository
import com.antigravity.ironlog.data.health.HealthConnectManager
import com.antigravity.ironlog.data.local.IronLogDatabase
import com.antigravity.ironlog.data.preferences.UserPreferencesRepository

class IronLogApplication : Application() {

    val database: IronLogDatabase by lazy {
        IronLogDatabase.getInstance(this)
    }

    val workoutRepository: WorkoutRepository by lazy {
        WorkoutRepository(applicationContext, database.workoutDao())
    }

    val preferencesRepository: UserPreferencesRepository by lazy {
        UserPreferencesRepository(this)
    }

    val healthConnectManager: HealthConnectManager by lazy {
        HealthConnectManager(this)
    }
}
