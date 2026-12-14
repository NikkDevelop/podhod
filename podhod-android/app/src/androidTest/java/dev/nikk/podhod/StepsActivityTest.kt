package dev.nikk.podhod

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.nikk.podhod.data.AppDatabase
import dev.nikk.podhod.data.PodhodRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StepsActivityTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: PodhodRepository

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        repository = PodhodRepository(db.dao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun stepsActivityIsCreatedAndUpdatedWithoutDuplicates() = runBlocking {
        repository.saveStepsActivity("2026-12-13", 1200)
        repository.saveStepsActivity("2026-12-13", 1800)

        var activities = repository.bundle.first().activities
        assertEquals(1, activities.size)
        assertEquals("Ходьба", activities[0].kind)
        assertEquals(1800, activities[0].steps)
        assertEquals("с шагомера", activities[0].note)

        repository.saveStepsActivity("2026-12-13", 1500)
        activities = repository.bundle.first().activities
        assertEquals(1, activities.size)
        assertEquals(1800, activities[0].steps)
    }
}
