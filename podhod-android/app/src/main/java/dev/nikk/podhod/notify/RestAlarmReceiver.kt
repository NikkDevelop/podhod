package dev.nikk.podhod.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Будильник окончания отдыха: показывает уведомление и вибрирует. */
class RestAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Notifications.ACTION_REST_DONE) return
        Notifications.cancelOngoing(context)
        Notifications.showRestDone(context)
        Notifications.vibrate(context)
    }
}
