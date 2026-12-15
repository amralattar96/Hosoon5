package com.alhusun.khamsa.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.alhusun.khamsa.data.ProfileEntity
import com.alhusun.khamsa.domain.FORTRESS_NAMES
import com.alhusun.khamsa.domain.PlannedTask
import com.alhusun.khamsa.domain.PlanEngine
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
import kotlinx.coroutines.launch

/** Book defaults for every portion. */
fun ProfileEntity.withBookPortions() = copy(
    halfPagesPerDay = 2, readingHizbPerDay = 4, listeningHizbPerDay = 1, weeklyPrep = true,
    nightlyPrepMinutes = 15, nightlyListenTimes = 10, prePrepMinutes = 15, farPagesPerDay = 40, nearPages = 20, newMemoMinutes = 15,
    weeklyPrepHalves = 0, weeklyPrepMinutes = 0, nightlyPrepHalves = 0, prePrepHalves = 0,
)

/** [this] with the daily amounts of [d] («تعديل الأوراد»); every other field (progress, starting points) is kept. */
fun ProfileEntity.withPortionsOf(d: ProfileEntity) = copy(
    halfPagesPerDay = d.halfPagesPerDay, readingHizbPerDay = d.readingHizbPerDay, listeningHizbPerDay = d.listeningHizbPerDay,
    weeklyPrep = d.weeklyPrep, nightlyPrepMinutes = d.nightlyPrepMinutes, nightlyListenTimes = d.nightlyListenTimes,
    prePrepMinutes = d.prePrepMinutes, farPagesPerDay = d.farPagesPerDay, nearPages = d.nearPages, newMemoMinutes = d.newMemoMinutes,
    weeklyPrepHalves = d.weeklyPrepHalves, weeklyPrepMinutes = d.weeklyPrepMinutes, nightlyPrepHalves = d.nightlyPrepHalves, prePrepHalves = d.prePrepHalves,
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
    // Fields whose typed text is not a valid amount; saving waits until they are corrected.
    val invalid = remember { mutableStateMapOf<String, Boolean>() }
    val hasInvalid = invalid.values.any { it }
    // «نقطة البداية» of each wird: saved at once (after confirmation), independently of the amounts below.
    val ws = remember(p.id) { WirdStartState() }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    fun restore(w: com.alhusun.khamsa.data.Wird) { scope.launch { ws.pending = c.repo.restoreWird(p.id, w) } }
    @Composable fun Start(w: com.alhusun.khamsa.data.Wird) = WirdStartRow(w, ws, onRestore = { restore(w) })

    Column(Modifier.fillMaxSize()) {
        HusunTopBar("تعديل الأوراد", onBack = { nav.popBackStack() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("خطة الكتاب هي الأصل، واكتب ورد كل حصن بالمقدار الذي يناسب طاقتك. تتغيّر خطة اليوم والمؤقّتات وتاريخ الختم تلقائيًا.",
                color = hc.textSecondary, style = MaterialTheme.typography.bodyMedium)

            Fortress(1) {
                Amount("القراءة المستمرة يوميًا (حدرًا)", "reading", d.readingHizbPerDay, 1..60, "حزب", book = 4, invalid,
                    hint = { v -> juzText(v) + " — " + if (v >= 60) "ختمة كل يوم" else "ختمة كل ${ar((60 + v - 1) / v)} يومًا" }) { d = d.copy(readingHizbPerDay = it) }
                Start(com.alhusun.khamsa.data.Wird.READING)
                Amount("الاستماع المنهجي يوميًا", "listening", d.listeningHizbPerDay, 1..60, "حزب", book = 1, invalid, hint = ::juzText) { d = d.copy(listeningHizbPerDay = it) }
                Start(com.alhusun.khamsa.data.Wird.LISTENING)
            }
            Fortress(2) {
                // Page amounts: 0 means "follow the daily memorization amount" (the book), shown as that amount.
                val h = d.halfPagesPerDay
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("التحضير الأسبوعي (صفحات الأسبوع القادم)", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Switch(d.weeklyPrep, { d = d.copy(weeklyPrep = it) })
                }
                if (d.weeklyPrep) {
                    val autoHalves = 7 * h
                    val weeklyHalves = d.weeklyPrepHalves.takeIf { it > 0 } ?: autoHalves
                    Amount("عدد الصفحات", "weekly_pages", weeklyHalves, 1..80, "صفحة", book = autoHalves, invalid, halves = true,
                        hint = { "صفحات الأسبوع القادم التي تُقرأ مرة يوميًا" }, auto = "مقدار حفظ ٧ أيام") { d = d.copy(weeklyPrepHalves = if (it == autoHalves) 0 else it) }
                    val autoMinutes = PlanEngine.weeklyPrepMinutes((weeklyHalves + 1) / 2)
                    Amount("الوقت المحدد", "weekly_minutes", d.weeklyPrepMinutes.takeIf { it > 0 } ?: autoMinutes, 1..120, "دقيقة", book = autoMinutes, invalid, auto = "حسب عدد الصفحات") {
                        d = d.copy(weeklyPrepMinutes = if (it == autoMinutes) 0 else it)
                    }
                }
                SubTitle("التحضير الليلي (صفحة الغد قبل النوم)")
                Amount("عدد الصفحات", "nightly_pages", d.nightlyPrepHalves.takeIf { it > 0 } ?: h, 1..40, "صفحة", book = h, invalid, halves = true, hint = { "تبدأ من صفحة الغد" }, auto = "مقدار حفظ يوم") {
                    d = d.copy(nightlyPrepHalves = if (it == h) 0 else it)
                }
                Amount("الوقت المحدد", "nightly_minutes", d.nightlyPrepMinutes, 1..120, "دقيقة", book = 15, invalid) { d = d.copy(nightlyPrepMinutes = it) }
                Amount("عدد مرات الاستماع", "nightly_times", d.nightlyListenTimes, 1..50, "مرة", book = 10, invalid) { d = d.copy(nightlyListenTimes = it) }
                SubTitle("التحضير القبلي (قبل الحفظ مباشرة)")
                Amount("عدد الصفحات", "pre_pages", d.prePrepHalves.takeIf { it > 0 } ?: h, 1..40, "صفحة", book = h, invalid, halves = true, hint = { "تبدأ من صفحة اليوم" }, auto = "مقدار حفظ يوم") {
                    d = d.copy(prePrepHalves = if (it == h) 0 else it)
                }
                Amount("الوقت المحدد", "pre_prep", d.prePrepMinutes, 1..120, "دقيقة", book = 15, invalid) { d = d.copy(prePrepMinutes = it) }
                Start(com.alhusun.khamsa.data.Wird.PREP)
            }
            Fortress(3) {
                Amount("مراجعة البعيد: صفحات كل أنبوب (يوميًا)", "far", d.farPagesPerDay, 5..300, "صفحة", book = 40, invalid, step = 5,
                    hint = { v -> "نحو ${ar((v + 10) / 20)} جزء — قرابة ${ar(v)} دقيقة" }) { d = d.copy(farPagesPerDay = it) }
                Start(com.alhusun.khamsa.data.Wird.FAR)
            }
            Fortress(4) {
                Amount("مراجعة القريب: الصفحات الملاصقة لصفحة الحفظ", "near", d.nearPages, 1..100, "صفحة", book = 20, invalid) { d = d.copy(nearPages = it) }
                Start(com.alhusun.khamsa.data.Wird.NEAR)
            }
            Fortress(5) {
                Amount("مقدار الحفظ اليومي", "new_pages", d.halfPagesPerDay, 1..40, "صفحة", book = 2, invalid, halves = true,
                    hint = { v -> "يمكن كتابة أنصاف الصفحات، مثل ١٫٥" + if (v > 4) " — مقدار كبير، تأكّد أنه يناسب طاقتك" else "" }) { d = d.copy(halfPagesPerDay = it) }
                Amount("وقت حفظ الصفحة", "new_minutes", d.newMemoMinutes, 1..120, "دقيقة", book = 15, invalid) { d = d.copy(newMemoMinutes = it) }
                // The next page to memorize is the global «نقطة البداية» (same picker, preview and confirmation).
                WirdStartRow(com.alhusun.khamsa.data.Wird.NEW_MEMO, ws, onRestore = {}) {
                    val next = ws.ctx?.positions?.get(com.alhusun.khamsa.data.Wird.NEW_MEMO)?.page
                    nav.navigate("start_point?page=${(next ?: 4) - 1}")
                }
            }

            preview?.let { (tasks, finish) ->
                SectionCard(accent = hc.gold) {
                    Text("المعاينة", style = MaterialTheme.typography.titleMedium)
                    Text("وقت ورد اليوم: نحو ${ar(tasks.sumOf { it.minutes })} دقيقة", fontWeight = FontWeight.Bold)
                    Text("الختم المتوقّع: " + (finish?.let { "${Dates.gregorian(it)} — ${Dates.hijri(it)}" } ?: "أتممت الحفظ"), color = if (hc.dark) hc.goldLight else MaterialTheme.colorScheme.primary)
                }
            }
        }
        if (hasInvalid) Text("صحّح المقادير المعلَّمة بالأحمر قبل الحفظ", Modifier.padding(horizontal = 16.dp), color = hc.missed, style = MaterialTheme.typography.bodyMedium)
        WirdStartDialogs(p.id, ws, refreshKey = p)
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            com.alhusun.khamsa.ui.SecondaryButton("خطة الكتاب", { d = d.withBookPortions() }, Modifier.weight(1f))
            com.alhusun.khamsa.ui.PrimaryButton("حفظ", {
                // Only the amounts are saved; starting points may have changed meanwhile (saved on their own).
                launch { c.repo.updateProfile(c.repo.profile(p.id)!!.withPortionsOf(d)); c.scheduler.rescheduleAll(); nav.popBackStack() }
            }, Modifier.weight(1f), enabled = p.withPortionsOf(d) != p && !hasInvalid)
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

@Composable private fun SubTitle(t: String) = Text(t, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 14.dp))
@Composable private fun Label(t: String) = Text(t, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
@Composable private fun Hint(t: String, color: androidx.compose.ui.graphics.Color = LocalHusunColors.current.textSecondary) = Text(t, fontSize = 12.sp, color = color, modifier = Modifier.padding(top = 2.dp))

private fun juzText(hizb: Int): String = when {
    hizb == 1 -> "نصف جزء"
    hizb % 2 == 0 -> "${ar(hizb / 2)} جزء"
    else -> "${ar(hizb / 2)} جزء ونصف"
}

/** Reads digits typed in Arabic-Indic or Latin, with "٫" "," or "." as the decimal mark. */
internal fun parseAmount(text: String): Double? {
    val t = text.trim().map { ch ->
        when (ch) { in '٠'..'٩' -> '0' + (ch - '٠'); in '۰'..'۹' -> '0' + (ch - '۰'); '٫', ',', '،' -> '.'; else -> ch }
    }.joinToString("")
    if (t.isEmpty() || t.count { it == '.' } > 1 || t.any { !it.isDigit() && it != '.' }) return null
    return t.toDoubleOrNull()
}

/** Formats an amount; with [halves] the value counts half units (3 → "١٫٥"). */
internal fun formatAmount(v: Int, halves: Boolean): String =
    if (!halves) ar(v) else if (v % 2 == 0) ar(v / 2) else ar(v / 2) + "٫٥"

/** Converts typed text to a stored amount, or null if it is not a valid amount in [range]. */
internal fun amountOf(text: String, range: IntRange, halves: Boolean): Int? {
    val x = parseAmount(text) ?: return null
    val v = if (halves) (x * 2).let { if (it != Math.floor(it)) return null else it.toInt() }
    else if (x != Math.floor(x)) return null else x.toInt()
    return v.takeIf { it in range }
}

/**
 * Free amount editor: the student types any amount (Arabic or Latin digits); − / + adjust it by [step].
 * Values outside [range] are shown in red and are not applied.
 */
@Composable
private fun Amount(
    label: String, key: String, value: Int, range: IntRange, unit: String, book: Int,
    invalid: MutableMap<String, Boolean>, step: Int = 1, halves: Boolean = false,
    hint: ((Int) -> String)? = null, auto: String? = null, onValue: (Int) -> Unit,
) {
    val hc = LocalHusunColors.current
    var text by remember(key) { mutableStateOf(formatAmount(value, halves)) }
    // Follow outside changes (e.g. «خطة الكتاب») without reformatting what the student is typing.
    LaunchedEffect(value) { if (amountOf(text, range, halves) != value) { text = formatAmount(value, halves); invalid[key] = false } }
    val typed = amountOf(text, range, halves)
    val error = typed == null
    fun set(v: Int) { val c = v.coerceIn(range); text = formatAmount(c, halves); invalid[key] = false; onValue(c) }

    Label(label)
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        com.alhusun.khamsa.ui.StepButton("−", "إنقاص: $label", (typed ?: value) > range.first) { set((typed ?: value) - step) }
        OutlinedTextField(
            text,
            { t ->
                // Show what is typed in Arabic-Indic digits, like the rest of the app.
                text = ar(t.take(6)).map { if (it == '.' || it == ',' || it == '،') '٫' else it }.joinToString("")
                val v = amountOf(text, range, halves)
                invalid[key] = v == null
                if (v != null) onValue(v)
            },
            Modifier.weight(1f).padding(horizontal = 8.dp).testTag("amount_$key"),
            singleLine = true, isError = error,
            textStyle = MaterialTheme.typography.titleMedium.copy(textAlign = TextAlign.Center, fontWeight = FontWeight.Bold),
            suffix = { Text(unit, color = hc.textSecondary) },
            keyboardOptions = KeyboardOptions(keyboardType = if (halves) KeyboardType.Decimal else KeyboardType.Number),
        )
        com.alhusun.khamsa.ui.StepButton("+", "زيادة: $label", (typed ?: value) < range.last) { set((typed ?: value) + step) }
    }
    if (error) Hint("اكتب رقمًا من ${formatAmount(range.first, halves)} إلى ${formatAmount(range.last, halves)}" + if (halves) " (صحيح أو بنصف)" else "", hc.missed)
    else {
        val ref = if (auto == null) (if (typed == book) "خطة الكتاب" else "الكتاب: ${formatAmount(book, halves)}")
            else (if (typed == book) "تلقائي: $auto" else "التلقائي: ${formatAmount(book, halves)}")
        val parts = listOfNotNull(hint?.invoke(typed!!), ref)
        Hint(parts.joinToString(" • "))
    }
}
