package app.cycleoffline.data

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase
import app.cycleoffline.health.BodyMath
import app.cycleoffline.health.PeriodEditError
import app.cycleoffline.health.PeriodHistoryMath
import app.cycleoffline.health.PeriodSpan
import app.cycleoffline.reminders.AlarmReceiver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate

// ---- Entities (original schema, mirroring the offline feature list) ----

@Entity(tableName = "period_logs")
data class PeriodLogEntity(
    @PrimaryKey val dateEpochDay: Long,
    val flow: String? = null, // spotting | light | medium | heavy
    val note: String? = null,
    @ColumnInfo(defaultValue = "0") val isDemo: Boolean = false,
)

@Entity(tableName = "period_cycles")
data class PeriodCycleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startEpochDay: Long,
    val periodDays: Int = 5,
    val cycleLengthDays: Int? = null, // filled when next cycle starts
    @ColumnInfo(defaultValue = "0") val isDemo: Boolean = false,
)

@Entity(tableName = "symptom_logs")
data class SymptomLogEntity(
    @PrimaryKey val dateEpochDay: Long,
    val symptomsCsv: String = "",
    val note: String? = null,
    val waterGlasses: Int = 0,
    val sleepHours: Float? = null,
    @ColumnInfo(defaultValue = "0") val isDemo: Boolean = false,
)

@Entity(tableName = "weight_logs")
data class WeightLogEntity(
    @PrimaryKey val dateEpochDay: Long,
    val weightKg: Double,
    val pregnancyWeek: Int? = null,
    @ColumnInfo(defaultValue = "0") val isDemo: Boolean = false,
)

@Entity(tableName = "kick_sessions")
data class KickSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateEpochDay: Long,
    val count: Int = 0,
    val startedAtMillis: Long = System.currentTimeMillis(),
    /** Null while the session is running; set by finishKickSession (Wave B duration/history). */
    val endedAtMillis: Long? = null,
    @ColumnInfo(defaultValue = "0") val isDemo: Boolean = false,
)

@Entity(tableName = "letters")
data class LetterEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val body: String,
    val createdEpochDay: Long,
    /** Legacy external URI (pre-Wave-B). New photos are copied into app storage: [photoLocalPath]. */
    val photoUri: String? = null,
    val updatedEpochDay: Long? = null,
    /** Absolute path under files/letter_photos, copied in by copyLetterPhoto. Backed up (see Backup.kt). */
    val photoLocalPath: String? = null,
    @ColumnInfo(defaultValue = "0") val isDemo: Boolean = false,
)

@Entity(tableName = "mom_todos")
data class MomTodoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val category: String, // First trimester | Second | Third | Hospital bag | Baby home | Mine
    val done: Boolean = false,
    val custom: Boolean = false,
    @ColumnInfo(defaultValue = "0") val isDemo: Boolean = false,
)

@Entity(tableName = "habit_tasks")
data class HabitTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorHex: String = "#C98A7D",
    val reminderMinutes: Int? = null,
    val archived: Boolean = false,
    @ColumnInfo(defaultValue = "0") val isDemo: Boolean = false,
)

@Entity(tableName = "task_history")
data class TaskHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: Long,
    val dateEpochDay: Long,
    val done: Boolean = true,
    @ColumnInfo(defaultValue = "0") val isDemo: Boolean = false,
)

@Entity(tableName = "affirmation_state")
data class AffirmationStateEntity(
    @PrimaryKey val affirmationId: String,
    val liked: Boolean = false,
    @ColumnInfo(defaultValue = "0") val isDemo: Boolean = false,
)

@Entity(tableName = "article_state")
data class ArticleStateEntity(
    @PrimaryKey val articleId: String,
    val saved: Boolean = false,
    val read: Boolean = false,
    @ColumnInfo(defaultValue = "0") val isDemo: Boolean = false,
)

@Entity(tableName = "baby_name_favorites")
data class BabyNameFavoriteEntity(
    @PrimaryKey val name: String,
    val origin: String,
    val gender: String? = null,
    val addedEpochDay: Long? = null,
    @ColumnInfo(defaultValue = "0") val isDemo: Boolean = false,
)

@Entity(tableName = "stories_saved")
data class StorySavedEntity(
    @PrimaryKey val storyId: String,
    val savedEpochDay: Long,
    @ColumnInfo(defaultValue = "0") val isDemo: Boolean = false,
)

/**
 * Singleton (id = 1) real body measurements, canonical cm/kg. Null means
 * "not entered" — there is deliberately no default height/weight here, so
 * BMI/gain bands can never be computed from placeholders (audit gap #7).
 * The legacy Settings.heightCm/prePregnancyWeightKg defaults remain only as
 * UI slider seeds until the UI stream switches to this table; nothing in
 * the data layer reads them.
 */
@Entity(tableName = "body_profile")
data class BodyProfileEntity(
    @PrimaryKey val id: Int = 1,
    val heightCm: Double? = null,
    val prePregnancyWeightKg: Double? = null,
    val updatedAtMillis: Long = 0,
)

/** Session duration once finished; null while running or if clocks disagree. */
val KickSessionEntity.durationMillis: Long?
    get() = endedAtMillis?.let { end -> (end - startedAtMillis).takeIf { it >= 0 } }

// ---- DAOs ----

