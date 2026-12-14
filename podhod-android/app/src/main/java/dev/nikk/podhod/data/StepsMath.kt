package dev.nikk.podhod.data

import android.Manifest
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import dev.nikk.podhod.util.todayIso
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Общий счётчик шагов для приложения и фонового сервиса.
 * Датчик отдаёт значение с момента загрузки, поэтому храним базовое значение и дату:
 * при смене дня или перезагрузке (значение уменьшилось) база сбрасывается.
 */
object StepsMath {

    data class State(
        val available: Boolean = false,
        val permissionGranted: Boolean = false,
        val steps: Int = 0,
        val raw: Long = 0L,
        val counterSteps: Int = 0,
        val detectedSteps: Int = 0,
        val date: String = ""
    )

    private const val PREFS = "podhod_steps"
    private const val KEY_BASE_DATE = "base_date"
    private const val KEY_BASE_RAW = "base_raw"
    private const val KEY_RAW = "raw"
    private const val KEY_STEPS = "steps"
    private const val KEY_COUNTER_STEPS = "counter_steps"
    private const val KEY_DETECTED_DATE = "detected_date"
    private const val KEY_DETECTED_STEPS = "detected_steps"

    private var prefs: SharedPreferences? = null
    private var lastDetectorTs = 0L

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    @Synchronized
    fun init(context: Context) {
        if (prefs != null) return
        val store = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = store
        val today = todayIso()
        val baseDate = store.getString(KEY_BASE_DATE, null)
        if (baseDate != null && baseDate != today) {
            StepHistory.record(context, baseDate, store.getInt(KEY_STEPS, 0), force = true)
        }
        val counter = if (baseDate == today) {
            store.getInt(KEY_COUNTER_STEPS, store.getInt(KEY_STEPS, 0))
        } else {
            0
        }
        val detected = if (store.getString(KEY_DETECTED_DATE, null) == todayIso()) {
            store.getInt(KEY_DETECTED_STEPS, 0)
        } else {
            0
        }
        _state.value = State(
            steps = maxOf(counter, detected),
            raw = store.getLong(KEY_RAW, 0L),
            counterSteps = counter,
            detectedSteps = detected,
            date = today
        )
    }

    fun setAvailability(available: Boolean) {
        _state.value = _state.value.copy(available = available)
    }

    fun refreshPermission(context: Context) {
        _state.value = _state.value.copy(permissionGranted = hasPermission(context))
    }

    fun apply(context: Context, raw: Long): State {
        init(context)
        val store = prefs ?: return _state.value
        val today = todayIso()
        val baseDate = store.getString(KEY_BASE_DATE, null)
        if (baseDate != null && baseDate != today) {
            StepHistory.record(context, baseDate, store.getInt(KEY_STEPS, 0), force = true)
        }
        var baseRaw = store.getLong(KEY_BASE_RAW, -1L)
        if (baseDate != today || baseRaw < 0L || raw < baseRaw) {
            baseRaw = raw
        }
        val counter = (raw - baseRaw).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
        val detected = detectedToday(store)
        val steps = maxOf(counter, detected)
        StepHistory.record(context, today, steps)
        try {
            store.edit()
                .putString(KEY_BASE_DATE, today)
                .putLong(KEY_BASE_RAW, baseRaw)
                .putLong(KEY_RAW, raw)
                .putInt(KEY_COUNTER_STEPS, counter)
                .putInt(KEY_STEPS, steps)
                .apply()
        } catch (e: Throwable) {
            // Значение останется в памяти до перезапуска.
        }
        val next = State(
            available = true,
            permissionGranted = true,
            steps = steps,
            raw = raw,
            counterSteps = counter,
            detectedSteps = detected,
            date = today
        )
        _state.value = next
        return next
    }

    /**
     * Резервный счёт по TYPE_STEP_DETECTOR: на части прошивок HyperOS
     * TYPE_STEP_COUNTER всегда отдаёт 0, а детектор шагов работает.
     */
    fun addDetectedStep(context: Context, eventTs: Long = 0L): State {
        init(context)
        if (eventTs > 0L && eventTs == lastDetectorTs) return _state.value
        if (eventTs > 0L) lastDetectorTs = eventTs
        val store = prefs ?: return _state.value
        val today = todayIso()
        val baseDate = store.getString(KEY_BASE_DATE, null)
        val dayChanged = baseDate != null && baseDate != today
        if (dayChanged) {
            StepHistory.record(context, baseDate ?: today, store.getInt(KEY_STEPS, 0), force = true)
            // Детектор может сработать раньше счётчика: закрываем прошлый день,
            // чтобы его итог не перепутался с сегодняшними шагами.
            store.edit()
                .putString(KEY_BASE_DATE, today)
                .putInt(KEY_COUNTER_STEPS, 0)
                .apply()
        }
        var detected = detectedToday(store)
        detected = (detected + 1).coerceAtMost(Int.MAX_VALUE)
        val counter = if (dayChanged || baseDate == today) {
            store.getInt(KEY_COUNTER_STEPS, 0)
        } else {
            0
        }
        val steps = maxOf(counter, detected)
        StepHistory.record(context, today, steps)
        try {
            store.edit()
                .putString(KEY_DETECTED_DATE, today)
                .putInt(KEY_DETECTED_STEPS, detected)
                .putInt(KEY_STEPS, steps)
                .apply()
        } catch (e: Throwable) {
            // Значение останется в памяти до перезапуска.
        }
        val next = _state.value.copy(
            steps = steps,
            detectedSteps = detected,
            counterSteps = counter,
            date = today
        )
        _state.value = next
        return next
    }

    private fun detectedToday(store: SharedPreferences): Int {
        if (store.getString(KEY_DETECTED_DATE, null) != todayIso()) return 0
        return store.getInt(KEY_DETECTED_STEPS, 0)
    }

    fun stepsToday(): Int = _state.value.steps

    fun hasPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACTIVITY_RECOGNITION
        ) == PackageManager.PERMISSION_GRANTED
    }
}
