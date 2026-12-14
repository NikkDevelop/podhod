package dev.nikk.podhod.data

import dev.nikk.podhod.util.epley
import dev.nikk.podhod.util.epochMillis
import dev.nikk.podhod.util.isoDate
import dev.nikk.podhod.util.parseNum
import dev.nikk.podhod.util.startOfWeek
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Сводка для тренера за период. Внутри только числа и названия упражнений:
 * имени пользователя, заметок и прочих свободных текстов здесь нет.
 */
object CoachSummary {

    private const val HOUR_MS = 3_600_000L
    private const val DAY_MS = 86_400_000L
    private const val THIRTY_DAYS_MS = 30L * DAY_MS

    private data class BestSet(val weight: Double, val reps: Double, val oneRm: Double)

    private class ExerciseStat(
        val name: String,
        val group: String,
        var sessions: Int = 0,
        var volume: Double = 0.0,
        var best: BestSet? = null
    )

    fun build(
        period: CoachPeriod,
        sessions: List<WorkoutSession>,
        schedule: List<ScheduleDay>,
        now: Long = System.currentTimeMillis(),
        today: LocalDate = LocalDate.now(),
        weights: List<WeightEntry> = emptyList(),
        settings: Settings = Settings()
    ): JSONObject {
        val zone = ZoneId.systemDefault()
        val fromMillis = when (period) {
            CoachPeriod.DAY -> today.atStartOfDay(zone).toInstant().toEpochMilli()
            CoachPeriod.WEEK -> startOfWeek(today).atStartOfDay(zone).toInstant().toEpochMilli()
            CoachPeriod.MONTH -> now - THIRTY_DAYS_MS
        }
        val untilMillis = now + DAY_MS
        val span = (now - fromMillis).coerceAtLeast(HOUR_MS)
        val prevFromMillis = fromMillis - span

        val finished = sessions.filter { it.finished }
        val current = finished.filter {
            val time = epochMillis(it.start) ?: 0L
            time in fromMillis until untilMillis
        }
        val previous = finished.filter {
            val time = epochMillis(it.start) ?: 0L
            time in prevFromMillis until fromMillis
        }

        val volume = current.sumOf { it.volume }
        val prevVolume = previous.sumOf { it.volume }

        var totalSets = 0
        var totalReps = 0.0
        var durationMillis = 0L
        var failureYes = 0
        var failureAlmost = 0
        var failureNo = 0
        var sorenessSum = 0.0
        var sorenessCount = 0
        var painMentions = 0

        val groupVolume = LinkedHashMap<String, Double>()
        val exerciseStats = LinkedHashMap<String, ExerciseStat>()

        for (session in current) {
            durationMillis += session.elapsedMs(now)
            for (item in session.items) {
                groupVolume[item.group] = (groupVolume[item.group] ?: 0.0) + item.volume
                val key = item.exId.ifBlank { item.name }
                val stat = exerciseStats.getOrPut(key) { ExerciseStat(item.name, item.group) }
                stat.sessions += 1
                stat.volume += item.volume
                for (set in item.sets) {
                    val weight = parseNum(set.w)
                    val reps = parseNum(set.r)
                    if (weight > 0.0 || reps > 0.0) totalSets += 1
                    totalReps += reps
                    if (weight > 0.0) {
                        val oneRm = epley(weight, reps)
                        val best = stat.best
                        if (best == null || oneRm > best.oneRm) {
                            stat.best = BestSet(weight, reps, oneRm)
                        }
                    }
                }
                val feedback = item.feedback
                if (feedback != null) {
                    when (feedback.failure) {
                        "yes" -> failureYes += 1
                        "almost" -> failureAlmost += 1
                        else -> failureNo += 1
                    }
                    sorenessSum += feedback.soreness.coerceIn(1, 5)
                    sorenessCount += 1
                    if (feedback.pain) painMentions += 1
                }
            }
        }

        val groupsJson = JSONArray()
        groupVolume.entries.sortedByDescending { it.value }.forEach { (name, value) ->
            groupsJson.put(
                JSONObject()
                    .put("name", name)
                    .put("volumeKg", Math.round(value))
                    .put("sharePct", if (volume > 0) Math.round(value / volume * 100.0) else 0)
            )
        }

        val exercisesJson = JSONArray()
        exerciseStats.values
            .sortedByDescending { it.volume }
            .take(6)
            .forEach { stat ->
                val bestJson = stat.best?.let { best ->
                    JSONObject()
                        .put("w", round1(best.weight))
                        .put("r", round1(best.reps))
                        .put("oneRm", Math.round(best.oneRm))
                } ?: JSONObject.NULL
                exercisesJson.put(
                    JSONObject()
                        .put("name", stat.name)
                        .put("group", stat.group)
                        .put("sessions", stat.sessions)
                        .put("volumeKg", Math.round(stat.volume))
                        .put("bestSet", bestJson)
                )
            }

        val recordsJson = JSONArray()
        exerciseStats.values
            .filter { it.best != null }
            .sortedByDescending { it.best?.oneRm ?: 0.0 }
            .take(3)
            .forEach { stat ->
                val best = stat.best ?: return@forEach
                recordsJson.put(
                    JSONObject()
                        .put("name", stat.name)
                        .put("weightKg", round1(best.weight))
                        .put("reps", round1(best.reps))
                        .put("est1rm", Math.round(best.oneRm))
                )
            }

        val feedbackJson = JSONObject()
            .put("toFailure", failureYes)
            .put("almostToFailure", failureAlmost)
            .put("withReserve", failureNo)
            .put(
                "avgSoreness",
                if (sorenessCount > 0) round1(sorenessSum / sorenessCount) else JSONObject.NULL
            )
            .put("painMentions", painMentions)

        val activeDays = schedule.count { it.on }
        val plannedDays = when (period) {
            CoachPeriod.DAY -> if (schedule.any { it.on && it.dow == today.dayOfWeek.value }) 1 else 0
            CoachPeriod.WEEK -> activeDays
            CoachPeriod.MONTH -> Math.round(activeDays * 30.0 / 7.0).toInt()
        }

        val bodyJson = bodyJson(fromMillis, today, zone, weights, settings)

        val durationMin = Math.round(durationMillis / 60000.0)
        val avgSessionMin = if (current.isNotEmpty()) {
            Math.round(durationMin.toDouble() / current.size)
        } else {
            0
        }
        val avgSets = if (current.isNotEmpty()) {
            Math.round(totalSets.toDouble() / current.size)
        } else {
            0
        }

        return JSONObject()
            .put("period", period.id)
            .put("from", localDateText(fromMillis, zone))
            .put("to", isoDate(today))
            .put("sessions", current.size)
            .put("volumeKg", Math.round(volume))
            .put("prevVolumeKg", Math.round(prevVolume))
            .put(
                "volumeDeltaPct",
                if (prevVolume > 0) Math.round((volume - prevVolume) / prevVolume * 100.0) else JSONObject.NULL
            )
            .put("totalSets", totalSets)
            .put("totalReps", Math.round(totalReps))
            .put("durationMin", durationMin)
            .put("avgSessionMin", avgSessionMin)
            .put("avgSetsPerSession", avgSets)
            .put("groups", groupsJson)
            .put("exercises", exercisesJson)
            .put("records", recordsJson)
            .put("feedback", feedbackJson)
            .put(
                "schedule",
                JSONObject()
                    .put("plannedDays", plannedDays)
                    .put("doneSessions", current.size)
            )
            .put("body", bodyJson)
    }

