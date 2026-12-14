package dev.nikk.podhod.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONException
import org.json.JSONObject
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Шифрование JSON-бэкапов.
 *
 * Ручной экспорт защищён паролем (PBKDF2 + AES-GCM), поэтому файл можно хранить
 * где угодно. Ежедневный авто-бэкап привязан к устройству ключом Keystore:
 * без телефона такой файл не прочитать, но и пароль каждый день вводить не нужно.
 */
object BackupCrypto {

    const val PASSWORD_FORMAT = "podhod.enc.v1"
    const val DEVICE_FORMAT = "podhod.enc.device.v1"

    private const val KEYSTORE = "AndroidKeyStore"
    private const val ALIAS = "podhod_backup_key"
    private const val ITERATIONS = 210_000
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128
    private const val MIN_PASSWORD = 8

    /** Формат файла или null, если это обычный текст. */
    fun formatOf(text: String): String? {
        val trimmed = text.trimStart()
        if (!trimmed.startsWith("{")) return null
        return try {
            val format = JSONObject(trimmed).optString("format", "")
            format.takeIf { it == PASSWORD_FORMAT || it == DEVICE_FORMAT }
        } catch (e: JSONException) {
            null
        }
    }

    fun encrypt(json: String, password: String, exportedAt: String): String {
        require(password.length >= MIN_PASSWORD) { "Пароль короче $MIN_PASSWORD символов" }
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, deriveKey(password, salt, ITERATIONS), GCMParameterSpec(TAG_BITS, iv))
        val body = cipher.doFinal(json.toByteArray(Charsets.UTF_8))
        return JSONObject()
            .put("app", "Подход")
            .put("format", PASSWORD_FORMAT)
            .put("cipher", "AES-256-GCM")
            .put("kdf", "PBKDF2-HMAC-SHA256")
            .put("iterations", ITERATIONS)
            .put("salt", encode(salt))
            .put("iv", encode(iv))
            .put("data", encode(body))
            .put("exportedAt", exportedAt)
            .toString(2)
    }

    fun decrypt(text: String, password: String): String {
        val root = envelope(text)
        requireFormat(root, PASSWORD_FORMAT)
        val salt = decode(root.getString("salt"))
        val iterations = root.optInt("iterations", ITERATIONS).coerceAtLeast(10_000)
        return open(root, deriveKey(password, salt, iterations))
    }

    fun encryptForDevice(context: Context, json: String, exportedAt: String): String {
        // Keystore сам выбирает IV для GCM: свой подставлять нельзя.
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, deviceKey(context))
        val body = cipher.doFinal(json.toByteArray(Charsets.UTF_8))
        val iv = cipher.iv
        return JSONObject()
            .put("app", "Подход")
            .put("format", DEVICE_FORMAT)
            .put("cipher", "AES-256-GCM")
            .put("iv", encode(iv))
            .put("data", encode(body))
            .put("exportedAt", exportedAt)
            .toString(2)
    }

    fun decryptForDevice(context: Context, text: String): String {
        val root = envelope(text)
        requireFormat(root, DEVICE_FORMAT)
        return open(root, deviceKey(context))
    }

    private fun open(root: JSONObject, key: SecretKey): String {
        val iv = decode(root.getString("iv"))
        val body = decode(root.getString("data"))
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
            String(cipher.doFinal(body), Charsets.UTF_8)
        } catch (e: Exception) {
            throw BackupFormatException("Неверный пароль или файл повреждён")
        }
    }

    private fun envelope(text: String): JSONObject = try {
        JSONObject(text.trim())
    } catch (e: JSONException) {
        throw BackupFormatException("Файл не похож на зашифрованный бэкап")
    }

    private fun requireFormat(root: JSONObject, expected: String) {
        val format = root.optString("format", "")
        if (format != expected) {
            throw BackupFormatException("Неизвестный формат бэкапа: $format")
        }
    }

    private fun deriveKey(password: String, salt: ByteArray, iterations: Int): SecretKey {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val bytes = try {
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
        return SecretKeySpec(bytes, "AES")
    }

    private fun deviceKey(context: Context): SecretKey {
        val store = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        val known = store.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry
        if (known != null) return known.secretKey

        val generator = javax.crypto.KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            KEYSTORE
        )
        generator.init(
            KeyGenParameterSpec.Builder(
                ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setUserAuthenticationRequired(false)
                .build()
        )
        return generator.generateKey()
    }

    private fun encode(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)

    private fun decode(text: String): ByteArray = Base64.decode(text, Base64.NO_WRAP)
}
