package dev.nikk.podhod

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.core.content.ContextCompat
import dev.nikk.podhod.data.StepsMath
import dev.nikk.podhod.notify.Notifications
import dev.nikk.podhod.notify.StepsService
import dev.nikk.podhod.ui.AppActions
import dev.nikk.podhod.ui.AppRoot
import dev.nikk.podhod.ui.theme.PodhodTheme
import dev.nikk.podhod.util.todayIso

class MainActivity : ComponentActivity() {

    private val vm: AppViewModel by viewModels()

    /** Пароль, с которым начали выбор файла: системный диалог его не хранит. */
    private var pendingExportPassword: String = ""
    private var pendingImportPassword: String = ""

    /** Системный выбор файла уводит приложение на задний план: замок настроек не трогаем. */
    private var pickerOpen: Boolean = false

    private val stepsPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        vm.onStepsPermissionResult(granted)
        if (granted) {
            StepsService.start(this)
            askNotificationsOnce()
        }
    }

    private val notificationsPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Таймер уже запущен, уведомление появится при разрешении. */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        Notifications.createChannels(this)
        if (StepsMath.hasPermission(this)) askNotificationsOnce()

        val exportLauncher = registerForActivityResult(
            ActivityResultContracts.CreateDocument("application/json")
        ) { uri ->
            pickerOpen = false
            if (uri != null) vm.exportJson(uri, pendingExportPassword)
        }

        val importLauncher = registerForActivityResult(
            ActivityResultContracts.OpenDocument()
        ) { uri ->
            pickerOpen = false
            if (uri != null) vm.importJson(uri, pendingImportPassword)
        }

        setContent {
            LaunchedEffect(Unit) { askStepsPermissionOnce() }
            PodhodTheme {
                AppRoot(
                    vm = vm,
                    actions = AppActions(
                        exportJson = { password ->
                            pendingExportPassword = password
                            pickerOpen = true
                            exportLauncher.launch("podhod-backup-" + todayIso() + ".json.enc")
                        },
                        importJson = { password ->
                            pendingImportPassword = password
                            pickerOpen = true
                            importLauncher.launch(
                                arrayOf(
                                    "application/json",
                                    "text/plain",
                                    "application/octet-stream",
                                    "*/*"
                                )
                            )
                        },
                        requestStepsPermission = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                stepsPermission.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                            } else {
                                vm.onStepsPermissionResult(true)
                            }
                        },
                        requestNotificationPermission = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationsPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                        shareText = { text -> shareText(text) }
                    )
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        vm.onAppForeground()
        StepsService.start(this)
    }

    override fun onStop() {
        if (!pickerOpen) vm.lockSettings()
        super.onStop()
    }

    override fun onPause() {
        vm.onAppBackground()
        super.onPause()
    }

    /**
     * На свежей установке сразу спрашиваем доступ к физической активности,
     * иначе шагомер молча показывает нули до ручного нажатия на вкладке «Тело».
     */
    private fun askStepsPermissionOnce() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACTIVITY_RECOGNITION
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) return
        val prefs = getSharedPreferences(UI_PREFS, MODE_PRIVATE)
        if (prefs.getBoolean(KEY_ASKED_STEPS, false)) return
        prefs.edit().putBoolean(KEY_ASKED_STEPS, true).apply()
        stepsPermission.launch(Manifest.permission.ACTIVITY_RECOGNITION)
    }

    private fun askNotificationsOnce() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (Notifications.hasPermission(this)) return
        val prefs = getSharedPreferences(UI_PREFS, MODE_PRIVATE)
        if (prefs.getBoolean(KEY_ASKED_NOTIFICATIONS, false)) return
        prefs.edit().putBoolean(KEY_ASKED_NOTIFICATIONS, true).apply()
        notificationsPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun shareText(text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Подход: журнал ошибок")
            putExtra(Intent.EXTRA_TEXT, text)
        }
        startActivity(Intent.createChooser(intent, "Поделиться журналом"))
    }

    companion object {
        private const val UI_PREFS = "podhod_ui"
        private const val KEY_ASKED_STEPS = "asked_steps"
        private const val KEY_ASKED_NOTIFICATIONS = "asked_notifications"
    }
}
