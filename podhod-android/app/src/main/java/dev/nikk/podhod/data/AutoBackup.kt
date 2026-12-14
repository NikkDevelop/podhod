package dev.nikk.podhod.data

import android.content.Context
import dev.nikk.podhod.util.nowTimeText
import dev.nikk.podhod.util.todayIso
import java.io.File

/**
 * Раз в сутки складывает JSON-бэкап во внутреннюю папку приложения и оставляет 7 последних.
 * Это защищает от порчи базы и случайного удаления, но не заменяет экспорт при потере телефона.
 */
object AutoBackup {

    private const val PREFS = "podhod_ui"
    private const val KEY_LAST_DATE = "last_auto_backup"
    private const val KEEP = 7

    fun maybeRun(context: Context, data: DataBundle, settings: Settings) {
        try {
            val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val today = todayIso()
            if (prefs.getString(KEY_LAST_DATE, null) == today) return
            val dir = File(context.filesDir, "backups")
            if (!dir.exists() && !dir.mkdirs()) return
            val text = JsonBackup.export(
                settings = settings,
                exercises = data.exercises,
                sessions = data.sessions,
                templates = data.templates,
                schedule = data.schedule,
                weights = data.weights,
                activities = data.activities,
                exportedAt = today + "T" + nowTimeText()
            )
            val encrypted = BackupCrypto.encryptForDevice(
                context,
                text,
                today + "T" + nowTimeText()
            )
            val file = File(dir, "podhod-backup-" + today + ".json.enc")
            file.writeText(encrypted)
            prefs.edit().putString(KEY_LAST_DATE, today).apply()
            cleanup(dir)
        } catch (e: Throwable) {
            // Бэкап не должен мешать запуску.
        }
    }

    fun lastBackupFile(context: Context): File? {
        val dir = File(context.filesDir, "backups")
        return dir.listFiles()
            ?.filter { it.name.startsWith("podhod-backup-") && (it.name.endsWith(".json") || it.name.endsWith(".json.enc")) }
            ?.maxByOrNull { it.name }
    }

    private fun cleanup(dir: File) {
        val files = dir.listFiles()
            ?.filter { it.name.startsWith("podhod-backup-") && (it.name.endsWith(".json") || it.name.endsWith(".json.enc")) }
            ?.sortedByDescending { it.name }
            ?: return
        files.drop(KEEP).forEach { it.delete() }
    }
}
