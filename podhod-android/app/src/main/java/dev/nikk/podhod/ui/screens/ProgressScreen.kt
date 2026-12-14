package dev.nikk.podhod.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.unit.sp
import dev.nikk.podhod.AppUiState
import dev.nikk.podhod.AppViewModel
import dev.nikk.podhod.data.Stats
import dev.nikk.podhod.ui.components.BottomSheet
import dev.nikk.podhod.ui.components.ChartPoint
import dev.nikk.podhod.ui.components.ChevronRight
import dev.nikk.podhod.ui.components.EmptyText
import dev.nikk.podhod.ui.components.GroupVolumeRow
import dev.nikk.podhod.ui.components.LineChart
import dev.nikk.podhod.ui.components.PodhodCard
import dev.nikk.podhod.ui.components.ScreenFooter
import dev.nikk.podhod.ui.components.SheetTitle
import dev.nikk.podhod.data.CoachPeriod
import dev.nikk.podhod.data.CoachState
import dev.nikk.podhod.ui.components.HintText
import dev.nikk.podhod.ui.components.PrimaryButton
import dev.nikk.podhod.ui.components.SectionLabel
import dev.nikk.podhod.ui.components.Segmented
import dev.nikk.podhod.ui.components.Tag
import dev.nikk.podhod.ui.components.TextAction
import dev.nikk.podhod.ui.components.StatTile
import dev.nikk.podhod.ui.theme.C
import dev.nikk.podhod.ui.theme.T
import dev.nikk.podhod.util.coachParagraphs
import dev.nikk.podhod.util.dayMonth
import dev.nikk.podhod.util.fmtNum
import dev.nikk.podhod.util.spaceNum
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun ProgressScreen(state: AppUiState, vm: AppViewModel, onOpenSettings: () -> Unit) {
    val coach by vm.coachState.collectAsStateWithLifecycle()
    val coachConfig by vm.coachConfig.collectAsStateWithLifecycle()
    val used = remember(state.data.sessions) {
        val result = ArrayList<Pair<String, String>>()
        val seen = HashSet<String>()
        state.data.sessions.forEach { session ->
            session.items.forEach { item ->
                if (seen.add(item.exId)) result.add(item.exId to item.name)
            }
        }
        result
    }

    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var pickerOpen by remember { mutableStateOf(false) }
    val currentId = selectedId?.takeIf { id -> used.any { it.first == id } } ?: used.firstOrNull()?.first
    val currentName = used.firstOrNull { it.first == currentId }?.second ?: ""

    if (used.isEmpty() || currentId == null) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Прогресс", style = T.Title)
                    EmptyText("Пока нет данных для графиков. Проведи первую тренировку")
                }
            }
            item {
                CoachCard(
                    coach = coach,
                    configured = coachConfig.ready,
                    onPeriod = { period -> vm.setCoachPeriod(period) },
                    onRun = { vm.runCoach() },
                    onOpenSettings = onOpenSettings
                )
            }
            item { ScreenFooter() }
        }
        return
    }

    val points = Stats.progressPoints(state.data.sessions, currentId)
    val best = points.maxByOrNull { it.oneRm }
    val firstPoint = points.firstOrNull()
    val lastPoint = points.lastOrNull()
    val delta = if (firstPoint != null && lastPoint != null) lastPoint.oneRm - firstPoint.oneRm else 0.0
    val groupVolumes = Stats.groupVolumes(state.data.sessions, 30)
    val maxVolume = groupVolumes.maxOfOrNull { it.volume } ?: 0.0

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(C.Surface)
                    .border(1.dp, C.LineStrong, RoundedCornerShape(12.dp))
                    .clickable { pickerOpen = true }
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(currentName, style = T.BodyStrong, maxLines = 1)
                Spacer(Modifier.weight(1f))
                ChevronRight()
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile(
                        value = best?.let { fmtNum(it.weight) + " кг" } ?: "-",
                        label = "лучший подход",
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        value = best?.let { Math.round(it.oneRm).toString() + " кг" } ?: "-",
                        label = "расчётный 1ПМ",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile(
                        value = points.size.toString(),
                        label = "тренировок",
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        value = (if (delta >= 0) "+" else "-") +
                            abs(delta).roundToInt() + " кг",
                        label = "динамика 1ПМ",
                        modifier = Modifier.weight(1f),
                        accent = delta >= 0
                    )
                }
            }
        }

        item {
            PodhodCard {
                Text("РАСЧЁТНЫЙ 1ПМ ПО ТРЕНИРОВКАМ", style = T.Label)
                Spacer(Modifier.height(10.dp))
                if (points.size < 2) {
                    EmptyText("Нужно минимум две тренировки с этим упражнением")
                } else {
                    LineChart(
                        points = points.map { ChartPoint(it.date, it.oneRm) },
                        tooltip = lastPoint?.let {
                            Math.round(it.oneRm).toString() + " кг, " +
                                fmtNum(it.weight) + " × " + fmtNum(it.reps)
                        }
                    )
                }
            }
        }

        item {
            PodhodCard {
                Text("ОБЪЁМ ПО ГРУППАМ, 30 ДНЕЙ", style = T.Label)
                Spacer(Modifier.height(12.dp))
                if (groupVolumes.isEmpty()) {
                    EmptyText("Нет данных за месяц")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        groupVolumes.forEachIndexed { index, item ->
                            GroupVolumeRow(
                                group = item.group,
                                volumeText = spaceNum(item.volume) + " кг",
                                fraction = if (maxVolume > 0) {
                                    (item.volume / maxVolume).toFloat()
                                } else {
                                    0.04f
                                },
                                leader = index == 0
                            )
                        }
                    }
                }
            }
        }

        item {
            CoachCard(
                coach = coach,
                configured = coachConfig.ready,
                onPeriod = { period -> vm.setCoachPeriod(period) },
                onRun = { vm.runCoach() },
                onOpenSettings = onOpenSettings
            )
        }

        item { ScreenFooter() }
    }

    if (pickerOpen) {
        BottomSheet(onDismiss = { pickerOpen = false }) {
            SheetTitle("Упражнение")
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                used.forEach { (id, name) ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                selectedId = id
                                pickerOpen = false
                            }
                            .padding(vertical = 13.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            name,
                            style = if (id == currentId) {
                                T.BodyStrong.copy(color = C.Accent)
                            } else {
                                T.Body
                            }
                        )
                    }
                }
            }
        }
    }

}

