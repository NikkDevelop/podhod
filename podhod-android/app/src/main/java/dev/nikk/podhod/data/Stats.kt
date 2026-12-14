package dev.nikk.podhod.data

import dev.nikk.podhod.util.DAY_SHORT
import dev.nikk.podhod.util.epley
import dev.nikk.podhod.util.epochMillis
import dev.nikk.podhod.util.isoDate
import dev.nikk.podhod.util.parseNum
import dev.nikk.podhod.util.startOfWeek
import dev.nikk.podhod.util.todayIso
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Расчёты для экранов: неделя, рекорды, 1ПМ, объёмы. Без Android-зависимостей. */
object Stats {

    data class WeekDay(val iso: String, val label: String, val volume: Double, val isToday: Boolean)

    data class Week(
        val days: List<WeekDay>,
        val total: Double,
        val count: Int,
        val prevTotal: Double
    ) {
        val deltaPercent: Int?
            get() = if (prevTotal > 0) Math.round((total - prevTotal) / prevTotal * 100.0).toInt() else null
    }

    fun week(sessions: List<WorkoutSession>, today: LocalDate = LocalDate.now()): Week {
        val monday = startOfWeek(today)
        val startMillis = monday.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val prevStartMillis = monday.minusDays(7).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val byDate = HashMap<String, Double>()
        var total = 0.0
        var count = 0
        var prevTotal = 0.0
        for (session in sessions) {
            if (!session.finished) continue
            val volume = session.volume
            byDate[session.date] = (byDate[session.date] ?: 0.0) + volume
            val started = epochMillis(session.start) ?: 0L
            if (started >= startMillis) {
                total += volume
                count++
            } else if (started >= prevStartMillis && started < startMillis) {
                prevTotal += volume
            }
        }
        val todayText = isoDate(today)
        val days = (0..6).map { offset ->
            val date = monday.plusDays(offset.toLong())
            val iso = isoDate(date)
            WeekDay(
                iso = iso,
                label = DAY_SHORT[offset],
                volume = byDate[iso] ?: 0.0,
                isToday = iso == todayText
            )
        }
        return Week(days = days, total = total, count = count, prevTotal = prevTotal)
    }

    data class MonthRecord(
        val name: String,
        val weight: Double,
        val reps: Double,
        val oneRm: Double,
        val date: String
    )

    fun monthRecords(sessions: List<WorkoutSession>, limit: Int = 3, now: Long = System.currentTimeMillis()): List<MonthRecord> {
        val since = now - 30L * 24 * 60 * 60 * 1000
        val best = LinkedHashMap<String, MonthRecord>()
        for (session in sessions) {
            if (!session.finished) continue
            val started = epochMillis(session.start) ?: 0L
            if (started < since) continue
            for (item in session.items) {
                for (set in item.sets) {
                    if (set.weight <= 0) continue
                    val oneRm = epley(set.weight, set.reps)
                    val current = best[item.exId]
                    if (current == null || oneRm > current.oneRm) {
                        best[item.exId] = MonthRecord(item.name, set.weight, set.reps, oneRm, session.date)
                    }
                }
            }
        }
        return best.values.sortedByDescending { it.oneRm }.take(limit)
    }

    data class PersonalRecord(
        val weight: Double,
        val reps: Double,
        val oneRm: Double,
        val date: String
    )

    fun personalRecord(sessions: List<WorkoutSession>, exId: String, exceptSessionId: String? = null): PersonalRecord? {
        var best: PersonalRecord? = null
        for (session in sessions) {
            if (session.id == exceptSessionId) continue
            for (item in session.items) {
                if (item.exId != exId) continue
                for (set in item.sets) {
                    if (set.weight <= 0) continue
                    val oneRm = epley(set.weight, set.reps)
                    if (best == null || oneRm > best.oneRm) {
                        best = PersonalRecord(set.weight, set.reps, oneRm, session.date)
                    }
                }
            }
        }
        return best
    }

    /** Подходы из последней тренировки с этим упражнением: вес и повторы для подстановки. */
    fun lastSetsFor(sessions: List<WorkoutSession>, exId: String, exceptSessionId: String? = null): List<WorkoutSet> {
        val ordered = sessions.sortedByDescending { epochMillis(it.start) ?: 0L }
        for (session in ordered) {
            if (session.id == exceptSessionId) continue
            val item = session.items.lastOrNull { it.exId == exId } ?: continue
            val sets = item.sets.filter { parseNum(it.w) > 0 || parseNum(it.r) > 0 }
            if (sets.isNotEmpty()) return sets
        }
        return emptyList()
    }

    data class ProgressPoint(
        val date: String,
        val weight: Double,
        val reps: Double,
        val oneRm: Double
    )

    fun progressPoints(sessions: List<WorkoutSession>, exId: String): List<ProgressPoint> {
        val points = ArrayList<ProgressPoint>()
        for (session in sessions) {
            val item = session.items.firstOrNull { it.exId == exId } ?: continue
            val best = item.bestWeightSet ?: continue
            points.add(ProgressPoint(session.date, best.weight, best.reps, epley(best.weight, best.reps)))
        }
        return points.sortedBy { it.date }
    }

    data class GroupVolume(val group: String, val volume: Double)

    fun groupVolumes(sessions: List<WorkoutSession>, days: Int = 30, now: Long = System.currentTimeMillis()): List<GroupVolume> {
        val since = now - days.toLong() * 24 * 60 * 60 * 1000
        val totals = LinkedHashMap<String, Double>()
        for (session in sessions) {
            if (!session.finished) continue
            val started = epochMillis(session.start) ?: 0L
            if (started < since) continue
            for (item in session.items) {
                totals[item.group] = (totals[item.group] ?: 0.0) + item.volume
            }
        }
        return totals.map { GroupVolume(it.key, it.value) }.sortedByDescending { it.volume }
    }

    fun weightsSince(weights: List<WeightEntry>, days: Int, today: LocalDate = LocalDate.now()): List<WeightEntry> {
        val from = isoDate(today.minusDays(days.toLong()))
        return weights.filter { it.date >= from }.sortedBy { it.date }
    }

    /** Точки для графика веса за 30 дней, включая цель по весу для пунктира. */
    fun weightDelta(weights: List<WeightEntry>, days: Int = 30, today: LocalDate = LocalDate.now()): Double? {
        val series = weightsSince(weights, days, today)
        if (series.size < 2) return null
        return series.last().kg - series.first().kg
    }

    fun activitiesOn(activities: List<ActivityEntry>, date: String = todayIso()): List<ActivityEntry> =
        activities.filter { it.date == date }

    fun activityRange(activities: List<ActivityEntry>, fromIso: String): List<ActivityEntry> =
        activities.filter { it.date >= fromIso }

    fun daysBetween(fromIso: String, toIso: String): Long {
        val from = try { LocalDate.parse(fromIso) } catch (e: Exception) { return 0L }
        val to = try { LocalDate.parse(toIso) } catch (e: Exception) { return 0L }
        return ChronoUnit.DAYS.between(from, to)
    }

    fun instantDay(iso: String): String =
        Instant.ofEpochMilli(epochMillis(iso) ?: 0L).atZone(ZoneId.systemDefault()).toLocalDate().toString()
}
