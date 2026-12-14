package dev.nikk.podhod.data

import android.content.Context
import android.os.Build
import dev.nikk.podhod.BuildConfig
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Догружает локальный журнал ошибок на сервер при следующем запуске.
 * Повторно один и тот же текст не отправляется: храним хеш последней отправки.
 */
object CrashUploader {

    private const val PREFS = "podhod_ui"
    private const val KEY_HASH = "crash_uploaded_hash"

    fun uploadIfNeeded(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val server = context.applicationContext
            .getSharedPreferences("podhod_coach", Context.MODE_PRIVATE)
            .getString("server", "").orEmpty()
            .ifBlank { CoachStore.DEFAULT_SERVER }
        val token = try {
            CoachStore(context).config.value.token
        } catch (e: Throwable) {
            ""
        }
        if (server.isBlank() || token.isBlank()) return
        val log = ErrorLog(context).readAll()
        if (log.isBlank()) return
        val hash = sha256(log)
        if (hash == prefs.getString(KEY_HASH, null)) return

        val body = JSONObject()
            .put("app", "Подход")
            .put("version", BuildConfig.VERSION_NAME + " (" + BuildConfig.VERSION_CODE + ")")
            .put("android", "Android " + Build.VERSION.RELEASE + " / API " + Build.VERSION.SDK_INT)
            .put("device", Build.MANUFACTURER + " " + Build.MODEL)
            .put("where", "журнал")
            .put("message", "Локальный журнал ошибок")
            .put("stack", log.take(120_000))
            .put("extra", "")
            .toString()

        try {
            val base = server.trim().trimEnd('/').let {
                if (it.startsWith("http://") || it.startsWith("https://")) it else "https://$it"
            }
            if (!base.startsWith("https://")) return
            val connection = (URL("$base/api/crash").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10_000
                readTimeout = 15_000
                doOutput = true
                instanceFollowRedirects = false
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Authorization", "Bearer " + token)
                setRequestProperty("User-Agent", "Podhod-Android")
            }
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            connection.disconnect()
            if (code in 200..299) {
                prefs.edit().putString(KEY_HASH, hash).apply()
            }
        } catch (e: Throwable) {
            // Попробуем при следующем запуске.
        }
    }

    private fun sha256(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }
}
