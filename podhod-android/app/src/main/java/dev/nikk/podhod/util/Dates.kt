package dev.nikk.podhod.util

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

private val MONTHS_GEN = arrayOf(
    "января", "февраля", "марта", "апреля", "мая", "июня",
    "июля", "августа", "сентября", "октября", "ноября", "декабря"
)

private val MONTHS_NOM = arrayOf(
    "январь", "февраль", "март", "апрель", "май", "июнь",
    "июль", "август", "сентябрь", "октябрь", "ноябрь", "декабрь"
)

val DAY_SHORT = arrayOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")

fun todayIso(): String = LocalDate.now().toString()

fun isoDate(date: LocalDate): String = date.toString()

fun parseIsoDate(value: String?): LocalDate? {
    if (value.isNullOrBlank()) return null
    return try {
        LocalDate.parse(value.trim().take(10))
    } catch (e: Exception) {
        null
    }
}

/** "Вт, 08.12" */
fun humanDate(value: String?): String {
    val date = parseIsoDate(value) ?: return ""
    val weekday = DAY_SHORT[date.dayOfWeek.value - 1]
    val day = date.dayOfMonth.toString().padStart(2, '0')
    val month = date.monthValue.toString().padStart(2, '0')
    return "$weekday, $day.$month"
}

/** "Вт, 8 декабря" */
fun humanDateLong(value: String?): String {
    val date = parseIsoDate(value) ?: return ""
    val weekday = DAY_SHORT[date.dayOfWeek.value - 1]
    return "$weekday, ${date.dayOfMonth} ${MONTHS_GEN[date.monthValue - 1]}"
}

/** "декабрь 2026" */
fun monthLabel(value: String?): String {
    val date = parseIsoDate(value) ?: return ""
    return "${MONTHS_NOM[date.monthValue - 1]} ${date.year}"
}

/** "08.12" */
fun dayMonth(value: String?): String {
    val date = parseIsoDate(value) ?: return ""
    return "${date.dayOfMonth.toString().padStart(2, '0')}.${date.monthValue.toString().padStart(2, '0')}"
}

fun greeting(hour: Int, name: String): String {
    val base = when {
        hour < 5 -> "Доброй ночи"
        hour < 12 -> "Доброе утро"
        hour < 18 -> "Добрый день"
        else -> "Добрый вечер"
    }
    val clean = name.trim()
    return if (clean.isEmpty()) base else "$base, $clean"
}

fun currentHour(): Int = LocalTime.now().hour

/** Понедельник = 1, воскресенье = 7. */
fun dayOfWeekMonFirst(date: LocalDate = LocalDate.now()): Int = date.dayOfWeek.value

fun startOfWeek(date: LocalDate = LocalDate.now()): LocalDate =
    date.minusDays((date.dayOfWeek.value - 1).toLong())

/** Дата, отстоящая от сегодня на days дней назад, в ISO. */
fun isoDaysAgo(days: Int): String = LocalDate.now().minusDays(days.toLong()).toString()

/** Время окончания таймера в часах и минутах: "19:45". */
fun hhmmClock(millis: Long): String {
    val time = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalTime()
    return time.hour.toString().padStart(2, '0') + ":" + time.minute.toString().padStart(2, '0')
}

fun epochMillis(value: String?): Long? {
    if (value.isNullOrBlank()) return null
    val text = value.trim()
    try {
        return Instant.parse(text).toEpochMilli()
    } catch (e: Exception) {
        // пробуем следующий формат
    }
    try {
        return OffsetDateTime.parse(text).toInstant().toEpochMilli()
    } catch (e: Exception) {
        // пробуем локальное время без зоны
    }
    return try {
        LocalDateTime.parse(text).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    } catch (e: Exception) {
        null
    }
}

fun isoNow(): String = Instant.now().toString()

fun startOfDayMillis(date: LocalDate = LocalDate.now()): Long =
    date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

/** Полуночь следующего дня, чтобы сбрасывать шагомер. */
fun millisUntilNextDay(): Long {
    val now = LocalDateTime.now()
    val next = now.toLocalDate().plusDays(1).atStartOfDay()
    return Math.max(1000L, ChronoUnit.MILLIS.between(now, next))
}

fun dayOfMonth(value: String?): Int = parseIsoDate(value)?.dayOfMonth ?: 0

fun nowTimeText(): String = timeText(LocalTime.now().hour, LocalTime.now().minute)

fun timeText(hour: Int, minute: Int): String =
    hour.toString().padStart(2, '0') + ":" + minute.toString().padStart(2, '0')

fun parseTime(value: String?): Pair<Int, Int> {
    val raw = value?.trim().orEmpty()
    val parts = raw.split(":")
    val hour = parts.getOrNull(0)?.toIntOrNull() ?: 18
    val minute = parts.getOrNull(1)?.toIntOrNull() ?: 0
    return hour.coerceIn(0, 23) to minute.coerceIn(0, 59)
}
