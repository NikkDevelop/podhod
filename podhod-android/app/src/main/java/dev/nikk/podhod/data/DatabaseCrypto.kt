package dev.nikk.podhod.data

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.util.Log
import net.zetetic.database.sqlcipher.SQLiteDatabase as CipherDatabase
import net.zetetic.database.sqlcipher.SQLiteDatabaseHook
import java.io.File

/**
 * Открытие базы с ключом плюс разовый перевод старой незашифрованной базы
 * в SQLCipher. Данные не теряются: копия пишется в отдельный файл и
 * подменяется только после проверки целостности.
 */
object DatabaseCrypto {

    private const val TAG = "PodhodDb"
    private const val DB_NAME = "podhod.db"
    private const val HEADER = "SQLite format 3\u0000"
    private const val BACKUP_SUFFIX = ".pre-encryption"

    /** Сколько открытая копия базы лежит рядом на случай беды, потом удаляется. */
    private const val BACKUP_TTL_MS = 60L * 60 * 1000

    /** Ключ базы, готовый для [net.zetetic.database.sqlcipher.SupportOpenHelperFactory]. */
    fun passphrase(context: Context, dbName: String = DB_NAME): ByteArray =
        passphraseText(openKey(context, dbName)).toByteArray(Charsets.UTF_8)

    /**
     * Ключ базы. Если база ещё не зашифрована, она шифруется прямо здесь.
     * Если ключ в Keystore потерян, а база зашифрована, приложение честно падает
     * вместо создания новой пустой базы.
     */
    private fun openKey(context: Context, dbName: String): ByteArray {
        val file = context.applicationContext.getDatabasePath(dbName)
        file.parentFile?.mkdirs()

        if (!file.exists() || file.length() == 0L) {
            return DatabaseKey.loadOrCreate(context)
        }

        if (!isPlaintext(file)) {
            dropStaleBackup(file)
            return DatabaseKey.existing(context)
                ?: throw IllegalStateException(
                    "База зашифрована, а ключ устройства не найден. Нужна переустановка или восстановление из бэкапа."
                )
        }

        val key = DatabaseKey.loadOrCreate(context)
        encryptInPlace(file, dbName, key)
        return key
    }

    /**
     * После перевода на шифрование рядом остаётся копия без шифрования. Она нужна
     * только на случай сбоя, поэтому через час удаляется: иначе смысл шифрования теряется.
     */
    private fun dropStaleBackup(file: File) {
        val backup = File(file.parentFile, file.name + BACKUP_SUFFIX)
        if (!backup.exists()) return
        if (file.length() < 512) return
        if (System.currentTimeMillis() - backup.lastModified() < BACKUP_TTL_MS) return
        backup.delete()
        File(backup.path + "-wal").delete()
        File(backup.path + "-shm").delete()
        Log.i(TAG, "Открытая копия базы удалена")
    }

    private fun passphraseText(key: ByteArray): String {
        val hex = StringBuilder(key.size * 2)
        for (byte in key) hex.append(String.format("%02x", byte))
        return hex.toString()
    }

    private fun isPlaintext(file: File): Boolean {
        if (file.length() < HEADER.length) return false
        val head = ByteArray(HEADER.length)
        file.inputStream().use { stream ->
            var read = 0
            while (read < head.size) {
                val step = stream.read(head, read, head.size - read)
                if (step < 0) return false
                read += step
            }
        }
        return String(head, Charsets.UTF_8) == HEADER
    }

    private fun encryptInPlace(file: File, dbName: String, key: ByteArray) {
        val dir = file.parentFile ?: throw IllegalStateException("Нет папки базы")
        val temp = File(dir, "$dbName.enc")
        val backup = File(dir, "$dbName$BACKUP_SUFFIX")
        val passphrase = passphraseText(key)

        temp.delete()
        try {
            copyIntoEncrypted(file, temp, passphrase)
        } catch (e: Exception) {
            Log.e(TAG, "Не удалось зашифровать базу", e)
            temp.delete()
            throw e
        }

        verify(temp, passphrase)
        swap(file, temp, backup)
        Log.i(TAG, "База переведена на SQLCipher")
    }

