package com.alhusun.khamsa

import com.alhusun.khamsa.domain.MemoState
import com.alhusun.khamsa.domain.MemoUnit
import com.alhusun.khamsa.domain.PageRange
import com.alhusun.khamsa.domain.PlanConfig
import com.alhusun.khamsa.domain.PlanEngine
import com.alhusun.khamsa.domain.TaskType
import com.alhusun.khamsa.domain.pages
import com.alhusun.khamsa.quran.QuranData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate

class PlanEngineTest {

    private val quran: QuranData by lazy {
        val dir = File("src/main/assets/quran")
        QuranData.load(File(dir, "suras.tsv").inputStream(), File(dir, "ayat.tsv").inputStream(), File(dir, "layout_v2.tsv").inputStream())
    }
    private val cfg = PlanConfig()
    private val juz = { j: Int -> quran.juzPages(j) }
    private val hizb = { h: Int -> quran.hizbPages(h) }

    /** A new user who starts at page 3 (pages 1–2, Al-Fatiha and the opening of Al-Baqarah, are already known). */
    private fun newUserState() = MemoState(
        reviewOrder = emptyList(),
        remaining = PlanEngine.memorizationSequence(3, setOf(1, 2)),
    )

    // Day 1 is a Monday so that day 27 of the plan falls on Saturday, the first tube day, as in the book's example.
    private val day1: LocalDate = LocalDate.of(2026, 11, 30)

    private val projection by lazy { PlanEngine.project(day1, newUserState(), cfg, juz, hizb) }
    private fun day(n: Int) = projection[n - 1]

    @Test fun day1_plan() {
        val d = day(1)
        assertEquals(DayOfWeek.MONDAY, d.date.dayOfWeek)
        assertEquals(listOf(MemoUnit(3, 0)), d.task(TaskType.NEW_MEMO)!!.units)
        assertEquals(listOf(PageRange(3, 3)), d.task(TaskType.PRE_PREP)!!.ranges)
        assertEquals(listOf(PageRange(4, 4)), d.task(TaskType.NIGHTLY_PREP)!!.ranges)
        // Nothing memorized before day 1: no near or far review yet. Near review starts with 1 page on day 2.
        assertNull(d.task(TaskType.NEAR_REVIEW))
        assertNull(d.task(TaskType.FAR_REVIEW))
        assertEquals(listOf(PageRange(3, 3)), day(2).task(TaskType.NEAR_REVIEW)!!.ranges)
        // Fortress 1: two juz of reading (juz 1–2) and one hizb of listening.
        assertEquals(listOf(PageRange(1, 41)), d.task(TaskType.READING)!!.ranges)
        assertEquals(30, d.task(TaskType.READING)!!.minutes)
        assertEquals(1, d.task(TaskType.LISTENING)!!.extra)
        // Weekly preparation on Monday: this week (Mon–Fri) memorizes pages 3–7, so next week's 7 pages are 8–14.
        assertEquals(listOf(PageRange(8, 14)), d.task(TaskType.WEEKLY_PREP)!!.ranges)
        // On Saturday (day 6) the new week starts at page 8, so next week is 15–21.
        assertEquals(listOf(PageRange(15, 21)), day(6).task(TaskType.WEEKLY_PREP)!!.ranges)
        assertEquals(15, d.task(TaskType.NEW_MEMO)!!.minutes)
        assertEquals(10, d.task(TaskType.WEEKLY_PREP)!!.minutes)
    }

    @Test fun day5_plan() {
        // Book: memorize the 5th page (Mushaf page 7) and review the 4 pages before it (3–6).
        val d = day(5)
        assertEquals(listOf(MemoUnit(7, 0)), d.task(TaskType.NEW_MEMO)!!.units)
        assertEquals(listOf(PageRange(3, 6)), d.task(TaskType.NEAR_REVIEW)!!.ranges)
        assertEquals(4, d.task(TaskType.NEAR_REVIEW)!!.minutes)
        assertEquals(listOf(PageRange(8, 8)), d.task(TaskType.NIGHTLY_PREP)!!.ranges)
        assertNull(d.task(TaskType.FAR_REVIEW))
    }

