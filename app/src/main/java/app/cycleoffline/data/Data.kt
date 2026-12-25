package app.cycleoffline.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

// ---- Entities (original schema, mirroring the offline feature list) ----

@Entity(tableName = "period_logs")
data class PeriodLogEntity(
    @PrimaryKey val dateEpochDay: Long,
    val flow: String? = null, // light | medium | heavy
    val note: String? = null,
)

@Entity(tableName = "period_cycles")
data class PeriodCycleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startEpochDay: Long,
    val periodDays: Int = 5,
    val cycleLengthDays: Int? = null, // filled when next cycle starts
)

@Entity(tableName = "symptom_logs")
data class SymptomLogEntity(
    @PrimaryKey val dateEpochDay: Long,
    val symptomsCsv: String = "",
    val note: String? = null,
    val waterGlasses: Int = 0,
    val sleepHours: Float? = null,
)

@Entity(tableName = "weight_logs")
data class WeightLogEntity(
    @PrimaryKey val dateEpochDay: Long,
    val weightKg: Double,
    val pregnancyWeek: Int? = null,
)

@Entity(tableName = "kick_sessions")
data class KickSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateEpochDay: Long,
    val count: Int = 0,
    val startedAtMillis: Long = System.currentTimeMillis(),
)

@Entity(tableName = "letters")
data class LetterEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val body: String,
    val createdEpochDay: Long,
    val photoUri: String? = null,
)

@Entity(tableName = "mom_todos")
data class MomTodoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val category: String, // First trimester | Second | Third | Hospital bag | Baby home | Mine
    val done: Boolean = false,
    val custom: Boolean = false,
)

@Entity(tableName = "habit_tasks")
data class HabitTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorHex: String = "#C98A7D",
    val reminderMinutes: Int? = null,
    val archived: Boolean = false,
)

@Entity(tableName = "task_history")
data class TaskHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: Long,
    val dateEpochDay: Long,
    val done: Boolean = true,
)

@Entity(tableName = "affirmation_state")
data class AffirmationStateEntity(
    @PrimaryKey val affirmationId: String,
    val liked: Boolean = false,
)

@Entity(tableName = "article_state")
data class ArticleStateEntity(
    @PrimaryKey val articleId: String,
    val saved: Boolean = false,
    val read: Boolean = false,
)

@Entity(tableName = "baby_name_favorites")
data class BabyNameFavoriteEntity(
    @PrimaryKey val name: String,
    val origin: String,
)

@Entity(tableName = "stories_saved")
data class StorySavedEntity(
    @PrimaryKey val storyId: String,
    val savedEpochDay: Long,
)

// ---- DAOs ----

