package dev.nikk.podhod.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Database(
    entities = [
        ExerciseEntity::class,
        SessionEntity::class,
        SessionItemEntity::class,
        SetEntity::class,
        TemplateEntity::class,
        TemplateItemEntity::class,
        ScheduleEntity::class,
        WeightEntity::class,
        ActivityEntity::class,
        StepDayEntity::class
    ],
    version = 3,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun dao(): PodhodDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        /** Индекс по дате тренировки: история и статистика перестают сканировать всю таблицу. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sessions_date` ON `sessions` (`date`)")
            }
        }

        /** Дневная история шагов: дата первичным ключом, одна строка на день. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `step_days` (" +
                        "`date` TEXT NOT NULL, " +
                        "`steps` INTEGER NOT NULL, " +
                        "`updated_at` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`date`))"
                )
            }
        }

        fun get(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: build(context).also { instance = it }
            }
        }

        /**
         * База открывается через SQLCipher. Ключ живёт в Keystore, старый
         * незашифрованный файл переводится на шифрование при первом открытии.
         */
        private fun build(context: Context): AppDatabase {
            val app = context.applicationContext
            val passphrase = DatabaseCrypto.passphrase(app)
            return Room.databaseBuilder(app, AppDatabase::class.java, "podhod.db")
                .openHelperFactory(SupportOpenHelperFactory(passphrase))
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
        }
    }
}
