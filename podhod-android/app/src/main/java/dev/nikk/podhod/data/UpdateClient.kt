package dev.nikk.podhod.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.X509EncodedKeySpec

data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val sha256: String,
    val size: Long,
    val notes: String,
    val date: String,
    val signature: String = "",
    val minSdk: Int = 0
)

class UpdateException(message: String) : Exception(message)

/**
 * Проверка и загрузка обновлений с сервера.
 * APK проверяется по SHA-256, установка идёт через системный установщик.
 */
object UpdateClient {

    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 60_000
    private const val MAX_APK_BYTES = 200L * 1024 * 1024

    suspend fun check(server: String, publicKeyPem: ByteArray? = null): UpdateInfo = withContext(Dispatchers.IO) {
        val base = normalize(server)
        val connection = open("$base/api/android/version")
        try {
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val json = try { JSONObject(text) } catch (e: Exception) { null }
            if (code !in 200..299) {
                throw UpdateException(json?.optString("message").orEmpty().ifBlank { "Сервер вернул $code" })
            }
            val info = parse(json ?: throw UpdateException("Пустой ответ сервера"))
            if (info.versionCode <= 0 || info.sha256.isBlank()) {
                throw UpdateException("Сервер не отдал версию APK")
            }
            if (publicKeyPem != null) verifyManifest(info, publicKeyPem)
            info
        } catch (e: UpdateException) {
            throw e
        } catch (e: IOException) {
            throw UpdateException("Сервер обновлений недоступен")
        } finally {
            connection.disconnect()
        }
    }

