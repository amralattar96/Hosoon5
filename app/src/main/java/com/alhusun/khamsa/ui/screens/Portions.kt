package com.alhusun.khamsa.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import com.alhusun.khamsa.ui.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.alhusun.khamsa.data.ProfileEntity
import com.alhusun.khamsa.domain.FORTRESS_NAMES
import com.alhusun.khamsa.domain.PlannedTask
import com.alhusun.khamsa.quran.ar
import com.alhusun.khamsa.share.Dates
import com.alhusun.khamsa.ui.FortressBadge
import com.alhusun.khamsa.ui.HusunTopBar
import com.alhusun.khamsa.ui.LocalContainer
import com.alhusun.khamsa.ui.LocalHusunColors
import com.alhusun.khamsa.ui.LocalProfile
import com.alhusun.khamsa.ui.SectionCard
import com.alhusun.khamsa.ui.VSpace
import com.alhusun.khamsa.ui.rememberLaunch
import java.time.LocalDate

/** Book defaults for every portion. */
fun ProfileEntity.withBookPortions() = copy(
    halfPagesPerDay = 2, readingHizbPerDay = 4, listeningHizbPerDay = 1, weeklyPrep = true,
    nightlyPrepMinutes = 15, nightlyListenTimes = 10, prePrepMinutes = 15, farPagesPerDay = 40, nearPages = 20, newMemoMinutes = 15,
)

/**
 * "تعديل الأوراد": the daily portion of each of the five fortresses. The book's plan is the default;
 * the student may set their own amounts and the plan, timers and finish date follow automatically.
 */
