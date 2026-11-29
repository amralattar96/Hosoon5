package com.alhusun.khamsa.quran

import java.io.BufferedReader
import java.io.InputStream

/**
 * The Madinah Mushaf (King Fahd Complex print, 604 pages, 15 lines per page) as bundled
 * in assets/quran. Text is the KFGQPC Hafs Uthmani script; page/line layout comes from the
 * Quran.com v2 layout data; surah metadata from Tanzil (CC-BY 3.0).
 */
data class Sura(val index: Int, val ayahCount: Int, val name: String, val revelation: String)

data class Ayah(
    val sura: Int,
    val ayah: Int,
    val page: Int,
    val juz: Int,
    /** rub' al-hizb number 1..240 */
    val rub: Int,
    val text: String,
) {
    val hizb: Int get() = (rub - 1) / 4 + 1
    val key: AyahKey get() = AyahKey(sura, ayah)
}

data class AyahKey(val sura: Int, val ayah: Int) : Comparable<AyahKey> {
    override fun compareTo(other: AyahKey): Int =
        if (sura != other.sura) sura.compareTo(other.sura) else ayah.compareTo(other.ayah)
}

/** A run of words on a single Mushaf line that belong to one ayah. The last word may be the ayah-end marker. */
data class LineSegment(val sura: Int, val ayah: Int, val words: List<String>, val endsAyah: Boolean)

sealed class MushafLine {
    abstract val lineNo: Int
    data class Words(override val lineNo: Int, val segments: List<LineSegment>) : MushafLine()
    data class SuraHeader(override val lineNo: Int, val sura: Int) : MushafLine()
    data class Basmala(override val lineNo: Int, val sura: Int) : MushafLine()
}

