package dev.nikk.podhod.ui.screens

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.nikk.podhod.AppUiState
import dev.nikk.podhod.AppViewModel
import dev.nikk.podhod.BuildConfig
import dev.nikk.podhod.data.ScheduleDay
import dev.nikk.podhod.ui.AppActions
import dev.nikk.podhod.ui.components.FieldLabel
import dev.nikk.podhod.ui.components.BackupPasswordDialog
import dev.nikk.podhod.ui.components.GhostButton
import dev.nikk.podhod.ui.components.HLine
import dev.nikk.podhod.ui.components.HintText
import dev.nikk.podhod.ui.components.PodhodCard
import dev.nikk.podhod.ui.components.PodhodField
import dev.nikk.podhod.ui.components.QuietButton
import dev.nikk.podhod.ui.components.ScreenFooter
import dev.nikk.podhod.ui.components.SectionLabel
import dev.nikk.podhod.ui.components.Tag
import dev.nikk.podhod.ui.components.TextAction
import dev.nikk.podhod.ui.components.showTimePickerDialog
import dev.nikk.podhod.ui.theme.C
import dev.nikk.podhod.ui.theme.T
import dev.nikk.podhod.util.DAY_SHORT
import dev.nikk.podhod.util.fmtNum
import dev.nikk.podhod.util.restLabel

private val REST_OPTIONS = listOf(60, 90, 120, 150, 180, 240)

