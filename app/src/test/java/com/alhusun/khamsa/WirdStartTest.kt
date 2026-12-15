package com.alhusun.khamsa

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.alhusun.khamsa.data.ProfileEntity
import com.alhusun.khamsa.data.Rating
import com.alhusun.khamsa.data.TaskEntity
import com.alhusun.khamsa.data.TaskStatus
import com.alhusun.khamsa.data.TestSessionEntity
import com.alhusun.khamsa.data.Wird
import com.alhusun.khamsa.domain.MemoUnit
import com.alhusun.khamsa.domain.PageRange
import com.alhusun.khamsa.domain.TaskType
import com.alhusun.khamsa.domain.pages
import com.alhusun.khamsa.notify.ReminderScheduler
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/** «نقطة بداية الورد» in «تعديل الأوراد»: acceptance tests 7–18 (data side). */
@RunWith(AndroidJUnit4::class)
@Config(application = TestHusunApp::class, sdk = [34])
class WirdStartTest {
    private lateinit var c: AppContainer
    private val today = LocalDate.now()

    @Before fun setUp() {
        c = ApplicationProvider.getApplicationContext<Application>().container
        runBlocking { c.db.reset().all() }
    }

    private suspend fun newProfile(daysAgo: Long = 0): Long = c.repo.createProfile(
        ProfileEntity(name = "عبد الله", startDate = today.minusDays(daysAgo).toEpochDay()),
        priorPages = emptySet(), basePages = setOf(1, 2), times = ReminderScheduler.defaultTimes(),
    )

    private suspend fun task(pid: Long, t: TaskType, date: LocalDate = today): TaskEntity? = c.repo.ensureDay(pid, date).firstOrNull { it.type == t.id }
    private suspend fun pages(pid: Long, t: TaskType, date: LocalDate = today) = PageRange.decodeAll(task(pid, t, date)!!.ranges).pages()
    private suspend fun completeAll(pid: Long, date: LocalDate = today) =
        c.repo.ensureDay(pid, date).filter { it.status == TaskStatus.PENDING }.forEach { c.repo.completeTask(it.id, Rating.MASTERED) }
    private suspend fun apply(pid: Long, w: Wird, page: Int = 0, hizb: Int = 0, confirm: Boolean = false): Boolean =
        c.repo.applyWirdStart(c.repo.previewWirdStart(pid, w, page, hizb), confirm)

    // 6 (data): every wird has a readable current position.
    @Test fun everyWirdHasACurrentPosition() = runBlocking {
        val pid = newProfile()
        c.repo.setStartingPoint(pid, 200)
        val ctx = c.repo.wirdContext(pid)
        for (w in Wird.entries) assertNotNull(w.name, ctx.positions.getValue(w).page)
        assertEquals("الجزء ١ – صفحة ١ – سورة الفاتحة", c.repo.wirdLabel(ctx.positions.getValue(Wird.READING)))
        assertEquals(201, ctx.positions.getValue(Wird.NEW_MEMO).page)
        assertEquals(201, ctx.positions.getValue(Wird.PREP).page)
        assertEquals(181, ctx.positions.getValue(Wird.NEAR).page)
    }

    // 7
    @Test fun readingFromJuz7StartsAtPage121AndContinues() = runBlocking {
        val pid = newProfile()
        val q = c.quran()
        c.repo.updateProfile(c.repo.profile(pid)!!.copy(readingHizbPerDay = 2)) // edited quantity: 1 juz a day
        assertTrue(apply(pid, Wird.READING, hizb = 13)) // juz 7
        assertEquals(121, pages(pid, TaskType.READING).first())
        completeAll(pid)
        assertEquals(q.hizbPages(15).first, pages(pid, TaskType.READING, today.plusDays(1)).first()) // juz 8 tomorrow
        completeAll(pid, today.plusDays(1))
        assertEquals(q.hizbPages(17).first, pages(pid, TaskType.READING, today.plusDays(2)).first())
    }

    // 8
    @Test fun listeningMovesAloneReadingStays() = runBlocking {
        val pid = newProfile()
        val q = c.quran()
        val reading = pages(pid, TaskType.READING)
        assertTrue(apply(pid, Wird.LISTENING, hizb = 41)) // juz 21
        assertEquals(q.hizbPages(41).first, pages(pid, TaskType.LISTENING).first())
        assertEquals(reading, pages(pid, TaskType.READING))
    }

