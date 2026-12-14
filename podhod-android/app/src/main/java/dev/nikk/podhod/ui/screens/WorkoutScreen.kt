package dev.nikk.podhod.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nikk.podhod.AppUiState
import dev.nikk.podhod.AppViewModel
import dev.nikk.podhod.R
import dev.nikk.podhod.data.Exercise
import dev.nikk.podhod.data.Feedback
import dev.nikk.podhod.data.Stats
import dev.nikk.podhod.data.WorkoutItem
import dev.nikk.podhod.data.WorkoutSession
import dev.nikk.podhod.ui.components.BottomSheet
import dev.nikk.podhod.ui.components.CheckSquare
import dev.nikk.podhod.ui.components.ConfirmDialog
import dev.nikk.podhod.ui.components.EmptyText
import dev.nikk.podhod.ui.components.FieldLabel
import dev.nikk.podhod.ui.components.GhostButton
import dev.nikk.podhod.ui.components.GroupRow
import dev.nikk.podhod.ui.components.HLine
import dev.nikk.podhod.ui.components.IconAction
import dev.nikk.podhod.ui.components.PodhodCard
import dev.nikk.podhod.ui.components.PodhodField
import dev.nikk.podhod.ui.components.PrimaryButton
import dev.nikk.podhod.ui.components.QuietButton
import dev.nikk.podhod.ui.components.ScreenFooter
import dev.nikk.podhod.ui.components.SearchField
import dev.nikk.podhod.ui.components.Segmented
import dev.nikk.podhod.ui.components.SheetTitle
import dev.nikk.podhod.ui.components.Tag
import dev.nikk.podhod.ui.components.TextAction
import dev.nikk.podhod.ui.components.TimerToggle
import dev.nikk.podhod.ui.components.TonnageBadge
import dev.nikk.podhod.ui.components.rememberNowTicker
import dev.nikk.podhod.ui.theme.C
import dev.nikk.podhod.ui.theme.T
import dev.nikk.podhod.util.exWord
import dev.nikk.podhod.util.fmtNum
import dev.nikk.podhod.util.hhmm
import dev.nikk.podhod.util.humanDate
import dev.nikk.podhod.util.mmss
import dev.nikk.podhod.util.restLabel
import dev.nikk.podhod.util.setWord
import dev.nikk.podhod.util.spaceNum
import kotlin.math.roundToInt

private val REST_CHOICES = listOf(60, 120, 180, 240)