@Composable
fun SettingsScreen(
    state: AppUiState,
    vm: AppViewModel,
    actions: AppActions,
    onDone: () -> Unit
) {
    val context = LocalContext.current
    var goalDraft by remember(state.settings.goalKg) {
        mutableStateOf(state.settings.goalKg?.let { fmtNum(it) } ?: "")
    }
    var heightDraft by remember(state.settings.heightCm) {
        mutableStateOf(state.settings.heightCm.toString())
    }
    var ageDraft by remember(state.settings.age) {
        mutableStateOf(state.settings.age.toString())
    }
    val planTitle = state.data.schedule.firstOrNull { it.title.isNotBlank() }?.title ?: ""
    var titleDraft by remember(planTitle) { mutableStateOf(planTitle) }
    var backupDialog by remember { mutableStateOf<String?>(null) }
    val coach by vm.coachState.collectAsStateWithLifecycle()
    val update by vm.updateState.collectAsStateWithLifecycle()
    val coachConfig by vm.coachConfig.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Настройки", style = T.Title)
                    Spacer(Modifier.height(2.dp))
                    Text("Подход · версия " + BuildConfig.VERSION_NAME, style = T.Small)
                }
                GhostButton("Готово", onDone)
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("КАК ТЕБЯ ЗОВУТ")
                PodhodField(
                    value = state.settings.name,
                    onValueChange = { vm.updateName(it) },
                    placeholder = "Имя для приветствия"
                )
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("ПРОФИЛЬ")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FieldLabel("РОСТ, СМ")
                        PodhodField(
                            value = heightDraft,
                            onValueChange = { raw ->
                                val clean = raw.filter { it.isDigit() }.take(3)
                                heightDraft = clean
                                clean.toIntOrNull()?.let { if (it in 100..250) vm.updateProfileHeight(it) }
                            },
                            placeholder = "182",
                            keyboardType = KeyboardType.Number
                        )
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FieldLabel("ВОЗРАСТ")
                        PodhodField(
                            value = ageDraft,
                            onValueChange = { raw ->
                                val clean = raw.filter { it.isDigit() }.take(3)
                                ageDraft = clean
                                clean.toIntOrNull()?.let { if (it in 10..100) vm.updateProfileAge(it) }
                            },
                            placeholder = "18",
                            keyboardType = KeyboardType.Number
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    QuietButton(
                        text = "Парень",
                        onClick = { vm.updateProfileSex("m") },
                        active = state.settings.sex == "m"
                    )
                    QuietButton(
                        text = "Девушка",
                        onClick = { vm.updateProfileSex("f") },
                        active = state.settings.sex == "f"
                    )
                }
                HintText("Эти данные уходят тренеру вместе со сводкой, чтобы он точнее оценивал вес")
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("ШАГИ")
                PodhodCard {
                    Text("Считать шаги в фоне", style = T.Body)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Датчик остаётся активным, когда приложение закрыто. В шторке висит тихое уведомление со счётом за сегодня.",
                        style = T.Body2
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        QuietButton(
                            text = "Включено",
                            onClick = { vm.updateStepsBackground(true) },
                            active = state.settings.stepsBackground
                        )
                        QuietButton(
                            text = "Выключено",
                            onClick = { vm.updateStepsBackground(false) },
                            active = !state.settings.stepsBackground
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    HLine()
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Детектор: " + state.steps.detectedSteps + ", счётчик: " + state.steps.counterSteps,
                        style = T.Small
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("ОТДЫХ МЕЖДУ ПОДХОДАМИ")
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    REST_OPTIONS.forEach { seconds ->
                        QuietButton(
                            text = restLabel(seconds),
                            onClick = { vm.updateRest(seconds) },
                            active = state.settings.restSec == seconds
                        )
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("ДНИ ТРЕНИРОВОК И ВРЕМЯ")
                PodhodCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.data.schedule.sortedBy { it.dow }.forEach { day ->
                            ScheduleRow(
                                day = day,
                                onToggle = { vm.toggleScheduleDay(day) },
                                onFrom = {
                                    showTimePickerDialog(context, day.from) { picked ->
                                        vm.setScheduleDayTime(day, picked, day.to)
                                    }
                                },
                                onTo = {
                                    showTimePickerDialog(context, day.to) { picked ->
                                        vm.setScheduleDayTime(day, day.from, picked)
                                    }
                                }
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    FieldLabel("НАЗВАНИЕ ПЛАНА")
                    Spacer(Modifier.height(8.dp))
                    PodhodField(
                        value = titleDraft,
                        onValueChange = {
                            titleDraft = it
                            vm.setPlanTitle(it)
                        },
                        placeholder = "Например: пуш / пул / ноги"
                    )
                    HintText("Название применяется к включённым дням и ищет шаблон с таким же именем")
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("ЦЕЛЬ ПО ВЕСУ")
                PodhodField(
                    value = goalDraft,
                    onValueChange = {
                        goalDraft = it
                        vm.updateGoal(it)
                    },
                    placeholder = "Например: 78",
                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal
                )
                HintText("Цель рисуется пунктиром на графике веса, допустимо от 25 до 350 кг")
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("СИСТЕМА")
                PodhodCard {
                    Text("Чтобы шаги и уведомления работали в фоне, разреши автозапуск и сними оптимизацию батареи.", style = T.Body2)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        QuietButton("Автозапуск MIUI", { openMiuiAutostart(context) })
                        QuietButton("Без оптимизации", { requestBatteryExemption(context) })
                    }
                    Spacer(Modifier.height(6.dp))
                    TextAction("Открыть настройки приложения", { openAppSettings(context) })
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("ОБНОВЛЕНИЯ")
                PodhodCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Версия " + BuildConfig.VERSION_NAME, style = T.Body)
                            Spacer(Modifier.height(2.dp))
                            Text("Код " + BuildConfig.VERSION_CODE, style = T.Small)
                        }
                        GhostButton(
                            text = if (update.checking) "Проверяю" else "Проверить",
                            onClick = { vm.checkUpdates() },
                            enabled = !update.checking && !update.downloading
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    when {
                        update.downloading -> {
                            Text("Скачиваю: " + update.progress + "%", style = T.Body2)
                        }

                        update.file != null -> {
                            Text("Файл готов и проверен по SHA-256", style = T.Body2)
                            Spacer(Modifier.height(8.dp))
                            GhostButton("Установить обновление", { vm.installUpdate() }, Modifier.fillMaxWidth())
                        }

                        update.available && update.info != null -> {
                            val info = update.info
                            if (info != null) {
                                Text("Доступна версия " + info.versionName, style = T.Body)
                                if (info.notes.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(info.notes, style = T.Body2)
                                }
                                Spacer(Modifier.height(8.dp))
                                GhostButton("Скачать обновление", { vm.downloadUpdate() }, Modifier.fillMaxWidth())
                            }
                        }

                        update.message != null -> Text(update.message ?: "", style = T.Body2)
                        update.error != null -> Text(update.error ?: "", style = T.Body2.copy(color = C.Accent))
                        else -> Text("Проверь, есть ли новая версия на сервере", style = T.Body2)
                    }
                    if (update.error != null && update.message != null) {
                        Spacer(Modifier.height(6.dp))
                        Text(update.error ?: "", style = T.Body2.copy(color = C.Accent))
                    }
                    Spacer(Modifier.height(8.dp))
                    TextAction("Разрешить установку из приложения", { vm.openInstallPermission() })
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("ТРЕНЕР")
                PodhodCard {
                    FieldLabel("АДРЕС СЕРВЕРА")
                    Spacer(Modifier.height(8.dp))
                    PodhodField(
                        value = coachConfig.server,
                        onValueChange = { vm.updateCoachServer(it) },
                        placeholder = "https://server.example:8765",
                        keyboardType = KeyboardType.Uri
                    )
                    Spacer(Modifier.height(12.dp))
                    FieldLabel("ТОКЕН УСТРОЙСТВА")
                    Spacer(Modifier.height(8.dp))
                    PodhodField(
                        value = coachConfig.token,
                        onValueChange = { vm.updateCoachToken(it) },
                        placeholder = "pdk_...",
                        keyboardType = KeyboardType.Password,
                        visualTransformation = PasswordVisualTransformation()
                    )
                    Spacer(Modifier.height(12.dp))
                    GhostButton(
                        text = if (coach.healthLoading) "Проверяю..." else "Проверить связь",
                        onClick = { vm.checkCoachHealth() },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !coach.healthLoading
                    )
                    val statusText = when {
                        coach.healthLoading -> "Проверяю сервер..."
                        coach.health?.ai == true -> "ИИ: " + coach.health?.model.orEmpty()
                        coach.health != null && coach.health?.ai == false -> "Сервер доступен, но ключ ИИ не задан"
                        coach.healthError != null -> coach.healthError
                        else -> null
                    }
                    if (statusText != null) {
                        Spacer(Modifier.height(8.dp))
                        val color = when {
                            coach.health?.ai == true -> C.Accent
                            coach.healthError != null -> C.Danger
                            else -> C.Text2
                        }
                        Text(statusText, style = T.Body2.copy(color = color))
                    }
                    HintText(
                        "Токен выдаётся на сервере командой node vps/device-tokens.js add \"имя\" " +
                            "и показывается один раз. Отзыв: node vps/device-tokens.js revoke <id>. " +
                            "Настройки и токен открываются только после отпечатка."
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("ДАННЫЕ")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GhostButton(
                        text = "Экспорт",
                        onClick = { backupDialog = "export" },
                        modifier = Modifier.weight(1f)
                    )
                    GhostButton(
                        text = "Импорт",
                        onClick = { backupDialog = "import" },
                        modifier = Modifier.weight(1f)
                    )
                }
                HintText(
                    "Экспорт шифруется паролем, который ты задаёшь сам: без пароля файл не " +
                        "прочитать. Ежедневный авто-бэкап шифруется ключом этого телефона. " +
                        "Импорт заменяет все данные, поэтому сначала сделай экспорт."
                )
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("ЖУРНАЛ ОШИБОК")
                PodhodCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Записей: " + state.logs.size, style = T.Body)
                        Spacer(Modifier.weight(1f))
                        val last = state.logs.firstOrNull()
                        if (last != null) {
                            Tag(last.timeText, accent = true)
                        } else {
                            Tag("чисто")
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Сюда попадают необработанные исключения и ошибки импорта. " +
                            "Файл crash.log лежит во внутренней папке приложения.",
                        style = T.Small
                    )
                    if (state.logs.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        state.logs.take(4).forEach { entry ->
                            Column(Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
                                Text(entry.where, style = T.Body2.copy(color = C.Text))
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    entry.timeText + " · " + entry.message,
                                    style = T.Small,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            HLine()
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QuietButton("Поделиться", { actions.shareText(vm.logDump()) })
                        QuietButton("Обновить", { vm.refreshLogs() })
                        QuietButton("Очистить", { vm.clearLogs() })
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("О ПРИЛОЖЕНИИ")
                PodhodCard {
                    Text("Подход · дневник силовых тренировок", style = T.BodyStrong)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Версия " + BuildConfig.VERSION_NAME + ". Разработчик: NikkDevelop. " +
                            "Данные тренировок хранятся только на телефоне. " +
                            "В сеть уходят только запросы к тренеру, если указан адрес сервера. " +
                            "Таймер отдыха работает по времени окончания, шаги берутся с датчика телефона.",
                        style = T.Body2
                    )
                    Spacer(Modifier.height(10.dp))
                    TextAction("Поделиться журналом", { actions.shareText(vm.logDump()) })
                }
            }
        }

        item { ScreenFooter() }
    }

    when (backupDialog) {
        "export" -> BackupPasswordDialog(
            title = "Экспорт с паролем",
            hint = "Пароль понадобится при импорте. Забытый пароль восстановить нельзя.",
            confirmRepeat = true,
            onDismiss = { backupDialog = null },
            onConfirm = { password ->
                backupDialog = null
                actions.exportJson(password)
            }
        )
        "import" -> BackupPasswordDialog(
            title = "Импорт бэкапа",
            hint = "Старые незашифрованные файлы тоже читаются: пароль для них не нужен.",
            confirmRepeat = false,
            onDismiss = { backupDialog = null },
            onConfirm = { password ->
                backupDialog = null
                actions.importJson(password)
            }
        )
    }
}

@Composable
private fun ScheduleRow(
    day: ScheduleDay,
    onToggle: () -> Unit,
    onFrom: () -> Unit,
    onTo: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        QuietButton(
            text = DAY_SHORT[day.dow - 1],
            onClick = onToggle,
            active = day.on,
            modifier = Modifier.width(52.dp)
        )
        TimeField(day.from, day.on, Modifier.weight(1f), onFrom)
        TimeField(day.to, day.on, Modifier.weight(1f), onTo)
    }
}

@Composable
private fun TimeField(
    value: String,
    enabled: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(C.Surface2)
            .border(1.dp, C.Line, RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            value,
            style = T.Mono.copy(
                fontSize = 12.sp,
                color = if (enabled) C.Text else C.Text3.copy(alpha = 0.5f)
            )
        )
    }
}


private fun openMiuiAutostart(context: Context) {
    val candidates = listOf(
        ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
        ComponentName("com.miui.securitycenter", "com.miui.powercenter.autostart.AutoStartManagementActivity")
    )
    for (component in candidates) {
        try {
            context.startActivity(Intent().setComponent(component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        } catch (e: Throwable) {
            // Пробуем следующий вариант.
        }
    }
    openAppSettings(context)
}

private fun requestBatteryExemption(context: Context) {
    try {
        val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        if (power?.isIgnoringBatteryOptimizations(context.packageName) == true) {
            openAppSettings(context)
            return
        }
        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
            .setData(Uri.parse("package:" + context.packageName))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    } catch (e: Throwable) {
        openAppSettings(context)
    }
}

private fun openAppSettings(context: Context) {
    try {
        context.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                .setData(Uri.parse("package:" + context.packageName))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (e: Throwable) {
        // Ничего не остаётся, кроме системных настроек вручную.
    }
}
