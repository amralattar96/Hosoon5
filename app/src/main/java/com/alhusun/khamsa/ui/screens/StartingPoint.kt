package com.alhusun.khamsa.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.alhusun.khamsa.data.FIRST_PAGE
import com.alhusun.khamsa.data.HusunRepository
import com.alhusun.khamsa.quran.QuranData
import com.alhusun.khamsa.quran.ar
import com.alhusun.khamsa.share.Dates
import com.alhusun.khamsa.ui.HusunChip
import com.alhusun.khamsa.ui.HusunTopBar
import com.alhusun.khamsa.ui.IconCircle
import com.alhusun.khamsa.ui.LocalContainer
import com.alhusun.khamsa.ui.LocalHusunColors
import com.alhusun.khamsa.ui.LocalProfile
import com.alhusun.khamsa.ui.LocalQuran
import com.alhusun.khamsa.ui.LocalSnackbar
import com.alhusun.khamsa.ui.PrimaryButton
import com.alhusun.khamsa.ui.SectionCard
import com.alhusun.khamsa.ui.VSpace
import com.alhusun.khamsa.ui.rememberLaunch
import java.time.Instant
import java.time.ZoneId

/** «انت واقف عند صفحة X — سورة Y، آية Z» */
fun startPointMessage(q: QuranData, page: Int, sura: Int, ayah: Int) =
    "انت واقف عند صفحة ${ar(page)} — سورة ${q.sura(sura).name}، آية ${ar(ayah)}"

/** Short description of the current starting point (settings row). */
fun startPointLabel(q: QuranData, point: Int): String {
    if (point == 0) return "لم تُحدَّد — الخطة تبدأ من صفحة ٣"
    val last = q.pageAyahs(point).last()
    return "صفحة ${ar(point)} — سورة ${q.sura(last.sura).name}"
}

private enum class PickBy(val label: String) { PAGE("برقم الصفحة"), JUZ("بالجزء"), SURA("بالسورة والآية") }

