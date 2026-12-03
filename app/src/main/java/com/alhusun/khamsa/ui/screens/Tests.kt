package com.alhusun.khamsa.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.navigation.NavHostController
import com.alhusun.khamsa.data.TestSessionEntity
import com.alhusun.khamsa.domain.RecitationMatcher
import com.alhusun.khamsa.domain.RecitationMatcher.Status
import com.alhusun.khamsa.domain.TestBuilder
import com.alhusun.khamsa.quran.Ayah
import com.alhusun.khamsa.quran.QuranData
import com.alhusun.khamsa.quran.ar
import com.alhusun.khamsa.share.Dates
import com.alhusun.khamsa.share.SpeechInput
import com.alhusun.khamsa.ui.EmptyNote
import com.alhusun.khamsa.ui.Hafs
import com.alhusun.khamsa.ui.HusunTopBar
import com.alhusun.khamsa.ui.LocalContainer
import com.alhusun.khamsa.ui.LocalHusunColors
import com.alhusun.khamsa.ui.LocalProfile
import com.alhusun.khamsa.ui.LocalQuran
import com.alhusun.khamsa.ui.Pill
import com.alhusun.khamsa.ui.SectionCard
import com.alhusun.khamsa.ui.VSpace
import java.time.LocalDate
import kotlin.random.Random

enum class TestMode(val id: Int, val title: String, val description: String, val questions: Int) {
    RECITE(1, "اقرأ ويُصحَّح لك", "تظهر بداية آية فتقرؤها كاملة من حفظك بالميكروفون، فيُظهر التطبيق الأخطاء والكلمات الفائتة.", 5),
    COMPLETE(2, "أكمل الآية", "تظهر بداية الآية ويُخفى باقيها؛ أكملها كتابةً أو تلاوةً.", 5),
    CHOOSE(3, "اختر الآية التالية", "سؤال اختيار من متعدد: أي الآيات تأتي بعد هذه الآية؟", 5),
    RECALL(4, "إخفاء واستذكار", "تُخفى صفحة كاملة فتسمّعها من حفظك، ثم تُكشف لتراجع نفسك.", 1);

    companion object { fun of(id: Int) = entries.firstOrNull { it.id == id } ?: RECITE }
}

/** Result of one question. */
data class Outcome(val label: String, val page: Int, val score: Int, val mistakes: List<String>, val forceWeak: Boolean = false) {
    /** The page goes to the weak list when the answer failed, or when the student marked a mistake in it. */
    val weak: Boolean get() = score < PASS || forceWeak
}

private const val PASS = 80

/**
 * "الاختبار العشوائي" with four modes, using only the student's memorized pages. After each test:
 * score, mistakes, and pages with mistakes go to the weak-pages list. History is kept per student.
 */