class QuranData private constructor(
    val suras: List<Sura>,
    val ayahs: List<Ayah>,
    private val layout: Array<List<MushafLine>>,
) {
    private val ayahIndex: Map<AyahKey, Int> = ayahs.withIndex().associate { it.value.key to it.index }
    /** index into [ayahs] of the first ayah on page p (1-based pages; index 0 unused) */
    private val pageFirst = IntArray(PAGES + 2)
    private val juzFirstPage = IntArray(32)
    private val juzLastPage = IntArray(32)
    private val hizbFirstAyah = IntArray(62)

    init {
        require(ayahs.size == 6236) { "Expected 6236 ayahs, got ${ayahs.size}" }
        require(suras.size == 114)
        java.util.Arrays.fill(pageFirst, -1)
        java.util.Arrays.fill(hizbFirstAyah, -1)
        ayahs.forEachIndexed { i, a ->
            if (pageFirst[a.page] == -1) pageFirst[a.page] = i
            if (juzFirstPage[a.juz] == 0) juzFirstPage[a.juz] = a.page
            juzLastPage[a.juz] = a.page
            if (hizbFirstAyah[a.hizb] == -1) hizbFirstAyah[a.hizb] = i
        }
        pageFirst[PAGES + 1] = ayahs.size
        juzFirstPage[31] = PAGES + 1
        hizbFirstAyah[61] = ayahs.size
        for (p in 1..PAGES) require(pageFirst[p] >= 0) { "page $p has no ayahs" }
    }

    fun sura(index: Int): Sura = suras[index - 1]
    fun ayah(sura: Int, ayah: Int): Ayah = ayahs[ayahIndex.getValue(AyahKey(sura, ayah))]
    fun ayahOrNull(sura: Int, ayah: Int): Ayah? = ayahIndex[AyahKey(sura, ayah)]?.let { ayahs[it] }
    fun indexOf(key: AyahKey): Int = ayahIndex.getValue(key)

    fun pageAyahs(page: Int): List<Ayah> = ayahs.subList(pageFirst[page], pageFirst[page + 1])
    fun pageLines(page: Int): List<MushafLine> = layout[page]
    fun pageOf(sura: Int, ayah: Int): Int = ayah(sura, ayah).page
    fun suraStartPage(sura: Int): Int = ayah(sura, 1).page

    /** Surahs that appear (fully or partially) on the page. */
    fun surasOnPage(page: Int): List<Int> = pageAyahs(page).map { it.sura }.distinct()
    fun juzOfPage(page: Int): Int = pageAyahs(page).first().juz
    fun hizbOfPage(page: Int): Int = pageAyahs(page).first().hizb

    fun juzStartPage(juz: Int): Int = juzFirstPage[juz]
    /** Last page that holds ayahs of this juz (pages 62, 121, 201 and 502 hold the end of one juz and the start of the next). */
    fun juzEndPage(juz: Int): Int = juzLastPage[juz]
    fun juzPages(juz: Int): IntRange = juzStartPage(juz)..juzEndPage(juz)

    fun hizbAyahs(hizb: Int): List<Ayah> = ayahs.subList(hizbFirstAyah[hizb], hizbFirstAyah[hizb + 1])
    fun hizbPages(hizb: Int): IntRange = hizbAyahs(hizb).first().page..hizbAyahs(hizb).last().page

    /** Ayahs of a page split in two halves at the ayah boundary nearest the middle line (used for a pace of half a page). */
    fun pageHalf(page: Int, half: Int): List<Ayah> {
        val list = pageAyahs(page)
        if (half == 0 || list.size == 1) return list
        val split = halfSplit(page)
        return if (half == 1) list.subList(0, split) else list.subList(split, list.size)
    }

    private fun halfSplit(page: Int): Int {
        val list = pageAyahs(page)
        // Line on which each ayah ends.
        val endLine = HashMap<AyahKey, Int>()
        for (line in layout[page]) if (line is MushafLine.Words) for (s in line.segments) endLine[AyahKey(s.sura, s.ayah)] = line.lineNo
        val mid = if (page <= 2) 5 else 8
        var best = 1
        var bestDist = Int.MAX_VALUE
        for (i in 1 until list.size) {
            val l = endLine[list[i - 1].key] ?: continue
            val d = kotlin.math.abs(l - mid)
            if (d < bestDist) { bestDist = d; best = i }
        }
        return best
    }

    fun pageLabel(page: Int): String {
        val s = surasOnPage(page)
        return "ص ${ar(page)} (${sura(s.first()).name})"
    }

    /** "من ص X (سورة) إلى ص Y (سورة)" style description of a contiguous page range. */
    fun rangeLabel(from: Int, to: Int): String {
        if (from == to) return "ص ${ar(from)} — سورة ${sura(surasOnPage(from).first()).name}"
        val a = sura(surasOnPage(from).first()).name
        val b = sura(surasOnPage(to).last()).name
        return if (a == b) "من ص ${ar(from)} إلى ص ${ar(to)} — سورة $a"
        else "من ص ${ar(from)} (سورة $a) إلى ص ${ar(to)} (سورة $b)"
    }

    companion object {
        const val PAGES = 604

        /** @param edition 2 = current King Fahd Complex print (default), 1 = 1405H print. */
        fun load(suras: InputStream, ayat: InputStream, layout: InputStream, edition: Int = 2): QuranData {
            val suraList = suras.bufferedReader(Charsets.UTF_8).useLines { seq ->
                seq.filter { it.isNotBlank() }.map { l ->
                    val p = l.split('|')
                    Sura(p[0].toInt(), p[1].toInt(), p[2], p[3])
                }.toList()
            }
            val ayahList = ArrayList<Ayah>(6236)
            ayat.bufferedReader(Charsets.UTF_8).useLines { seq ->
                seq.filter { it.isNotBlank() }.forEach { l ->
                    val p = l.split('|', limit = 7)
                    val page = if (edition == 1) p[3].toInt() else p[2].toInt()
                    ayahList += Ayah(p[0].toInt(), p[1].toInt(), page, p[4].toInt(), p[5].toInt(), p[6])
                }
            }
            val pages = Array<MutableList<MushafLine>>(PAGES + 2) { ArrayList(15) }
            layout.bufferedReader(Charsets.UTF_8).use { r: BufferedReader ->
                r.lineSequence().filter { it.isNotBlank() }.forEach { l ->
                    val p = l.split('|', limit = 4)
                    val page = p[0].toInt()
                    val lineNo = p[1].toInt()
                    pages[page] += when (p[2]) {
                        "H" -> MushafLine.SuraHeader(lineNo, p[3].toInt())
                        "B" -> MushafLine.Basmala(lineNo, p[3].toInt())
                        else -> MushafLine.Words(lineNo, p[3].split(';').map { seg ->
                            val parts = seg.split(':', limit = 3)
                            val words = parts[2].split(' ')
                            val last = words.last()
                            LineSegment(parts[0].toInt(), parts[1].toInt(), words, last.isNotEmpty() && last.all { c -> c in '٠'..'٩' })
                        })
                    }
                }
            }
            return QuranData(suraList, ayahList, Array(PAGES + 2) { pages[it] })
        }
    }
}

private val AR_DIGITS = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')

/** Arabic-Indic digits for display. */
fun ar(n: Number): String = n.toString().map { c -> if (c in '0'..'9') AR_DIGITS[c - '0'] else c }.joinToString("")
fun ar(s: String): String = s.map { c -> if (c in '0'..'9') AR_DIGITS[c - '0'] else c }.joinToString("")
