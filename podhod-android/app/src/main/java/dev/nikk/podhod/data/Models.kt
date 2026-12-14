package dev.nikk.podhod.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import dev.nikk.podhod.util.epochMillis
import dev.nikk.podhod.util.parseNum

/* ============================ Таблицы Room ============================ */

@Entity(tableName = "exercises")
data class ExerciseEntity(
    @PrimaryKey val id: String,
    val name: String,
    @ColumnInfo(name = "grp") val group: String,
    val alt: String,
    val custom: Boolean
)

@Entity(tableName = "sessions", indices = [Index(value = ["date"])])
data class SessionEntity(
    @PrimaryKey val id: String,
    val date: String,
    @ColumnInfo(name = "started_at") val startedAt: String,
    @ColumnInfo(name = "ended_at") val endedAt: String?,
    @ColumnInfo(name = "duration_ms") val durationMs: Long?,
    @ColumnInfo(name = "timer_accum") val timerAccum: Long,
    @ColumnInfo(name = "timer_since") val timerSince: Long?,
    val note: String,
    val template: String
)

@Entity(tableName = "session_items", primaryKeys = ["session_id", "pos"])
data class SessionItemEntity(
    @ColumnInfo(name = "session_id") val sessionId: String,
    val pos: Int,
    @ColumnInfo(name = "ex_id") val exId: String,
    val name: String,
    @ColumnInfo(name = "grp") val group: String,
    val done: Boolean,
    @ColumnInfo(name = "fb_failure") val fbFailure: String?,
    @ColumnInfo(name = "fb_soreness") val fbSoreness: Int?,
    @ColumnInfo(name = "fb_pain") val fbPain: Boolean?,
    @ColumnInfo(name = "fb_note") val fbNote: String?
)

@Entity(tableName = "item_sets", primaryKeys = ["session_id", "item_pos", "pos"])
data class SetEntity(
    @ColumnInfo(name = "session_id") val sessionId: String,
    @ColumnInfo(name = "item_pos") val itemPos: Int,
    val pos: Int,
    val w: String,
    val r: String,
    val done: Boolean
)

@Entity(tableName = "templates")
data class TemplateEntity(
    @PrimaryKey val id: String,
    val name: String,
    val pos: Int
)

@Entity(tableName = "template_items", primaryKeys = ["template_id", "pos"])
data class TemplateItemEntity(
    @ColumnInfo(name = "template_id") val templateId: String,
    val pos: Int,
    @ColumnInfo(name = "ex_id") val exId: String,
    @ColumnInfo(name = "set_count") val setCount: Int
)

@Entity(tableName = "schedule")
data class ScheduleEntity(
    @PrimaryKey val dow: Int,
    val enabled: Boolean,
    @ColumnInfo(name = "from_time") val fromTime: String,
    @ColumnInfo(name = "to_time") val toTime: String,
    val title: String
)

@Entity(tableName = "weights")
data class WeightEntity(
    @PrimaryKey val id: String,
    val date: String,
    val kg: Double
)

@Entity(tableName = "activities")
data class ActivityEntity(
    @PrimaryKey val id: String,
    val date: String,
    val kind: String,
    val minutes: Int,
    val steps: Int,
    val km: Double,
    val note: String
)

/** Итог шагов за календарный день. Одна строка на дату, поэтому история не растёт от каждого шага. */
@Entity(tableName = "step_days")
data class StepDayEntity(
    @PrimaryKey val date: String,
    val steps: Int,
    @ColumnInfo(name = "updated_at") val updatedAt: Long
)

/* ============================ Модели экранов ============================ */

data class Exercise(
    val id: String,
    val name: String,
    val group: String,
    val alt: String,
    val custom: Boolean
)

data class WorkoutSet(
    val w: String = "",
    val r: String = "",
    val done: Boolean = false
) {
    val weight: Double get() = parseNum(w)
    val reps: Double get() = parseNum(r)
    val volume: Double get() = weight * reps
    val oneRepMax: Double get() = dev.nikk.podhod.util.epley(weight, reps)
}

data class Feedback(
    val failure: String = "no",
    val soreness: Int = 3,
    val pain: Boolean = false,
    val note: String = ""
) {
    val failureText: String
        get() = when (failure) {
            "yes" -> "до отказа"
            "almost" -> "почти"
            else -> "с запасом"
        }
}