@Composable
fun RandomTestScreen(nav: NavHostController) {
    val c = LocalContainer.current
    val p = LocalProfile.current
    val q = LocalQuran.current
    val memorized by remember(p.id) { c.repo.observeMemorized(p.id) }.collectAsState(initial = null)
    val history by remember(p.id) { c.repo.observeTestSessions(p.id) }.collectAsState(initial = emptyList())
    var mode by remember { mutableStateOf<TestMode?>(null) }
    var index by remember { mutableIntStateOf(0) }
    var seed by remember { mutableStateOf(System.nanoTime()) }
    val outcomes = remember { mutableStateListOf<Outcome>() }

    val pages = memorized?.map { it.page }?.sorted() ?: emptyList()
    val refs = remember(pages, q) { pages.flatMap { q.pageAyahs(it) }.map { TestBuilder.AyahRef(it.sura, it.ayah, it.page, it.text) } }

    Column(Modifier.fillMaxSize()) {
        HusunTopBar(mode?.title ?: "الاختبار العشوائي", onBack = if (mode != null) ({ mode = null; outcomes.clear(); index = 0 }) else null)
        if (memorized == null) return@Column
        if (pages.isEmpty()) { EmptyNote("احفظ بعض الصفحات أولًا، فالاختبار من محفوظك فقط"); return@Column }
        val m = mode
        when {
            m == null -> ModePicker(history, q) { picked -> mode = picked; index = 0; outcomes.clear(); seed = System.nanoTime() }
            index >= m.questions -> Summary(m, outcomes, q) { mode = null; outcomes.clear(); index = 0 }
            else -> {
                val rnd = remember(seed, index) { Random(seed + index * 7919L) }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (m.questions > 1) {
                        Text("السؤال ${ar(index + 1)} من ${ar(m.questions)}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        com.alhusun.khamsa.ui.GoldProgressBar(index.toFloat() / m.questions)
                    }
                    val next: (Outcome) -> Unit = { o -> outcomes += o; index++ }
                    when (m) {
                        TestMode.RECITE -> key2(seed, index) { ReciteQuestion(q, refs.random(rnd), next) }
                        TestMode.COMPLETE -> key2(seed, index) { CompleteQuestion(q, refs.random(rnd), rnd, next) }
                        TestMode.CHOOSE -> key2(seed, index) {
                            val question = remember { TestBuilder.nextVerse(refs, rnd) { a -> q.ayahOrNull(a.sura, a.ayah + 1)?.let { TestBuilder.AyahRef(it.sura, it.ayah, it.page, it.text) } } }
                            if (question == null) EmptyNote("تحتاج إلى حفظ صفحات أكثر لهذا النوع من الأسئلة") else ChooseQuestion(q, question, next)
                        }
                        TestMode.RECALL -> key2(seed, index) { RecallQuestion(q, pages.random(rnd), next) }
                    }
                }
            }
        }
    }
}

@Composable
private fun key2(a: Any, b: Any, content: @Composable () -> Unit) = androidx.compose.runtime.key(a, b) { content() }

/** Verse text followed by its number in ornate brackets (the ornament font renders the brackets cleanly). */
@Composable
fun ayahText(text: String, n: Int) = androidx.compose.ui.text.buildAnnotatedString {
    append("$text ")
    pushStyle(androidx.compose.ui.text.SpanStyle(fontFamily = com.alhusun.khamsa.ui.MushafOrnament, color = LocalHusunColors.current.gold))
    append("\uFD3F" + ar(n) + "\uFD3E")
    pop()
}

private fun label(q: QuranData, sura: Int, ayah: Int) = "${q.sura(sura).name} ${ar(ayah)}"

@Composable
private fun ModePicker(history: List<TestSessionEntity>, q: QuranData, onPick: (TestMode) -> Unit) {
    val hc = LocalHusunColors.current
    LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("الأسئلة من الصفحات التي حفظتها فقط. الصفحات التي تخطئ فيها تُضاف إلى «الصفحات الضعيفة».", color = hc.textSecondary, style = MaterialTheme.typography.bodyMedium) }
        items(TestMode.entries) { m ->
            SectionCard(Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(24.dp)).clickable { onPick(m) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    com.alhusun.khamsa.ui.IconCircle(
                        when (m) {
                            TestMode.RECITE -> androidx.compose.material.icons.Icons.Outlined.Mic
                            TestMode.COMPLETE -> androidx.compose.material.icons.Icons.Outlined.EditNote
                            TestMode.CHOOSE -> androidx.compose.material.icons.Icons.Outlined.Checklist
                            TestMode.RECALL -> androidx.compose.material.icons.Icons.Outlined.VisibilityOff
                        },
                        hc.fortressTint[(m.id - 1) % 5], size = 44.dp,
                    )
                    Column(Modifier.weight(1f).padding(start = 14.dp)) {
                        Text(m.title, style = MaterialTheme.typography.titleMedium)
                        Text(m.description, style = MaterialTheme.typography.bodyMedium, color = hc.textSecondary)
                    }
                    Icon(androidx.compose.material.icons.Icons.AutoMirrored.Outlined.KeyboardArrowLeft, null, tint = hc.textSecondary.copy(alpha = 0.6f))
                }
            }
        }
        if (history.isNotEmpty()) item { Text("سجل الاختبارات", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp)) }
        items(history.take(30), key = { it.id }) { h ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(TestMode.of(h.mode).title, fontWeight = FontWeight.Bold)
                    Text("${Dates.short(LocalDate.ofEpochDay(h.date))} • ${ar(h.correct)}/${ar(h.questions)}" +
                        if (h.weakPages.isNotBlank()) " • صفحات للمراجعة: " + h.weakPages.split(',').joinToString("، ") { ar(it) } else "", fontSize = 12.sp)
                }
                Pill("${ar(h.score)}٪", if (h.score >= PASS) hc.done else hc.missed)
            }
        }
    }
}

