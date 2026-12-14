package dev.nikk.podhod.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nikk.podhod.AppUiState
import dev.nikk.podhod.AppViewModel
import dev.nikk.podhod.R
import dev.nikk.podhod.data.ACTIVITY_KINDS
import dev.nikk.podhod.data.Stats
import dev.nikk.podhod.data.WeightEntry
import dev.nikk.podhod.ui.components.BottomSheet
import dev.nikk.podhod.ui.components.ChartPoint
import dev.nikk.podhod.ui.components.ConfirmDialog
import dev.nikk.podhod.ui.components.EmptyText
import dev.nikk.podhod.ui.components.FieldLabel
import dev.nikk.podhod.ui.components.GhostButton
import dev.nikk.podhod.ui.components.HLine
import dev.nikk.podhod.ui.components.HintText
import dev.nikk.podhod.ui.components.IconAction
import dev.nikk.podhod.ui.components.LineChart
import dev.nikk.podhod.ui.components.PodhodCard
import dev.nikk.podhod.ui.components.PodhodField
import dev.nikk.podhod.ui.components.PrimaryButton
import dev.nikk.podhod.ui.components.QuietButton
import dev.nikk.podhod.ui.components.ScreenFooter
import dev.nikk.podhod.ui.components.SectionLabel
import dev.nikk.podhod.ui.components.SheetTitle
import dev.nikk.podhod.ui.components.StatTile
import dev.nikk.podhod.ui.components.Tag
import dev.nikk.podhod.ui.components.TextAction
import dev.nikk.podhod.ui.components.dateFieldText
import dev.nikk.podhod.ui.components.showDatePickerDialog
import dev.nikk.podhod.ui.theme.C
import dev.nikk.podhod.ui.theme.T
import dev.nikk.podhod.util.cleanDecimalInput
import dev.nikk.podhod.util.cleanIntInput
import dev.nikk.podhod.util.dayMonth
import dev.nikk.podhod.util.fmtNum
import dev.nikk.podhod.util.humanDateLong
import dev.nikk.podhod.util.isoDaysAgo
import dev.nikk.podhod.util.spaceNum
import dev.nikk.podhod.util.todayIso
import kotlin.math.abs