    // 9
    @Test fun laterNewMemorizationRecalculatesEveryFortress() = runBlocking {
        val pid = newProfile()
        c.repo.ensureDay(pid)
        c.repo.setStartingPoint(pid, 150)
        assertEquals(148, c.repo.stats(pid).memorizedPages) // pages 3..150 count as memorized
        assertEquals(151, MemoUnit.decodeAll(task(pid, TaskType.NEW_MEMO)!!.units).first().page)
        assertEquals(listOf(151), pages(pid, TaskType.PRE_PREP))
        assertEquals(listOf(152), pages(pid, TaskType.NIGHTLY_PREP))
        assertEquals((131..150).toList(), pages(pid, TaskType.NEAR_REVIEW))
        assertTrue(c.repo.wirdContext(pid).farPool == (3..130).toList())
    }

    // 2 (preparation ahead / behind)
    @Test fun preparationCanRunAheadOfMemorization() = runBlocking {
        val pid = newProfile()
        c.repo.setStartingPoint(pid, 150)
        assertTrue(apply(pid, Wird.PREP, page = 154))
        assertEquals(listOf(154), pages(pid, TaskType.PRE_PREP))
        assertEquals(listOf(155), pages(pid, TaskType.NIGHTLY_PREP))
        assertEquals(151, MemoUnit.decodeAll(task(pid, TaskType.NEW_MEMO)!!.units).first().page) // memorization unchanged
        completeAll(pid)
        assertEquals(listOf(155), pages(pid, TaskType.PRE_PREP, today.plusDays(1))) // stays 3 pages ahead
        assertTrue(apply(pid, Wird.PREP, page = 150)) // behind
        assertEquals(listOf(150), pages(pid, TaskType.PRE_PREP, today.plusDays(1)))
    }

    // 10 (tube phase)
    @Test fun farReviewTubeStartsAtTheChosenJuz() = runBlocking {
        val pid = newProfile()
        val q = c.quran()
        c.repo.setStartingPoint(pid, 200) // far pool 3..180: 5 tubes of 40 pages
        assertTrue(apply(pid, Wird.FAR, page = q.juzStartPage(5)))
        val far = task(pid, TaskType.FAR_REVIEW)!!
        assertEquals(1, far.extra) // the tube holding juz 5
        assertEquals((43..82).toList(), PageRange.decodeAll(far.ranges).pages())
        completeAll(pid)
        assertEquals(2, task(pid, TaskType.FAR_REVIEW, today.plusDays(1))!!.extra) // the rotation continues
    }

    // 10 (rotation phase)
    @Test fun farReviewRotationContinuesFromThePage() = runBlocking {
        val pid = newProfile()
        c.repo.setStartingPoint(pid, 500)
        assertTrue(c.repo.wirdContext(pid).rotation)
        assertTrue(apply(pid, Wird.FAR, page = 300))
        assertEquals((300..339).toList(), pages(pid, TaskType.FAR_REVIEW))
        completeAll(pid)
        assertEquals((340..379).toList(), pages(pid, TaskType.FAR_REVIEW, today.plusDays(1)))
    }

    // 11 + 14 (near beyond the front warns)
    @Test fun nearWindowStartsAtThePage() = runBlocking {
        val pid = newProfile()
        c.repo.setStartingPoint(pid, 100)
        assertTrue(apply(pid, Wird.NEAR, page = 70))
        assertEquals((70..89).toList(), pages(pid, TaskType.NEAR_REVIEW))
        val ahead = c.repo.previewWirdStart(pid, Wird.NEAR, page = 95)
        assertNotNull(ahead.warning)
        assertFalse(c.repo.applyWirdStart(ahead)) // not saved without confirmation
        assertEquals((70..89).toList(), pages(pid, TaskType.NEAR_REVIEW))
        assertTrue(c.repo.applyWirdStart(ahead, confirmedWarning = true))
        assertEquals((95..114).toList(), pages(pid, TaskType.NEAR_REVIEW))
    }

    // 12
    @Test fun completedTodayStaysAndTheChangeAppliesTomorrow() = runBlocking {
        val pid = newProfile()
        val q = c.quran()
        val done = task(pid, TaskType.READING)!!
        c.repo.completeTask(done.id)
        assertTrue(apply(pid, Wird.READING, hizb = 13))
        val todayReading = c.repo.ensureDay(pid).filter { it.type == TaskType.READING.id }
        assertEquals(listOf(done.copy(status = TaskStatus.DONE)).map { it.ranges to it.status }, todayReading.map { it.ranges to it.status })
        assertEquals(121, pages(pid, TaskType.READING, today.plusDays(1)).first())
        assertEquals(q.hizbPages(13).first, 121)
    }

