package com.antigravity.ironlog.util

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.antigravity.ironlog.data.model.ThemeMode

/**
 * Switches the Android home-screen app launcher icon via <activity-alias>
 * to match the user's selected theme (Cyberpunk, Pastel Pop, or Abyssal Metal).
 */
object AppIconSwitcher {

    private fun aliasFor(mode: ThemeMode): String = when (mode) {
        ThemeMode.CYBERPUNK -> "com.antigravity.ironlog.LauncherCyberpunk"
        ThemeMode.PASTEL_POP -> "com.antigravity.ironlog.LauncherPastel"
        ThemeMode.FORGE, ThemeMode.ABYSSAL_METAL -> "com.antigravity.ironlog.LauncherMetal"
    }

    fun applyForTheme(context: Context, mode: ThemeMode) {
        runCatching {
            val pm = context.packageManager
            val targetAlias = aliasFor(mode)
            val allAliases = ThemeMode.entries.map { aliasFor(it) }.distinct()

            // Enable target FIRST so the launcher never sees zero active entry points
            val targetComponent = ComponentName(context.packageName, targetAlias)
            if (pm.getComponentEnabledSetting(targetComponent) != PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                pm.setComponentEnabledSetting(
                    targetComponent,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP
                )
            }

            // Disable the other aliases
            allAliases.filter { it != targetAlias }.forEach { other ->
                val comp = ComponentName(context.packageName, other)
                if (pm.getComponentEnabledSetting(comp) != PackageManager.COMPONENT_ENABLED_STATE_DISABLED) {
                    pm.setComponentEnabledSetting(
                        comp,
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP
                    )
                }
            }
        }
    }
}