@Composable
fun PortionsScreen(nav: NavHostController) {
    val c = LocalContainer.current
    val p = LocalProfile.current
    val hc = LocalHusunColors.current
    val launch = rememberLaunch()
    var d by remember(p.id) { mutableStateOf(p) }
    var preview by remember { mutableStateOf<Pair<List<PlannedTask>, LocalDate?>?>(null) }
    LaunchedEffect(d) { preview = c.repo.previewPortions(d) }

    Column(Modifier.fillMaxSize()) {
        HusunTopBar("تعديل الأوراد", onBack = { nav.popBackStack() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("خطة الكتاب هي الأصل، ويمكنك تعديل ورد كل حصن بما يناسب طاقتك. تتغيّر خطة اليوم والمؤقّتات وتاريخ الختم تلقائيًا.",
                color = hc.textSecondary, style = MaterialTheme.typography.bodyMedium)

            Fortress(1) {
                Label("القراءة المستمرة يوميًا (حدرًا)")
                Options(d.readingHizbPerDay, listOf(1 to "حزب", 2 to "جزء", 3 to "جزء ونصف", 4 to "جزءان (الكتاب)", 6 to "٣ أجزاء", 8 to "٤ أجزاء")) { d = d.copy(readingHizbPerDay = it) }
                Hint(when (d.readingHizbPerDay) { 2 -> "ختمة كل شهر"; 4 -> "ختمة كل ١٥ يومًا"; else -> "ختمة كل ${ar((60 + d.readingHizbPerDay - 1) / d.readingHizbPerDay)} يومًا" })
                Label("الاستماع المنهجي يوميًا")
                Options(d.listeningHizbPerDay, listOf(1 to "حزب (الكتاب)", 2 to "حزبان", 3 to "٣ أحزاب", 4 to "جزءان")) { d = d.copy(listeningHizbPerDay = it) }
            }
            Fortress(2) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("التحضير الأسبوعي (صفحات الأسبوع القادم)", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                    Switch(d.weeklyPrep, { d = d.copy(weeklyPrep = it) })
                }
                Label("التحضير الليلي: مدة التكرار قبل النوم")
                Amount(d.nightlyPrepMinutes, listOf(5 to "٥ د", 10 to "١٠ د", 15 to "١٥ د (الكتاب)", 20 to "٢٠ د", 30 to "٣٠ د")) { d = d.copy(nightlyPrepMinutes = it) }
                Label("التحضير الليلي: عدد مرات الاستماع")
                Amount(d.nightlyListenTimes, listOf(3 to "٣", 5 to "٥", 7 to "٧", 10 to "١٠ (الكتاب)", 15 to "١٥")) { d = d.copy(nightlyListenTimes = it) }
                Label("التحضير القبلي قبل الحفظ")
                Amount(d.prePrepMinutes, listOf(5 to "٥ د", 10 to "١٠ د", 15 to "١٥ د (الكتاب)", 20 to "٢٠ د")) { d = d.copy(prePrepMinutes = it) }
            }
            Fortress(3) {
                Label("مراجعة البعيد: صفحات كل أنبوب (يوميًا)")
                Amount(d.farPagesPerDay, listOf(10 to "١٠", 20 to "٢٠ (جزء)", 30 to "٣٠", 40 to "٤٠ (الكتاب)", 60 to "٦٠", 80 to "٨٠")) { d = d.copy(farPagesPerDay = it) }
            }
            Fortress(4) {
                Label("مراجعة القريب: الصفحات الملاصقة لصفحة الحفظ")
                Amount(d.nearPages, listOf(5 to "٥", 10 to "١٠", 15 to "١٥", 20 to "٢٠ (الكتاب)", 30 to "٣٠", 40 to "٤٠")) { d = d.copy(nearPages = it) }
            }
            Fortress(5) {
                Label("سرعة الحفظ اليومية")
                Options(d.halfPagesPerDay, listOf(1 to "نصف صفحة", 2 to "صفحة (الكتاب)", 3 to "صفحة ونصف", 4 to "صفحتان")) { d = d.copy(halfPagesPerDay = it) }
                Label("وقت حفظ الصفحة")
                Amount(d.newMemoMinutes, listOf(10 to "١٠ د", 15 to "١٥ د (الكتاب)", 20 to "٢٠ د", 30 to "٣٠ د")) { d = d.copy(newMemoMinutes = it) }
            }

            preview?.let { (tasks, finish) ->
                SectionCard(accent = hc.gold) {
                    Text("المعاينة", style = MaterialTheme.typography.titleMedium)
                    Text("وقت ورد اليوم: نحو ${ar(tasks.sumOf { it.minutes })} دقيقة", fontWeight = FontWeight.Bold)
                    Text("الختم المتوقّع: " + (finish?.let { "${Dates.gregorian(it)} — ${Dates.hijri(it)}" } ?: "أتممت الحفظ"), color = if (hc.dark) hc.goldLight else MaterialTheme.colorScheme.primary)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            com.alhusun.khamsa.ui.SecondaryButton("خطة الكتاب", { d = d.withBookPortions() }, Modifier.weight(1f))
            com.alhusun.khamsa.ui.PrimaryButton("حفظ", {
                launch { c.repo.updateProfile(d); c.scheduler.rescheduleAll(); nav.popBackStack() }
            }, Modifier.weight(1f), enabled = d != p)
        }
    }
}

@Composable
private fun Fortress(n: Int, content: @Composable () -> Unit) {
    val hc = LocalHusunColors.current
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            com.alhusun.khamsa.ui.FortressIcon(n)
            Text(FORTRESS_NAMES[n]!!, Modifier.padding(start = 12.dp), style = MaterialTheme.typography.titleMedium)
        }
        VSpace(6.dp)
        content()
    }
}

@Composable private fun Label(t: String) = Text(t, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
@Composable private fun Hint(t: String) = Text(t, fontSize = 12.sp, color = LocalHusunColors.current.textSecondary)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Options(value: Int, options: List<Pair<Int, String>>, onPick: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
        options.forEach { (v, l) -> com.alhusun.khamsa.ui.HusunChip(value == v, l, { onPick(v) }) }
    }
}

/** Quantity editor (− / +) stepping through the allowed amounts. */
@Composable
private fun Amount(value: Int, options: List<Pair<Int, String>>, onPick: (Int) -> Unit) {
    val i = options.indexOfFirst { it.first == value }.let { if (it < 0) options.indexOfFirst { o -> o.first > value }.coerceAtLeast(0) else it }
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(options.getOrNull(options.indexOfFirst { it.first == value })?.second?.takeIf { "الكتاب" in it }?.let { "خطة الكتاب" } ?: "",
            Modifier.weight(1f), fontSize = 12.sp, color = LocalHusunColors.current.textSecondary)
        com.alhusun.khamsa.ui.Stepper(
            options.firstOrNull { it.first == value }?.second?.substringBefore(" (") ?: ar(value),
            onMinus = { if (i > 0) onPick(options[i - 1].first) }, onPlus = { if (i < options.lastIndex) onPick(options[i + 1].first) },
            minusEnabled = i > 0, plusEnabled = i < options.lastIndex,
        )
    }
}