data class WorkoutItem(
    val pos: Int,
    val exId: String,
    val name: String,
    val group: String,
    val sets: List<WorkoutSet> = emptyList(),
    val feedback: Feedback? = null,
    val done: Boolean = false
) {
    val volume: Double get() = sets.sumOf { it.volume }

    val bestWeightSet: WorkoutSet? get() = sets.filter { it.weight > 0 }.maxByOrNull { it.weight }

    val setsDone: Int get() = sets.count { it.done }
}

data class WorkoutSession(
    val id: String,
    val date: String,
    val start: String,
    val end: String? = null,
    val durationMs: Long? = null,
    val timerAccum: Long = 0L,
    val timerSince: Long? = null,
    val note: String = "",
    val template: String = "",
    val items: List<WorkoutItem> = emptyList()
) {
    val finished: Boolean get() = end != null
    val volume: Double get() = items.sumOf { it.volume }
    val setsDone: Int get() = items.sumOf { it.setsDone }
    val timerRunning: Boolean get() = timerSince != null

    fun elapsedMs(now: Long): Long {
        if (finished) {
            durationMs?.let { return it.coerceAtLeast(0) }
            val from = epochMillis(start)
            val to = epochMillis(end)
            if (from != null && to != null) return (to - from).coerceAtLeast(0)
            return timerAccum.coerceAtLeast(0)
        }
        val runningPart = timerSince?.let { (now - it).coerceAtLeast(0) } ?: 0L
        return timerAccum.coerceAtLeast(0) + runningPart
    }
}

data class TemplateItem(val exId: String, val sets: Int)

data class Template(val id: String, val name: String, val items: List<TemplateItem>)

data class ScheduleDay(
    val dow: Int,
    val on: Boolean,
    val from: String,
    val to: String,
    val title: String
)

data class WeightEntry(val id: String, val date: String, val kg: Double)

val ACTIVITY_KINDS = listOf("Ходьба", "Бег", "Велосипед", "Плавание", "Другое")

const val STEPS_ACTIVITY_NOTE = "с шагомера"

data class ActivityEntry(
    val id: String,
    val date: String,
    val kind: String,
    val minutes: Int,
    val steps: Int,
    val km: Double,
    val note: String
)

data class StepDay(val date: String, val steps: Int)

data class Settings(
    val name: String = "",
    val restSec: Int = 120,
    val goalKg: Double? = null,
    val heightCm: Int = 170,
    val age: Int = 25,
    val sex: String = "m",
    val stepsBackground: Boolean = true
)

data class DataBundle(
    val exercises: List<Exercise> = emptyList(),
    val sessions: List<WorkoutSession> = emptyList(),
    val templates: List<Template> = emptyList(),
    val schedule: List<ScheduleDay> = emptyList(),
    val weights: List<WeightEntry> = emptyList(),
    val activities: List<ActivityEntry> = emptyList(),
    val ready: Boolean = false
) {
    val finishedSessions: List<WorkoutSession> get() = sessions.filter { it.finished }

    fun lastFinished(): WorkoutSession? =
        finishedSessions.maxByOrNull { epochMillis(it.start) ?: 0L }

    fun exerciseById(id: String): Exercise? = exercises.firstOrNull { it.id == id }

    fun sessionById(id: String): WorkoutSession? = sessions.firstOrNull { it.id == id }

    fun templateById(id: String): Template? = templates.firstOrNull { it.id == id }

    fun activeSession(): WorkoutSession? = sessions.filter { !it.finished }.maxByOrNull { epochMillis(it.start) ?: 0L }

    fun scheduleFor(dow: Int): ScheduleDay? = schedule.firstOrNull { it.dow == dow && it.on }

    fun nextPlanned(dow: Int): ScheduleDay? {
        for (step in 1..7) {
            val target = ((dow - 1 + step) % 7) + 1
            val day = schedule.firstOrNull { it.on && it.dow == target }
            if (day != null) return day
        }
        return null
    }

    fun weightsSorted(): List<WeightEntry> = weights.sortedBy { it.date }

    fun activitiesByDateDesc(): List<ActivityEntry> = activities.sortedWith(
        compareByDescending<ActivityEntry> { it.date }.thenByDescending { it.id }
    )
}
