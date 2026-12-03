package com.alhusun.khamsa.domain

import androidx.compose.ui.graphics.Color

/** Design parameters for a badge medallion: [points] of the star, palette and inner ornament. */
data class BadgeDesign(val points: Int, val primary: Color, val secondary: Color, val ornament: Int)

data class BadgeDef(
    val id: String,
    val title: String,
    val subtitle: String,
    val design: BadgeDesign,
    /** juz number for juz badges, 0 otherwise */
    val juz: Int = 0,
    val milestone: Boolean = false,
)

object Badges {
    /** Juz medallions in the app palette only: greens with gold / light gold (no blue or magenta). */
    private val palette = listOf(
        Color(0xFF0D4834) to Color(0xFFC9A24A), Color(0xFF083423) to Color(0xFFE7C766), Color(0xFF1A5C44) to Color(0xFFC9A24A),
        Color(0xFF0D4834) to Color(0xFFE7C766), Color(0xFF123B2F) to Color(0xFFC9A24A), Color(0xFF0B3D2C) to Color(0xFFE7C766),
    )
    private val points = listOf(8, 12, 6, 10, 16)

    private val juzTitles = listOf(
        "وسام الهدى" to "الم — ذلك الكتاب لا ريب فيه هدى للمتقين",
        "وسام القبلة" to "سيقول السفهاء",
        "وسام آية الكرسي" to "تلك الرسل",
        "وسام البِرّ" to "لن تنالوا البر",
        "وسام الأمانة" to "والمحصنات",
        "وسام الوفاء" to "لا يحب الله الجهر بالسوء",
        "وسام الخشوع" to "وإذا سمعوا",
        "وسام البصائر" to "ولو أننا",
        "وسام الثبات" to "قال الملأ",
        "وسام الصدق" to "واعلموا",
        "وسام الرجاء" to "يعتذرون",
        "وسام الاستقامة" to "وما من دابة",
        "وسام الصبر الجميل" to "وما أبرئ نفسي",
        "وسام النِّعَم" to "ربما",
        "وسام الإسراء" to "سبحان الذي أسرى",
        "وسام الرحمة" to "قال ألم أقل لك",
        "وسام الأنبياء" to "اقترب للناس حسابهم",
        "وسام النور" to "قد أفلح المؤمنون",
        "وسام الفرقان" to "وقال الذين لا يرجون",
        "وسام القصص" to "أمن خلق",
        "وسام الحكمة" to "اتل ما أوحي إليك",
        "وسام الشكر" to "ومن يقنت",
        "وسام يس" to "وما لي",
        "وسام الأمل" to "فمن أظلم",
        "وسام الشورى" to "إليه يرد علم الساعة",
        "وسام الفتح" to "حم — الأحقاف",
        "وسام الرحمن" to "قال فما خطبكم",
        "وسام المجادلة" to "قد سمع الله",
        "وسام المُلك" to "تبارك الذي بيده الملك",
        "وسام النبأ" to "عمّ يتساءلون",
    )

    val juzBadges: List<BadgeDef> = juzTitles.mapIndexed { i, (t, s) ->
        val (p, q) = palette[i % palette.size]
        BadgeDef("juz_${i + 1}", t, "الجزء ${com.alhusun.khamsa.quran.ar(i + 1)}: $s", BadgeDesign(points[i % points.size], p, q, i / 10), juz = i + 1)
    }

    val milestones: List<BadgeDef> = listOf(
        BadgeDef("m5", "همّة عالية", "أتممت حفظ خمسة أجزاء", BadgeDesign(8, Color(0xFF0B3D2E), Color(0xFFE7C766), 3), milestone = true),
        BadgeDef("m15", "نصف القرآن", "أتممت حفظ خمسة عشر جزءًا — نصف القرآن الكريم", BadgeDesign(12, Color(0xFF083423), Color(0xFFC9A24A), 4), milestone = true),
        BadgeDef("m30", "حامل القرآن", "أتممت حفظ القرآن الكريم كاملًا", BadgeDesign(16, Color(0xFF0D4834), Color(0xFFE7C766), 5), milestone = true),
        BadgeDef("s7", "أسبوع من الثبات", "سبعة أيام متتالية من الالتزام", BadgeDesign(6, Color(0xFF1A5C44), Color(0xFFE7C766), 1), milestone = true),
        BadgeDef("s40", "أربعون يومًا", "أربعون يومًا متتالية من الالتزام", BadgeDesign(10, Color(0xFF123B2F), Color(0xFFC9A24A), 2), milestone = true),
    )

    val all = juzBadges + milestones
    fun byId(id: String) = all.firstOrNull { it.id == id }
}

data class Level(val name: String, val minPoints: Int)

object Levels {
    val list = listOf(
        Level("مبتدئ", 0),
        Level("مثابر", 200),
        Level("مجتهد", 800),
        Level("حافظ واعد", 2000),
        Level("متقدّم", 4500),
        Level("حافظ", 8000),
        Level("متقن", 13000),
    )

    fun of(points: Int): Level = list.last { points >= it.minPoints }
    fun next(points: Int): Level? = list.firstOrNull { it.minPoints > points }

    /**
     * Points reward steadiness, not speed: memorized pages, review work and consistent days.
     * 10 per page memorized with the plan, 5 per page memorized before, 1 per 5 pages reviewed,
     * 3 per committed day, 2 per correct random-test answer.
     */
    fun points(newPages: Int, priorPages: Int, reviewedPages: Int, committedDays: Int, correctTests: Int): Int =
        newPages * 10 + priorPages * 5 + reviewedPages / 5 + committedDays * 3 + correctTests * 2
}
