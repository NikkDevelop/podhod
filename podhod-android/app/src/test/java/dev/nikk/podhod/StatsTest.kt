package dev.nikk.podhod

import dev.nikk.podhod.data.ActivityEntry
import dev.nikk.podhod.data.Stats
import dev.nikk.podhod.data.WeightEntry
import dev.nikk.podhod.data.WorkoutItem
import dev.nikk.podhod.data.WorkoutSession
import dev.nikk.podhod.data.WorkoutSet
import dev.nikk.podhod.util.epochMillis
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class StatsTest {

    private fun session(
        id: String,
        date: String,
        start: String,
        end: String? = date + "T11:00:00.000Z",
        items: List<WorkoutItem> = emptyList()
    ) = WorkoutSession(
        id = id,
        date = date,
        start = start,
        end = end,
        durationMs = 3_600_000L,
        timerAccum = 3_600_000L,
        timerSince = null,
        items = items
    )

    private fun item(
        exId: String,
        name: String,
        group: String,
        sets: List<Pair<String, String>>
    ) = WorkoutItem(
        pos = 0,
        exId = exId,
        name = name,
        group = group,
        sets = sets.map { WorkoutSet(it.first, it.second, true) },
        done = true
    )

    @Test
    fun weekCountsCurrentAndPrevious() {
        val sessions = listOf(
            session(
                "a", "2026-12-08", "2026-12-08T10:00:00.000Z",
                items = listOf(item("ex01", "Жим", "Грудь", listOf("60" to "8")))
            ),
            session(
                "b", "2026-12-09", "2026-12-09T10:00:00.000Z",
                items = listOf(item("ex02", "Тяга", "Спина", listOf("80" to "5")))
            ),
            session(
                "c", "2026-12-01", "2026-12-01T10:00:00.000Z",
                items = listOf(item("ex01", "Жим", "Грудь", listOf("60" to "8")))
            ),
            session(
                "d", "2026-12-05", "2026-12-05T10:00:00.000Z",
                items = listOf(item("ex01", "Жим", "Грудь", listOf("100" to "1")))
            ).copy(end = null)
        )

        val week = Stats.week(sessions, LocalDate.parse("2026-12-08"))
        assertEquals(880.0, week.total, 0.001)
        assertEquals(2, week.count)
        assertEquals(480.0, week.prevTotal, 0.001)
        assertEquals(83, week.deltaPercent)
        assertEquals(7, week.days.size)
        assertEquals(0.0, week.days[0].volume, 0.001)
        assertEquals(480.0, week.days[1].volume, 0.001)
        assertEquals(400.0, week.days[2].volume, 0.001)
        assertTrue(week.days[1].isToday)
    }

    @Test
    fun monthRecordsTakeBestSetPerExercise() {
        val now = epochMillis("2026-12-08T12:00:00.000Z")!!
        val sessions = listOf(
            session(
                "a", "2026-12-08", "2026-12-08T10:00:00.000Z",
                items = listOf(
                    item("ex01", "Жим", "Грудь", listOf("60" to "8", "70" to "5"))
                )
            ),
            session(
                "b", "2026-11-20", "2026-11-20T10:00:00.000Z",
                items = listOf(item("ex02", "Присед", "Ноги", listOf("100" to "5")))
            ),
            session(
                "c", "2026-10-01", "2026-10-01T10:00:00.000Z",
                items = listOf(item("ex03", "Становая", "Спина", listOf("200" to "1")))
            )
        )

        val records = Stats.monthRecords(sessions, 3, now)
        assertEquals(2, records.size)
        assertEquals("Присед", records[0].name)
        assertEquals(116.67, records[0].oneRm, 0.01)
        assertEquals("Жим", records[1].name)
        assertEquals(81.67, records[1].oneRm, 0.01)
    }

    @Test
    fun personalRecordIgnoresCurrentSession() {
        val sessions = listOf(
            session(
                "a", "2026-12-01", "2026-12-01T10:00:00.000Z",
                items = listOf(item("ex01", "Жим", "Грудь", listOf("80" to "5")))
            ),
            session(
                "b", "2026-12-08", "2026-12-08T10:00:00.000Z",
                items = listOf(item("ex01", "Жим", "Грудь", listOf("90" to "5")))
            )
        )
        assertEquals(80.0, Stats.personalRecord(sessions, "ex01", "b")!!.weight, 0.001)
        assertEquals(90.0, Stats.personalRecord(sessions, "ex01")!!.weight, 0.001)
        assertNull(Stats.personalRecord(sessions, "unknown"))
    }

    @Test
    fun lastSetsComeFromLatestSession() {
        val sessions = listOf(
            session(
                "a", "2026-12-01", "2026-12-01T10:00:00.000Z",
                items = listOf(item("ex01", "Жим", "Грудь", listOf("70" to "8")))
            ),
            session(
                "b", "2026-12-08", "2026-12-08T10:00:00.000Z",
                items = listOf(item("ex01", "Жим", "Грудь", listOf("75" to "6", "80" to "4")))
            )
        )
        val sets = Stats.lastSetsFor(sessions, "ex01")
        assertEquals(2, sets.size)
        assertEquals("75", sets[0].w)
        assertEquals("80", sets[1].w)
        assertEquals(0, Stats.lastSetsFor(sessions, "ex02").size)
    }

    @Test
    fun progressPointsKeepBestSetPerSession() {
        val sessions = listOf(
            session(
                "a", "2026-12-08", "2026-12-08T10:00:00.000Z",
                items = listOf(item("ex01", "Жим", "Грудь", listOf("60" to "8", "70" to "4")))
            ),
            session(
                "b", "2026-12-01", "2026-12-01T10:00:00.000Z",
                items = listOf(item("ex01", "Жим", "Грудь", listOf("65" to "5")))
            )
        )
        val points = Stats.progressPoints(sessions, "ex01")
        assertEquals(2, points.size)
        assertEquals("2026-12-01", points[0].date)
        assertEquals(65.0, points[0].weight, 0.001)
        assertEquals("2026-12-08", points[1].date)
        assertEquals(70.0, points[1].weight, 0.001)
    }

    @Test
    fun groupVolumesSumOnlyLastMonth() {
        val now = epochMillis("2026-12-08T12:00:00.000Z")!!
        val sessions = listOf(
            session(
                "a", "2026-12-08", "2026-12-08T10:00:00.000Z",
                items = listOf(
                    item("ex01", "Жим", "Грудь", listOf("60" to "8", "60" to "8")),
                    item("ex02", "Тяга", "Спина", listOf("100" to "5"))
                )
            ),
            session(
                "b", "2026-10-01", "2026-10-01T10:00:00.000Z",
                items = listOf(item("ex03", "Присед", "Ноги", listOf("200" to "5")))
            )
        )
        val volumes = Stats.groupVolumes(sessions, 30, now)
        assertEquals(2, volumes.size)
        assertEquals("Грудь", volumes[0].group)
        assertEquals(960.0, volumes[0].volume, 0.001)
        assertEquals("Спина", volumes[1].group)
        assertEquals(500.0, volumes[1].volume, 0.001)
    }

    @Test
    fun weightDeltaUsesThirtyDayWindow() {
        val weights = listOf(
            WeightEntry("1", "2026-10-01", 85.0),
            WeightEntry("2", "2026-11-10", 80.0),
            WeightEntry("3", "2026-12-08", 79.0)
        )
        assertEquals(-1.0, Stats.weightDelta(weights, 30, LocalDate.parse("2026-12-08"))!!, 0.001)
        assertNull(Stats.weightDelta(listOf(WeightEntry("1", "2026-12-08", 79.0)), 30, LocalDate.parse("2026-12-08")))
    }

    @Test
    fun activitiesFilterByDate() {
        val activities = listOf(
            ActivityEntry("1", "2026-12-08", "Ходьба", 40, 4000, 3.0, ""),
            ActivityEntry("2", "2026-12-07", "Бег", 30, 5000, 5.0, ""),
            ActivityEntry("3", "2026-12-02", "Велосипед", 60, 0, 15.0, "")
        )
        assertEquals(1, Stats.activitiesOn(activities, "2026-12-08").size)
        assertEquals(2, Stats.activityRange(activities, "2026-12-07").size)
    }
}
