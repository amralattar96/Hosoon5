package com.alhusun.khamsa.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alhusun.khamsa.data.HusunRepository
import com.alhusun.khamsa.data.Wird
import com.alhusun.khamsa.data.wirdPositionLabel
import com.alhusun.khamsa.quran.QuranData
import com.alhusun.khamsa.quran.ar
import com.alhusun.khamsa.ui.HusunChip
import com.alhusun.khamsa.ui.IconCircle
import com.alhusun.khamsa.ui.LocalContainer
import com.alhusun.khamsa.ui.LocalHusunColors
import com.alhusun.khamsa.ui.LocalQuran
import com.alhusun.khamsa.ui.VSpace
import kotlinx.coroutines.launch

/** State of the «نقطة البداية» rows of «تعديل الأوراد»: current positions, the open picker and the change to confirm. */
class WirdStartState {
    var ctx by mutableStateOf<HusunRepository.WirdContext?>(null)
    var editing by mutableStateOf<Wird?>(null)
    var pending by mutableStateOf<HusunRepository.WirdChange?>(null)
    var version by mutableIntStateOf(0)
}

/** The «نقطة البداية» row under a wird's quantity: current juz/page/surah, tap to change, and «استعادة الموضع الحالي». */
@Composable
fun WirdStartRow(w: Wird, st: WirdStartState, onRestore: () -> Unit, onEdit: () -> Unit = { st.editing = w }) {
    val q = LocalQuran.current
    val hc = LocalHusunColors.current
    val pos = st.ctx?.positions?.get(w)
    Row(
        Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onEdit)
            .semantics { contentDescription = "نقطة البداية: ${w.title}" }.testTag("wird_start_${w.name}")
            .padding(vertical = 6.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Flag, null, tint = hc.gold)
        Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
            Text("نقطة البداية", fontWeight = FontWeight.SemiBold)
            Text(pos?.let { wirdPositionLabel(q, it) } ?: "…", fontSize = 13.sp, color = hc.textSecondary)
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, null, tint = hc.textSecondary)
    }
    if (w != Wird.NEW_MEMO && pos?.overridden == true) TextButton(onClick = onRestore, modifier = Modifier.semantics { contentDescription = "استعادة الموضع الحالي: ${w.title}" }) { Text("استعادة الموضع الحالي", fontSize = 13.sp) }
}

/** Picker and confirmation dialogs; positions are reloaded after each saved change and whenever [refreshKey] changes. */
@Composable
fun WirdStartDialogs(pid: Long, st: WirdStartState, refreshKey: Any? = null) {
    val c = LocalContainer.current
    val q = LocalQuran.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    // Refreshes after a change here, and when the profile changes (e.g. back from «نقطة البداية»).
    LaunchedEffect(pid, st.version, refreshKey) { st.ctx = c.repo.wirdContext(pid) }
    val ctx = st.ctx ?: return
    // The picker steps aside while its change is being confirmed, and comes back if the student cancels.
    if (st.pending == null) st.editing?.let { w ->
        WirdPicker(q, w, ctx, onDismiss = { st.editing = null }) { page, hizb ->
            scope.launch { st.pending = c.repo.previewWirdStart(pid, w, page, hizb) }
        }
    }
    st.pending?.let { ch ->
        WirdConfirm(q, ch, onDismiss = { st.pending = null }) {
            scope.launch {
                if (c.repo.applyWirdStart(ch, confirmedWarning = true)) {
                    st.pending = null; st.editing = null
                    st.version++
                }
            }
        }
    }
}