@Composable
fun WorkoutScreen(
    state: AppUiState,
    vm: AppViewModel,
    finishRequested: Boolean,
    onFinishConsumed: () -> Unit,
    onFinished: () -> Unit,
    onBack: () -> Unit,
    onNeedNotifications: () -> Unit
) {
    val session = state.active
    val now = rememberNowTicker()

    var showFinish by remember { mutableStateOf(false) }
    var feedbackIndex by remember { mutableStateOf<Int?>(null) }
    var removeIndex by remember { mutableStateOf<Int?>(null) }
    var showAdd by remember { mutableStateOf(false) }

    LaunchedEffect(finishRequested) {
        if (finishRequested) {
            showFinish = true
            onFinishConsumed()
        }
    }

    if (session == null) {
        Column(
            Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Тренировка", style = T.Title)
            EmptyText("Нет активной тренировки")
            PrimaryButton("Начать", { vm.startSession() }, Modifier.fillMaxWidth())
            TextAction("Назад", onBack, Modifier.fillMaxWidth())
            Spacer(Modifier.weight(1f))
            ScreenFooter()
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(humanDate(session.date), style = T.BodyStrong)
                    if (session.template.isNotBlank()) {
                        Text(templateLine(session), style = T.Small)
                    }
                }
                GhostButton("Закончить", { showFinish = true })
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(C.Surface)
                        .border(1.dp, C.Line, RoundedCornerShape(16.dp))
                ) {
                    TimerCell(
                        label = "ТРЕНИРОВКА",
                        value = hhmm(session.elapsedMs(now)),
                        running = session.timerRunning,
                        onClick = { vm.toggleSessionTimer() },
                        modifier = Modifier.weight(1f)
                    )
                    Box(Modifier.width(1.dp).height(78.dp).background(C.Line))
                    TimerCell(
                        label = "ОТДЫХ",
                        value = if (state.rest.active) state.rest.display
                        else mmss(state.settings.restSec.toLong()),
                        running = state.rest.running,
                        onClick = {
                            onNeedNotifications()
                            vm.toggleRest()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    REST_CHOICES.forEach { seconds ->
                        QuietButton(
                            text = restLabel(seconds),
                            onClick = {
                                onNeedNotifications()
                                vm.startRest(seconds)
                            },
                            active = state.rest.active && state.rest.seconds == seconds
                        )
                    }
                    if (state.rest.active) {
                        TextAction("Стоп", { vm.stopRest() })
                    }
                }

                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(C.Surface2)
                        .border(1.dp, C.Line, RoundedCornerShape(12.dp))
                        .padding(vertical = 10.dp)
                ) {
                    SummaryCell("УПРАЖНЕНИЙ", session.items.size.toString(), Modifier.weight(1f))
                    SummaryCell("ПОДХОДОВ", session.setsDone.toString(), Modifier.weight(1f))
                    SummaryCell("ТОННАЖ", spaceNum(session.volume) + " кг", Modifier.weight(1f))
                }
            }
        }

        item {
            if (session.items.isEmpty()) {
                PodhodCard {
                    EmptyText("Добавь первое упражнение")
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    session.items.forEachIndexed { index, item ->
                        ItemCard(
                            item = item,
                            index = index,
                            sessionId = session.id,
                            sessions = state.data.sessions,
                            vm = vm,
                            onFeedback = { feedbackIndex = index },
                            onRemove = { removeIndex = index }
                        )
                    }
                }
            }
        }

        item {
            PrimaryButton("+ Упражнение", { showAdd = true }, Modifier.fillMaxWidth())
        }

        item {
            PodhodCard {
                FieldLabel("ЗАМЕТКА К ТРЕНИРОВКЕ")
                Spacer(Modifier.height(8.dp))
                PodhodField(
                    value = session.note,
                    onValueChange = { vm.setSessionNote(it) },
                    placeholder = "Самочувствие, зал, настрой",
                    singleLine = false,
                    minHeight = 84.dp
                )
            }
        }

        item { ScreenFooter() }
    }

    if (showFinish) {
        FinishSheet(
            session = session,
            onDismiss = { showFinish = false },
            onConfirm = { note ->
                vm.finishSession(note)
                showFinish = false
                onFinished()
            }
        )
    }

    val feedbackItem = feedbackIndex?.let { session.items.getOrNull(it) }
    if (feedbackIndex != null && feedbackItem != null) {
        FeedbackSheet(
            item = feedbackItem,
            onDismiss = { feedbackIndex = null },
            onSave = { feedback ->
                vm.saveFeedback(feedbackIndex ?: 0, feedback)
                feedbackIndex = null
            },
            onSkip = {
                vm.setItemDone(feedbackIndex ?: 0, true)
                feedbackIndex = null
            }
        )
    }

    if (showAdd) {
        ExercisePickerSheet(
            state = state,
            onDismiss = { showAdd = false },
            onPick = { exercise ->
                vm.addExercise(exercise.id)
                showAdd = false
            },
            onCreate = { name ->
                vm.createCustomExercise(name, "Грудь", true)
                showAdd = false
            }
        )
    }

    val removeTarget = removeIndex?.let { session.items.getOrNull(it) }
    if (removeIndex != null && removeTarget != null) {
        ConfirmDialog(
            title = "Убрать упражнение?",
            text = removeTarget.name + " и его подходы исчезнут из тренировки",
            confirmText = "Убрать",
            onConfirm = {
                vm.removeItem(removeIndex ?: 0)
                removeIndex = null
            },
            onDismiss = { removeIndex = null }
        )
    }
}

@Composable
private fun TimerCell(
    label: String,
    value: String,
    running: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
        Text(label, style = T.Label)
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                value,
                style = T.MonoHero.copy(
                    fontSize = 21.sp,
                    color = if (running) C.Text else C.Text2
                ),
                maxLines = 1
            )
            Spacer(Modifier.weight(1f))
            TimerToggle(running = running, onClick = onClick)
        }
    }
}

@Composable
private fun SummaryCell(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = T.MonoValue, maxLines = 1)
        Spacer(Modifier.height(2.dp))
        Text(label, style = T.Tiny.copy(fontSize = 9.sp, letterSpacing = 0.5.sp), maxLines = 1)
    }
}

