package com.alhusun.khamsa.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profiles ORDER BY id")
    fun observeAll(): Flow<List<ProfileEntity>>

    @Query("SELECT * FROM profiles ORDER BY id")
    suspend fun all(): List<ProfileEntity>

    @Query("SELECT * FROM profiles WHERE id = :id")
    suspend fun get(id: Long): ProfileEntity?

    @Query("SELECT * FROM profiles WHERE id = :id")
    fun observe(id: Long): Flow<ProfileEntity?>

    @Insert
    suspend fun insert(p: ProfileEntity): Long

    @Update
    suspend fun update(p: ProfileEntity)

    @Query("DELETE FROM profiles WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface MemorizedDao {
    @Query("SELECT * FROM memorized_pages WHERE profileId = :pid ORDER BY seq, page")
    suspend fun all(pid: Long): List<MemorizedPageEntity>

    @Query("SELECT * FROM memorized_pages WHERE profileId = :pid ORDER BY seq, page")
    fun observeAll(pid: Long): Flow<List<MemorizedPageEntity>>

    @Query("SELECT * FROM memorized_pages WHERE profileId = :pid AND rating = 2 ORDER BY weakSince, page")
    fun observeWeak(pid: Long): Flow<List<MemorizedPageEntity>>

    @Query("SELECT * FROM memorized_pages WHERE profileId = :pid AND page = :page")
    suspend fun get(pid: Long, page: Int): MemorizedPageEntity?

    @Query("SELECT COALESCE(MAX(seq), -1) FROM memorized_pages WHERE profileId = :pid")
    suspend fun maxSeq(pid: Long): Int

    @Upsert
    suspend fun upsert(p: MemorizedPageEntity)

    @Upsert
    suspend fun upsertAll(p: List<MemorizedPageEntity>)

    @Query("DELETE FROM memorized_pages WHERE profileId = :pid")
    suspend fun deleteAll(pid: Long)

    @Query("DELETE FROM memorized_pages WHERE profileId = :pid AND page = :page")
    suspend fun deletePage(pid: Long, page: Int)
}

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks WHERE profileId = :pid AND date = :date ORDER BY sortOrder, id")
    fun observeDay(pid: Long, date: Long): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE profileId = :pid AND date = :date ORDER BY sortOrder, id")
    suspend fun day(pid: Long, date: Long): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE profileId = :pid AND date < :date AND status = 0 ORDER BY date")
    suspend fun pendingBefore(pid: Long, date: Long): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE profileId = :pid AND date BETWEEN :from AND :to ORDER BY date, sortOrder")
    suspend fun range(pid: Long, from: Long, to: Long): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE profileId = :pid AND date BETWEEN :from AND :to ORDER BY date, sortOrder")
    fun observeRange(pid: Long, from: Long, to: Long): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE profileId = :pid ORDER BY date")
    suspend fun all(pid: Long): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun get(id: Long): TaskEntity?

    @Query("SELECT * FROM tasks WHERE id = :id")
    fun observe(id: Long): Flow<TaskEntity?>

    @Insert
    suspend fun insertAll(t: List<TaskEntity>): List<Long>

    @Update
    suspend fun update(t: TaskEntity)

    @Update
    suspend fun updateAll(t: List<TaskEntity>)

    @Query("DELETE FROM tasks WHERE profileId = :pid AND date = :date AND status = 0")
    suspend fun deletePendingOfDay(pid: Long, date: Long)
}

@Dao
interface TaskTimeDao {
    @Query("SELECT * FROM task_times WHERE profileId = :pid ORDER BY type")
    suspend fun forProfile(pid: Long): List<TaskTimeEntity>

    @Query("SELECT * FROM task_times WHERE profileId = :pid ORDER BY type")
    fun observe(pid: Long): Flow<List<TaskTimeEntity>>

    @Query("SELECT * FROM task_times")
    suspend fun all(): List<TaskTimeEntity>

    @Upsert
    suspend fun upsert(t: TaskTimeEntity)

    @Upsert
    suspend fun upsertAll(t: List<TaskTimeEntity>)
}

@Dao
interface FortressAlarmDao {
    @Query("SELECT * FROM fortress_alarms WHERE profileId = :pid ORDER BY fortress")
    fun observe(pid: Long): Flow<List<FortressAlarmEntity>>

    @Query("SELECT * FROM fortress_alarms WHERE profileId = :pid ORDER BY fortress")
    suspend fun forProfile(pid: Long): List<FortressAlarmEntity>

    @Query("SELECT * FROM fortress_alarms WHERE profileId = :pid AND fortress = :fortress")
    suspend fun get(pid: Long, fortress: Int): FortressAlarmEntity?

    @Upsert
    suspend fun upsert(a: FortressAlarmEntity)

    @Query("DELETE FROM fortress_alarms WHERE profileId = :pid")
    suspend fun deleteForProfile(pid: Long)
}

@Dao
interface BadgeDao {
    @Query("SELECT * FROM badges WHERE profileId = :pid ORDER BY awardedAt")
    fun observe(pid: Long): Flow<List<BadgeEntity>>

