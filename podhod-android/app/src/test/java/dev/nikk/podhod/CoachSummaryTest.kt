package dev.nikk.podhod

import dev.nikk.podhod.data.CoachPeriod
import dev.nikk.podhod.data.CoachSummary
import dev.nikk.podhod.data.Feedback
import dev.nikk.podhod.data.ScheduleDay
import dev.nikk.podhod.data.Settings
import dev.nikk.podhod.data.WeightEntry
import dev.nikk.podhod.data.WorkoutItem
import dev.nikk.podhod.data.WorkoutSession
import dev.nikk.podhod.data.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class CoachSummaryTest {

    private val zone = ZoneId.systemDefault()
    private val today = LocalDate.of(2026, 3, 18)
    private val now = today.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()

    private fun session(
        id: String,
        date: String,
        time: String,
        minutes: Long,
        items: List<WorkoutItem>,
        note: String = ""
    ): WorkoutSession {
        val start = date + "T" + time
        return WorkoutSession(
            id = id,
            date = date,
            start = start,
            end = start,
            durationMs = minutes * 60_000L,
            note = note,
            items = items
        )
    }

    private fun item(
        name: String,
        group: String,
        sets: List<WorkoutSet>,
        feedback: Feedback? = null,
        id: String = name
    ): WorkoutItem = WorkoutItem(
        pos = 0,
        exId = id,
        name = name,
        group = group,
        sets = sets,
        feedback = feedback,
        done = true
    )

    private val bench = "Жим штанги лёжа"
    private val squat = "Приседания со штангой"

    private val sessions = listOf(
        session(
            "s1", "2026-03-18", "09:00", 60,
            listOf(
                item(
                    bench, "Грудь",
                    listOf(WorkoutSet("60", "8"), WorkoutSet("65", "5"), WorkoutSet("70", "3")),
                    Feedback("almost", 4, false, "локоть болит"),
                    id = "ex01"
                )
            ),
            note = "Ник, локоть болит"
        ),
        session(
            "s2", "2026-03-17", "18:00", 45,
            listOf(
                item(
                    squat, "Ноги",
                    listOf(WorkoutSet("100", "5"), WorkoutSet("110", "3")),
                    Feedback("yes", 5, true, "спина"),
                    id = "ex02"
                )
            )
        ),
        session(
            "s3", "2026-03-15", "10:00", 60,
            listOf(
                item(
                    bench, "Грудь",
                    listOf(WorkoutSet("80", "5"), WorkoutSet("85", "3")),
                    id = "ex01"
                )
            )
        ),
        session(
            "s4", "2026-02-01", "09:00", 30,
            listOf(
                item(
                    "Тяга верхнего блока", "Спина",
                    listOf(WorkoutSet("100", "5"), WorkoutSet("100", "5")),
                    id = "ex03"
                )
            )
        ),
        WorkoutSession(
            id = "s5",
            date = "2026-03-18",
            start = "2026-03-18T11:00",
            end = null,
            items = listOf(item("Жим гантелей", "Грудь", listOf(WorkoutSet("30", "10")))),
            note = "незавершённая"
        )
    )

    private val schedule = listOf(
        ScheduleDay(1, true, "18:00", "19:30", "Верх"),
        ScheduleDay(2, false, "18:00", "19:30", ""),
        ScheduleDay(3, true, "18:00", "19:30", "Низ"),
        ScheduleDay(4, false, "18:00", "19:30", ""),
        ScheduleDay(5, true, "18:00", "19:30", "Верх"),
        ScheduleDay(6, false, "18:00", "19:30", ""),
        ScheduleDay(7, false, "18:00", "19:30", "")
    )

    @Test
    fun daySummaryCountsOnlyToday() {
        val day = CoachSummary.build(CoachPeriod.DAY, sessions, schedule, now, today)
        assertEquals("day", day.getString("period"))
        assertEquals("2026-03-18", day.getString("from"))
        assertEquals("2026-03-18", day.getString("to"))
        assertEquals(1, day.getInt("sessions"))
        assertEquals(1015, day.getInt("volumeKg"))
        assertEquals(830, day.getInt("prevVolumeKg"))
        assertEquals(22, day.getInt("volumeDeltaPct"))
        assertEquals(3, day.getInt("totalSets"))
        assertEquals(16, day.getInt("totalReps"))
        assertEquals(60, day.getInt("durationMin"))
        assertEquals(1, day.getJSONObject("schedule").getInt("plannedDays"))
        assertEquals(1, day.getJSONObject("schedule").getInt("doneSessions"))
        assertEquals(1, day.getJSONArray("groups").length())
        assertEquals("Грудь", day.getJSONArray("groups").getJSONObject(0).getString("name"))
        assertEquals(1, day.getJSONArray("exercises").length())
        assertEquals(bench, day.getJSONArray("exercises").getJSONObject(0).getString("name"))
    }

    @Test
    fun weekSummaryAddsVolumeSetsRepsAndFeedback() {
        val week = CoachSummary.build(CoachPeriod.WEEK, sessions, schedule, now, today)
        assertEquals("2026-03-16", week.getString("from"))
        assertEquals(2, week.getInt("sessions"))
        assertEquals(1845, week.getInt("volumeKg"))
        assertEquals(655, week.getInt("prevVolumeKg"))
        assertEquals(182, week.getInt("volumeDeltaPct"))
        assertEquals(5, week.getInt("totalSets"))
        assertEquals(24, week.getInt("totalReps"))
        assertEquals(105, week.getInt("durationMin"))
        assertEquals(53, week.getInt("avgSessionMin"))
        assertEquals(3, week.getInt("avgSetsPerSession"))
        assertEquals(3, week.getJSONObject("schedule").getInt("plannedDays"))

        val groups = week.getJSONArray("groups")
        assertEquals(2, groups.length())
        assertEquals("Грудь", groups.getJSONObject(0).getString("name"))
        assertEquals(55, groups.getJSONObject(0).getInt("sharePct"))
        assertEquals("Ноги", groups.getJSONObject(1).getString("name"))

        val exercises = week.getJSONArray("exercises")
        assertEquals(2, exercises.length())
        assertEquals(bench, exercises.getJSONObject(0).getString("name"))
        assertEquals(1015, exercises.getJSONObject(0).getInt("volumeKg"))
        assertEquals(70.0, exercises.getJSONObject(0).getJSONObject("bestSet").getDouble("w"), 0.001)
        assertEquals(77, exercises.getJSONObject(0).getJSONObject("bestSet").getInt("oneRm"))

        val records = week.getJSONArray("records")
        assertEquals(2, records.length())
        assertEquals(squat, records.getJSONObject(0).getString("name"))
        assertEquals(121, records.getJSONObject(0).getInt("est1rm"))
        assertEquals(bench, records.getJSONObject(1).getString("name"))

        val feedback = week.getJSONObject("feedback")
        assertEquals(1, feedback.getInt("toFailure"))
        assertEquals(1, feedback.getInt("almostToFailure"))
        assertEquals(0, feedback.getInt("withReserve"))
        assertEquals(4.5, feedback.getDouble("avgSoreness"), 0.001)
        assertEquals(1, feedback.getInt("painMentions"))
    }

    @Test
    fun monthSummaryUsesThirtyDaysAndPreviousWindow() {
        val month = CoachSummary.build(CoachPeriod.MONTH, sessions, schedule, now, today)
        assertEquals("month", month.getString("period"))
        assertEquals("2026-02-16", month.getString("from"))
        assertEquals(3, month.getInt("sessions"))
        assertEquals(2500, month.getInt("volumeKg"))
        assertEquals(1000, month.getInt("prevVolumeKg"))
        assertEquals(150, month.getInt("volumeDeltaPct"))
        assertEquals(7, month.getInt("totalSets"))
        assertEquals(32, month.getInt("totalReps"))
        assertEquals(165, month.getInt("durationMin"))
        assertEquals(13, month.getJSONObject("schedule").getInt("plannedDays"))
    }

    @Test
    fun summaryHasNoNameOrNotes() {
        val week = CoachSummary.build(CoachPeriod.WEEK, sessions, schedule, now, today)
        val text = week.toString()
        assertFalse(text.contains("Ник"))
        assertFalse(text.contains("локоть болит"))
        assertFalse(text.contains("спина"))
        assertFalse(text.contains("незавершённая"))
        assertFalse(text.contains("\"note\""))
        assertFalse(text.contains("user"))
    }

    @Test
    fun emptyPeriodGivesZeroesAndNulls() {
        val empty = CoachSummary.build(CoachPeriod.WEEK, emptyList(), emptyList(), now, today)
        assertEquals(0, empty.getInt("sessions"))
        assertEquals(0, empty.getInt("volumeKg"))
        assertEquals(0, empty.getInt("totalSets"))
        assertEquals(0, empty.getInt("durationMin"))
        assertTrue(empty.isNull("volumeDeltaPct"))
        assertTrue(empty.getJSONObject("feedback").isNull("avgSoreness"))
        assertEquals(0, empty.getJSONArray("exercises").length())
        assertEquals(0, empty.getJSONObject("schedule").getInt("plannedDays"))
        assertTrue(empty.getJSONObject("body").isNull("weightKg"))
        assertEquals(Settings().heightCm, empty.getJSONObject("body").getInt("heightCm"))
    }

    @Test
    fun bodyHasWeightTrendAndProfile() {
        val weights = listOf(
            WeightEntry("w1", "2026-03-10", 84.0),
            WeightEntry("w2", "2026-03-14", 83.2),
            WeightEntry("w3", "2026-03-18", 82.6)
        )
        val settings = Settings(heightCm = 182, age = 18, sex = "m", goalKg = 80.0)
        val month = CoachSummary.build(
            CoachPeriod.MONTH,
            emptyList(),
            emptyList(),
            now,
            today,
            weights,
            settings
        )
        val body = month.getJSONObject("body")
        assertEquals(182, body.getInt("heightCm"))
        assertEquals(18, body.getInt("age"))
        assertEquals("male", body.getString("sex"))
        assertEquals(82.6, body.getDouble("weightKg"), 0.01)
        assertEquals(84.0, body.getDouble("weightStartKg"), 0.01)
        assertEquals(-1.4, body.getDouble("weightDeltaKg"), 0.01)
        assertEquals(80.0, body.getDouble("goalWeightKg"), 0.01)
        assertEquals(3, body.getJSONArray("weightSeries").length())
    }

    @Test
    fun weightSeriesIsCapped() {
        val weights = (1..40).map { day ->
            WeightEntry("w" + day, "2026-02-" + String.format("%02d", (day - 1) % 28 + 1), 80.0 + day * 0.1)
        }
        val month = CoachSummary.build(
            CoachPeriod.MONTH,
            emptyList(),
            emptyList(),
            now,
            today,
            weights,
            Settings()
        )
        assertTrue(month.getJSONObject("body").getJSONArray("weightSeries").length() <= 12)
    }
}
