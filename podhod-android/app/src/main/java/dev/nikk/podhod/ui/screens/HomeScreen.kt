package dev.nikk.podhod.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nikk.podhod.AppUiState
import dev.nikk.podhod.data.DataBundle
import dev.nikk.podhod.data.ScheduleDay
import dev.nikk.podhod.data.Stats
import dev.nikk.podhod.data.Template
import dev.nikk.podhod.data.WorkoutSession
import dev.nikk.podhod.ui.components.GhostButton
import dev.nikk.podhod.ui.components.HLine
import dev.nikk.podhod.ui.components.PodhodCard
import dev.nikk.podhod.ui.components.PrimaryButton
import dev.nikk.podhod.ui.components.QuietButton
import dev.nikk.podhod.ui.components.ScreenFooter
import dev.nikk.podhod.ui.components.SectionLabel
import dev.nikk.podhod.ui.components.TextAction
import dev.nikk.podhod.ui.components.TimerToggle
import dev.nikk.podhod.ui.components.WeekStrip
import dev.nikk.podhod.ui.components.rememberNowTicker
import dev.nikk.podhod.ui.theme.C
import dev.nikk.podhod.ui.theme.MonoFont
import dev.nikk.podhod.ui.theme.T
import dev.nikk.podhod.util.DAY_SHORT
import dev.nikk.podhod.util.currentHour
import dev.nikk.podhod.util.dayOfWeekMonFirst
import dev.nikk.podhod.util.exWord
import dev.nikk.podhod.util.fmtNum
import dev.nikk.podhod.util.greeting
import dev.nikk.podhod.util.hhmm
import dev.nikk.podhod.util.humanDate
import dev.nikk.podhod.util.humanDateLong
import dev.nikk.podhod.util.setWord
import dev.nikk.podhod.util.spaceNum
import dev.nikk.podhod.util.todayIso
import dev.nikk.podhod.util.workoutWord

