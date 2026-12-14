package dev.nikk.podhod

import dev.nikk.podhod.data.ActivityEntry
import dev.nikk.podhod.data.BackupFormatException
import dev.nikk.podhod.data.Exercise
import dev.nikk.podhod.data.Feedback
import dev.nikk.podhod.data.JsonBackup
import dev.nikk.podhod.data.ScheduleDay
import dev.nikk.podhod.data.SeedData
import dev.nikk.podhod.data.Settings
import dev.nikk.podhod.data.Template
import dev.nikk.podhod.data.TemplateItem
import dev.nikk.podhod.data.WeightEntry
import dev.nikk.podhod.data.WorkoutItem
import dev.nikk.podhod.data.WorkoutSession
import dev.nikk.podhod.data.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupTest {

    private val exercises = listOf(
        Exercise("ex01", "Жим штанги лёжа", "Грудь", "жим лежа", false),
        Exercise("c1", "Своё упражнение", "Руки", "", true)
    )

    private val session = WorkoutSession(
        id = "s1",
        date = "2026-12-08",
        start = "2026-12-08T10:00:00.000Z",
        end = "2026-12-08T11:00:00.000Z",
        durationMs = 3_600_000L,
        timerAccum = 3_600_000L,
        timerSince = null,
        note = "норм",
        template = "Верх тела",
        items = listOf(
            WorkoutItem(
                pos = 0,
                exId = "ex01",
                name = "Жим штанги лёжа",
                group = "Грудь",
                sets = listOf(
                    WorkoutSet("60", "8", true),
                    WorkoutSet("65", "5", false)
                ),
                feedback = Feedback("almost", 4, false, "локоть"),
                done = true
            )
        )
    )

    private val templates = listOf(
        Template("tpl-upper", "Верх тела", listOf(TemplateItem("ex01", 4)))
    )

    private val schedule = (1..7).map { dow ->
        ScheduleDay(dow, dow == 2, "18:00", "19:30", "Верх тела")
    }

    private val weights = listOf(WeightEntry("w1", "2026-12-08", 79.8))
    private val activities = listOf(
        ActivityEntry("a1", "2026-12-08", "Ходьба", 40, 4200, 3.1, "парк")
    )

    @Test
    fun exportAndImportRoundTrip() {
        val json = JsonBackup.export(
            settings = Settings("Ник", 120, 78.5),
            exercises = exercises,
            sessions = listOf(session),
            templates = templates,
            schedule = schedule,
            weights = weights,
            activities = activities,
            exportedAt = "2026-12-08T12:00:00.000Z"
        )

        assertTrue(json.contains("\"app\": \"Подход\""))
        assertTrue(json.contains("\"version\": \"" + SeedData.APP_VERSION + "\""))
        assertTrue(json.contains("\"exportedAt\": \"2026-12-08T12:00:00.000Z\""))

        val parsed = JsonBackup.parse(json)
        assertEquals(2, parsed.exercises.size)
        assertEquals("c1", parsed.exercises[1].id)
        assertTrue(parsed.exercises[1].custom)
        assertEquals(1, parsed.sessions.size)
        val restored = parsed.sessions[0]
        assertEquals("s1", restored.id)
        assertEquals("2026-12-08", restored.date)
        assertEquals("2026-12-08T11:00:00.000Z", restored.end)
        assertEquals(3_600_000L, restored.durationMs)
        assertEquals("норм", restored.note)
        assertEquals(1, restored.items.size)
        assertEquals("60", restored.items[0].sets[0].w)
        assertEquals("8", restored.items[0].sets[0].r)
        assertTrue(restored.items[0].sets[0].done)
        assertEquals("almost", restored.items[0].feedback?.failure)
        assertEquals(4, restored.items[0].feedback?.soreness)
        assertFalse(restored.items[0].feedback?.pain ?: true)
        assertEquals("локоть", restored.items[0].feedback?.note)
        assertEquals(4, parsed.templates[0].items[0].sets)
        assertEquals(7, parsed.schedule.size)
        assertTrue(parsed.schedule[1].on)
        assertEquals(79.8, parsed.weights[0].kg, 0.001)
        assertEquals(4200, parsed.activities[0].steps)
        assertEquals(3.1, parsed.activities[0].km, 0.001)
        assertEquals(78.5, parsed.settings.goalKg ?: 0.0, 0.001)
        assertEquals(120, parsed.settings.restSec)
        assertEquals("Ник", parsed.settings.name)
    }

    @Test
    fun readsWebBackupFormat() {
        val web = """
            {
              "version": "0.4",
              "exercises": [
                {"id": "abc", "name": "Жим штанги лёжа", "group": "Грудь", "alt": "", "custom": false}
              ],
              "sessions": [
                {
                  "id": "s1",
                  "date": "2026-12-08",
                  "start": "2026-12-08T10:00:00.000Z",
                  "end": null,
                  "durationMs": null,
                  "timerAccum": 0,
                  "timerSince": null,
                  "note": "",
                  "template": "",
                  "items": [
                    {
                      "exId": "abc",
                      "name": "Жим штанги лёжа",
                      "group": "Грудь",
                      "sets": [{"w": "60", "r": "8", "done": true}],
                      "feedback": null,
                      "done": false
                    }
                  ]
                }
              ],
              "templates": [],
              "schedule": [{"dow": 2, "on": true, "from": "18:00", "to": "19:30", "title": ""}],
              "weights": [],
              "activities": [],
              "settings": {"rest": 90, "unit": "kg", "name": "Ник"}
            }
        """.trimIndent()

        val parsed = JsonBackup.parse(web)
        assertEquals(1, parsed.sessions.size)
        assertNull(parsed.sessions[0].end)
        assertEquals("60", parsed.sessions[0].items[0].sets[0].w)
        assertEquals("abc", parsed.sessions[0].items[0].exId)
        assertEquals(90, parsed.settings.restSec)
        assertEquals("Ник", parsed.settings.name)
        assertEquals(7, parsed.schedule.size)
        assertTrue(parsed.schedule[1].on)
        assertFalse(parsed.schedule[0].on)
    }

    @Test
    fun rejectsFileWithoutExercises() {
        val error = assertThrows(BackupFormatException::class.java) {
            JsonBackup.parse("{\"sessions\": []}")
        }
        assertTrue(error.message.orEmpty().contains("exercises"))
    }

    @Test
    fun rejectsBrokenJson() {
        assertThrows(BackupFormatException::class.java) {
            JsonBackup.parse("это не json")
        }
    }

    @Test
    fun rejectsInvalidSessionDate() {
        val raw = """
            {
              "exercises": [{"id": "e1", "name": "Жим", "group": "Грудь"}],
              "sessions": [{"id": "s1", "date": "32.13.2026", "start": "2026-12-08T10:00:00Z"}]
            }
        """.trimIndent()
        val error = assertThrows(BackupFormatException::class.java) {
            JsonBackup.parse(raw)
        }
        assertTrue(error.message.orEmpty().contains("дата"))
    }

    @Test
    fun deduplicatesIdsAndNormalizesGroups() {
        val raw = """
            {
              "exercises": [
                {"id": "same", "name": "Жим", "group": "грудь"},
                {"id": "same", "name": "Тяга", "group": "Неизвестная"}
              ],
              "sessions": []
            }
        """.trimIndent()
        val parsed = JsonBackup.parse(raw)
        assertEquals(2, parsed.exercises.size)
        assertEquals("same", parsed.exercises[0].id)
        assertEquals("same-2", parsed.exercises[1].id)
        assertEquals("Грудь", parsed.exercises[0].group)
        assertEquals("Грудь", parsed.exercises[1].group)
    }
}
