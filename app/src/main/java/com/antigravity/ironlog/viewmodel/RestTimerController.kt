package com.antigravity.ironlog.viewmodel

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RestTimerState(
    val totalSeconds: Int = 90,
    val remainingSeconds: Int = 0,
    val isRunning: Boolean = false,
    val isVisible: Boolean = false,
    val anchorSetId: Long? = null,
    val endsAt: Long? = null,
    val finishedPulse: Long = 0L
) {
    val progress: Float
        get() = if (totalSeconds > 0) {
            (remainingSeconds.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
}

class RestTimerController(
    private val scope: CoroutineScope,
    private val persist: (RestTimerState) -> Unit = {},
    private val onTimerFinished: () -> Unit = {}
) {
    private val _state = MutableStateFlow(RestTimerState())
    val state: StateFlow<RestTimerState> = _state.asStateFlow()

    private var tickerJob: Job? = null

    fun restore(end: Long?, total: Int, paused: Int, anchor: Long?) {
        tickerJob?.cancel()
        val left = end?.let { remaining(it, System.currentTimeMillis()) } ?: paused
        _state.value = if (left <= 0) RestTimerState() else RestTimerState(
            total.coerceAtLeast(left), left, end != null, true, anchor, end
        )
        if (left > 0 && end != null) launchTicker()
    }

    private fun save() {
        _state.update { it.copy(endsAt = if (it.isRunning) System.currentTimeMillis() + it.remainingSeconds * 1000L else null) }
        persist(_state.value)
    }

    fun start(seconds: Int, anchorSetId: Long? = null) {
        val clamped = seconds.coerceIn(5, 600)
        val resolvedAnchor = anchorSetId ?: _state.value.anchorSetId
        tickerJob?.cancel()
        _state.value = RestTimerState(
            totalSeconds = clamped,
            remainingSeconds = clamped,
            isRunning = true,
            isVisible = true,
            anchorSetId = resolvedAnchor
        )
        save()
        launchTicker()
    }

    fun togglePause() {
        val current = _state.value
        if (current.remainingSeconds <= 0) {
            start(current.totalSeconds, current.anchorSetId)
            return
        }
        if (current.isRunning) {
            tickerJob?.cancel()
            _state.update { it.copy(isRunning = false) }
        } else {
            _state.update { it.copy(isRunning = true, isVisible = true) }
            launchTicker()
        }
        save()
    }

    fun adjustSeconds(delta: Int) {
        val current = _state.value
        val newRemaining = (current.remainingSeconds + delta).coerceIn(0, 600)
        val newTotal = maxOf(current.totalSeconds, newRemaining)
        if (newRemaining == 0) {
            skip()
        } else {
            _state.update {
                it.copy(
                    remainingSeconds = newRemaining,
                    totalSeconds = newTotal,
                    isVisible = true
                )
            }
        }
        if (newRemaining > 0) save()
    }

    fun reset() {
        val current = _state.value
        start(current.totalSeconds, current.anchorSetId)
    }

    fun skip() {
        tickerJob?.cancel()
        _state.update {
            it.copy(
                remainingSeconds = 0,
                isRunning = false,
                isVisible = false,
                anchorSetId = null
            )
        }
        save()
    }

    fun showPresetPanel(defaultSeconds: Int, anchorSetId: Long? = null) {
        _state.update {
            val resolvedAnchor = anchorSetId ?: it.anchorSetId
            if (it.isRunning) it.copy(isVisible = true, anchorSetId = resolvedAnchor)
            else it.copy(
                totalSeconds = defaultSeconds,
                remainingSeconds = defaultSeconds,
                isVisible = true,
                anchorSetId = resolvedAnchor
            )
        }
    }

    private fun launchTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (true) {
                delay(1000L)
                val current = _state.value
                if (!current.isRunning) break
                val next = remaining(current.endsAt ?: break, System.currentTimeMillis())
                if (next <= 0) {
                    _state.update {
                        it.copy(
                            remainingSeconds = 0,
                            isRunning = false,
                            finishedPulse = System.currentTimeMillis()
                        )
                    }
                    onTimerFinished()
                    break
                } else {
                    _state.update { it.copy(remainingSeconds = next) }
                }
            }
        }
    }
}

internal fun remaining(end: Long, now: Long) = ((end - now + 999L) / 1000L).coerceIn(0, 600).toInt()