// ------------------------------------------------------------------ speech

/** Microphone button: asks for the mic permission, explains on-device vs system recognition, shows live text. */
@Composable
fun SpeechButton(label: String, onText: (String) -> Unit) {
    val context = LocalContext.current
    val c = LocalContainer.current
    val speech = remember { SpeechInput(context) }
    var listening by remember { mutableStateOf(false) }
    var partial by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var askConsent by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { speech.stop() } }
    fun begin() {
        error = null; partial = ""; listening = true
        speech.start(onPartial = { partial = it }, onResult = { listening = false; onText(it) }, onError = { listening = false; error = it })
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) begin() else error = "يلزم السماح باستخدام الميكروفون للتسميع" }
    if (!speech.available) {
        Text("التعرّف على الكلام غير متاح في هذا الجهاز، فاستخدم الكتابة أو التقييم الذاتي.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    Column {
        FilledTonalButton(onClick = {
            when {
                listening -> { speech.stop(); listening = false }
                !speech.onDevice && !c.prefs.allowSystemSpeech -> askConsent = true
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED -> begin()
                else -> permission.launch(Manifest.permission.RECORD_AUDIO)
            }
        }, Modifier.fillMaxWidth()) {
            Icon(if (listening) Icons.Outlined.Stop else Icons.Outlined.Mic, null)
            Text(if (listening) "  أنهيت التلاوة" else "  $label")
        }
        if (listening) Text(if (partial.isBlank()) "جارٍ الاستماع…" else partial, color = MaterialTheme.colorScheme.primary)
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp) }
        Text(if (speech.onDevice) "التعرّف على التلاوة يتم على جهازك دون إرسالها." else "يستخدم خدمة التعرّف على الكلام في النظام.",
            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (askConsent) AlertDialog(
        onDismissRequest = { askConsent = false },
        title = { Text("التعرّف على الكلام") },
        text = { Text("لا يتوفّر في جهازك تعرّف على الكلام يعمل دون إنترنت. يمكن استخدام خدمة النظام (مثل خدمة Google)، وقد تُرسَل تلاوتك إليها لتحويلها إلى نص. هل توافق؟ يمكنك بدلًا من ذلك الكتابة أو التقييم الذاتي.") },
        confirmButton = { TextButton(onClick = { askConsent = false; c.prefs.allowSystemSpeech = true }) { Text("موافق") } },
        dismissButton = { TextButton(onClick = { askConsent = false }) { Text("لا") } },
    )
}

