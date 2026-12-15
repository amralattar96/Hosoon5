package com.alhusun.khamsa.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/** A student tracked on this device. One device can hold several profiles (e.g. a parent tracking children). */
@Serializable
@Entity(tableName = "profiles")
data class ProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
    /** epoch day of the first plan day */
    val startDate: Long,
    /** "beginner" or "some" */
    val level: String = "beginner",
    val startPage: Int = 3,
    /** pace in half pages per day: 1 (0.5 page), 2 (1 page), 4 (2 pages) */
    val halfPagesPerDay: Int = 2,
    val readingJuzPerDay: Int = 2,
    val reciter: String = "Minshawy_Murattal_128kbps",
    /** java.time.DayOfWeek value of the first far-review tube (6 = Saturday, as in the book) */
    val firstTubeDay: Int = 6,
    val firstHalfDone: Boolean = false,
    val readingJuz: Int = 1,
    val listeningHizb: Int = 1,
    val farCursor: Int = 0,
    /** Minutes after a task's time before the second, gentle reminder. 0 disables it. */
    val followUpMinutes: Int = 45,
    val prayerCity: String = "",
    val prayerLat: Double = 0.0,
    val prayerLng: Double = 0.0,
    val prayerMethod: String = "EGYPT",
    val asrHanafi: Boolean = false,
    val avatar: Int = 0,
    // ---- v2: daily portions ("الأوراد") editable per fortress. Defaults = the book's plan. ----
    /** Fortress 1 continuous reading, in hizb per day (4 = 2 juz). Replaces readingJuzPerDay. */
    @ColumnInfo(defaultValue = "4") val readingHizbPerDay: Int = 4,
    /** Fortress 1 reading position (next hizb, 1..60). Replaces readingJuz. */
    @ColumnInfo(defaultValue = "1") val readingHizb: Int = 1,
    /** Fortress 1 systematic listening, hizb per day (at least 1). */
    @ColumnInfo(defaultValue = "1") val listeningHizbPerDay: Int = 1,
    /** Fortress 2 weekly preparation on/off. */
    @ColumnInfo(defaultValue = "1") val weeklyPrep: Boolean = true,
    /** Fortress 2 nightly preparation: repetition minutes and number of listens. */
    @ColumnInfo(defaultValue = "15") val nightlyPrepMinutes: Int = 15,
    @ColumnInfo(defaultValue = "10") val nightlyListenTimes: Int = 10,
    /** Fortress 2 pre-memorization preparation minutes. */
    @ColumnInfo(defaultValue = "15") val prePrepMinutes: Int = 15,
    /** Fortress 3 far review: pages per tube / per day (40 = 2 juz). */
    @ColumnInfo(defaultValue = "40") val farPagesPerDay: Int = 40,
    /** Fortress 4 near review: pages adjacent to the new page (20 = 1 juz). */
    @ColumnInfo(defaultValue = "20") val nearPages: Int = 20,
    /** Fortress 5 new memorization minutes per page. */
    @ColumnInfo(defaultValue = "15") val newMemoMinutes: Int = 15,
    // ---- v5: starting point ("نقطة البداية") ----
    /** Last Madinah-Mushaf page the student had memorized before the app (3..604); 0 = not set (plan starts at page 3). */
    @ColumnInfo(defaultValue = "0") val startingPoint: Int = 0,
    // ---- v6: Fortress 2 amounts. In half pages; 0 = automatic (follows the memorization amount, as in the book). ----
    /** Weekly preparation: half pages read ahead (0 = the next 7 days of memorization). */
    @ColumnInfo(defaultValue = "0") val weeklyPrepHalves: Int = 0,
    /** Weekly preparation minutes (0 = about 10 minutes per 7 pages). */
    @ColumnInfo(defaultValue = "0") val weeklyPrepMinutes: Int = 0,
    /** Nightly preparation: half pages from tomorrow's page (0 = tomorrow's portion). */
    @ColumnInfo(defaultValue = "0") val nightlyPrepHalves: Int = 0,
    /** Pre-memorization preparation: half pages from today's page (0 = today's portion). */
    @ColumnInfo(defaultValue = "0") val prePrepHalves: Int = 0,
    // ---- v7: per-wird starting point («نقطة بداية الورد» in «تعديل الأوراد»). All are offsets from the position
    // derived from real progress, so 0 everywhere = unchanged behaviour and «استعادة الموضع الحالي» = back to 0. ----
    /** Fortress 1 reading: hizbs added to [readingHizb] (which keeps counting completed reading). */
    @ColumnInfo(defaultValue = "0") val readingShift: Int = 0,
    /** Fortress 1 listening: hizbs added to [listeningHizb]. */
    @ColumnInfo(defaultValue = "0") val listeningShift: Int = 0,
    /** Fortress 2: pages the preparation is ahead (+) of or behind (−) the next memorization page. */
    @ColumnInfo(defaultValue = "0") val prepOffset: Int = 0,
    /** Fortress 3, tube phase: tubes added to each weekday's tube (today's tube = chosen one, the next days follow). */
    @ColumnInfo(defaultValue = "0") val farTubeShift: Int = 0,
    /** Fortress 3, rotation phase: far-pool positions added to [farCursor]. */
    @ColumnInfo(defaultValue = "0") val farCursorShift: Int = 0,
    /** Fortress 4: pages the near window is moved forward (+) or back (−) from the pages adjacent to the new page. */
    @ColumnInfo(defaultValue = "0") val nearOffset: Int = 0,
)

