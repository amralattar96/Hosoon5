package com.alhusun.khamsa

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.alhusun.khamsa.data.ProfileEntity
import com.alhusun.khamsa.data.Rating
import com.alhusun.khamsa.data.Source
import com.alhusun.khamsa.data.TestSessionEntity
import com.alhusun.khamsa.domain.MemoUnit
import com.alhusun.khamsa.domain.PageRange
import com.alhusun.khamsa.domain.PlanEngine
import com.alhusun.khamsa.domain.TaskType
import com.alhusun.khamsa.domain.pages
import com.alhusun.khamsa.notify.ReminderScheduler
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.DayOfWeek
import java.time.LocalDate

/** Acceptance tests of «نقطة البداية» (starting point). */
@RunWith(AndroidJUnit4::class)
@Config(application = TestHusunApp::class, sdk = [34])
class StartingPointTest {
    private lateinit var c: AppContainer

    @Before fun setUp() {
        c = ApplicationProvider.getApplicationContext<Application>().container
        runBlocking { c.db.reset().all() }
    }

    private suspend fun newProfile(daysAgo: Long = 0): Long = c.repo.createProfile(
        ProfileEntity(name = "عبد الله", startDate = LocalDate.now().minusDays(daysAgo).toEpochDay()),
        priorPages = emptySet(), basePages = setOf(1, 2), times = ReminderScheduler.defaultTimes(),
    )

    private suspend fun memorizeDays(pid: Long, days: Int) {
        val p = c.repo.profile(pid)!!
        for (i in 0 until days) {
            val tasks = c.repo.ensureDay(pid, LocalDate.ofEpochDay(p.startDate + i))
            tasks.filter { it.type != TaskType.NEW_MEMO.id }.forEach { c.repo.completeTask(it.id) }
            c.repo.completeTask(tasks.first { it.type == TaskType.NEW_MEMO.id }.id, Rating.MASTERED)
        }
    }

    // 1
    @Test fun freshInstallStartsAtPage3AndShowsTheCard() = runBlocking {
        val pid = c.repo.ensureDefaultProfile()
        val tasks = c.repo.ensureDay(pid)
        assertEquals("3:0", tasks.first { it.type == TaskType.NEW_MEMO.id }.units)
        assertTrue(c.repo.planStartsFromScratch(pid))
        assertEquals(0, c.repo.stats(pid).memorizedPages)
        // The card is dismissible (per student).
        assertFalse(c.prefs.startPointCardDismissed(pid))
        c.prefs.dismissStartPointCard(pid)
        assertTrue(c.prefs.startPointCardDismissed(pid))
        // After a starting point is set it no longer applies.
        c.repo.setStartingPoint(pid, 10)
        assertFalse(c.repo.planStartsFromScratch(pid))
    }

    // 2
    @Test fun startingPointAtPage100RebuildsTheFiveFortresses() = runBlocking {
        val pid = newProfile()
        c.repo.ensureDay(pid)
        c.repo.setStartingPoint(pid, 100)
        val s = c.repo.stats(pid)
        assertEquals(98, s.memorizedPages)
        val tasks = c.repo.ensureDay(pid)
        assertEquals(101, MemoUnit.decodeAll(tasks.first { it.type == TaskType.NEW_MEMO.id }.units).first().page)
        assertEquals((81..100).toList(), PageRange.decodeAll(tasks.first { it.type == TaskType.NEAR_REVIEW.id }.ranges).pages())
        assertEquals(102, MemoUnit.decodeAll(tasks.first { it.type == TaskType.NIGHTLY_PREP.id }.units).first().page)
        assertEquals(101, MemoUnit.decodeAll(tasks.first { it.type == TaskType.PRE_PREP.id }.units).first().page)

        // Far review covers 3..80 over the weekday tubes.
        val p = c.repo.profile(pid)!!
        val state = c.repo.memoState(p)
        val far = (0 until 7).mapNotNull { d ->
            PlanEngine.farReview(LocalDate.now().with(java.time.temporal.TemporalAdjusters.next(DayOfWeek.of(p.firstTubeDay))).plusDays(d.toLong()), state, c.repo.config(p))
        }
        assertEquals((3..80).toList(), far.flatMap { it.second }.sorted())
        assertEquals(listOf(0, 1), far.map { it.first })
        // Pages before the app are flagged as such and counted.
        val rows = c.db.memorized().all(pid)
        assertTrue(rows.filter { it.page in 3..100 }.all { it.source == Source.PRIOR })
        assertEquals(1, c.db.activityLog().all(pid).size)
    }

    // 3
    @Test fun startingPointBySuraAndAyahMatchesTheMadinahMushaf() = runBlocking {
        val pid = newProfile()
        val q = c.quran()
        val page = q.pageOf(18, 1)
        assertEquals(293, page) // Al-Kahf starts on page 293 of the Madinah Mushaf
        val preview = c.repo.previewStartingPoint(pid, page)
        assertEquals(293, preview.page)
        assertEquals(291, preview.memorizedCount)
        assertEquals(294, preview.nextPage)
        assertEquals(15, preview.juz)
        // Preview changes with the chosen point, before anything is saved.
        val other = c.repo.previewStartingPoint(pid, 100)
        assertNotEquals(preview.expectedFinish, other.expectedFinish)
        assertTrue(c.repo.planStartsFromScratch(pid))
        val msg = com.alhusun.khamsa.ui.screens.startPointMessage(q, page, 18, 1)
        assertEquals("انت واقف عند صفحة ٢٩٣ — سورة الكهف، آية ١", msg)
    }

