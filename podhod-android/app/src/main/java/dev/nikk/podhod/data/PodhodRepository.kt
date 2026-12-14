package dev.nikk.podhod.data

import dev.nikk.podhod.util.epochMillis
import dev.nikk.podhod.util.epley
import dev.nikk.podhod.util.isoNow
import dev.nikk.podhod.util.newId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/** Единая точка доступа к данным: Room плюс преобразования в модели экранов. */
class PodhodRepository(private val dao: PodhodDao) {

    private data class ExercisePart(
        val exercises: List<ExerciseEntity>,
        val templates: List<TemplateEntity>,
        val templateItems: List<TemplateItemEntity>
    )

    private data class SessionPart(
        val sessions: List<SessionEntity>,
        val items: List<SessionItemEntity>,
        val sets: List<SetEntity>
    )

    private data class MetaPart(
        val schedule: List<ScheduleEntity>,
        val weights: List<WeightEntity>,
        val activities: List<ActivityEntity>
    )

    val bundle: Flow<DataBundle> = combine(
        combine(dao.exercises(), dao.templates(), dao.templateItems()) { exercises, templates, templateItems ->
            ExercisePart(exercises, templates, templateItems)
        },
        combine(dao.sessions(), dao.items(), dao.sets()) { sessions, items, sets ->
            SessionPart(sessions, items, sets)
        },
        combine(dao.schedule(), dao.weights(), dao.activities()) { schedule, weights, activities ->
            MetaPart(schedule, weights, activities)
        }
    ) { exPart, sePart, metaPart ->
        DataBundle(
            exercises = exPart.exercises.map { it.toDomain() },
            sessions = toDomainSessions(sePart.sessions, sePart.items, sePart.sets),
            templates = toDomainTemplates(exPart.templates, exPart.templateItems),
            schedule = metaPart.schedule.map { it.toDomain() },
            weights = metaPart.weights.map { it.toDomain() },
            activities = metaPart.activities.map { it.toDomain() },
            ready = true
        )
    }

    /* --------------------------- Первый запуск --------------------------- */

    suspend fun ensureSeeded() {
        if (dao.exerciseCount() == 0) {
            val exerciseRows = SeedData.EXERCISES.map {
                ExerciseEntity(id = it.id, name = it.name, group = it.group, alt = it.alt, custom = false)
            }
            val templateRows = SeedData.TEMPLATES.mapIndexed { index, template ->
                TemplateEntity(id = template.id, name = template.name, pos = index)
            }
            val templateItemRows = SeedData.TEMPLATES.flatMap { template ->
                template.items.mapIndexed { index, pair ->
                    TemplateItemEntity(
                        templateId = template.id,
                        pos = index,
                        exId = pair.first,
                        setCount = pair.second
                    )
                }
            }
            dao.seed(exerciseRows, templateRows, templateItemRows, defaultSchedule())
        } else if (dao.scheduleCount() == 0) {
            dao.upsertSchedule(defaultSchedule())
        }
    }

    private fun defaultSchedule(): List<ScheduleEntity> = (1..7).map { dow ->
        ScheduleEntity(dow = dow, enabled = false, fromTime = "18:00", toTime = "19:30", title = "")
    }

    /* ------------------------------ Сессии ------------------------------ */

    suspend fun loadActiveSession(): WorkoutSession? {
        val row = dao.activeSessions().lastOrNull() ?: return null
        val items = dao.itemsFor(row.id)
        val sets = dao.setsFor(row.id)
        return buildSession(row, items, sets)
    }

    suspend fun saveSession(session: WorkoutSession) {
        val itemRows = session.items.mapIndexed { index, item ->
            SessionItemEntity(
                sessionId = session.id,
                pos = index,
                exId = item.exId,
                name = item.name,
                group = item.group,
                done = item.done,
                fbFailure = item.feedback?.failure,
                fbSoreness = item.feedback?.soreness,
                fbPain = item.feedback?.pain,
                fbNote = item.feedback?.note
            )
        }
        val setRows = session.items.flatMapIndexed { index, item ->
            item.sets.mapIndexed { setIndex, set ->
                SetEntity(
                    sessionId = session.id,
                    itemPos = index,
                    pos = setIndex,
                    w = set.w,
                    r = set.r,
                    done = set.done
                )
            }
        }
        dao.saveSession(session.toEntity(), itemRows, setRows)
    }

    suspend fun deleteSession(sessionId: String) {
        dao.removeSession(sessionId)
    }

    /* ---------------------------- Упражнения ---------------------------- */