@Composable
fun HomeScreen(
    state: AppUiState,
    onStartEmpty: () -> Unit,
    onStartTemplate: (String) -> Unit,
    onRepeat: (String) -> Unit,
    onOpenWorkout: () -> Unit,
    onFinishRequest: () -> Unit,
    onOpenDetail: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onToggleTimer: () -> Unit,
    onRequestStepsPermission: () -> Unit
) {
    val now = rememberNowTicker()
    val data = state.data
    val today = todayIso()
    val dow = dayOfWeekMonFirst()
    val plan = data.scheduleFor(dow)
    val next = data.nextPlanned(dow)
    val active = state.active
    val lastFinished = state.lastFinished
    val week = Stats.week(data.sessions)
    val records = Stats.monthRecords(data.sessions, 3)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            Column {
                Text(humanDateLong(today).uppercase(), style = T.Label)
                Spacer(Modifier.height(6.dp))
                Text(greeting(currentHour(), state.settings.name), style = T.Hero)
            }
        }

        item {
            when {
                active != null -> ActiveSessionCard(
                    session = active,
                    now = now,
                    onOpenWorkout = onOpenWorkout,
                    onFinishRequest = onFinishRequest,
                    onToggleTimer = onToggleTimer
                )

                plan != null -> PlanCard(
                    plan = plan,
                    template = templateForPlan(data, plan),
                    templates = data.templates,
                    onStartEmpty = onStartEmpty,
                    onStartTemplate = onStartTemplate,
                    onOpenSettings = onOpenSettings
                )

                else -> RestCard(
                    next = next,
                    templates = data.templates,
                    onStartEmpty = onStartEmpty,
                    onStartTemplate = onStartTemplate,
                    onOpenSettings = onOpenSettings
                )
            }
        }

        if (!state.hasWorkouts && active == null) {
            item { OnboardingCard(onOpenSettings) }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel("НЕДЕЛЯ", trailing = spaceNum(week.total) + " кг")
                PodhodCard {
                    WeekStrip(week.days)
                    Spacer(Modifier.height(12.dp))
                    HLine()
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(workoutWord(week.count).uppercase(), style = T.Label)
                        Spacer(Modifier.weight(1f))
                        val delta = week.deltaPercent
                        Text(
                            text = when {
                                delta != null -> (if (delta >= 0) "+" else "-") +
                                    Math.abs(delta) + "% к прошлой"
                                week.count > 0 -> "первая неделя"
                                else -> "можно начать сегодня"
                            },
                            style = T.Tiny.copy(
                                fontFamily = MonoFont,
                                color = if (delta != null && delta >= 0) C.Accent else C.Text2
                            )
                        )
                    }
                }
            }
        }

        item {
            val steps = state.steps
            PodhodCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("ШАГИ СЕГОДНЯ", style = T.Label)
                        Spacer(Modifier.height(6.dp))
                        Text(spaceNum(steps.steps.toDouble()), style = T.MonoStat)
                    }
                    if (!steps.permissionGranted) {
                        TextAction("Разрешить", onRequestStepsPermission)
                    }
                }
                when {
                    !steps.available -> {
                        Spacer(Modifier.height(8.dp))
                        Text("Датчик шагов недоступен", style = T.Body2)
                    }

                    !steps.permissionGranted -> {
                        Spacer(Modifier.height(8.dp))
                        Text("Нужен доступ к физической активности", style = T.Body2)
                    }

                    steps.steps == 0 -> {
                        Spacer(Modifier.height(8.dp))
                        Text("Пройдись с открытым приложением, счёт начнётся с первого шага", style = T.Body2)
                    }
                }
            }
        }

        if (lastFinished != null) {
            item {
                LastWorkoutCard(
                    session = lastFinished,
                    onRepeat = onRepeat,
                    onOpenDetail = onOpenDetail
                )
            }
        }

        if (records.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionLabel("РЕКОРДЫ ЗА МЕСЯЦ", trailing = "1ПМ")
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        records.forEach { record ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(record.name, style = T.Body)
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        fmtNum(record.weight) + " кг × " + fmtNum(record.reps),
                                        style = T.Mono.copy(fontSize = 11.sp)
                                    )
                                }
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(
                                        Math.round(record.oneRm).toString(),
                                        style = T.MonoValue
                                    )
                                    Text(
                                        " кг",
                                        style = T.Tiny,
                                        modifier = Modifier.padding(bottom = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item { ScreenFooter() }
    }
}

@Composable
private fun ActiveSessionCard(
    session: WorkoutSession,
    now: Long,
    onOpenWorkout: () -> Unit,
    onFinishRequest: () -> Unit,
    onToggleTimer: () -> Unit
) {
    PodhodCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("ИДЁТ ТРЕНИРОВКА", style = T.Label)
            Spacer(Modifier.weight(1f))
            Text(hhmm(session.elapsedMs(now)), style = T.MonoHero)
            Spacer(Modifier.width(8.dp))
            TimerToggle(running = session.timerRunning, onClick = onToggleTimer)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            exWord(session.items.size) + " · " + setWord(session.setsDone) +
                " · " + fmtNum(session.volume) + " кг" +
                if (!session.timerRunning) " · на паузе" else "",
            style = T.Body2
        )
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryButton("Продолжить", onOpenWorkout, Modifier.weight(1f))
            GhostButton("Закончить", onFinishRequest)
        }
    }
}

