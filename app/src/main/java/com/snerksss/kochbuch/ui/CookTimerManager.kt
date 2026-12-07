package com.snerksss.kochbuch.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.ceil

data class CookTimerState(
    val id: String,
    val recipeId: String,
    val stepNumber: Int,
    val label: String,
    val totalSeconds: Int,
    val remainingSeconds: Int,
    val endTimeMs: Long? = null,
    val isRunning: Boolean = false,
    val isFinished: Boolean = false
)

fun computeRemainingSeconds(endTimeMs: Long, nowMs: Long): Int {
    val diffMs = endTimeMs - nowMs
    if (diffMs <= 0L) return 0
    return ceil(diffMs / 1000.0).toInt()
}

fun formatTimerSeconds(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val h = safe / 3600
    val m = (safe % 3600) / 60
    val s = safe % 60
    return if (h > 0) {
        String.format("%d:%02d:%02d", h, m, s)
    } else {
        String.format("%02d:%02d", m, s)
    }
}

class CookTimerManager(
    private val scope: CoroutineScope,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    var timers by mutableStateOf<List<CookTimerState>>(emptyList())
        private set

    var justFinished by mutableStateOf<CookTimerState?>(null)
        private set

    private var tickerJob: Job? = null

    fun timerIdForStep(recipeId: String, stepNumber: Int): String =
        "${recipeId}_step_$stepNumber"

    fun findTimer(id: String): CookTimerState? =
        timers.find { it.id == id }

    fun startOrRestart(
        id: String,
        recipeId: String,
        stepNumber: Int,
        label: String,
        durationSeconds: Int
    ) {
        val safeDuration = durationSeconds.coerceAtLeast(1)
        val now = clock()
        val entry = CookTimerState(
            id = id,
            recipeId = recipeId,
            stepNumber = stepNumber,
            label = label,
            totalSeconds = safeDuration,
            remainingSeconds = safeDuration,
            endTimeMs = now + safeDuration * 1000L,
            isRunning = true,
            isFinished = false
        )
        timers = timers.filterNot { it.id == id } + entry
        ensureTickerRunning()
    }

    fun togglePauseResume(id: String) {
        val now = clock()
        var anyRunning = false
        timers = timers.map { t ->
            if (t.id != id) {
                if (t.isRunning) anyRunning = true
                t
            } else if (t.isFinished) {
                t
            } else if (t.isRunning) {
                val rem = t.endTimeMs?.let { computeRemainingSeconds(it, now) } ?: t.remainingSeconds
                t.copy(
                    remainingSeconds = rem,
                    endTimeMs = null,
                    isRunning = false
                )
            } else {
                val rem = t.remainingSeconds.coerceAtLeast(1)
                anyRunning = true
                t.copy(
                    remainingSeconds = rem,
                    endTimeMs = now + rem * 1000L,
                    isRunning = true,
                    isFinished = false
                )
            }
        }
        if (anyRunning) {
            ensureTickerRunning()
        } else {
            stopTickerIfIdle()
        }
    }

    fun reset(id: String) {
        timers = timers.map { t ->
            if (t.id == id) {
                t.copy(
                    remainingSeconds = t.totalSeconds,
                    endTimeMs = null,
                    isRunning = false,
                    isFinished = false
                )
            } else {
                t
            }
        }
        if (justFinished?.id == id) {
            justFinished = null
        }
        stopTickerIfIdle()
    }

    fun dismiss(id: String) {
        timers = timers.filterNot { it.id == id }
        if (justFinished?.id == id) {
            justFinished = null
        }
        stopTickerIfIdle()
    }

    fun acknowledgeFinished() {
        justFinished = null
    }

    internal fun tickOnce(nowMs: Long = clock()) {
        var newlyFinished: CookTimerState? = null
        var anyRunning = false
        timers = timers.map { t ->
            if (!t.isRunning || t.endTimeMs == null) {
                t
            } else {
                val rem = computeRemainingSeconds(t.endTimeMs, nowMs)
                if (rem <= 0) {
                    val done = t.copy(
                        remainingSeconds = 0,
                        endTimeMs = null,
                        isRunning = false,
                        isFinished = true
                    )
                    newlyFinished = done
                    done
                } else {
                    anyRunning = true
                    t.copy(remainingSeconds = rem)
                }
            }
        }
        if (newlyFinished != null) {
            justFinished = newlyFinished
        }
        if (!anyRunning) {
            stopTickerIfIdle()
        }
    }

    private fun ensureTickerRunning() {
        if (tickerJob?.isActive == true) return
        tickerJob = scope.launch {
            while (isActive && timers.any { it.isRunning }) {
                delay(500)
                tickOnce()
            }
        }
    }

    private fun stopTickerIfIdle() {
        if (timers.none { it.isRunning }) {
            tickerJob?.cancel()
            tickerJob = null
        }
    }
}
