package dev.nikk.podhod

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.nikk.podhod.data.AppDatabase
import dev.nikk.podhod.data.AutoBackup
import dev.nikk.podhod.data.BackupCrypto
import dev.nikk.podhod.data.BackupFormatException
import dev.nikk.podhod.data.CachedRun
import dev.nikk.podhod.data.CoachClient
import dev.nikk.podhod.data.CoachConfig
import dev.nikk.podhod.data.CoachException
import dev.nikk.podhod.data.CoachPeriod
import dev.nikk.podhod.data.CoachState
import dev.nikk.podhod.data.CoachStore
import dev.nikk.podhod.data.CoachSummary
import dev.nikk.podhod.data.CrashUploader
import dev.nikk.podhod.data.DataBundle
import dev.nikk.podhod.data.ErrorLog
import dev.nikk.podhod.data.Exercise
import dev.nikk.podhod.data.Feedback
import dev.nikk.podhod.data.Groups
import dev.nikk.podhod.data.JsonBackup
import dev.nikk.podhod.data.LogEntry
import dev.nikk.podhod.data.PodhodRepository
import dev.nikk.podhod.data.ScheduleDay
import dev.nikk.podhod.data.Settings
import dev.nikk.podhod.data.SettingsStore
import dev.nikk.podhod.data.StepHistory
import dev.nikk.podhod.data.Stats
import dev.nikk.podhod.data.StepsMath
import dev.nikk.podhod.data.StepsTracker
import dev.nikk.podhod.data.UpdateClient
import dev.nikk.podhod.data.UpdateException
import dev.nikk.podhod.data.UpdateState
import dev.nikk.podhod.notify.StepsService
import dev.nikk.podhod.data.WorkoutItem
import dev.nikk.podhod.data.WorkoutSession
import dev.nikk.podhod.data.WorkoutSet
import dev.nikk.podhod.notify.RestTimer
import dev.nikk.podhod.util.cleanDecimalInput
import dev.nikk.podhod.util.cleanIntInput
import dev.nikk.podhod.util.isoNow
import dev.nikk.podhod.util.newId
import dev.nikk.podhod.util.nowTimeText
import dev.nikk.podhod.util.parseNum
import dev.nikk.podhod.util.todayIso
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class AppUiState(
    val data: DataBundle = DataBundle(),
    val settings: Settings = Settings(),
    val active: WorkoutSession? = null,
    val steps: StepsMath.State = StepsMath.State(),
    val rest: RestTimer.State = RestTimer.State(),
    val logs: List<LogEntry> = emptyList(),
    val loading: Boolean = true
) {
    val lastFinished: WorkoutSession? get() = data.lastFinished()
    val hasWorkouts: Boolean get() = data.finishedSessions.isNotEmpty()
}