/** Colored words: correct (green), wrong (red, with what was heard), missed (struck through). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MarkedWords(result: RecitationMatcher.Result) {
    val hc = LocalHusunColors.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        result.words.forEach { w ->
            val color = when (w.status) { Status.CORRECT -> hc.done; Status.WRONG -> hc.missed; Status.MISSED -> MaterialTheme.colorScheme.outline }
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(color.copy(alpha = 0.13f)).padding(horizontal = 4.dp)) {
                Text(w.word, fontFamily = Hafs, fontSize = 22.sp, color = color, textDecoration = if (w.status == Status.MISSED) TextDecoration.LineThrough else null)
                if (w.status == Status.WRONG && w.heard != null) Text("قلت: ${w.heard}", fontSize = 10.sp, color = hc.missed)
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
        Pill("صحيح ${ar(result.correct)}", hc.done)
        Pill("خطأ ${ar(result.words.count { it.status == Status.WRONG })}", hc.missed)
        Pill("فائت ${ar(result.words.count { it.status == Status.MISSED })}", MaterialTheme.colorScheme.outline)
    }
}

private fun mistakesOf(q: QuranData, sura: Int, ayah: Int, r: RecitationMatcher.Result) = r.mistakes.map { w ->
    "${label(q, sura, ayah)}: " + when (w.status) { Status.WRONG -> "«${w.word}» قلت «${w.heard}»"; else -> "فاتتك «${w.word}»" }
}

// ------------------------------------------------------------------ mode 1: recite and check

@Composable
private fun ReciteQuestion(q: QuranData, a: TestBuilder.AyahRef, next: (Outcome) -> Unit) {
    val hc = LocalHusunColors.current
    var result by remember { mutableStateOf<RecitationMatcher.Result?>(null) }
    var revealed by remember { mutableStateOf(false) }
    val start = RecitationMatcher.words(a.text).take(3).joinToString(" ")
    SectionCard {
        Text("اقرأ من حفظك الآية ${ar(a.ayah)} من سورة ${q.sura(a.sura).name} كاملة، وهي تبدأ بـ:", style = MaterialTheme.typography.titleMedium)
        Text("$start …", fontFamily = Hafs, fontSize = 24.sp, lineHeight = 44.sp)
    }
    SpeechButton("سمّع الآية") { heard -> result = RecitationMatcher.compare(a.text, heard) }
    result?.let { r ->
        SectionCard(accent = if (r.score >= PASS) hc.done else hc.missed) {
            Text("النتيجة: ${ar(r.score)}٪", fontWeight = FontWeight.Bold)
            MarkedWords(r)
        }
        Button(onClick = { next(Outcome(label(q, a.sura, a.ayah), a.page, r.score, mistakesOf(q, a.sura, a.ayah, r))) }, Modifier.fillMaxWidth()) { Text("التالي") }
    }
    if (result == null) {
        if (!revealed) TextButton(onClick = { revealed = true }) { Text("لا أستطيع التسميع الآن — أظهر الآية وقيّم نفسي") }
        else SelfCheck(a.text, a.ayah) { ok ->
            next(Outcome(label(q, a.sura, a.ayah), a.page, if (ok) 100 else 0, if (ok) emptyList() else listOf("${label(q, a.sura, a.ayah)}: أخطأت في التسميع")))
        }
    }
}

@Composable
private fun SelfCheck(text: String, ayah: Int, onAnswer: (Boolean) -> Unit) {
    val hc = LocalHusunColors.current
    SectionCard(accent = hc.gold) { Text(ayahText(text, ayah), fontFamily = Hafs, fontSize = 22.sp, lineHeight = 42.sp) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { onAnswer(true) }, Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = hc.done)) { Text("أصبت") }
        Button(onClick = { onAnswer(false) }, Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = hc.missed)) { Text("أخطأت") }
    }
}

// ------------------------------------------------------------------ mode 2: complete the verse

@Composable
private fun CompleteQuestion(q: QuranData, a: TestBuilder.AyahRef, rnd: Random, next: (Outcome) -> Unit) {
    val hc = LocalHusunColors.current
    val (shown, hidden) = remember { TestBuilder.split(a.text, rnd) }
    var input by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<RecitationMatcher.Result?>(null) }
    SectionCard {
        Text("أكمل الآية ${ar(a.ayah)} من سورة ${q.sura(a.sura).name}:", style = MaterialTheme.typography.titleMedium)
        Text("$shown …", fontFamily = Hafs, fontSize = 24.sp, lineHeight = 44.sp)
    }
    OutlinedTextField(input, { input = it }, label = { Text("اكتب تكملة الآية") }, modifier = Modifier.fillMaxWidth(), minLines = 2, enabled = result == null)
    if (result == null) {
        SpeechButton("أكمل بالتلاوة") { heard -> input = heard; result = RecitationMatcher.compare(hidden, heard) }
        Button(onClick = { result = RecitationMatcher.compare(hidden, input) }, Modifier.fillMaxWidth(), enabled = input.isNotBlank()) { Text("تحقّق") }
    }
    result?.let { r ->
        SectionCard(accent = if (r.score >= PASS) hc.done else hc.missed) {
            Text("النتيجة: ${ar(r.score)}٪", fontWeight = FontWeight.Bold)
            MarkedWords(r)
        }
        Button(onClick = { next(Outcome(label(q, a.sura, a.ayah), a.page, r.score, mistakesOf(q, a.sura, a.ayah, r))) }, Modifier.fillMaxWidth()) { Text("التالي") }
    }
}

// ------------------------------------------------------------------ mode 3: choose the next verse

@Composable
private fun ChooseQuestion(q: QuranData, question: TestBuilder.NextVerseQuestion, next: (Outcome) -> Unit) {
    val hc = LocalHusunColors.current
    var chosen by remember { mutableStateOf<Int?>(null) }
    val pr = question.prompt
    SectionCard {
        Text("ما الآية التي تأتي بعد قوله تعالى:", style = MaterialTheme.typography.titleMedium)
        Text(ayahText(pr.text, pr.ayah), fontFamily = Hafs, fontSize = 22.sp, lineHeight = 42.sp)
        Text("سورة ${q.sura(pr.sura).name}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    question.options.forEachIndexed { i, o ->
        val color = when {
            chosen == null -> MaterialTheme.colorScheme.outline
            i == question.answer -> hc.done
            i == chosen -> hc.missed
            else -> MaterialTheme.colorScheme.outline
        }
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).border(1.5.dp, color, RoundedCornerShape(14.dp))
                .background(if (chosen != null && (i == question.answer || i == chosen)) color.copy(alpha = 0.10f) else Color.Transparent)
                .clickable(enabled = chosen == null) { chosen = i }.padding(12.dp)
                .semantics { contentDescription = "خيار ${i + 1}" },
        ) {
            Text(o.text.split(' ').take(14).joinToString(" ") + if (o.text.split(' ').size > 14) " …" else "", fontFamily = Hafs, fontSize = 20.sp, lineHeight = 38.sp)
        }
    }
    chosen?.let { ch ->
        val ok = ch == question.answer
        val ans = question.options[question.answer]
        Text(if (ok) "أحسنت!" else "الصواب: ${label(q, ans.sura, ans.ayah)}", color = if (ok) hc.done else hc.missed, fontWeight = FontWeight.Bold)
        Button(onClick = {
            next(Outcome(label(q, ans.sura, ans.ayah), ans.page, if (ok) 100 else 0,
                if (ok) emptyList() else listOf("بعد ${label(q, pr.sura, pr.ayah)} اخترت آية خاطئة")))
        }, Modifier.fillMaxWidth()) { Text("التالي") }
    }
}

// ------------------------------------------------------------------ mode 4: hide and recall

@Composable
private fun RecallQuestion(q: QuranData, page: Int, next: (Outcome) -> Unit) {
    val hc = LocalHusunColors.current
    val ayahs = remember(page) { q.pageAyahs(page) }
    var revealed by remember { mutableStateOf(false) }
    var speechResult by remember { mutableStateOf<RecitationMatcher.Result?>(null) }
    val wrong = remember { mutableStateListOf<Ayah>() }
    SectionCard {
        Text("سمّع ${q.pageLabel(page)} من حفظك", style = MaterialTheme.typography.titleMedium)
        Text("الصفحة مخفية. تبدأ بالآية ${ar(ayahs.first().ayah)} من سورة ${q.sura(ayahs.first().sura).name}، وفيها ${ar(ayahs.size)} آيات.", fontSize = 14.sp)
    }
    if (!revealed) {
        Box(Modifier.fillMaxWidth().height(380.dp).clip(RoundedCornerShape(12.dp)).border(1.dp, hc.gold.copy(alpha = 0.5f), RoundedCornerShape(12.dp))) {
            MushafPage(q, page, highlight = null, selected = null, hidden = { true }) {}
        }
        SpeechButton("سمّع الصفحة") { heard ->
            val r = RecitationMatcher.compare(ayahs.joinToString(" ") { it.text }, heard)
            speechResult = r
            // Pre-mark ayahs where words were missed or wrong.
            var idx = 0
            wrong.clear()
            for (a in ayahs) {
                val n = RecitationMatcher.words(a.text).size
                if (r.words.subList(idx, minOf(r.words.size, idx + n)).any { it.status != Status.CORRECT }) wrong += a
                idx += n
            }
        }
        Button(onClick = { revealed = true }, Modifier.fillMaxWidth()) { Text("أظهر الصفحة للمراجعة") }
    } else {
        speechResult?.let { r -> SectionCard { Text("نتيجة التسميع الصوتي: ${ar(r.score)}٪", fontWeight = FontWeight.Bold); MarkedWords(r) } }
        Text("علّم الآيات التي أخطأت فيها:", fontWeight = FontWeight.Bold)
        ayahs.forEach { a ->
            Row(
                Modifier.fillMaxWidth().toggleable(value = a in wrong) { if (it) wrong.add(a) else wrong.remove(a) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(a in wrong, null)
                Text(ayahText(a.text, a.ayah), fontFamily = Hafs, fontSize = 19.sp, lineHeight = 36.sp, modifier = Modifier.weight(1f))
            }
        }
        Button(onClick = {
            val score = (ayahs.size - wrong.size) * 100 / ayahs.size
            next(Outcome(q.pageLabel(page), page, score, wrong.map { "${label(q, it.sura, it.ayah)}: خطأ في التسميع" }, forceWeak = wrong.isNotEmpty()))
        }, Modifier.fillMaxWidth()) { Text("إنهاء") }
    }
}

// ------------------------------------------------------------------ summary

@Composable
private fun Summary(mode: TestMode, outcomes: List<Outcome>, q: QuranData, onDone: () -> Unit) {
    val c = LocalContainer.current
    val p = LocalProfile.current
    val hc = LocalHusunColors.current
    var added by remember { mutableStateOf<List<Int>?>(null) }
    val score = if (outcomes.isEmpty()) 0 else outcomes.sumOf { it.score } / outcomes.size
    val correct = outcomes.count { it.score >= PASS }
    val weakPages = outcomes.filter { it.weak }.map { it.page }.toSet()
    LaunchedEffect(Unit) {
        val session = TestSessionEntity(profileId = p.id, date = LocalDate.now().toEpochDay(), mode = mode.id, score = score,
            questions = outcomes.size, correct = correct, mistakes = outcomes.flatMap { it.mistakes }.joinToString("\n"), weakPages = "")
        added = c.repo.saveTestSession(session, weakPages)
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionCard {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("النتيجة", style = MaterialTheme.typography.titleMedium)
                VSpace(8.dp)
                com.alhusun.khamsa.ui.ProgressRing(score / 100f, Modifier.size(132.dp), stroke = 11.dp) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${ar(score)}٪", style = MaterialTheme.typography.headlineMedium, color = if (score >= PASS) hc.done else hc.missed)
                        Text(if (score >= PASS) "ممتاز" else "تحتاج مراجعة", color = hc.textSecondary, fontSize = 12.sp)
                    }
                }
                VSpace(8.dp)
                Text("أجبت إجابة صحيحة عن ${ar(correct)} من ${ar(outcomes.size)}", color = hc.textSecondary)
            }
        }
        val mistakes = outcomes.flatMap { it.mistakes }
        SectionCard {
            Text("الأخطاء", style = MaterialTheme.typography.titleMedium)
            if (mistakes.isEmpty()) Text("لا أخطاء — ما شاء الله تبارك الله") else mistakes.forEach { Text("• $it") }
        }
        added?.let { list ->
            SectionCard(accent = hc.missed) {
                Text("الصفحات الضعيفة", style = MaterialTheme.typography.titleMedium)
                Text(if (weakPages.isEmpty()) "لم تُضَف صفحات." else "أُضيفت إلى قائمة الصفحات الضعيفة للمراجعة: " +
                    weakPages.sorted().joinToString("، ") { q.pageLabel(it) } + if (list.size < weakPages.size) " (بعضها كان فيها من قبل)" else "")
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            com.alhusun.khamsa.ui.SecondaryButton("اختبار آخر", onClick = onDone, modifier = Modifier.weight(1f))
        }
        VSpace(8.dp)
    }
}
