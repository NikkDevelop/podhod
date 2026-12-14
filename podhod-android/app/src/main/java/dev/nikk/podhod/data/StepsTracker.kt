package dev.nikk.podhod.data

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.util.Log
import dev.nikk.podhod.notify.StepsService
import kotlinx.coroutines.flow.StateFlow

/**
 * Подписка на шагомер, пока приложение на экране.
 * Само значение считает [StepsMath], общий и для фонового сервиса.
 */
class StepsTracker(private val context: Context) {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val sensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
    private val detector: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)

    init {
        StepsMath.init(context)
        StepsMath.setAvailability(sensor != null || detector != null)
        StepsMath.refreshPermission(context)
    }

    val state: StateFlow<StepsMath.State> = StepsMath.state

    private val listener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent?) {
            val raw = event?.values?.firstOrNull()?.toLong() ?: return
            Log.i(TAG, "event raw=" + raw)
            StepsMath.apply(context, raw)
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
            // Не используется.
        }
    }

    fun refreshPermission() {
        StepsMath.setAvailability(sensor != null || detector != null)
        StepsMath.refreshPermission(context)
    }

    private val detectorListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent?) {
            Log.i(TAG, "detector step")
            StepsMath.addDetectedStep(context, event?.timestamp ?: 0L)
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
            // Не используется.
        }
    }

    fun start() {
        refreshPermission()
        if (sensor == null && detector == null) {
            Log.w(TAG, "start: датчик шагов не найден")
            return
        }
        if (!StepsMath.hasPermission(context)) {
            Log.w(TAG, "start: нет разрешения ACTIVITY_RECOGNITION")
            return
        }
        if (StepsService.isEnabled(context)) {
            // Когда включён фоновый сервис, датчики слушает только он:
            // так нет двойного счёта и лишних пробуждений.
            Log.i(TAG, "start: счёт идёт через фоновый сервис")
            return
        }
        try {
            val ok = if (sensor != null) {
                sensorManager?.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL) == true
            } else {
                false
            }
            val detectorOk = if (detector != null) {
                sensorManager?.registerListener(detectorListener, detector, SensorManager.SENSOR_DELAY_NORMAL) == true
            } else {
                false
            }
            Log.i(
                TAG,
                "start: sensor=" + (sensor?.name ?: "нет") + " registered=" + ok +
                    " detector=" + (detector?.name ?: "нет") + " registered=" + detectorOk +
                    " saved=" + StepsMath.state.value.steps
            )
        } catch (e: SecurityException) {
            Log.w(TAG, "start: SecurityException", e)
            StepsMath.setAvailability(false)
        } catch (e: Throwable) {
            Log.w(TAG, "start: ошибка регистрации", e)
        }
    }

    fun stop() {
        Log.i(TAG, "stop")
        try {
            sensorManager?.unregisterListener(listener)
            sensorManager?.unregisterListener(detectorListener)
        } catch (e: Throwable) {
            // Игнорируем.
        }
    }

    fun stepsToday(): Int = StepsMath.stepsToday()

    companion object {
        private const val TAG = "PodhodSteps"
    }
}