    suspend fun download(
        cacheDir: File,
        server: String,
        info: UpdateInfo,
        onProgress: (Int) -> Unit,
        verifyApk: (File) -> Unit = {}
    ): File = withContext(Dispatchers.IO) {
        val base = normalize(server)
        val url = resolveApkUrl(base, info.apkUrl)
        val dir = File(cacheDir, "updates").apply { mkdirs() }
        val target = File(dir, "podhod-" + info.versionCode + ".apk")
        if (target.exists() && target.length() > 0 && sha256(target).equals(info.sha256, ignoreCase = true)) {
            onProgress(100)
            return@withContext target
        }
        val temp = File(dir, "podhod-" + info.versionCode + ".part")
        val connection = open(url)
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw UpdateException("Не удалось скачать APK: $code")
            val total = connection.contentLengthLong.takeIf { it > 0 } ?: info.size
            if (total > MAX_APK_BYTES) throw UpdateException("APK слишком большой")
            var read = 0L
            var lastPercent = -1
            connection.inputStream.use { input ->
                temp.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        read += count
                        if (total > 0) {
                            val percent = ((read * 100) / total).toInt().coerceIn(0, 100)
                            if (percent != lastPercent) {
                                lastPercent = percent
                                onProgress(percent)
                            }
                        }
                    }
                }
            }
            val digest = sha256(temp)
            if (!digest.equals(info.sha256, ignoreCase = true)) {
                temp.delete()
                throw UpdateException("SHA-256 не совпал, файл повреждён или подменён")
            }
            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
            try {
                verifyApk(target)
            } catch (e: Throwable) {
                target.delete()
                throw e
            }
            onProgress(100)
            target
        } finally {
            connection.disconnect()
        }
    }

    fun canInstall(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return true
        return context.packageManager.canRequestPackageInstalls()
    }

    fun openInstallPermission(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        try {
            val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
                .setData(Uri.parse("package:" + context.packageName))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (e: Throwable) {
            try {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (ignored: Throwable) {
                // Оставляем пользователю настройки вручную.
            }
        }
    }

    fun install(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(
            context,
            context.packageName + ".files",
            file
        )
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(intent)
    }

    private fun parse(json: JSONObject): UpdateInfo {
        return UpdateInfo(
            versionCode = json.optInt("versionCode", 0),
            versionName = json.optString("versionName").orEmpty(),
            apkUrl = json.optString("apk").orEmpty().ifBlank { "/android/podhod.apk" },
            sha256 = json.optString("sha256").orEmpty(),
            size = json.optLong("size", 0L),
            notes = json.optString("notes").orEmpty(),
            date = json.optString("date").orEmpty(),
            signature = json.optString("signature").orEmpty(),
            minSdk = json.optInt("minSdk", 0)
        )
    }

    /**
     * Адрес APK обязан быть https и вести на тот же хост и порт, что и сервер версий.
     * Так подменённый JSON не уведёт загрузку на чужой сервер.
     */
    private fun resolveApkUrl(base: String, apkUrl: String): String {
        val raw = if (apkUrl.startsWith("http://") || apkUrl.startsWith("https://")) apkUrl else base + apkUrl
        val candidate = try {
            URL(raw)
        } catch (e: Exception) {
            throw UpdateException("Сервер отдал неверный адрес APK")
        }
        val baseUrl = try {
            URL(base)
        } catch (e: Exception) {
            throw UpdateException("Неверный адрес сервера")
        }
        if (candidate.protocol != "https" && !(candidate.protocol == "http" && isLoopback(candidate.host))) {
            throw UpdateException("APK должен скачиваться по https")
        }
        if (!candidate.host.equals(baseUrl.host, ignoreCase = true) || port(candidate) != port(baseUrl)) {
            throw UpdateException("Сервер обновлений отдал чужой адрес APK")
        }
        return candidate.toString()
    }

    private fun isLoopback(host: String): Boolean =
        host == "127.0.0.1" || host == "::1" || host.equals("localhost", ignoreCase = true)

    private fun port(url: URL): Int = if (url.port > 0) url.port else if (url.protocol == "https") 443 else 80

    private fun normalize(raw: String): String {
        var value = raw.trim()
        if (value.isEmpty()) throw UpdateException("Укажи адрес сервера в настройках")
        if (!value.startsWith("https://")) {
            if (Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://").containsMatchIn(value)) {
                val parsed = try {
                    URL(value)
                } catch (e: Exception) {
                    null
                }
                if (parsed == null || parsed.protocol != "http" || !isLoopback(parsed.host)) {
                    throw UpdateException("Сервер обновлений должен работать по https")
                }
            } else {
                value = "https://$value"
            }
        }
        return value.trimEnd('/')
    }

    private fun open(url: String): HttpURLConnection {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = CONNECT_TIMEOUT_MS
        connection.readTimeout = READ_TIMEOUT_MS
        connection.instanceFollowRedirects = false
        connection.setRequestProperty("Accept", "application/json, application/octet-stream")
        connection.setRequestProperty("User-Agent", "Podhod-Android")
        return connection
    }

    /**
     * Манифест подписывается офлайн-ключом на компьютере. Если подпись не сходится,
     * значит файл версии подменили по дороге или на сервере.
     */
    fun verifyManifest(info: UpdateInfo, publicKeyPem: ByteArray) {
        if (info.signature.isBlank()) {
            throw UpdateException("Сервер не подписал описание обновления")
        }
        val signature = try {
            android.util.Base64.decode(info.signature, android.util.Base64.DEFAULT)
        } catch (e: Exception) {
            throw UpdateException("Подпись обновления испорчена")
        }
        val key = try {
            val der = pemToDer(publicKeyPem)
            KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(der))
        } catch (e: Exception) {
            throw UpdateException("Ключ проверки обновлений не читается")
        }
        val verifier = Signature.getInstance("SHA256withECDSA")
        verifier.initVerify(key)
        verifier.update(canonical(info).toByteArray(Charsets.UTF_8))
        val ok = try {
            verifier.verify(signature)
        } catch (e: Exception) {
            false
        }
        if (!ok) throw UpdateException("Подпись обновления не совпала, обновление отменено")
    }

    /** Тот же порядок полей, что и в deploy.sh: подпись считается по этой строке. */
    fun canonical(info: UpdateInfo): String = listOf(
        info.versionCode.toString(),
        info.versionName,
        info.apkUrl,
        info.sha256,
        info.size.toString(),
        info.date,
        info.minSdk.toString()
    ).joinToString("\n")

    /**
     * Отпечаток сертификата скачанного APK должен совпасть с отпечатком установленного
     * приложения. Так подменённый файл нельзя поставить даже при верном SHA-256.
     */
    fun verifySignerCertificate(context: Context, apk: File, expectedSha256: String) {
        val expected = normalizeSha(expectedSha256)
        if (expected.isEmpty()) throw UpdateException("Не задан отпечаток релизного сертификата")
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        val archive = try {
            context.packageManager.getPackageArchiveInfo(apk.path, flags)
        } catch (e: Exception) {
            null
        } ?: throw UpdateException("Скачанный APK не читается")
        if (archive.packageName != context.packageName) {
            throw UpdateException("В APK другое имя пакета")
        }
        val certificates = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            archive.signingInfo?.apkContentsSigners
        } else {
            @Suppress("DEPRECATION")
            archive.signatures
        } ?: throw UpdateException("APK без подписи")
        if (certificates.isEmpty()) throw UpdateException("APK без подписи")
        val matches = certificates.count { signature ->
            val digest = MessageDigest.getInstance("SHA-256").digest(signature.toByteArray())
            digest.joinToString("") { "%02x".format(it.toInt() and 0xff) } == expected
        }
        if (matches != 1 || certificates.size != 1) {
            throw UpdateException("APK подписан не тем ключом, установка отменена")
        }
    }

    private fun normalizeSha(value: String): String =
        value.lowercase().replace(":", "").replace(" ", "").trim()

    private fun pemToDer(pem: ByteArray): ByteArray {
        val text = String(pem, Charsets.UTF_8)
            .filter { !it.isWhitespace() }
            .replace("-----BEGINPUBLICKEY-----", "")
            .replace("-----ENDPUBLICKEY-----", "")
        return android.util.Base64.decode(text, android.util.Base64.DEFAULT)
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }
}