    // 13
    @Test fun historyStreakBadgesWeakPagesAndStatsAreUnchanged() = runBlocking {
        val pid = newProfile(daysAgo = 8)
        val p = c.repo.profile(pid)!!
        for (i in 0 until 8) completeAll(pid, LocalDate.ofEpochDay(p.startDate + i))
        c.repo.saveTestSession(TestSessionEntity(profileId = pid, date = today.toEpochDay(), mode = 1, score = 90, questions = 10, correct = 9, mistakes = "", weakPages = ""), setOf(5))
        fun snapshot() = runBlocking {
            listOf(c.db.tasks().all(pid).filter { it.status == TaskStatus.DONE }, c.repo.streaks(pid), c.db.badges().all(pid),
                c.db.memorized().all(pid), c.repo.stats(pid), c.db.tests().all(pid))
        }
        val before = snapshot()
        assertTrue(apply(pid, Wird.READING, hizb = 21))
        assertTrue(apply(pid, Wird.LISTENING, hizb = 5))
        assertTrue(apply(pid, Wird.NEAR, page = 3))
        assertTrue(apply(pid, Wird.PREP, page = 13))
        c.repo.applyWirdStart(c.repo.restoreWird(pid, Wird.NEAR))
        assertEquals(before, snapshot())
    }

    // 14
    @Test fun invalidValuesAreBlockedAndNothingIsSaved() = runBlocking {
        val pid = newProfile()
        c.repo.setStartingPoint(pid, 200)
        val p = c.repo.profile(pid)!!
        for ((w, page) in listOf(Wird.PREP to 0, Wird.PREP to 605, Wird.NEAR to 0, Wird.NEAR to 605, Wird.FAR to 605, Wird.FAR to 300, Wird.FAR to 190)) {
            val ch = c.repo.previewWirdStart(pid, w, page = page)
            assertNotNull("$w $page", ch.error)
            assertFalse(c.repo.applyWirdStart(ch, confirmedWarning = true))
        }
        for (h in listOf(0, 61)) assertNotNull(c.repo.previewWirdStart(pid, Wird.READING, hizb = h).error)
        assertEquals(p, c.repo.profile(pid))
    }

    // 15
    @Test fun restoreReturnsToTheProgressPosition() = runBlocking {
        val pid = newProfile()
        c.repo.setStartingPoint(pid, 200)
        val derived = c.repo.wirdContext(pid).positions
        assertTrue(apply(pid, Wird.READING, hizb = 13))
        assertTrue(apply(pid, Wird.NEAR, page = 150))
        assertTrue(apply(pid, Wird.FAR, page = 100))
        assertTrue(c.repo.wirdContext(pid).positions.getValue(Wird.READING).overridden)
        for (w in listOf(Wird.READING, Wird.NEAR, Wird.FAR)) assertTrue(c.repo.applyWirdStart(c.repo.restoreWird(pid, w)))
        assertEquals(derived, c.repo.wirdContext(pid).positions)
        assertFalse(c.repo.hasWirdOverrides(c.repo.profile(pid)!!))
    }

    // 16
    @Test fun globalStartingPointKeepsOrResetsOverrides() = runBlocking {
        val pid = newProfile()
        assertTrue(apply(pid, Wird.READING, hizb = 13))
        assertTrue(c.repo.hasWirdOverrides(c.repo.profile(pid)!!))
        c.repo.setStartingPoint(pid, 50, resetOverrides = false)
        assertEquals(121, pages(pid, TaskType.READING).first())
        c.repo.setStartingPoint(pid, 60, resetOverrides = true)
        assertFalse(c.repo.hasWirdOverrides(c.repo.profile(pid)!!))
        assertEquals(1, pages(pid, TaskType.READING).first())
    }

    // 18
    @Test fun startingPointsPersist() = runBlocking {
        val pid = newProfile()
        c.repo.setStartingPoint(pid, 200)
        assertTrue(apply(pid, Wird.READING, hizb = 13))
        assertTrue(apply(pid, Wird.PREP, page = 205))
        // Read back from the database, as after reopening the app.
        val fresh = c.db.profiles().get(pid)!!
        assertEquals(12, fresh.readingShift)
        assertEquals(4, fresh.prepOffset)
        assertEquals(205, c.repo.wirdContext(pid).positions.getValue(Wird.PREP).page)
        assertNull(c.repo.previewWirdStart(pid, Wird.PREP, page = 205).error)
    }
}
