package dev.nikk.podhod.data

import dev.nikk.podhod.util.epochMillis
import dev.nikk.podhod.util.newId
import dev.nikk.podhod.util.parseIsoDate
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

class BackupFormatException(message: String) : Exception(message)

data class ParsedBackup(
    val exercises: List<Exercise>,
    val sessions: List<WorkoutSession>,
    val templates: List<Template>,
    val schedule: List<ScheduleDay>,
    val weights: List<WeightEntry>,
    val activities: List<ActivityEntry>,
    val settings: Settings
)

/**
 * Экспорт и импорт JSON в формате `podhod.v1`.
 * Структура совпадает с веб-бэкапом, поэтому файлы читаются в обе стороны.
 */
object JsonBackup {

    fun export(
        settings: Settings,
        exercises: List<Exercise>,
        sessions: List<WorkoutSession>,
        templates: List<Template>,
        schedule: List<ScheduleDay>,
        weights: List<WeightEntry>,
        activities: List<ActivityEntry>,
        exportedAt: String
    ): String {
        val root = JSONObject()
        root.put("app", "Подход")
        root.put("version", SeedData.APP_VERSION)
        root.put("exportedAt", exportedAt)
        root.put("exercises", JSONArray().apply {
            exercises.forEach { exercise ->
                put(JSONObject().apply {
                    put("id", exercise.id)
                    put("name", exercise.name)
                    put("group", exercise.group)
                    put("alt", exercise.alt)
                    put("custom", exercise.custom)
                })
            }
        })
        root.put("sessions", JSONArray().apply {
            sessions.forEach { session ->
                put(JSONObject().apply {
                    put("id", session.id)
                    put("date", session.date)
                    put("start", session.start)
                    put("end", session.end ?: JSONObject.NULL)
                    put("durationMs", session.durationMs ?: JSONObject.NULL)
                    put("timerAccum", session.timerAccum)
                    put("timerSince", session.timerSince ?: JSONObject.NULL)
                    put("note", session.note)
                    put("template", session.template)
                    put("items", JSONArray().apply {
                        session.items.forEach { item ->
                            put(JSONObject().apply {
                                put("exId", item.exId)
                                put("name", item.name)
                                put("group", item.group)
                                put("done", item.done)
                                put("sets", JSONArray().apply {
                                    item.sets.forEach { set ->
                                        put(JSONObject().apply {
                                            put("w", set.w)
                                            put("r", set.r)
                                            put("done", set.done)
                                        })
                                    }
                                })
                                val feedback = item.feedback
                                if (feedback != null) {
                                    put("feedback", JSONObject().apply {
                                        put("failure", feedback.failure)
                                        put("soreness", feedback.soreness)
                                        put("pain", feedback.pain)
                                        put("note", feedback.note)
                                    })
                                } else {
                                    put("feedback", JSONObject.NULL)
                                }
                            })
                        }
                    })
                })
            }
        })
        root.put("templates", JSONArray().apply {
            templates.forEach { template ->
                put(JSONObject().apply {
                    put("id", template.id)
                    put("name", template.name)
                    put("items", JSONArray().apply {
                        template.items.forEach { item ->
                            put(JSONObject().apply {
                                put("exId", item.exId)
                                put("sets", item.sets)
                            })
                        }
                    })
                })
            }
        })
        root.put("schedule", JSONArray().apply {
            schedule.sortedBy { it.dow }.forEach { day ->
                put(JSONObject().apply {
                    put("dow", day.dow)
                    put("on", day.on)
                    put("from", day.from)
                    put("to", day.to)
                    put("title", day.title)
                })
            }
        })
        root.put("weights", JSONArray().apply {
            weights.sortedBy { it.date }.forEach { entry ->
                put(JSONObject().apply {
                    put("id", entry.id)
                    put("date", entry.date)
                    put("kg", entry.kg)
                })
            }
        })
        root.put("activities", JSONArray().apply {
            activities.forEach { entry ->
                put(JSONObject().apply {
                    put("id", entry.id)
                    put("date", entry.date)
                    put("kind", entry.kind)
                    put("minutes", entry.minutes)
                    put("steps", entry.steps)
                    put("km", entry.km)
                    put("note", entry.note)
                })
            }
        })
        root.put("settings", JSONObject().apply {
            put("name", settings.name)
            put("rest", settings.restSec)
            put("goal", settings.goalKg ?: JSONObject.NULL)
            put("unit", "kg")
            put("heightCm", settings.heightCm)
            put("age", settings.age)
            put("sex", settings.sex)
            put("stepsBackground", settings.stepsBackground)
        })
        return root.toString(2)
    }