@Composable
private fun ItemCard(
    item: WorkoutItem,
    index: Int,
    sessionId: String,
    sessions: List<WorkoutSession>,
    vm: AppViewModel,
    onFeedback: () -> Unit,
    onRemove: () -> Unit
) {
    val record = Stats.personalRecord(sessions, item.exId, sessionId)
    val best = item.bestWeightSet
    val isRecord = record != null && best != null &&
        (best.weight > record.weight || (best.weight == record.weight && best.reps >= record.reps))

    PodhodCard {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(item.name, style = T.BodyStrong)
                Spacer(Modifier.height(3.dp))
                GroupRow(item.group)
                val tags = ArrayList<Pair<String, Boolean>>()
                if (isRecord) tags.add("рекорд" to true)
                if (item.done) tags.add("готово" to false)
                val feedback = item.feedback
                if (feedback != null) {
                    tags.add(feedback.failureText to false)
                    tags.add(feedback.soreness.toString() + "/5" to false)
                    if (feedback.pain) tags.add("дискомфорт" to true)
                }
                if (tags.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        tags.forEach { (text, accent) ->
                            Tag(text, accent = accent)
                        }
                    }
                }
            }
            IconAction(
                painter = painterResource(R.drawable.ic_close),
                contentDescription = "Убрать упражнение",
                onClick = onRemove,
                iconSize = 18.dp
            )
        }

        if (item.sets.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "№",
                    style = T.Label.copy(fontSize = 10.sp, letterSpacing = 0.6.sp),
                    modifier = Modifier.width(22.dp),
                    textAlign = TextAlign.Center
                )
                Text(
                    "ВЕС",
                    style = T.Label.copy(fontSize = 10.sp, letterSpacing = 0.6.sp),
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center
                )
                Text(
                    "ПОВТ.",
                    style = T.Label.copy(fontSize = 10.sp, letterSpacing = 0.6.sp),
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.width(44.dp))
            }
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item.sets.forEachIndexed { setIndex, set ->
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            (setIndex + 1).toString(),
                            style = T.Mono.copy(color = C.Text3),
                            modifier = Modifier.width(22.dp),
                            textAlign = TextAlign.Center
                        )
                        PodhodField(
                            value = set.w,
                            onValueChange = { vm.updateSetWeight(index, setIndex, it) },
                            placeholder = "-",
                            modifier = Modifier.weight(1f),
                            keyboardType = KeyboardType.Decimal,
                            textStyle = T.MonoValue,
                            textAlign = TextAlign.Center,
                            minHeight = 44.dp
                        )
                        PodhodField(
                            value = set.r,
                            onValueChange = { vm.updateSetReps(index, setIndex, it) },
                            placeholder = "-",
                            modifier = Modifier.weight(1f),
                            keyboardType = KeyboardType.Number,
                            textStyle = T.MonoValue,
                            textAlign = TextAlign.Center,
                            minHeight = 44.dp
                        )
                        CheckSquare(
                            done = set.done,
                            onClick = { vm.toggleSet(index, setIndex) }
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuietButton("+ подход", { vm.addSet(index) })
            if (item.sets.size > 1) {
                QuietButton("- подход", { vm.removeSet(index) })
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            PrimaryButton(
                text = if (item.done) "Изменить оценку" else "Упражнение готово",
                onClick = onFeedback,
                modifier = Modifier.weight(1f)
            )
            if (item.volume > 0) {
                Spacer(Modifier.width(10.dp))
                TonnageBadge(spaceNum(item.volume) + " кг")
            }
        }
    }
}

@Composable
private fun FinishSheet(
    session: WorkoutSession,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var note by remember(session.id) { mutableStateOf(session.note) }
    BottomSheet(onDismiss) {
        SheetTitle("Закончить тренировку?")
        Text(
            exWord(session.items.size) + " · " + spaceNum(session.volume) + " кг тоннаж",
            style = T.Body2
        )
        Spacer(Modifier.height(14.dp))
        FieldLabel("ЗАМЕТКА")
        Spacer(Modifier.height(8.dp))
        PodhodField(
            value = note,
            onValueChange = { note = it },
            placeholder = "Как самочувствие?",
            singleLine = false,
            minHeight = 72.dp
        )
        Spacer(Modifier.height(14.dp))
        PrimaryButton(
            "Сохранить тренировку",
            { onConfirm(note) },
            Modifier.fillMaxWidth()
        )
        TextAction("Отмена", onDismiss, Modifier.fillMaxWidth())
    }
}

