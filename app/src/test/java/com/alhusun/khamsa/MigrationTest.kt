package com.alhusun.khamsa

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.alhusun.khamsa.data.AppDatabase
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

/**
 * Existing users must keep their data on update: builds a real version-1 database from the exported
 * v1 schema, fills it like an installed app would, then opens it with the current app database.
 */
@RunWith(AndroidJUnit4::class)
@Config(application = TestHusunApp::class, sdk = [34])
class MigrationTest {
    @Test fun upgradeFromV1KeepsProgressAndConvertsReading() {
        val ctx = ApplicationProvider.getApplicationContext<android.app.Application>()
        val name = "migration-test.db"
        ctx.deleteDatabase(name)
        val schema = JSONObject(File("schemas/com.alhusun.khamsa.data.AppDatabase/1.json").readText()).getJSONObject("database")
        val db = SQLiteDatabase.openOrCreateDatabase(ctx.getDatabasePath(name).apply { parentFile?.mkdirs() }, null)
        val entities = schema.getJSONArray("entities")
        for (i in 0 until entities.length()) {
            val e = entities.getJSONObject(i)
            db.execSQL(e.getString("createSql").replace("\${TABLE_NAME}", e.getString("tableName")))
            val idx = e.optJSONArray("indices")
            if (idx != null) for (j in 0 until idx.length()) db.execSQL(idx.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", e.getString("tableName")))
        }
        val setup = schema.getJSONArray("setupQueries")
        for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
        db.version = 1
        db.insert("profiles", null, ContentValues().apply {
            put("id", 7); put("name", "أحمد"); put("createdAt", 1L); put("startDate", 20000L); put("level", "beginner"); put("startPage", 3)
            put("halfPagesPerDay", 2); put("readingJuzPerDay", 1); put("reciter", "Minshawy_Murattal_128kbps"); put("firstTubeDay", 6)
            put("firstHalfDone", 0); put("readingJuz", 5); put("listeningHizb", 9); put("farCursor", 0); put("followUpMinutes", 45)
            put("prayerCity", ""); put("prayerLat", 0.0); put("prayerLng", 0.0); put("prayerMethod", "EGYPT"); put("asrHanafi", 0); put("avatar", 0)
        })
        for (p in 3..30) db.insert("memorized_pages", null, ContentValues().apply {
            put("profileId", 7); put("page", p); put("seq", p - 3); put("rating", 1); put("memorizedOn", 20000L + p); put("source", 0)
            put("weakSince", 0L); put("weakReviews", 0)
        })
        db.insert("badges", null, ContentValues().apply { put("profileId", 7); put("badgeId", "juz_1"); put("awardedAt", 5L); put("seen", 1) })
        db.close()

        val room = Room.databaseBuilder(ctx, AppDatabase::class.java, name).addMigrations(*AppDatabase.MIGRATIONS).allowMainThreadQueries().build()
        runBlocking {
            val p = room.profiles().get(7)!!
            assertEquals("أحمد", p.name)
            assertEquals(2, p.readingHizbPerDay) // 1 juz/day → 2 hizb
            assertEquals(9, p.readingHizb)       // was at juz 5 → hizb 9
            assertEquals(20, p.nearPages)
            assertEquals(40, p.farPagesPerDay)
            assertEquals(9, p.listeningHizb)
            assertEquals((3..30).toList(), room.memorized().all(7).map { it.page })
            assertEquals(listOf("juz_1"), room.badges().all(7).map { it.badgeId })
            assertEquals(emptyList<Any>(), room.fortressAlarms().forProfile(7)) // v3 table exists
            assertEquals(emptyList<Any>(), room.testSessions().all(7)) // v4 table exists
            assertEquals(0, p.startingPoint) // v5 column, default "not set"
            assertEquals(emptyList<Any>(), room.activityLog().all(7)) // v5 table exists
            assertEquals(0, p.weeklyPrepHalves + p.weeklyPrepMinutes + p.nightlyPrepHalves + p.prePrepHalves) // v6: automatic
            // v7: every per-wird starting point is 0 = continue exactly where the student was.
            assertEquals(listOf(0, 0, 0, 0, 0, 0), listOf(p.readingShift, p.listeningShift, p.prepOffset, p.farTubeShift, p.farCursorShift, p.nearOffset))
        }
        room.close()
    }
}