    private fun copyIntoEncrypted(source: File, target: File, passphrase: String) {
        val plain = SQLiteDatabase.openDatabase(
            source.path,
            null,
            SQLiteDatabase.OPEN_READWRITE
        )
        val encrypted = CipherDatabase.openDatabase(
            target.path,
            passphrase.toByteArray(Charsets.UTF_8),
            null,
            CipherDatabase.OPEN_READWRITE or CipherDatabase.CREATE_IF_NECESSARY,
            null as SQLiteDatabaseHook?
        )
        try {
            encrypted.setForeignKeyConstraintsEnabled(false)
            val schema = readSchema(plain)
            val version = plain.version
            encrypted.beginTransaction()
            try {
                schema.filter { it.type == "table" }.forEach { encrypted.execSQL(it.sql) }
                schema.filter { it.type != "table" }.forEach { encrypted.execSQL(it.sql) }
                for (table in schema.filter { it.type == "table" }.map { it.name }) {
                    copyRows(plain, encrypted, table)
                }
                encrypted.version = version
                encrypted.setTransactionSuccessful()
            } finally {
                encrypted.endTransaction()
            }
            encrypted.rawExecSQL("PRAGMA wal_checkpoint(TRUNCATE)")
        } finally {
            encrypted.close()
            plain.close()
        }
    }

    private class SchemaEntry(val type: String, val name: String, val sql: String)

    private fun readSchema(db: SQLiteDatabase): List<SchemaEntry> {
        val entries = mutableListOf<SchemaEntry>()
        db.rawQuery(
            "SELECT type, name, sql FROM sqlite_master " +
                "WHERE sql IS NOT NULL AND name NOT LIKE 'sqlite_%'",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                entries += SchemaEntry(
                    cursor.getString(0),
                    cursor.getString(1),
                    cursor.getString(2)
                )
            }
        }
        return entries
    }

    private fun copyRows(source: SQLiteDatabase, target: CipherDatabase, table: String) {
        val columns = mutableListOf<String>()
        source.rawQuery("PRAGMA table_info(`$table`)", null).use { cursor ->
            val nameIndex = cursor.getColumnIndexOrThrow("name")
            while (cursor.moveToNext()) columns += cursor.getString(nameIndex)
        }
        if (columns.isEmpty()) return

        val columnList = columns.joinToString(", ") { "`$it`" }
        val placeholders = columns.joinToString(", ") { "?" }
        val insert = "INSERT INTO `$table` ($columnList) VALUES ($placeholders)"

        source.rawQuery("SELECT $columnList FROM `$table`", null).use { cursor ->
            while (cursor.moveToNext()) {
                val args = arrayOfNulls<Any>(columns.size)
                for (index in columns.indices) {
                    args[index] = when (cursor.getType(index)) {
                        Cursor.FIELD_TYPE_NULL -> null
                        Cursor.FIELD_TYPE_INTEGER -> cursor.getLong(index)
                        Cursor.FIELD_TYPE_FLOAT -> cursor.getDouble(index)
                        Cursor.FIELD_TYPE_BLOB -> cursor.getBlob(index)
                        else -> cursor.getString(index)
                    }
                }
                target.execSQL(insert, args)
            }
        }
    }

    private fun verify(encrypted: File, passphrase: String) {
        val check = CipherDatabase.openDatabase(
            encrypted.path,
            passphrase.toByteArray(Charsets.UTF_8),
            null,
            CipherDatabase.OPEN_READONLY,
            null as SQLiteDatabaseHook?
        )
        try {
            check.rawQuery("PRAGMA integrity_check", null).use { cursor ->
                val ok = cursor.moveToFirst() && cursor.getString(0).equals("ok", ignoreCase = true)
                if (!ok) throw IllegalStateException("Копия базы не прошла проверку целостности")
            }
        } finally {
            check.close()
        }
        File(encrypted.path + "-wal").delete()
        File(encrypted.path + "-shm").delete()
    }

    private fun swap(file: File, temp: File, backup: File) {
        backup.delete()
        if (!file.renameTo(backup)) {
            temp.delete()
            throw IllegalStateException("Не удалось отложить старую базу")
        }
        if (!temp.renameTo(file)) {
            backup.renameTo(file)
            temp.delete()
            throw IllegalStateException("Не удалось поставить зашифрованную базу на место")
        }
        File(file.path + "-wal").delete()
        File(file.path + "-shm").delete()
        File(file.path + "-journal").delete()
        File(backup.path + "-wal").delete()
        File(backup.path + "-shm").delete()
    }
}
