package dev.nikk.podhod

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.nikk.podhod.data.CoachStore
import dev.nikk.podhod.data.TokenCipher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TokenSecurityTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        context.getSharedPreferences("podhod_coach", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @Test
    fun cipherRoundTrip() {
        val value = "test-token-0123456789abcdef"
        val encrypted = TokenCipher.encrypt(value)
        assertTrue(encrypted.startsWith("v1:"))
        assertFalse(encrypted.contains(value))
        assertEquals(value, TokenCipher.decrypt(encrypted))
    }

    @Test
    fun damagedCiphertextReturnsNull() {
        val encrypted = TokenCipher.encrypt("secret-token")
        val broken = encrypted.dropLast(4) + "AAAA"
        assertNull(TokenCipher.decrypt(broken))
    }

    @Test
    fun plaintextTokenMigratesToCiphertext() {
        val prefs = context.getSharedPreferences("podhod_coach", Context.MODE_PRIVATE)
        prefs.edit().putString("token", "legacy-token-123").commit()

        val store = CoachStore(context)
        assertEquals("legacy-token-123", store.config.value.token)

        val stored = prefs.getString("token", "").orEmpty()
        assertTrue(stored.startsWith("v1:"))
        assertFalse(stored.contains("legacy-token-123"))
    }

    @Test
    fun setTokenStoresOnlyCiphertext() {
        val store = CoachStore(context)
        store.setToken("new-token-456")

        val prefs = context.getSharedPreferences("podhod_coach", Context.MODE_PRIVATE)
        val stored = prefs.getString("token", "").orEmpty()
        assertTrue(stored.startsWith("v1:"))
        assertFalse(stored.contains("new-token-456"))
        assertEquals("new-token-456", CoachStore(context).config.value.token)
    }
}