    @Test fun day21_plan() {
        // Book: near review = the 20 pages adjacent to the new page, pages 3–22 (20 minutes); far review 0 minutes.
        val d = day(21)
        assertEquals(listOf(MemoUnit(23, 0)), d.task(TaskType.NEW_MEMO)!!.units)
        assertEquals(listOf(PageRange(3, 22)), d.task(TaskType.NEAR_REVIEW)!!.ranges)
        assertEquals(20, d.task(TaskType.NEAR_REVIEW)!!.minutes)
        assertNull(d.task(TaskType.FAR_REVIEW))
    }

    @Test fun day27_plan() {
        // Book: far review 6 pages, pages 3–8; near review 9–28; new page 29.
        val d = day(27)
        assertEquals(DayOfWeek.SATURDAY, d.date.dayOfWeek)
        assertEquals(listOf(MemoUnit(29, 0)), d.task(TaskType.NEW_MEMO)!!.units)
        assertEquals(listOf(PageRange(9, 28)), d.task(TaskType.NEAR_REVIEW)!!.ranges)
        assertEquals(listOf(PageRange(3, 8)), d.task(TaskType.FAR_REVIEW)!!.ranges)
        assertEquals(6, d.task(TaskType.FAR_REVIEW)!!.minutes)
        // The day before (Friday) had 5 accumulated pages but it is not the tube day.
        assertNull(day(26).task(TaskType.FAR_REVIEW))
    }

    /** Plan for the day a student memorizes the [n]-th page (counting from page 3) on a given weekday, as in the book's examples. */
    private fun bookDay(n: Int, weekday: DayOfWeek): List<com.alhusun.khamsa.domain.PlannedTask> {
        var s = newUserState()
        for (p in 3 until 3 + n - 1) s = PlanEngine.applyMemorized(s, listOf(MemoUnit(p, 0)))
        val date = day1.with(java.time.temporal.TemporalAdjusters.nextOrSame(weekday))
        return PlanEngine.planFor(date, s, cfg, juz, hizb)
    }

    @Test fun bookExample4_saturday_page61() {
        // Book example 4: Saturday, memorized 60 pages, memorizing the 61st: far review 40 pages from p.3 to p.42 (40 min).
        val plan = bookDay(61, DayOfWeek.SATURDAY)
        val far = plan.first { it.type == TaskType.FAR_REVIEW }
        assertEquals(listOf(PageRange(3, 42)), far.ranges)
        assertEquals(40, far.minutes)
        assertEquals(listOf(PageRange(43, 62)), plan.first { it.type == TaskType.NEAR_REVIEW }.ranges)
    }

    @Test fun bookExample5_sunday_page62() {
        // Book example 5: Sunday, memorizing the 62nd: near p.44–63; only one page of Sunday's 40 has formed (p.43).
        val plan = bookDay(62, DayOfWeek.SUNDAY)
        assertEquals(listOf(PageRange(44, 63)), plan.first { it.type == TaskType.NEAR_REVIEW }.ranges)
        assertEquals(listOf(PageRange(43, 43)), plan.first { it.type == TaskType.FAR_REVIEW }.ranges)
        assertEquals(1, plan.first { it.type == TaskType.FAR_REVIEW }.minutes)
    }

    @Test fun bookExample6_sunday_page81() {
        // Book example 6: Sunday, memorizing the 81st: near p.63–82; Sunday's tube has 20 pages, p.43–62 (20 min).
        val plan = bookDay(81, DayOfWeek.SUNDAY)
        assertEquals(listOf(PageRange(63, 82)), plan.first { it.type == TaskType.NEAR_REVIEW }.ranges)
        assertEquals(listOf(PageRange(43, 62)), plan.first { it.type == TaskType.FAR_REVIEW }.ranges)
        // ...and the Saturday before reviewed its own 40 pages, p.3–42.
        assertEquals(listOf(PageRange(3, 42)), bookDay(80, DayOfWeek.SATURDAY).first { it.type == TaskType.FAR_REVIEW }.ranges)
    }

