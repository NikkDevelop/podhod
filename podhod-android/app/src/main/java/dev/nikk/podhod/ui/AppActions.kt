package dev.nikk.podhod.ui

/** Действия, которым нужен Activity: выбор файла и системные разрешения. */
data class AppActions(
    val exportJson: (String) -> Unit = {},
    val importJson: (String) -> Unit = {},
    val requestStepsPermission: () -> Unit = {},
    val requestNotificationPermission: () -> Unit = {},
    val shareText: (String) -> Unit = {}
)