object Rating {
    const val MASTERED = 0
    const val NEEDS_REVIEW = 1
    const val WEAK = 2
    fun label(r: Int) = when (r) { MASTERED -> "متقنة"; WEAK -> "ضعيفة"; else -> "تحتاج مراجعة" }
}

object Source {
    /** memorized with the app's plan */
    const val NEW = 0
    /** memorized before using the app; enters the review cycle */
    const val PRIOR = 1
    /** known already and outside the review cycle (Al-Fatiha and the first page of Al-Baqarah when starting at page 3) */
    const val BASE = 2
}

@Serializable
@Entity(tableName = "memorized_pages", primaryKeys = ["profileId", "page"])
data class MemorizedPageEntity(
    val profileId: Long,
    val page: Int,
    /** position in the review order (oldest first); -1 for BASE pages */
    val seq: Int,
    val rating: Int = Rating.NEEDS_REVIEW,
    val memorizedOn: Long,
    val source: Int = Source.NEW,
    /** epoch day the page was put on the weak list (when rating = WEAK) */
    val weakSince: Long = 0,
    val weakReviews: Int = 0,
)

object TaskStatus {
    const val PENDING = 0
    const val DONE = 1
    /** not done on its day and carried into a later day's plan */
    const val ROLLED = 2
    const val MISSED = 3
}

@Serializable
@Entity(tableName = "tasks", indices = [Index(value = ["profileId", "date"])])
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val date: Long,
    val type: Int,
    val ranges: String,
    val units: String = "",
    val minutes: Int,
    val pageCount: Int,
    val extra: Int = 0,
    val extra2: Int = 0,
    val status: Int = TaskStatus.PENDING,
    val completedAt: Long = 0,
    /** epoch day this task was first planned for, when it was carried over from an earlier day */
    val rolledFrom: Long = 0,
    val sortOrder: Int = 0,
)

/** Reminder settings per task type and profile. */
@Serializable
@Entity(tableName = "task_times", primaryKeys = ["profileId", "type"])
data class TaskTimeEntity(
    val profileId: Long,
    val type: Int,
    val enabled: Boolean = true,
    /** 0 = fixed clock time, 1 = relative to a prayer */
    val mode: Int = 0,
    val minuteOfDay: Int,
    /** Prayer index when mode = 1: 0 Fajr, 1 Sunrise, 2 Dhuhr, 3 Asr, 4 Maghrib, 5 Isha */
    val prayer: Int = 0,
    val offsetMinutes: Int = 15,
    /** true = alarm-style (alarm sound, high priority); false = regular notification */
    val alarmStyle: Boolean = false,
)

/** v3: a student's own alarm for completing a specific fortress (e.g. 6:00 AM for Fortress 5). */
@Serializable
@Entity(tableName = "fortress_alarms", primaryKeys = ["profileId", "fortress"])
data class FortressAlarmEntity(
    val profileId: Long,
    /** 1..5 */
    val fortress: Int,
    val minuteOfDay: Int,
    val label: String,
    val enabled: Boolean = true,
)

@Serializable
@Entity(tableName = "badges", primaryKeys = ["profileId", "badgeId"])
data class BadgeEntity(
    val profileId: Long,
    val badgeId: String,
    val awardedAt: Long,
    val seen: Boolean = false,
)

@Serializable
@Entity(tableName = "recordings")
data class RecordingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val page: Int,
    val fileName: String,
    val createdAt: Long,
    val durationMs: Long,
)

@Serializable
@Entity(tableName = "test_results")
data class TestResultEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val date: Long,
    val sura: Int,
    val ayah: Int,
    val page: Int,
    val correct: Boolean,
)

/** v4: one random-test session (score, mistakes and the pages that had mistakes). */
@Serializable
@Entity(tableName = "test_sessions", indices = [Index(value = ["profileId"])])
data class TestSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val date: Long,
    /** 1 recite-and-check, 2 complete the verse, 3 choose the next verse, 4 hide and recall */
    val mode: Int,
    val score: Int,
    val questions: Int,
    val correct: Int,
    /** mistakes, one per line ("البقرة ٥: نستعين ← نستغفر") */
    val mistakes: String,
    /** comma-separated pages that had mistakes (added to the weak list) */
    val weakPages: String,
)

@Serializable
@Entity(tableName = "halaqa_circles")
data class CircleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val name: String,
    val code: String,
    /** true if the circle lives on a sync server; false for an offline circle that exchanges codes */
    val online: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Serializable
@Entity(tableName = "halaqa_entries", indices = [Index(value = ["circleId", "weekStart"])])
data class CircleEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val circleId: Long,
    val memberName: String,
    val weekStart: Long,
    /** percent of the week's planned tasks completed (0..100) */
    val commitment: Int,
    val pagesMemorized: Int,
    val pagesReviewed: Int,
    val streak: Int,
    val updatedAt: Long,
    val isSelf: Boolean = false,
)

/** v5: activity log (e.g. every change of the starting point). Never cleared by plan changes. */
@Serializable
@Entity(tableName = "activity_log", indices = [Index(value = ["profileId"])])
data class ActivityLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val time: Long,
    /** "start_point", ... */
    val kind: String,
    val message: String,
)
