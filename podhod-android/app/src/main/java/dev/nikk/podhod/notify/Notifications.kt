package dev.nikk.podhod.notify

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import dev.nikk.podhod.MainActivity
import dev.nikk.podhod.R
import dev.nikk.podhod.util.hhmmClock

/** Каналы, уведомления и точный будильник для таймера отдыха. */
object Notifications {

    const val ACTION_REST_DONE = "dev.nikk.podhod.action.REST_DONE"
    const val CHANNEL_STEPS_ID = "steps_tracker"
    private const val CHANNEL_TIMER = "rest_timer"
    private const val CHANNEL_STATE = "rest_state"
    private const val ID_ONGOING = 101
    private const val ID_DONE = 102
    private const val REQUEST_ALARM = 201

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val timer = NotificationChannel(
            CHANNEL_TIMER,
            "Сигнал отдыха",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Звук и вибрация, когда отдых между подходами закончился"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 250, 150, 250, 150, 450)
            enableLights(true)
            setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
        }

        val state = NotificationChannel(
            CHANNEL_STATE,
            "Идёт отдых",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Тихая строка с оставшимся временем отдыха"
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
        }

        val steps = NotificationChannel(
            CHANNEL_STEPS_ID,
            "Шаги в фоне",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Тихая строка со счётом шагов за сегодня"
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
        }

        manager.createNotificationChannel(timer)
        manager.createNotificationChannel(state)
        manager.createNotificationChannel(steps)
    }

    fun hasPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun contentIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun showRestRunning(context: Context, endAt: Long) {
        if (!hasPermission(context)) return
        val left = (endAt - System.currentTimeMillis()).coerceAtLeast(1000L)
        val notification = NotificationCompat.Builder(context, CHANNEL_STATE)
            .setSmallIcon(R.drawable.ic_stat_rest)
            .setContentTitle("Отдых")
            .setContentText("Закончится в " + hhmmClock(endAt))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setContentIntent(contentIntent(context))
            .setTimeoutAfter(left)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(ID_ONGOING, notification)
        } catch (e: SecurityException) {
            // Разрешение могли отозвать: молча пропускаем.
        }
    }

    fun showRestDone(context: Context) {
        if (!hasPermission(context)) return
        val notification = NotificationCompat.Builder(context, CHANNEL_TIMER)
            .setSmallIcon(R.drawable.ic_stat_rest)
            .setContentTitle("Отдых закончился")
            .setContentText("Пора к следующему подходу")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentIntent(context))
            .setVibrate(longArrayOf(0, 250, 150, 250))
            .build()
        try {
            NotificationManagerCompat.from(context).notify(ID_DONE, notification)
        } catch (e: SecurityException) {
            // Без разрешения уведомление не показываем.
        }
    }

    fun cancelOngoing(context: Context) {
        try {
            NotificationManagerCompat.from(context).cancel(ID_ONGOING)
        } catch (e: Throwable) {
            // Игнорируем.
        }
    }

    fun cancelDone(context: Context) {
        try {
            NotificationManagerCompat.from(context).cancel(ID_DONE)
        } catch (e: Throwable) {
            // Игнорируем.
        }
    }

    private fun alarmPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, RestAlarmReceiver::class.java).apply {
            action = ACTION_REST_DONE
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_ALARM,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun scheduleAlarm(context: Context, endAt: Long) {
        val manager = context.getSystemService(AlarmManager::class.java) ?: return
        val pending = alarmPendingIntent(context)
        try {
            val exactAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()
            if (exactAllowed) {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endAt, pending)
            } else {
                // Точные будильники запрещены: системный сдвиг возможен, в приложении время точное.
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endAt, pending)
            }
        } catch (e: SecurityException) {
            try {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endAt, pending)
            } catch (ignored: Throwable) {
                // Остаётся проверка при возврате в приложение.
            }
        } catch (e: Throwable) {
            // Ничего: таймер всё равно пересчитается по времени окончания.
        }
    }

    fun cancelAlarm(context: Context) {
        val manager = context.getSystemService(AlarmManager::class.java) ?: return
        try {
            manager.cancel(alarmPendingIntent(context))
        } catch (e: Throwable) {
            // Игнорируем.
        }
    }

    fun vibrate(context: Context) {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Vibrator::class.java)
            } ?: return
            if (!vibrator.hasVibrator()) return
            vibrator.vibrate(
                VibrationEffect.createWaveform(longArrayOf(0, 250, 150, 250, 150, 450), -1)
            )
        } catch (e: Throwable) {
            // Вибрация не критична.
        }
    }
}
