package dev.nikk.podhod.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
abstract class PodhodDao {

    /* ------------------------------ Чтение ------------------------------ */

    @Query("SELECT * FROM exercises ORDER BY name")
    abstract fun exercises(): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM sessions ORDER BY started_at")
    abstract fun sessions(): Flow<List<SessionEntity>>

    @Query("SELECT * FROM session_items ORDER BY session_id, pos")
    abstract fun items(): Flow<List<SessionItemEntity>>

    @Query("SELECT * FROM item_sets ORDER BY session_id, item_pos, pos")
    abstract fun sets(): Flow<List<SetEntity>>

    @Query("SELECT * FROM templates ORDER BY pos, name")
    abstract fun templates(): Flow<List<TemplateEntity>>

    @Query("SELECT * FROM template_items ORDER BY template_id, pos")
    abstract fun templateItems(): Flow<List<TemplateItemEntity>>

    @Query("SELECT * FROM schedule ORDER BY dow")
    abstract fun schedule(): Flow<List<ScheduleEntity>>

    @Query("SELECT * FROM weights ORDER BY date")
    abstract fun weights(): Flow<List<WeightEntity>>

    @Query("SELECT * FROM activities ORDER BY date DESC")
    abstract fun activities(): Flow<List<ActivityEntity>>

    @Query("SELECT * FROM step_days ORDER BY date")
    abstract fun stepDays(): Flow<List<StepDayEntity>>

    @Query("SELECT * FROM step_days")
    abstract suspend fun stepDaysOnce(): List<StepDayEntity>

    @Query("SELECT * FROM sessions WHERE ended_at IS NULL ORDER BY started_at")
    abstract suspend fun activeSessions(): List<SessionEntity>

    @Query("SELECT * FROM session_items WHERE session_id = :sessionId ORDER BY pos")
    abstract suspend fun itemsFor(sessionId: String): List<SessionItemEntity>

    @Query("SELECT * FROM item_sets WHERE session_id = :sessionId ORDER BY item_pos, pos")
    abstract suspend fun setsFor(sessionId: String): List<SetEntity>

    @Query("SELECT COUNT(*) FROM exercises")
    abstract suspend fun exerciseCount(): Int

    @Query("SELECT COUNT(*) FROM schedule")
    abstract suspend fun scheduleCount(): Int

    @Query("SELECT * FROM weights WHERE date = :date LIMIT 1")
    abstract suspend fun weightOn(date: String): WeightEntity?

    @Query("SELECT * FROM activities WHERE date = :date AND note = :note LIMIT 1")
    abstract suspend fun activityByNote(date: String, note: String): ActivityEntity?

    /* ------------------------------ Запись ------------------------------ */

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertExercises(items: List<ExerciseEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertExercise(item: ExerciseEntity)

    @Query("DELETE FROM exercises WHERE id = :id")
    abstract suspend fun deleteExercise(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertSession(session: SessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertItems(items: List<SessionItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertSets(sets: List<SetEntity>)

    @Query("DELETE FROM session_items WHERE session_id = :sessionId")
    abstract suspend fun deleteItemsFor(sessionId: String)

    @Query("DELETE FROM item_sets WHERE session_id = :sessionId")
    abstract suspend fun deleteSetsFor(sessionId: String)

    @Query("DELETE FROM sessions WHERE id = :sessionId")
    abstract suspend fun deleteSession(sessionId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertTemplates(items: List<TemplateEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertTemplateItems(items: List<TemplateItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertSchedule(items: List<ScheduleEntity>)

    @Query("UPDATE schedule SET title = :title WHERE enabled = 1")
    abstract suspend fun setPlanTitle(title: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertWeight(item: WeightEntity)

    @Query("DELETE FROM weights WHERE id = :id")
    abstract suspend fun deleteWeight(id: String)

    @Query("DELETE FROM weights WHERE date = :date")
    abstract suspend fun deleteWeightsOn(date: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertActivity(item: ActivityEntity)

    @Query("DELETE FROM activities WHERE id = :id")
    abstract suspend fun deleteActivity(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertStepDays(items: List<StepDayEntity>)

    /* --------------------------- Транзакции --------------------------- */

    @Transaction
    open suspend fun saveSession(
        session: SessionEntity,
        itemRows: List<SessionItemEntity>,
        setRows: List<SetEntity>
    ) {
        upsertSession(session)
        deleteSetsFor(session.id)
        deleteItemsFor(session.id)
        if (itemRows.isNotEmpty()) insertItems(itemRows)
        if (setRows.isNotEmpty()) insertSets(setRows)
    }

    @Transaction
    open suspend fun removeSession(sessionId: String) {
        deleteSetsFor(sessionId)
        deleteItemsFor(sessionId)
        deleteSession(sessionId)
    }

    @Transaction
    open suspend fun seed(
        exerciseRows: List<ExerciseEntity>,
        templateRows: List<TemplateEntity>,
        templateItemRows: List<TemplateItemEntity>,
        scheduleRows: List<ScheduleEntity>
    ) {
        upsertExercises(exerciseRows)
        upsertTemplates(templateRows)
        if (templateItemRows.isNotEmpty()) upsertTemplateItems(templateItemRows)
        upsertSchedule(scheduleRows)
    }

    @Transaction
    open suspend fun replaceAll(
        exerciseRows: List<ExerciseEntity>,
        sessionRows: List<SessionEntity>,
        itemRows: List<SessionItemEntity>,
        setRows: List<SetEntity>,
        templateRows: List<TemplateEntity>,
        templateItemRows: List<TemplateItemEntity>,
        scheduleRows: List<ScheduleEntity>,
        weightRows: List<WeightEntity>,
        activityRows: List<ActivityEntity>
    ) {
        clearSessions()
        clearItems()
        clearSets()
        clearExercises()
        clearTemplates()
        clearTemplateItems()
        clearSchedule()
        clearWeights()
        clearActivities()

        if (exerciseRows.isNotEmpty()) upsertExercises(exerciseRows)
        if (sessionRows.isNotEmpty()) upsertSessions(sessionRows)
        if (itemRows.isNotEmpty()) insertItems(itemRows)
        if (setRows.isNotEmpty()) insertSets(setRows)
        if (templateRows.isNotEmpty()) upsertTemplates(templateRows)
        if (templateItemRows.isNotEmpty()) upsertTemplateItems(templateItemRows)
        if (scheduleRows.isNotEmpty()) upsertSchedule(scheduleRows)
        if (weightRows.isNotEmpty()) upsertWeights(weightRows)
        if (activityRows.isNotEmpty()) upsertActivities(activityRows)
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertSessions(items: List<SessionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertWeights(items: List<WeightEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertActivities(items: List<ActivityEntity>)

    @Query("DELETE FROM exercises")
    abstract suspend fun clearExercises()

    @Query("DELETE FROM sessions")
    abstract suspend fun clearSessions()

    @Query("DELETE FROM session_items")
    abstract suspend fun clearItems()

    @Query("DELETE FROM item_sets")
    abstract suspend fun clearSets()

    @Query("DELETE FROM templates")
    abstract suspend fun clearTemplates()

    @Query("DELETE FROM template_items")
    abstract suspend fun clearTemplateItems()

    @Query("DELETE FROM schedule")
    abstract suspend fun clearSchedule()

    @Query("DELETE FROM weights")
    abstract suspend fun clearWeights()

    @Query("DELETE FROM activities")
    abstract suspend fun clearActivities()
}
