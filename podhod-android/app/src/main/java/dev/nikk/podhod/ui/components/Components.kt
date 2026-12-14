package dev.nikk.podhod.ui.components

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nikk.podhod.BuildConfig
import dev.nikk.podhod.R
import dev.nikk.podhod.ui.theme.C
import dev.nikk.podhod.ui.theme.MonoFont
import dev.nikk.podhod.ui.theme.T
import dev.nikk.podhod.util.parseIsoDate
import dev.nikk.podhod.util.timeText
import java.time.LocalDate

/* ------------------------------ Живые часы ------------------------------ */

/** Возвращает текущее время и обновляется раз в секунду для таймеров. */
@Composable
fun rememberNowTicker(): Long {
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            kotlinx.coroutines.delay(1000L)
        }
    }
    return now
}

/* ------------------------------ Бренд и каркас ------------------------------ */

@Composable
fun BrandMark(size: Dp = 32.dp, tint: Color = C.Text) {
    Canvas(Modifier.size(size)) {
        val scale = this.size.width / 24f
        val stroke = 2f * scale
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) {
            drawLine(
                color = tint,
                start = Offset(x1 * scale, y1 * scale),
                end = Offset(x2 * scale, y2 * scale),
                strokeWidth = stroke,
                cap = StrokeCap.Square
            )
        }
        line(5f, 4f, 5f, 20f)
        line(19f, 4f, 19f, 20f)
        line(3f, 7f, 21f, 7f)
        line(9f, 5f, 9f, 9f)
        line(15f, 5f, 15f, 9f)
    }
}

@Composable
fun ScreenHeader(
    elapsed: String?,
    onElapsedClick: () -> Unit,
    onSettings: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BrandMark(32.dp)
        Spacer(Modifier.width(10.dp))
        Column {
            Text("Подход", style = T.Title)
            Text("дневник силовых тренировок", style = T.Tiny)
        }
        Spacer(Modifier.weight(1f))
        if (elapsed != null) {
            Text(
                text = elapsed,
                style = T.Mono,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onElapsedClick)
                    .padding(horizontal = 8.dp, vertical = 8.dp)
            )
        }
        IconAction(
            painter = painterResource(R.drawable.ic_gear),
            contentDescription = "Настройки",
            onClick = onSettings,
            iconSize = 20.dp
        )
    }
}

data class TabItem(val id: String, val label: String, val icon: Int, val iconActive: Int = icon)

val APP_TABS = listOf(
    TabItem("today", "Сегодня", R.drawable.ic_home, R.drawable.ic_home_filled),
    TabItem("history", "История", R.drawable.ic_history),
    TabItem("exercises", "Упражнения", R.drawable.ic_exercises),
    TabItem("progress", "Прогресс", R.drawable.ic_progress),
    TabItem("body", "Тело", R.drawable.ic_body)
)

@Composable
fun BottomTabBar(selected: String?, onSelect: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().background(C.Bg)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(C.Line))
        Row(Modifier.fillMaxWidth().navigationBarsPadding().height(62.dp)) {
            APP_TABS.forEach { tab ->
                val active = selected == tab.id
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable { onSelect(tab.id) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        painter = painterResource(if (active) tab.iconActive else tab.icon),
                        contentDescription = tab.label,
                        tint = if (active) C.Accent else C.Text3,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = tab.label,
                        style = T.Tiny.copy(
                            fontSize = 10.sp,
                            color = if (active) C.Text else C.Text3,
                            fontWeight = if (active) FontWeight.Medium else FontWeight.Normal
                        )
                    )
                }
            }
        }
    }
}

/* ------------------------------ Карточки и текст ------------------------------ */

@Composable
fun PodhodCard(
    modifier: Modifier = Modifier,
    padding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(C.Surface)
            .border(1.dp, C.Line, RoundedCornerShape(16.dp))
            .padding(padding),
        content = content
    )
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, trailing: String? = null) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = T.Label)
        Spacer(Modifier.weight(1f))
        if (trailing != null) {
            Text(trailing, style = T.Tiny)
        }
    }
}

@Composable
fun ScreenTitle(title: String, subtitle: String? = null, action: (@Composable () -> Unit)? = null) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = T.Title)
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = T.Small)
            }
        }
        if (action != null) {
            Spacer(Modifier.width(8.dp))
            action()
        }
    }
}

@Composable
fun SheetTitle(text: String) {
    Text(
        text = text,
        style = T.Title.copy(fontSize = 18.sp),
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
    )
}

@Composable
fun FieldLabel(text: String, trailing: String? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = T.Label)
        Spacer(Modifier.weight(1f))
        if (trailing != null) Text(trailing, style = T.Tiny)
    }
}

@Composable
fun HintText(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = T.Small,
        modifier = modifier.fillMaxWidth().padding(top = 8.dp)
    )
}

@Composable
fun EmptyText(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxWidth().padding(vertical = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = T.Body2.copy(color = C.Text3), textAlign = TextAlign.Center)
    }
}

@Composable
fun HLine(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(C.Line))
}

