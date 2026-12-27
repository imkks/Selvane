package app.cycleoffline.data

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import app.cycleoffline.health.PeriodEditError
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate

/**
 * Wave A/B trust-core tests: migration 1->2, demo isolation, period
 * backfill/edit/delete, body measurements, kick/letter persistence,
 * letter-photo backup, and complete wipe. Robolectric + in-memory Room;
 * no Gradle-only fixtures.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DataCoreTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val today: LocalDate = LocalDate.of(2026, 12, 27)

    private fun freshRepo(): Pair<AppDatabase, Repository> {
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        return db to Repository(db, context)
    }

    @Test
    fun migration1To2PreservesRowsAndAddsSchema() {
        val factory = FrameworkSQLiteOpenHelperFactory()
        val helper = factory.create(
            androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(null) // in-memory
                .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(1) {
                    override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) = Unit
                    override fun onUpgrade(
                        db: androidx.sqlite.db.SupportSQLiteDatabase,
                        oldVersion: Int,
                        newVersion: Int,
                    ) = Unit
                })
                .build()
        )
        val db = helper.writableDatabase
        // v1 schema (13 tables, pre-demo-flag columns).
        listOf(
            "CREATE TABLE period_logs (dateEpochDay INTEGER NOT NULL, flow TEXT, note TEXT, PRIMARY KEY(dateEpochDay))",
            "CREATE TABLE period_cycles (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, startEpochDay INTEGER NOT NULL, periodDays INTEGER NOT NULL, cycleLengthDays INTEGER)",
            "CREATE TABLE symptom_logs (dateEpochDay INTEGER NOT NULL, symptomsCsv TEXT NOT NULL, note TEXT, waterGlasses INTEGER NOT NULL, sleepHours REAL, PRIMARY KEY(dateEpochDay))",
            "CREATE TABLE weight_logs (dateEpochDay INTEGER NOT NULL, weightKg REAL NOT NULL, pregnancyWeek INTEGER, PRIMARY KEY(dateEpochDay))",
            "CREATE TABLE kick_sessions (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, dateEpochDay INTEGER NOT NULL, count INTEGER NOT NULL, startedAtMillis INTEGER NOT NULL)",
            "CREATE TABLE letters (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, title TEXT NOT NULL, body TEXT NOT NULL, createdEpochDay INTEGER NOT NULL, photoUri TEXT)",
            "CREATE TABLE mom_todos (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, title TEXT NOT NULL, category TEXT NOT NULL, done INTEGER NOT NULL, custom INTEGER NOT NULL)",
            "CREATE TABLE habit_tasks (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, colorHex TEXT NOT NULL, reminderMinutes INTEGER, archived INTEGER NOT NULL)",
            "CREATE TABLE task_history (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, taskId INTEGER NOT NULL, dateEpochDay INTEGER NOT NULL, done INTEGER NOT NULL)",
            "CREATE TABLE affirmation_state (affirmationId TEXT NOT NULL, liked INTEGER NOT NULL, PRIMARY KEY(affirmationId))",
            "CREATE TABLE article_state (articleId TEXT NOT NULL, saved INTEGER NOT NULL, `read` INTEGER NOT NULL, PRIMARY KEY(articleId))",
            "CREATE TABLE baby_name_favorites (name TEXT NOT NULL, origin TEXT NOT NULL, PRIMARY KEY(name))",
            "CREATE TABLE stories_saved (storyId TEXT NOT NULL, savedEpochDay INTEGER NOT NULL, PRIMARY KEY(storyId))",
        ).forEach { db.execSQL(it) }
        db.execSQL("INSERT INTO period_cycles (startEpochDay, periodDays, cycleLengthDays) VALUES (20000, 5, 28)")
        db.execSQL("INSERT INTO letters (title, body, createdEpochDay) VALUES ('Dear baby', 'hello', 20001)")
        db.execSQL("INSERT INTO kick_sessions (dateEpochDay, count, startedAtMillis) VALUES (20010, 12, 123456)")
        db.execSQL("INSERT INTO baby_name_favorites (name, origin) VALUES ('Mira', 'Indian')")

        AppDatabase.MIGRATION_1_2.migrate(db)

        fun columns(table: String): Set<String> {
            val names = mutableSetOf<String>()
            db.query("PRAGMA table_info($table)").use { c ->
                while (c.moveToNext()) names += c.getString(1)
            }
            return names
        }
        assertTrue("isDemo" in columns("period_cycles"))
        assertTrue("isDemo" in columns("letters"))
        assertTrue("endedAtMillis" in columns("kick_sessions"))
        assertTrue("photoLocalPath" in columns("letters"))
        assertTrue("updatedEpochDay" in columns("letters"))
        assertTrue("gender" in columns("baby_name_favorites"))
        assertTrue("addedEpochDay" in columns("baby_name_favorites"))
        assertEquals(
            setOf("id", "heightCm", "prePregnancyWeightKg", "updatedAtMillis"),
            columns("body_profile"),
        )
        // Existing rows survive and default to real (isDemo = 0).
        db.query("SELECT startEpochDay, isDemo FROM period_cycles").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(20000L, c.getLong(0))
            assertEquals(0, c.getInt(1))
        }
        db.query("SELECT title, photoLocalPath FROM letters").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Dear baby", c.getString(0))
            assertTrue(c.isNull(1))
        }
        helper.close()
    }

    @Test
    fun realProfileIsNeverSeededAndDemoIsIsolated() = runBlocking {
        val (_, repo) = freshRepo()
        // Launch-time call (exploreMode defaults false) seeds nothing.
        repo.seedIfEmpty()
        assertTrue(repo.cycles.first().isEmpty())
        assertTrue(repo.weights.first().isEmpty())
        assertTrue(repo.letters.first().isEmpty())
        assertTrue(repo.todos.first().isEmpty())

        // Explicit explore seeds flagged demo, invisible to real flows/backup.
        repo.seedIfEmpty(exploreMode = true)
        assertTrue(repo.cycles.first().isEmpty())
        assertEquals(3, repo.cyclesIncludingDemo.first().size)
        assertTrue(repo.cyclesIncludingDemo.first().all { it.isDemo })
        assertTrue(repo.symptoms.first().isEmpty())
        assertTrue(repo.snapshot(emptyMap()).periodCycles.isEmpty())
        assertTrue(repo.snapshot(emptyMap()).letters.isEmpty())

        // Real onboarding removes demo and seeds only starter content.
        repo.onRealOnboardingCompleted()
        assertTrue(repo.cyclesIncludingDemo.first().isEmpty())
        assertTrue(repo.lettersIncludingDemo.first().isEmpty())
        assertTrue(repo.todos.first().isNotEmpty())
        assertTrue(repo.habits.first().isNotEmpty())
        assertTrue(repo.cycles.first().isEmpty())
    }

    @Test
    fun demoNeverSeedsOverRealProfile() = runBlocking {
        val (_, repo) = freshRepo()
        repo.logPeriodStart(today.minusDays(10), 5)
        repo.seedDemoData()
        assertEquals(1, repo.cyclesIncludingDemo.first().size)
        assertFalse(repo.cyclesIncludingDemo.first().single().isDemo)
    }

    @Test
    fun periodBackfillEditDeleteWithValidation() = runBlocking {
        val (_, repo) = freshRepo()
        val first = repo.addPastPeriod(
            LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 5), flow = "heavy", today = today,
        )
        assertTrue(first.success)
        val second = repo.addPastPeriod(
            LocalDate.of(2026, 11, 29), LocalDate.of(2026, 12, 3), today = today,
        )
        assertTrue(second.success)
        // Stored cycle length recomputed from successor.
        val cycles = repo.cycles.first().sortedBy { it.startEpochDay }
        assertEquals(28, cycles[0].cycleLengthDays)
        assertNull(cycles[1].cycleLengthDays)
        assertEquals(5, repo.periodLogs.first().count {
            it.dateEpochDay in LocalDate.of(2026, 11, 1).toEpochDay()..
                LocalDate.of(2026, 11, 5).toEpochDay()
        })

        // Validation: future, overlap, too long, end before start, bad flow.
        assertEquals(
            PeriodEditError.FUTURE_START,
            repo.addPastPeriod(today.plusDays(1), today.plusDays(3), today = today).error,
        )
        assertEquals(
            PeriodEditError.FUTURE_END,
            repo.addPastPeriod(today.minusDays(2), today.plusDays(1), today = today).error,
        )
        assertEquals(
            PeriodEditError.OVERLAP,
            repo.addPastPeriod(
                LocalDate.of(2026, 11, 3), LocalDate.of(2026, 11, 7), today = today,
            ).error,
        )
        assertEquals(
            PeriodEditError.TOO_LONG,
            repo.addPastPeriod(
                LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 20), today = today,
            ).error,
        )
        assertEquals(
            PeriodEditError.END_BEFORE_START,
            repo.addPastPeriod(today.minusDays(3), today.minusDays(4), today = today).error,
        )
        assertEquals(
            PeriodEditError.INVALID_FLOW,
            repo.addPastPeriod(
                LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 4),
                flow = "purple", today = today,
            ).error,
        )

        // Edit: move second period two days later and shorten it.
        val edited = repo.editPeriod(
            LocalDate.of(2026, 11, 29), LocalDate.of(2026, 12, 1),
            LocalDate.of(2026, 12, 4), today = today,
        )
        assertTrue(edited.success)
        val afterEdit = repo.cycles.first().sortedBy { it.startEpochDay }
        assertEquals(30, afterEdit[0].cycleLengthDays)
        assertEquals(4, afterEdit[1].periodDays)
        assertEquals(
            PeriodEditError.NOT_FOUND,
            repo.editPeriod(
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 2),
                LocalDate.of(2026, 1, 5), today = today,
            ).error,
        )
        // Set end only.
        assertTrue(
            repo.setPeriodEnd(
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 6), today = today,
            ).success
        )
        assertEquals(6, repo.cycles.first().maxByOrNull { it.startEpochDay }!!.periodDays)

        // Delete first; remaining cycle has no predecessor length to fix,
        // and its logs are gone.
        assertTrue(repo.deletePeriod(LocalDate.of(2026, 11, 1)).success)
        assertEquals(1, repo.cycles.first().size)
        assertTrue(repo.periodLogs.first().none {
            it.dateEpochDay < LocalDate.of(2026, 12, 1).toEpochDay()
        })
        assertEquals(
            PeriodEditError.NOT_FOUND,
            repo.deletePeriod(LocalDate.of(2026, 11, 1)).error,
        )
    }

    @Test
    fun weightAndBodyMeasurementsValidate() = runBlocking {
        val (_, repo) = freshRepo()
        assertTrue(repo.saveWeight(today, 61.8, week = 24, today = today))
        assertFalse(repo.saveWeight(today, 618.0, week = 24, today = today)) // typo
        assertFalse(repo.saveWeight(today, 0.0, week = 24, today = today))
        assertFalse(repo.saveWeight(today.plusDays(1), 62.0, week = 24, today = today))
        assertEquals(1, repo.weights.first().size)
        assertTrue(repo.saveWeightLb(today.minusDays(7), 136.25, week = 23, today = today))
        val lbEntry = repo.weights.first().first { it.dateEpochDay == today.minusDays(7).toEpochDay() }
        assertEquals(61.8, lbEntry.weightKg, 0.05)

        assertNull(repo.bodyMeasurements())
        assertFalse(repo.saveBodyMeasurements(heightCm = 65.0, prePregnancyWeightKg = 60.0))
        assertNull(repo.bodyMeasurements())
        assertTrue(repo.saveBodyMeasurements(heightCm = 165.0, prePregnancyWeightKg = 60.0))
        assertEquals(165.0, repo.bodyMeasurements()!!.heightCm!!, 0.001)
        // Clearing back to not-entered is allowed.
        assertTrue(repo.saveBodyMeasurements(heightCm = null, prePregnancyWeightKg = null))
        assertNull(repo.bodyMeasurements()!!.heightCm)
    }

    @Test
    fun kickLetterAndBabyNamePersistence() = runBlocking {
        val (_, repo) = freshRepo()
        val kickId = repo.startKickSession(today, startedAtMillis = 1_000_000L)
        repo.incrementKick(kickId)
        repo.incrementKick(kickId)
        assertTrue(repo.finishKickSession(kickId, endedAtMillis = 1_600_000L))
        repo.incrementKick(kickId) // finished: must not count
        assertFalse(repo.finishKickSession(kickId, endedAtMillis = 1_700_000L))
        val kick = repo.kicks.first().single()
        assertEquals(2, kick.count)
        assertEquals(600_000L, kick.durationMillis)
        assertFalse(repo.setKickCount(kickId, -1))
        assertTrue(repo.setKickCount(kickId, 10))
        assertEquals(10, repo.kicks.first().single().count)

        val letterId = repo.addLetter("Dear baby", "first draft")
        assertTrue(repo.updateLetter(letterId, "Dear baby", "second draft"))
        val letter = repo.letters.first().single()
        assertEquals("second draft", letter.body)
        assertNotNull(letter.updatedEpochDay)
        assertFalse(repo.updateLetter(9999L, "x", "y"))

        repo.toggleBabyName("Mira", "Indian", fav = true, gender = "girl")
        val fav = repo.babyNameFavs.first().single()
        assertEquals("girl", fav.gender)
        assertNotNull(fav.addedEpochDay)
        repo.toggleBabyName("Mira", "Indian", fav = false)
        assertTrue(repo.babyNameFavs.first().isEmpty())
    }

    @Test
    fun letterPhotoRidesInBackupAndRestores() = runBlocking {
        val (_, repo) = freshRepo()
        val photoDir = File(context.filesDir, Repository.LETTER_PHOTOS_DIR).apply { mkdirs() }
        val photo = File(photoDir, "letter_test.jpg").apply { writeBytes(byteArrayOf(1, 2, 3, 4, 5)) }
        val letterId = repo.addLetter("With photo", "body", photoLocalPath = photo.absolutePath)

        val snapshot = repo.snapshot(emptyMap(), context)
        assertEquals(1, snapshot.letterPhotos.size)
        assertEquals(letterId, snapshot.letterPhotos.single().letterId)
        val roundTripped = BackupCodec.decode(BackupCodec.encode(snapshot))
        assertEquals(snapshot.letterPhotos, roundTripped.letterPhotos)

        // Wipe the local copy, restore, and the photo bytes come back.
        photo.delete()
        val (_, repo2) = freshRepo()
        repo2.restore(roundTripped, context)
        val restored = repo2.letters.first().single()
        assertNotNull(restored.photoLocalPath)
        assertTrue(File(restored.photoLocalPath!!).isFile)
        assertEquals(5, File(restored.photoLocalPath!!).readBytes().size)
    }

    @Test
    fun wipeAllDataClearsEveryStorageLocation() = runBlocking {
        val (_, repo) = freshRepo()
        repo.logPeriodStart(today.minusDays(10), 5)
        repo.saveBodyMeasurements(165.0, 60.0)
        // Prefs in every known file.
        listOf("settings", "reminder_plan", "selvane_pregnancy", "vault").forEach { name ->
            context.getSharedPreferences(name, Context.MODE_PRIVATE)
                .edit().putString("probe", "x").putBoolean("autoDownload", true).commit()
        }
        // Downloaded packs, letter photos, cache junk.
        val pack = File(context.filesDir, "cdn_packs/audio").apply { mkdirs() }
        File(pack, "rain.ogg").writeBytes(byteArrayOf(1, 2, 3))
        val photos = File(context.filesDir, Repository.LETTER_PHOTOS_DIR).apply { mkdirs() }
        File(photos, "letter_1.jpg").writeBytes(byteArrayOf(4, 5, 6))
        File(context.cacheDir, "junk.tmp").writeBytes(byteArrayOf(7))

        var pinCleared = false
        val report = repo.wipeAllData(context) { pinCleared = true }

        assertTrue(report.failures.toString(), report.complete)
        assertTrue(pinCleared)
        assertTrue(repo.cycles.first().isEmpty())
        assertNull(repo.bodyMeasurements())
        listOf("reminder_plan", "selvane_pregnancy", "vault").forEach { name ->
            assertTrue(
                name,
                context.getSharedPreferences(name, Context.MODE_PRIVATE).all.isEmpty(),
            )
        }
        val settings = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        assertFalse(settings.getBoolean("onboarded", true))
        assertFalse("auto-download must not reset on", settings.getBoolean("autoDownload", true))
        assertFalse(settings.getBoolean("exploreMode", true))
        assertFalse(File(context.filesDir, "cdn_packs").exists())
        assertFalse(File(context.filesDir, Repository.LETTER_PHOTOS_DIR).exists())
        assertTrue(context.cacheDir.listFiles().isNullOrEmpty())
        // And nothing re-seeds on the next launch call.
        repo.seedIfEmpty()
        assertTrue(repo.cyclesIncludingDemo.first().isEmpty())
        assertTrue(repo.todos.first().isEmpty())
    }
}
