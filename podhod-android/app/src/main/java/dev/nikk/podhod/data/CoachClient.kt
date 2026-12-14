package dev.nikk.podhod.data

import dev.nikk.podhod.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

class CoachException(message: String) : Exception(message)

/**
 * Клиент локального сервера тренера. Работает по HTTP, токен передаётся
 * в заголовке Authorization. Ответы сервера разбираются в понятные сообщения.
 */
object CoachClient {

    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 60_000
    private const val MAX_RESPONSE_CHARS = 1_000_000
    private const val UNAVAILABLE = "Сервер недоступен, проверь адрес и Wi-Fi"

    suspend fun health(server: String): CoachHealth = withContext(Dispatchers.IO) {
        val connection = open(server, "/api/health", "GET", token = null)
        try {
            val code = connection.responseCode
            val text = readText(if (code in 200..299) connection.inputStream else connection.errorStream)
            val json = parseJson(text)
            if (code !in 200..299) {
                throw CoachException(serverMessage(json, code))
            }
            CoachHealth(
                ai = json?.optBoolean("ai", false) ?: false,
                model = json?.optString("model").orEmpty()
            )
        } catch (e: CoachException) {
            throw e
        } catch (e: IOException) {
            throw CoachException(UNAVAILABLE)
        } catch (e: Exception) {
            throw CoachException(UNAVAILABLE)
        } finally {
            connection.disconnect()
        }
    }

    suspend fun ask(
        server: String,
        token: String,
        period: String,
        summary: JSONObject
    ): CoachReply = withContext(Dispatchers.IO) {
        if (token.isBlank()) throw CoachException("Укажи токен тренера")
        val payload = JSONObject()
            .put("period", period)
            .put("summary", summary)
            .toString()
            .toByteArray(Charsets.UTF_8)

        val connection = open(server, "/api/coach", "POST", token = token)
        try {
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.setFixedLengthStreamingMode(payload.size)
            connection.outputStream.use { stream -> stream.write(payload) }

            val code = connection.responseCode
            val text = readText(if (code in 200..299) connection.inputStream else connection.errorStream)
            val json = parseJson(text)

            when (code) {
                200 -> {
                    val answer = json?.optString("text").orEmpty().trim()
                    if (answer.isEmpty()) throw CoachException("Модель вернула пустой ответ")
                    CoachReply(text = answer, model = json?.optString("model").orEmpty())
                }

                401 -> throw CoachException("Неверный токен")
                403 -> throw CoachException("Сервер отклонил запрос")
                429 -> throw CoachException("Слишком часто, подожди")
                else -> throw CoachException(serverMessage(json, code))
            }
        } catch (e: CoachException) {
            throw e
        } catch (e: IOException) {
            throw CoachException(UNAVAILABLE)
        } catch (e: Exception) {
            throw CoachException(UNAVAILABLE)
        } finally {
            connection.disconnect()
        }
    }

    /** Приводит адрес к виду без хвостового слэша и со схемой. */
    fun normalizeServer(raw: String): String {
        var value = raw.trim()
        while (value.endsWith("/")) value = value.dropLast(1)
        if (value.isEmpty()) return ""
        val hasScheme = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://").containsMatchIn(value)
        if (!hasScheme) value = "https://$value"
        return value
    }

    private fun open(server: String, path: String, method: String, token: String?): HttpURLConnection {
        val base = normalizeServer(server)
        if (base.isEmpty()) throw CoachException("Укажи адрес сервера")
        val url = try {
            URL(base + path)
        } catch (e: Exception) {
            throw CoachException("Неверный адрес сервера")
        }
        if (url.protocol != "https" && !(url.protocol == "http" && isLoopback(url.host))) {
            throw CoachException("Сервер должен работать по https")
        }
        val connection = (url.openConnection() as? HttpURLConnection)
            ?: throw CoachException("Не удалось открыть соединение")
        return connection.apply {
            requestMethod = method
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            useCaches = false
            instanceFollowRedirects = false
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "Podhod-Android/" + BuildConfig.VERSION_NAME)
            if (token != null) setRequestProperty("Authorization", "Bearer $token")
        }
    }

    private fun isLoopback(host: String): Boolean =
        host == "127.0.0.1" || host == "::1" || host.equals("localhost", ignoreCase = true)

    private fun serverMessage(json: JSONObject?, code: Int): String {
        val message = json?.optString("message").orEmpty().trim()
        return if (message.isNotEmpty()) message else "Сервер ответил HTTP $code"
    }

    private fun parseJson(text: String): JSONObject? = try {
        if (text.isBlank()) null else JSONObject(text)
    } catch (e: Exception) {
        null
    }

    private fun readText(stream: InputStream?): String {
        if (stream == null) return ""
        return stream.bufferedReader(Charsets.UTF_8).use { reader ->
            val builder = StringBuilder()
            val buffer = CharArray(4096)
            var total = 0
            while (true) {
                val read = reader.read(buffer)
                if (read < 0) break
                total += read
                if (total > MAX_RESPONSE_CHARS) {
                    throw CoachException("Слишком большой ответ сервера")
                }
                builder.append(buffer, 0, read)
            }
            builder.toString()
        }
    }
}
