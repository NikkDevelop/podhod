package dev.nikk.podhod.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nikk.podhod.AppUiState
import dev.nikk.podhod.data.WorkoutItem
import dev.nikk.podhod.data.WorkoutSession
import dev.nikk.podhod.ui.components.EmptyText
import dev.nikk.podhod.ui.components.GroupRow
import dev.nikk.podhod.ui.components.HLine
import dev.nikk.podhod.ui.components.PodhodCard
import dev.nikk.podhod.ui.components.ScreenFooter
import dev.nikk.podhod.ui.components.SectionLabel
import dev.nikk.podhod.ui.components.Tag
import dev.nikk.podhod.ui.components.TextAction
import dev.nikk.podhod.ui.components.TonnageBadge
import dev.nikk.podhod.ui.theme.C
import dev.nikk.podhod.ui.theme.T
import dev.nikk.podhod.util.epochMillis
import dev.nikk.podhod.util.exWord
import dev.nikk.podhod.util.fmtNum
import dev.nikk.podhod.util.hhmm
import dev.nikk.podhod.util.humanDate
import dev.nikk.podhod.util.humanDateLong
import dev.nikk.podhod.util.monthLabel
import dev.nikk.podhod.util.setWord
import dev.nikk.podhod.util.spaceNum

@Composable
fun HistoryScreen(state: AppUiState, onOpenSession: (String) -> Unit) {
    val sessions = state.data.finishedSessions
        .sortedByDescending { epochMillis(it.start) ?: 0L }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Тренировки", style = T.Title)
                Spacer(Modifier.weight(1f))
                Text(sessions.size.toString() + " шт.", style = T.Mono.copy(fontSize = 12.sp))
            }
            Spacer(Modifier.height(12.dp))
        }

        if (sessions.isEmpty()) {
            item { EmptyText("Пока ни одной завершённой тренировки") }
        } else {
            val groups = LinkedHashMap<String, MutableList<WorkoutSession>>()
            sessions.forEach { session ->
                val label = monthLabel(session.date)
                groups.getOrPut(label) { ArrayList() }.add(session)
            }
            groups.forEach { (label, list) ->
                item {
                    Column {
                        Spacer(Modifier.height(10.dp))
                        SectionLabel(label.uppercase())
                        Spacer(Modifier.height(4.dp))
                        HLine()
                        list.forEach { session ->
                            SessionRow(session, onOpenSession)
                        }
                    }
                }
            }
        }

        item { ScreenFooter() }
    }
}

@Composable
private fun SessionRow(session: WorkoutSession, onOpenSession: (String) -> Unit) {
    val duration = session.elapsedMs(System.currentTimeMillis())
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpenSession(session.id) }
                .padding(vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    humanDate(session.date) +
                        if (session.template.isNotBlank()) " · " + session.template else "",
                    style = T.BodyStrong
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    exWord(session.items.size) + " · " + setWord(session.setsDone) +
                        " · " + hhmm(duration),
                    style = T.Small
                )
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text(spaceNum(session.volume), style = T.MonoValue.copy(fontSize = 16.sp))
                Text(
                    " кг",
                    style = T.Tiny,
                    modifier = Modifier.padding(bottom = 2.dp, start = 2.dp)
                )
            }
        }
        HLine()
    }
}

@Composable
fun SessionDetailScreen(state: AppUiState, sessionId: String, onBack: () -> Unit) {
    val session = state.data.sessionById(sessionId)
    if (session == null) {
        Column(
            Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TextAction("← к истории", onBack)
            EmptyText("Тренировка не найдена")
        }
        return
    }

    val duration = session.elapsedMs(System.currentTimeMillis())

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { TextAction("← к истории", onBack) }

        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(humanDate(session.date), style = T.Title)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        hhmm(duration) +
                            if (session.template.isNotBlank()) " · " + session.template else "",
                        style = T.Small
                    )
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(spaceNum(session.volume), style = T.MonoStat)
                    Text(
                        " кг",
                        style = T.Tiny,
                        modifier = Modifier.padding(bottom = 3.dp, start = 2.dp)
                    )
                }
            }
        }

        if (session.note.isNotBlank()) {
            item {
                PodhodCard {
                    Text(humanDateLong(session.date), style = T.Label)
                    Spacer(Modifier.height(6.dp))
                    Text(session.note, style = T.Body)
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                session.items.forEach { item -> DetailItemCard(item) }
            }
        }

        item { ScreenFooter() }
    }
}

@Composable
private fun DetailItemCard(item: WorkoutItem) {
    PodhodCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(item.name, style = T.BodyStrong)
                Spacer(Modifier.height(3.dp))
                GroupRow(item.group)
            }
            if (item.volume > 0) {
                TonnageBadge(spaceNum(item.volume) + " кг")
            }
        }
        if (item.sets.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                item.sets.forEachIndexed { index, set ->
                    val weightText = if (set.weight > 0) fmtNum(set.weight) + " кг × " else ""
                    val repsText = if (set.reps > 0) fmtNum(set.reps) else "-"
                    Text(
                        (index + 1).toString() + ") " + weightText + repsText +
                            if (set.done) " ✓" else "",
                        style = T.Body2.copy(color = C.Text2)
                    )
                }
            }
        }
        val feedback = item.feedback
        if (feedback != null) {
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Tag(feedback.failureText, accent = feedback.failure == "yes")
                Tag("чувствительность " + feedback.soreness + "/5")
                Tag(
                    if (feedback.pain) "был дискомфорт" else "без боли",
                    accent = feedback.pain
                )
            }
            if (feedback.note.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(feedback.note, style = T.Small)
            }
        }
    }
}
