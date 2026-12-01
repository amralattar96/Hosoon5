package com.alhusun.khamsa

import com.alhusun.khamsa.domain.RecitationMatcher
import com.alhusun.khamsa.domain.RecitationMatcher.Status
import com.alhusun.khamsa.domain.TestBuilder
import com.alhusun.khamsa.quran.QuranData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class RecitationTest {
    private val quran: QuranData by lazy {
        val d = File("src/main/assets/quran")
        QuranData.load(File(d, "suras.tsv").inputStream(), File(d, "ayat.tsv").inputStream(), File(d, "layout_v2.tsv").inputStream())
    }

    @Test fun uthmaniAndStandardSpellingMatch() {
        val fatiha2 = quran.ayah(1, 2).text // ٱلۡحَمۡدُ لِلَّهِ رَبِّ ٱلۡعَٰلَمِينَ
        val r = RecitationMatcher.compare(fatiha2, "الحمد لله رب العالمين")
        assertEquals(100, r.score)
        val salah = quran.ayah(2, 3).text // ... وَيُقِيمُونَ ٱلصَّلَوٰةَ ...
        assertEquals(100, RecitationMatcher.compare(salah, "الذين يؤمنون بالغيب ويقيمون الصلاة ومما رزقناهم ينفقون").score)
    }

    @Test fun missedAndWrongWordsAreHighlighted() {
        val text = quran.ayah(1, 5).text // إِيَّاكَ نَعۡبُدُ وَإِيَّاكَ نَسۡتَعِينُ
        val missed = RecitationMatcher.compare(text, "اياك نعبد نستعين")
        assertEquals(listOf(Status.CORRECT, Status.CORRECT, Status.MISSED, Status.CORRECT), missed.words.map { it.status })
        assertEquals(75, missed.score)
        val wrong = RecitationMatcher.compare(text, "اياك نعبد واياك نستغفر")
        assertEquals(Status.WRONG, wrong.words[3].status)
        assertEquals("نستغفر", wrong.words[3].heard)
        val nothing = RecitationMatcher.compare(text, "")
        assertTrue(nothing.words.all { it.status == Status.MISSED })
    }

    @Test fun nextVerseQuestionUsesOnlyMemorizedPages() {
        val pages = (3..10).toSet()
        val refs = pages.sorted().flatMap { p -> quran.pageAyahs(p) }.map { TestBuilder.AyahRef(it.sura, it.ayah, it.page, it.text) }
        val next = { a: TestBuilder.AyahRef -> quran.ayahOrNull(a.sura, a.ayah + 1)?.let { TestBuilder.AyahRef(it.sura, it.ayah, it.page, it.text) } }
        repeat(30) { seed ->
            val q = TestBuilder.nextVerse(refs, Random(seed), next)
            assertNotNull(q); q!!
            assertEquals(4, q.options.size)
            assertTrue(q.options.all { it.page in pages })
            val ans = q.options[q.answer]
            assertEquals(q.prompt.sura to q.prompt.ayah + 1, ans.sura to ans.ayah)
        }
    }

    @Test fun completeTheVerseSplit() {
        val (shown, hidden) = TestBuilder.split(quran.ayah(2, 255).text, Random(1))
        assertTrue(shown.isNotBlank() && hidden.isNotBlank())
        assertEquals(RecitationMatcher.words(quran.ayah(2, 255).text).size, RecitationMatcher.words(shown).size + RecitationMatcher.words(hidden).size)
    }
}
