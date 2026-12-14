package dev.nikk.podhod.ui.components

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.hardware.fingerprint.FingerprintManager
import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.nikk.podhod.ui.theme.C
import dev.nikk.podhod.ui.theme.T

/**
 * Запрещает скриншоты и запись экрана, пока экран открыт.
 * Нужен там, где виден токен тренера.
 */
@Composable
fun SecureScreen() {
    val context = LocalContext.current
    DisposableEffect(context) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }
}

/**
 * Замок на настройки. Пока личность не подтверждена, на экране нет ни токена,
 * ни адреса сервера. Отпечаток берём системным диалогом, на старых Android -
 * подтверждением PIN или графического ключа.
 */
@Composable
fun SettingsLock(onUnlocked: () -> Unit) {
    val context = LocalContext.current
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    val credentialLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        busy = false
        if (result.resultCode == Activity.RESULT_OK) {
            onUnlocked()
        } else {
            message = "Личность не подтверждена"
        }
    }

    fun confirmWithDeviceCredential() {
        val manager = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        if (manager == null || !manager.isDeviceSecure) {
            message = "На телефоне не задан PIN или графический ключ"
            return
        }
        val intent: Intent? = manager.createConfirmDeviceCredentialIntent(
            "Настройки под замком",
            "Подтверди личность, чтобы открыть настройки и токен"
        )
        if (intent == null) {
            message = "Система не дала открыть подтверждение личности"
            return
        }
        busy = true
        credentialLauncher.launch(intent)
    }

    fun ask() {
        val activity = context as? Activity
        if (activity == null) {
            message = "Замок работает только внутри приложения"
            return
        }
        if (!biometricReady(context)) {
            confirmWithDeviceCredential()
            return
        }
        busy = true
        val executor = context.mainExecutor
        val prompt = BiometricPrompt.Builder(context)
            .setTitle("Настройки под замком")
            .setSubtitle("Подтверди личность, чтобы открыть настройки и токен")
            .setNegativeButton("Отмена", executor) { _, _ ->
                busy = false
                message = "Отменено"
            }
            .build()
        prompt.authenticate(
            android.os.CancellationSignal(),
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                    busy = false
                    message = null
                    onUnlocked()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                    busy = false
                    message = errString?.toString() ?: "Не получилось подтвердить личность"
                }
            }
        )
    }

    LaunchedEffect(Unit) { ask() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Настройки закрыты", style = T.Title)
        Spacer(Modifier.height(8.dp))
        Text(
            "Токен тренера и адрес сервера видны только после подтверждения личности.",
            style = T.Body2.copy(color = C.Text2)
        )
        Spacer(Modifier.height(16.dp))
        GhostButton(
            text = if (busy) "Жду подтверждения" else "Открыть по отпечатку",
            onClick = { if (!busy) ask() },
            modifier = Modifier.fillMaxWidth(),
            enabled = !busy
        )
        val text = message
        if (text != null) {
            Spacer(Modifier.height(12.dp))
            Text(text, style = T.Small.copy(color = C.Danger))
        }
    }
}

/** Есть ли на телефоне записанный отпечаток и железо для него. */
private fun biometricReady(context: Context): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val manager = context.getSystemService(BiometricManager::class.java) ?: return false
        return manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
            BiometricManager.BIOMETRIC_SUCCESS
    }
    @Suppress("DEPRECATION")
    val fingerprint = context.getSystemService(FingerprintManager::class.java) ?: return false
    @Suppress("DEPRECATION")
    return fingerprint.isHardwareDetected && fingerprint.hasEnrolledFingerprints()
}