    suspend fun addCustomExercise(name: String, group: String): Exercise {
        val entity = ExerciseEntity(
            id = newId(),
            name = name.trim(),
            group = Groups.normalize(group),
            alt = "",
            custom = true
        )
        dao.upsertExercise(entity)
        return entity.toDomain()
    }

    suspend fun deleteExercise(id: String) {
        dao.deleteExercise(id)
    }

    /* ------------------------------ Шаблоны ------------------------------ */

    suspend fun replaceTemplates(templates: List<Template>) {
        val rows = templates.mapIndexed { index, template ->
            TemplateEntity(template.id.ifBlank { newId() }, template.name, index)
        }
        val itemRows = templates.mapIndexed { index, template ->
            template.items.mapIndexed { itemIndex, item ->
                TemplateItemEntity(
                    templateId = template.id.ifBlank { rows[index].id },
                    pos = itemIndex,
                    exId = item.exId,
                    setCount = item.sets
                )
            }
        }.flatten()
        dao.upsertTemplates(rows)
        dao.upsertTemplateItems(itemRows)
    }

    /* ------------------------------ Расписание ------------------------------ */

    suspend fun saveScheduleDay(day: ScheduleDay) {
        dao.upsertSchedule(listOf(day.toEntity()))
    }

    suspend fun saveSchedule(days: List<ScheduleDay>) {
        dao.upsertSchedule(days.map { it.toEntity() })
    }

    suspend fun setPlanTitle(title: String) {
        dao.setPlanTitle(title.take(40))
    }

    /* ------------------------------ Вес и активности ------------------------------ */

    suspend fun saveWeight(kg: Double, date: String): WeightEntry {
        val value = Math.round(kg * 10.0) / 10.0
        val existing = dao.weightOn(date)
        val row = if (existing != null) {
            existing.copy(kg = value)
        } else {
            WeightEntity(id = newId(), date = date, kg = value)
        }
        dao.upsertWeight(row)
        return row.toDomain()
    }

    suspend fun deleteWeight(id: String) {
        dao.deleteWeight(id)
    }

    suspend fun addActivity(
        kind: String,
        minutes: Int,
        steps: Int,
        km: Double,
        note: String,
        date: String
    ): ActivityEntry {
        val row = ActivityEntity(
            id = newId(),
            date = date,
            kind = if (kind.isBlank()) ACTIVITY_KINDS.first() else kind,
            minutes = minutes.coerceIn(0, 600),
            steps = steps.coerceIn(0, 100000),
            km = if (km.isFinite()) km.coerceIn(0.0, 200.0) else 0.0,
            note = note.trim().take(120)
        )
        dao.upsertActivity(row)
        return row.toDomain()
    }

    suspend fun deleteActivity(id: String) {
        dao.deleteActivity(id)
    }

    /**
     * Дневная активность шагомера. Одна запись на дату, значение только растёт:
     * перезагрузка телефона не должна обнулять уже записанные шаги.
     */
    suspend fun saveStepsActivity(date: String, steps: Int) {
        if (steps <= 0) return
        val value = steps.coerceIn(1, 100000)
        val existing = dao.activityByNote(date, STEPS_ACTIVITY_NOTE)
        if (existing != null) {
            if (value <= existing.steps) return
            dao.upsertActivity(existing.copy(steps = value))
        } else {
            dao.upsertActivity(
                ActivityEntity(
                    id = newId(),
                    date = date,
                    kind = "Ходьба",
                    minutes = 0,
                    steps = value,
                    km = 0.0,
                    note = STEPS_ACTIVITY_NOTE
                )
            )
        }
    }

    /* -------------------------------- Импорт -------------------------------- */

    suspend fun replaceAll(parsed: ParsedBackup) {
        val sessionRows = parsed.sessions.map { it.toEntity() }
        val itemRows = parsed.sessions.flatMap { session ->
            session.items.mapIndexed { index, item ->
                SessionItemEntity(
                    sessionId = session.id,
                    pos = index,
                    exId = item.exId,
                    name = item.name,
                    group = item.group,
                    done = item.done,
                    fbFailure = item.feedback?.failure,
                    fbSoreness = item.feedback?.soreness,
                    fbPain = item.feedback?.pain,
                    fbNote = item.feedback?.note
                )
            }
        }
        val setRows = parsed.sessions.flatMap { session ->
            session.items.flatMapIndexed { index, item ->
                item.sets.mapIndexed { setIndex, set ->
                    SetEntity(
                        sessionId = session.id,
                        itemPos = index,
                        pos = setIndex,
                        w = set.w,
                        r = set.r,
                        done = set.done
                    )
                }
            }
        }
        val templateRows = parsed.templates.mapIndexed { index, template ->
            TemplateEntity(template.id.ifBlank { newId() }, template.name, index)
        }
        val templateItemRows = parsed.templates.flatMapIndexed { index, template ->
            template.items.mapIndexed { itemIndex, item ->
                TemplateItemEntity(
                    templateId = template.id.ifBlank { templateRows[index].id },
                    pos = itemIndex,
                    exId = item.exId,
                    setCount = item.sets.coerceIn(1, 20)
                )
            }
        }
        dao.replaceAll(
            exerciseRows = parsed.exercises.map { it.toEntity() },
            sessionRows = sessionRows,
            itemRows = itemRows,
            setRows = setRows,
            templateRows = templateRows,
            templateItemRows = templateItemRows,
            scheduleRows = parsed.schedule.map { it.toEntity() },
            weightRows = parsed.weights.map { it.toEntity() },
            activityRows = parsed.activities.map { it.toEntity() }
        )
    }

