package dev.nikk.podhod.data

import android.content.Context
import dev.nikk.podhod.util.parseIsoDate
import dev.nikk.podhod.util.todayIso

/**
 * Дневная история шагов.
 *
 * Основная запись идёт в SharedPreferences: датчик может работать в фоновом сервисе,
 * когда база ещё не открыта, а запись раз в несколько шагов не должна будить Room.
 * При открытии приложения и перед экспортом история переносится в таблицу `step_days`.
 */
object StepHistory {

    private const val PREFS = "podhod_step_history"
    private const val PREFIX = "day:"
    private const val MIN_WRITE_MS = 15_000L
    private const val MIN_STEP_DELTA = 20

    private var lastWriteAt = 0L
    private var lastDate = ""
    private var lastSteps = -1

    /** Сохраняет максимум за дату. Значение не уменьшается: перезагрузка телефона не стирает день. */
    @Synchronized
    fun record(context: Context, date: String, steps: Int, force: Boolean = false) {
        if (steps <= 0 || parseIsoDate(date) == null) return
        val store = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val saved = store.getInt(PREFIX + date, 0)
        if (steps <= saved) return
        val now = System.currentTimeMillis()
        if (!force && date == lastDate && steps - lastSteps < MIN_STEP_DELTA &&
            now - lastWriteAt < MIN_WRITE_MS
        ) {
            return
        }
        try {
            store.edit().putInt(PREFIX + date, steps).apply()
            lastDate = date
            lastSteps = steps
            lastWriteAt = now
        } catch (e: Throwable) {
            // Счётчик продолжит работать в памяти, запись повторится на следующем шаге.
        }
    }

    fun flush(context: Context, steps: Int, date: String = todayIso()) {
        record(context, date, steps, force = true)
    }

    fun read(context: Context): List<StepDay> {
        val store = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return try {
            store.all.mapNotNull { (key, value) ->
                if (!key.startsWith(PREFIX)) return@mapNotNull null
                val date = key.removePrefix(PREFIX)
                if (parseIsoDate(date) == null) return@mapNotNull null
                val steps = (value as? Int) ?: return@mapNotNull null
                if (steps <= 0) null else StepDay(date, steps)
            }.sortedBy { it.date }
        } catch (e: Throwable) {
            emptyList()
        }
    }

    /** Переносит историю в Room, не уменьшая уже сохранённые дни. */
    suspend fun sync(context: Context, dao: PodhodDao) {
        val entries = read(context)
        if (entries.isEmpty()) return
        val existing = try {
            dao.stepDaysOnce().associateBy { it.date }
        } catch (e: Throwable) {
            return
        }
        val now = System.currentTimeMillis()
        val rows = entries.mapNotNull { entry ->
            val saved = existing[entry.date]?.steps ?: 0
            if (entry.steps <= saved) null else StepDayEntity(entry.date, entry.steps, now)
        }
        if (rows.isEmpty()) return
        try {
            dao.upsertStepDays(rows)
        } catch (e: Throwable) {
            // При следующем открытии попробуем снова.
        }
    }

}
