package com.antigravity.ironlog.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.antigravity.ironlog.data.model.CalorieGoalMode
import com.antigravity.ironlog.data.model.CoachSuggestionFrequency
import com.antigravity.ironlog.data.model.CompletionAnimationMode
import com.antigravity.ironlog.data.model.PrTimeRange
import com.antigravity.ironlog.data.model.SetCompletionAnimationStyle
import com.antigravity.ironlog.data.model.ThemeMode
import com.antigravity.ironlog.data.model.UserPreferences
import com.antigravity.ironlog.data.model.WeightUnit
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import org.json.JSONArray
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "ironlog_prefs")

class UserPreferencesRepository(private val context: Context) {

    private val bootThemePrefs by lazy {
        context.getSharedPreferences("rpe11_boot_theme", Context.MODE_PRIVATE)
    }

    /**
     * Synchronous startup read so frame #0 renders with the exact persisted theme
     * (zero flash of the wrong theme on launch).
     */
    fun getCachedThemeModeSync(): ThemeMode =
        ThemeMode.fromName(bootThemePrefs.getString("theme_mode", null))

    private object Keys {
        val ATHLETE_NAME = stringPreferencesKey("athlete_name")
        val CYBER_ACCENT = stringPreferencesKey("cyber_accent")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val WEIGHT_UNIT = stringPreferencesKey("weight_unit")
        val DEFAULT_REST_SECONDS = intPreferencesKey("default_rest_seconds")
        val AUTO_START_REST_TIMER = booleanPreferencesKey("auto_start_rest_timer")
        val PR_TIME_RANGE = stringPreferencesKey("pr_time_range")
        val COACH_SUGGESTIONS_ENABLED = booleanPreferencesKey("coach_suggestions_enabled")
        val COACH_SUGGESTION_FREQUENCY = stringPreferencesKey("coach_suggestion_frequency")
        val RPE11_MODE_ENABLED = booleanPreferencesKey("rpe11_mode_enabled")
        val COMPLETION_ANIMATIONS_ENABLED = booleanPreferencesKey("completion_animations_enabled")
        val COMPLETION_ANIMATION_MODE = stringPreferencesKey("completion_animation_mode")
        val SELECTED_COMPLETION_ANIMATION = stringPreferencesKey("selected_completion_animation")
        val SELECTED_COMPLETION_ANIMATIONS = stringPreferencesKey("selected_completion_animations")
        val REST_SOUND = stringPreferencesKey("rest_sound")
        val SOUND_EFFECTS_ENABLED = booleanPreferencesKey("sound_effects_enabled")
        val MANUAL_STEPS_TODAY = intPreferencesKey("manual_steps_today")
        val CALORIE_GOAL_MODE = stringPreferencesKey("calorie_goal_mode")
        val CUSTOM_CALORIE_DELTA = intPreferencesKey("custom_calorie_delta")
        val USE_CUSTOM_CALORIE_DELTA = booleanPreferencesKey("use_custom_calorie_delta")
        val WEEKLY_WORKOUT_GOAL = intPreferencesKey("weekly_workout_goal")
        val PROFILE_PINNED_LIFTS = stringPreferencesKey("profile_pinned_lifts")
        val PROFILE_PINNED_ACHIEVEMENTS = stringPreferencesKey("profile_pinned_achievements")
        val TEMPLATE_FOLDERS = stringPreferencesKey("template_folders")
        val EXERCISE_REST_SECONDS = stringPreferencesKey("exercise_rest_seconds")
        val WEEKLY_SUMMARY_DAY = intPreferencesKey("weekly_summary_day")
        val LAST_WEEKLY_SUMMARY_WEEK = stringPreferencesKey("last_weekly_summary_week")
        val LAST_CALENDAR_MONTH_PROMPTED = stringPreferencesKey("last_calendar_month_prompted")
    }

