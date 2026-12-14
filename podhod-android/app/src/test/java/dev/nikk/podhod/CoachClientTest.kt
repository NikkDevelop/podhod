package dev.nikk.podhod

import dev.nikk.podhod.data.CoachClient
import dev.nikk.podhod.data.CoachException
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.InputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.Collections

class CoachClientTest {

    private data class RecordedRequest(
        val method: String,
        val path: String,
        val authorization: String?,
        val contentType: String?,
        val body: String
    )

    /**
     * Маленький HTTP-сервер на ServerSocket: в unit-тестах не нужен
     * com.sun.net.httpserver и модульная возня вокруг него.
     */
    private class TinyServer {
        private val socket = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
        val requests: MutableList<RecordedRequest> = Collections.synchronizedList(mutableListOf())

        @Volatile
        var code: Int = 200

        @Volatile
        var body: String = "{}"

        private val worker = Thread {
            while (!socket.isClosed) {
                try {
                    socket.accept().use { client -> handle(client) }
                } catch (e: Exception) {
                    break
                }
            }
        }.apply {
            isDaemon = true
            start()
        }

        val port: Int get() = socket.localPort

        private fun handle(client: Socket) {
            val input = client.getInputStream()
            val requestLine = readLine(input)
            if (requestLine.isBlank()) return
            val parts = requestLine.split(" ")
            val method = parts.getOrElse(0) { "" }
            val path = parts.getOrElse(1) { "" }

            var authorization: String? = null
            var contentType: String? = null
            var length = 0
            while (true) {
                val line = readLine(input)
                if (line.isEmpty()) break
                val colon = line.indexOf(':')
                if (colon <= 0) continue
                val name = line.substring(0, colon).trim()
                val value = line.substring(colon + 1).trim()
                when {
                    name.equals("Authorization", ignoreCase = true) -> authorization = value
                    name.equals("Content-Type", ignoreCase = true) -> contentType = value
                    name.equals("Content-Length", ignoreCase = true) -> length = value.toIntOrNull() ?: 0
                }
            }

            val bytes = ByteArray(length)
            var read = 0
            while (read < length) {
                val count = input.read(bytes, read, length - read)
                if (count < 0) break
                read += count
            }
            requests.add(
                RecordedRequest(method, path, authorization, contentType, String(bytes, 0, read, Charsets.UTF_8))
            )

            val payload = body.toByteArray(Charsets.UTF_8)
            val statusText = if (code in 200..299) "OK" else "Error"
            val header = "HTTP/1.1 $code $statusText\r\n" +
                "Content-Type: application/json; charset=utf-8\r\n" +
                "Content-Length: " + payload.size + "\r\n" +
                "Connection: close\r\n\r\n"
            val output = client.getOutputStream()
            output.write(header.toByteArray(Charsets.US_ASCII))
            output.write(payload)
            output.flush()
        }

        private fun readLine(input: InputStream): String {
            val text = StringBuilder()
            while (true) {
                val value = input.read()
                if (value < 0) break
                if (value == '\n'.code) break
                if (value != '\r'.code) text.append(value.toChar())
            }
            return text.toString()
        }

        fun stop() {
            try {
                socket.close()
            } catch (e: Exception) {
                // сокет уже закрыт
            }
            worker.interrupt()
        }
    }

    private lateinit var http: TinyServer

    private val base: String get() = "http://127.0.0.1:" + http.port

    @Before
    fun setUp() {
        http = TinyServer()
    }

    @After
    fun tearDown() {
        http.stop()
    }

    @Test
    fun healthReportsModel() {
        http.body = """{"ok":true,"ai":true,"model":"mock-mistral"}"""
        val health = runBlocking { CoachClient.health(base + "/") }
        assertTrue(health.ai)
        assertEquals("mock-mistral", health.model)
        assertEquals(1, http.requests.size)
        assertEquals("GET", http.requests[0].method)
        assertEquals("/api/health", http.requests[0].path)
        assertNull(http.requests[0].authorization)
    }

    @Test
    fun healthWithoutKeyReportsNoAi() {
        http.body = """{"ok":true,"ai":false,"model":""}"""
        val health = runBlocking { CoachClient.health(base) }
        assertFalse(health.ai)
        assertEquals("", health.model)
    }