    fun parse(text: String): ParsedBackup {
        val raw = text.trim().removePrefix("\uFEFF")
        if (raw.isEmpty()) throw BackupFormatException("Файл пустой")
        val root = try {
            JSONObject(raw)
        } catch (e: JSONException) {
            throw BackupFormatException("Не удалось прочитать JSON: ${e.message ?: "неверный формат"}")
        }

        if (!root.has("exercises") || root.isNull("exercises")) {
            throw BackupFormatException("В файле нет списка упражнений (exercises)")
        }
        val exercisesArray = root.optJSONArray("exercises")
            ?: throw BackupFormatException("Поле exercises должно быть массивом")
        val usedExerciseIds = HashSet<String>()
        val exercises = ArrayList<Exercise>()
        for (index in 0 until exercisesArray.length()) {
            val obj = exercisesArray.optJSONObject(index) ?: continue
            val name = text(obj, "name").trim()
            if (name.isBlank()) continue
            val id = uniqueId(text(obj, "id"), usedExerciseIds)
            exercises.add(
                Exercise(
                    id = id,
                    name = name.take(80),
                    group = Groups.normalize(text(obj, "group")),
                    alt = text(obj, "alt").take(120),
                    custom = obj.optBoolean("custom", false)
                )
            )
        }
        if (exercises.isEmpty()) throw BackupFormatException("В файле нет ни одного корректного упражнения")
        val exerciseById = exercises.associateBy { it.id }
        val exerciseByName = exercises.associateBy { it.name.lowercase() }

        val usedSessionIds = HashSet<String>()
        val sessions = ArrayList<WorkoutSession>()
        val sessionsArray = root.optJSONArray("sessions") ?: JSONArray()
        for (index in 0 until sessionsArray.length()) {
            val obj = sessionsArray.optJSONObject(index) ?: continue
            val date = text(obj, "date").take(10)
            val parsedDate = parseIsoDate(date)
                ?: throw BackupFormatException("Неверная дата тренировки: \"$date\"")
            val start = text(obj, "start").ifBlank { parsedDate.toString() + "T00:00:00Z" }
            if (epochMillis(start) == null) {
                throw BackupFormatException("Неверное время старта тренировки: \"$start\"")
            }
            val end = text(obj, "end").ifBlank { null }
            if (end != null && epochMillis(end) == null) {
                throw BackupFormatException("Неверное время окончания тренировки: \"$end\"")
            }
            val sessionId = uniqueId(text(obj, "id"), usedSessionIds)
            val items = ArrayList<WorkoutItem>()
            val itemsArray = obj.optJSONArray("items") ?: JSONArray()
            for (itemIndex in 0 until itemsArray.length()) {
                val itemObj = itemsArray.optJSONObject(itemIndex) ?: continue
                val exId = text(itemObj, "exId").ifBlank { text(itemObj, "exerciseId") }
                val itemName = text(itemObj, "name").ifBlank {
                    exerciseById[exId]?.name ?: exerciseByName[text(itemObj, "name").lowercase()]?.name ?: ""
                }
                if (itemName.isBlank()) continue
                val group = Groups.normalize(
                    text(itemObj, "group").ifBlank { exerciseById[exId]?.group ?: "" }
                )
                val sets = ArrayList<WorkoutSet>()
                val setsArray = itemObj.optJSONArray("sets") ?: JSONArray()
                for (setIndex in 0 until setsArray.length()) {
                    val setObj = setsArray.optJSONObject(setIndex) ?: continue
                    val weight = text(setObj, "w").ifBlank { text(setObj, "weightKg") }
                    val reps = text(setObj, "r").ifBlank { text(setObj, "reps") }
                    sets.add(
                        WorkoutSet(
                            w = weight.take(10),
                            r = reps.take(10),
                            done = setObj.optBoolean("done", false)
                        )
                    )
                }
                val feedbackObj = itemObj.optJSONObject("feedback")
                val feedback = if (feedbackObj != null) {
                    val failureRaw = text(feedbackObj, "failure").lowercase()
                    val failure = when (failureRaw) {
                        "yes", "true", "1" -> "yes"
                        "almost" -> "almost"
                        "no", "false", "0", "" -> "no"
                        else -> "no"
                    }
                    Feedback(
                        failure = failure,
                        soreness = number(feedbackObj, "soreness")?.toInt()?.coerceIn(1, 5) ?: 3,
                        pain = feedbackObj.optBoolean("pain", false),
                        note = text(feedbackObj, "note").take(200)
                    )
                } else {
                    null
                }
                val resolvedExId = exId.ifBlank {
                    exerciseByName[itemName.lowercase()]?.id ?: ""
                }
                items.add(
                    WorkoutItem(
                        pos = items.size,
                        exId = resolvedExId,
                        name = itemName.take(80),
                        group = group,
                        sets = sets,
                        feedback = feedback,
                        done = itemObj.optBoolean("done", false)
                    )
                )
            }
            sessions.add(
                WorkoutSession(
                    id = sessionId,
                    date = parsedDate.toString(),
                    start = start,
                    end = end,
                    durationMs = number(obj, "durationMs")?.toLong(),
                    timerAccum = (number(obj, "timerAccum")?.toLong() ?: 0L).coerceAtLeast(0L),
                    timerSince = number(obj, "timerSince")?.toLong(),
                    note = text(obj, "note").take(500),
                    template = text(obj, "template").take(80),
                    items = items
                )
            )
        }

        val usedTemplateIds = HashSet<String>()
        val templates = ArrayList<Template>()
        val templatesArray = root.optJSONArray("templates") ?: JSONArray()
        for (index in 0 until templatesArray.length()) {
            val obj = templatesArray.optJSONObject(index) ?: continue
            val name = text(obj, "name").trim()
            if (name.isBlank()) continue
            val templateId = uniqueId(text(obj, "id"), usedTemplateIds)
            val items = ArrayList<TemplateItem>()
            val itemsArray = obj.optJSONArray("items") ?: JSONArray()
            for (itemIndex in 0 until itemsArray.length()) {
                val itemObj = itemsArray.optJSONObject(itemIndex) ?: continue
                val exId = text(itemObj, "exId").ifBlank { text(itemObj, "exerciseId") }
                if (exId.isBlank()) continue
                val count = (number(itemObj, "sets") ?: number(itemObj, "setCount") ?: 3.0)
                    .toInt().coerceIn(1, 20)
                items.add(TemplateItem(exId = exId, sets = count))
            }
            templates.add(Template(id = templateId, name = name.take(80), items = items))
        }

        val scheduleByDow = HashMap<Int, ScheduleDay>()
        val scheduleArray = root.optJSONArray("schedule") ?: JSONArray()
        for (index in 0 until scheduleArray.length()) {
            val obj = scheduleArray.optJSONObject(index) ?: continue
            val dow = (number(obj, "dow")?.toInt() ?: 0).coerceIn(0, 7)
            if (dow !in 1..7) continue
            val from = normalizeTime(text(obj, "from"), "18:00")
            val to = normalizeTime(text(obj, "to"), "19:30")
            scheduleByDow[dow] = ScheduleDay(
                dow = dow,
                on = obj.optBoolean("on", false),
                from = from,
                to = to,
                title = text(obj, "title").take(40)
            )
        }
        val schedule = (1..7).map { dow ->
            scheduleByDow[dow] ?: ScheduleDay(dow, false, "18:00", "19:30", "")
        }

        val usedWeightIds = HashSet<String>()
        val weightsByDate = LinkedHashMap<String, WeightEntry>()
        val weightsArray = root.optJSONArray("weights") ?: JSONArray()
        for (index in 0 until weightsArray.length()) {
            val obj = weightsArray.optJSONObject(index) ?: continue
            val date = parseIsoDate(text(obj, "date")) ?: continue
            val kg = number(obj, "kg") ?: continue
            if (!kg.isFinite() || kg <= 0) continue
            val entry = WeightEntry(
                id = uniqueId(text(obj, "id"), usedWeightIds),
                date = date.toString(),
                kg = Math.round(kg * 10.0) / 10.0
            )
            weightsByDate[entry.date] = entry
        }
        val weights = weightsByDate.values.toList()

        val usedActivityIds = HashSet<String>()
        val activities = ArrayList<ActivityEntry>()
        val activitiesArray = root.optJSONArray("activities") ?: JSONArray()
        for (index in 0 until activitiesArray.length()) {
            val obj = activitiesArray.optJSONObject(index) ?: continue
            val date = parseIsoDate(text(obj, "date")) ?: continue
            val minutes = (number(obj, "minutes")?.toInt() ?: 0).coerceIn(0, 600)
            val steps = (number(obj, "steps")?.toInt() ?: 0).coerceIn(0, 100000)
            val kmRaw = number(obj, "km") ?: 0.0
            val km = if (kmRaw.isFinite()) kmRaw.coerceIn(0.0, 200.0) else 0.0
            if (minutes == 0 && steps == 0 && km <= 0.0) continue
            activities.add(
                ActivityEntry(
                    id = uniqueId(text(obj, "id"), usedActivityIds),
                    date = date.toString(),
                    kind = text(obj, "kind").ifBlank { "Другое" }.take(40),
                    minutes = minutes,
                    steps = steps,
                    km = km,
                    note = text(obj, "note").take(120)
                )
            )
        }

        val settingsObj = root.optJSONObject("settings")
        val name = settingsObj?.let { text(it, "name") } ?: ""
        val rest = settingsObj?.let { number(it, "rest")?.toInt() } ?: 120
        val goalRaw = settingsObj?.let { number(it, "goal") ?: number(it, "goalKg") }
        val goal = goalRaw?.takeIf { it.isFinite() && it > 0 }
        val height = settingsObj?.let { number(it, "heightCm")?.toInt() } ?: SettingsStore.DEFAULT_HEIGHT
        val age = settingsObj?.let { number(it, "age")?.toInt() } ?: SettingsStore.DEFAULT_AGE
        val sex = if (settingsObj?.let { text(it, "sex") } == "f") "f" else "m"
        val stepsBackground = settingsObj?.optBoolean("stepsBackground", true) ?: true
        val settings = Settings(
            name = name.take(40),
            restSec = rest.coerceIn(30, 600),
            goalKg = goal,
            heightCm = height.coerceIn(100, 250),
            age = age.coerceIn(10, 100),
            sex = sex,
            stepsBackground = stepsBackground
        )

        return ParsedBackup(
            exercises = exercises,
            sessions = sessions,
            templates = templates,
            schedule = schedule,
            weights = weights,
            activities = activities,
            settings = settings
        )
    }

