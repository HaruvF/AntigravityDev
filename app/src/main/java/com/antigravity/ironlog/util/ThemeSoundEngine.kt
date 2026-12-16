package com.antigravity.ironlog.util

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.media.AudioManager
import android.media.AudioFocusRequest
import android.os.Handler
import android.os.Looper
import com.antigravity.ironlog.R
import com.antigravity.ironlog.data.model.ThemeMode

enum class SoundCue(val defaultVolume: Float) {
    UI_TAP(0.32f),
    SET_CHECK(0.65f),
    EXERCISE_COMPLETE(0.88f),
    PR_BLAST(0.55f),
    WORKOUT_START(0.75f),
    TIMER_DONE(0.55f)
}

/**
 * Polyphonic, low-latency theme-aware sound effects engine backed by Android SoundPool.
 * Provides distinct sonic identities for Cyberpunk, Pastel Pop, and Abyssal Metal.
 */
object ThemeSoundEngine {

    @Volatile
    var soundEffectsEnabled: Boolean = true

    @Volatile
    var currentTheme: ThemeMode = ThemeMode.CYBERPUNK

    private var soundPool: SoundPool? = null
    private val loadedIds = mutableMapOf<Pair<ThemeMode, SoundCue>, Int>()
    private val readyIds = mutableSetOf<Int>()
    @Volatile
    private var initialized = false

    private val handler = Handler(Looper.getMainLooper())
    private var audio: AudioManager? = null
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
        .setAcceptsDelayedFocusGain(false)
        .build()
    private val release = Runnable { audio?.abandonAudioFocusRequest(focus) }

    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            runCatching {
                audio = context.applicationContext.getSystemService(AudioManager::class.java)
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val pool = SoundPool.Builder()
                    .setMaxStreams(6)
                    .setAudioAttributes(attrs)
                    .build()
                pool.setOnLoadCompleteListener { _, sampleId, status ->
                    if (status == 0) {
                        synchronized(readyIds) { readyIds.add(sampleId) }
                    }
                }
                val appCtx = context.applicationContext
                val mapping = mapOf(
                    (ThemeMode.CYBERPUNK to SoundCue.UI_TAP) to R.raw.sfx_cyber_tap,
                    (ThemeMode.CYBERPUNK to SoundCue.SET_CHECK) to R.raw.sfx_cyber_set,
                    (ThemeMode.CYBERPUNK to SoundCue.EXERCISE_COMPLETE) to R.raw.sfx_cyber_complete,
                    (ThemeMode.CYBERPUNK to SoundCue.PR_BLAST) to R.raw.sfx_cyber_pr,
                    (ThemeMode.CYBERPUNK to SoundCue.WORKOUT_START) to R.raw.sfx_cyber_workout,
                    (ThemeMode.CYBERPUNK to SoundCue.TIMER_DONE) to R.raw.sfx_cyber_timer,

                    (ThemeMode.PASTEL_POP to SoundCue.UI_TAP) to R.raw.sfx_pastel_tap,
                    (ThemeMode.PASTEL_POP to SoundCue.SET_CHECK) to R.raw.sfx_pastel_set,
                    (ThemeMode.PASTEL_POP to SoundCue.EXERCISE_COMPLETE) to R.raw.sfx_pastel_complete,
                    (ThemeMode.PASTEL_POP to SoundCue.PR_BLAST) to R.raw.sfx_pastel_pr,
                    (ThemeMode.PASTEL_POP to SoundCue.WORKOUT_START) to R.raw.sfx_pastel_workout,
                    (ThemeMode.PASTEL_POP to SoundCue.TIMER_DONE) to R.raw.sfx_pastel_timer,

                    (ThemeMode.ABYSSAL_METAL to SoundCue.UI_TAP) to R.raw.sfx_metal_tap,
                    (ThemeMode.ABYSSAL_METAL to SoundCue.SET_CHECK) to R.raw.sfx_metal_set,
                    (ThemeMode.ABYSSAL_METAL to SoundCue.EXERCISE_COMPLETE) to R.raw.sfx_metal_complete,
                    (ThemeMode.ABYSSAL_METAL to SoundCue.PR_BLAST) to R.raw.sfx_metal_pr,
                    (ThemeMode.ABYSSAL_METAL to SoundCue.WORKOUT_START) to R.raw.sfx_metal_workout,
                    (ThemeMode.ABYSSAL_METAL to SoundCue.TIMER_DONE) to R.raw.sfx_metal_timer
                )
                mapping.forEach { (key, resId) ->
                    loadedIds[key] = pool.load(appCtx, resId, 1)
                }
                soundPool = pool
                initialized = true
            }
        }
    }

    suspend fun timerCue(context: Context, theme: ThemeMode) {
        init(context)
        val sample = loadedIds[(if (theme == ThemeMode.FORGE) ThemeMode.ABYSSAL_METAL else theme) to SoundCue.TIMER_DONE] ?: return
        // A notification receiver can start the process before any activity loads the sound pool.
        kotlinx.coroutines.withTimeoutOrNull(1200L) {
            while (!synchronized(readyIds) { sample in readyIds }) kotlinx.coroutines.delay(25L)
            play(SoundCue.TIMER_DONE, theme, forcePlay = true)
        }
    }

    fun play(cue: SoundCue, theme: ThemeMode = currentTheme, forcePlay: Boolean = false) {
        if (!forcePlay && !soundEffectsEnabled) return
        val pool = soundPool ?: return
        val sampleId = loadedIds[(if (theme == ThemeMode.FORGE) ThemeMode.ABYSSAL_METAL else theme) to cue] ?: return
        val isReady = synchronized(readyIds) { sampleId in readyIds }
        if (!isReady) return
        val vol = cue.defaultVolume.coerceIn(0f, 1f)
        runCatching {
            if (cue == SoundCue.TIMER_DONE || cue == SoundCue.PR_BLAST) {
                if (audio?.requestAudioFocus(focus) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                    handler.removeCallbacks(release)
                    handler.postDelayed(release, 1200L)
                }
            }
            pool.play(sampleId, vol, vol, 1, 0, 1.0f)
        }
    }
}
