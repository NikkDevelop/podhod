package dev.nikk.podhod.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.nikk.podhod.AppViewModel
import dev.nikk.podhod.ui.components.BottomTabBar
import dev.nikk.podhod.ui.components.ScreenHeader
import dev.nikk.podhod.ui.components.SecureScreen
import dev.nikk.podhod.ui.components.SettingsLock
import dev.nikk.podhod.ui.components.rememberNowTicker
import dev.nikk.podhod.ui.screens.BodyScreen
import dev.nikk.podhod.ui.screens.ExercisesScreen
import dev.nikk.podhod.ui.screens.HistoryScreen
import dev.nikk.podhod.ui.screens.HomeScreen
import dev.nikk.podhod.ui.screens.ProgressScreen
import dev.nikk.podhod.ui.screens.SessionDetailScreen
import dev.nikk.podhod.ui.screens.SettingsScreen
import dev.nikk.podhod.ui.screens.WorkoutScreen
import dev.nikk.podhod.ui.theme.C
import dev.nikk.podhod.util.hhmm

@Composable
fun AppRoot(vm: AppViewModel, actions: AppActions) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val settingsUnlocked by vm.settingsUnlocked.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var tab by rememberSaveable { mutableStateOf("today") }
    var detailId by rememberSaveable { mutableStateOf<String?>(null) }
    var workoutOpen by rememberSaveable { mutableStateOf(false) }
    var finishRequested by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        vm.userMessage.collect { message ->
            if (!message.isNullOrBlank()) {
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                vm.consumeMessage()
            }
        }
    }

    val active = state.active
    val now = rememberNowTicker()
    val selectedTab = when {
        workoutOpen -> null
        detailId != null -> "history"
        else -> tab
    }

    val startEmpty: () -> Unit = {
        if (vm.startSession()) {
            workoutOpen = true
            detailId = null
        }
    }
    val startTemplate: (String) -> Unit = { id ->
        if (vm.startSession(templateId = id)) {
            workoutOpen = true
            detailId = null
        }
    }
    val repeatSession: (String) -> Unit = { id ->
        if (vm.startSession(repeatSessionId = id)) {
            workoutOpen = true
            detailId = null
        }
    }
    val goTab: (String) -> Unit = { id ->
        tab = id
        detailId = null
        workoutOpen = false
    }

    BackHandler(enabled = workoutOpen || detailId != null || tab != "today") {
        when {
            workoutOpen -> {
                workoutOpen = false
                if (state.active == null) tab = "today"
            }

            detailId != null -> detailId = null
            tab != "today" -> tab = "today"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(C.Bg)
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(
                    WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                )
            )
            .imePadding()
    ) {
        ScreenHeader(
            elapsed = if (active != null && !workoutOpen) hhmm(active.elapsedMs(now)) else null,
            onElapsedClick = {
                if (active != null) {
                    workoutOpen = true
                    detailId = null
                }
            },
            onSettings = {
                tab = "settings"
                detailId = null
                workoutOpen = false
            }
        )

        Box(Modifier.weight(1f)) {
            if (state.loading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = C.Accent)
                }
            } else {
                when {
                    workoutOpen -> WorkoutScreen(
                        state = state,
                        vm = vm,
                        finishRequested = finishRequested,
                        onFinishConsumed = { finishRequested = false },
                        onFinished = {
                            workoutOpen = false
                            tab = "history"
                            detailId = null
                        },
                        onBack = { workoutOpen = false },
                        onNeedNotifications = actions.requestNotificationPermission
                    )

                    detailId != null -> SessionDetailScreen(
                        state = state,
                        sessionId = detailId ?: "",
                        onBack = { detailId = null }
                    )

                    tab == "history" -> HistoryScreen(
                        state = state,
                        onOpenSession = { id ->
                            detailId = id
                            tab = "history"
                        }
                    )

                    tab == "exercises" -> ExercisesScreen(state = state, vm = vm)

                    tab == "progress" -> ProgressScreen(
                        state = state,
                        vm = vm,
                        onOpenSettings = { tab = "settings" }
                    )

                    tab == "body" -> BodyScreen(
                        state = state,
                        vm = vm,
                        onRequestStepsPermission = actions.requestStepsPermission
                    )

                    tab == "settings" -> {
                        SecureScreen()
                        if (settingsUnlocked) {
                            SettingsScreen(
                                state = state,
                                vm = vm,
                                actions = actions,
                                onDone = { tab = "today" }
                            )
                        } else {
                            SettingsLock(onUnlocked = { vm.onSettingsUnlocked() })
                        }
                    }

                    else -> HomeScreen(
                        state = state,
                        onStartEmpty = startEmpty,
                        onStartTemplate = startTemplate,
                        onRepeat = repeatSession,
                        onOpenWorkout = { workoutOpen = true },
                        onFinishRequest = {
                            finishRequested = true
                            workoutOpen = true
                        },
                        onOpenDetail = { id ->
                            detailId = id
                            tab = "history"
                        },
                        onOpenSettings = { tab = "settings" },
                        onToggleTimer = { vm.toggleSessionTimer() },
                        onRequestStepsPermission = actions.requestStepsPermission
                    )
                }
            }
        }

        BottomTabBar(selected = selectedTab, onSelect = goTab)
    }
}