@Dao interface PeriodDao {
    // Real profile only by default: demo/explore rows (isDemo=1) never reach
    // predictions, patterns or backup through these queries.
    @Query("SELECT * FROM period_cycles WHERE isDemo = 0 ORDER BY startEpochDay DESC")
    fun cycles(): Flow<List<PeriodCycleEntity>>
    @Query("SELECT * FROM period_cycles ORDER BY startEpochDay DESC")
    fun cyclesIncludingDemo(): Flow<List<PeriodCycleEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertCycle(c: PeriodCycleEntity)
    @Query("SELECT * FROM period_logs WHERE isDemo = 0 ORDER BY dateEpochDay DESC")
    fun logs(): Flow<List<PeriodLogEntity>>
    @Query("SELECT * FROM period_logs ORDER BY dateEpochDay DESC")
    fun logsIncludingDemo(): Flow<List<PeriodLogEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertLog(l: PeriodLogEntity)
    @Query("SELECT COUNT(*) FROM period_cycles WHERE isDemo = 0") suspend fun cycleCount(): Int
    @Query("SELECT COUNT(*) FROM period_cycles WHERE isDemo = 1") suspend fun demoCycleCount(): Int
    @Query("SELECT * FROM period_cycles WHERE isDemo = 0") suspend fun cyclesOnce(): List<PeriodCycleEntity>
    @Query("SELECT * FROM period_logs WHERE isDemo = 0") suspend fun logsOnce(): List<PeriodLogEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertCycles(c: List<PeriodCycleEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertLogs(l: List<PeriodLogEntity>)
    @Query("DELETE FROM period_cycles") suspend fun clearCycles()
    @Query("DELETE FROM period_logs") suspend fun clearLogs()
    // Wave 1 (Stream A): undo / flow support. Queries only — no schema change.
    @Query("SELECT * FROM period_cycles WHERE startEpochDay = :day AND isDemo = 0 LIMIT 1")
    suspend fun cycleByStart(day: Long): PeriodCycleEntity?
    @Query("SELECT * FROM period_cycles WHERE startEpochDay < :day AND isDemo = 0 ORDER BY startEpochDay DESC LIMIT 1")
    suspend fun cycleBefore(day: Long): PeriodCycleEntity?
    @Query("SELECT * FROM period_cycles WHERE startEpochDay > :day AND isDemo = 0 ORDER BY startEpochDay ASC LIMIT 1")
    suspend fun cycleAfter(day: Long): PeriodCycleEntity?
    @Query("DELETE FROM period_cycles WHERE startEpochDay = :day AND isDemo = 0")
    suspend fun deleteCycleByStart(day: Long)
    @Query("SELECT * FROM period_logs WHERE dateEpochDay = :day AND isDemo = 0 LIMIT 1")
    suspend fun logByDate(day: Long): PeriodLogEntity?
    @Query("SELECT * FROM period_logs WHERE dateEpochDay BETWEEN :fromDay AND :toDay AND isDemo = 0")
    suspend fun logsBetween(fromDay: Long, toDay: Long): List<PeriodLogEntity>
    @Query("DELETE FROM period_logs WHERE dateEpochDay BETWEEN :fromDay AND :toDay AND isDemo = 0")
    suspend fun deleteLogsBetween(fromDay: Long, toDay: Long)
    @Query("DELETE FROM period_logs WHERE dateEpochDay = :day AND isDemo = 0")
    suspend fun deleteLogByDate(day: Long)
    @Query("DELETE FROM period_cycles WHERE isDemo = 1") suspend fun clearDemoCycles()
    @Query("DELETE FROM period_logs WHERE isDemo = 1") suspend fun clearDemoLogs()
}

@Dao interface SymptomDao {
    @Query("SELECT * FROM symptom_logs WHERE isDemo = 0 ORDER BY dateEpochDay DESC")
    fun all(): Flow<List<SymptomLogEntity>>
    @Query("SELECT * FROM symptom_logs ORDER BY dateEpochDay DESC")
    fun allIncludingDemo(): Flow<List<SymptomLogEntity>>
    @Query("SELECT * FROM symptom_logs WHERE dateEpochDay = :day AND isDemo = 0 LIMIT 1")
    suspend fun byDate(day: Long): SymptomLogEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(s: SymptomLogEntity)
    @Query("SELECT * FROM symptom_logs WHERE isDemo = 0") suspend fun allOnce(): List<SymptomLogEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAll(l: List<SymptomLogEntity>)
    @Query("DELETE FROM symptom_logs") suspend fun clear()
    @Query("DELETE FROM symptom_logs WHERE isDemo = 1") suspend fun clearDemo()
}

@Dao interface WeightDao {
    @Query("SELECT * FROM weight_logs WHERE isDemo = 0 ORDER BY dateEpochDay ASC")
    fun all(): Flow<List<WeightLogEntity>>
    @Query("SELECT * FROM weight_logs ORDER BY dateEpochDay ASC")
    fun allIncludingDemo(): Flow<List<WeightLogEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(w: WeightLogEntity)
    @Query("SELECT * FROM weight_logs WHERE isDemo = 0") suspend fun allOnce(): List<WeightLogEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAll(l: List<WeightLogEntity>)
    @Query("DELETE FROM weight_logs") suspend fun clear()
    @Query("DELETE FROM weight_logs WHERE isDemo = 1") suspend fun clearDemo()
    @Query("DELETE FROM weight_logs WHERE dateEpochDay = :day") suspend fun deleteByDate(day: Long)
}

@Dao interface KickDao {
    @Query("SELECT * FROM kick_sessions WHERE isDemo = 0 ORDER BY startedAtMillis DESC")
    fun all(): Flow<List<KickSessionEntity>>
    @Insert suspend fun insert(k: KickSessionEntity): Long
    @Query("UPDATE kick_sessions SET count = count + 1 WHERE id = :id AND endedAtMillis IS NULL")
    suspend fun increment(id: Long)
    @Query("SELECT * FROM kick_sessions WHERE id = :id LIMIT 1")
    suspend fun byId(id: Long): KickSessionEntity?
    @Query("UPDATE kick_sessions SET endedAtMillis = :endedAtMillis WHERE id = :id AND endedAtMillis IS NULL")
    suspend fun finish(id: Long, endedAtMillis: Long)
    @Query("UPDATE kick_sessions SET count = :count WHERE id = :id")
    suspend fun setCount(id: Long, count: Int)
    @Query("DELETE FROM kick_sessions WHERE id = :id") suspend fun delete(id: Long)
    @Query("SELECT * FROM kick_sessions WHERE isDemo = 0") suspend fun allOnce(): List<KickSessionEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAll(l: List<KickSessionEntity>)
    @Query("DELETE FROM kick_sessions") suspend fun clear()
    @Query("DELETE FROM kick_sessions WHERE isDemo = 1") suspend fun clearDemo()
}

@Dao interface LetterDao {
    @Query("SELECT * FROM letters WHERE isDemo = 0 ORDER BY createdEpochDay DESC, id DESC")
    fun all(): Flow<List<LetterEntity>>
    @Query("SELECT * FROM letters ORDER BY createdEpochDay DESC, id DESC")
    fun allIncludingDemo(): Flow<List<LetterEntity>>
    @Insert suspend fun insert(l: LetterEntity): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(l: LetterEntity)
    @Query("SELECT * FROM letters WHERE id = :id LIMIT 1")
    suspend fun byId(id: Long): LetterEntity?
    @Query("DELETE FROM letters WHERE id = :id") suspend fun delete(id: Long)
    @Query("SELECT * FROM letters WHERE isDemo = 0") suspend fun allOnce(): List<LetterEntity>
    @Query("SELECT * FROM letters WHERE isDemo = 1") suspend fun demoOnce(): List<LetterEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAll(l: List<LetterEntity>)
    @Query("DELETE FROM letters") suspend fun clear()
    @Query("DELETE FROM letters WHERE isDemo = 1") suspend fun clearDemo()
}

@Dao interface TodoDao {
    @Query("SELECT * FROM mom_todos WHERE isDemo = 0 ORDER BY category, id")
    fun all(): Flow<List<MomTodoEntity>>
    @Query("SELECT * FROM mom_todos ORDER BY category, id")
    fun allIncludingDemo(): Flow<List<MomTodoEntity>>
    @Insert suspend fun insert(t: MomTodoEntity)
    @Query("UPDATE mom_todos SET done = :done WHERE id = :id") suspend fun setDone(id: Long, done: Boolean)
    @Query("SELECT COUNT(*) FROM mom_todos WHERE isDemo = 0") suspend fun count(): Int
    @Query("SELECT * FROM mom_todos WHERE isDemo = 0") suspend fun allOnce(): List<MomTodoEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAll(l: List<MomTodoEntity>)
    @Query("DELETE FROM mom_todos") suspend fun clear()
    @Query("DELETE FROM mom_todos WHERE isDemo = 1") suspend fun clearDemo()
}

@Dao interface HabitDao {
    @Query("SELECT * FROM habit_tasks WHERE archived = 0 AND isDemo = 0 ORDER BY id")
    fun tasks(): Flow<List<HabitTaskEntity>>
    @Query("SELECT * FROM habit_tasks WHERE archived = 0 ORDER BY id")
    fun tasksIncludingDemo(): Flow<List<HabitTaskEntity>>
    @Query("SELECT * FROM task_history WHERE isDemo = 0 ORDER BY dateEpochDay DESC")
    fun history(): Flow<List<TaskHistoryEntity>>
    @Insert suspend fun insertTask(t: HabitTaskEntity): Long
    @Insert suspend fun insertHistory(h: TaskHistoryEntity)
    @Query("DELETE FROM task_history WHERE taskId = :taskId AND dateEpochDay = :day")
    suspend fun clearHistory(taskId: Long, day: Long)
    @Query("SELECT COUNT(*) FROM habit_tasks WHERE isDemo = 0") suspend fun count(): Int
    @Query("SELECT * FROM habit_tasks WHERE isDemo = 0") suspend fun tasksOnce(): List<HabitTaskEntity>
    @Query("SELECT * FROM task_history WHERE isDemo = 0") suspend fun historyOnce(): List<TaskHistoryEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertTasks(l: List<HabitTaskEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertHistories(l: List<TaskHistoryEntity>)
    @Query("DELETE FROM habit_tasks") suspend fun clearTasks()
    @Query("DELETE FROM task_history") suspend fun clearHistoryAll()
    @Query("UPDATE habit_tasks SET name = :name WHERE id = :id") suspend fun renameTask(id: Long, name: String)
    @Query("DELETE FROM task_history WHERE taskId = :taskId") suspend fun clearHistoryForTask(taskId: Long)
    @Query("DELETE FROM habit_tasks WHERE id = :id") suspend fun deleteTask(id: Long)
    @Query("DELETE FROM habit_tasks WHERE isDemo = 1") suspend fun clearDemoTasks()
    @Query("DELETE FROM task_history WHERE isDemo = 1") suspend fun clearDemoHistory()
}

@Dao interface ContentStateDao {
    @Query("SELECT * FROM affirmation_state WHERE isDemo = 0") fun affirmations(): Flow<List<AffirmationStateEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertAffirmation(a: AffirmationStateEntity)
    @Query("SELECT * FROM article_state WHERE isDemo = 0") fun articles(): Flow<List<ArticleStateEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertArticle(a: ArticleStateEntity)
    @Query("SELECT * FROM baby_name_favorites WHERE isDemo = 0 ORDER BY name") fun babyNames(): Flow<List<BabyNameFavoriteEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun addBabyName(b: BabyNameFavoriteEntity)
    @Query("DELETE FROM baby_name_favorites WHERE name = :name") suspend fun removeBabyName(name: String)
    @Query("SELECT * FROM stories_saved WHERE isDemo = 0") fun stories(): Flow<List<StorySavedEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveStory(s: StorySavedEntity)
    @Query("DELETE FROM stories_saved WHERE storyId = :storyId") suspend fun removeStory(storyId: String)
    @Query("SELECT * FROM affirmation_state WHERE isDemo = 0") suspend fun affirmationsOnce(): List<AffirmationStateEntity>
    @Query("SELECT * FROM article_state WHERE isDemo = 0") suspend fun articlesOnce(): List<ArticleStateEntity>
    @Query("SELECT * FROM baby_name_favorites WHERE isDemo = 0") suspend fun babyNamesOnce(): List<BabyNameFavoriteEntity>
    @Query("SELECT * FROM stories_saved WHERE isDemo = 0") suspend fun storiesOnce(): List<StorySavedEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAffirmations(l: List<AffirmationStateEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertArticles(l: List<ArticleStateEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertBabyNames(l: List<BabyNameFavoriteEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertStories(l: List<StorySavedEntity>)
    @Query("DELETE FROM affirmation_state") suspend fun clearAffirmations()
    @Query("DELETE FROM article_state") suspend fun clearArticles()
    @Query("DELETE FROM baby_name_favorites") suspend fun clearBabyNames()
    @Query("DELETE FROM stories_saved") suspend fun clearStories()
    @Query("DELETE FROM affirmation_state WHERE isDemo = 1") suspend fun clearDemoAffirmations()
    @Query("DELETE FROM article_state WHERE isDemo = 1") suspend fun clearDemoArticles()
    @Query("DELETE FROM baby_name_favorites WHERE isDemo = 1") suspend fun clearDemoBabyNames()
    @Query("DELETE FROM stories_saved WHERE isDemo = 1") suspend fun clearDemoStories()
}

@Dao interface BodyProfileDao {
    @Query("SELECT * FROM body_profile WHERE id = 1 LIMIT 1")
    fun profile(): Flow<BodyProfileEntity?>
    @Query("SELECT * FROM body_profile WHERE id = 1 LIMIT 1")
    suspend fun profileOnce(): BodyProfileEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(p: BodyProfileEntity)
    @Query("DELETE FROM body_profile") suspend fun clear()
}

@Database(
    entities = [
        PeriodLogEntity::class, PeriodCycleEntity::class, SymptomLogEntity::class,
        WeightLogEntity::class, KickSessionEntity::class, LetterEntity::class,
        MomTodoEntity::class, HabitTaskEntity::class, TaskHistoryEntity::class,
        AffirmationStateEntity::class, ArticleStateEntity::class,
        BabyNameFavoriteEntity::class, StorySavedEntity::class,
        BodyProfileEntity::class,
    ],
    version = 2,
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
    abstract fun bodyProfileDao(): BodyProfileDao

    companion object {
        const val DB_NAME = "cycle-offline.db"

        /**
         * v1 -> v2 (Wave A/B): demo flags on every user table, kick-session
         * end time, letter updated/photo-local-path, baby-name gender/added
         * day, and the body_profile singleton. Additive only — no row is
         * dropped or rewritten, existing rows default to real (isDemo = 0).
         * NOTE: pre-v2 demo-seed rows are indistinguishable from real rows
         * (they were never flagged), so migration cannot retroactively
         * un-contaminate an already-seeded install; it only stops new
         * contamination. There is deliberately NO destructive fallback:
         * a future schema bump without a Migration must fail loudly in
         * development, never wipe a health record on a user's phone.
         */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val demoTables = listOf(
                    "period_logs", "period_cycles", "symptom_logs", "weight_logs",
                    "kick_sessions", "letters", "mom_todos", "habit_tasks",
                    "task_history", "affirmation_state", "article_state",
                    "baby_name_favorites", "stories_saved",
                )
                demoTables.forEach { table ->
                    db.execSQL("ALTER TABLE `$table` ADD COLUMN `isDemo` INTEGER NOT NULL DEFAULT 0")
                }
                db.execSQL("ALTER TABLE `kick_sessions` ADD COLUMN `endedAtMillis` INTEGER")
                db.execSQL("ALTER TABLE `letters` ADD COLUMN `updatedEpochDay` INTEGER")
                db.execSQL("ALTER TABLE `letters` ADD COLUMN `photoLocalPath` TEXT")
                db.execSQL("ALTER TABLE `baby_name_favorites` ADD COLUMN `gender` TEXT")
                db.execSQL("ALTER TABLE `baby_name_favorites` ADD COLUMN `addedEpochDay` INTEGER")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `body_profile` (" +
                        "`id` INTEGER NOT NULL, `heightCm` REAL, " +
                        "`prePregnancyWeightKg` REAL, `updatedAtMillis` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))"
                )
            }
        }

        val ALL_MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2)

        @Volatile private var instance: AppDatabase? = null
        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext, AppDatabase::class.java, DB_NAME,
            ).addMigrations(*ALL_MIGRATIONS)
                .build().also { instance = it }
        }
    }
}

