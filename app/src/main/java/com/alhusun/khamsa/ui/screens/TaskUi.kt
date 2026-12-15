package com.alhusun.khamsa.ui.screens

import com.alhusun.khamsa.audio.Reciters
import com.alhusun.khamsa.data.ProfileEntity
import com.alhusun.khamsa.data.TaskEntity
import com.alhusun.khamsa.domain.MemoUnit
import com.alhusun.khamsa.domain.PageRange
import com.alhusun.khamsa.domain.PlanEngine
import com.alhusun.khamsa.domain.TaskType
import com.alhusun.khamsa.quran.AyahKey
import com.alhusun.khamsa.quran.QuranData
import com.alhusun.khamsa.quran.ar
import java.time.DayOfWeek

val WEEKDAYS_AR = mapOf(
    DayOfWeek.SATURDAY to "السبت", DayOfWeek.SUNDAY to "الأحد", DayOfWeek.MONDAY to "الاثنين", DayOfWeek.TUESDAY to "الثلاثاء",
    DayOfWeek.WEDNESDAY to "الأربعاء", DayOfWeek.THURSDAY to "الخميس", DayOfWeek.FRIDAY to "الجمعة",
)

fun unitLabel(q: QuranData, u: MemoUnit): String {
    val base = q.pageLabel(u.page)
    if (u.half == 0) return base
    val ayahs = q.pageHalf(u.page, u.half)
    val a = ayahs.first()
    val b = ayahs.last()
    val range = if (a.sura == b.sura) "${q.sura(a.sura).name} ${ar(a.ayah)}–${ar(b.ayah)}" else "${q.sura(a.sura).name} ${ar(a.ayah)} – ${q.sura(b.sura).name} ${ar(b.ayah)}"
    return (if (u.half == 1) "النصف الأول من " else "النصف الثاني من ") + base + " (الآيات: $range)"
}

/** "الجزء ١ والجزء ٢" when the run is whole juz, otherwise "الحزب ٣" / "من الحزب ٣ إلى الحزب ٥". */
fun hizbRunLabel(start: Int, count: Int): String {
    val run = PlanEngine.hizbRun(start, count)
    if (start % 2 == 1 && run.size % 2 == 0) return run.chunked(2).joinToString(" و") { "الجزء ${ar((it[0] + 1) / 2)}" }
    return if (run.size == 1) "الحزب ${ar(run[0])}" else "من الحزب ${ar(run.first())} إلى الحزب ${ar(run.last())}"
}

fun rangesLabel(q: QuranData, ranges: List<PageRange>): String = ranges.joinToString("\n") { q.rangeLabel(it.from, it.to) }

/** Human description lines of a task, telling exactly what to do. */
fun describe(q: QuranData, t: TaskEntity, p: ProfileEntity): List<String> {
    val ranges = PageRange.decodeAll(t.ranges)
    val units = MemoUnit.decodeAll(t.units)
    return when (TaskType.of(t.type)) {
        TaskType.READING -> {
            listOf(
                "اقرأ " + hizbRunLabel(t.extra, maxOf(1, t.extra2)) + " من المصحف",
                rangesLabel(q, ranges),
                "حدرًا مع مراعاة أحكام التجويد قدر الإمكان، في ${ar(t.minutes)} دقيقة على الأكثر",
            )
        }
        TaskType.LISTENING -> listOf(
            "استمع إلى " + hizbRunLabel(t.extra, maxOf(1, t.extra2)) + " من ختمة مرتّلة",
            rangesLabel(q, ranges),
            "القارئ: ${Reciters.label(p.reciter)}",
        )
        TaskType.WEEKLY_PREP -> listOf(
            "اقرأ صفحات الأسبوع القادم مرة واحدة اليوم بعد الاستماع (${ar(t.pageCount)} صفحات):",
            rangesLabel(q, ranges),
        )
        TaskType.NIGHTLY_PREP -> listOf(
            "صفحة الغد: " + units.joinToString("، ") { unitLabel(q, it) },
            "استمع إليها أولًا بتركيز شديد من الشيخ محمد صديق المنشاوي ${ar(p.nightlyListenTimes)} مرات أو ${ar(t.minutes)} دقيقة أيهما أقرب",
            "ثم كرّرها ${ar(t.minutes)} دقيقة قبل النوم بالترتيل السريع نسبيًا",
        )
        TaskType.PRE_PREP -> listOf(
            "قبل الحفظ مباشرة: " + units.joinToString("، ") { unitLabel(q, it) },
            "كرّرها من المصحف حدرًا بتركيز ${ar(t.minutes)} دقيقة (نحو ١٠ مرات)",
        )
        TaskType.FAR_REVIEW -> {
            val head = if (t.extra == PlanEngine.ROTATION) "مراجعة دورية لجزأين من المحفوظ البعيد"
            else "الأنبوب ${ar(t.extra + 1)} — يوم ${WEEKDAYS_AR[DayOfWeek.of(p.firstTubeDay).plus(Math.floorMod(t.extra - p.farTubeShift, 7).toLong())]} من كل أسبوع"
            listOf(head, rangesLabel(q, ranges), "${ar(t.pageCount)} صفحة حدرًا")
        }
        TaskType.NEAR_REVIEW -> listOf(
            "راجع الصفحات الملاصقة لصفحة الحفظ (${ar(t.pageCount)} صفحة):",
            rangesLabel(q, ranges),
            "القراءة حدرًا، لا ترتيلًا ولا تحقيقًا",
        )
        TaskType.WEAK_REVIEW -> listOf(
            "مراجعة إضافية للصفحات التي قيّمتها «ضعيفة»:",
            ranges.joinToString("، ") { if (it.from == it.to) "ص ${ar(it.from)}" else "ص ${ar(it.from)}–${ar(it.to)}" },
        )
        TaskType.NEW_MEMO -> listOf(
            units.joinToString("\n") { unitLabel(q, it) },
            "احفظ في ${ar(t.minutes)} دقيقة فقط مع تطبيق قواعد الحفظ الصحيح، ثم قيّم حفظك",
        )
    }
}

/** First page to open in the Mushaf for a task. */
fun firstPage(t: TaskEntity): Int =
    MemoUnit.decodeAll(t.units).firstOrNull()?.page ?: PageRange.decodeAll(t.ranges).firstOrNull()?.from ?: 1

/** Ayahs to play for a task's audio. */
fun taskAyahs(q: QuranData, t: TaskEntity): List<AyahKey> {
    val units = MemoUnit.decodeAll(t.units)
    if (units.isNotEmpty()) return units.flatMap { q.pageHalf(it.page, it.half) }.map { it.key }
    if (t.type == TaskType.LISTENING.id) return PlanEngine.hizbRun(t.extra, maxOf(1, t.extra2)).flatMap { q.hizbAyahs(it) }.map { it.key }
    return PageRange.decodeAll(t.ranges).flatMap { r -> (r.from..r.to).flatMap { q.pageAyahs(it) } }.map { it.key }
}
