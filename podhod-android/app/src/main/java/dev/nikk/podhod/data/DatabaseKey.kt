package dev.nikk.podhod.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Парольная фраза для SQLCipher: случайные 32 байта, которые никогда не лежат
 * на диске в открытом виде. Хранится только обёрнутой ключом Android Keystore.
 */
object DatabaseKey {

    private const val PREFS = "podhod_secure"
    private const val FIELD = "db_key_v1"
    private const val ALIAS = "podhod_db_key"
    private const val KEYSTORE = "AndroidKeyStore"
    private const val PREFIX = "v1:"
    private const val TAG_BITS = 128
    private const val KEY_BYTES = 32

    /** Есть ли уже сохранённый ключ. Нужен, чтобы не создать новый поверх зашифрованной базы. */
    fun exists(context: Context): Boolean =
        prefs(context).getString(FIELD, null) != null

    /**
     * Ключ, который уже был создан. Если его нет - это либо первая установка,
     * либо потерянный Keystore. Второй случай не лечится автоматически.
     */
    fun existing(context: Context): ByteArray? {
        val stored = prefs(context).getString(FIELD, null) ?: return null
        require(stored.startsWith(PREFIX)) { "Неизвестный формат ключа базы" }
        val raw = Base64.decode(stored.removePrefix(PREFIX), Base64.NO_WRAP)
        require(raw.size > 12) { "Повреждённый ключ базы" }
        val iv = raw.copyOfRange(0, 12)
        val body = raw.copyOfRange(12, raw.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, keystoreKey(), GCMParameterSpec(TAG_BITS, iv))
        return cipher.doFinal(body)
    }

    /** Существующий ключ или новый, сразу сохранённый в обёрнутом виде. */
    fun loadOrCreate(context: Context): ByteArray {
        existing(context)?.let { return it }
        val fresh = ByteArray(KEY_BYTES).also { java.security.SecureRandom().nextBytes(it) }
        wrap(context, fresh)
        return fresh
    }

    private fun wrap(context: Context, passphrase: ByteArray) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, keystoreKey())
        val body = cipher.doFinal(passphrase)
        val payload = ByteArray(cipher.iv.size + body.size)
        cipher.iv.copyInto(payload, 0)
        body.copyInto(payload, cipher.iv.size)
        val encoded = PREFIX + Base64.encodeToString(payload, Base64.NO_WRAP)
        prefs(context).edit().putString(FIELD, encoded).commit()
    }

    private fun keystoreKey(): SecretKey {
        val store = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        val known = store.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry
        if (known != null) return known.secretKey

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setUserAuthenticationRequired(false)
                .build()
        )
        return generator.generateKey()
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
