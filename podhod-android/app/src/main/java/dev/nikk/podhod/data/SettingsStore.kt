package dev.nikk.podhod.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Настройки пользователя в SharedPreferences. */
class SettingsStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences("podhod_settings", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(read())
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    private fun read(): Settings {
        val name = prefs.getString(KEY_NAME, "") ?: ""
        val rest = prefs.getInt(KEY_REST, 120).coerceIn(30, 600)
        val goal = if (prefs.contains(KEY_GOAL)) prefs.getFloat(KEY_GOAL, 0f).toDouble() else null
        val height = prefs.getInt(KEY_HEIGHT, DEFAULT_HEIGHT).coerceIn(100, 250)
        val age = prefs.getInt(KEY_AGE, DEFAULT_AGE).coerceIn(10, 100)
        val sex = (prefs.getString(KEY_SEX, DEFAULT_SEX) ?: DEFAULT_SEX).takeIf { it == "m" || it == "f" } ?: DEFAULT_SEX
        val stepsBackground = prefs.getBoolean(KEY_STEPS_BG, true)
        return Settings(
            name = name,
            restSec = rest,
            goalKg = goal?.takeIf { it > 0 },
            heightCm = height,
            age = age,
            sex = sex,
            stepsBackground = stepsBackground
        )
    }

    fun setName(name: String) {
        prefs.edit { putString(KEY_NAME, name.take(40)) }
        _settings.value = _settings.value.copy(name = name.take(40))
    }

    fun setRest(seconds: Int) {
        val value = seconds.coerceIn(30, 600)
        prefs.edit { putInt(KEY_REST, value) }
        _settings.value = _settings.value.copy(restSec = value)
    }

    fun setGoal(kg: Double?) {
        if (kg == null || kg <= 0) {
            prefs.edit { remove(KEY_GOAL) }
            _settings.value = _settings.value.copy(goalKg = null)
        } else {
            prefs.edit { putFloat(KEY_GOAL, kg.toFloat()) }
            _settings.value = _settings.value.copy(goalKg = kg)
        }
    }

    fun setHeight(cm: Int) {
        val value = cm.coerceIn(100, 250)
        prefs.edit { putInt(KEY_HEIGHT, value) }
        _settings.value = _settings.value.copy(heightCm = value)
    }

    fun setAge(years: Int) {
        val value = years.coerceIn(10, 100)
        prefs.edit { putInt(KEY_AGE, value) }
        _settings.value = _settings.value.copy(age = value)
    }

    fun setStepsBackground(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_STEPS_BG, enabled) }
        _settings.value = _settings.value.copy(stepsBackground = enabled)
    }

    fun setSex(sex: String) {
        val value = if (sex == "f") "f" else "m"
        prefs.edit { putString(KEY_SEX, value) }
        _settings.value = _settings.value.copy(sex = value)
    }

    fun replaceAll(next: Settings) {
        prefs.edit {
            putString(KEY_NAME, next.name.take(40))
            putInt(KEY_REST, next.restSec.coerceIn(30, 600))
            if (next.goalKg != null) putFloat(KEY_GOAL, next.goalKg.toFloat()) else remove(KEY_GOAL)
            putInt(KEY_HEIGHT, next.heightCm.coerceIn(100, 250))
            putInt(KEY_AGE, next.age.coerceIn(10, 100))
            putString(KEY_SEX, if (next.sex == "f") "f" else "m")
            putBoolean(KEY_STEPS_BG, next.stepsBackground)
        }
        _settings.value = Settings(
            name = next.name.take(40),
            restSec = next.restSec.coerceIn(30, 600),
            goalKg = next.goalKg?.takeIf { it > 0 },
            heightCm = next.heightCm.coerceIn(100, 250),
            age = next.age.coerceIn(10, 100),
            sex = if (next.sex == "f") "f" else "m",
            stepsBackground = next.stepsBackground
        )
    }

    fun refresh() {
        _settings.value = read()
    }

    companion object {
        private const val KEY_NAME = "name"
        private const val KEY_REST = "rest"
        private const val KEY_GOAL = "goal"
        private const val KEY_HEIGHT = "height"
        private const val KEY_AGE = "age"
        private const val KEY_SEX = "sex"
        private const val KEY_STEPS_BG = "steps_background"

        const val DEFAULT_REST = 120
        const val DEFAULT_HEIGHT = 182
        const val DEFAULT_AGE = 18
        const val DEFAULT_SEX = "m"
    }
}