class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val dao = AppDatabase.get(application).dao()
    private val repository = PodhodRepository(dao)
    private val settingsStore = SettingsStore(application)
    private val errorLog = ErrorLog(application)
    private val coachStore = CoachStore(application)

    private val _coach = MutableStateFlow(initialCoachState())
    val coachState: StateFlow<CoachState> = _coach.asStateFlow()
    val coachConfig: StateFlow<CoachConfig> = coachStore.config

    private val _update = MutableStateFlow(UpdateState())
    val updateState: StateFlow<UpdateState> = _update.asStateFlow()

    /** Настройки и токен тренера закрыты, пока не подтвердишь личность. */
    private val _settingsUnlocked = MutableStateFlow(false)
    val settingsUnlocked: StateFlow<Boolean> = _settingsUnlocked.asStateFlow()

    fun onSettingsUnlocked() {
        _settingsUnlocked.value = true
    }

    fun lockSettings() {
        _settingsUnlocked.value = false
    }

    val restTimer = RestTimer(application, settingsStore, viewModelScope)
    val stepsTracker = StepsTracker(application)

    private val active = MutableStateFlow<WorkoutSession?>(null)
    private val logs = MutableStateFlow<List<LogEntry>>(emptyList())
    private val loading = MutableStateFlow(true)
    private val message = MutableStateFlow<String?>(null)
    private val saveMutex = Mutex()
    private val stepActivityMutex = Mutex()
    private var lastSavedStepsDate = ""
    private var lastSavedSteps = -1
    private var lastSavedStepsAt = 0L

    private data class CoreState(val data: DataBundle, val settings: Settings)
    private data class LiveState(
        val active: WorkoutSession?,
        val steps: StepsMath.State,
        val rest: RestTimer.State
    )

    val uiState: StateFlow<AppUiState> = combine(
        combine(repository.bundle, settingsStore.settings) { data, settings -> CoreState(data, settings) },
        combine(active, stepsTracker.state, restTimer.state) { a, s, r -> LiveState(a, s, r) },
        logs,
        loading
    ) { core, live, logList, isLoading ->
        AppUiState(
            data = core.data,
            settings = core.settings,
            active = live.active,
            steps = live.steps,
            rest = live.rest,
            logs = logList,
            loading = isLoading
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, AppUiState())

    val userMessage: StateFlow<String?> = message.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                repository.ensureSeeded()
                StepHistory.sync(getApplication<Application>(), dao)
                val bundle = repository.bundle.first()
                AutoBackup.maybeRun(getApplication<Application>(), bundle, settingsStore.settings.value)
                val loaded = repository.loadActiveSession()
                withContext(Dispatchers.Main) { active.value = loaded }
            } catch (e: Throwable) {
                errorLog.append("startup", e)
                withContext(Dispatchers.Main) {
                    message.value = "Не удалось открыть базу данных: " + (e.message ?: "ошибка")
                }
            } finally {
                refreshLogsBlocking()
                withContext(Dispatchers.Main) {
                    loading.value = false
                    autoCheckUpdates()
                }
            }
        }
        viewModelScope.launch {
            stepsTracker.state.collect { state ->
                if (state.steps <= 0 || state.date.isBlank()) return@collect
                val now = System.currentTimeMillis()
                if (state.date == lastSavedStepsDate &&
                    state.steps - lastSavedSteps < AUTO_STEPS_DELTA &&
                    now - lastSavedStepsAt < AUTO_STEPS_INTERVAL_MS
                ) {
                    return@collect
                }
                autoSaveSteps(state.date, state.steps)
            }
        }
    }

    /* ------------------------------ Сообщения ------------------------------ */

    fun consumeMessage() {
        message.value = null
    }

    private fun say(text: String) {
        message.value = text
    }

    /* ------------------------------ Тренировка ------------------------------ */

    fun startSession(templateId: String? = null, repeatSessionId: String? = null): Boolean {
        if (active.value != null) {
            say("Сначала заверши текущую тренировку")
            return false
        }
        val data = uiState.value.data
        val template = templateId?.let { data.templateById(it) }
        val source = repeatSessionId?.let { data.sessionById(it) }
        val items = when {
            template != null -> template.items.mapIndexed { index, templateItem ->
                val exercise = data.exerciseById(templateItem.exId)
                newItem(
                    data = data,
                    index = index,
                    exId = templateItem.exId,
                    name = exercise?.name ?: "Упражнение",
                    group = exercise?.group ?: Groups.ALL.first(),
                    setCount = templateItem.sets
                )
            }

            source != null -> source.items.mapIndexed { index, item ->
                val sets = if (item.sets.isNotEmpty()) {
                    item.sets.map { WorkoutSet(w = it.w, r = it.r, done = false) }
                } else {
                    previousSets(data, item.exId, 3)
                }
                WorkoutItem(
                    pos = index,
                    exId = item.exId,
                    name = item.name,
                    group = item.group,
                    sets = sets
                )
            }

            else -> emptyList()
        }
        val session = WorkoutSession(
            id = newId(),
            date = todayIso(),
            start = isoNow(),
            note = "",
            template = template?.name ?: source?.template.orEmpty(),
            items = items
        )
        active.value = session
        persistActive()
        return true
    }

    private fun previousSets(data: DataBundle, exId: String, count: Int): List<WorkoutSet> {
        val previous = Stats.lastSetsFor(data.sessions, exId, active.value?.id)
        return (0 until count).map { index ->
            val set = previous.getOrNull(index)
            if (set != null) WorkoutSet(w = set.w, r = set.r, done = false) else WorkoutSet()
        }
    }

    private fun newItem(
        data: DataBundle,
        index: Int,
        exId: String,
        name: String,
        group: String,
        setCount: Int
    ): WorkoutItem = WorkoutItem(
        pos = index,
        exId = exId,
        name = name,
        group = group,
        sets = previousSets(data, exId, setCount.coerceIn(1, 10))
    )

    fun addExercise(exId: String, name: String? = null, group: String? = null) {
        val data = uiState.value.data
        val exercise = data.exerciseById(exId)
        val itemName = exercise?.name ?: name ?: return
        val itemGroup = exercise?.group ?: group ?: Groups.ALL.first()
        mutate { session ->
            session.copy(
                items = session.items + newItem(
                    data = data,
                    index = session.items.size,
                    exId = exId,
                    name = itemName,
                    group = itemGroup,
                    setCount = 3
                )
            )
        }
    }

    fun createCustomExercise(name: String, group: String, addToSession: Boolean) {
        val clean = name.trim()
        if (clean.isEmpty()) {
            say("Введи название упражнения")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val created: Exercise = repository.addCustomExercise(clean, group)
                withContext(Dispatchers.Main) {
                    if (addToSession) {
                        addExercise(created.id, created.name, created.group)
                    } else {
                        say("Упражнение добавлено в справочник")
                    }
                }
            } catch (e: Throwable) {
                errorLog.append("exercise-add", e)
                withContext(Dispatchers.Main) { say("Не удалось добавить упражнение") }
            }
        }
    }

    fun deleteCustomExercise(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                repository.deleteExercise(id)
                withContext(Dispatchers.Main) { say("Упражнение удалено из справочника") }
            } catch (e: Throwable) {
                errorLog.append("exercise-delete", e)
                withContext(Dispatchers.Main) { say("Не удалось удалить упражнение") }
            }
        }
    }

    fun updateSetWeight(itemPos: Int, setPos: Int, text: String) {
        val clean = cleanDecimalInput(text)
        mutate { session ->
            session.copy(
                items = session.items.mapIndexed { index, item ->
                    if (index != itemPos) item else item.copy(
                        sets = item.sets.mapIndexed { setIndex, set ->
                            if (setIndex != setPos) set else set.copy(w = clean)
                        }
                    )
                }
            )
        }
    }

    fun updateSetReps(itemPos: Int, setPos: Int, text: String) {
        val clean = cleanIntInput(text, 3)
        mutate { session ->
            session.copy(
                items = session.items.mapIndexed { index, item ->
                    if (index != itemPos) item else item.copy(
                        sets = item.sets.mapIndexed { setIndex, set ->
                            if (setIndex != setPos) set else set.copy(r = clean)
                        }
                    )
                }
            )
        }
    }

    fun toggleSet(itemPos: Int, setPos: Int) {
        mutate { session ->
            session.copy(
                items = session.items.mapIndexed { index, item ->
                    if (index != itemPos) item else item.copy(
                        sets = item.sets.mapIndexed { setIndex, set ->
                            if (setIndex != setPos) set else set.copy(done = !set.done)
                        }
                    )
                }
            )
        }
    }

    fun addSet(itemPos: Int) {
        mutate { session ->
            session.copy(
                items = session.items.mapIndexed { index, item ->
                    if (index != itemPos) item else {
                        val last = item.sets.lastOrNull()
                        item.copy(
                            sets = item.sets + WorkoutSet(
                                w = last?.w.orEmpty(),
                                r = last?.r.orEmpty(),
                                done = false
                            )
                        )
                    }
                }
            )
        }
    }

    fun removeSet(itemPos: Int) {
        mutate { session ->
            session.copy(
                items = session.items.mapIndexed { index, item ->
                    if (index != itemPos || item.sets.size <= 1) item else item.copy(
                        sets = item.sets.dropLast(1)
                    )
                }
            )
        }
    }

    fun setItemDone(itemPos: Int, done: Boolean) {
        mutate { session ->
            session.copy(
                items = session.items.mapIndexed { index, item ->
                    if (index != itemPos) item else item.copy(done = done)
                }
            )
        }
    }

    fun saveFeedback(itemPos: Int, feedback: Feedback) {
        mutate { session ->
            session.copy(
                items = session.items.mapIndexed { index, item ->
                    if (index != itemPos) item else item.copy(feedback = feedback, done = true)
                }
            )
        }
    }

    fun removeItem(itemPos: Int) {
        mutate { session ->
            val remaining = session.items.filterIndexed { index, _ -> index != itemPos }
                .mapIndexed { index, item -> item.copy(pos = index) }
            session.copy(items = remaining)
        }
    }

    fun setSessionNote(text: String) {
        mutate { session -> session.copy(note = text.take(500)) }
    }

    fun toggleSessionTimer() {
        val now = System.currentTimeMillis()
        mutate { session ->
            val running = session.timerSince
            if (running != null) {
                session.copy(
                    timerAccum = session.timerAccum + (now - running).coerceAtLeast(0L),
                    timerSince = null
                )
            } else {
                session.copy(timerSince = now)
            }
        }
    }

    fun finishSession(note: String) {
        val current = active.value ?: return
        val now = System.currentTimeMillis()
        val elapsed = current.elapsedMs(now)
        val finished = current.copy(
            note = note.take(500),
            end = isoNow(),
            durationMs = elapsed,
            timerAccum = elapsed,
            timerSince = null
        )
        viewModelScope.launch(Dispatchers.IO) {
            saveMutex.withLock {
                try {
                    repository.saveSession(finished)
                    withContext(Dispatchers.Main) {
                        active.value = null
                        restTimer.stop()
                        say("Тренировка сохранена")
                    }
                } catch (e: Throwable) {
                    errorLog.append("session-finish", e)
                    withContext(Dispatchers.Main) {
                        say("Не удалось сохранить тренировку: " + (e.message ?: "ошибка"))
                    }
                }
            }
        }
    }

    private fun mutate(block: (WorkoutSession) -> WorkoutSession) {
        val current = active.value ?: return
        active.value = block(current)
        persistActive()
    }

    private fun persistActive() {
        viewModelScope.launch(Dispatchers.IO) {
            saveMutex.withLock {
                val snapshot = active.value ?: return@withLock
                try {
                    repository.saveSession(snapshot)
                } catch (e: Throwable) {
                    errorLog.append("session-save", e)
                }
            }
        }
    }

    /* ------------------------------ Вес ------------------------------ */

    fun saveWeight(weightText: String, date: String): Boolean {
        val kg = parseNum(weightText)
        if (kg < 25.0 || kg > 350.0) {
            say("Вес должен быть от 25 до 350 кг")
            return false
        }
        val dateIso = date.ifBlank { todayIso() }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                repository.saveWeight(kg, dateIso)
                withContext(Dispatchers.Main) { say("Вес записан") }
            } catch (e: Throwable) {
                errorLog.append("weight-save", e)
                withContext(Dispatchers.Main) { say("Не удалось записать вес") }
            }
        }
        return true
    }

    fun deleteWeight(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                repository.deleteWeight(id)
            } catch (e: Throwable) {
                errorLog.append("weight-delete", e)
                withContext(Dispatchers.Main) { say("Не удалось удалить измерение") }
            }
        }
    }

    /* ------------------------------ Активности ------------------------------ */

    fun addActivity(kind: String, minutesText: String, stepsText: String, kmText: String, note: String): Boolean {
        val minutes = parseNum(minutesText).toInt().coerceIn(0, 600)
        val steps = parseNum(stepsText).toInt().coerceIn(0, 100000)
        val km = parseNum(kmText).coerceIn(0.0, 200.0)
        if (minutes == 0 && steps == 0 && km <= 0.0) {
            say("Заполни хотя бы минуты, шаги или километры")
            return false
        }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                repository.addActivity(
                    kind = kind,
                    minutes = minutes,
                    steps = steps,
                    km = km,
                    note = note,
                    date = todayIso()
                )
                withContext(Dispatchers.Main) { say("Активность добавлена") }
            } catch (e: Throwable) {
                errorLog.append("activity-add", e)
                withContext(Dispatchers.Main) { say("Не удалось добавить активность") }
            }
        }
        return true
    }

    fun deleteActivity(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                repository.deleteActivity(id)
            } catch (e: Throwable) {
                errorLog.append("activity-delete", e)
                withContext(Dispatchers.Main) { say("Не удалось удалить активность") }
            }
        }
    }

    /**
     * Пишет дневную активность шагомера без кнопки. Вызывается из коллектора
     * при изменении шагов, при возврате в приложение и при уходе в фон.
     */
    /** Догоняет активности за дни, когда приложение было закрыто, а сервис шагов работал. */
    private suspend fun backfillStepActivities(days: Int = 90) {
        val app = getApplication<Application>()
        val history = StepHistory.read(app).takeLast(days)
        if (history.isEmpty()) return
        stepActivityMutex.withLock {
            for (day in history) {
                try {
                    repository.saveStepsActivity(day.date, day.steps)
                } catch (e: Throwable) {
                    errorLog.append("steps-activity-backfill", e)
                    return
                }
            }
        }
    }

    private suspend fun autoSaveSteps(date: String, steps: Int, force: Boolean = false) {
        if (steps <= 0 || date.isBlank()) return
        val now = System.currentTimeMillis()
        if (!force && date == lastSavedStepsDate &&
            steps - lastSavedSteps < AUTO_STEPS_DELTA &&
            now - lastSavedStepsAt < AUTO_STEPS_INTERVAL_MS
        ) {
            return
        }
        stepActivityMutex.withLock {
            try {
                repository.saveStepsActivity(date, steps)
                lastSavedStepsDate = date
                lastSavedSteps = steps
                lastSavedStepsAt = now
            } catch (e: Throwable) {
                errorLog.append("steps-activity", e)
                lastSavedSteps = -1
            }
        }
    }

    /* ------------------------------ Настройки ------------------------------ */

    fun updateName(name: String) {
        settingsStore.setName(name)
    }

    fun updateRest(seconds: Int) {
        settingsStore.setRest(seconds)
    }

    fun updateProfileHeight(cm: Int) {
        settingsStore.setHeight(cm)
    }

    fun updateProfileAge(years: Int) {
        settingsStore.setAge(years)
    }

    fun updateProfileSex(sex: String) {
        settingsStore.setSex(sex)
    }

    fun updateStepsBackground(enabled: Boolean) {
        settingsStore.setStepsBackground(enabled)
        if (enabled) StepsService.start(getApplication<Application>()) else StepsService.stop(getApplication<Application>())
    }

    fun updateGoal(text: String) {
        if (text.isBlank()) {
            settingsStore.setGoal(null)
            return
        }
        val kg = parseNum(text)
        if (kg < 25.0 || kg > 350.0) {
            say("Цель по весу: от 25 до 350 кг")
            return
        }
        settingsStore.setGoal(Math.round(kg * 10.0) / 10.0)
    }

    fun toggleScheduleDay(day: ScheduleDay) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                repository.saveScheduleDay(day.copy(on = !day.on))
            } catch (e: Throwable) {
                errorLog.append("schedule-toggle", e)
            }
        }
    }

    fun setScheduleDayTime(day: ScheduleDay, from: String, to: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                repository.saveScheduleDay(day.copy(from = from, to = to))
            } catch (e: Throwable) {
                errorLog.append("schedule-time", e)
            }
        }
    }

    fun setPlanTitle(title: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                repository.setPlanTitle(title)
            } catch (e: Throwable) {
                errorLog.append("schedule-title", e)
            }
        }
    }

    /* ------------------------------ Таймер отдыха ------------------------------ */

    fun startRest(seconds: Int = uiState.value.settings.restSec) {
        restTimer.start(seconds)
    }

    fun toggleRest() {
        restTimer.toggle()
    }

    fun stopRest() {
        restTimer.stop()
    }

    /* ------------------------------ Шаги ------------------------------ */

    fun onStepsPermissionResult(granted: Boolean) {
        stepsTracker.refreshPermission()
        if (granted) stepsTracker.start()
    }

    fun startStepsTracking() {
        stepsTracker.start()
    }

    fun stopStepsTracking() {
        stepsTracker.stop()
    }

    /* ------------------------------ Экспорт и импорт ------------------------------ */

    fun exportJson(uri: Uri, password: String) {
        val state = uiState.value
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val json = JsonBackup.export(
                    settings = state.settings,
                    exercises = state.data.exercises,
                    sessions = state.data.sessions.sortedBy { it.start },
                    templates = state.data.templates,
                    schedule = state.data.schedule.ifEmpty {
                        (1..7).map { ScheduleDay(it, false, "18:00", "19:30", "") }
                    },
                    weights = state.data.weights,
                    activities = state.data.activities,
                    exportedAt = isoNow()
                )
                val payload = BackupCrypto.encrypt(json, password, isoNow())
                val resolver = getApplication<Application>().contentResolver
                resolver.openOutputStream(uri)?.use { stream ->
                    stream.write(payload.toByteArray(Charsets.UTF_8))
                } ?: throw IllegalStateException("файл недоступен для записи")
                withContext(Dispatchers.Main) { say("Экспорт готов") }
            } catch (e: Throwable) {
                errorLog.append("export", e)
                withContext(Dispatchers.Main) {
                    say("Экспорт не удался: " + (e.message ?: "ошибка"))
                }
            }
        }
    }

    fun importJson(uri: Uri, password: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val resolver = getApplication<Application>().contentResolver
                val text = resolver.openInputStream(uri)?.use { stream ->
                    val bytes = stream.readBytes()
                    if (bytes.size > MAX_IMPORT_BYTES) {
                        throw Exception("файл больше 16 МБ")
                    }
                    String(bytes, Charsets.UTF_8)
                } ?: throw Exception("файл недоступен для чтения")

                val plain = BackupCrypto.formatOf(text)?.let { format ->
                    if (format == BackupCrypto.DEVICE_FORMAT) {
                        BackupCrypto.decryptForDevice(getApplication(), text)
                    } else {
                        if (password.isEmpty()) throw BackupFormatException("Введи пароль от бэкапа")
                        BackupCrypto.decrypt(text, password)
                    }
                } ?: text

                val parsed = JsonBackup.parse(plain)
                saveMutex.withLock {
                    repository.replaceAll(parsed)
                    settingsStore.replaceAll(parsed.settings)
                }
                val restored = repository.loadActiveSession()
                withContext(Dispatchers.Main) {
                    active.value = restored
                    restTimer.stop()
                }
                refreshLogsBlocking()
                withContext(Dispatchers.Main) {
                    say(
                        "Импорт готов: упражнений " + parsed.exercises.size +
                            ", тренировок " + parsed.sessions.size
                    )
                }
            } catch (e: Throwable) {
                errorLog.appendText(
                    "import",
                    (e.message ?: "ошибка").take(500)
                )
                refreshLogsBlocking()
                withContext(Dispatchers.Main) {
                    say("Импорт не удался: " + (e.message ?: "ошибка"))
                }
            }
        }
    }

    /* ------------------------------ Журнал ------------------------------ */

    fun refreshLogs() {
        viewModelScope.launch(Dispatchers.IO) { refreshLogsBlocking() }
    }

    private suspend fun refreshLogsBlocking() {
        try {
            val entries = errorLog.entries(8)
            withContext(Dispatchers.Main) { logs.value = entries }
        } catch (e: Throwable) {
            // Журнал не должен ломать приложение.
        }
    }

    fun clearLogs() {
        errorLog.clear()
        logs.value = emptyList()
        say("Журнал очищен")
    }

    fun logDump(): String {
        val content = errorLog.readAll()
        return if (content.isBlank()) "Журнал пуст" else content
    }

    /* ------------------------------ Тренер ------------------------------ */

    private fun initialCoachState(): CoachState {
        val cached = coachStore.cached(CoachPeriod.WEEK)
        return CoachState(
            period = CoachPeriod.WEEK,
            text = cached?.text.orEmpty(),
            source = cached?.source.orEmpty(),
            date = cached?.date.orEmpty(),
            time = cached?.time.orEmpty()
        )
    }

    fun updateCoachServer(value: String) {
        coachStore.setServer(value)
        _coach.value = _coach.value.copy(health = null, healthError = null)
    }

    fun updateCoachToken(value: String) {
        coachStore.setToken(value)
        _coach.value = _coach.value.copy(health = null, healthError = null)
    }

    fun setCoachPeriod(period: CoachPeriod) {
        val cached = coachStore.cached(period)
        _coach.value = _coach.value.copy(
            period = period,
            loading = false,
            text = cached?.text.orEmpty(),
            source = cached?.source.orEmpty(),
            date = cached?.date.orEmpty(),
            time = cached?.time.orEmpty(),
            error = null
        )
    }

    fun runCoach() {
        val state = _coach.value
        if (state.loading) return
        val config = coachStore.config.value
        if (config.server.isBlank()) {
            _coach.value = state.copy(error = "Укажи адрес сервера в настройках")
            return
        }
        if (config.token.isBlank()) {
            _coach.value = state.copy(error = "Укажи токен тренера в настройках")
            return
        }
        val period = state.period
        _coach.value = state.copy(loading = true, error = null)
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val data = uiState.value.data
                val summary = CoachSummary.build(
                    period = period,
                    sessions = data.sessions,
                    schedule = data.schedule,
                    weights = data.weights,
                    settings = uiState.value.settings
                )
                val reply = CoachClient.ask(config.server, config.token, period.id, summary)
                val run = CachedRun(
                    text = reply.text,
                    source = "ai",
                    date = todayIso(),
                    time = nowTimeText()
                )
                coachStore.saveCache(period, run)
                withContext(Dispatchers.Main) {
                    val current = _coach.value
                    _coach.value = if (current.period == period) {
                        current.copy(
                            loading = false,
                            text = reply.text,
                            source = "ai",
                            date = run.date,
                            time = run.time,
                            error = null
                        )
                    } else {
                        current.copy(loading = false)
                    }
                }
            } catch (e: CoachException) {
                errorLog.appendText("coach", e.message ?: "ошибка", "период $period")
                withContext(Dispatchers.Main) {
                    val current = _coach.value
                    _coach.value = if (current.period == period) {
                        current.copy(
                            loading = false,
                            error = e.message ?: "Не удалось получить разбор"
                        )
                    } else {
                        current.copy(loading = false)
                    }
                }
            } catch (e: Throwable) {
                errorLog.append("coach", e)
                withContext(Dispatchers.Main) {
                    _coach.value = _coach.value.copy(
                        loading = false,
                        error = "Не удалось получить разбор"
                    )
                }
            }
        }
    }

    fun checkCoachHealth() {
        val state = _coach.value
        if (state.healthLoading) return
        val server = coachStore.config.value.server
        if (server.isBlank()) {
            _coach.value = state.copy(healthError = "Укажи адрес сервера", health = null)
            return
        }
        _coach.value = state.copy(healthLoading = true, healthError = null)
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val health = CoachClient.health(server)
                withContext(Dispatchers.Main) {
                    _coach.value = _coach.value.copy(
                        healthLoading = false,
                        health = health,
                        healthError = null
                    )
                }
            } catch (e: CoachException) {
                errorLog.appendText("coach-health", e.message ?: "ошибка")
                withContext(Dispatchers.Main) {
                    _coach.value = _coach.value.copy(
                        healthLoading = false,
                        health = null,
                        healthError = e.message ?: "Сервер недоступен"
                    )
                }
            } catch (e: Throwable) {
                errorLog.append("coach-health", e)
                withContext(Dispatchers.Main) {
                    _coach.value = _coach.value.copy(
                        healthLoading = false,
                        health = null,
                        healthError = "Не удалось проверить сервер"
                    )
                }
            }
        }
    }

    /* ------------------------------ Обновления ------------------------------ */

    fun autoCheckUpdates() {
        try {
            val prefs = getApplication<Application>().getSharedPreferences("podhod_ui", android.content.Context.MODE_PRIVATE)
            val today = dev.nikk.podhod.util.todayIso()
            if (prefs.getString("last_update_check", null) == today) return
            prefs.edit().putString("last_update_check", today).apply()
        } catch (e: Throwable) {
            // Проверка не критична для запуска.
        }
        checkUpdates()
    }

    /** Публичный ключ, которым подписан манифест версии. Приватный ключ на телефоне не хранится. */
    private fun updatePublicKey(): ByteArray? = try {
        getApplication<Application>().resources.openRawResource(R.raw.update_public).use { it.readBytes() }
    } catch (e: Throwable) {
        errorLog.append("update-key", e)
        null
    }

    fun checkUpdates() {
        val state = _update.value
        if (state.checking || state.downloading) return
        val server = coachStore.config.value.server
        _update.value = state.copy(checking = true, error = null, message = null, available = false, info = null, file = null, progress = 0)
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val info = UpdateClient.check(server, updatePublicKey())
                val newer = info.versionCode > BuildConfig.VERSION_CODE
                Log.i("PodhodUpdate", "server=" + server + " latest=" + info.versionCode + " current=" + BuildConfig.VERSION_CODE + " available=" + newer)
                _update.value = _update.value.copy(
                    checking = false,
                    info = info,
                    available = newer,
                    message = if (newer) "Доступно обновление " + info.versionName else "Установлена последняя версия"
                )
            } catch (e: Throwable) {
                _update.value = _update.value.copy(
                    checking = false,
                    error = e.message ?: "Не удалось проверить обновления"
                )
            }
        }
    }

    fun downloadUpdate() {
        val state = _update.value
        val info = state.info ?: return
        if (state.downloading || !state.available) return
        val server = coachStore.config.value.server
        _update.value = state.copy(downloading = true, progress = 0, error = null, message = "Скачиваю обновление")
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val file = UpdateClient.download(
                    getApplication<Application>().cacheDir,
                    server,
                    info,
                    onProgress = { percent -> _update.value = _update.value.copy(progress = percent) },
                    verifyApk = { apk ->
                        UpdateClient.verifySignerCertificate(
                            getApplication(),
                            apk,
                            BuildConfig.RELEASE_CERT_SHA256
                        )
                    }
                )
                _update.value = _update.value.copy(
                    downloading = false,
                    progress = 100,
                    file = file,
                    message = "Файл скачан и проверен"
                )
            } catch (e: Throwable) {
                _update.value = _update.value.copy(
                    downloading = false,
                    error = e.message ?: "Не удалось скачать обновление"
                )
            }
        }
    }

    fun installUpdate() {
        val file = _update.value.file ?: return
        val context = getApplication<Application>()
        if (!UpdateClient.canInstall(context)) {
            UpdateClient.openInstallPermission(context)
            _update.value = _update.value.copy(message = "Разреши установку неизвестных приложений и нажми снова")
            return
        }
        try {
            UpdateClient.install(context, file)
            _update.value = _update.value.copy(message = "Открыл системный установщик")
        } catch (e: Throwable) {
            _update.value = _update.value.copy(error = e.message ?: "Не удалось открыть установщик")
        }
    }

    fun openInstallPermission() {
        UpdateClient.openInstallPermission(getApplication<Application>())
    }

    /* ------------------------------ Жизненный цикл ------------------------------ */

    fun onAppForeground() {
        restTimer.onAppForeground()
        stepsTracker.start()
        refreshLogs()
        viewModelScope.launch(Dispatchers.IO) {
            val app = getApplication<Application>()
            val live = stepsTracker.state.value
            if (live.steps > 0) {
                StepHistory.record(app, live.date.ifBlank { todayIso() }, live.steps, force = true)
                autoSaveSteps(live.date.ifBlank { todayIso() }, live.steps, force = true)
            }
            StepHistory.sync(app, dao)
            backfillStepActivities()
            CrashUploader.uploadIfNeeded(app)
        }
        if (!loading.value) {
            autoCheckUpdates()
            val snapshot = uiState.value
            viewModelScope.launch(Dispatchers.IO) {
                AutoBackup.maybeRun(getApplication<Application>(), snapshot.data, snapshot.settings)
            }
        }
    }

    fun onAppBackground() {
        val state = stepsTracker.state.value
        StepHistory.flush(
            getApplication<Application>(),
            state.steps,
            state.date.ifBlank { todayIso() }
        )
        viewModelScope.launch(Dispatchers.IO) {
            autoSaveSteps(state.date.ifBlank { todayIso() }, state.steps, force = true)
        }
        stepsTracker.stop()
    }

    companion object {
        private const val MAX_IMPORT_BYTES = 16 * 1024 * 1024
        private const val AUTO_STEPS_INTERVAL_MS = 10_000L
        private const val AUTO_STEPS_DELTA = 20
    }
}
