package com.alhusun.khamsa

import com.alhusun.khamsa.audio.AyahReciter
import com.alhusun.khamsa.audio.ReciterCatalog
import com.alhusun.khamsa.audio.SurahReciter
import com.alhusun.khamsa.quran.AyahKey
import com.alhusun.khamsa.quran.EditionTexts
import com.alhusun.khamsa.quran.MushafEdition
import com.alhusun.khamsa.quran.TajweedRules
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LibraryTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val assets = File("src/main/assets")

    @Test fun reciterCatalogsAreLargeAndComplete() {
        val ayah = json.decodeFromString<List<AyahReciter>>(File(assets, "reciters_everyayah.json").readText())
        assertTrue("per-ayah reciters: ${ayah.size}", ayah.size >= 60)
        assertTrue(ayah.any { it.id == "Minshawy_Murattal_128kbps" })
        assertTrue(ayah.all { it.ar.isNotBlank() && it.bitrate.isNotBlank() })
        val surah = json.decodeFromString<List<SurahReciter>>(File(assets, "reciters_mp3quran.json").readText())
        assertTrue("surah reciters: ${surah.size}", surah.size >= 200)
        val m = surah.flatMap { it.moshaf }
        assertTrue(m.all { it.server.startsWith("https://") && it.surahSet.isNotEmpty() && it.surahSet.all { s -> s in 1..114 } })
        assertTrue(m.any { it.surahSet.size == 114 })
        // Several riwayat, not only Hafs.
        assertTrue(m.map { it.name.substringBefore(" -") }.toSet().size >= 5)
        val first = m.first { 1 in it.surahSet }
        assertTrue(first.url(1).endsWith("/001.mp3"))
    }

    @Test fun apiCatalogParsing() {
        val api = """{"reciters":[{"id":7,"name":"قارئ","letter":"ق","moshaf":[{"id":70,"name":"ورش عن نافع - مرتل","server":"https://server.example/x/","surah_total":3,"moshaf_type":1,"surah_list":"1,2,3,114"}]}]}"""
        val r = ReciterCatalog.parseApi(api)
        assertEquals("1-3,114", r[0].moshaf[0].surahs)
        assertEquals(setOf(1, 2, 3, 114), r[0].moshaf[0].surahSet)
        assertEquals("https://server.example/x/114.mp3", r[0].moshaf[0].url(114))
    }

    @Test fun editionTextsCoverTheWholeQuran() {
        val tajweed = EditionTexts.loadTajweed(File(assets, "quran/tajweed.tsv").inputStream())
        val imlaei = EditionTexts.loadImlaei(File(assets, "quran/imlaei.tsv").inputStream())
        assertEquals(6236, tajweed.size)
        assertEquals(6236, imlaei.size)
        assertEquals("لحمد لله رب لعلمين", com.alhusun.khamsa.domain.RecitationMatcher.words(imlaei[AyahKey(1, 2)]!!).joinToString(" ") { com.alhusun.khamsa.domain.RecitationMatcher.skeleton(it) })
        val runs = tajweed[AyahKey(1, 2)]!!
        assertTrue(runs.any { it.rule != null })
        assertTrue(runs.all { it.rule == null || it.rule!! in TajweedRules.rules.indices })
        assertTrue(runs.joinToString("") { it.text }.contains("ٱلْحَمْدُ"))
        assertTrue(tajweed.values.flatten().none { '<' in it.text || '>' in it.text || '\u0001' in it.text })
        assertEquals(5, MushafEdition.entries.size)
        assertEquals("آيات مظللة حسب الموضوع مع مفتاح ألوان", MushafEdition.THEMATIC.subtitle)
    }

    @Test fun nestedTajweedMarkup() {
        val runs = EditionTexts.parseTajweed("أ\u0001Dب\u0001Hج\u0002د\u0002ه")
        assertEquals(listOf("أ" to null, "ب" to 3, "ج" to 7, "د" to 3, "ه" to null), runs.map { it.text to it.rule })
        assertNull(EditionTexts.parseTajweed("بلا").single().rule)
    }
}