// ---- Repository + seed ----

/** Snapshot returned by [Repository.logPeriodStart] so Undo restores the prior state exactly. */
data class PeriodStartUndo(
    val date: LocalDate,
    val periodDays: Int,
    val replacedCycle: PeriodCycleEntity?,
    val previousCycleBefore: PeriodCycleEntity?,
    val previousLogs: List<PeriodLogEntity>,
)

/** Result of a period backfill/edit/delete; [error] null means written. */
data class PeriodEditResult(val cycle: PeriodCycleEntity? = null, val error: PeriodEditError? = null) {
    val success: Boolean get() = error == null
}

/** What [Repository.wipeAllData] cleared, and anything it could not. */
data class WipeReport(
    val cleared: List<String>,
    val failures: List<String>,
) {
    val complete: Boolean get() = failures.isEmpty()
}

/**
 * Explore/demo mode flag, persisted in the existing "settings" prefs.
 * Demo rows are seeded only while this is on (explicit explore choice),
 * are flagged isDemo, and are removed on real onboarding. Coordinator/UI:
 * set this from the onboarding explore choice; pass exploreMode to
 * seedIfEmpty; call onRealOnboardingCompleted when she starts for real.
 */
object ExploreModePrefs {
    private const val KEY = "exploreMode"
    fun isExplore(context: Context): Boolean = runCatching {
        context.getSharedPreferences("settings", Context.MODE_PRIVATE).getBoolean(KEY, false)
    }.getOrDefault(false)
    fun setExplore(context: Context, explore: Boolean) {
        runCatching {
            context.getSharedPreferences("settings", Context.MODE_PRIVATE)
                .edit().putBoolean(KEY, explore).apply()
        }
    }
}

