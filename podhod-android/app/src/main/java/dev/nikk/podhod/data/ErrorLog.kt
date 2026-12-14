package dev.nikk.podhod.data

import android.content.Context
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

data class LogEntry(
    val time: String,
    val where: String,
    val message: String
) {
    val timeText: String
        get() {
            if (time.length >= 16) {
                return time.substring(8, 10) + "." + time.substring(5, 7) + " " + time.substring(11, 16)
            }
            return time
        }
}

/** Журнал сбоев и обработанных ошибок в filesDir/crash.log. */
class ErrorLog(context: Context) {

    private val file = File(context.applicationContext.filesDir, "crash.log")
    private val stamp = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS")

    @Synchronized
    fun append(where: String, error: Throwable?, extra: String? = null) {
        val message = error?.message ?: "без сообщения"
        val stack = error?.let { stackTrace(it) } ?: ""
        write(where, message, stack, extra)
    }

    @Synchronized
    fun appendText(where: String, message: String, extra: String? = null) {
        write(where, message, "", extra)
    }

    @Synchronized
    fun appendCrash(thread: Thread, error: Throwable) {
        write("crash", "${error.javaClass.name}: ${error.message ?: "без сообщения"}", stackTrace(error), "поток ${thread.name}")
    }

    private fun write(where: String, message: String, stack: String, extra: String?) {
        try {
            // "### " разделяет записи, поэтому в тексте его быть не должно.
            fun clean(value: String): String = value.replace("\n", " ").replace("###", "##")
            val cleanWhere = clean(where).take(80)
            val cleanMessage = clean(message).take(800)
            val cleanStack = clean(stack).take(4000)
            val cleanExtra = extra?.let { clean(it).take(400) }
            val builder = StringBuilder()
            builder.append("### ").append(LocalDateTime.now().format(stamp))
            builder.append(" [").append(cleanWhere).append("]")
            if (!cleanExtra.isNullOrBlank()) builder.append(" ").append(cleanExtra)
            builder.append('\n').append(cleanMessage).append('\n')
            if (cleanStack.isNotBlank()) builder.append(cleanStack).append('\n')
            file.appendText(builder.toString())
            trimIfNeeded()
        } catch (e: Throwable) {
            // Журнал не должен сам приводить к падению.
        }
    }

    private fun trimIfNeeded() {
        try {
            if (file.length() <= MAX_BYTES) return
            val text = file.readText()
            val cutFrom = (text.length - KEEP_CHARS).coerceAtLeast(0)
            val boundary = text.indexOf("### ", cutFrom)
            val tail = if (boundary >= 0) text.substring(boundary) else text.takeLast(KEEP_CHARS)
            file.writeText(tail)
        } catch (e: Throwable) {
            // Молча оставляем как есть.
        }
    }

    fun readAll(): String = try {
        if (file.exists()) file.readText() else ""
    } catch (e: Throwable) {
        ""
    }

    fun entries(limit: Int = 6): List<LogEntry> {
        val text = readAll()
        if (text.isBlank()) return emptyList()
        val result = ArrayList<LogEntry>()
        for (block in text.split("### ")) {
            if (block.isBlank()) continue
            val lines = block.split('\n')
            val header = lines.firstOrNull().orEmpty()
            val time = header.substringBefore(" [").trim()
            val where = header.substringAfter("[", "").substringBefore("]").ifBlank { "ошибка" }
            val message = lines.drop(1).firstOrNull { it.isNotBlank() }?.trim().orEmpty()
            result.add(LogEntry(time = time, where = where, message = message))
        }
        return result.asReversed().take(limit)
    }

    fun count(): Int {
        val text = readAll()
        if (text.isBlank()) return 0
        var count = 0
        var index = text.indexOf("### ")
        while (index >= 0) {
            count++
            index = text.indexOf("### ", index + 4)
        }
        return count
    }

    fun lastEntry(): LogEntry? = entries(1).firstOrNull()

    @Synchronized
    fun clear() {
        try {
            if (file.exists()) file.delete()
        } catch (e: Throwable) {
            // Игнорируем: файл может быть занят.
        }
    }

    private fun stackTrace(error: Throwable): String {
        val writer = StringWriter()
        PrintWriter(writer).use { error.printStackTrace(it) }
        return writer.toString()
    }

    companion object {
        private const val MAX_BYTES = 256_000L
        private const val KEEP_CHARS = 128_000

        /** Глобальный обработчик необработанных исключений. */
        fun installGlobalHandler(context: Context) {
            val appContext = context.applicationContext
            val previous = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, error ->
                try {
                    ErrorLog(appContext).appendCrash(thread, error)
                } catch (ignored: Throwable) {
                    // Ничего не делаем, чтобы не помешать обработке падения.
                }
                previous?.uncaughtException(thread, error)
            }
        }
    }
}
