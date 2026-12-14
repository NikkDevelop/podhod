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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nikk.podhod.AppUiState
import dev.nikk.podhod.AppViewModel
import dev.nikk.podhod.R
import dev.nikk.podhod.data.Exercise
import dev.nikk.podhod.data.Groups
import dev.nikk.podhod.data.Stats
import dev.nikk.podhod.ui.components.BottomSheet
import dev.nikk.podhod.ui.components.ConfirmDialog
import dev.nikk.podhod.ui.components.EmptyText
import dev.nikk.podhod.ui.components.FieldLabel
import dev.nikk.podhod.ui.components.GhostButton
import dev.nikk.podhod.ui.components.GroupRow
import dev.nikk.podhod.ui.components.HLine
import dev.nikk.podhod.ui.components.IconAction
import dev.nikk.podhod.ui.components.PodhodField
import dev.nikk.podhod.ui.components.PrimaryButton
import dev.nikk.podhod.ui.components.QuietButton
import dev.nikk.podhod.ui.components.ScreenFooter
import dev.nikk.podhod.ui.components.SearchField
import dev.nikk.podhod.ui.components.SheetTitle
import dev.nikk.podhod.ui.components.TextAction
import dev.nikk.podhod.ui.theme.C
import dev.nikk.podhod.ui.theme.T
import dev.nikk.podhod.util.fmtNum

@Composable
fun ExercisesScreen(state: AppUiState, vm: AppViewModel) {
    var query by rememberSaveable { mutableStateOf("") }
    var group by rememberSaveable { mutableStateOf("") }
    var showNew by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<Exercise?>(null) }

    val cleanQuery = query.trim().lowercase()
    val list = state.data.exercises
        .filter { group.isEmpty() || it.group == group }
        .filter { cleanQuery.isEmpty() || (it.name + " " + it.alt).lowercase().contains(cleanQuery) }
        .sortedWith(compareBy<Exercise> { Groups.ALL.indexOf(it.group) }.thenBy { it.name })

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp)
    ) {
        item {
            SearchField(query, { query = it }, "Поиск упражнения")
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                QuietButton("Все", { group = "" }, active = group.isEmpty())
                Groups.ALL.forEach { name ->
                    QuietButton(name, { group = name }, active = group == name)
                }
            }
            Spacer(Modifier.height(14.dp))
        }

        if (list.isEmpty()) {
            item { EmptyText("Ничего не найдено") }
        } else {
            items(list, key = { it.id }) { exercise ->
                ExerciseRow(
                    exercise = exercise,
                    personalBest = Stats.personalRecord(state.data.sessions, exercise.id),
                    onDelete = { deleteTarget = exercise }
                )
            }
        }

        item {
            Spacer(Modifier.height(16.dp))
            GhostButton(
                "+ Своё упражнение",
                { showNew = true },
                Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            ScreenFooter()
        }
    }

    if (showNew) {
        NewExerciseSheet(
            onDismiss = { showNew = false },
            onSave = { name, selectedGroup ->
                vm.createCustomExercise(name, selectedGroup, false)
                showNew = false
            }
        )
    }

    val target = deleteTarget
    if (target != null) {
        ConfirmDialog(
            title = "Удалить упражнение?",
            text = target.name + " исчезнет из справочника. Записи тренировок останутся.",
            confirmText = "Удалить",
            onConfirm = {
                vm.deleteCustomExercise(target.id)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }
}

@Composable
private fun ExerciseRow(
    exercise: Exercise,
    personalBest: Stats.PersonalRecord?,
    onDelete: () -> Unit
) {
    Column {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(exercise.name, style = T.BodyStrong)
                Spacer(Modifier.height(3.dp))
                GroupRow(exercise.group, if (exercise.custom) "своё" else null)
                if (personalBest != null) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "лучший " + fmtNum(personalBest.weight) + " кг × " +
                            fmtNum(personalBest.reps),
                        style = T.Mono.copy(fontSize = 11.sp)
                    )
                }
            }
            if (exercise.custom) {
                IconAction(
                    painter = painterResource(R.drawable.ic_close),
                    contentDescription = "Удалить упражнение",
                    onClick = onDelete,
                    iconSize = 18.dp
                )
            }
        }
        HLine()
    }
}

@Composable
private fun NewExerciseSheet(
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var group by remember { mutableStateOf(Groups.ALL.first()) }

    BottomSheet(onDismiss) {
        SheetTitle("Новое упражнение")
        FieldLabel("НАЗВАНИЕ")
        Spacer(Modifier.height(8.dp))
        PodhodField(
            value = name,
            onValueChange = { name = it },
            placeholder = "Например: тяга обратным хватом"
        )
        Spacer(Modifier.height(14.dp))
        FieldLabel("ГРУППА МЫШЦ")
        Spacer(Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Groups.ALL.chunked(3).forEach { rowGroups ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    rowGroups.forEach { itemGroup ->
                        QuietButton(
                            text = itemGroup,
                            onClick = { group = itemGroup },
                            active = group == itemGroup
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        PrimaryButton(
            "Добавить в справочник",
            { onSave(name.trim(), group) },
            Modifier.fillMaxWidth(),
            enabled = name.trim().isNotEmpty()
        )
        TextAction("Отмена", onDismiss, Modifier.fillMaxWidth())
    }
}