@Composable
private fun PlanCard(
    plan: ScheduleDay,
    template: Template?,
    templates: List<Template>,
    onStartEmpty: () -> Unit,
    onStartTemplate: (String) -> Unit,
    onOpenSettings: () -> Unit
) {
    PodhodCard {
        Text("ПЛАН НА СЕГОДНЯ", style = T.Label)
        Spacer(Modifier.height(6.dp))
        Text(plan.title.ifBlank { "Тренировка" }, style = T.Hero)
        Spacer(Modifier.height(8.dp))
        Text(plan.from + " - " + plan.to, style = T.Mono)
        if (template != null) {
            Spacer(Modifier.height(6.dp))
            Text(exWord(template.items.size), style = T.Body2)
        }
        Spacer(Modifier.height(14.dp))
        PrimaryButton(
            text = "Начать",
            onClick = { if (template != null) onStartTemplate(template.id) else onStartEmpty() },
            modifier = Modifier.fillMaxWidth()
        )
        val quick = templates.filter { it.id != template?.id }
        if (quick.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quick.forEach { item ->
                    QuietButton(item.name, { onStartTemplate(item.id) })
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        TextAction("Изменить расписание", onOpenSettings)
    }
}

@Composable
private fun RestCard(
    next: ScheduleDay?,
    templates: List<Template>,
    onStartEmpty: () -> Unit,
    onStartTemplate: (String) -> Unit,
    onOpenSettings: () -> Unit
) {
    PodhodCard {
        Text("СЕГОДНЯ", style = T.Label)
        Spacer(Modifier.height(6.dp))
        Text("Отдых", style = T.Hero)
        Spacer(Modifier.height(8.dp))
        if (next != null) {
            Text(
                "Следующая: " + DAY_SHORT[next.dow - 1] + ", " + next.from + " - " + next.to +
                    if (next.title.isNotBlank()) " · " + next.title else "",
                style = T.Body2
            )
        } else {
            Text("Расписание не задано, но это не повод пропускать", style = T.Body2)
        }
        Spacer(Modifier.height(14.dp))
        PrimaryButton("Начать всё равно", onStartEmpty, Modifier.fillMaxWidth())
        if (templates.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                templates.forEach { item ->
                    QuietButton(item.name, { onStartTemplate(item.id) })
                }
            }
        }
        if (next == null) {
            Spacer(Modifier.height(4.dp))
            TextAction("Настроить расписание", onOpenSettings)
        }
    }
}

@Composable
private fun OnboardingCard(onOpenSettings: () -> Unit) {
    PodhodCard {
        Text("ПЕРВЫЕ ШАГИ", style = T.Label)
        Spacer(Modifier.height(12.dp))
        OnboardingStep("1", "Укажи имя и дни тренировок в настройках")
        OnboardingStep("2", "Начни тренировку и отмечай подходы")
        OnboardingStep("3", "Смотри прогресс, рекорды, вес и активности")
        Spacer(Modifier.height(4.dp))
        TextAction("Открыть настройки", onOpenSettings)
    }
}

@Composable
private fun OnboardingStep(number: String, text: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.Top) {
        Text(
            number,
            style = T.Mono.copy(color = C.Accent, fontSize = 13.sp, fontWeight = FontWeight.Medium),
            modifier = Modifier.width(24.dp)
        )
        Text(text, style = T.Body2, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun LastWorkoutCard(
    session: WorkoutSession,
    onRepeat: (String) -> Unit,
    onOpenDetail: (String) -> Unit
) {
    PodhodCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("ПРОШЛАЯ ТРЕНИРОВКА", style = T.Label)
            Spacer(Modifier.weight(1f))
            Text(spaceNum(session.volume), style = T.MonoStat)
            Text(" кг", style = T.Tiny, modifier = Modifier.padding(bottom = 3.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(
            humanDate(session.date) + " · " + exWord(session.items.size) + " · " +
                setWord(session.setsDone),
            style = T.Body2
        )
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryButton("Повторить", { onRepeat(session.id) }, Modifier.weight(1f))
            GhostButton("Смотреть", { onOpenDetail(session.id) })
        }
    }
}

private fun templateForPlan(data: DataBundle, plan: ScheduleDay): Template? {
    val title = plan.title.trim().lowercase()
    if (title.isBlank()) return null
    return data.templates.firstOrNull { it.name.trim().lowercase() == title }
}