    @Query("SELECT * FROM badges WHERE profileId = :pid")
    suspend fun all(pid: Long): List<BadgeEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(b: BadgeEntity): Long

    @Query("UPDATE badges SET seen = 1 WHERE profileId = :pid AND badgeId = :id")
    suspend fun markSeen(pid: Long, id: String)
}

@Dao
interface RecordingDao {
    @Query("SELECT * FROM recordings WHERE profileId = :pid ORDER BY createdAt DESC")
    fun observe(pid: Long): Flow<List<RecordingEntity>>

    @Query("SELECT * FROM recordings WHERE profileId = :pid")
    suspend fun all(pid: Long): List<RecordingEntity>

    @Insert
    suspend fun insert(r: RecordingEntity): Long

    @Delete
    suspend fun delete(r: RecordingEntity)
}

@Dao
interface TestDao {
    @Insert
    suspend fun insert(r: TestResultEntity)

    @Query("SELECT * FROM test_results WHERE profileId = :pid ORDER BY date DESC, id DESC")
    fun observe(pid: Long): Flow<List<TestResultEntity>>

    @Query("SELECT * FROM test_results WHERE profileId = :pid")
    suspend fun all(pid: Long): List<TestResultEntity>
}

@Dao
interface TestSessionDao {
    @Insert
    suspend fun insert(s: TestSessionEntity): Long

    @Query("SELECT * FROM test_sessions WHERE profileId = :pid ORDER BY id DESC")
    fun observe(pid: Long): Flow<List<TestSessionEntity>>

    @Query("SELECT * FROM test_sessions WHERE profileId = :pid ORDER BY id")
    suspend fun all(pid: Long): List<TestSessionEntity>

    @Query("DELETE FROM test_sessions WHERE profileId = :pid")
    suspend fun deleteForProfile(pid: Long)
}

@Dao
interface HalaqaDao {
    @Query("SELECT * FROM halaqa_circles WHERE profileId = :pid ORDER BY createdAt")
    fun observeCircles(pid: Long): Flow<List<CircleEntity>>

    @Query("SELECT * FROM halaqa_circles WHERE profileId = :pid")
    suspend fun circles(pid: Long): List<CircleEntity>

    @Query("SELECT * FROM halaqa_circles WHERE id = :id")
    suspend fun circle(id: Long): CircleEntity?

    @Insert
    suspend fun insertCircle(c: CircleEntity): Long

    @Query("DELETE FROM halaqa_circles WHERE id = :id")
    suspend fun deleteCircle(id: Long)

    @Query("SELECT * FROM halaqa_entries WHERE circleId = :cid AND weekStart = :week ORDER BY commitment DESC, streak DESC, memberName")
    fun observeEntries(cid: Long, week: Long): Flow<List<CircleEntryEntity>>

    @Query("SELECT * FROM halaqa_entries WHERE circleId = :cid")
    suspend fun entries(cid: Long): List<CircleEntryEntity>

    @Query("DELETE FROM halaqa_entries WHERE circleId = :cid AND weekStart = :week AND memberName = :name")
    suspend fun deleteEntry(cid: Long, week: Long, name: String)

    @Query("DELETE FROM halaqa_entries WHERE circleId = :cid")
    suspend fun deleteEntries(cid: Long)

    @Insert
    suspend fun insertEntry(e: CircleEntryEntity): Long

    @Transaction
    suspend fun replaceEntry(e: CircleEntryEntity) {
        deleteEntry(e.circleId, e.weekStart, e.memberName)
        insertEntry(e)
    }
}

@Dao
interface ActivityLogDao {
    @Insert
    suspend fun insert(e: ActivityLogEntity): Long

    @Query("SELECT * FROM activity_log WHERE profileId = :pid ORDER BY time DESC, id DESC")
    fun observe(pid: Long): Flow<List<ActivityLogEntity>>

    @Query("SELECT * FROM activity_log WHERE profileId = :pid ORDER BY time, id")
    suspend fun all(pid: Long): List<ActivityLogEntity>

    @Query("DELETE FROM activity_log WHERE profileId = :pid")
    suspend fun deleteForProfile(pid: Long)
}

/** Removes all user data (used by restore). Suspend, so it never runs on the main thread. */
@Dao
interface ResetDao {
    @Query("DELETE FROM activity_log") suspend fun activityLog()
    @Query("DELETE FROM fortress_alarms") suspend fun fortressAlarms()
    @Query("DELETE FROM test_sessions") suspend fun testSessions()
    @Query("DELETE FROM halaqa_entries") suspend fun entries()
    @Query("DELETE FROM halaqa_circles") suspend fun circles()
    @Query("DELETE FROM test_results") suspend fun tests()
    @Query("DELETE FROM recordings") suspend fun recordings()
    @Query("DELETE FROM badges") suspend fun badges()
    @Query("DELETE FROM task_times") suspend fun taskTimes()
    @Query("DELETE FROM tasks") suspend fun tasks()
    @Query("DELETE FROM memorized_pages") suspend fun memorized()
    @Query("DELETE FROM profiles") suspend fun profiles()