    /* ------------------------------ Вспомогательное ------------------------------ */

    private fun text(obj: JSONObject, key: String): String {
        val value = obj.opt(key) ?: return ""
        if (value == JSONObject.NULL) return ""
        return value.toString()
    }

    private fun number(obj: JSONObject, key: String): Double? {
        if (!obj.has(key) || obj.isNull(key)) return null
        val value = obj.opt(key) ?: return null
        val result = when (value) {
            is Number -> value.toDouble()
            is String -> value.replace(',', '.').toDoubleOrNull()
            else -> null
        }
        return result?.takeIf { it.isFinite() }
    }

    private fun uniqueId(raw: String, used: MutableSet<String>): String {
        val base = raw.trim().takeIf { it.isNotBlank() } ?: newId()
        var candidate = base
        var counter = 2
        while (used.contains(candidate)) {
            candidate = "$base-$counter"
            counter++
        }
        used.add(candidate)
        return candidate
    }

    private fun normalizeTime(raw: String, fallback: String): String {
        val text = raw.trim()
        val parts = text.split(":")
        if (parts.size >= 2) {
            val hour = parts[0].toIntOrNull()
            val minute = parts[1].toIntOrNull()
            if (hour != null && minute != null && hour in 0..23 && minute in 0..59) {
                return hour.toString().padStart(2, '0') + ":" + minute.toString().padStart(2, '0')
            }
        }
        return fallback
    }
}