class Repository(
    private val db: AppDatabase,
    context: Context? = null,
) {
    private val appContext: Context? = context?.applicationContext

    // Real-profile flows: demo/explore rows are excluded at the DAO, so
    // predictions, patterns and counts can never see seed data.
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
    val savedStories = db.contentDao().stories()
    val bodyProfile = db.bodyProfileDao().profile()

    // Explore-mode display flows (demo rows included, still flagged).
    val cyclesIncludingDemo = db.periodDao().cyclesIncludingDemo()
    val periodLogsIncludingDemo = db.periodDao().logsIncludingDemo()
    val symptomsIncludingDemo = db.symptomDao().allIncludingDemo()
    val weightsIncludingDemo = db.weightDao().allIncludingDemo()
    val lettersIncludingDemo = db.letterDao().allIncludingDemo()
    val todosIncludingDemo = db.todoDao().allIncludingDemo()
    val habitsIncludingDemo = db.habitDao().tasksIncludingDemo()

    /**
     * Log a period start. Idempotent per start date (re-tapping never creates
     * a duplicate cycle), fills the previous cycle's length so smart-calculate
     * actually learns, and returns an undo snapshot that restores exactly
     * what was there before — including any flow logs the user already had.
     * [flow] is spotting|light|medium|heavy; null keeps the previous default
     * for the span so callers that don't ask don't invent a change of record.
     */
    suspend fun logPeriodStart(
        date: LocalDate,
        periodDays: Int,
        flow: String? = null,
    ): PeriodStartUndo {
        val days = periodDays.coerceIn(1, 15)
        val dao = db.periodDao()
        val existingCycle = dao.cycleByStart(date.toEpochDay())
        val previousCycle = dao.cycleBefore(date.toEpochDay())
        val nextCycle = dao.cycleAfter(date.toEpochDay())
        val previousLogs = dao.logsBetween(date.toEpochDay(), date.plusDays(days - 1L).toEpochDay())
        val undo = PeriodStartUndo(
            date = date,
            periodDays = days,
            replacedCycle = existingCycle,
            previousCycleBefore = previousCycle,
            previousLogs = previousLogs,
        )
        val cycleLength = nextCycle?.let {
            (it.startEpochDay - date.toEpochDay()).toInt().takeIf { len -> len in 1..120 }
        }
        dao.insertCycle(
            PeriodCycleEntity(
                id = existingCycle?.id ?: 0,
                startEpochDay = date.toEpochDay(),
                periodDays = days,
                cycleLengthDays = cycleLength ?: existingCycle?.cycleLengthDays,
            )
        )
        // The cycle before this one now has a known length.
        if (previousCycle != null) {
            val len = (date.toEpochDay() - previousCycle.startEpochDay).toInt()
            if (len in 1..120 && previousCycle.cycleLengthDays != len) {
                dao.insertCycle(previousCycle.copy(cycleLengthDays = len))
            }
        }
        for (i in 0 until days) {
            val day = date.plusDays(i.toLong())
            val prior = previousLogs.firstOrNull { it.dateEpochDay == day.toEpochDay() }
            dao.insertLog(
                PeriodLogEntity(
                    dateEpochDay = day.toEpochDay(),
                    flow = flow ?: prior?.flow ?: "medium",
                    note = prior?.note,
                )
            )
        }
        return undo
    }

    /** Undo a [logPeriodStart], restoring the exact prior cycle/logs. */
    suspend fun undoPeriodStart(undo: PeriodStartUndo) {
        val dao = db.periodDao()
        dao.deleteCycleByStart(undo.date.toEpochDay())
        dao.deleteLogsBetween(
            undo.date.toEpochDay(),
            undo.date.plusDays(undo.periodDays - 1L).toEpochDay(),
        )
        undo.replacedCycle?.let { dao.insertCycle(it) }
        undo.previousCycleBefore?.let { dao.insertCycle(it) }
        if (undo.previousLogs.isNotEmpty()) dao.insertLogs(undo.previousLogs)
    }

    // ---- Period history backfill / edit / delete (Wave A) ----
    // Predictions recompute automatically: the UI derives them from the
    // cycles flow, and every write below refreshes stored cycle lengths.

    private fun PeriodCycleEntity.span(): PeriodSpan {
        val start = LocalDate.ofEpochDay(startEpochDay)
        return PeriodSpan(start, start.plusDays(periodDays.coerceAtLeast(1) - 1L))
    }

    /** Refresh every real cycle's stored length from its successor. */
    private suspend fun recomputeCycleLengths() {
        val dao = db.periodDao()
        val sorted = dao.cyclesOnce().sortedBy { it.startEpochDay }
        sorted.forEachIndexed { i, cycle ->
            val next = sorted.getOrNull(i + 1)
            val len = next?.let { (it.startEpochDay - cycle.startEpochDay).toInt() }
                ?.takeIf { it in 1..120 }
            if (cycle.cycleLengthDays != len) dao.insertCycle(cycle.copy(cycleLengthDays = len))
        }
    }

    /**
     * Add a past period (backfill). Rejects future dates, spans over
     * [PeriodHistoryMath.MAX_PERIOD_DAYS] days, and overlaps with an
     * existing period — see [PeriodEditError]. Use [logPeriodStart] for
     * "my period started today".
     */
    suspend fun addPastPeriod(
        start: LocalDate,
        endInclusive: LocalDate,
        flow: String? = null,
        today: LocalDate = LocalDate.now(),
    ): PeriodEditResult {
        val dao = db.periodDao()
        val existing = dao.cyclesOnce().map { it.span() }
        PeriodHistoryMath.validate(start, endInclusive, today, existing, flow = flow)
            ?.let { return PeriodEditResult(error = it) }
        val days = PeriodSpan(start, endInclusive).periodDays
        logPeriodStart(start, days, flow)
        recomputeCycleLengths()
        return PeriodEditResult(cycle = dao.cycleByStart(start.toEpochDay()))
    }

    /** Convenience: backfill by length instead of end date. */
    suspend fun addPastPeriodDays(
        start: LocalDate,
        periodDays: Int,
        flow: String? = null,
        today: LocalDate = LocalDate.now(),
    ): PeriodEditResult {
        if (periodDays < 1) return PeriodEditResult(error = PeriodEditError.END_BEFORE_START)
        return addPastPeriod(start, start.plusDays(periodDays - 1L), flow, today)
    }

    /**
     * Move/resize a logged period. Flow/note entries inside the old span are
     * carried over by day-offset where they still fit. Same validation as
     * backfill; the period never overlaps itself.
     */
    suspend fun editPeriod(
        originalStart: LocalDate,
        newStart: LocalDate,
        newEndInclusive: LocalDate,
        flow: String? = null,
        today: LocalDate = LocalDate.now(),
    ): PeriodEditResult {
        val dao = db.periodDao()
        val original = dao.cycleByStart(originalStart.toEpochDay())
            ?: return PeriodEditResult(error = PeriodEditError.NOT_FOUND)
        val existing = dao.cyclesOnce().map { it.span() }
        PeriodHistoryMath.validate(
            newStart, newEndInclusive, today, existing,
            excludeStart = originalStart, flow = flow,
        )?.let { return PeriodEditResult(error = it) }
        val oldLogs = dao.logsBetween(
            originalStart.toEpochDay(),
            originalStart.plusDays(original.periodDays.coerceAtLeast(1) - 1L).toEpochDay(),
        )
        db.withTransaction {
            dao.deleteCycleByStart(originalStart.toEpochDay())
            dao.deleteLogsBetween(
                originalStart.toEpochDay(),
                originalStart.plusDays(original.periodDays.coerceAtLeast(1) - 1L).toEpochDay(),
            )
        }
        val days = PeriodSpan(newStart, newEndInclusive).periodDays
        logPeriodStart(newStart, days, flow)
        // Restore per-day flow/notes by offset (explicit new flow wins).
        oldLogs.forEach { old ->
            val offset = old.dateEpochDay - originalStart.toEpochDay()
            if (offset in 0 until days.toLong()) {
                val day = newStart.plusDays(offset)
                val current = dao.logByDate(day.toEpochDay())
                dao.insertLog(
                    PeriodLogEntity(
                        dateEpochDay = day.toEpochDay(),
                        flow = flow ?: old.flow ?: current?.flow,
                        note = old.note ?: current?.note,
                    )
                )
            }
        }
        recomputeCycleLengths()
        return PeriodEditResult(cycle = dao.cycleByStart(newStart.toEpochDay()))
    }

    /** Change only the end date (period length) of a logged period. */
    suspend fun setPeriodEnd(
        start: LocalDate,
        endInclusive: LocalDate,
        today: LocalDate = LocalDate.now(),
    ): PeriodEditResult = editPeriod(start, start, endInclusive, today = today)

    /** Delete a logged period and its day logs; neighbour lengths recompute. */
    suspend fun deletePeriod(start: LocalDate): PeriodEditResult {
        val dao = db.periodDao()
        val original = dao.cycleByStart(start.toEpochDay())
            ?: return PeriodEditResult(error = PeriodEditError.NOT_FOUND)
        db.withTransaction {
            dao.deleteCycleByStart(start.toEpochDay())
            dao.deleteLogsBetween(
                start.toEpochDay(),
                start.plusDays(original.periodDays.coerceAtLeast(1) - 1L).toEpochDay(),
            )
        }
        recomputeCycleLengths()
        return PeriodEditResult(cycle = original)
    }

    /** Set/clear flow for one day without touching cycles. Null flow removes the log row. */
    suspend fun setFlowForDay(date: LocalDate, flow: String?) {
        val dao = db.periodDao()
        val prior = dao.logByDate(date.toEpochDay())
        if (flow == null) {
            if (prior?.note.isNullOrBlank()) dao.deleteLogByDate(date.toEpochDay())
            else dao.insertLog(prior!!.copy(flow = null))
        } else {
            dao.insertLog(PeriodLogEntity(date.toEpochDay(), flow = flow, note = prior?.note))
        }
    }

    /** Append a line to a day's note (e.g. "Took a pregnancy test — negative"), preserving symptoms. */
    suspend fun appendDayNote(date: LocalDate, line: String) {
        val dao = db.symptomDao()
        val prior = dao.byDate(date.toEpochDay())
        val note = listOfNotNull(prior?.note?.takeIf { it.isNotBlank() }, line)
            .joinToString("\n")
        dao.upsert(
            SymptomLogEntity(
                dateEpochDay = date.toEpochDay(),
                symptomsCsv = prior?.symptomsCsv ?: "",
                note = note,
                waterGlasses = prior?.waterGlasses ?: 0,
                sleepHours = prior?.sleepHours,
            )
        )
    }

    suspend fun deleteWeight(date: LocalDate) = db.weightDao().deleteByDate(date.toEpochDay())
    suspend fun saveSymptoms(date: LocalDate, symptoms: Set<String>, note: String?, water: Int, sleepHours: Float? = null) =
        db.symptomDao().upsert(SymptomLogEntity(date.toEpochDay(), symptoms.joinToString(","), note, water, sleepHours))

    /**
     * Save a weight entry (canonical kg). Returns false — writing nothing —
     * for implausible values (typos/unit mix-ups, see [BodyMath]) or future
     * dates, so a bad entry can never poison the graph or gain band.
     */
    suspend fun saveWeight(
        date: LocalDate,
        kg: Double,
        week: Int?,
        today: LocalDate = LocalDate.now(),
    ): Boolean {
        if (!BodyMath.validWeightKg(kg) || date.isAfter(today)) return false
        db.weightDao().upsert(
            WeightLogEntity(date.toEpochDay(), kg, week?.takeIf { it in 0..45 })
        )
        return true
    }

    /** Save a weight entered in lb; stored canonically in kg. */
    suspend fun saveWeightLb(
        date: LocalDate,
        lb: Double,
        week: Int?,
        today: LocalDate = LocalDate.now(),
    ): Boolean = saveWeight(date, BodyMath.lbToKg(lb), week, today)

    /**
     * Store real height / pre-pregnancy weight (canonical cm/kg). Either may
     * be null to clear it back to "not entered". Returns false and writes
     * nothing if a supplied value is implausible. This table — never the
     * Settings defaults — is what BMI/gain bands must read (BmiMath.assess).
     */
    suspend fun saveBodyMeasurements(heightCm: Double?, prePregnancyWeightKg: Double?): Boolean {
        if (heightCm != null && !BodyMath.validHeightCm(heightCm)) return false
        if (prePregnancyWeightKg != null && !BodyMath.validWeightKg(prePregnancyWeightKg)) return false
        db.bodyProfileDao().upsert(
            BodyProfileEntity(
                id = 1,
                heightCm = heightCm,
                prePregnancyWeightKg = prePregnancyWeightKg,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
        return true
    }

    suspend fun bodyMeasurements(): BodyProfileEntity? = db.bodyProfileDao().profileOnce()

    // ---- Kick sessions (Wave B: start/end/count + duration) ----

    suspend fun startKickSession(
        date: LocalDate,
        startedAtMillis: Long = System.currentTimeMillis(),
    ): Long = db.kickDao().insert(
        KickSessionEntity(dateEpochDay = date.toEpochDay(), count = 0, startedAtMillis = startedAtMillis)
    )

    /** No-op once the session is finished (DAO guards endedAtMillis IS NULL). */
    suspend fun incrementKick(id: Long) = db.kickDao().increment(id)

    /** Finish a session; false if unknown, already finished, or end < start. */
    suspend fun finishKickSession(
        id: Long,
        endedAtMillis: Long = System.currentTimeMillis(),
    ): Boolean {
        val session = db.kickDao().byId(id) ?: return false
        if (session.endedAtMillis != null || endedAtMillis < session.startedAtMillis) return false
        db.kickDao().finish(id, endedAtMillis)
        return true
    }

    suspend fun setKickCount(id: Long, count: Int): Boolean {
        if (count < 0) return false
        db.kickDao().setCount(id, count)
        return true
    }

    suspend fun deleteKickSession(id: Long) = db.kickDao().delete(id)

    // ---- Letters (Wave B: edit + photos in app storage) ----

    suspend fun addLetter(
        title: String,
        body: String,
        photoLocalPath: String? = null,
        photoUri: String? = null,
    ): Long {
        val today = LocalDate.now().toEpochDay()
        return db.letterDao().insert(
            LetterEntity(
                title = title, body = body, createdEpochDay = today,
                photoUri = photoUri, updatedEpochDay = today,
                photoLocalPath = photoLocalPath,
            )
        )
    }

    /** Edit a letter in place; created date is preserved, updated is stamped. */
    suspend fun updateLetter(
        id: Long,
        title: String,
        body: String,
        photoLocalPath: String? = null,
        photoUri: String? = null,
        clearPhoto: Boolean = false,
    ): Boolean {
        val existing = db.letterDao().byId(id) ?: return false
        db.letterDao().upsert(
            existing.copy(
                title = title, body = body,
                photoLocalPath = if (clearPhoto) null
                    else photoLocalPath ?: existing.photoLocalPath,
                photoUri = if (clearPhoto) null
                    else photoUri ?: existing.photoUri,
                updatedEpochDay = LocalDate.now().toEpochDay(),
            )
        )
        return true
    }

    /**
     * Copy a picked photo into app-private storage (files/letter_photos) so
     * it survives the source being moved/deleted and can ride in the
     * encrypted backup. Returns the absolute path to store on the letter,
     * or null if the copy failed. Nothing leaves the phone.
     */
    suspend fun copyLetterPhoto(context: Context, source: Uri): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val dir = File(context.applicationContext.filesDir, LETTER_PHOTOS_DIR)
                    .apply { mkdirs() }
                val dest = File(dir, "letter_${System.currentTimeMillis()}.jpg")
                context.applicationContext.contentResolver.openInputStream(source)?.use { input ->
                    dest.outputStream().use { output -> input.copyTo(output) }
                } ?: return@runCatching null
                // Cap the copy: a letter photo is a keepsake, not a video.
                if (dest.length() == 0L || dest.length() > 20L * 1024 * 1024) {
                    dest.delete(); null
                } else dest.absolutePath
            }.getOrNull()
        }

    suspend fun deleteLetter(id: Long) {
        val letter = db.letterDao().byId(id)
        db.letterDao().delete(id)
        // Remove the copied photo too — delete means delete.
        letter?.photoLocalPath?.let { path ->
            withContext(Dispatchers.IO) {
                runCatching {
                    val file = File(path)
                    if (file.parentFile?.name == LETTER_PHOTOS_DIR) file.delete()
                }
            }
        }
    }
    suspend fun setTodoDone(id: Long, done: Boolean) = db.todoDao().setDone(id, done)
    suspend fun addTodo(title: String) = db.todoDao().insert(MomTodoEntity(title = title, category = "Mine", custom = true))
    suspend fun addHabit(name: String) { db.habitDao().insertTask(HabitTaskEntity(name = name)) }
    suspend fun renameHabit(taskId: Long, name: String) {
        val clean = name.trim().take(80)
        if (clean.isNotBlank()) db.habitDao().renameTask(taskId, clean)
    }
    /** Remove a habit and its completion history (Wellbeing edit/delete). */
    suspend fun deleteHabit(taskId: Long) {
        db.withTransaction {
            db.habitDao().clearHistoryForTask(taskId)
            db.habitDao().deleteTask(taskId)
        }
    }
    suspend fun setHabitDone(taskId: Long, date: LocalDate, done: Boolean) {
        if (done) db.habitDao().insertHistory(TaskHistoryEntity(taskId = taskId, dateEpochDay = date.toEpochDay()))
        else db.habitDao().clearHistory(taskId, date.toEpochDay())
    }
    suspend fun setAffirmationLiked(id: String, liked: Boolean) =
        db.contentDao().upsertAffirmation(AffirmationStateEntity(id, liked))
    suspend fun setArticleState(id: String, saved: Boolean, read: Boolean) =
        db.contentDao().upsertArticle(ArticleStateEntity(id, saved, read))
    suspend fun toggleBabyName(name: String, origin: String, fav: Boolean, gender: String? = null) {
        if (fav) db.contentDao().addBabyName(
            BabyNameFavoriteEntity(
                name = name, origin = origin, gender = gender,
                addedEpochDay = LocalDate.now().toEpochDay(),
            )
        ) else db.contentDao().removeBabyName(name)
    }
    suspend fun toggleStorySaved(storyId: String, saved: Boolean) {
        if (saved) db.contentDao().saveStory(StorySavedEntity(storyId, LocalDate.now().toEpochDay()))
        else db.contentDao().removeStory(storyId)
    }

    /**
     * Backup snapshot of the REAL profile only — demo rows are excluded at
     * the DAO and again by BackupCodec. Pass [context] so letter photos
     * copied into app storage are embedded (base64) in the encrypted backup;
     * without it, letter text is backed up but photo bytes are not.
     */
    suspend fun snapshot(settings: Map<String, String>, context: Context? = null): BackupData {
        val letters = db.letterDao().allOnce()
        val photos = if (context == null) emptyList() else withContext(Dispatchers.IO) {
            letters.mapNotNull { letter ->
                val path = letter.photoLocalPath ?: return@mapNotNull null
                val file = File(path)
                if (!file.isFile || file.length() > MAX_LETTER_PHOTO_BACKUP_BYTES) {
                    null
                } else {
                    LetterPhotoBackup(
                        letterId = letter.id,
                        fileName = file.name,
                        base64 = android.util.Base64.encodeToString(
                            file.readBytes(), android.util.Base64.NO_WRAP,
                        ),
                    )
                }
            }
        }
        return BackupData(
            settings = settings,
            periodLogs = db.periodDao().logsOnce(),
            periodCycles = db.periodDao().cyclesOnce(),
            symptomLogs = db.symptomDao().allOnce(),
            weightLogs = db.weightDao().allOnce(),
            kickSessions = db.kickDao().allOnce(),
            letters = letters,
            todos = db.todoDao().allOnce(),
            habits = db.habitDao().tasksOnce(),
            habitHistory = db.habitDao().historyOnce(),
            affirmationState = db.contentDao().affirmationsOnce(),
            articleState = db.contentDao().articlesOnce(),
            babyNameFavorites = db.contentDao().babyNamesOnce(),
            storiesSaved = db.contentDao().storiesOnce(),
            bodyProfile = db.bodyProfileDao().profileOnce(),
            letterPhotos = photos,
            postpartumBaby = context?.let { PostpartumBabyStore.load(it) },
            reminderPlan = context?.let { readReminderPlanBackupKeys(it) } ?: emptyMap(),
        )
    }

    /**
     * Replace all user data with the backup's contents, atomically: the DB
     * swap is one transaction, so a failed restore never leaves a half-empty
     * record. Restored rows are always real (isDemo forced off) and any demo
     * rows are cleared. Pass [context] to write embedded letter photos back
     * into files/letter_photos and repoint the letters at them; without it,
     * photo paths from the backup are kept as-is and may dangle.
     * Settings handled by caller.
     */
    suspend fun restore(data: BackupData, context: Context? = null) {
        val restoredPhotoPaths: Map<Long, String> = if (context == null || data.letterPhotos.isEmpty()) {
            emptyMap()
        } else withContext(Dispatchers.IO) {
            val dir = File(context.applicationContext.filesDir, LETTER_PHOTOS_DIR)
                .apply { mkdirs() }
            data.letterPhotos.mapNotNull { photo ->
                runCatching {
                    val safeName = photo.fileName.substringAfterLast('/')
                        .substringAfterLast('\\')
                        .filter { it.isLetterOrDigit() || it == '_' || it == '-' || it == '.' }
                        .takeIf { it.isNotBlank() && !it.contains("..") }
                        ?: "letter_${photo.letterId}.jpg"
                    val dest = File(dir, safeName)
                    dest.writeBytes(
                        android.util.Base64.decode(photo.base64, android.util.Base64.DEFAULT)
                    )
                    photo.letterId to dest.absolutePath
                }.getOrNull()
            }.toMap()
        }
        db.withTransaction {
            clearAllTables()
            if (data.periodCycles.isNotEmpty()) db.periodDao().insertCycles(
                data.periodCycles.map { it.copy(isDemo = false) })
            if (data.periodLogs.isNotEmpty()) db.periodDao().insertLogs(
                data.periodLogs.map { it.copy(isDemo = false) })
            if (data.symptomLogs.isNotEmpty()) db.symptomDao().insertAll(
                data.symptomLogs.map { it.copy(isDemo = false) })
            if (data.weightLogs.isNotEmpty()) db.weightDao().insertAll(
                data.weightLogs.map { it.copy(isDemo = false) })
            if (data.kickSessions.isNotEmpty()) db.kickDao().insertAll(
                data.kickSessions.map { it.copy(isDemo = false) })
            if (data.letters.isNotEmpty()) db.letterDao().insertAll(
                data.letters.map { letter ->
                    letter.copy(
                        isDemo = false,
                        photoLocalPath = restoredPhotoPaths[letter.id] ?: letter.photoLocalPath,
                    )
                })
            if (data.todos.isNotEmpty()) db.todoDao().insertAll(
                data.todos.map { it.copy(isDemo = false) })
            if (data.habits.isNotEmpty()) db.habitDao().insertTasks(
                data.habits.map { it.copy(isDemo = false) })
            if (data.habitHistory.isNotEmpty()) db.habitDao().insertHistories(
                data.habitHistory.map { it.copy(isDemo = false) })
            if (data.affirmationState.isNotEmpty()) db.contentDao().insertAffirmations(
                data.affirmationState.map { it.copy(isDemo = false) })
            if (data.articleState.isNotEmpty()) db.contentDao().insertArticles(
                data.articleState.map { it.copy(isDemo = false) })
            if (data.babyNameFavorites.isNotEmpty()) db.contentDao().insertBabyNames(
                data.babyNameFavorites.map { it.copy(isDemo = false) })
            if (data.storiesSaved.isNotEmpty()) db.contentDao().insertStories(
                data.storiesSaved.map { it.copy(isDemo = false) })
            data.bodyProfile?.let { db.bodyProfileDao().upsert(it.copy(id = 1)) }
        }
        // Payload v3 extras. Absent in older backups -> keep what is on
        // the phone rather than wiping a record the backup never knew.
        if (context != null) {
            data.postpartumBaby?.let { PostpartumBabyStore.save(context, it) }
            if (data.reminderPlan.isNotEmpty()) {
                writeReminderPlanBackupKeys(context, data.reminderPlan)
            }
        }
    }

    /** Wave C wellbeing reminder keys carried in backups (reminder_plan). */
    private fun readReminderPlanBackupKeys(context: Context): Map<String, String> =
        runCatching {
            val p = context.getSharedPreferences("reminder_plan", Context.MODE_PRIVATE)
            REMINDER_PLAN_BACKUP_KEYS.mapNotNull { key ->
                if (!p.contains(key)) null
                else key to when (val v = p.all[key]) {
                    is Boolean, is Int, is Long -> v.toString()
                    is String -> v
                    else -> return@mapNotNull null
                }
            }.toMap()
        }.getOrDefault(emptyMap())

    private fun writeReminderPlanBackupKeys(context: Context, values: Map<String, String>) {
        runCatching {
            val editor = context.getSharedPreferences("reminder_plan", Context.MODE_PRIVATE).edit()
            values.forEach { (key, value) ->
                if (key !in REMINDER_PLAN_BACKUP_KEYS) return@forEach
                when {
                    key.endsWith("Hour") || key.endsWith("Minute") ->
                        value.toIntOrNull()?.let { editor.putInt(key, it) }
                    key == "habitLabel" || key == "affirmationSeenDays" ->
                        editor.putString(key, value)
                    else -> value.toBooleanStrictOrNull()?.let { editor.putBoolean(key, it) }
                }
            }
            editor.apply()
        }
    }

    private suspend fun clearAllTables() {
        db.periodDao().clearLogs(); db.periodDao().clearCycles()
        db.symptomDao().clear(); db.weightDao().clear(); db.kickDao().clear()
        db.letterDao().clear(); db.todoDao().clear()
        db.habitDao().clearHistoryAll(); db.habitDao().clearTasks()
        db.contentDao().clearAffirmations(); db.contentDao().clearArticles()
        db.contentDao().clearBabyNames(); db.contentDao().clearStories()
        db.bodyProfileDao().clear()
    }

    /**
     * DB tables only. Prefer [wipeAllData] for Profile > Delete everything:
     * this alone leaves prefs, downloaded packs, letter photos and alarms.
     */
    suspend fun deleteAllData() {
        db.withTransaction { clearAllTables() }
    }

    /**
     * Delete EVERYTHING Selvane stores on this phone, and report what was
     * cleared. Storage locations covered:
     * - Room `cycle-offline.db`: all 14 tables (incl. demo rows, body profile)
     * - SharedPreferences: `settings`, `reminder_plan`, `selvane_pregnancy`,
     *   `vault`, `selvane_pregnancy_tools` (legacy kick/letter overlay),
     *   `selvane_profile_body` (body entered-flags) — then `settings` is
     *   rewritten with onboarded=false and
     *   autoDownload=false so downloads do NOT silently reset on
     * - PIN DataStore `selvane_pin`: cleared via [clearPin] (pass
     *   `pinStore::clearPin`); the file itself is DataStore-managed
     * - files/cdn_packs/ (downloaded content/audio/backgrounds/avatars/art),
     *   files/letter_photos/, and every other file under filesDir except
     *   the DataStore dir, plus cacheDir/external cache/external files
     * - scheduled reminder alarms (period/fertile/daily + pregnancy
     *   weekly/daily/vitamin/appointment, codes 4101-4107) + notifications.
     *   `selvane_privacy` is deliberately kept: it holds no personal data,
     *   only the demo-seed-disabled marker Profile sets after a wipe.
     * Exported encrypted backups (user-chosen SAF location) are untouched,
     * as the delete dialog promises. Coordinator/UI after a wipe must also
     * reset in-memory Settings to first-run with autoDownload=false.
     */
    suspend fun wipeAllData(
        context: Context? = null,
        clearPin: (suspend () -> Unit)? = null,
    ): WipeReport {
        val ctx = (context ?: appContext)?.applicationContext
            ?: return WipeReport(emptyList(), listOf("no Context supplied to wipeAllData"))
        val cleared = mutableListOf<String>()
        val failures = mutableListOf<String>()
        suspend fun step(name: String, block: suspend () -> Unit) {
            runCatching { block() }
                .onSuccess { cleared += name }
                .onFailure { failures += "$name: ${it.message ?: it.javaClass.simpleName}" }
        }

        step("database tables") { db.withTransaction { clearAllTables() } }
        if (clearPin != null) step("pin datastore (selvane_pin)") { clearPin() }
        else failures += "pin datastore (selvane_pin): no clearPin callback supplied"

        step("shared preferences") {
            listOf(
                "settings", "reminder_plan", "selvane_pregnancy", "vault",
                "selvane_pregnancy_tools", "selvane_profile_body",
                // Waves C-F: postpartum/baby record, personalization
                // answers (encrypted at rest), saved long articles and
                // Home checklist/rail dismissal state.
                PostpartumBabyStore.PREFS_NAME, PersonalizationStore.PREFS_NAME,
                "selvane_saved_articles", "selvane_home",
            ).forEach { name ->
                ctx.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear().commit()
            }
            // First-run state with auto-download explicitly OFF: a deleted
            // app must not start downloading again on re-onboarding.
            ctx.getSharedPreferences("settings", Context.MODE_PRIVATE).edit()
                .putBoolean("onboarded", false)
                .putBoolean("autoDownload", false)
                .putBoolean("exploreMode", false)
                .commit()
        }

        step("reminder alarms and notifications") {
            val am = ctx.getSystemService(AlarmManager::class.java)
            // Request codes mirror ReminderScheduler's private map:
            // 4101 period, 4102 fertile, 4103 daily, 4104 preg weekly,
            // 4105 preg daily, 4106 preg vitamin, 4107 appointment,
            // 4108 affirmation, 4109 habit, 4110 evening check-in.
            // (ReminderScheduler.cancelAll covers the same ten.)
            listOf(4101, 4102, 4103, 4104, 4105, 4106, 4107, 4108, 4109, 4110).forEach { code ->
                val pi = PendingIntent.getBroadcast(
                    ctx, code,
                    Intent(ctx, AlarmReceiver::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                am?.cancel(pi)
                pi.cancel()
            }
            ctx.getSystemService(NotificationManager::class.java)?.cancelAll()
        }

        step("downloaded packs and app files") {
            withContext(Dispatchers.IO) {
                // Everything under filesDir except DataStore's own dir
                // (cleared via clearPin; deleting it under a live DataStore
                // instance can corrupt the next read).
                ctx.filesDir.listFiles()?.forEach { child ->
                    if (child.name != "datastore") child.deleteRecursively()
                }
                ctx.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
                ctx.externalCacheDir?.listFiles()?.forEach { it.deleteRecursively() }
                ctx.getExternalFilesDir(null)?.listFiles()?.forEach { it.deleteRecursively() }
            }
        }
        return WipeReport(cleared, failures)
    }

    // ---- Demo/explore seed + starter content (Wave A: no contamination) ----

    /**
     * Back-compat entry point, now safe: with [exploreMode] false (the
     * default, and what MainActivity's launch call gets) this seeds NOTHING —
     * a real profile is never given invented cycles/symptoms/weights/letters.
     * Only an explicit explore choice seeds, and then only flagged demo rows.
     * Starter todos/habits are seeded separately, after real onboarding, via
     * [onRealOnboardingCompleted] / [seedStarterContentIfEmpty].
     */
    suspend fun seedIfEmpty(
        presetTodos: List<PresetTodo> = emptyList(),
        exploreMode: Boolean = false,
    ) {
        if (exploreMode) seedDemoData(presetTodos)
    }

    /**
     * Seed flagged demo rows for explore mode. No-op if a real profile or
     * demo data already exists, so demo can never mix into a real record.
     * Display via the *IncludingDemo flows; predictions/patterns/backup use
     * the real-only flows and never see these rows.
     */
    suspend fun seedDemoData(presetTodos: List<PresetTodo> = emptyList()) {
        if (db.periodDao().cycleCount() > 0 || db.periodDao().demoCycleCount() > 0) return
        val today = LocalDate.now()
        val starts = listOf(today.minusDays(83), today.minusDays(55), today.minusDays(27))
        val lengths = listOf(28, 28, null)
        starts.forEachIndexed { i, start ->
            db.periodDao().insertCycle(
                PeriodCycleEntity(
                    startEpochDay = start.toEpochDay(), periodDays = 5,
                    cycleLengthDays = lengths[i], isDemo = true,
                )
            )
            for (d in 0 until 5) db.periodDao().insertLog(
                PeriodLogEntity(
                    start.plusDays(d.toLong()).toEpochDay(),
                    flow = if (d in 1..2) "heavy" else "medium", isDemo = true,
                )
            )
        }
        db.symptomDao().upsert(
            SymptomLogEntity(
                today.minusDays(1).toEpochDay(), "Calm,Good energy",
                "Felt steady all day", waterGlasses = 6, isDemo = true,
            )
        )
        db.weightDao().upsert(WeightLogEntity(today.minusDays(14).toEpochDay(), 61.2, isDemo = true))
        db.weightDao().upsert(WeightLogEntity(today.minusDays(7).toEpochDay(), 61.5, isDemo = true))
        db.weightDao().upsert(WeightLogEntity(today.toEpochDay(), 61.8, isDemo = true))
        seedTodosAndHabits(presetTodos, isDemo = true)
        db.letterDao().insert(
            LetterEntity(
                title = "A note for later",
                body = "Writing this on a quiet evening, wondering who you will be.",
                createdEpochDay = today.minusDays(3).toEpochDay(), isDemo = true,
            )
        )
    }

    /** Remove every flagged demo row (and any demo letter photos). */
    suspend fun clearDemoData() {
        val demoLetters = db.letterDao().demoOnce()
        db.withTransaction {
            db.periodDao().clearDemoCycles(); db.periodDao().clearDemoLogs()
            db.symptomDao().clearDemo(); db.weightDao().clearDemo()
            db.kickDao().clearDemo(); db.letterDao().clearDemo()
            db.todoDao().clearDemo()
            db.habitDao().clearDemoHistory(); db.habitDao().clearDemoTasks()
            db.contentDao().clearDemoAffirmations(); db.contentDao().clearDemoArticles()
            db.contentDao().clearDemoBabyNames(); db.contentDao().clearDemoStories()
        }
        withContext(Dispatchers.IO) {
            demoLetters.forEach { letter ->
                letter.photoLocalPath?.let { path ->
                    runCatching {
                        val file = File(path)
                        if (file.parentFile?.name == LETTER_PHOTOS_DIR) file.delete()
                    }
                }
            }
        }
    }

    /**
     * Call when she finishes real onboarding: demo data is removed first,
     * then neutral starter content (preset todos + habit suggestions) is
     * seeded as real, editable rows. No health data is ever seeded.
     */
    suspend fun onRealOnboardingCompleted(presetTodos: List<PresetTodo> = emptyList()) {
        clearDemoData()
        seedStarterContentIfEmpty(presetTodos)
    }

    suspend fun seedStarterContentIfEmpty(presetTodos: List<PresetTodo> = emptyList()) {
        seedTodosAndHabits(presetTodos, isDemo = false)
    }

    private suspend fun seedTodosAndHabits(presetTodos: List<PresetTodo>, isDemo: Boolean) {
        if (db.todoDao().count() == 0) {
            val todos = if (presetTodos.isNotEmpty()) {
                presetTodos.map { it.title to it.category }
            } else {
                listOf(
                    "Book first antenatal visit" to "First trimester",
                    "Start a daily vitamin routine" to "First trimester",
                    "Plan the anatomy scan" to "Second trimester",
                    "Choose a hospital or birth centre" to "Second trimester",
                    "Pack the hospital bag" to "Hospital bag",
                    "Install the car seat" to "Third trimester",
                    "Stock easy freezer meals" to "Bringing baby home",
                )
            }
            todos.forEach { (title, category) ->
                db.todoDao().insert(
                    MomTodoEntity(title = title, category = category, isDemo = isDemo)
                )
            }
        }
        if (db.habitDao().count() == 0) {
            listOf("Drink a glass of water", "Ten-minute walk", "Vitamins", "Stretch before bed")
                .forEach { db.habitDao().insertTask(HabitTaskEntity(name = it, isDemo = isDemo)) }
        }
    }

    companion object {
        /** reminder_plan keys added in Wave C, carried in backups. */
        val REMINDER_PLAN_BACKUP_KEYS = listOf(
            "affirmationDaily", "affirmationDailyHour", "affirmationDailyMinute",
            "habitReminder", "habitReminderHour", "habitReminderMinute",
            "habitLabel", "eveningCheckIn", "eveningCheckInHour",
            "eveningCheckInMinute", "affirmationSeenDays",
        )
        const val LETTER_PHOTOS_DIR = "letter_photos"
        const val CDN_PACKS_DIR = "cdn_packs"
        /** Photos larger than this stay on-device only (backup stays portable). */
        const val MAX_LETTER_PHOTO_BACKUP_BYTES = 10L * 1024 * 1024
    }
}
