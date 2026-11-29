package com.alhusun.khamsa.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.alhusun.khamsa.audio.Reciters
import com.alhusun.khamsa.data.ProfileEntity
import com.alhusun.khamsa.data.TaskTimeEntity
import com.alhusun.khamsa.domain.PlanEngine
import com.alhusun.khamsa.notify.ReminderScheduler
import com.alhusun.khamsa.quran.ar
import com.alhusun.khamsa.share.Dates
import com.alhusun.khamsa.ui.IslamicPattern
import com.alhusun.khamsa.ui.LocalContainer
import com.alhusun.khamsa.ui.LocalQuran
import com.alhusun.khamsa.ui.VSpace
import com.alhusun.khamsa.ui.rememberLaunch
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(onDone: () -> Unit, onCancel: (() -> Unit)?) {
    val c = LocalContainer.current
    val q = LocalQuran.current
    val launch = rememberLaunch()
    var step by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf("") }
    var beginner by remember { mutableStateOf(true) }
    var knowsFirstPages by remember { mutableStateOf(true) }
    val priorJuz = remember { mutableStateListOf<Int>() }
    var priorFrom by remember { mutableStateOf("") }
    var priorTo by remember { mutableStateOf("") }
    var startPageText by remember { mutableStateOf("3") }
    var pace by remember { mutableIntStateOf(2) }
    var readingJuz by remember { mutableIntStateOf(2) }
    var reciter by remember { mutableStateOf(Reciters.DEFAULT) }
    var profileDraft by remember { mutableStateOf(ProfileEntity(name = "", startDate = LocalDate.now().toEpochDay())) }
    val times = remember { mutableStateListOf<TaskTimeEntity>().apply { addAll(ReminderScheduler.defaultTimes()) } }
    var saving by remember { mutableStateOf(false) }
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    fun priorPages(): Set<Int> {
        if (beginner) return emptySet()
        val s = HashSet<Int>()
        priorJuz.forEach { j -> s.addAll(q.juzPages(j)) }
        val a = priorFrom.toIntOrNull()
        val b = priorTo.toIntOrNull()
        if (a != null && b != null && a in 1..604 && b in a..604) s.addAll(a..b)
        return s
    }
    fun basePages(): Set<Int> = if (knowsFirstPages && (startPageText.toIntOrNull() ?: 3) == 3) setOf(1, 2) else emptySet()
    fun suggestedStart(): Int {
        val known = priorPages() + setOf(1, 2)
        return (3..604).firstOrNull { it !in known } ?: 1
    }

    val steps = 6
    Column(Modifier.fillMaxSize().imePadding()) {
        Box(Modifier.fillMaxWidth().height(150.dp).background(MaterialTheme.colorScheme.primary).statusBarsPadding()) {
            IslamicPattern(Modifier.fillMaxSize())
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("الحصون الخمسة", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                Text("خطة يومية لحفظ القرآن الكريم وإتقانه", color = Color(0xFFE8C872))
            }
        }
        LinearProgressIndicator(progress = { (step + 1f) / steps }, modifier = Modifier.fillMaxWidth())
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp)) {
            when (step) {
                0 -> {
                    Text("مرحبًا بك", style = MaterialTheme.typography.headlineSmall)
                    VSpace(8.dp)
                    Text("يطبّق هذا التطبيق طريقة «الحصون الخمسة» من كتاب «الحصون الخمسة لحفظ القرآن الكريم» للدكتور سعيد أبو العلا حمزة: حفظ صفحة يوميًا مع قراءة مستمرة واستماع وتحضير ومراجعة للقريب والبعيد، في نحو ١٠٠–١١٠ دقائق يوميًا.")
                    VSpace(16.dp)
                    OutlinedTextField(name, { name = it }, label = { Text("اسم الطالب") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    VSpace(8.dp)
                    Text("يُستخدم الاسم في الشهادات والتقارير فقط، ويبقى على جهازك.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                1 -> {
                    Text("ما مستواك الحالي؟", style = MaterialTheme.typography.headlineSmall)
                    VSpace(8.dp)
                    Choice("مبتدئ — أبدأ الحفظ من جديد", beginner) { beginner = true; startPageText = "3" }
                    Choice("أحفظ بعض الصفحات أو الأجزاء", !beginner) { beginner = false }
                    VSpace(12.dp)
                    if (!beginner) {
                        Text("اختر الأجزاء التي تحفظها:", style = MaterialTheme.typography.titleMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            (1..30).forEach { j ->
                                FilterChip(selected = j in priorJuz, onClick = {
                                    if (j in priorJuz) priorJuz.remove(j) else priorJuz.add(j)
                                    startPageText = suggestedStart().toString()
                                }, label = { Text(ar(j)) })
                            }
                        }
                        VSpace(8.dp)
                        Text("أو حدّد صفحات (اختياري):")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(priorFrom, { priorFrom = it.filter(Char::isDigit).take(3); startPageText = suggestedStart().toString() }, label = { Text("من صفحة") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                            OutlinedTextField(priorTo, { priorTo = it.filter(Char::isDigit).take(3); startPageText = suggestedStart().toString() }, label = { Text("إلى صفحة") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        }
                        Text("الصفحات المحفوظة: ${ar(priorPages().size)} صفحة — ستدخل في دورة المراجعة.", color = MaterialTheme.colorScheme.primary)
                        VSpace(12.dp)
                    }
                    Text("صفحة البدء في المصحف", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(startPageText, { startPageText = it.filter(Char::isDigit).take(3) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(),
                        supportingText = {
                            val p = startPageText.toIntOrNull()
                            Text(if (p != null && p in 1..604) q.pageLabel(p) + " — يبدأ الكتاب الحفظ من الصفحة ٣" else "أدخل رقمًا من ١ إلى ٦٠٤")
                        })
                    if ((startPageText.toIntOrNull() ?: 0) == 3) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { knowsFirstPages = !knowsFirstPages }) {
                        Checkbox(knowsFirstPages, { knowsFirstPages = it })
                        Text("أحفظ الفاتحة وأول البقرة (ص ١ و٢)")
                    }
                }
                2 -> {
                    Text("سرعة الحفظ اليومية", style = MaterialTheme.typography.headlineSmall)
                    Choice("نصف صفحة يوميًا", pace == 1) { pace = 1 }
                    Choice("صفحة واحدة يوميًا (الأصل في الكتاب)", pace == 2) { pace = 2 }
                    Choice("صفحتان يوميًا", pace == 4) { pace = 4 }
                    VSpace(16.dp)
                    Text("القراءة المستمرة (الحصن الأول)", style = MaterialTheme.typography.titleMedium)
                    Choice("جزءان يوميًا حدرًا — ختمة كل ١٥ يومًا (الأصل)", readingJuz == 2) { readingJuz = 2 }
                    Choice("جزء واحد يوميًا — ختمة شهرية", readingJuz == 1) { readingJuz = 1 }
                    VSpace(12.dp)
                    val start = startPageText.toIntOrNull()?.coerceIn(1, 604) ?: 3
                    val known = priorPages() + basePages()
                    val remaining = PlanEngine.memorizationSequence(start, known)
                    val days = (remaining.size * 2 + pace - 1) / pace
                    Text("سيكتمل الحفظ بإذن الله بعد ${ar(days)} يومًا تقريبًا — ${Dates.gregorian(LocalDate.now().plusDays((days - 1).toLong()))}", color = MaterialTheme.colorScheme.primary)
                }
                3 -> {
                    Text("القارئ المفضّل", style = MaterialTheme.typography.headlineSmall)
                    Text("للاستماع والتحضير الليلي. الافتراضي: الشيخ محمد صديق المنشاوي (مرتّل).", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    VSpace(8.dp)
                    Reciters.list.forEach { r -> Choice("${r.name} — ${r.style}", reciter == r.id) { reciter = r.id } }
                }
                4 -> {
                    Text("مواعيد المهام", style = MaterialTheme.typography.headlineSmall)
                    Text("لكل مهمة تذكير مستقل في وقتها. يمكنك ربطها بأوقات الصلاة (مثلًا: الحفظ بعد الفجر، المراجعة بعد العصر، التحضير الليلي قبل النوم).", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    VSpace(8.dp)
                    PrayerLocationEditor(profileDraft) { profileDraft = it }
                    VSpace(8.dp)
                    TaskTimesEditor(times, profileDraft) { i, t -> times[i] = t }
                }
                5 -> {
                    Text("التنبيهات", style = MaterialTheme.typography.headlineSmall)
                    Text("اسمح بالإشعارات حتى تصلك تذكيرات المهام حتى والتطبيق مغلق.")
                    VSpace(12.dp)
                    Button(onClick = {
                        if (Build.VERSION.SDK_INT >= 33) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }, enabled = Build.VERSION.SDK_INT >= 33) { Text(if (Build.VERSION.SDK_INT >= 33) "السماح بالإشعارات" else "الإشعارات مفعّلة") }
                    VSpace(8.dp)
                    ExactAlarmButton()
                    VSpace(16.dp)
                    Text("ملخّص", style = MaterialTheme.typography.titleMedium)
                    Text("الاسم: ${name.ifBlank { "طالب" }}")
                    Text("صفحة البدء: ${q.pageLabel(startPageText.toIntOrNull()?.coerceIn(1, 604) ?: 3)}")
                    Text("السرعة: " + when (pace) { 1 -> "نصف صفحة"; 4 -> "صفحتان"; else -> "صفحة" } + " يوميًا")
                    Text("القارئ: ${Reciters.label(reciter)}")
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            if (step > 0) OutlinedButton(onClick = { step-- }) { Text("السابق") }
            else if (onCancel != null) TextButton(onClick = onCancel) { Text("إلغاء") } else Spacer(Modifier)
            Button(
                enabled = !saving && when (step) { 0 -> name.isNotBlank(); 1 -> (startPageText.toIntOrNull() ?: 0) in 1..604; else -> true },
                onClick = {
                    if (step < steps - 1) step++ else {
                        saving = true
                        launch {
                            val start = startPageText.toInt().coerceIn(1, 604)
                            val today = LocalDate.now()
                            val profile = profileDraft.copy(
                                name = name.trim(), startDate = today.toEpochDay(), level = if (beginner) "beginner" else "some",
                                startPage = start, halfPagesPerDay = pace, readingJuzPerDay = readingJuz, reciter = reciter,
                            )
                            val pid = c.repo.createProfile(profile, priorPages(), basePages(), times.toList())
                            c.repo.ensureDay(pid, today)
                            c.scheduler.rescheduleAll()
                            onDone()
                        }
                    }
                },
            ) { Text(if (step < steps - 1) "التالي" else "ابدأ على بركة الله") }
        }
    }
}

@Composable
fun Choice(text: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(12.dp))
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .clickable(onClick = onClick).padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected, onClick)
        Text(text)
    }
}
