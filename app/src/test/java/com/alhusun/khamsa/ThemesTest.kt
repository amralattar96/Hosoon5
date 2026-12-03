package com.alhusun.khamsa

import com.alhusun.khamsa.quran.AyahKey
import com.alhusun.khamsa.quran.QuranData
import com.alhusun.khamsa.quran.ThemeData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** «مصحف التفسير الموضوعي الملون»: the bundled thematic segmentation (acceptance tests 1, 3, 4, 8 — data side). */
class ThemesTest {
    private val dir = File("src/main/assets/quran")
    private val themes = ThemeData.load(File(dir, "themes.json").inputStream())
    private val q = QuranData.load(File(dir, "suras.tsv").inputStream(), File(dir, "ayat.tsv").inputStream(), File(dir, "layout_v2.tsv").inputStream())

    @Test fun everyVerseIsCoveredExactlyOnceByContiguousTitledSegments() {
        assertEquals((1..114).toList(), themes.surahs.map { it.surah })
        var verses = 0
        for (s in themes.surahs) {
            var next = 1
            for (g in s.segments) {
                assertEquals("surah ${s.surah}: contiguous", next, g.from)
                assertTrue(g.to >= g.from)
                val words = g.titleAr.split(' ').count { w -> w.any { it in '؀'..'ۿ' } }
                assertTrue("${s.surah}:${g.from} title '${g.titleAr}'", words in 3..8)
                next = g.to + 1
                verses += g.size
            }
            assertEquals("surah ${s.surah} ends at its last verse", q.sura(s.surah).ayahCount, next - 1)
        }
        assertEquals(6236, verses)
        val lengths = themes.surahs.flatMap { it.segments }.map { it.size }
        println("Themes: segments=${lengths.size} avg=${"%.2f".format(lengths.average())} longest=${lengths.max()} shortest=${lengths.min()}")
    }

    @Test fun pageIntersectionAndColoursOfAlJathiyah() {
        // Surah Al-Jathiyah, pages 499–500 of the Madinah Mushaf.
        assertEquals(499, q.suraStartPage(45))
        val page = q.pageAyahs(499).map { AyahKey(it.sura, it.ayah) }
        val onPage = themes.intersecting(page)
        assertTrue(onPage.isNotEmpty())
        // Exactly the segments with a verse on the page, in order, each once.
        assertEquals(onPage.sortedBy { it.ordinal }, onPage)
        assertEquals(page.mapNotNull { themes.of(it.sura, it.ayah) }.toSet(), onPage.toSet())
        assertTrue(onPage.filter { it.sura == 45 }.first().from == 1)
    }

    @Test fun adjacentSegmentsNeverShareAColour() {
        val all = themes.surahs.flatMap { s -> themes.ofSura(s.surah) }
        all.zipWithNext().forEach { (a, b) -> assertNotEquals("${a.sura}:${a.from} / ${b.sura}:${b.from}", a.colorIndex, b.colorIndex) }
        // Al-Baqarah pages 2–5 in particular, and across the Al-Fatihah / Al-Baqarah boundary.
        val pages = (1..5).flatMap { p -> themes.intersecting(q.pageAyahs(p).map { AyahKey(it.sura, it.ayah) }) }.distinct()
        pages.zipWithNext().forEach { (a, b) -> assertNotEquals(a.colorIndex, b.colorIndex) }
    }

    @Test fun searchIsDiacriticsAndHamzaInsensitive() {
        val r = themes.search("وحدانية")
        assertTrue(r.isNotEmpty())
        assertTrue(r.all { "وحدانية" in it.title })
        assertEquals(r.map { it.ordinal }, themes.search("وحدانيه").map { it.ordinal })
        assertTrue(themes.search("أصحاب الكهف").any { it.sura == 18 && it.from == 9 })
        assertTrue(themes.search("اصحاب الكَهف").any { it.sura == 18 && it.from == 9 })
        assertEquals(emptyList<Any>(), themes.search("   "))
    }
}
