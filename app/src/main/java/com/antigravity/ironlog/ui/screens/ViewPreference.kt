package com.antigravity.ironlog.ui.screens

import android.content.SharedPreferences
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext

/** Shared by the drawer destinations and included in the portable personal archive. */
@Composable
internal fun viewPreference(key:String, fallback:String=""): Pair<String,(String)->Unit> {
    val prefs=LocalContext.current.getSharedPreferences("training_views",0)
    var value by remember(prefs,key) { mutableStateOf(prefs.getString(key,fallback) ?: fallback) }
    DisposableEffect(prefs,key) {
        val listener=SharedPreferences.OnSharedPreferenceChangeListener { _, changed ->
            if(changed==key || changed==null) value=prefs.getString(key,fallback) ?: fallback
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return value to { next -> if(next!=value) { value=next; prefs.edit().putString(key,next).apply() } }
}