    // Only user-authored settings travel. Exclude device, boot and reminder state.
    private val strings = with(Keys) { listOf(ATHLETE_NAME, CYBER_ACCENT, THEME_MODE, WEIGHT_UNIT,
        PR_TIME_RANGE, COACH_SUGGESTION_FREQUENCY, COMPLETION_ANIMATION_MODE, SELECTED_COMPLETION_ANIMATION,
        SELECTED_COMPLETION_ANIMATIONS, REST_SOUND, CALORIE_GOAL_MODE, PROFILE_PINNED_LIFTS,
        PROFILE_PINNED_ACHIEVEMENTS, TEMPLATE_FOLDERS, EXERCISE_REST_SECONDS) }
    private val integers = with(Keys) { listOf(DEFAULT_REST_SECONDS, MANUAL_STEPS_TODAY, CUSTOM_CALORIE_DELTA,
        WEEKLY_WORKOUT_GOAL, WEEKLY_SUMMARY_DAY) }
    private val booleans = with(Keys) { listOf(AUTO_START_REST_TIMER, COACH_SUGGESTIONS_ENABLED,
        RPE11_MODE_ENABLED, COMPLETION_ANIMATIONS_ENABLED, SOUND_EFFECTS_ENABLED, USE_CUSTOM_CALORIE_DELTA) }
    private val trophies = androidx.datastore.preferences.core.stringSetPreferencesKey("earned_trophies_v1")

    internal suspend fun snapshot(): JSONObject {
        val values = context.dataStore.data.first()
        return JSONObject().apply {
            (strings + integers + booleans).forEach { key -> values[key]?.let { put(key.name, it) } }
            values[trophies]?.let { put(trophies.name, JSONArray(it.toList())) }
        }
    }

    internal suspend fun restore(values: JSONObject) {
        // DataStore commits only if every entry was decoded successfully.
        context.dataStore.edit { prefs ->
            (strings + integers + booleans + trophies).forEach { prefs.remove(it) }
            strings.filter { values.has(it.name) }.forEach { prefs[it] = values.get(it.name) as String }
            integers.filter { values.has(it.name) }.forEach { prefs[it] = values.get(it.name) as Int }
            booleans.filter { values.has(it.name) }.forEach { prefs[it] = values.get(it.name) as Boolean }
            if (values.has(trophies.name)) {
                val list = values.getJSONArray(trophies.name)
                prefs[trophies] = (0 until list.length()).map { i ->
                    (list.get(i) as String).also { require(it.substringAfter(':').toLongOrNull() != null) }
                }.toSet()
            }
        }
        bootThemePrefs.edit().putString("theme_mode", values.optString("theme_mode", "CYBERPUNK")).apply()
    }