/**
 * «نقطة البداية»: a student who memorized before the app picks where they stopped (by page, by juz then
 * page, or by sura and ayah). All three resolve to one Madinah-Mushaf page (3..604); a preview shows the
 * effect before confirming.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StartingPointScreen(nav: NavHostController, preset: Int = 0) {
    val c = LocalContainer.current
    val p = LocalProfile.current
    val q = LocalQuran.current
    val hc = LocalHusunColors.current
    val launch = rememberLaunch()
    val snackbar = LocalSnackbar.current
    // [preset]: opened from a verse («ابدأ الحفظ من هنا»): the pages before that verse's page count as memorized.
    val initial = when {
        preset in FIRST_PAGE..QuranData.PAGES -> preset
        preset in 1 until FIRST_PAGE -> FIRST_PAGE
        p.startingPoint in FIRST_PAGE..QuranData.PAGES -> p.startingPoint
        else -> FIRST_PAGE
    }
    var by by remember { mutableStateOf(PickBy.PAGE) }
    var page by remember { mutableIntStateOf(initial) }
    // The chosen ayah when picking by sura and ayah (otherwise the last ayah of the page).
    var chosen by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var preview by remember { mutableStateOf<HusunRepository.StartPointPreview?>(null) }
    var confirm by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    // Per-wird starting points were edited: ask whether to reset them too (null = not asking).
    var askOverrides by remember { mutableStateOf(false) }
    LaunchedEffect(page) { preview = c.repo.previewStartingPoint(p.id, page) }
    val log by remember(p.id) { c.repo.observeActivity(p.id) }.collectAsState(initial = emptyList())

    fun setPage(v: Int, ayah: Pair<Int, Int>? = null) { page = v.coerceIn(FIRST_PAGE, QuranData.PAGES); chosen = ayah }

    Column(Modifier.fillMaxSize()) {
        HusunTopBar("نقطة البداية", onBack = { nav.popBackStack() })
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                "لو بدأت الحفظ قبل التطبيق، حدّد آخر موضع حفظته، وتُبنى خطة الحصون الخمسة من بعده. " +
                    "الصفحات من ٣ إلى نقطتك تُحسب «محفوظة قبل التطبيق» وتدخل المراجعة.",
                color = hc.textSecondary, style = MaterialTheme.typography.bodyMedium,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PickBy.entries.forEach { m -> HusunChip(by == m, m.label, { by = m }) }
            }
            SectionCard {
                when (by) {
                    PickBy.PAGE -> PagePicker(page, FIRST_PAGE..QuranData.PAGES, onChange = { setPage(it) })
                    PickBy.JUZ -> JuzPicker(q, page) { setPage(it) }
                    PickBy.SURA -> SuraPicker(q, chosen) { s, a -> setPage(q.pageOf(s, a), s to a) }
                }
            }
            preview?.let { pv -> PreviewCard(q, pv, chosen) }
            PrimaryButton("ابدأ من هنا", onClick = { confirm = true }, enabled = preview?.page == page && !saving, icon = Icons.Outlined.Flag)
            if (log.isNotEmpty()) {
                Text("سجل النشاط", style = MaterialTheme.typography.titleMedium)
                SectionCard {
                    log.take(20).forEachIndexed { i, e ->
                        if (i > 0) HorizontalDivider(Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        Text(e.message, style = MaterialTheme.typography.bodyMedium)
                        val d = Instant.ofEpochMilli(e.time).atZone(ZoneId.systemDefault()).toLocalDate()
                        Text(Dates.gregorian(d), color = hc.textSecondary, fontSize = 12.sp)
                    }
                }
            }
            VSpace(8.dp)
        }
    }

    fun save(page: Int, reset: Boolean) {
        saving = true
        launch {
            val r = c.repo.setStartingPoint(p.id, page, resetOverrides = reset)
            c.scheduler.rescheduleAll()
            val juz = r.awarded.filter { it.juz > 0 }.map { it.juz }
            nav.popBackStack()
            snackbar.showSnackbar(
                "تم ضبط نقطة البداية عند صفحة ${ar(page)}" +
                    if (juz.isNotEmpty()) " • مُنحت شارات الأجزاء: ${juz.joinToString("، ") { ar(it) }}" else "",
            )
        }
    }

    val pv = preview
    if (askOverrides && pv != null) AlertDialog(
        onDismissRequest = { askOverrides = false },
        containerColor = hc.card,
        title = { Text("نقاط بداية الأوراد", style = MaterialTheme.typography.titleMedium) },
        text = {
            Text("عدّلت من قبل نقطة بداية بعض الأوراد في «تعديل الأوراد». هل تعيدها إلى مواضعها المحسوبة من نقطة البداية الجديدة، أم تبقي تعديلاتك؟")
        },
        confirmButton = {
            TextButton(onClick = { askOverrides = false; save(pv.page, reset = true) }) { Text("إعادة ضبط الأوراد", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = { askOverrides = false; save(pv.page, reset = false) }) { Text("الإبقاء على تعديلاتي") } },
    )
    if (confirm && pv != null) {
        val (s, a) = chosen ?: (pv.sura to pv.ayah)
        AlertDialog(
            onDismissRequest = { confirm = false },
            containerColor = hc.card,
            icon = { IconCircle(Icons.Outlined.Flag, hc.fortressTint[2]) },
            title = { Text("تأكيد نقطة البداية", style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(startPointMessage(q, pv.page, s, a), fontWeight = FontWeight.Bold)
                    Text("ستتعدّل الخطة لتبدأ الحفظ الجديد من ${pv.nextPage?.let { "صفحة ${ar(it)}" } ?: "وضع المراجعة فقط"}، " +
                        "والتقدّم والسلاسل والاختبارات والمراجعات المسجّلة ستظل كما هي.")
                    if (pv.unmarkCount > 0) Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.WarningAmber, null, tint = MaterialTheme.colorScheme.error)
                        Text(
                            " سيتم إلغاء علامة الحفظ عن ${ar(pv.unmarkCount)} صفحة بعد هذه النقطة.",
                            color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    confirm = false
                    if (c.repo.hasWirdOverrides(p)) askOverrides = true else save(pv.page, reset = false)
                }) { Text("ابدأ من هنا", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("إلغاء") } },
        )
    }
}

@Composable
internal fun PagePicker(page: Int, range: IntRange, title: String = "آخر صفحة حفظتها", onChange: (Int) -> Unit) {
    val hc = LocalHusunColors.current
    var text by remember(page) { mutableStateOf(ar(page)) }
    Text(title, style = MaterialTheme.typography.titleMedium)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Slider(
            page.toFloat(), { onChange(it.toInt()) }, valueRange = range.first.toFloat()..range.last.toFloat(), modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(thumbColor = hc.gold, activeTrackColor = hc.gold, inactiveTrackColor = hc.gold.copy(alpha = 0.2f)),
        )
        OutlinedTextField(
            text, { v ->
                text = v
                val n = v.map { ch -> if (ch in '٠'..'٩') '0' + (ch - '٠') else ch }.filter { it.isDigit() }.joinToString("").toIntOrNull()
                if (n != null && n in range) onChange(n)
            },
            modifier = Modifier.padding(start = 8.dp).width(116.dp), singleLine = true,
            textStyle = MaterialTheme.typography.titleMedium.copy(textAlign = androidx.compose.ui.text.style.TextAlign.Center),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), label = { Text("صفحة") },
        )
    }
    Text("من ${ar(range.first)} إلى ${ar(range.last)}", color = hc.textSecondary, fontSize = 12.sp)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JuzPicker(q: QuranData, page: Int, onChange: (Int) -> Unit) {
    val juz = q.juzOfPage(page)
    Text("الجزء", style = MaterialTheme.typography.titleMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        (1..30).forEach { j -> HusunChip(j == juz, ar(j), { onChange(maxOf(FIRST_PAGE, q.juzEndPage(j))) }, Modifier.width(52.dp)) }
    }
    VSpace(10.dp)
    val range = maxOf(FIRST_PAGE, q.juzStartPage(juz))..q.juzEndPage(juz)
    if (range.first < range.last) PagePicker(page.coerceIn(range), range, onChange = onChange)
}

@Composable
private fun SuraPicker(q: QuranData, chosen: Pair<Int, Int>?, onChange: (Int, Int) -> Unit) {
    val hc = LocalHusunColors.current
    var query by remember { mutableStateOf("") }
    var sura by remember { mutableIntStateOf(chosen?.first ?: 0) }
    var ayah by remember { mutableIntStateOf(chosen?.second ?: 1) }
    if (sura == 0) {
        OutlinedTextField(
            query, { query = it }, Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("ابحث عن سورة") },
            leadingIcon = { Icon(Icons.Outlined.Search, null, tint = hc.textSecondary) },
        )
        VSpace(6.dp)
        val list = q.suras.filter { query.isBlank() || it.name.contains(query.trim()) || ar(it.index) == ar(query.trim()) || it.index.toString() == query.trim() }
        Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
            list.forEach { s ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { sura = s.index; ayah = 1; onChange(s.index, 1) }.padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(ar(s.index), color = hc.gold, fontWeight = FontWeight.Bold, modifier = Modifier.width(36.dp))
                    Text(s.name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    Text("ص ${ar(q.suraStartPage(s.index))}", color = hc.textSecondary, fontSize = 13.sp)
                }
            }
        }
    } else {
        val s = q.sura(sura)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("سورة ${s.name}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            TextButton(onClick = { sura = 0 }) { Text("تغيير السورة") }
        }
        Text("الآية ${ar(ayah)} من ${ar(s.ayahCount)} — صفحة ${ar(q.pageOf(sura, ayah))}", color = hc.textSecondary)
        if (s.ayahCount > 1) Slider(
            ayah.toFloat(), { ayah = it.toInt(); onChange(sura, ayah) }, valueRange = 1f..s.ayahCount.toFloat(),
            colors = SliderDefaults.colors(thumbColor = hc.gold, activeTrackColor = hc.gold, inactiveTrackColor = hc.gold.copy(alpha = 0.2f)),
        )
        if (q.pageOf(sura, ayah) < FIRST_PAGE) Text("الفاتحة وأول البقرة محفوظتان أصلًا؛ ستبدأ النقطة من صفحة ٣.", color = hc.textSecondary, fontSize = 12.sp)
    }
}

@Composable
private fun PreviewCard(q: QuranData, pv: HusunRepository.StartPointPreview, chosen: Pair<Int, Int>?) {
    val hc = LocalHusunColors.current
    val (s, a) = chosen ?: (pv.sura to pv.ayah)
    SectionCard(accent = hc.gold) {
        Text("المعاينة", style = MaterialTheme.typography.titleMedium)
        Text(startPointMessage(q, pv.page, s, a), color = hc.textSecondary, style = MaterialTheme.typography.bodyMedium)
        VSpace(8.dp)
        PreviewLine("الصفحات المحفوظة", "${ar(pv.memorizedCount)} صفحة")
        PreviewLine("الجزء الحالي", "الجزء ${ar(pv.juz)}")
        PreviewLine("السورة الحالية", q.sura(pv.sura).name)
        PreviewLine("الصفحة الجاية للحفظ", pv.nextPage?.let { "صفحة ${ar(it)} — ${q.pageLabel(it)}" } ?: "أتممت الحفظ — وضع المراجعة")
        PreviewLine("تاريخ الإتمام المتوقع", Dates.gregorian(pv.expectedFinish))
        if (pv.newJuz.isNotEmpty()) PreviewLine("شارات تُمنح", pv.newJuz.joinToString("، ") { "الجزء ${ar(it)}" })
        if (pv.unmarkCount > 0) Text("سيتم إلغاء علامة الحفظ عن ${ar(pv.unmarkCount)} صفحة", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun PreviewLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
        Icon(Icons.Outlined.Check, null, tint = LocalHusunColors.current.gold, modifier = Modifier.size(18.dp).padding(top = 2.dp))
        Text(label, Modifier.padding(start = 6.dp).weight(1f), color = LocalHusunColors.current.textSecondary)
        Text(value, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.3f))
    }
}
