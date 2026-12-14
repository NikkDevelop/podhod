package dev.nikk.podhod.notify

import android.content.Context
import dev.nikk.podhod.data.SettingsStore
import dev.nikk.podhod.util.mmssFromMs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Таймер отдыха. Считается по времени окончания, поэтому не зависит от тиков:
 * при возврате в приложение остаток пересчитывается, а если время вышло,
 * показывается уведомление и вибрация.
 */
class RestTimer(
    private val context: Context,
    private val settings: SettingsStore,
    private val scope: CoroutineScope
) {

    data class State(
        val endAt: Long? = null,
        val remainingMs: Long = 0L,
        val running: Boolean = false,
        val seconds: Int = 120,
        val lastFinishedAt: Long? = null
    ) {
        val active: Boolean get() = running || remainingMs > 0
        val display: String get() = mmssFromMs(remainingMs)
    }

    private val prefs = context.getSharedPreferences("podhod_rest", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(load())
    val state: StateFlow<State> = _state.asStateFlow()

    private var ticker: Job? = null

    init {
        if (_state.value.running) {
            startTicker()
        }
    }

    fun defaultSeconds(): Int = settings.settings.value.restSec

    fun start(seconds: Int = defaultSeconds()) {
        val total = seconds.coerceIn(15, 900)
        begin(total, total * 1000L)
    }

    fun toggle() {
        val current = _state.value
        when {
            current.running -> pause()
            current.remainingMs > 0 -> resume()
            else -> start()
        }
    }

    fun pause() {
        val current = _state.value
        val end = current.endAt ?: return
        val left = (end - System.currentTimeMillis()).coerceAtLeast(0L)
        if (left <= 0L) {
            finish(System.currentTimeMillis(), notify = true)
            return
        }
        stopTicker()
        Notifications.cancelAlarm(context)
        Notifications.cancelOngoing(context)
        persist(null, left, current.seconds)
        _state.value = current.copy(endAt = null, remainingMs = left, running = false)
    }

    fun resume() {
        val left = _state.value.remainingMs
        if (left <= 0L) {
            start()
            return
        }
        begin(_state.value.seconds, left)
    }

    fun stop() {
        stopTicker()
        Notifications.cancelAlarm(context)
        Notifications.cancelOngoing(context)
        persist(null, 0L, _state.value.seconds)
        _state.value = _state.value.copy(endAt = null, remainingMs = 0L, running = false)
    }

    /** Пересчитать остаток по часам. Вызывается тикером и при возврате в приложение. */
    fun sync() {
        val current = _state.value
        if (!current.running) return
        val end = current.endAt ?: return
        val now = System.currentTimeMillis()
        if (now >= end) {
            finish(end, notify = true)
        } else {
            _state.value = current.copy(remainingMs = end - now)
        }
    }

    fun onAppForeground() {
        sync()
        val current = _state.value
        if (current.running && current.endAt != null) {
            Notifications.scheduleAlarm(context, current.endAt)
            Notifications.showRestRunning(context, current.endAt)
        }
    }

    private fun begin(seconds: Int, remainingMs: Long) {
        val total = seconds.coerceIn(15, 900)
        val now = System.currentTimeMillis()
        val end = now + remainingMs.coerceAtLeast(1000L)
        Notifications.cancelAlarm(context)
        Notifications.cancelOngoing(context)
        persist(end, 0L, total)
        _state.value = State(
            endAt = end,
            remainingMs = end - now,
            running = true,
            seconds = total,
            lastFinishedAt = _state.value.lastFinishedAt
        )
        Notifications.scheduleAlarm(context, end)
        Notifications.showRestRunning(context, end)
        startTicker()
    }

    private fun finish(endAt: Long, notify: Boolean) {
        stopTicker()
        Notifications.cancelAlarm(context)
        Notifications.cancelOngoing(context)
        persist(null, 0L, _state.value.seconds)
        _state.value = State(
            endAt = null,
            remainingMs = 0L,
            running = false,
            seconds = _state.value.seconds,
            lastFinishedAt = System.currentTimeMillis()
        )
        if (notify) {
            val stale = System.currentTimeMillis() - endAt > STALE_LIMIT_MS
            if (!stale) {
                Notifications.showRestDone(context)
                Notifications.vibrate(context)
            }
        }
    }

    private fun startTicker() {
        stopTicker()
        ticker = scope.launch {
            while (isActive) {
                delay(250L)
                sync()
                if (_state.value.endAt == null) break
            }
        }
    }

    private fun stopTicker() {
        ticker?.cancel()
        ticker = null
    }

    private fun persist(endAt: Long?, remainingMs: Long, seconds: Int) {
        try {
            prefs.edit()
                .putLong(KEY_END, endAt ?: 0L)
                .putLong(KEY_LEFT, remainingMs)
                .putInt(KEY_SECONDS, seconds)
                .apply()
        } catch (e: Throwable) {
            // Настройки таймера не критичны для данных.
        }
    }

    private fun load(): State {
        val seconds = prefs.getInt(KEY_SECONDS, 120).coerceIn(15, 900)
        val end = prefs.getLong(KEY_END, 0L)
        val left = prefs.getLong(KEY_LEFT, 0L)
        val now = System.currentTimeMillis()
        if (end > 0L) {
            if (end > now) {
                return State(endAt = end, remainingMs = end - now, running = true, seconds = seconds)
            }
            // Отдых истёк, пока приложение было закрыто: покажем сигнал при возврате.
            if (now - end <= STALE_LIMIT_MS) {
                return State(endAt = end, remainingMs = 0L, running = true, seconds = seconds)
            }
            return State(remainingMs = 0L, running = false, seconds = seconds)
        }
        if (left > 0L) {
            return State(endAt = null, remainingMs = left, running = false, seconds = seconds)
        }
        return State(remainingMs = 0L, running = false, seconds = seconds)
    }

    companion object {
        private const val KEY_END = "end_at"
        private const val KEY_LEFT = "left_ms"
        private const val KEY_SECONDS = "seconds"
        private const val STALE_LIMIT_MS = 30L * 60 * 1000
    }
}
