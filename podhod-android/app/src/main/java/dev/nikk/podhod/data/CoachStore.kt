package dev.nikk.podhod.data

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

/**
 * Настройки тренера и кэш разборов. Файл настроек исключён из резервных копий,
 * потому что содержит токен доступа.
 */
class CoachStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _config = MutableStateFlow(
        CoachConfig(
            server = (prefs.getString(KEY_SERVER, "") ?: "").trim().takeIf { it.isNotBlank() }
                ?.let { if (it == LEGACY_HTTP_SERVER) DEFAULT_SERVER else it }
                ?: DEFAULT_SERVER,
            token = storedToken()
        )
    )
    val config: StateFlow<CoachConfig> = _config.asStateFlow()

    fun setServer(raw: String) {
        val clean = sanitizeServer(raw)
        if (clean == _config.value.server) return
        prefs.edit { putString(KEY_SERVER, clean) }
        _config.value = _config.value.copy(server = clean)
    }

    fun setToken(raw: String) {
        val clean = sanitizeToken(raw)
        if (clean == _config.value.token) return
        if (clean.isEmpty()) {
            prefs.edit { remove(KEY_TOKEN) }
        } else {
            val stored = try {
                TokenCipher.encrypt(clean)
            } catch (e: Throwable) {
                Log.w("PodhodToken", "не удалось зашифровать токен", e)
                ""
            }
            if (stored.isEmpty()) {
                prefs.edit { remove(KEY_TOKEN) }
            } else {
                prefs.edit { putString(KEY_TOKEN, stored) }
            }
        }
        _config.value = _config.value.copy(token = clean)
    }

    /**
     * Читает токен и по пути переводит старую открытую запись на шифрование.
     * Если ключ Keystore потерян, токен стирается: вводить заново.
     */
    private fun storedToken(): String {
        val raw = prefs.getString(KEY_TOKEN, "") ?: ""
        if (raw.isBlank()) return ""
        return try {
            val plain = TokenCipher.decrypt(raw)
            if (plain == null) {
                prefs.edit { remove(KEY_TOKEN) }
                ""
            } else {
                if (!TokenCipher.isEncrypted(raw)) {
                    val stored = try {
                        TokenCipher.encrypt(plain)
                    } catch (e: Throwable) {
                        ""
                    }
                    if (stored.isEmpty()) {
                        prefs.edit { remove(KEY_TOKEN) }
                        ""
                    } else {
                        prefs.edit { putString(KEY_TOKEN, stored) }
                        plain
                    }
                } else {
                    plain
                }
            }
        } catch (e: Throwable) {
            Log.w("PodhodToken", "не удалось прочитать токен", e)
            ""
        }
    }

    fun cached(period: CoachPeriod): CachedRun? {
        val raw = prefs.getString(cacheKey(period), null) ?: return null
        return try {
            val json = JSONObject(raw)
            val text = json.optString("text")
            if (text.isBlank()) return null
            CachedRun(
                text = text,
                source = json.optString("source", "ai"),
                date = json.optString("date"),
                time = json.optString("time")
            )
        } catch (e: Exception) {
            null
        }
    }

    fun saveCache(period: CoachPeriod, run: CachedRun) {
        try {
            val json = JSONObject()
                .put("text", run.text)
                .put("source", run.source)
                .put("date", run.date)
                .put("time", run.time)
            prefs.edit { putString(cacheKey(period), json.toString()) }
        } catch (e: Throwable) {
            // Кэш не критичен для работы приложения.
        }
    }

    fun clearCache(period: CoachPeriod) {
        prefs.edit { remove(cacheKey(period)) }
    }

    private fun cacheKey(period: CoachPeriod): String = "cache_" + period.id

    companion object {
        const val DEFAULT_SERVER = "https://server.example:8765"
        private const val LEGACY_HTTP_SERVER = "http://server.example:8765"
        private const val PREFS = "podhod_coach"
        private const val KEY_SERVER = "server"
        private const val KEY_TOKEN = "token"

        /** Убирает пробелы по краям и хвостовые слэши, схему не добавляет. */
        fun sanitizeServer(raw: String): String = raw.trim().trimEnd('/')

        fun sanitizeToken(raw: String): String = raw.trim()
    }
}
