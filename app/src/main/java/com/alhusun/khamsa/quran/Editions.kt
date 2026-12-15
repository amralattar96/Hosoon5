package com.alhusun.khamsa.quran

import androidx.compose.ui.graphics.Color
import java.io.InputStream

/**
 * Mushaf editions offered in "المصاحف". All use the Madinah Mushaf page numbering (604 pages), so the
 * memorization plan is the same whichever edition is read.
 */
enum class MushafEdition(val id: Int, val title: String, val details: List<String>, val textOnly: Boolean, val subtitle: String? = null) {
    MADINAH(2, "مصحف المدينة النبوية (الطبعة الحديثة)", listOf(
        "الرسم العثماني برواية حفص عن عاصم", "٦٠٤ صفحات × ١٥ سطرًا كما في طبعة مجمع الملك فهد",
        "خط «KFGQPC Uthmanic Hafs» من مجمع الملك فهد", "المصدر: بيانات Quran.com المفتوحة",
    ), textOnly = false),
    MADINAH_1405(1, "مصحف المدينة النبوية (طبعة ١٤٠٥هـ)", listOf(
        "الرسم العثماني برواية حفص عن عاصم", "٦٠٤ صفحات × ١٥ سطرًا وفق الطبعة القديمة",
        "تختلف عن الطبعة الحديثة في بداية ١٩ صفحة في الأجزاء الأخيرة", "المصدر: Quran.com وTanzil",
    ), textOnly = false),
    TAJWEED(3, "مصحف التجويد الملوّن", listOf(
        "الرسم العثماني برواية حفص مع تلوين أحكام التجويد (الغنة والإخفاء والإدغام والقلقلة والمدود…)",
        "ترقيم صفحات مصحف المدينة (٦٠٤ صفحات)", "خط «Amiri Quran» (رخصة مفتوحة)", "المصدر: Tanzil / Quran.com",
    ), textOnly = true),
    IMLAEI(4, "المصحف بالرسم الإملائي", listOf(
        "الكتابة الإملائية الحديثة مع التشكيل — أسهل للمبتدئين والصغار",
        "ترقيم صفحات مصحف المدينة (٦٠٤ صفحات)", "المصدر: Quran.com",
    ), textOnly = true),
    THEMATIC(5, "مصحف التفسير الموضوعي الملون", listOf(
        "الرسم العثماني برواية حفص بخط مجمع الملك فهد، وترقيم صفحات مصحف المدينة (٦٠٤ صفحات)",
        "كل موضوع مظلل بلون هادئ، وتحت الصفحة مفتاح «التفسير الموضوعي» بعناوين المواضيع ونطاق آياتها",
        "فهرس مواضيع كل سورة وبحث في المواضيع",
        "التقسيم مبني على بيانات مفتوحة (QSAC، رخصة CC BY 4.0) — انظر «مصادر البيانات»",
    ), textOnly = true, subtitle = "آيات مظللة حسب الموضوع مع مفتاح ألوان");

    companion object { fun of(id: Int) = entries.firstOrNull { it.id == id } ?: MADINAH }
}

/** A run of verse text, coloured when it carries a tajweed rule. */
data class TajweedRun(val text: String, val rule: Int?)

object TajweedRules {
    /** Rule names (Arabic) and colours, in the order of the asset's rule letters A..Q. */
    val rules: List<Pair<String, Color>> = listOf(
        "همزة الوصل" to Color(0xFFAAAAAA), "حرف لا يُنطق" to Color(0xFFAAAAAA), "اللام الشمسية" to Color(0xFFAAAAAA),
        "مد طبيعي" to Color(0xFF537FFF), "مد جائز" to Color(0xFF4050FF), "مد لازم" to Color(0xFF000EBC), "مد واجب" to Color(0xFF2144C1),
        "قلقلة" to Color(0xFFDD0008), "إخفاء شفوي" to Color(0xFFD500B7), "إخفاء" to Color(0xFF9400A8), "إدغام شفوي" to Color(0xFF58B800),
        "إقلاب" to Color(0xFF26BFFD), "إدغام بغنة" to Color(0xFF169777), "إدغام بلا غنة" to Color(0xFF169200),
        "إدغام متجانسين" to Color(0xFFA1A1A1), "إدغام متقاربين" to Color(0xFFA1A1A1), "غنة" to Color(0xFFFF7E1E),
    )
}

object EditionTexts {
    fun loadImlaei(input: InputStream): Map<AyahKey, String> = input.bufferedReader(Charsets.UTF_8).useLines { seq ->
        seq.filter { it.isNotBlank() }.associate { l -> val p = l.split('|', limit = 3); AyahKey(p[0].toInt(), p[1].toInt()) to p[2] }
    }

    /** Parses the tajweed markup (\u0001 + rule letter ... \u0002, possibly nested; the innermost rule wins). */
    fun parseTajweed(markup: String): List<TajweedRun> {
        val out = ArrayList<TajweedRun>()
        val stack = ArrayDeque<Int>()
        val sb = StringBuilder()
        fun flush() { if (sb.isNotEmpty()) { out += TajweedRun(sb.toString(), stack.lastOrNull()); sb.clear() } }
        var i = 0
        while (i < markup.length) {
            val ch = markup[i]
            when (ch) {
                '\u0001' -> { flush(); if (i + 1 < markup.length) { stack.addLast(markup[i + 1] - 'A'); i++ } }
                '\u0002' -> { flush(); stack.removeLastOrNull() }
                else -> sb.append(ch)
            }
            i++
        }
        flush()
        return out
    }

    fun loadTajweed(input: InputStream): Map<AyahKey, List<TajweedRun>> = input.bufferedReader(Charsets.UTF_8).useLines { seq ->
        seq.filter { it.isNotBlank() }.associate { l -> val p = l.split('|', limit = 3); AyahKey(p[0].toInt(), p[1].toInt()) to parseTajweed(p[2]) }
    }
}