    // First observation after upgrading establishes a silent baseline. Zero means unknown legacy date.
    suspend fun recordTrophies(earned: Map<String, Long?>): Pair<Map<String, Long>, Set<String>> {
        val key = androidx.datastore.preferences.core.stringSetPreferencesKey("earned_trophies_v1")
        var added = emptySet<String>()
        val saved = context.dataStore.edit { prefs ->
            val old = prefs[key]
            val seen = old.orEmpty().map { it.substringBefore(':') }.toSet()
            val fresh = com.antigravity.ironlog.util.AchievementsEngine.newlyEarned(seen, earned.keys)
            if (old != null) added = fresh
            if (old == null || fresh.isNotEmpty()) {
                val now = if (old == null) 0L else System.currentTimeMillis()
                prefs[key] = old.orEmpty() + fresh.map { "$it:${earned[it] ?: now}" }
            }
        }
        return saved[key].orEmpty().associate { it.substringBefore(':') to it.substringAfter(':').toLong() } to added
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val useCustom = prefs[Keys.USE_CUSTOM_CALORIE_DELTA] ?: false
        val pinnedLifts = prefs[Keys.PROFILE_PINNED_LIFTS]
            ?.split("|")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.take(3)
            ?.takeIf { it.isNotEmpty() }
            ?: listOf("Bench Press", "Squat", "Deadlift")
        val pinnedAchievements = prefs[Keys.PROFILE_PINNED_ACHIEVEMENTS]
            ?.split("|")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.take(3)
            ?: emptyList()
        val storedFolders = prefs[Keys.TEMPLATE_FOLDERS]
            ?.split("|")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.distinct()
            ?: listOf("Powerlifting", "Hypertrophy", "Classic Splits")
        val storedRestMap = prefs[Keys.EXERCISE_REST_SECONDS]
            ?.split("|")
            ?.mapNotNull { entry ->
                val parts = entry.split("=", limit = 2)
                if (parts.size == 2) {
                    val k = parts[0].trim().lowercase(java.util.Locale.US)
                    val v = parts[1].trim().toIntOrNull()
                    if (k.isNotEmpty() && v != null && v in 10..600) k to v else null
                } else null
            }
            ?.toMap()
            ?: emptyMap()
        val storedName = prefs[Keys.ATHLETE_NAME]?.trim().orEmpty()
        val theme = ThemeMode.fromName(prefs[Keys.THEME_MODE])
        val legacySingle = SetCompletionAnimationStyle.fromName(
            prefs[Keys.SELECTED_COMPLETION_ANIMATION] ?: theme.defaultAnimation.name
        )
        val storedPool = prefs[Keys.SELECTED_COMPLETION_ANIMATIONS]
            ?.split("|")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.map { SetCompletionAnimationStyle.fromName(it) }
            ?.toSet()
            ?.takeIf { it.isNotEmpty() }
            ?: setOf(legacySingle)

        UserPreferences(
            athleteName = storedName.ifEmpty { "RPE 11 ATHLETE" },
            themeMode = theme,
            cyberAccent = prefs[Keys.CYBER_ACCENT] ?: "Cyan",
            weightUnit = WeightUnit.fromName(prefs[Keys.WEIGHT_UNIT]),
            defaultRestSeconds = prefs[Keys.DEFAULT_REST_SECONDS] ?: 90,
            autoStartRestTimer = prefs[Keys.AUTO_START_REST_TIMER] ?: true,
            prTimeRange = PrTimeRange.fromName(prefs[Keys.PR_TIME_RANGE]),
            coachSuggestionsEnabled = prefs[Keys.COACH_SUGGESTIONS_ENABLED] ?: true,
            coachSuggestionFrequency = CoachSuggestionFrequency.fromName(prefs[Keys.COACH_SUGGESTION_FREQUENCY]),
            rpe11ModeEnabled = prefs[Keys.RPE11_MODE_ENABLED] ?: false,
            completionAnimationsEnabled = prefs[Keys.COMPLETION_ANIMATIONS_ENABLED] ?: true,
            completionAnimationMode = CompletionAnimationMode.fromName(prefs[Keys.COMPLETION_ANIMATION_MODE]),
            selectedCompletionAnimation = storedPool.first(),
            selectedCompletionAnimations = storedPool,
            restSound = prefs[Keys.REST_SOUND] ?: "bell",
            soundEffectsEnabled = prefs[Keys.SOUND_EFFECTS_ENABLED] ?: true,
            manualStepsToday = prefs[Keys.MANUAL_STEPS_TODAY] ?: 6500,
            calorieGoalMode = CalorieGoalMode.fromName(prefs[Keys.CALORIE_GOAL_MODE]),
            customCalorieDelta = if (useCustom) prefs[Keys.CUSTOM_CALORIE_DELTA] else null,
            weeklyWorkoutGoal = (prefs[Keys.WEEKLY_WORKOUT_GOAL] ?: 4).coerceIn(1, 7),
            profilePinnedLifts = pinnedLifts,
            profilePinnedAchievements = pinnedAchievements,
            templateFolders = storedFolders,
            exerciseRestSeconds = storedRestMap,
            weeklySummaryDayOfWeek = (prefs[Keys.WEEKLY_SUMMARY_DAY] ?: 7).coerceIn(1, 7),
            lastWeeklySummaryIsoWeek = prefs[Keys.LAST_WEEKLY_SUMMARY_WEEK].orEmpty(),
            lastCalendarMonthPrompted = prefs[Keys.LAST_CALENDAR_MONTH_PROMPTED].orEmpty()
        )
    }

