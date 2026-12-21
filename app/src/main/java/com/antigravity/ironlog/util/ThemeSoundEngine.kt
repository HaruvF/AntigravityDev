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

                    (ThemeMode.PASTEL_POP to SoundCue.UI_TAP) to R.raw.sfx_pastel_tap,
                    (ThemeMode.PASTEL_POP to SoundCue.SET_CHECK) to R.raw.sfx_pastel_set,
                    (ThemeMode.PASTEL_POP to SoundCue.EXERCISE_COMPLETE) to R.raw.sfx_pastel_complete,
                    (ThemeMode.PASTEL_POP to SoundCue.PR_BLAST) to R.raw.sfx_pastel_pr,
                    (ThemeMode.PASTEL_POP to SoundCue.WORKOUT_START) to R.raw.sfx_pastel_workout,

                    (ThemeMode.ABYSSAL_METAL to SoundCue.UI_TAP) to R.raw.sfx_metal_tap,
                    (ThemeMode.ABYSSAL_METAL to SoundCue.SET_CHECK) to R.raw.sfx_metal_set,
                    (ThemeMode.ABYSSAL_METAL to SoundCue.EXERCISE_COMPLETE) to R.raw.sfx_metal_complete,
                    (ThemeMode.ABYSSAL_METAL to SoundCue.PR_BLAST) to R.raw.sfx_metal_pr,
                    (ThemeMode.ABYSSAL_METAL to SoundCue.WORKOUT_START) to R.raw.sfx_metal_workout,
                )
                mapping.forEach { (key, resId) ->
                    loadedIds[key] = pool.load(appCtx, resId, 1)
                }
                RestTone.entries.forEach { timers[it.key] = pool.load(appCtx, it.resource, 1) }
                soundPool = pool
                initialized = true
            }
        }
    }

    enum class RestTone(val key: String, val label: String, val resource: Int) {
        BELL("bell", "Boxing bell", R.raw.sfx_boxing_bell),
        HORN("horn", "Race start horn", R.raw.sfx_race_horn),
        CYBER("cyber", "Cyberpunk zoom", R.raw.sfx_cyber_timer),
        POP("pop", "Pastel Pop chime", R.raw.sfx_pastel_timer),
        METAL("metal", "Heavy Metal reverb", R.raw.sfx_metal_timer),
        KART("kart", "Kart", R.raw.sfx_rest_kart),
        VOICE("voice", "Let’s go", R.raw.sfx_rest_lets_go),
        HYPE("hype", "Let’s fucking go", R.raw.sfx_rest_lets_fucking_go)
    }

    private var timerStream = 0
    private val timers = mutableMapOf<String, Int>()

    suspend fun timerCue(context: Context, key: String) {
        init(context)
        val sample = timers[key] ?: timers["bell"] ?: return
        // A notification receiver can start the process before any activity loads the sound pool.
        kotlinx.coroutines.withTimeoutOrNull(1200L) {
            while (!synchronized(readyIds) { sample in readyIds }) kotlinx.coroutines.delay(25L)
            playSample(SoundCue.TIMER_DONE, sample, when (key) {
                "kart" -> 4400L
                "voice" -> 5900L
                "hype" -> 4100L
                else -> 1700L
            })
        }
    }

    fun play(cue: SoundCue, theme: ThemeMode = currentTheme, forcePlay: Boolean = false) {
        if (!forcePlay && !soundEffectsEnabled) return
        val sampleId = loadedIds[(if (theme == ThemeMode.FORGE) ThemeMode.ABYSSAL_METAL else theme) to cue] ?: return
        playSample(cue, sampleId)
    }

    private fun playSample(cue: SoundCue, sampleId: Int, duration: Long = 1200L) {
        val pool = soundPool ?: return
        val isReady = synchronized(readyIds) { sampleId in readyIds }
        if (!isReady) return
        val vol = cue.defaultVolume.coerceIn(0f, 1f)
        runCatching {
            if (cue == SoundCue.TIMER_DONE || cue == SoundCue.PR_BLAST) {
                if (audio?.requestAudioFocus(focus) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                    handler.removeCallbacks(release)
                    handler.postDelayed(release, duration)
                }
            }
            if (cue == SoundCue.TIMER_DONE && timerStream != 0) pool.stop(timerStream)
            val stream = pool.play(sampleId, vol, vol, 1, 0, 1.0f)
            if (cue == SoundCue.TIMER_DONE) timerStream = stream
        }
    }
}
