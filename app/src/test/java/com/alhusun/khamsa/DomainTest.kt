package com.alhusun.khamsa

import com.alhusun.khamsa.audio.Reciters
import com.alhusun.khamsa.domain.Badges
import com.alhusun.khamsa.domain.Levels
import com.alhusun.khamsa.domain.PrayerMethod
import com.alhusun.khamsa.domain.PrayerTimes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs

class DomainTest {
    private fun hm(h: Int, m: Int) = h * 60 + m
    private fun assertNear(expected: Int, actual: Int, tolerance: Int = 6) =
        assertTrue("expected ~${expected / 60}:${expected % 60} got ${actual / 60}:${actual % 60}", abs(expected - actual) <= tolerance)

    @Test fun cairoPrayerTimes() {
        // Cairo, 29 Nov 2026, Egyptian General Authority of Survey (published times ≈ 4:57, 6:26, 11:43, 14:34, 16:59, 18:18).
        val t = PrayerTimes.compute(LocalDate.of(2026, 11, 29), 30.0444, 31.2357, PrayerMethod.EGYPT, zone = ZoneId.of("Africa/Cairo"))
        assertNotNull(t)
        t!!
        assertNear(hm(4, 57), t[0]); assertNear(hm(6, 26), t[1]); assertNear(hm(11, 43), t[2])
        assertNear(hm(14, 34), t[3]); assertNear(hm(16, 59), t[4]); assertNear(hm(18, 18), t[5])
    }

    @Test fun makkahUmmAlQuraIshaIs90MinutesAfterMaghrib() {
        val t = PrayerTimes.compute(LocalDate.of(2026, 11, 29), 21.4225, 39.8262, PrayerMethod.UMM_AL_QURA, zone = ZoneId.of("Asia/Riyadh"))!!
        assertNear(hm(12, 14), t[2])
        assertNear(hm(17, 38), t[4])
        assertEquals(90, t[5] - t[4])
        assertTrue(t[0] < t[1] && t[1] < t[2] && t[2] < t[3] && t[3] < t[4])
    }

    @Test fun reciterUrlsUseEveryAyahLayout() {
        assertEquals("Minshawy_Murattal_128kbps", Reciters.DEFAULT)
        assertEquals("https://everyayah.com/data/Minshawy_Murattal_128kbps/002255.mp3", Reciters.remoteUrl(Reciters.DEFAULT, 2, 255))
        assertEquals("https://everyayah.com/data/Husary_128kbps/114006.mp3", Reciters.remoteUrl("Husary_128kbps", 114, 6))
        assertEquals("محمد صديق المنشاوي", Reciters.list.first().name)
    }

    @Test fun thirtyDistinctJuzBadgesAndMilestones() {
        assertEquals(30, Badges.juzBadges.size)
        assertEquals(30, Badges.juzBadges.map { it.title }.toSet().size)
        assertEquals(30, Badges.juzBadges.map { it.design }.toSet().size)
        assertTrue(listOf("m5", "m15", "m30").all { Badges.byId(it) != null })
    }

    @Test fun levelsGoFromBeginnerToMutqin() {
        assertEquals("مبتدئ", Levels.of(0).name)
        assertEquals("متقن", Levels.list.last().name)
        // Finishing the Quran with a steady plan reaches the top level (602 pages, ~36k reviewed pages, 600 days).
        assertEquals("متقن", Levels.of(Levels.points(602, 2, 36_000, 600, 0)).name)
        // Points do not depend on speed: same pages and reviews, fewer days → not more points.
        assertTrue(Levels.points(100, 0, 5000, 50, 0) <= Levels.points(100, 0, 5000, 100, 0))
    }
}

/** Free amounts typed in «تعديل الأوراد». */
class AmountInputTest {
    @org.junit.Test fun parsesArabicAndLatinDigitsAndHalves() {
        val f = { t: String, r: IntRange, h: Boolean -> com.alhusun.khamsa.ui.screens.amountOf(t, r, h) }
        org.junit.Assert.assertEquals(25, f("٢٥", 1..100, false))
        org.junit.Assert.assertEquals(25, f(" 25 ", 1..100, false))
        org.junit.Assert.assertEquals(null, f("2.5", 1..100, false))
        org.junit.Assert.assertEquals(null, f("500", 1..100, false))
        org.junit.Assert.assertEquals(null, f("", 1..100, false))
        org.junit.Assert.assertEquals(null, f("abc", 1..100, false))
        org.junit.Assert.assertEquals(3, f("1.5", 1..40, true))
        org.junit.Assert.assertEquals(3, f("١٫٥", 1..40, true))
        org.junit.Assert.assertEquals(1, f("0,5", 1..40, true))
        org.junit.Assert.assertEquals(null, f("1.25", 1..40, true))
        org.junit.Assert.assertEquals("١٫٥", com.alhusun.khamsa.ui.screens.formatAmount(3, true))
        org.junit.Assert.assertEquals("٢", com.alhusun.khamsa.ui.screens.formatAmount(4, true))
    }
}