    @Test fun nearReviewGrowsTo20AndStays() {
        for (n in 2..21) assertEquals(n - 1, day(n).task(TaskType.NEAR_REVIEW)!!.ranges.pages().size.coerceAtMost(20))
        for (n in 21..600) assertEquals(20, day(n).task(TaskType.NEAR_REVIEW)!!.pageCount)
        // Near review is always the 20 pages right before the new page.
        val d = day(300)
        val newPage = d.newUnits.first().page
        assertEquals(((newPage - 20) until newPage).toList(), d.task(TaskType.NEAR_REVIEW)!!.ranges.pages())
    }

    @Test fun farReviewStartsOnlyAfter20PagesAndFollowsTubes() {
        // No far review while 20 pages or fewer are memorized.
        for (n in 1..21) assertNull("day $n", day(n).task(TaskType.FAR_REVIEW))
        // Tube 1 (Saturday): first review with >= 5 pages, then +7 per week until 40 pages (pages 3–42).
        val saturdays = projection.filter { it.task(TaskType.FAR_REVIEW)?.extra == 0 }
        val sizes = saturdays.map { it.task(TaskType.FAR_REVIEW)!!.pageCount }
        assertTrue(saturdays.all { it.date.dayOfWeek == DayOfWeek.SATURDAY })
        assertEquals(listOf(6, 13, 20, 27, 34, 40, 40), sizes.take(7))
        assertEquals(listOf(PageRange(3, 42)), saturdays[6].task(TaskType.FAR_REVIEW)!!.ranges)
        // Tube 2 starts on Sunday, only after tube 1 is full, with the pages after page 42.
        val firstSunday = projection.first { it.task(TaskType.FAR_REVIEW)?.extra == 1 }
        assertEquals(DayOfWeek.SUNDAY, firstSunday.date.dayOfWeek)
        val sundayRange = firstSunday.task(TaskType.FAR_REVIEW)!!.ranges.first()
        assertEquals(43, sundayRange.from)
        // When tube 2 starts, tube 1 already holds 40 pages.
        val satBefore = saturdays.last { it.date < firstSunday.date }
        assertEquals(40, satBefore.task(TaskType.FAR_REVIEW)!!.pageCount)
        // Tubes on weekdays Sat..Fri hold consecutive 40-page blocks.
        for (t in 0..6) {
            val dd = projection.last { it.task(TaskType.FAR_REVIEW)?.extra == t && it.dayNumber < 300 }
            assertEquals(DayOfWeek.SATURDAY.plus(t.toLong()), dd.date.dayOfWeek)
            assertEquals(3 + t * 40, dd.task(TaskType.FAR_REVIEW)!!.ranges.first().from)
        }
        // Once every weekday has its tube, far review is 40 pages (2 juz) every day.
        // Rotation starts only once all seven tubes exist and the pool exceeds 7 x 40 pages.
        val full = projection.first { d -> d.task(TaskType.FAR_REVIEW)?.extra == PlanEngine.ROTATION }
        val before = projection[full.dayNumber - 2]
        assertTrue(before.newUnits.first().page - 20 - 3 >= 280)
        val lastFriday = projection.last { it.task(TaskType.FAR_REVIEW)?.extra == 6 }
        assertTrue(lastFriday.task(TaskType.FAR_REVIEW)!!.pageCount >= 33)
        for (n in full.dayNumber..full.dayNumber + 60) {
            val f = day(n).task(TaskType.FAR_REVIEW)
            assertNotNull("day $n", f)
            assertEquals(40, f!!.pageCount)
        }
        // Every memorized page beyond the near window is reviewed at least once in a 2-week window, late in the plan.
        val late = projection.subList(560, 574)
        val reviewed = late.flatMap { it.task(TaskType.FAR_REVIEW)?.ranges?.pages() ?: emptyList() }.toSet()
        val pool = (3 until late.first().newUnits.first().page - 20).toSet()
        assertTrue("unreviewed: ${(pool - reviewed).size}", (pool - reviewed).size <= 40)
    }