@Composable
private fun FeedbackSheet(
    item: WorkoutItem,
    onDismiss: () -> Unit,
    onSave: (Feedback) -> Unit,
    onSkip: () -> Unit
) {
    val initial = item.feedback ?: Feedback()
    var failure by remember(item.pos) { mutableStateOf(initial.failure) }
    var soreness by remember(item.pos) { mutableStateOf(initial.soreness.coerceIn(1, 5)) }
    var pain by remember(item.pos) { mutableStateOf(initial.pain) }
    var note by remember(item.pos) { mutableStateOf(initial.note) }

    BottomSheet(onDismiss) {
        SheetTitle(item.name + " · как прошло?")
        FieldLabel("ДОШЁЛ ДО ОТКАЗА?")
        Spacer(Modifier.height(8.dp))
        Segmented(
            options = listOf(
                "no" to "С запасом",
                "almost" to "Почти",
                "yes" to "До отказа"
            ),
            selected = failure,
            onSelect = { failure = it }
        )
        Spacer(Modifier.height(16.dp))
        FieldLabel("ЧУВСТВИТЕЛЬНОСТЬ МЫШЦ (1-5)", trailing = "$soreness / 5")
        Slider(
            value = soreness.toFloat(),
            onValueChange = { soreness = it.roundToInt().coerceIn(1, 5) },
            valueRange = 1f..5f,
            steps = 3,
            colors = SliderDefaults.colors(
                thumbColor = C.Accent,
                activeTrackColor = C.Accent,
                inactiveTrackColor = C.Surface3
            ),
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
        )
        Spacer(Modifier.height(8.dp))
        FieldLabel("ДИСКОМФОРТ ИЛИ БОЛЬ?")
        Spacer(Modifier.height(8.dp))
        Segmented(
            options = listOf("no" to "Нет", "yes" to "Есть"),
            selected = if (pain) "yes" else "no",
            onSelect = { pain = it == "yes" }
        )
        Spacer(Modifier.height(16.dp))
        FieldLabel("ЗАМЕТКА")
        Spacer(Modifier.height(8.dp))
        PodhodField(
            value = note,
            onValueChange = { note = it },
            placeholder = "Например: локоть слева"
        )
        Spacer(Modifier.height(14.dp))
        PrimaryButton(
            "Сохранить и закрыть упражнение",
            {
                onSave(
                    Feedback(
                        failure = failure,
                        soreness = soreness,
                        pain = pain,
                        note = note.trim().take(200)
                    )
                )
            },
            Modifier.fillMaxWidth()
        )
        TextAction("Пропустить опрос", onSkip, Modifier.fillMaxWidth())
    }
}

@Composable
private fun ExercisePickerSheet(
    state: AppUiState,
    onDismiss: () -> Unit,
    onPick: (Exercise) -> Unit,
    onCreate: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val clean = query.trim().lowercase()
    val list = state.data.exercises.filter { exercise ->
        clean.isEmpty() || (exercise.name + " " + exercise.alt).lowercase().contains(clean)
    }

    BottomSheet(onDismiss) {
        SheetTitle("Добавить упражнение")
        SearchField(query, { query = it }, "Начни вводить название")
        Spacer(Modifier.height(10.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 360.dp)
                .verticalScroll(rememberScrollState())
        ) {
            if (list.isEmpty()) {
                EmptyText("Ничего не найдено")
            }
            list.forEach { exercise ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onPick(exercise) }
                        .padding(vertical = 10.dp, horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(exercise.name, style = T.Body)
                        Spacer(Modifier.height(2.dp))
                        GroupRow(exercise.group, if (exercise.custom) "своё" else null)
                    }
                    Text("+", style = T.Body.copy(color = C.Text3))
                }
                HLine()
            }
        }
        val exact = state.data.exercises.any { it.name.equals(query.trim(), ignoreCase = true) }
        if (query.trim().isNotEmpty() && !exact) {
            Spacer(Modifier.height(10.dp))
            PrimaryButton(
                "Создать «" + query.trim() + "»",
                { onCreate(query.trim()) },
                Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.height(4.dp))
        TextAction("Закрыть", onDismiss, Modifier.fillMaxWidth())
    }
}

private fun templateLine(session: WorkoutSession): String {
    val volume = "тоннаж " + fmtNum(session.volume) + " кг"
    return session.template + " · " + volume
}