    suspend fun setAthleteName(name: String) {
        val cleaned = name.trim().take(32).ifEmpty { "RPE 11 ATHLETE" }
        context.dataStore.edit { it[Keys.ATHLETE_NAME] = cleaned }
    }

    suspend fun setCyberAccent(name: String) {
        context.dataStore.edit { it[Keys.CYBER_ACCENT] = name }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        bootThemePrefs.edit().putString("theme_mode", mode.name).apply()
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setWeightUnit(unit: WeightUnit) {
        context.dataStore.edit { it[Keys.WEIGHT_UNIT] = unit.name }
    }

    suspend fun setDefaultRestSeconds(seconds: Int) {
        context.dataStore.edit { it[Keys.DEFAULT_REST_SECONDS] = seconds.coerceIn(15, 600) }
    }

    suspend fun setAutoStartRestTimer(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_START_REST_TIMER] = enabled }
    }

    suspend fun setPrTimeRange(range: PrTimeRange) {
        context.dataStore.edit { it[Keys.PR_TIME_RANGE] = range.name }
    }

    suspend fun setCoachSuggestionsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.COACH_SUGGESTIONS_ENABLED] = enabled }
    }

    suspend fun setCoachSuggestionFrequency(frequency: CoachSuggestionFrequency) {
        context.dataStore.edit { it[Keys.COACH_SUGGESTION_FREQUENCY] = frequency.name }
    }

    suspend fun setRpe11ModeEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.RPE11_MODE_ENABLED] = enabled }
    }

    suspend fun setCompletionAnimationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.COMPLETION_ANIMATIONS_ENABLED] = enabled }
    }

    suspend fun setCompletionAnimationMode(mode: CompletionAnimationMode) {
        context.dataStore.edit { it[Keys.COMPLETION_ANIMATION_MODE] = mode.name }
    }

    suspend fun setRestSound(sound: String) {
        context.dataStore.edit { it[Keys.REST_SOUND] = sound }
    }

    suspend fun setSoundEffectsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SOUND_EFFECTS_ENABLED] = enabled }
    }

    suspend fun toggleCompletionAnimation(style: SetCompletionAnimationStyle) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.SELECTED_COMPLETION_ANIMATIONS]
                ?.split("|")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.map { SetCompletionAnimationStyle.fromName(it) }
                ?.toMutableSet()
                ?: mutableSetOf(
                    SetCompletionAnimationStyle.fromName(prefs[Keys.SELECTED_COMPLETION_ANIMATION])
                )
            if (style in current) {
                if (current.size > 1) {
                    current.remove(style)
                }
            } else {
                current.add(style)
            }
            prefs[Keys.SELECTED_COMPLETION_ANIMATIONS] = current.joinToString("|") { it.name }
            prefs[Keys.SELECTED_COMPLETION_ANIMATION] = current.first().name
            prefs[Keys.COMPLETION_ANIMATION_MODE] = CompletionAnimationMode.CUSTOM_POOL.name
        }
    }

    suspend fun setSelectedCompletionAnimation(style: SetCompletionAnimationStyle) {
        context.dataStore.edit {
            it[Keys.SELECTED_COMPLETION_ANIMATION] = style.name
            it[Keys.SELECTED_COMPLETION_ANIMATIONS] = style.name
            it[Keys.COMPLETION_ANIMATION_MODE] = CompletionAnimationMode.CUSTOM_POOL.name
        }
    }

    suspend fun setManualStepsToday(steps: Int) {
        context.dataStore.edit { it[Keys.MANUAL_STEPS_TODAY] = steps.coerceIn(0, 200_000) }
    }

    suspend fun setCalorieGoalMode(mode: CalorieGoalMode) {
        context.dataStore.edit {
            it[Keys.CALORIE_GOAL_MODE] = mode.name
            it[Keys.USE_CUSTOM_CALORIE_DELTA] = false
        }
    }

    suspend fun setCustomCalorieDelta(delta: Int) {
        context.dataStore.edit {
            it[Keys.CUSTOM_CALORIE_DELTA] = delta.coerceIn(-1000, 1000)
            it[Keys.USE_CUSTOM_CALORIE_DELTA] = true
        }
    }

    suspend fun setWeeklyWorkoutGoal(daysPerWeek: Int) {
        context.dataStore.edit { it[Keys.WEEKLY_WORKOUT_GOAL] = daysPerWeek.coerceIn(1, 7) }
    }

    suspend fun setProfilePinnedLifts(lifts: List<String>) {
        context.dataStore.edit {
            it[Keys.PROFILE_PINNED_LIFTS] = lifts.take(3).joinToString("|")
        }
    }

    suspend fun setProfilePinnedAchievements(ids: List<String>) {
        context.dataStore.edit {
            it[Keys.PROFILE_PINNED_ACHIEVEMENTS] = ids.take(3).joinToString("|")
        }
    }

    suspend fun setFolderOrder(names: List<String>) {
        context.dataStore.edit { it[Keys.TEMPLATE_FOLDERS] = names.joinToString("|") }
    }

    suspend fun addTemplateFolder(folderName: String) {
        val cleaned = folderName.trim().replace("|", "").take(28)
        if (cleaned.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.TEMPLATE_FOLDERS]
                ?.split("|")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?: listOf("Powerlifting", "Hypertrophy", "Classic Splits")
            if (current.none { it.equals(cleaned, ignoreCase = true) }) {
                prefs[Keys.TEMPLATE_FOLDERS] = (current + cleaned).joinToString("|")
            }
        }
    }

    suspend fun deleteTemplateFolder(folderName: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.TEMPLATE_FOLDERS]
                ?.split("|")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?: listOf("Powerlifting", "Hypertrophy", "Classic Splits")
            prefs[Keys.TEMPLATE_FOLDERS] = current
                .filterNot { it.equals(folderName, ignoreCase = true) }
                .joinToString("|")
        }
    }

    suspend fun setExerciseRestSeconds(exerciseName: String, seconds: Int?) {
        val key = exerciseName.trim().lowercase(java.util.Locale.US).replace("|", "").replace("=", "")
        if (key.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.EXERCISE_REST_SECONDS]
                ?.split("|")
                ?.mapNotNull { entry ->
                    val parts = entry.split("=", limit = 2)
                    if (parts.size == 2) {
                        val k = parts[0].trim().lowercase(java.util.Locale.US)
                        val v = parts[1].trim().toIntOrNull()
                        if (k.isNotEmpty() && v != null) k to v else null
                    } else null
                }
                ?.toMap()
                ?.toMutableMap()
                ?: mutableMapOf()
            if (seconds == null) {
                current.remove(key)
            } else {
                current[key] = seconds.coerceIn(10, 600)
            }
            prefs[Keys.EXERCISE_REST_SECONDS] = current.entries.joinToString("|") { "${it.key}=${it.value}" }
        }
    }

    suspend fun setWeeklySummaryDayOfWeek(dayIso: Int) {
        context.dataStore.edit { it[Keys.WEEKLY_SUMMARY_DAY] = dayIso.coerceIn(1, 7) }
    }

    suspend fun markWeeklySummaryShown(isoWeekKey: String) {
        context.dataStore.edit { it[Keys.LAST_WEEKLY_SUMMARY_WEEK] = isoWeekKey }
    }

    suspend fun markCalendarMonthPrompted(monthKey: String) {
        context.dataStore.edit { it[Keys.LAST_CALENDAR_MONTH_PROMPTED] = monthKey }
    }
}