    /* ------------------------------ Преобразования ------------------------------ */

    private fun toDomainSessions(
        sessions: List<SessionEntity>,
        items: List<SessionItemEntity>,
        sets: List<SetEntity>
    ): List<WorkoutSession> {
        val itemsBySession = items.groupBy { it.sessionId }
        val setsBySession = sets.groupBy { it.sessionId }
        return sessions.map { row ->
            buildSession(row, itemsBySession[row.id].orEmpty(), setsBySession[row.id].orEmpty())
        }.sortedBy { epochMillis(it.start) ?: 0L }
    }

    private fun buildSession(
        row: SessionEntity,
        itemRows: List<SessionItemEntity>,
        setRows: List<SetEntity>
    ): WorkoutSession {
        val setsByItem = setRows.groupBy { it.itemPos }
        val items = itemRows.sortedBy { it.pos }.map { item ->
            WorkoutItem(
                pos = item.pos,
                exId = item.exId,
                name = item.name,
                group = item.group,
                sets = setsByItem[item.pos].orEmpty().sortedBy { it.pos }.map {
                    WorkoutSet(w = it.w, r = it.r, done = it.done)
                },
                feedback = if (item.fbFailure != null) {
                    Feedback(
                        failure = item.fbFailure,
                        soreness = item.fbSoreness ?: 3,
                        pain = item.fbPain ?: false,
                        note = item.fbNote.orEmpty()
                    )
                } else {
                    null
                },
                done = item.done
            )
        }
        return WorkoutSession(
            id = row.id,
            date = row.date,
            start = row.startedAt,
            end = row.endedAt,
            durationMs = row.durationMs,
            timerAccum = row.timerAccum,
            timerSince = row.timerSince,
            note = row.note,
            template = row.template,
            items = items
        )
    }

    private fun toDomainTemplates(
        templates: List<TemplateEntity>,
        items: List<TemplateItemEntity>
    ): List<Template> {
        val byTemplate = items.groupBy { it.templateId }
        return templates.sortedBy { it.pos }.map { row ->
            Template(
                id = row.id,
                name = row.name,
                items = byTemplate[row.id].orEmpty().sortedBy { it.pos }.map {
                    TemplateItem(exId = it.exId, sets = it.setCount)
                }
            )
        }
    }

    private fun ExerciseEntity.toDomain() = Exercise(id, name, group, alt, custom)
    private fun Exercise.toEntity() = ExerciseEntity(id, name, group, alt, custom)
    private fun ScheduleEntity.toDomain() = ScheduleDay(dow, enabled, fromTime, toTime, title)
    private fun ScheduleDay.toEntity() = ScheduleEntity(dow, on, from, to, title)
    private fun WeightEntity.toDomain() = WeightEntry(id, date, kg)
    private fun WeightEntry.toEntity() = WeightEntity(id, date, kg)
    private fun ActivityEntity.toDomain() = ActivityEntry(id, date, kind, minutes, steps, km, note)
    private fun ActivityEntry.toEntity() = ActivityEntity(id, date, kind, minutes, steps, km, note)
    private fun WorkoutSession.toEntity() = SessionEntity(
        id = id,
        date = date,
        startedAt = start,
        endedAt = end,
        durationMs = durationMs,
        timerAccum = timerAccum,
        timerSince = timerSince,
        note = note,
        template = template
    )

    /** Пик 1ПМ для карточки упражнения. */
    fun personalRecord(sessions: List<WorkoutSession>, exId: String): Double =
        sessions.flatMap { it.items }
            .filter { it.exId == exId }
            .flatMap { it.sets }
            .maxOfOrNull { epley(it.weight, it.reps) } ?: 0.0

    companion object {
        fun seedScheduleTitle(): String = ""
    }
}
