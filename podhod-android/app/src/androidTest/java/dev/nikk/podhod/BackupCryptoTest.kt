package dev.nikk.podhod

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.nikk.podhod.data.BackupCrypto
import dev.nikk.podhod.data.BackupFormatException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BackupCryptoTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val payload = """{"app":"Подход","exercises":[{"name":"Жим лёжа"}]}"""

    @Test
    fun passwordBackupRoundTrip() {
        val encrypted = BackupCrypto.encrypt(payload, "nikk-pass-1", "2026-01-01T10:00")
        assertTrue(encrypted.contains("podhod.enc.v1"))
        assertTrue("исходный текст не должен остаться в файле", !encrypted.contains("Жим"))
        assertEquals(BackupCrypto.PASSWORD_FORMAT, BackupCrypto.formatOf(encrypted))
        assertEquals(payload, BackupCrypto.decrypt(encrypted, "nikk-pass-1"))
    }

    @Test
    fun wrongPasswordRejected() {
        val encrypted = BackupCrypto.encrypt(payload, "nikk-pass-1", "2026-01-01T10:00")
        try {
            BackupCrypto.decrypt(encrypted, "nikk-pass-2")
            fail("Должна быть ошибка про неверный пароль")
        } catch (expected: BackupFormatException) {
            assertTrue(expected.message!!.contains("пароль", ignoreCase = true))
        }
    }

    @Test
    fun deviceBackupRoundTrip() {
        val encrypted = BackupCrypto.encryptForDevice(context, payload, "2026-01-01T10:00")
        assertEquals(BackupCrypto.DEVICE_FORMAT, BackupCrypto.formatOf(encrypted))
        assertEquals(payload, BackupCrypto.decryptForDevice(context, encrypted))
    }

    @Test
    fun plainJsonIsNotTreatedAsEncrypted() {
        assertNull(BackupCrypto.formatOf(payload))
        assertNull(BackupCrypto.formatOf("не json вообще"))
    }

    @Test
    fun shortPasswordRejected() {
        try {
            BackupCrypto.encrypt(payload, "123", "2026-01-01T10:00")
            fail("Короткий пароль должен отклоняться")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message!!.contains("8"))
        }
    }
}