/**
 * Juz selector (1–30) with the hizb (reading/listening) or a page stepper/slider (the other wirds); the surah at the
 * chosen page updates live. Far review offers only the juz that hold far pages.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WirdPicker(q: QuranData, w: Wird, ctx: HusunRepository.WirdContext, onDismiss: () -> Unit, onPick: (page: Int, hizb: Int) -> Unit) {
    val hc = LocalHusunColors.current
    val cur = ctx.positions.getValue(w)
    val byHizb = w == Wird.READING || w == Wird.LISTENING
    var hizb by remember { mutableIntStateOf(cur.hizb.takeIf { it in 1..60 } ?: 1) }
    var page by remember { mutableIntStateOf(cur.page ?: ctx.sequence.firstOrNull() ?: 1) }
    val allowed: Set<Int>? = if (w == Wird.FAR) ctx.farPool.toSet() else null
    val chosenPage = if (byHizb) q.hizbPages(hizb).first else page
    // The chip the student chose (a juz can begin mid-page, so the page alone does not tell it).
    var pickedJuz by remember { mutableIntStateOf(q.juzOfPage(page)) }
    val juz = if (byHizb) (hizb + 1) / 2 else pickedJuz
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("نقطة بداية ${w.title}", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(when (w) {
                    Wird.READING, Wird.LISTENING -> "اختر الجزء ثم الحزب الذي يبدأ منه الورد."
                    Wird.PREP -> "الصفحة التي يبدأ منها التحضير (الافتراضي: صفحة الحفظ القادمة)."
                    Wird.FAR -> if (ctx.rotation) "الصفحة التي تبدأ منها مراجعة البعيد (من المحفوظ فقط)." else "اختر جزءًا من المحفوظ: يُراجَع أنبوبه اليوم ثم تتوالى الأنابيب."
                    Wird.NEAR -> "الصفحة الأولى في نافذة مراجعة القريب."
                    Wird.NEW_MEMO -> ""
                }, color = hc.textSecondary, fontSize = 13.sp)
                VSpace(8.dp)
                Text("الجزء", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..30).forEach { j ->
                        val first = q.juzStartPage(j)
                        val target = if (allowed == null) first else (first..q.juzEndPage(j)).firstOrNull { it in allowed }
                        if (target != null) HusunChip(j == juz, ar(j), {
                            if (byHizb) hizb = 2 * j - 1 else { page = target; pickedJuz = j }
                        }, Modifier.width(52.dp))
                    }
                }
                VSpace(10.dp)
                if (byHizb) {
                    Text("الحزب", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HusunChip(hizb % 2 == 1, "الأول (${ar(2 * juz - 1)})", { hizb = 2 * juz - 1 })
                        HusunChip(hizb % 2 == 0, "الثاني (${ar(2 * juz)})", { hizb = 2 * juz })
                    }
                } else if (w != Wird.FAR || ctx.rotation) {
                    val range = if (allowed != null) {
                        val inJuz = (q.juzStartPage(juz)..q.juzEndPage(juz)).filter { it in allowed }
                        (inJuz.minOrNull() ?: page)..(inJuz.maxOrNull() ?: page)
                    } else q.juzStartPage(juz)..q.juzEndPage(juz)
                    if (range.first < range.last) PagePicker(page.coerceIn(range), range, title = "الصفحة") { page = it }
                }
                VSpace(8.dp)
                val a = q.pageAyahs(chosenPage).first()
                Text("صفحة ${ar(chosenPage)} — سورة ${q.sura(a.sura).name}", fontWeight = FontWeight.Bold, modifier = Modifier.testTag("wird_pick_label"))
            }
        },
        confirmButton = { TextButton(onClick = { onPick(page, if (byHizb) hizb else 0) }) { Text("متابعة", fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } },
    )
}

/** Old position → new position, the effect in plain Arabic, and any warning or error before anything is saved. */
@Composable
private fun WirdConfirm(q: QuranData, ch: HusunRepository.WirdChange, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val hc = LocalHusunColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = hc.card,
        icon = { IconCircle(Icons.Outlined.Flag, hc.fortressTint[2]) },
        title = { Text(if (ch.error != null) "لا يمكن ضبط نقطة البداية" else "تأكيد نقطة بداية ${ch.wird.title}", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (ch.error != null) Text(ch.error, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                else {
                    Text("من: " + wirdPositionLabel(q, ch.from))
                    Text("إلى: " + wirdPositionLabel(q, ch.to), fontWeight = FontWeight.Bold)
                    Text(ch.effect)
                    Text("إن لم تُنهِ ورد اليوم يتغيّر هدفه الآن، وإن أنهيته يبدأ التغيير من الغد. السجل والسلاسل والشارات والصفحات الضعيفة والتسجيلات والإحصاءات تبقى كما هي.",
                        color = hc.textSecondary, fontSize = 13.sp)
                    ch.warning?.let {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.WarningAmber, null, tint = MaterialTheme.colorScheme.error)
                            Text(" $it", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (ch.error == null) TextButton(onClick = onConfirm, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(if (ch.warning != null) "تأكيد رغم التنبيه" else "تأكيد", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(if (ch.error != null) "رجوع" else "إلغاء") } },
    )
}