    @Test
    fun askSendsTokenAndSummary() {
        http.body = """{"text":"Первый абзац.\n\nВторой абзац.","model":"mock-mistral"}"""
        val summary = JSONObject()
            .put("period", "week")
            .put("sessions", 2)
            .put("volumeKg", 1845)
        val reply = runBlocking {
            CoachClient.ask(base, "test-token", "week", summary)
        }
        assertEquals("Первый абзац.\n\nВторой абзац.", reply.text)
        assertEquals("mock-mistral", reply.model)

        val request = http.requests.single()
        assertEquals("POST", request.method)
        assertEquals("/api/coach", request.path)
        assertEquals("Bearer test-token", request.authorization)
        assertTrue(request.contentType.orEmpty().startsWith("application/json"))

        val sent = JSONObject(request.body)
        assertEquals("week", sent.getString("period"))
        assertEquals(2, sent.getJSONObject("summary").getInt("sessions"))
        assertEquals(1845, sent.getJSONObject("summary").getInt("volumeKg"))
    }

    @Test
    fun unauthorizedTokenHasClearMessage() {
        http.code = 401
        http.body = """{"message":"unauthorized"}"""
        val error = assertThrows(CoachException::class.java) {
            runBlocking { CoachClient.ask(base, "bad", "week", JSONObject()) }
        }
        assertEquals("Неверный токен", error.message)
    }

    @Test
    fun forbiddenHasClearMessage() {
        http.code = 403
        http.body = """{"message":"forbidden"}"""
        val error = assertThrows(CoachException::class.java) {
            runBlocking { CoachClient.ask(base, "test-token", "week", JSONObject()) }
        }
        assertEquals("Сервер отклонил запрос", error.message)
    }

    @Test
    fun tooManyRequestsHasClearMessage() {
        http.code = 429
        http.body = """{"message":"rate limit"}"""
        val error = assertThrows(CoachException::class.java) {
            runBlocking { CoachClient.ask(base, "test-token", "week", JSONObject()) }
        }
        assertEquals("Слишком часто, подожди", error.message)
    }

    @Test
    fun serverErrorUsesServerMessage() {
        http.code = 500
        http.body = """{"message":"Модель упала"}"""
        val error = assertThrows(CoachException::class.java) {
            runBlocking { CoachClient.ask(base, "test-token", "week", JSONObject()) }
        }
        assertEquals("Модель упала", error.message)
    }

    @Test
    fun serverErrorWithoutMessageHasHttpCode() {
        http.code = 502
        http.body = """{"ok":false}"""
        val error = assertThrows(CoachException::class.java) {
            runBlocking { CoachClient.ask(base, "test-token", "week", JSONObject()) }
        }
        assertEquals("Сервер ответил HTTP 502", error.message)
    }

    @Test
    fun emptyAnswerIsReported() {
        http.body = """{"text":"   ","model":"mock"}"""
        val error = assertThrows(CoachException::class.java) {
            runBlocking { CoachClient.ask(base, "test-token", "day", JSONObject()) }
        }
        assertEquals("Модель вернула пустой ответ", error.message)
    }

    @Test
    fun blankTokenIsRejectedBeforeRequest() {
        val error = assertThrows(CoachException::class.java) {
            runBlocking { CoachClient.ask(base, "  ", "week", JSONObject()) }
        }
        assertEquals("Укажи токен тренера", error.message)
        assertTrue(http.requests.isEmpty())
    }

    @Test
    fun unreachableServerHasClearMessage() {
        val socket = ServerSocket(0)
        val freePort = socket.localPort
        socket.close()
        val error = assertThrows(CoachException::class.java) {
            runBlocking { CoachClient.health("http://127.0.0.1:" + freePort) }
        }
        assertEquals("Сервер недоступен, проверь адрес и Wi-Fi", error.message)
    }

    @Test
    fun invalidSchemeIsRejected() {
        val error = assertThrows(CoachException::class.java) {
            runBlocking { CoachClient.health("ftp://127.0.0.1:8765") }
        }
        assertEquals("Сервер должен работать по https", error.message)
    }

    @Test
    fun plainHttpToRemoteHostIsRejected() {
        val error = assertThrows(CoachException::class.java) {
            runBlocking { CoachClient.health("http://192.168.1.10:8765") }
        }
        assertEquals("Сервер должен работать по https", error.message)
    }

    @Test
    fun normalizeServerTrimsSlashAndAddsScheme() {
        assertEquals("http://192.168.1.107:8765", CoachClient.normalizeServer(" http://192.168.1.107:8765/ "))
        assertEquals("https://192.168.1.107:8765", CoachClient.normalizeServer("192.168.1.107:8765"))
        assertEquals("https://coach.example", CoachClient.normalizeServer("https://coach.example///"))
        assertEquals("", CoachClient.normalizeServer("   "))
    }
}
