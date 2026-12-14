package dev.nikk.podhod

import dev.nikk.podhod.util.DAY_SHORT
import dev.nikk.podhod.util.dayMonth
import dev.nikk.podhod.util.epochMillis
import dev.nikk.podhod.util.greeting
import dev.nikk.podhod.util.hhmmClock
import dev.nikk.podhod.util.humanDate
import dev.nikk.podhod.util.humanDateLong
import dev.nikk.podhod.util.isoDate
import dev.nikk.podhod.util.monthLabel
import dev.nikk.podhod.util.parseTime
import dev.nikk.podhod.util.startOfWeek
import dev.nikk.podhod.util.timeText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class DatesTest {

    @Test
    fun humanDatesMatchPrototype() {
        assertEquals("Вт, 08.12", humanDate("2026-12-08"))
        assertEquals("Вт, 8 декабря", humanDateLong("2026-12-08"))
        assertEquals("декабрь 2026", monthLabel("2026-12-08"))
        assertEquals("08.12", dayMonth("2026-12-08"))
        assertEquals("", humanDate("не дата"))
    }

    @Test
    fun greetingUsesNameAndHour() {
        assertEquals("Доброй ночи", greeting(4, ""))
        assertEquals("Доброе утро", greeting(7, ""))
        assertEquals("Доброе утро, Ник", greeting(7, " Ник "))
        assertEquals("Добрый день, Ник", greeting(12, "Ник"))
        assertEquals("Добрый вечер, Ник", greeting(21, "Ник"))
    }

    @Test
    fun weekStartsOnMonday() {
        val monday = startOfWeek(LocalDate.parse("2026-12-08"))
        assertEquals("2026-12-07", isoDate(monday))
        assertEquals("Пн", DAY_SHORT[0])
        assertEquals(1, LocalDate.parse("2026-12-07").dayOfWeek.value)
    }

    @Test
    fun isoTimeParsingHandlesFormats() {
        val utc = epochMillis("2026-12-08T10:00:00.000Z")
        assertEquals(1_796_724_000_000L, utc)
        val offset = epochMillis("2026-12-08T13:00:00+03:00")
        assertEquals(utc, offset)
        val local = epochMillis("2026-12-08T10:00:00")
        val expectedLocal = java.time.LocalDateTime.parse("2026-12-08T10:00:00")
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        assertEquals(expectedLocal, local)
        assertNull(epochMillis("мусор"))
        assertNull(epochMillis(null))
    }

    @Test
    fun clockFormatterUsesLocalTime() {
        val millis = epochMillis("2026-12-08T10:00:00.000Z")!!
        val expected = java.time.Instant.ofEpochMilli(millis)
            .atZone(ZoneId.systemDefault()).toLocalTime()
        val text = hhmmClock(millis)
        assertEquals(expected.hour.toString().padStart(2, '0') + ":" + expected.minute.toString().padStart(2, '0'), text)
    }

    @Test
    fun timeTextRoundTrip() {
        assertEquals("18:05", timeText(18, 5))
        assertEquals(18 to 5, parseTime("18:05"))
        assertEquals(18 to 0, parseTime("18"))
        assertEquals(18 to 0, parseTime(null))
    }
}