@Composable
fun BodyScreen(state: AppUiState, vm: AppViewModel, onRequestStepsPermission: () -> Unit) {
    val context = LocalContext.current
    var weightText by remember { mutableStateOf("") }
    var weightDate by rememberSaveable { mutableStateOf(todayIso()) }
    var showActivity by remember { mutableStateOf(false) }
    var deleteWeight by remember { mutableStateOf<WeightEntry?>(null) }
    var deleteActivityId by remember { mutableStateOf<String?>(null) }
    var deleteActivityTitle by remember { mutableStateOf("") }

    val weights = state.data.weightsSorted()
    val lastWeight = weights.lastOrNull()
    val monthWeights = Stats.weightsSince(weights, 30)
    val weightDelta = Stats.weightDelta(weights, 30)
    val goal = state.settings.goalKg
    val steps = state.steps

    val today = todayIso()
    val weekFrom = isoDaysAgo(6)
    val todayActivities = Stats.activitiesOn(state.data.activities, today)
    val weekActivities = Stats.activityRange(state.data.activities, weekFrom)
    val stepsToday = todayActivities.sumOf { it.steps }
    val minutesToday = todayActivities.sumOf { it.minutes }
    val stepsWeek = weekActivities.sumOf { it.steps }
    val allActivities = state.data.activitiesByDateDesc()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Column {
                Text("Тело", style = T.Title)
                Spacer(Modifier.height(2.dp))
                Text("вес и повседневная активность", style = T.Small)
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel("ВЕС")
                PodhodCard {
                    if (lastWeight != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(fmtNum(lastWeight.kg), style = T.MonoHero)
                                    Text(
                                        " кг",
                                        style = T.Small,
                                        modifier = Modifier.padding(bottom = 4.dp, start = 2.dp)
                                    )
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(humanDateLong(lastWeight.date), style = T.Small)
                            }
                            if (monthWeights.size > 1 && weightDelta != null) {
                                Tag(
                                    text = (if (weightDelta > 0) "+" else if (weightDelta < 0) "-" else "") +
                                        fmtNum(abs(weightDelta)) + " кг за 30 дней",
                                    accent = abs(weightDelta) >= 0.1
                                )
                            } else {
                                Tag("нужно второе измерение")
                            }
                        }
                    } else {
                        EmptyText("Пока нет измерений")
                    }

                    Spacer(Modifier.height(10.dp))
                    if (monthWeights.size >= 2) {
                        LineChart(
                            points = monthWeights.map { ChartPoint(it.date, it.kg) },
                            goal = goal,
                            tooltip = fmtNum(monthWeights.last().kg) + " кг, " +
                                dayMonth(monthWeights.last().date)
                        )
                        val minWeight = monthWeights.minOf { it.kg }
                        val maxWeight = monthWeights.maxOf { it.kg }
                        HintText(
                            "мин " + fmtNum(minWeight) + " кг, макс " + fmtNum(maxWeight) + " кг" +
                                if (goal != null) " · цель " + fmtNum(goal) + " кг пунктиром" else ""
                        )
                    } else {
                        EmptyText("Нужно минимум два измерения")
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PodhodField(
                            value = weightText,
                            onValueChange = { weightText = cleanDecimalInput(it) },
                            placeholder = "кг",
                            modifier = Modifier.width(96.dp),
                            keyboardType = KeyboardType.Decimal,
                            textStyle = T.MonoValue,
                            textAlign = TextAlign.Center
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(C.Surface2)
                                .border(1.dp, C.LineStrong, RoundedCornerShape(12.dp))
                                .clickable {
                                    showDatePickerDialog(context, weightDate) { picked ->
                                        weightDate = picked
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                dateFieldText(weightDate),
                                style = T.Mono.copy(color = C.Text, fontSize = 12.sp)
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    PrimaryButton(
                        "Записать",
                        {
                            if (vm.saveWeight(weightText, weightDate)) {
                                weightText = ""
                            }
                        },
                        Modifier.fillMaxWidth()
                    )
                    HintText("Запись за тот же день заменит прежний вес")

                    if (weights.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        weights.reversed().take(4).forEach { entry ->
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(fmtNum(entry.kg) + " кг", style = T.BodyStrong)
                                    Text(humanDateLong(entry.date), style = T.Small)
                                }
                                IconAction(
                                    painter = painterResource(R.drawable.ic_close),
                                    contentDescription = "Удалить измерение",
                                    onClick = { deleteWeight = entry },
                                    iconSize = 18.dp
                                )
                            }
                            HLine()
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel("АКТИВНОСТИ")
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StatTile(
                            value = spaceNum(stepsToday.toDouble()),
                            label = "шаги сегодня",
                            modifier = Modifier.weight(1f)
                        )
                        StatTile(
                            value = spaceNum(minutesToday.toDouble()),
                            label = "минуты сегодня",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StatTile(
                            value = spaceNum(stepsWeek.toDouble()),
                            label = "шаги за 7 дней",
                            modifier = Modifier.weight(1f)
                        )
                        StatTile(
                            value = weekActivities.size.toString(),
                            label = "активностей за 7 дней",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                PrimaryButton("+ Активность", { showActivity = true }, Modifier.fillMaxWidth())

                PodhodCard {
                    Text("ШАГИ С ТЕЛЕФОНА", style = T.Label)
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(spaceNum(steps.steps.toDouble()), style = T.MonoStat)
                        Text(
                            " шагов сегодня",
                            style = T.Small,
                            modifier = Modifier.padding(bottom = 3.dp, start = 4.dp)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    when {
                        !steps.available -> Text("Датчик шагов недоступен", style = T.Body2)
                        !steps.permissionGranted -> {
                            Text("Нужен доступ к данным о физической активности", style = T.Body2)
                            Spacer(Modifier.height(8.dp))
                            GhostButton(
                                "Разрешить доступ к шагам",
                                onRequestStepsPermission,
                                Modifier.fillMaxWidth()
                            )
                        }

                        else -> Text("Датчик активен, данные обновляются", style = T.Body2)
                    }
                    Spacer(Modifier.height(10.dp))
                    HintText("Шаги автоматически попадают в активности за сегодня")
                }

                PodhodCard {
                    if (allActivities.isEmpty()) {
                        EmptyText("Пока нет активностей")
                    } else {
                        allActivities.take(10).forEach { activity ->
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(activity.kind, style = T.BodyStrong)
                                    Text(
                                        activitySubtitle(activity),
                                        style = T.Small
                                    )
                                }
                                IconAction(
                                    painter = painterResource(R.drawable.ic_close),
                                    contentDescription = "Удалить активность",
                                    onClick = {
                                        deleteActivityId = activity.id
                                        deleteActivityTitle = activity.kind + " за " +
                                            humanDateLong(activity.date)
                                    },
                                    iconSize = 18.dp
                                )
                            }
                            HLine()
                        }
                    }
                }
            }
        }

        item { ScreenFooter() }
    }

    if (showActivity) {
        ActivitySheet(
            onDismiss = { showActivity = false },
            onSave = { kind, minutes, stepCount, km, note ->
                val ok = vm.addActivity(kind, minutes, stepCount, km, note)
                if (ok) showActivity = false
                ok
            }
        )
    }

    val weightTarget = deleteWeight
    if (weightTarget != null) {
        ConfirmDialog(
            title = "Удалить измерение?",
            text = fmtNum(weightTarget.kg) + " кг за " + humanDateLong(weightTarget.date),
            onConfirm = {
                vm.deleteWeight(weightTarget.id)
                deleteWeight = null
            },
            onDismiss = { deleteWeight = null }
        )
    }

    val activityId = deleteActivityId
    if (activityId != null) {
        ConfirmDialog(
            title = "Удалить активность?",
            text = deleteActivityTitle,
            onConfirm = {
                vm.deleteActivity(activityId)
                deleteActivityId = null
            },
            onDismiss = { deleteActivityId = null }
        )
    }
}

private fun activitySubtitle(activity: dev.nikk.podhod.data.ActivityEntry): String {
    val parts = ArrayList<String>()
    parts.add(humanDateLong(activity.date))
    if (activity.minutes > 0) parts.add(spaceNum(activity.minutes.toDouble()) + " мин")
    if (activity.steps > 0) parts.add(spaceNum(activity.steps.toDouble()) + " шагов")
    if (activity.km > 0) parts.add(fmtNum(activity.km) + " км")
    if (activity.note.isNotBlank()) parts.add(activity.note)
    return parts.joinToString(" · ")
}

@Composable
private fun ActivitySheet(
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String) -> Boolean
) {
    var kind by remember { mutableStateOf(ACTIVITY_KINDS.first()) }
    var minutes by remember { mutableStateOf("") }
    var steps by remember { mutableStateOf("") }
    var km by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    BottomSheet(onDismiss) {
        SheetTitle("Активность")
        FieldLabel("ВИД")
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ACTIVITY_KINDS.take(3).forEach { item ->
                QuietButton(item, { kind = item }, active = kind == item, modifier = Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ACTIVITY_KINDS.drop(3).forEach { item ->
                QuietButton(item, { kind = item }, active = kind == item, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.weight(1f))
        }
        Spacer(Modifier.height(14.dp))
        FieldLabel("МИНУТЫ")
        Spacer(Modifier.height(8.dp))
        PodhodField(
            value = minutes,
            onValueChange = { minutes = cleanIntInput(it, 3) },
            placeholder = "40",
            keyboardType = KeyboardType.Number,
            textStyle = T.MonoValue
        )
        Spacer(Modifier.height(12.dp))
        FieldLabel("ШАГИ", trailing = "можно оставить пустым")
        Spacer(Modifier.height(8.dp))
        PodhodField(
            value = steps,
            onValueChange = { steps = cleanIntInput(it, 6) },
            placeholder = "4200",
            keyboardType = KeyboardType.Number,
            textStyle = T.MonoValue
        )
        Spacer(Modifier.height(12.dp))
        FieldLabel("КИЛОМЕТРЫ")
        Spacer(Modifier.height(8.dp))
        PodhodField(
            value = km,
            onValueChange = { km = cleanDecimalInput(it) },
            placeholder = "3,1",
            keyboardType = KeyboardType.Decimal,
            textStyle = T.MonoValue
        )
        Spacer(Modifier.height(12.dp))
        FieldLabel("ЗАМЕТКА")
        Spacer(Modifier.height(8.dp))
        PodhodField(
            value = note,
            onValueChange = { note = it.take(120) },
            placeholder = "Например: до парка и обратно"
        )
        Spacer(Modifier.height(16.dp))
        PrimaryButton(
            "Сохранить",
            { onSave(kind, minutes, steps, km, note) },
            Modifier.fillMaxWidth()
        )
        TextAction("Отмена", onDismiss, Modifier.fillMaxWidth())
    }
}
