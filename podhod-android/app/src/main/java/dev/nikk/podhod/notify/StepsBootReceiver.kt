package dev.nikk.podhod.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import dev.nikk.podhod.data.StepsMath

/** Поднимает фоновый счётчик после перезагрузки телефона. */
class StepsBootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        if (!StepsService.isEnabled(context)) return
        if (!StepsMath.hasPermission(context)) return
        try {
            StepsService.start(context)
        } catch (e: Throwable) {
            Log.w("PodhodSteps", "boot start не удался", e)
        }
    }
}