@Composable
private fun CoachCard(
    coach: CoachState,
    configured: Boolean,
    onPeriod: (CoachPeriod) -> Unit,
    onRun: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("ТРЕНЕР", style = T.Label)
            Spacer(Modifier.weight(1f))
            Tag(if (configured) "ИИ" else "не настроен", accent = configured)
        }
        Segmented(
            options = CoachPeriod.entries.map { it.id to it.label },
            selected = coach.period.id,
            onSelect = { id -> onPeriod(CoachPeriod.fromId(id)) }
        )
        PodhodCard {
            when {
                coach.loading -> Text("Думаю...", style = T.Body2)
                coach.hasText -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        coachParagraphs(coach.text).forEach { paragraph ->
                            Text(paragraph, style = T.Body.copy(lineHeight = 20.sp))
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        (if (coach.isAi) "ИИ" else "Разбор") + " · " + coachCaption(coach),
                        style = T.Tiny
                    )
                }
                else -> Text(
                    "Сводка за период и разбор: что идёт хорошо, что подтянуть " +
                        "и что делать на следующей тренировке.",
                    style = T.Body2
                )
            }
            if (coach.error != null) {
                Spacer(Modifier.height(10.dp))
                Text(
                    "ИИ не ответил: " + coach.error,
                    style = T.Body2.copy(color = C.Danger)
                )
            }
            if (!configured) {
                Spacer(Modifier.height(6.dp))
                HintText("Укажи адрес сервера и токен тренера в настройках")
                TextAction("Открыть настройки", onOpenSettings)
            }
            Spacer(Modifier.height(12.dp))
            PrimaryButton(
                text = "Разобрать",
                onClick = onRun,
                modifier = Modifier.fillMaxWidth(),
                enabled = !coach.loading && configured
            )
        }
    }
}

private fun coachCaption(coach: CoachState): String {
    if (coach.date.isBlank()) return "без даты"
    val day = if (coach.date.length >= 10) dayMonth(coach.date) else coach.date
    return if (coach.time.isBlank()) day else day + ", " + coach.time
}
