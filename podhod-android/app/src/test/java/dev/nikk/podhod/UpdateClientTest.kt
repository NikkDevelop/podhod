package dev.nikk.podhod

import dev.nikk.podhod.data.UpdateClient
import dev.nikk.podhod.data.UpdateException
import dev.nikk.podhod.data.UpdateInfo
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import kotlin.concurrent.thread

class UpdateClientTest {

    private lateinit var server: ServerSocket
    private lateinit var worker: Thread
    @Volatile private var running = true
    private var base = ""
    private val payload = "test-apk-payload".toByteArray()
    private val sha = MessageDigest.getInstance("SHA-256").digest(payload)
        .joinToString("") { "%02x".format(it.toInt() and 0xff) }

    @Before
    fun start() {
        server = ServerSocket(0)
        base = "http://127.0.0.1:" + server.localPort
        worker = thread(isDaemon = true) {
            while (running) {
                try {
                    val socket = server.accept()
                    handle(socket)
                } catch (e: Throwable) {
                    if (running) continue else return@thread
                }
            }
        }
    }

    private fun handle(socket: Socket) {
        socket.use { client ->
            val input = client.getInputStream().bufferedReader()
            val requestLine = input.readLine().orEmpty()
            while (true) {
                val line = input.readLine() ?: break
                if (line.isEmpty()) break
            }
            val path = requestLine.split(" ").getOrNull(1).orEmpty()
            val (body, type) = when {
                path.startsWith("/api/android/version") -> {
                    val json = """{"versionCode":7,"versionName":"0.7","apk":"/android/podhod.apk","sha256":"$sha","size":${payload.size},"notes":"test"}"""
                    json.toByteArray() to "application/json"
                }
                path.startsWith("/android/podhod.apk") -> payload to "application/vnd.android.package-archive"
                else -> "not found".toByteArray() to "text/plain"
            }
            val output = client.getOutputStream()
            output.write(("HTTP/1.1 200 OK\r\nContent-Type: $type\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n").toByteArray())
            output.write(body)
            output.flush()
        }
    }

    @After
    fun stop() {
        running = false
        try { server.close() } catch (e: Throwable) {}
        worker.join(1000)
    }

    @Test
    fun checkReadsVersion(): Unit = runBlocking {
        val info = UpdateClient.check(base)
        assertEquals(7, info.versionCode)
        assertEquals("0.7", info.versionName)
        assertEquals(sha, info.sha256)
    }

    @Test
    fun downloadVerifiesSha(): Unit = runBlocking {
        val dir = File(System.getProperty("java.io.tmpdir"), "podhod-update-test-" + System.nanoTime())
        dir.mkdirs()
        val info = UpdateInfo(7, "0.7", "/android/podhod.apk", sha, payload.size.toLong(), "", "")
        val file = UpdateClient.download(dir, base, info, onProgress = {})
        assertArrayEquals(payload, file.readBytes())
        assertTrue(file.name.endsWith("7.apk"))
        file.parentFile?.deleteRecursively()
    }

    @Test
    fun brokenShaIsRejected(): Unit = runBlocking {
        val dir = File(System.getProperty("java.io.tmpdir"), "podhod-update-bad-" + System.nanoTime())
        dir.mkdirs()
        val info = UpdateInfo(7, "0.7", "/android/podhod.apk", "00".repeat(32), payload.size.toLong(), "", "")
        var failed = false
        try {
            UpdateClient.download(dir, base, info, onProgress = {})
        } catch (e: UpdateException) {
            failed = true
        }
        assertTrue(failed)
        dir.deleteRecursively()
    }
}
