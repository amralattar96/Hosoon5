package com.alhusun.khamsa.domain

import kotlin.random.Random

/**
 * Compares a recitation (speech-recognition text or typed text) with the Uthmani text of the Quran.
 *
 * Both sides are reduced to a consonantal skeleton so that differences between Uthmani and standard
 * spelling (ٱلصَّلَوٰةَ / الصلاة, ٱلۡعَٰلَمِينَ / العالمين) and missing diacritics do not count as mistakes.
 */
object RecitationMatcher {
    enum class Status { CORRECT, MISSED, WRONG }

    data class WordResult(val word: String, val status: Status, val heard: String? = null)

    data class Result(val words: List<WordResult>, val extra: List<String>) {
        val correct: Int get() = words.count { it.status == Status.CORRECT }
        val score: Int get() = if (words.isEmpty()) 0 else correct * 100 / words.size
        val mistakes: List<WordResult> get() = words.filter { it.status != Status.CORRECT }
    }

    /** Letters that vary between Uthmani and standard spelling, or carry no consonant: removed. */
    private val dropped = setOf('ا', 'ٱ', 'أ', 'إ', 'آ', 'ء', 'ـ', 'ٰ')

    fun skeleton(word: String): String {
        val sb = StringBuilder()
        for (ch in word) {
            when {
                ch in 'ً'..'ٟ' -> {}          // harakat, shadda, sukun, maddah, hamza marks
                ch == 'ٰ' -> {}                    // dagger alef
                ch in 'ۖ'..'ۭ' -> {}          // Uthmani small marks (incl. small waw/yeh, sukun ۡ)
                ch in '٠'..'٩' -> {}          // ayah numbers
                ch in dropped -> {}
                ch == 'ى' || ch == 'ئ' -> sb.append('ي')
                ch == 'ؤ' -> sb.append('و')
                ch == 'ة' -> sb.append('ه')
                ch.isLetter() -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun words(text: String): List<String> = text.split(Regex("\\s+")).filter { skeleton(it).isNotEmpty() }

    private fun distance(a: String, b: String): Int {
        val dp = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var prev = dp[0]; dp[0] = i
            for (j in 1..b.length) {
                val tmp = dp[j]
                dp[j] = minOf(dp[j] + 1, dp[j - 1] + 1, prev + if (a[i - 1] == b[j - 1]) 0 else 1)
                prev = tmp
            }
        }
        return dp[b.length]
    }

    /** Same word allowing small spelling differences (one letter per four). */
    fun same(expected: String, heard: String): Boolean {
        val a = skeleton(expected)
        val b = skeleton(heard)
        if (a.isEmpty() || b.isEmpty()) return a == b
        if (a == b) return true
        // Speech engines often attach particles: و / ف / ب / ل joined or separated.
        if (a.length > 2 && (b == a.drop(1) || a == b.drop(1))) return true
        return distance(a, b) <= maxOf(1, a.length / 4)
    }

    /**
     * Word alignment (longest common subsequence with fuzzy equality). Expected words that are not
     * matched are MISSED, or WRONG when a different word was heard in their place.
     */
    fun compare(expectedText: String, heardText: String): Result {
        val exp = words(expectedText)
        val got = words(heardText)
        val n = exp.size
        val m = got.size
        val lcs = Array(n + 1) { IntArray(m + 1) }
        for (i in n - 1 downTo 0) for (j in m - 1 downTo 0) {
            lcs[i][j] = if (same(exp[i], got[j])) lcs[i + 1][j + 1] + 1 else maxOf(lcs[i + 1][j], lcs[i][j + 1])
        }
        val out = ArrayList<WordResult>()
        val extra = ArrayList<String>()
        var i = 0; var j = 0
        while (i < n) {
            when {
                j < m && same(exp[i], got[j]) -> { out += WordResult(exp[i], Status.CORRECT, got[j]); i++; j++ }
                // A different word said in this word's place (substitution keeps all later matches).
                j < m && lcs[i + 1][j + 1] == lcs[i][j] -> { out += WordResult(exp[i], Status.WRONG, got[j]); i++; j++ }
                // An extra word that is not in the verse.
                j < m && lcs[i][j + 1] >= lcs[i + 1][j] -> { extra += got[j]; j++ }
                else -> { out += WordResult(exp[i], Status.MISSED); i++ }
            }
        }
        while (j < m) { extra += got[j]; j++ }
        return Result(out, extra)
    }
}

/** Builds random-test questions from the student's memorized pages only. */
object TestBuilder {
    data class AyahRef(val sura: Int, val ayah: Int, val page: Int, val text: String)

    /** Multiple choice: which verse comes next after [prompt]? */
    data class NextVerseQuestion(val prompt: AyahRef, val options: List<AyahRef>, val answer: Int)

    /**
     * @param ayahs all ayahs on memorized pages, in Mushaf order.
     * @param isNext returns the ayah that follows a given ayah in the Mushaf (null at the end of a surah).
     */
    fun nextVerse(ayahs: List<AyahRef>, rnd: Random, isNext: (AyahRef) -> AyahRef?): NextVerseQuestion? {
        val candidates = ayahs.filter { a -> isNext(a)?.let { n -> ayahs.any { it.sura == n.sura && it.ayah == n.ayah } } == true }
        if (candidates.isEmpty() || ayahs.size < 4) return null
        val prompt = candidates.random(rnd)
        val correct = isNext(prompt)!!
        // Distractors: other memorized verses, preferring the same page and surah so the choice is not trivial.
        val pool = ayahs.filter { !(it.sura == correct.sura && it.ayah == correct.ayah) && !(it.sura == prompt.sura && it.ayah == prompt.ayah) }
        val near = pool.filter { it.page == prompt.page || it.sura == prompt.sura }.shuffled(rnd)
        val far = (pool - near.toSet()).shuffled(rnd)
        val distractors = (near + far).distinctBy { it.text }.filter { it.text != correct.text }.take(3)
        if (distractors.size < 3) return null
        val options = (distractors + correct).shuffled(rnd)
        return NextVerseQuestion(prompt, options, options.indexOf(correct))
    }

    /** Splits a verse for "complete the verse": the shown beginning and the hidden rest. */
    fun split(text: String, rnd: Random): Pair<String, String> {
        val w = RecitationMatcher.words(text)
        if (w.size <= 2) return w.take(1).joinToString(" ") to w.drop(1).joinToString(" ")
        val shown = (w.size * (30 + rnd.nextInt(20)) / 100).coerceIn(1, w.size - 1)
        return w.take(shown).joinToString(" ") to w.drop(shown).joinToString(" ")
    }
}
