package dev.nikk.podhod

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.nikk.podhod.data.AppDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory()
    )

    @Test
    fun migratesFrom2To3WithoutLosingData() {
        val dbName = "migration-step-days.db"
        helper.createDatabase(dbName, 2).use { db ->
            db.execSQL(
                "INSERT INTO activities (id, date, kind, minutes, steps, km, note) " +
                    "VALUES ('a1', '2026-01-01', 'Ходьба', 30, 4000, 2.5, '')"
            )
        }

        val migrated = helper.runMigrationsAndValidate(
            dbName,
            3,
            true,
            AppDatabase.MIGRATION_2_3
        )
        migrated.use { db ->
            db.execSQL(
                "INSERT INTO step_days (date, steps, updated_at) " +
                    "VALUES ('2026-01-01', 4321, 0)"
            )
            db.query("SELECT steps FROM activities WHERE id = 'a1'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(4000, cursor.getInt(0))
            }
            db.query("SELECT steps FROM step_days WHERE date = '2026-01-01'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(4321, cursor.getInt(0))
            }
        }
    }
}