    suspend fun all() { activityLog(); testSessions(); fortressAlarms(); entries(); circles(); tests(); recordings(); badges(); taskTimes(); tasks(); memorized(); profiles() }
}

@Database(
    entities = [
        ProfileEntity::class, MemorizedPageEntity::class, TaskEntity::class, TaskTimeEntity::class,
        BadgeEntity::class, RecordingEntity::class, TestResultEntity::class, CircleEntity::class, CircleEntryEntity::class,
        FortressAlarmEntity::class, TestSessionEntity::class, ActivityLogEntity::class,
    ],
    version = 7,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun profiles(): ProfileDao
    abstract fun memorized(): MemorizedDao
    abstract fun tasks(): TaskDao
    abstract fun taskTimes(): TaskTimeDao
    abstract fun badges(): BadgeDao
    abstract fun recordings(): RecordingDao
    abstract fun tests(): TestDao
    abstract fun halaqa(): HalaqaDao
    abstract fun reset(): ResetDao
    abstract fun fortressAlarms(): FortressAlarmDao
    abstract fun testSessions(): TestSessionDao
    abstract fun activityLog(): ActivityLogDao

    companion object {
        /**
         * User progress must survive app updates: the schema is exported (app/schemas) and every
         * future version must ship a Migration. There is deliberately no destructive fallback.
         */
        /** v1 → v2: editable daily portions per fortress. Existing reading settings are converted (juz → hizb). */
        val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                val cols = listOf(
                    "readingHizbPerDay INTEGER NOT NULL DEFAULT 4", "readingHizb INTEGER NOT NULL DEFAULT 1",
                    "listeningHizbPerDay INTEGER NOT NULL DEFAULT 1", "weeklyPrep INTEGER NOT NULL DEFAULT 1",
                    "nightlyPrepMinutes INTEGER NOT NULL DEFAULT 15", "nightlyListenTimes INTEGER NOT NULL DEFAULT 10",
                    "prePrepMinutes INTEGER NOT NULL DEFAULT 15", "farPagesPerDay INTEGER NOT NULL DEFAULT 40",
                    "nearPages INTEGER NOT NULL DEFAULT 20", "newMemoMinutes INTEGER NOT NULL DEFAULT 15",
                )
                cols.forEach { db.execSQL("ALTER TABLE profiles ADD COLUMN $it") }
                db.execSQL("UPDATE profiles SET readingHizbPerDay = readingJuzPerDay * 2, readingHizb = ((readingJuz - 1) * 2) + 1")
            }
        }

        /** v2 → v3: per-fortress alarms. */
        val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `fortress_alarms` (`profileId` INTEGER NOT NULL, `fortress` INTEGER NOT NULL, " +
                        "`minuteOfDay` INTEGER NOT NULL, `label` TEXT NOT NULL, `enabled` INTEGER NOT NULL, PRIMARY KEY(`profileId`, `fortress`))"
                )
            }
        }

        /** v3 → v4: random-test session history. */
        val MIGRATION_3_4 = object : androidx.room.migration.Migration(3, 4) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `test_sessions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `profileId` INTEGER NOT NULL, " +
                        "`date` INTEGER NOT NULL, `mode` INTEGER NOT NULL, `score` INTEGER NOT NULL, `questions` INTEGER NOT NULL, " +
                        "`correct` INTEGER NOT NULL, `mistakes` TEXT NOT NULL, `weakPages` TEXT NOT NULL)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_test_sessions_profileId` ON `test_sessions` (`profileId`)")
            }
        }

        /** v4 → v5: starting point ("نقطة البداية") and the activity log. Additive only; no data is touched. */
        val MIGRATION_4_5 = object : androidx.room.migration.Migration(4, 5) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE profiles ADD COLUMN startingPoint INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `activity_log` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `profileId` INTEGER NOT NULL, " +
                        "`time` INTEGER NOT NULL, `kind` TEXT NOT NULL, `message` TEXT NOT NULL)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_activity_log_profileId` ON `activity_log` (`profileId`)")
            }
        }

        /** v5 → v6: Fortress 2 amounts (0 = automatic, the previous behaviour). Additive only. */
        val MIGRATION_5_6 = object : androidx.room.migration.Migration(5, 6) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                for (col in listOf("weeklyPrepHalves", "weeklyPrepMinutes", "nightlyPrepHalves", "prePrepHalves"))
                    db.execSQL("ALTER TABLE profiles ADD COLUMN $col INTEGER NOT NULL DEFAULT 0")
            }
        }

        /**
         * v6 → v7: per-wird starting points. Stored as offsets from the progress-derived position, so every
         * existing student starts at 0 = exactly where they were. Additive only; no row is changed.
         */
        val MIGRATION_6_7 = object : androidx.room.migration.Migration(6, 7) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                for (col in listOf("readingShift", "listeningShift", "prepOffset", "farTubeShift", "farCursorShift", "nearOffset"))
                    db.execSQL("ALTER TABLE profiles ADD COLUMN $col INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATIONS: Array<androidx.room.migration.Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "husun.db")
                .addMigrations(*MIGRATIONS)
                .build()
    }
}