/* ------------------------------ Кнопки ------------------------------ */

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 44.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (enabled) C.Accent else C.Accent.copy(alpha = 0.35f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            style = T.Button.copy(color = C.AccentInk),
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun GhostButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 44.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(C.Surface2)
            .border(1.dp, C.Line, RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            style = T.Button.copy(color = C.Text, fontWeight = FontWeight.Normal),
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun QuietButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    enabled: Boolean = true
) {
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 40.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) C.Surface3 else C.Surface2)
            .border(1.dp, if (active) C.LineStrong else Color.Transparent, RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            style = T.Tag.copy(
                fontSize = 13.sp,
                color = if (enabled) (if (active) C.Text else C.Text2) else C.Text3
            ),
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

@Composable
fun TextAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = T.Body.copy(color = C.Text2))
    }
}

@Composable
fun IconAction(
    painter: Painter,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = C.Text2,
    size: Dp = 40.dp,
    iconSize: Dp = 20.dp,
    background: Color = Color.Transparent
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(8.dp))
            .background(background)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(painter, contentDescription, tint = tint, modifier = Modifier.size(iconSize))
    }
}

@Composable
fun TimerToggle(running: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(38.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (running) C.Accent else C.Surface2)
            .border(1.dp, if (running) C.Accent else C.LineStrong, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(if (running) R.drawable.ic_pause else R.drawable.ic_play),
            contentDescription = if (running) "Пауза" else "Запустить",
            tint = if (running) C.AccentInk else C.Text,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
fun CheckSquare(done: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (done) C.Accent else C.Surface2)
            .border(1.dp, if (done) C.Accent else C.LineStrong, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_check),
            contentDescription = if (done) "Подход выполнен" else "Отметить подход",
            tint = if (done) C.AccentInk else C.Text3.copy(alpha = 0.55f),
            modifier = Modifier.size(20.dp)
        )
    }
}

/* ------------------------------ Чипы, метки, цифры ------------------------------ */

@Composable
fun Tag(text: String, modifier: Modifier = Modifier, accent: Boolean = false) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (accent) C.AccentSoft else C.Surface2)
            .border(
                1.dp,
                if (accent) C.Accent.copy(alpha = 0.4f) else C.Line,
                RoundedCornerShape(6.dp)
            )
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Text(text, style = T.Tag.copy(color = if (accent) C.Accent else C.Text2))
    }
}

@Composable
fun GroupDot(group: String, size: Dp = 7.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(C.group(group)))
}

@Composable
fun GroupRow(group: String, suffix: String? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        GroupDot(group)
        Spacer(Modifier.width(6.dp))
        Text(group + if (suffix != null) " · $suffix" else "", style = T.Small)
    }
}

@Composable
fun StatTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    accent: Boolean = false
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(C.Surface)
            .border(1.dp, C.Line, RoundedCornerShape(16.dp))
            .padding(14.dp)
    ) {
        Text(
            value,
            style = T.MonoStat.copy(color = if (accent) C.Accent else C.Text),
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.End,
            maxLines = 1
        )
        Spacer(Modifier.height(6.dp))
        Text(label, style = T.Small.copy(fontSize = 12.sp))
    }
}

@Composable
fun TonnageBadge(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(C.Surface2)
            .border(1.dp, C.Line, RoundedCornerShape(8.dp))
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = T.MonoValue, maxLines = 1)
    }
}

/* ------------------------------ Поля ввода ------------------------------ */

@Composable
fun PodhodField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String = "",
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    singleLine: Boolean = true,
    textStyle: TextStyle = T.Body,
    textAlign: TextAlign = TextAlign.Start,
    minHeight: Dp = 46.dp,
    enabled: Boolean = true
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .clip(RoundedCornerShape(12.dp))
            .background(C.Surface2)
            .border(1.dp, C.LineStrong, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        textStyle = textStyle.copy(
            color = if (enabled) C.Text else C.Text3,
            textAlign = textAlign
        ),
        singleLine = singleLine,
        enabled = enabled,
        visualTransformation = visualTransformation,
        cursorBrush = SolidColor(C.Accent),
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType,
            imeAction = if (singleLine) ImeAction.Done else ImeAction.Default
        ),
        decorationBox = { innerTextField ->
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = if (textAlign == TextAlign.Center) Alignment.Center else Alignment.CenterStart
            ) {
                if (value.isEmpty() && placeholder.isNotEmpty()) {
                    Text(
                        placeholder,
                        style = textStyle.copy(
                            color = C.Text3,
                            textAlign = textAlign
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                innerTextField()
            }
        }
    )
}

@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(C.Surface2)
            .border(1.dp, C.LineStrong, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_search),
            contentDescription = null,
            tint = C.Text3,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(placeholder, style = T.Body.copy(color = C.Text3))
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth(),
                textStyle = T.Body.copy(color = C.Text),
                singleLine = true,
                cursorBrush = SolidColor(C.Accent),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Search
                )
            )
        }
    }
}

