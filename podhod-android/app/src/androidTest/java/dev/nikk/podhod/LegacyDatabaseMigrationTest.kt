package dev.nikk.podhod

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.nikk.podhod.data.AppDatabase
import dev.nikk.podhod.data.DatabaseCrypto
import dev.nikk.podhod.data.StepDayEntity
import dev.nikk.podhod.data.WeightEntity
import kotlinx.coroutines.runBlocking
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Полный сценарий пользователя: была обычная база Room, приложение обновилось,
 * база стала зашифрованной, данные на месте и Room принимает свою схему.
 */
@RunWith(AndroidJUnit4::class)
class LegacyDatabaseMigrationTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val dbName = "legacy-enc.db"

    private val file: File get() = context.getDatabasePath(dbName)
    private val dir: File? get() = file.parentFile

    @Before
    fun setUp() = dropAll()

    @After
    fun tearDown() = dropAll()

    @Test
    fun plaintextRoomDatabaseSurvivesEncryption() = runBlocking {
        dir?.mkdirs()
        val legacy = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3)
            .build()
        legacy.dao().upsertWeight(WeightEntity("w1", "2026-01-02", 78.5))
        legacy.dao().upsertStepDays(listOf(StepDayEntity("2026-01-02", 8123, 123L)))
        legacy.close()

        assertTrue("до миграции база должна быть plaintext", isPlaintext(file))

        val passphrase = DatabaseCrypto.passphrase(context, dbName)
        assertTrue("после миграции файла plaintext быть не должно", !isPlaintext(file))

        val migrated = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .openHelperFactory(SupportOpenHelperFactory(passphrase))
            .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3)
            .build()
        try {
            val weight = migrated.dao().weightOn("2026-01-02")
            assertEquals(78.5, weight!!.kg, 0.001)
            val days = migrated.dao().stepDaysOnce()
            assertEquals(1, days.size)
            assertEquals(8123, days.first().steps)
            assertEquals(123L, days.first().updatedAt)

            migrated.dao().upsertWeight(WeightEntity("w2", "2026-01-03", 79.0))
            assertEquals(79.0, migrated.dao().weightOn("2026-01-03")!!.kg, 0.001)
        } finally {
            migrated.close()
        }
    }

    private fun isPlaintext(target: File): Boolean {
        if (!target.exists() || target.length() < 16) return false
        val head = ByteArray(16)
        target.inputStream().use { it.read(head) }
        return String(head, Charsets.UTF_8) == "SQLite format 3\u0000"
    }

    private fun dropAll() {
        listOf("", "-wal", "-shm", "-journal", ".enc", ".pre-encryption").forEach {
            File(dir, dbName + it).delete()
        }
        File(dir, "$dbName.enc-wal").delete()
        File(dir, "$dbName.enc-shm").delete()
    }
}