    // 4
    @Test fun startingPointAt604IsReviewOnly() = runBlocking {
        val pid = newProfile()
        val preview = c.repo.previewStartingPoint(pid, 604)
        assertNull(preview.nextPage)
        assertEquals(LocalDate.now(), preview.expectedFinish)
        c.repo.setStartingPoint(pid, 604)
        val tasks = c.repo.ensureDay(pid)
        assertTrue(tasks.none { it.type == TaskType.NEW_MEMO.id })
        assertTrue(tasks.any { it.type == TaskType.NEAR_REVIEW.id })
        assertTrue(tasks.any { it.type == TaskType.READING.id })
        val s = c.repo.stats(pid)
        assertEquals(LocalDate.now(), s.expectedFinish)
        assertEquals(602, s.memorizedPages)
        assertTrue(c.repo.memoState(c.repo.profile(pid)!!).finished)
    }

    // 5
    @Test fun movingThePointBackwardWarnsAndKeepsHistory() = runBlocking {
        val pid = newProfile(daysAgo = 8)
        memorizeDays(pid, 8) // pages 3..10 memorized in the app, an 8-day streak
        c.repo.saveTestSession(TestSessionEntity(profileId = pid, date = LocalDate.now().toEpochDay(), mode = 1, score = 90, questions = 10, correct = 9, mistakes = "", weakPages = ""), setOf(5))
        c.repo.recordTest(pid, 2, 5, 5, true)
        val streakBefore = c.repo.streaks(pid)
        c.repo.setStartingPoint(pid, 100)
        assertEquals(98, c.repo.stats(pid).memorizedPages)
        // In-app pages keep their source and rating.
        assertEquals(Source.NEW, c.db.memorized().get(pid, 4)!!.source)
        assertEquals(Rating.WEAK, c.db.memorized().get(pid, 5)!!.rating)

        val preview = c.repo.previewStartingPoint(pid, 50)
        assertEquals(50, preview.unmarkCount)
        val r = c.repo.setStartingPoint(pid, 50)
        assertEquals(50, r.unmarked)
        assertEquals(48, c.repo.stats(pid).memorizedPages)
        assertEquals(streakBefore, c.repo.streaks(pid))
        assertEquals(1, c.repo.observeTestSessions(pid).first().size)
        assertEquals(1, c.db.tests().all(pid).size)
        assertEquals(8, c.db.tasks().all(pid).count { it.type == TaskType.NEW_MEMO.id && it.status == com.alhusun.khamsa.data.TaskStatus.DONE })
        val log = c.db.activityLog().all(pid)
        assertEquals(2, log.size)
        assertTrue(log.last().message.contains("٥٠ صفحة"))
        assertEquals(51, MemoUnit.decodeAll(c.repo.ensureDay(pid).first { it.type == TaskType.NEW_MEMO.id }.units).first().page)
    }

    // 6
    @Test fun juzBadgesAreAwardedOnceForTheStartingPoint() = runBlocking {
        val pid = newProfile()
        val q = c.quran()
        val end3 = q.juzEndPage(3)
        val preview = c.repo.previewStartingPoint(pid, end3)
        assertEquals(listOf(1, 2, 3), preview.newJuz)
        val r = c.repo.setStartingPoint(pid, end3)
        assertEquals(listOf("juz_1", "juz_2", "juz_3"), r.awarded.map { it.id })
        // Awarded silently: no separate congratulation per juz.
        assertTrue(c.db.badges().all(pid).all { it.seen })
        assertEquals(emptyList<String>(), c.repo.setStartingPoint(pid, end3).awarded.map { it.id })
        assertEquals(3, c.db.badges().all(pid).count { it.badgeId.startsWith("juz_") })
    }

    // 7
    @Test fun randomTestDrawsFromMemorizedPagesIncludingPriorOnes() = runBlocking {
        val pid = newProfile()
        c.repo.setStartingPoint(pid, 30)
        val pages = c.repo.observeMemorized(pid).first().map { it.page }.toSet()
        assertEquals((1..30).toSet(), pages)
        // Mistakes on prior pages go to the weak list; pages never memorized do not.
        val added = c.repo.saveTestSession(TestSessionEntity(profileId = pid, date = 0, mode = 1, score = 50, questions = 2, correct = 1, mistakes = "", weakPages = ""), setOf(20, 200))
        assertEquals(listOf(20), added)
        assertTrue(c.repo.observeWeak(pid).first().any { it.page == 20 && it.source == Source.PRIOR })
    }

    // 8
    @Test fun changingPortionsRecomputesTheFinishDateFromTheStartingPoint() = runBlocking {
        val pid = newProfile()
        c.repo.setStartingPoint(pid, 300)
        val p = c.repo.profile(pid)!!
        val (todayPlan, onea) = c.repo.previewPortions(p)
        assertEquals(301, todayPlan.first { it.type == TaskType.NEW_MEMO }.units.first().page)
        val (_, twoPages) = c.repo.previewPortions(p.copy(halfPagesPerDay = 4))
        assertTrue(twoPages!!.isBefore(onea))
        c.repo.updateProfile(p.copy(halfPagesPerDay = 4))
        val s = c.repo.stats(pid)
        assertEquals(twoPages, s.expectedFinish)
        assertEquals(listOf(301, 302), MemoUnit.decodeAll(c.repo.ensureDay(pid).first { it.type == TaskType.NEW_MEMO.id }.units).map { it.page })
        // Expected finish: 304 pages left at 2 pages a day → 152 days.
        assertEquals(LocalDate.now().plusDays(151), s.expectedFinish)
    }
}
