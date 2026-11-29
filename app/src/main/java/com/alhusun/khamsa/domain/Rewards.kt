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
    private val palette = listOf(
        Color(0xFF1B6B52) to Color(0xFFD4AF37), Color(0xFF0E4D64) to Color(0xFFE8C872), Color(0xFF6B2D5C) to Color(0xFFF0C987),
        Color(0xFF8C3B1F) to Color(0xFFF2D49B), Color(0xFF2E4A8B) to Color(0xFFC9D6FF), Color(0xFF3F6E2A) to Color(0xFFE9E3A6),
        Color(0xFF7A1F2B) to Color(0xFFE6B8A2), Color(0xFF1F5F73) to Color(0xFFA8E0D1), Color(0xFF4B3B7A) to Color(0xFFE2D4FF),
        Color(0xFF5A4A1A) to Color(0xFFF3DD8E),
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
        BadgeDef("m5", "همّة عالية", "أتممت حفظ خمسة أجزاء", BadgeDesign(8, Color(0xFF0B3D2E), Color(0xFFFFD86B), 3), milestone = true),
        BadgeDef("m15", "نصف القرآن", "أتممت حفظ خمسة عشر جزءًا — نصف القرآن الكريم", BadgeDesign(12, Color(0xFF14213D), Color(0xFFFCA311), 4), milestone = true),
        BadgeDef("m30", "حامل القرآن", "أتممت حفظ القرآن الكريم كاملًا", BadgeDesign(16, Color(0xFF3A0F0F), Color(0xFFFFE08A), 5), milestone = true),
        BadgeDef("s7", "أسبوع من الثبات", "سبعة أيام متتالية من الالتزام", BadgeDesign(6, Color(0xFF285E61), Color(0xFFB2F5EA), 1), milestone = true),
        BadgeDef("s40", "أربعون يومًا", "أربعون يومًا متتالية من الالتزام", BadgeDesign(10, Color(0xFF44337A), Color(0xFFE9D8FD), 2), milestone = true),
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
