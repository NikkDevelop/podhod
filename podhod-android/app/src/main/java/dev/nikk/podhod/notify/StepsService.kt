package dev.nikk.podhod.notify

import android.app.Notification
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import dev.nikk.podhod.R
import dev.nikk.podhod.data.StepsMath

/**
 * Фоновый счёт шагов: держит датчик активным, пока приложение закрыто.
 * Показывает тихое постоянное уведомление со счётом за сегодня.
 */
class StepsService : Service(), SensorEventListener {

    private lateinit var sensorManager: SensorManager
    private var sensor: Sensor? = null
    private var detector: Sensor? = null
    private var lastNotifiedSteps = -1
    private var lastNotifyAt = 0L

    override fun onCreate() {
        super.onCreate()
        Notifications.createChannels(this)
        StepsMath.init(this)
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        sensor = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER, true)
            ?: sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
        detector = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR, true)
            ?: sensorManager.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)
        startForegroundCompat(StepsMath.state.value.steps)
        register()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!StepsMath.hasPermission(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (sensor == null && detector == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun register() {
        if (!StepsMath.hasPermission(this)) return
        try {
            val counterOk = sensor?.let {
                sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
            } ?: false
            val detectorOk = detector?.let {
                sensorManager.registerListener(detectorListener, it, SensorManager.SENSOR_DELAY_NORMAL)
            } ?: false
            Log.i(
                TAG,
                "service start: counter=" + (sensor?.name ?: "нет") + "=" + counterOk +
                    " detector=" + (detector?.name ?: "нет") + "=" + detectorOk
            )
        } catch (e: Throwable) {
            Log.w(TAG, "service start: ошибка регистрации", e)
        }
    }

    private val detectorListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent?) {
            val state = StepsMath.addDetectedStep(this@StepsService, event?.timestamp ?: 0L)
            Log.i(TAG, "service detector step=" + state.steps)
            updateNotification(state.steps)
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
            // Не используется.
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        val raw = event?.values?.firstOrNull()?.toLong() ?: return
        val state = StepsMath.apply(this, raw)
        Log.i(TAG, "event raw=" + raw + " steps=" + state.steps)
        updateNotification(state.steps)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // Не используется.
    }

    private fun startForegroundCompat(steps: Int) {
        val notification = buildNotification(steps)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (e: Throwable) {
            Log.w(TAG, "startForeground не удался", e)
        }
    }

    private fun updateNotification(steps: Int) {
        if (steps == lastNotifiedSteps) return
        val now = System.currentTimeMillis()
        if (now - lastNotifyAt < NOTIFY_INTERVAL_MS) return
        lastNotifiedSteps = steps
        lastNotifyAt = now
        try {
            NotificationManagerCompat.from(this).notify(NOTIFICATION_ID, buildNotification(steps))
        } catch (e: Throwable) {
            // Уведомление могли запретить: сервис продолжает считать.
        }
    }

    private fun buildNotification(steps: Int): Notification {
        return NotificationCompat.Builder(this, Notifications.CHANNEL_STEPS_ID)
            .setSmallIcon(R.drawable.ic_stat_rest)
            .setContentTitle("Подход")
            .setContentText("Шаги сегодня: " + steps)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setContentIntent(Notifications.contentIntent(this))
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    override fun onDestroy() {
        try {
            sensorManager.unregisterListener(this)
            sensorManager.unregisterListener(detectorListener)
        } catch (e: Throwable) {
            // Игнорируем.
        }
        Log.i(TAG, "service stop")
        super.onDestroy()
    }

    companion object {
        private const val TAG = "PodhodSteps"
        private const val NOTIFICATION_ID = 103
        private const val NOTIFY_INTERVAL_MS = 5000L
        private const val PREFS = "podhod_settings"
        private const val KEY_BACKGROUND = "steps_background"

        fun isEnabled(context: Context): Boolean {
            return context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getBoolean(KEY_BACKGROUND, true)
        }

        fun start(context: Context) {
            if (!StepsMath.hasPermission(context)) return
            if (!isEnabled(context)) return
            try {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, StepsService::class.java)
                )
            } catch (e: Throwable) {
                Log.w(TAG, "не удалось запустить сервис шагов", e)
            }
        }

        fun stop(context: Context) {
            try {
                context.stopService(Intent(context, StepsService::class.java))
            } catch (e: Throwable) {
                // Игнорируем.
            }
        }
    }
}