    @Test fun scheduleCoversWholeQuranAndCompletionDate() {
        // 602 pages from page 3 at 1 page/day.
        assertEquals(602, projection.size)
        val memorized = projection.flatMap { it.newUnits.map { u -> u.page } }
        assertEquals((3..604).toList(), memorized)
        assertEquals(day1.plusDays(601), PlanEngine.expectedCompletion(projection))
        // With pages 1–2 known, all 604 pages are covered.
        assertEquals((1..604).toSet(), (memorized + listOf(1, 2)).toSet())
    }

    @Test fun paceChangesAdjustCompletion() {
        val two = PlanEngine.project(day1, newUserState(), cfg.copy(halfPagesPerDay = 4), juz, hizb)
        assertEquals(301, two.size)
        assertEquals(listOf(MemoUnit(3, 0), MemoUnit(4, 0)), two[0].newUnits)
        assertEquals(listOf(PageRange(13, 26)), two[0].task(TaskType.WEEKLY_PREP)!!.ranges)
        val half = PlanEngine.project(day1, newUserState(), cfg.copy(halfPagesPerDay = 1), juz, hizb)
        assertEquals(1204, half.size)
        assertEquals(listOf(MemoUnit(3, 1)), half[0].newUnits)
        assertEquals(listOf(MemoUnit(3, 2)), half[1].newUnits)
        assertEquals(listOf(PageRange(3, 3)), half[2].task(TaskType.NEAR_REVIEW)!!.ranges)
        assertNull(half[1].task(TaskType.NEAR_REVIEW))
    }

    @Test fun missedDaysDoNotLoseProgress() {
        // State after 10 memorized pages; plan on any later date continues at page 13.
        var s = newUserState()
        for (p in 3..12) s = PlanEngine.applyMemorized(s, listOf(MemoUnit(p, 0)))
        val later = PlanEngine.planFor(day1.plusDays(40), s, cfg, juz, hizb)
        assertEquals(listOf(MemoUnit(13, 0)), later.first { it.type == TaskType.NEW_MEMO }.units)
        assertEquals(listOf(PageRange(3, 12)), later.first { it.type == TaskType.NEAR_REVIEW }.ranges)
    }

    @Test fun weakPagesCreateExtraReview() {
        val s = newUserState().copy(reviewOrder = (3..30).toList(), remaining = (31..604).toList(), weakPages = listOf(12, 5))
        val plan = PlanEngine.planFor(day1, s, cfg, juz, hizb)
        val weak = plan.first { it.type == TaskType.WEAK_REVIEW }
        assertEquals(listOf(5, 12), weak.ranges.pages())
        val cleared = PlanEngine.planFor(day1, s.copy(weakPages = emptyList()), cfg, juz, hizb)
        assertFalse(cleared.any { it.type == TaskType.WEAK_REVIEW })
    }

    @Test fun quranDataIsComplete() {
        assertEquals(6236, quran.ayahs.size)
        assertEquals(114, quran.suras.size)
        for (p in 1..604) assertTrue(quran.pageAyahs(p).isNotEmpty())
        assertEquals(1..21, quran.juzPages(1))
        assertEquals(582..604, quran.juzPages(30))
        assertEquals(42..62, quran.juzPages(3))
        assertEquals(62, quran.juzStartPage(4))
        // Page 3 begins at Al-Baqarah 6 and ends at 16 in the Madinah Mushaf.
        assertEquals(2 to 6, quran.pageAyahs(3).first().let { it.sura to it.ayah })
        assertEquals(2 to 16, quran.pageAyahs(3).last().let { it.sura to it.ayah })
        // 15 lines per page except the first two.
        for (p in 3..604) assertEquals("page $p", 15, quran.pageLines(p).size)
        assertEquals(8, quran.pageLines(1).size)
        assertEquals(60, (1..60).count { quran.hizbAyahs(it).isNotEmpty() })
        val v1 = File("src/main/assets/quran").let { d ->
            QuranData.load(File(d, "suras.tsv").inputStream(), File(d, "ayat.tsv").inputStream(), File(d, "layout_v1.tsv").inputStream(), edition = 1)
        }
        for (p in 3..604) assertEquals("v1 page $p", 15, v1.pageLines(p).size)
    }

