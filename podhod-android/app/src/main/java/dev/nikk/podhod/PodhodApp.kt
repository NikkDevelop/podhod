package dev.nikk.podhod

import android.app.Application
import android.util.Log
import dev.nikk.podhod.data.ErrorLog
import dev.nikk.podhod.notify.Notifications

class PodhodApp : Application() {
    override fun onCreate() {
        super.onCreate()
        try {
            System.loadLibrary("sqlcipher")
        } catch (e: Throwable) {
            Log.e("PodhodDb", "SQLCipher native library failed to load", e)
            throw IllegalStateException("Не удалось загрузить SQLCipher", e)
        }
        Notifications.createChannels(this)
        ErrorLog.installGlobalHandler(this)
    }
}