    /**
     * Вес и профиль: последнее измерение, изменение за период, цель и точки графика.
     * Даты сравниваются строками ISO, поэтому формат дат в базе должен оставаться ISO.
     */
    private fun bodyJson(
        fromMillis: Long,
        today: LocalDate,
        zone: ZoneId,
        weights: List<WeightEntry>,
        settings: Settings
    ): JSONObject {
        val fromDate = Instant.ofEpochMilli(fromMillis).atZone(zone).toLocalDate()
        val sorted = weights.mapNotNull { entry ->
            val date = runCatching { LocalDate.parse(entry.date) }.getOrNull() ?: return@mapNotNull null
            if (entry.kg <= 0.0) null else date to entry.kg
        }.filter { !it.first.isAfter(today) }.sortedBy { it.first }

        val latest = sorted.lastOrNull()
        val start = sorted.lastOrNull { it.first.isBefore(fromDate) }
            ?: sorted.firstOrNull { !it.first.isBefore(fromDate) }
        val delta = if (latest != null && start != null && latest.first != start.first) {
            round1(latest.second - start.second)
        } else {
            null
        }

        val inPeriod = sorted.filter { !it.first.isBefore(fromDate) }
        val series = JSONArray()
        sample(inPeriod, 12).forEach { (date, kg) ->
            series.put(JSONObject().put("date", date.toString()).put("kg", round1(kg)))
        }

        return JSONObject()
            .put("heightCm", if (settings.heightCm in 100..250) settings.heightCm else JSONObject.NULL)
            .put("age", if (settings.age in 10..100) settings.age else JSONObject.NULL)
            .put(
                "sex",
                when (settings.sex) {
                    "m" -> "male"
                    "f" -> "female"
                    else -> JSONObject.NULL
                }
            )
            .put("weightKg", latest?.let { round1(it.second) } ?: JSONObject.NULL)
            .put("weightStartKg", start?.let { round1(it.second) } ?: JSONObject.NULL)
            .put("weightDeltaKg", delta ?: JSONObject.NULL)
            .put("goalWeightKg", settings.goalKg ?: JSONObject.NULL)
            .put("weightSeries", series)
    }

    private fun sample(points: List<Pair<LocalDate, Double>>, limit: Int): List<Pair<LocalDate, Double>> {
        if (points.size <= limit) return points
        val step = (points.size - 1).toDouble() / (limit - 1)
        return (0 until limit).map { i -> points[Math.round(i * step).toInt().coerceIn(0, points.size - 1)] }.distinct()
    }

    private fun localDateText(millis: Long, zone: ZoneId): String =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().toString()

    private fun round1(value: Double): Double = Math.round(value * 10.0) / 10.0
}