@Composable
fun Segmented(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(C.Surface2)
            .padding(3.dp)
    ) {
        options.forEach { (value, label) ->
            val active = value == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (active) C.Surface3 else Color.Transparent)
                    .border(
                        1.dp,
                        if (active) C.LineStrong else Color.Transparent,
                        RoundedCornerShape(6.dp)
                    )
                    .clickable { onSelect(value) }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    style = T.Tag.copy(
                        fontSize = 12.sp,
                        color = if (active) C.Text else C.Text2
                    ),
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
            }
        }
    }
}

/* ------------------------------ Диалоги ------------------------------ */

@Composable
fun ConfirmDialog(
    title: String,
    text: String? = null,
    confirmText: String = "Удалить",
    dismissText: String = "Отмена",
    destructive: Boolean = true,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = C.Surface,
        titleContentColor = C.Text,
        textContentColor = C.Text2,
        title = { Text(title, style = T.Title) },
        text = { if (text != null) Text(text, style = T.Body2) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    confirmText,
                    style = T.Button.copy(color = if (destructive) C.Accent else C.Text)
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(dismissText, style = T.Button.copy(color = C.Text2))
            }
        }
    )
}

@Composable
fun BackupPasswordDialog(
    title: String,
    hint: String,
    confirmRepeat: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var password by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = C.Surface,
        titleContentColor = C.Text,
        textContentColor = C.Text2,
        title = { Text(title, style = T.Title) },
        text = {
            Column {
                PodhodField(
                    value = password,
                    onValueChange = { password = it; error = null },
                    placeholder = "Пароль, минимум 8 символов",
                    keyboardType = KeyboardType.Password,
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation()
                )
                if (confirmRepeat) {
                    Spacer(Modifier.height(10.dp))
                    PodhodField(
                        value = repeat,
                        onValueChange = { repeat = it; error = null },
                        placeholder = "Повтори пароль",
                        keyboardType = KeyboardType.Password,
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation()
                    )
                }
                val message = error
                if (message != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(message, style = T.Small.copy(color = C.Danger))
                }
                Spacer(Modifier.height(10.dp))
                Text(hint, style = T.Small)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when {
                    password.length < 8 -> error = "Пароль короче 8 символов"
                    confirmRepeat && password != repeat -> error = "Пароли не совпадают"
                    else -> onConfirm(password)
                }
            }) {
                Text("Готово", style = T.Button.copy(color = C.Accent))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена", style = T.Button.copy(color = C.Text2))
            }
        }
    )
}

/* ------------------------------ Системные диалоги даты и времени ------------------------------ */

fun showDatePickerDialog(context: Context, initialIso: String, onPick: (String) -> Unit) {
    val initial = parseIsoDate(initialIso) ?: LocalDate.now()
    DatePickerDialog(
        context,
        { _, year, month, day ->
            onPick(LocalDate.of(year, month + 1, day).toString())
        },
        initial.year,
        initial.monthValue - 1,
        initial.dayOfMonth
    ).show()
}

fun showTimePickerDialog(context: Context, initial: String, onPick: (String) -> Unit) {
    val parts = initial.split(":")
    val hour = parts.getOrNull(0)?.toIntOrNull() ?: 18
    val minute = parts.getOrNull(1)?.toIntOrNull() ?: 0
    TimePickerDialog(
        context,
        { _, h, m -> onPick(timeText(h, m)) },
        hour,
        minute,
        true
    ).show()
}

fun dateFieldText(iso: String): String {
    val date = parseIsoDate(iso) ?: return ""
    return date.dayOfMonth.toString().padStart(2, '0') + "." +
        date.monthValue.toString().padStart(2, '0') + "." + date.year
}

@Composable
fun ChevronRight(tint: Color = C.Text3) {
    Text("›", style = T.Body.copy(color = tint, fontSize = 20.sp))
}

@Composable
fun SpacerRow(height: Dp = 12.dp) {
    Spacer(Modifier.height(height))
}

@Composable
fun FullRow(content: @Composable RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), content = content)
}

@Composable
fun MonoText(text: String, modifier: Modifier = Modifier, color: Color = C.Text2, size: Int = 13) {
    Text(
        text,
        style = T.Mono.copy(color = color, fontSize = size.sp, fontFamily = MonoFont),
        modifier = modifier
    )
}

@Composable
fun MonoLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, style = T.Tiny.copy(fontFamily = MonoFont), modifier = modifier)
}

@Composable
fun SilentDivider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(C.Line))
}

@Composable
fun ScreenFooter() {
    Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
        Text("NikkDevelop · " + BuildConfig.VERSION_NAME, style = T.Tiny)
    }
}

@Composable
fun RowSpacer(height: Dp = 8.dp) {
    Spacer(Modifier.height(height))
}

@Composable
fun FillBox(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
}

/* ------------------------------ Нижняя шторка ------------------------------ */

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun BottomSheet(
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val sheetState = androidx.compose.material3.rememberModalBottomSheetState(
        skipPartiallyExpanded = true
    )
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = C.Surface,
        contentColor = C.Text,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 12.dp, bottom = 8.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(C.LineStrong)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            content = content
        )
    }
}