@Dao interface PeriodDao {
    @Query("SELECT * FROM period_cycles ORDER BY startEpochDay DESC")
    fun cycles(): Flow<List<PeriodCycleEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertCycle(c: PeriodCycleEntity)
    @Query("SELECT * FROM period_logs ORDER BY dateEpochDay DESC")
    fun logs(): Flow<List<PeriodLogEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertLog(l: PeriodLogEntity)
    @Query("SELECT COUNT(*) FROM period_cycles") suspend fun cycleCount(): Int
    @Query("SELECT * FROM period_cycles") suspend fun cyclesOnce(): List<PeriodCycleEntity>
    @Query("SELECT * FROM period_logs") suspend fun logsOnce(): List<PeriodLogEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertCycles(c: List<PeriodCycleEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertLogs(l: List<PeriodLogEntity>)
    @Query("DELETE FROM period_cycles") suspend fun clearCycles()
    @Query("DELETE FROM period_logs") suspend fun clearLogs()
}

@Dao interface SymptomDao {
    @Query("SELECT * FROM symptom_logs ORDER BY dateEpochDay DESC")
    fun all(): Flow<List<SymptomLogEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(s: SymptomLogEntity)
    @Query("SELECT * FROM symptom_logs") suspend fun allOnce(): List<SymptomLogEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAll(l: List<SymptomLogEntity>)
    @Query("DELETE FROM symptom_logs") suspend fun clear()
}

@Dao interface WeightDao {
    @Query("SELECT * FROM weight_logs ORDER BY dateEpochDay ASC")
    fun all(): Flow<List<WeightLogEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(w: WeightLogEntity)
    @Query("SELECT * FROM weight_logs") suspend fun allOnce(): List<WeightLogEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAll(l: List<WeightLogEntity>)
    @Query("DELETE FROM weight_logs") suspend fun clear()
}

@Dao interface KickDao {
    @Query("SELECT * FROM kick_sessions ORDER BY startedAtMillis DESC")
    fun all(): Flow<List<KickSessionEntity>>
    @Insert suspend fun insert(k: KickSessionEntity): Long
    @Query("UPDATE kick_sessions SET count = count + 1 WHERE id = :id") suspend fun increment(id: Long)
    @Query("SELECT * FROM kick_sessions") suspend fun allOnce(): List<KickSessionEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAll(l: List<KickSessionEntity>)
    @Query("DELETE FROM kick_sessions") suspend fun clear()
}

@Dao interface LetterDao {
    @Query("SELECT * FROM letters ORDER BY createdEpochDay DESC")
    fun all(): Flow<List<LetterEntity>>
    @Insert suspend fun insert(l: LetterEntity)
    @Query("DELETE FROM letters WHERE id = :id") suspend fun delete(id: Long)
    @Query("SELECT * FROM letters") suspend fun allOnce(): List<LetterEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAll(l: List<LetterEntity>)
    @Query("DELETE FROM letters") suspend fun clear()
}

@Dao interface TodoDao {
    @Query("SELECT * FROM mom_todos ORDER BY category, id")
    fun all(): Flow<List<MomTodoEntity>>
    @Insert suspend fun insert(t: MomTodoEntity)
    @Query("UPDATE mom_todos SET done = :done WHERE id = :id") suspend fun setDone(id: Long, done: Boolean)
    @Query("SELECT COUNT(*) FROM mom_todos") suspend fun count(): Int
    @Query("SELECT * FROM mom_todos") suspend fun allOnce(): List<MomTodoEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAll(l: List<MomTodoEntity>)
    @Query("DELETE FROM mom_todos") suspend fun clear()
}

@Dao interface HabitDao {
    @Query("SELECT * FROM habit_tasks WHERE archived = 0 ORDER BY id")
    fun tasks(): Flow<List<HabitTaskEntity>>
    @Query("SELECT * FROM task_history ORDER BY dateEpochDay DESC")
    fun history(): Flow<List<TaskHistoryEntity>>
    @Insert suspend fun insertTask(t: HabitTaskEntity): Long
    @Insert suspend fun insertHistory(h: TaskHistoryEntity)
    @Query("DELETE FROM task_history WHERE taskId = :taskId AND dateEpochDay = :day")
    suspend fun clearHistory(taskId: Long, day: Long)
    @Query("SELECT COUNT(*) FROM habit_tasks") suspend fun count(): Int
    @Query("SELECT * FROM habit_tasks") suspend fun tasksOnce(): List<HabitTaskEntity>
    @Query("SELECT * FROM task_history") suspend fun historyOnce(): List<TaskHistoryEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertTasks(l: List<HabitTaskEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertHistories(l: List<TaskHistoryEntity>)
    @Query("DELETE FROM habit_tasks") suspend fun clearTasks()
    @Query("DELETE FROM task_history") suspend fun clearHistoryAll()
}

@Dao interface ContentStateDao {
    @Query("SELECT * FROM affirmation_state") fun affirmations(): Flow<List<AffirmationStateEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertAffirmation(a: AffirmationStateEntity)
    @Query("SELECT * FROM article_state") fun articles(): Flow<List<ArticleStateEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertArticle(a: ArticleStateEntity)
    @Query("SELECT * FROM baby_name_favorites ORDER BY name") fun babyNames(): Flow<List<BabyNameFavoriteEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun addBabyName(b: BabyNameFavoriteEntity)
    @Query("DELETE FROM baby_name_favorites WHERE name = :name") suspend fun removeBabyName(name: String)
    @Query("SELECT * FROM stories_saved") fun stories(): Flow<List<StorySavedEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveStory(s: StorySavedEntity)
    @Query("SELECT * FROM affirmation_state") suspend fun affirmationsOnce(): List<AffirmationStateEntity>
    @Query("SELECT * FROM article_state") suspend fun articlesOnce(): List<ArticleStateEntity>
    @Query("SELECT * FROM baby_name_favorites") suspend fun babyNamesOnce(): List<BabyNameFavoriteEntity>
    @Query("SELECT * FROM stories_saved") suspend fun storiesOnce(): List<StorySavedEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAffirmations(l: List<AffirmationStateEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertArticles(l: List<ArticleStateEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertBabyNames(l: List<BabyNameFavoriteEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertStories(l: List<StorySavedEntity>)
    @Query("DELETE FROM affirmation_state") suspend fun clearAffirmations()
    @Query("DELETE FROM article_state") suspend fun clearArticles()
    @Query("DELETE FROM baby_name_favorites") suspend fun clearBabyNames()
    @Query("DELETE FROM stories_saved") suspend fun clearStories()
}

@Database(
    entities = [
        PeriodLogEntity::class, PeriodCycleEntity::class, SymptomLogEntity::class,
        WeightLogEntity::class, KickSessionEntity::class, LetterEntity::class,
        MomTodoEntity::class, HabitTaskEntity::class, TaskHistoryEntity::class,
        AffirmationStateEntity::class, ArticleStateEntity::class,
        BabyNameFavoriteEntity::class, StorySavedEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun periodDao(): PeriodDao
    abstract fun symptomDao(): SymptomDao
    abstract fun weightDao(): WeightDao
    abstract fun kickDao(): KickDao
    abstract fun letterDao(): LetterDao
    abstract fun todoDao(): TodoDao
    abstract fun habitDao(): HabitDao
    abstract fun contentDao(): ContentStateDao

    companion object {
        @Volatile private var instance: AppDatabase? = null
        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "cycle-offline.db")
                .build().also { instance = it }
        }
    }
}

// ---- Repository + seed ----

class Repository(private val db: AppDatabase) {
    val cycles = db.periodDao().cycles()
    val periodLogs = db.periodDao().logs()
    val symptoms = db.symptomDao().all()
    val weights = db.weightDao().all()
    val kicks = db.kickDao().all()
    val letters = db.letterDao().all()
    val todos = db.todoDao().all()
    val habits = db.habitDao().tasks()
    val habitHistory = db.habitDao().history()
    val affirmationState = db.contentDao().affirmations()
    val articleState = db.contentDao().articles()
    val babyNameFavs = db.contentDao().babyNames()

    suspend fun logPeriodStart(date: LocalDate, periodDays: Int) {
        db.periodDao().insertCycle(PeriodCycleEntity(startEpochDay = date.toEpochDay(), periodDays = periodDays))
        for (i in 0 until periodDays) {
            db.periodDao().insertLog(PeriodLogEntity(date.plusDays(i.toLong()).toEpochDay(), flow = "medium"))
        }
    }
    suspend fun saveSymptoms(date: LocalDate, symptoms: Set<String>, note: String?, water: Int, sleepHours: Float? = null) =
        db.symptomDao().upsert(SymptomLogEntity(date.toEpochDay(), symptoms.joinToString(","), note, water, sleepHours))
    suspend fun saveWeight(date: LocalDate, kg: Double, week: Int?) =
        db.weightDao().upsert(WeightLogEntity(date.toEpochDay(), kg, week))
    suspend fun startKickSession(date: LocalDate): Long =
        db.kickDao().insert(KickSessionEntity(dateEpochDay = date.toEpochDay(), count = 0))
    suspend fun incrementKick(id: Long) = db.kickDao().increment(id)
    suspend fun addLetter(title: String, body: String) =
        db.letterDao().insert(LetterEntity(title = title, body = body, createdEpochDay = LocalDate.now().toEpochDay()))
    suspend fun deleteLetter(id: Long) = db.letterDao().delete(id)
    suspend fun setTodoDone(id: Long, done: Boolean) = db.todoDao().setDone(id, done)
    suspend fun addTodo(title: String) = db.todoDao().insert(MomTodoEntity(title = title, category = "Mine", custom = true))
    suspend fun addHabit(name: String) { db.habitDao().insertTask(HabitTaskEntity(name = name)) }
    suspend fun setHabitDone(taskId: Long, date: LocalDate, done: Boolean) {
        if (done) db.habitDao().insertHistory(TaskHistoryEntity(taskId = taskId, dateEpochDay = date.toEpochDay()))
        else db.habitDao().clearHistory(taskId, date.toEpochDay())
    }
    suspend fun setAffirmationLiked(id: String, liked: Boolean) =
        db.contentDao().upsertAffirmation(AffirmationStateEntity(id, liked))
    suspend fun setArticleState(id: String, saved: Boolean, read: Boolean) =
        db.contentDao().upsertArticle(ArticleStateEntity(id, saved, read))
    suspend fun toggleBabyName(name: String, origin: String, fav: Boolean) {
        if (fav) db.contentDao().addBabyName(BabyNameFavoriteEntity(name, origin))
        else db.contentDao().removeBabyName(name)
    }

    suspend fun snapshot(settings: Map<String, String>): BackupData = BackupData(
        settings = settings,
        periodLogs = db.periodDao().logsOnce(),
        periodCycles = db.periodDao().cyclesOnce(),
        symptomLogs = db.symptomDao().allOnce(),
        weightLogs = db.weightDao().allOnce(),
        kickSessions = db.kickDao().allOnce(),
        letters = db.letterDao().allOnce(),
        todos = db.todoDao().allOnce(),
        habits = db.habitDao().tasksOnce(),
        habitHistory = db.habitDao().historyOnce(),
        affirmationState = db.contentDao().affirmationsOnce(),
        articleState = db.contentDao().articlesOnce(),
        babyNameFavorites = db.contentDao().babyNamesOnce(),
        storiesSaved = db.contentDao().storiesOnce(),
    )

    /** Replace all user data with the backup's contents (settings handled by caller). */
    suspend fun restore(data: BackupData) {
        db.periodDao().clearLogs(); db.periodDao().clearCycles()
        db.symptomDao().clear(); db.weightDao().clear(); db.kickDao().clear()
        db.letterDao().clear(); db.todoDao().clear()
        db.habitDao().clearHistoryAll(); db.habitDao().clearTasks()
        db.contentDao().clearAffirmations(); db.contentDao().clearArticles()
        db.contentDao().clearBabyNames(); db.contentDao().clearStories()
        if (data.periodCycles.isNotEmpty()) db.periodDao().insertCycles(data.periodCycles)
        if (data.periodLogs.isNotEmpty()) db.periodDao().insertLogs(data.periodLogs)
        if (data.symptomLogs.isNotEmpty()) db.symptomDao().insertAll(data.symptomLogs)
        if (data.weightLogs.isNotEmpty()) db.weightDao().insertAll(data.weightLogs)
        if (data.kickSessions.isNotEmpty()) db.kickDao().insertAll(data.kickSessions)
        if (data.letters.isNotEmpty()) db.letterDao().insertAll(data.letters)
        if (data.todos.isNotEmpty()) db.todoDao().insertAll(data.todos)
        if (data.habits.isNotEmpty()) db.habitDao().insertTasks(data.habits)
        if (data.habitHistory.isNotEmpty()) db.habitDao().insertHistories(data.habitHistory)
        if (data.affirmationState.isNotEmpty()) db.contentDao().insertAffirmations(data.affirmationState)
        if (data.articleState.isNotEmpty()) db.contentDao().insertArticles(data.articleState)
        if (data.babyNameFavorites.isNotEmpty()) db.contentDao().insertBabyNames(data.babyNameFavorites)
        if (data.storiesSaved.isNotEmpty()) db.contentDao().insertStories(data.storiesSaved)
    }

    /** Delete every user record (Profile > Delete everything). Settings/PIN handled by caller. */
    suspend fun deleteAllData() {
        db.periodDao().clearLogs(); db.periodDao().clearCycles()
        db.symptomDao().clear(); db.weightDao().clear(); db.kickDao().clear()
        db.letterDao().clear(); db.todoDao().clear()
        db.habitDao().clearHistoryAll(); db.habitDao().clearTasks()
        db.contentDao().clearAffirmations(); db.contentDao().clearArticles()
        db.contentDao().clearBabyNames(); db.contentDao().clearStories()
    }

    /** Demo seed so first launch shows a living app. All content original. */
    suspend fun seedIfEmpty() {
        if (db.periodDao().cycleCount() > 0) return
        val today = LocalDate.now()
        // Three past cycles: starts 84, 56, 27 days ago (lengths 28, 29) -> today is cycle day 28-ish demo,
        // adjusted so home shows a meaningful phase.
        val starts = listOf(today.minusDays(83), today.minusDays(55), today.minusDays(27))
        val lengths = listOf(28, 28, null)
        starts.forEachIndexed { i, s ->
            db.periodDao().insertCycle(PeriodCycleEntity(startEpochDay = s.toEpochDay(), periodDays = 5, cycleLengthDays = lengths[i]))
            for (d in 0 until 5) db.periodDao().insertLog(
                PeriodLogEntity(s.plusDays(d.toLong()).toEpochDay(), flow = if (d in 1..2) "heavy" else "medium")
            )
        }
        db.symptomDao().upsert(SymptomLogEntity(today.minusDays(1).toEpochDay(), "Calm,Good energy", "Felt steady all day", waterGlasses = 6))
        db.weightDao().upsert(WeightLogEntity(today.minusDays(14).toEpochDay(), 61.2))
        db.weightDao().upsert(WeightLogEntity(today.minusDays(7).toEpochDay(), 61.5))
        db.weightDao().upsert(WeightLogEntity(today.toEpochDay(), 61.8))
        if (db.todoDao().count() == 0) {
            listOf(
                "Book first antenatal visit" to "First trimester",
                "Start a daily vitamin routine" to "First trimester",
                "Plan the anatomy scan" to "Second trimester",
                "Choose a hospital or birth centre" to "Second trimester",
                "Pack the hospital bag" to "Hospital bag",
                "Install the car seat" to "Third trimester",
                "Stock easy freezer meals" to "Bringing baby home",
            ).forEach { (t, c) -> db.todoDao().insert(MomTodoEntity(title = t, category = c)) }
        }
        if (db.habitDao().count() == 0) {
            listOf("Drink a glass of water", "Ten-minute walk", "Vitamins", "Stretch before bed")
                .forEach { db.habitDao().insertTask(HabitTaskEntity(name = it)) }
        }
        db.letterDao().insert(LetterEntity(
            title = "A note for later",
            body = "Writing this on a quiet evening, wondering who you will be.",
            createdEpochDay = today.minusDays(3).toEpochDay(),
        ))
    }
}