    @Test fun editedPortionsChangeThePlan() {
        // Fortress 1: 1 juz instead of 2 → juz 1 only (pages 1–21), 15 minutes; listening 2 hizb.
        val c2 = cfg.copy(readingHizbPerDay = 2, listeningHizbPerDay = 2, nearSize = 10, tubeSize = 20,
            nightlyPrepMinutes = 10, prePrepMinutes = 20, newMemoMinutes = 20, weeklyPrep = false)
        val proj = PlanEngine.project(day1, newUserState(), c2, juz, hizb)
        val d = proj[0]
        assertEquals(listOf(PageRange(1, 21)), d.task(TaskType.READING)!!.ranges)
        assertEquals(15, d.task(TaskType.READING)!!.minutes)
        assertEquals(40, d.task(TaskType.LISTENING)!!.minutes)
        assertEquals(10, d.task(TaskType.NIGHTLY_PREP)!!.minutes)
        assertEquals(20, d.task(TaskType.PRE_PREP)!!.minutes)
        assertEquals(20, d.task(TaskType.NEW_MEMO)!!.minutes)
        assertNull(d.task(TaskType.WEEKLY_PREP))
        // Fortress 4: 10 near pages; Fortress 3: 20-page tubes.
        assertEquals(10, proj[20].task(TaskType.NEAR_REVIEW)!!.pageCount)
        val sat = proj.first { it.task(TaskType.FAR_REVIEW)?.extra == 0 && it.task(TaskType.FAR_REVIEW)!!.pageCount == 20 }
        assertEquals(listOf(PageRange(3, 22)), sat.task(TaskType.FAR_REVIEW)!!.ranges)
        // Reading advances by the edited amount: juz 2 the next day.
        assertEquals(listOf(PageRange(22, 41)), proj[1].task(TaskType.READING)!!.ranges)
        // Fortress 5 pace 1.5 pages/day finishes sooner.
        assertEquals(402, PlanEngine.project(day1, newUserState(), cfg.copy(halfPagesPerDay = 3), juz, hizb).size)
    }

    @Test fun fortressTwoAmountsAreEditable() {
        // Default (book): weekly = next week's 7 pages, nightly = tomorrow's page, pre-prep = today's page.
        val base = PlanEngine.planFor(day1, newUserState(), cfg, juz, hizb)
        assertEquals(7, base.first { it.type == TaskType.WEEKLY_PREP }.pageCount)
        assertEquals(10, base.first { it.type == TaskType.WEEKLY_PREP }.minutes)
        assertEquals(listOf(4), base.first { it.type == TaskType.NIGHTLY_PREP }.units.map { it.page }.distinct())
        assertEquals(listOf(3), base.first { it.type == TaskType.PRE_PREP }.units.map { it.page }.distinct())
        // Typed amounts: weekly 10 pages in 25 minutes, nightly 2 pages, pre-prep 1.5 pages.
        val c2 = cfg.copy(weeklyPrepHalves = 20, weeklyPrepMinutes = 25, nightlyPrepHalves = 4, prePrepHalves = 3)
        val t = PlanEngine.planFor(day1, newUserState(), c2, juz, hizb)
        val weekly = t.first { it.type == TaskType.WEEKLY_PREP }
        assertEquals(10, weekly.pageCount)
        assertEquals(25, weekly.minutes)
        assertEquals(listOf(4, 5), t.first { it.type == TaskType.NIGHTLY_PREP }.units.map { it.page }.distinct())
        assertEquals(listOf(3, 4), t.first { it.type == TaskType.PRE_PREP }.units.map { it.page }.distinct())
        // Typed pages without typed minutes: minutes follow the pages.
        assertEquals(PlanEngine.weeklyPrepMinutes(14), PlanEngine.planFor(day1, newUserState(), cfg.copy(weeklyPrepHalves = 28), juz, hizb)
            .first { it.type == TaskType.WEEKLY_PREP }.minutes)
        // New memorization itself is unchanged.
        assertEquals(base.first { it.type == TaskType.NEW_MEMO }.units, t.first { it.type == TaskType.NEW_MEMO }.units)
    }
}
