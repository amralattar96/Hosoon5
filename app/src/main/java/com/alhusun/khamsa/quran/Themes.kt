package com.alhusun.khamsa.quran

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.text.Normalizer

/**
 * Thematic segmentation of the whole Quran used by «مصحف التفسير الموضوعي الملون» (assets/quran/themes.json).
 * Built from the QSAC corpus (CC BY 4.0) by tools/themes/build_themes.py; every verse belongs to exactly one segment.
 */
@Serializable
data class ThemeSegment(val from: Int, val to: Int, val titleAr: String) {
    fun contains(ayah: Int) = ayah in from..to
    val size: Int get() = to - from + 1
}

@Serializable
data class SurahThemes(val surah: Int, val segments: List<ThemeSegment>)

/** One segment with its place in the whole Quran: [ordinal] counts segments from the start of Al-Fatihah. */
data class Theme(val sura: Int, val segment: ThemeSegment, val ordinal: Int) {
    val from get() = segment.from
    val to get() = segment.to
    val title get() = segment.titleAr
    /** Colour slot (0..[ThemeData.PALETTE_SIZE]-1): consecutive segments, also across surahs, never share one. */
    val colorIndex get() = ordinal % ThemeData.PALETTE_SIZE
}

class ThemeData(val surahs: List<SurahThemes>) {
    private val all: List<Theme>
    private val bySura: Map<Int, List<Theme>>

    init {
        var n = 0
        all = surahs.flatMap { s -> s.segments.map { Theme(s.surah, it, n++) } }
        bySura = all.groupBy { it.sura }
    }

    val segmentCount get() = all.size

    fun ofSura(sura: Int): List<Theme> = bySura[sura].orEmpty()

    fun of(sura: Int, ayah: Int): Theme? = bySura[sura]?.firstOrNull { it.segment.contains(ayah) }

    /** Segments with at least one verse in [ayahs] (e.g. a page), in Mushaf order, each once. */
    fun intersecting(ayahs: List<AyahKey>): List<Theme> = ayahs.mapNotNull { of(it.sura, it.ayah) }.distinct()

    /** Theme titles matching [query]: Arabic, diacritics- and hamza/ta-marbuta-insensitive, partial match. */
    fun search(query: String): List<Theme> {
        val q = normalize(query)
        if (q.isBlank()) return emptyList()
        val words = q.split(' ').filter { it.isNotBlank() }
        return all.filter { t -> val n = normalize(t.title); words.all { it in n } }
    }

    companion object {
        const val PALETTE_SIZE = 8
        private val json = Json { ignoreUnknownKeys = true }

        fun load(input: InputStream): ThemeData =
            ThemeData(json.decodeFromString<List<SurahThemes>>(input.bufferedReader(Charsets.UTF_8).use { it.readText() }))

        /** Removes tashkeel and Quranic marks, unifies alef/hamza forms, ta marbuta and alef maqsura, drops tatweel. */
        fun normalize(s: String): String {
            val sb = StringBuilder()
            for (ch in Normalizer.normalize(s, Normalizer.Form.NFC)) {
                when {
                    ch in 'ً'..'ٟ' || ch == 'ٰ' || ch in 'ۖ'..'ۭ' || ch == 'ـ' -> {}
                    ch == 'أ' || ch == 'إ' || ch == 'آ' || ch == 'ٱ' -> sb.append('ا')
                    ch == 'ة' -> sb.append('ه')
                    ch == 'ى' -> sb.append('ي')
                    ch == 'ؤ' -> sb.append('و')
                    ch == 'ئ' -> sb.append('ي')
                    ch.isWhitespace() || ch == '—' || ch == '،' -> sb.append(' ')
                    else -> sb.append(ch)
                }
            }
            return sb.toString().replace(Regex(" +"), " ").trim()
        }
    }
}
