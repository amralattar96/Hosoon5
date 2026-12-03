package com.alhusun.khamsa.data

import androidx.room.withTransaction
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream

@Serializable
data class ProfileBackup(
    val profile: ProfileEntity,
    val memorized: List<MemorizedPageEntity>,
    val tasks: List<TaskEntity>,
    val taskTimes: List<TaskTimeEntity>,
    val badges: List<BadgeEntity>,
    val tests: List<TestResultEntity>,
    val circles: List<CircleEntity>,
    val circleEntries: List<CircleEntryEntity>,
    val fortressAlarms: List<FortressAlarmEntity> = emptyList(),
    val testSessions: List<TestSessionEntity> = emptyList(),
    val activityLog: List<ActivityLogEntity> = emptyList(),
)

@Serializable
data class BackupFile(
    val format: String = "alhusun-backup",
    val version: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val profiles: List<ProfileBackup>,
)

/** Local backup / restore of all progress as a JSON file (voice recordings stay on the device). */
object Backup {
    val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    suspend fun build(db: AppDatabase, onlyProfile: Long? = null): BackupFile {
        val profiles = db.profiles().all().filter { onlyProfile == null || it.id == onlyProfile }
        return BackupFile(profiles = profiles.map { p ->
            val circles = db.halaqa().circles(p.id)
            ProfileBackup(
                profile = p,
                memorized = db.memorized().all(p.id),
                tasks = db.tasks().all(p.id),
                taskTimes = db.taskTimes().forProfile(p.id),
                badges = db.badges().all(p.id),
                tests = db.tests().all(p.id),
                circles = circles,
                circleEntries = circles.flatMap { db.halaqa().entries(it.id) },
                fortressAlarms = db.fortressAlarms().forProfile(p.id),
                testSessions = db.testSessions().all(p.id),
                activityLog = db.activityLog().all(p.id),
            )
        })
    }

    suspend fun export(db: AppDatabase, out: OutputStream) {
        val text = json.encodeToString(build(db))
        out.bufferedWriter(Charsets.UTF_8).use { it.write(text) }
    }

    fun parse(input: InputStream): BackupFile {
        val text = input.bufferedReader(Charsets.UTF_8).use { it.readText() }
        val file = json.decodeFromString<BackupFile>(text)
        require(file.format == "alhusun-backup") { "ليس ملف نسخة احتياطية من التطبيق" }
        return file
    }

    /** Replaces all data on this device with the backup. Returns the id of the first restored profile. */
    suspend fun restore(db: AppDatabase, file: BackupFile): Long {
        var first = 0L
        db.withTransaction {
            db.reset().all()
            for (pb in file.profiles) {
                val pid = db.profiles().insert(pb.profile.copy(id = 0))
                if (first == 0L) first = pid
                db.memorized().upsertAll(pb.memorized.map { it.copy(profileId = pid) })
                db.tasks().insertAll(pb.tasks.map { it.copy(id = 0, profileId = pid) })
                db.taskTimes().upsertAll(pb.taskTimes.map { it.copy(profileId = pid) })
                pb.badges.forEach { db.badges().insert(it.copy(profileId = pid)) }
                pb.tests.forEach { db.tests().insert(it.copy(id = 0, profileId = pid)) }
                pb.fortressAlarms.forEach { db.fortressAlarms().upsert(it.copy(profileId = pid)) }
                pb.testSessions.forEach { db.testSessions().insert(it.copy(id = 0, profileId = pid)) }
                pb.activityLog.forEach { db.activityLog().insert(it.copy(id = 0, profileId = pid)) }
                for (c in pb.circles) {
                    val cid = db.halaqa().insertCircle(c.copy(id = 0, profileId = pid))
                    pb.circleEntries.filter { it.circleId == c.id }.forEach { db.halaqa().insertEntry(it.copy(id = 0, circleId = cid)) }
                }
            }
        }
        return first
    }
}
