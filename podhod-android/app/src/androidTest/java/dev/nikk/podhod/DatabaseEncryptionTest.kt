package dev.nikk.podhod

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.nikk.podhod.data.DatabaseCrypto
import net.zetetic.database.sqlcipher.SQLiteDatabase as CipherDatabase
import net.zetetic.database.sqlcipher.SQLiteDatabaseHook
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Перевод старой незашифрованной базы на SQLCipher без потери строк. */
@RunWith(AndroidJUnit4::class)
class DatabaseEncryptionTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val dbName = "enc-test.db"

    private val file: File get() = context.getDatabasePath(dbName)
    private val dir: File? get() = file.parentFile

    @Before
    fun setUp() = dropAll()

    @After
    fun tearDown() = dropAll()

    @Test
    fun convertsPlaintextDatabaseAndKeepsRows() {
        dir?.mkdirs()
        val plain = android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(file, null)
        plain.execSQL("CREATE TABLE notes (id INTEGER PRIMARY KEY, body TEXT NOT NULL)")
        plain.execSQL("INSERT INTO notes (body) VALUES ('жим 100x5')")
        plain.version = 7
        plain.close()
        assertTrue(isPlaintext(file))

        val passphrase = DatabaseCrypto.passphrase(context, dbName)

        assertFalse("файл должен перестать быть plaintext", isPlaintext(file))
        assertTrue("старая база должна остаться бэкапом", File(dir, "$dbName.pre-encryption").exists())
        assertFalse("временный файл не должен остаться", File(dir, "$dbName.enc").exists())

        val db = CipherDatabase.openDatabase(
            file.path,
            passphrase,
            null,
            CipherDatabase.OPEN_READONLY,
            null as SQLiteDatabaseHook?
        )
        try {
            db.rawQuery("SELECT body FROM notes", null).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("жим 100x5", cursor.getString(0))
            }
            assertEquals("версия схемы должна сохраниться", 7, db.version)
        } finally {
            db.close()
        }
    }

    @Test
    fun keyIsStableBetweenOpens() {
        dir?.mkdirs()
        val plain = android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(file, null)
        plain.execSQL("CREATE TABLE notes (id INTEGER PRIMARY KEY, body TEXT NOT NULL)")
        plain.close()

        val first = DatabaseCrypto.passphrase(context, dbName)
        val second = DatabaseCrypto.passphrase(context, dbName)
        assertArrayEquals("ключ не должен меняться", first, second)

        val db = CipherDatabase.openDatabase(
            file.path,
            second,
            null,
            CipherDatabase.OPEN_READONLY,
            null as SQLiteDatabaseHook?
        )
        try {
            db.rawQuery("SELECT count(*) FROM notes", null).use { assertTrue(it.moveToFirst()) }
        } finally {
            db.close()
        }
    }

    @Test
    fun plaintextReaderCannotReadEncryptedFile() {
        dir?.mkdirs()
        val plain = android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(file, null)
        plain.execSQL("CREATE TABLE notes (id INTEGER PRIMARY KEY, body TEXT NOT NULL)")
        plain.close()

        DatabaseCrypto.passphrase(context, dbName)

        val reader = android.database.sqlite.SQLiteDatabase.openDatabase(
            file.path,
            null,
            android.database.sqlite.SQLiteDatabase.OPEN_READONLY
        )
        try {
            reader.rawQuery("SELECT count(*) FROM notes", null).use { cursor ->
                cursor.moveToFirst()
            }
            org.junit.Assert.fail("Без ключа данные читаться не должны")
        } catch (expected: android.database.sqlite.SQLiteException) {
            // так и должно быть: файл зашифрован
        } finally {
            reader.close()
        }
    }

    @Test
    fun openCopyIsRemovedAfterGracePeriod() {
        dir?.mkdirs()
        val plain = android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(file, null)
        plain.execSQL("CREATE TABLE notes (id INTEGER PRIMARY KEY, body TEXT NOT NULL)")
        plain.execSQL("INSERT INTO notes (body) VALUES ('присед 80x8')")
        plain.close()

        DatabaseCrypto.passphrase(context, dbName)
        val backup = File(dir, "$dbName.pre-encryption")
        assertTrue("копия должна остаться сразу после миграции", backup.exists())

        assertTrue(backup.setLastModified(System.currentTimeMillis() - 2 * 60 * 60 * 1000))
        DatabaseCrypto.passphrase(context, dbName)
        assertTrue("через два часа открытая копия должна исчезнуть", !backup.exists())

        val encrypted = File(dir, dbName)
        assertTrue("сама база должна остаться на месте", encrypted.length() > 512)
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
