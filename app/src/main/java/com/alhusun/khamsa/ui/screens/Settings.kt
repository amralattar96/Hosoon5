package com.alhusun.khamsa.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.navigation.NavHostController
import com.alhusun.khamsa.audio.Reciters
import com.alhusun.khamsa.data.Backup
import com.alhusun.khamsa.data.BackupFile
import com.alhusun.khamsa.data.ProfileEntity
import com.alhusun.khamsa.data.SyncClient
import com.alhusun.khamsa.data.TaskTimeEntity
import com.alhusun.khamsa.domain.CITIES
import com.alhusun.khamsa.domain.PRAYER_NAMES
import com.alhusun.khamsa.domain.PrayerMethod
import com.alhusun.khamsa.domain.PrayerTimes
import com.alhusun.khamsa.domain.TaskType
import com.alhusun.khamsa.quran.ar
import com.alhusun.khamsa.share.Sharing
import com.alhusun.khamsa.ui.HusunTopBar
import com.alhusun.khamsa.ui.LocalContainer
import com.alhusun.khamsa.ui.LocalProfile
import com.alhusun.khamsa.ui.LocalQuran
import com.alhusun.khamsa.ui.SectionCard
import com.alhusun.khamsa.ui.VSpace
import com.alhusun.khamsa.ui.rememberLaunch
import com.alhusun.khamsa.work.AudioStore
import com.alhusun.khamsa.work.DownloadWorker
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter

fun hhmm(minute: Int) = ar("%02d:%02d".format(minute / 60, minute % 60))

// ------------------------------------------------------------------ more menu

@Composable
fun MoreScreen(nav: NavHostController) {
    val c = LocalContainer.current
    val p = LocalProfile.current
    val context = LocalContext.current
    val launch = rememberLaunch()
    Column(Modifier.fillMaxSize()) {
        HusunTopBar("المزيد")
        Column(Modifier.verticalScroll(rememberScrollState())) {
            MenuItem(Icons.Filled.EmojiEvents, "الأوسمة والشهادات") { nav.navigate("badges") }
            MenuItem(Icons.Filled.Warning, "الصفحات الضعيفة") { nav.navigate("weak") }
            MenuItem(Icons.Filled.Quiz, "اختبار عشوائي من المحفوظ") { nav.navigate("test") }
            MenuItem(Icons.Filled.Mic, "تسجيلات تلاوتي") { nav.navigate("recordings") }
            MenuItem(Icons.Filled.Groups, "الحلقة") { nav.navigate("halaqa") }
            MenuItem(Icons.Filled.Share, "مشاركة تقرير أسبوعي مع المعلّم أو الوالدين") { launch { Sharing.shareText(context, Sharing.weeklyReport(c.repo, p.id)) } }
            HorizontalDivider()
            MenuItem(Icons.Filled.Alarm, "مواعيد المهام والتنبيهات") { nav.navigate("times") }
            MenuItem(Icons.Filled.CloudDownload, "تنزيل التلاوات للاستماع دون اتصال") { nav.navigate("downloads") }
            MenuItem(Icons.Filled.People, "الطلاب (ملفات متعددة)") { nav.navigate("profiles") }
            MenuItem(Icons.Filled.AccountCircle, "النسخ الاحتياطي والحساب والمزامنة") { nav.navigate("account") }
            MenuItem(Icons.Filled.Settings, "الإعدادات") { nav.navigate("settings") }
        }
    }
}

@Composable
private fun MenuItem(icon: ImageVector, title: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Text(title, Modifier.weight(1f).padding(start = 16.dp), style = MaterialTheme.typography.bodyLarge)
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, null, tint = MaterialTheme.colorScheme.outline)
    }
}

// ------------------------------------------------------------------ settings

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(nav: NavHostController) {
    val c = LocalContainer.current
    val p = LocalProfile.current
    val q = LocalQuran.current
    val launch = rememberLaunch()
    val tick by c.prefs.changes.collectAsState()
    var name by remember(p.id) { mutableStateOf(p.name) }
    var addJuz by remember { mutableStateOf(false) }
    var about by remember { mutableStateOf(false) }
    var editionConfirm by remember { mutableStateOf<Int?>(null) }
    fun save(np: ProfileEntity) = launch { c.repo.updateProfile(np); c.scheduler.rescheduleAll() }

    Column(Modifier.fillMaxSize()) {
        HusunTopBar("الإعدادات", onBack = { nav.popBackStack() })
        Column(Modifier.verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionCard {
                Text("الطالب: ${p.name}", style = MaterialTheme.typography.titleMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(name, { name = it }, label = { Text("الاسم") }, singleLine = true, modifier = Modifier.weight(1f))
                    TextButton(onClick = { if (name.isNotBlank()) save(p.copy(name = name.trim())) }) { Text("حفظ") }
                }
                VSpace(8.dp)
                Text("سرعة الحفظ اليومية", fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1 to "نصف صفحة", 2 to "صفحة", 4 to "صفحتان").forEach { (v, l) ->
                        FilterChip(p.halfPagesPerDay == v, { save(p.copy(halfPagesPerDay = v)) }, label = { Text(l) })
                    }
                }
                Text("يُعاد حساب خطة اليوم والجدول وتاريخ الختم تلقائيًا.", fontSize = 12.sp)
                VSpace(8.dp)
                Text("القراءة المستمرة (الحصن الأول)", fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(p.readingJuzPerDay == 2, { save(p.copy(readingJuzPerDay = 2)) }, label = { Text("جزءان يوميًا") })
                    FilterChip(p.readingJuzPerDay == 1, { save(p.copy(readingJuzPerDay = 1)) }, label = { Text("جزء يوميًا (ختمة شهرية)") })
                }
                VSpace(8.dp)
                Text("يوم الأنبوب الأول لمراجعة البعيد (والأسبوع يبدأ منه)", fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY, DayOfWeek.MONDAY, DayOfWeek.FRIDAY).forEach { d ->
                        FilterChip(p.firstTubeDay == d.value, { save(p.copy(firstTubeDay = d.value)) }, label = { Text(WEEKDAYS_AR[d]!!) })
                    }
                }
                Text("الكتاب يبدأ بالسبت ثم الأحد وهكذا.", fontSize = 12.sp)
                VSpace(8.dp)
                Text("القارئ", fontWeight = FontWeight.Bold)
                var reciterMenu by remember { mutableStateOf(false) }
                OutlinedButton(onClick = { reciterMenu = true }) { Text(Reciters.label(p.reciter)) }
                if (reciterMenu) AlertDialog(
                    onDismissRequest = { reciterMenu = false }, title = { Text("اختر القارئ") },
                    text = { LazyColumn { items(Reciters.list) { r -> Choice("${r.name} — ${r.style}", r.id == p.reciter) { reciterMenu = false; save(p.copy(reciter = r.id)) } } } },
                    confirmButton = { TextButton(onClick = { reciterMenu = false }) { Text("إغلاق") } },
                )
                VSpace(8.dp)
                Text("التذكير الثاني اللطيف بعد: ${if (p.followUpMinutes == 0) "متوقف" else "${ar(p.followUpMinutes)} دقيقة"}", fontWeight = FontWeight.Bold)
                Slider(p.followUpMinutes.toFloat(), { }, onValueChangeFinished = {}, valueRange = 0f..120f, steps = 7, enabled = false, modifier = Modifier.height(0.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(0, 20, 30, 45, 60, 90).forEach { m -> FilterChip(p.followUpMinutes == m, { save(p.copy(followUpMinutes = m)) }, label = { Text(if (m == 0) "بدون" else ar(m)) }) }
                }
                VSpace(8.dp)
                FilledTonalButton(onClick = { addJuz = true }) { Text("إضافة صفحات/أجزاء حفظتها خارج الخطة") }
            }
            SectionCard {
                Text("العرض", style = MaterialTheme.typography.titleMedium)
                Text("المظهر", fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0 to "حسب الجهاز", 1 to "نهاري", 2 to "ليلي").forEach { (v, l) -> FilterChip(c.prefs.theme == v, { c.prefs.theme = v }, label = { Text(l) }) }
                }
                Text("حجم خط المصحف في وضع النص: ${ar((c.prefs.textScale * 100).toInt())}٪", fontWeight = FontWeight.Bold)
                Slider(c.prefs.textScale, { c.prefs.textScale = it }, valueRange = 0.8f..2.2f)
                Text("طبعة مصحف المدينة", fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(c.prefs.mushafEdition == 2, { if (c.prefs.mushafEdition != 2) editionConfirm = 2 }, label = { Text("الطبعة الحديثة (مجمع الملك فهد)") })
                    FilterChip(c.prefs.mushafEdition == 1, { if (c.prefs.mushafEdition != 1) editionConfirm = 1 }, label = { Text("طبعة ١٤٠٥هـ") })
                }
                Text("الطبعتان ٦٠٤ صفحات وتختلفان في بداية ١٩ صفحة في الأجزاء الأخيرة. اختر الطبعة التي تحفظ منها.", fontSize = 12.sp)
                tick.hashCode()
            }
            SectionCard {
                Text("التنبيهات الدقيقة", style = MaterialTheme.typography.titleMedium)
                ExactAlarmButton()
            }
            OutlinedButton(onClick = { about = true }, Modifier.fillMaxWidth()) { Icon(Icons.Filled.Info, null); Text("  عن التطبيق والمصادر والخصوصية") }
        }
    }
    if (addJuz) AddPagesDialog(onDismiss = { addJuz = false }) { pages -> addJuz = false; launch { c.repo.addPriorPages(p.id, pages) } }
    editionConfirm?.let { ed ->
        AlertDialog(
            onDismissRequest = { editionConfirm = null },
            title = { Text("تغيير طبعة المصحف") },
            text = { Text("ستُعرض الصفحات حسب الطبعة المختارة. أرقام الصفحات المحفوظة تبقى كما هي.") },
            confirmButton = { TextButton(onClick = { editionConfirm = null; c.prefs.mushafEdition = ed }) { Text("تغيير") } },
            dismissButton = { TextButton(onClick = { editionConfirm = null }) { Text("إلغاء") } },
        )
    }
    if (about) AlertDialog(
        onDismissRequest = { about = false },
        title = { Text("الحصون الخمسة") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("تطبيق مجاني بلا إعلانات لتطبيق طريقة «الحصون الخمسة لحفظ القرآن الكريم» للدكتور سعيد أبو العلا حمزة.")
                VSpace(8.dp)
                Text("المصادر", fontWeight = FontWeight.Bold)
                Text("• نص المصحف: الرسم العثماني برواية حفص من مجمع الملك فهد لطباعة المصحف الشريف، بخط «KFGQPC Uthmanic Hafs».")
                Text("• تقسيم الصفحات والأسطر: مصحف المدينة ٦٠٤ صفحات × ١٥ سطرًا (بيانات Quran.com)، وبيانات السور من Tanzil.net.")
                Text("• التلاوات: everyayah.com — الافتراضي الشيخ محمد صديق المنشاوي (مرتّل).")
                Text("• عدد صفحات المصحف: ${ar(q.ayahs.last().page)}")
                VSpace(8.dp)
                Text("الخصوصية", fontWeight = FontWeight.Bold)
                Text("لا إعلانات ولا تتبّع ولا أدوات تحليل. كل التقدّم والتسجيلات على جهازك. لا يُرسل شيء إلا إذا أنشأت حسابًا على خادم مزامنة تختاره، وحينها تُرفع بيانات التقدّم فقط دون التسجيلات الصوتية.")
            }
        },
        confirmButton = { TextButton(onClick = { about = false }) { Text("إغلاق") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddPagesDialog(onDismiss: () -> Unit, onAdd: (Set<Int>) -> Unit) {
    val q = LocalQuran.current
    val juz = remember { mutableStateListOf<Int>() }
    var from by remember { mutableStateOf("") }
    var to by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("صفحات محفوظة سابقًا") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("تدخل هذه الصفحات في دورة المراجعة، وتُحتسب الأوسمة تلقائيًا.")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    (1..30).forEach { j -> FilterChip(j in juz, { if (j in juz) juz.remove(j) else juz.add(j) }, label = { Text(ar(j)) }) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(from, { from = it.filter(Char::isDigit).take(3) }, label = { Text("من ص") }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    OutlinedTextField(to, { to = it.filter(Char::isDigit).take(3) }, label = { Text("إلى ص") }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val s = HashSet<Int>()
                juz.forEach { s.addAll(q.juzPages(it)) }
                val a = from.toIntOrNull(); val b = to.toIntOrNull()
                if (a != null && b != null && a in 1..604 && b in a..604) s.addAll(a..b)
                onAdd(s)
            }) { Text("إضافة") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } },
    )
}

@Composable
fun ExactAlarmButton() {
    val c = LocalContainer.current
    val context = LocalContext.current
    var exact by remember { mutableStateOf(c.scheduler.canExact()) }
    LaunchedEffect(Unit) { exact = c.scheduler.canExact() }
    if (Build.VERSION.SDK_INT >= 31) {
        Text(if (exact) "التنبيهات في وقتها بالضبط مفعّلة ✓" else "للحصول على التذكير في الدقيقة المحددة بالضبط، اسمح بالمنبّهات الدقيقة.", fontSize = 13.sp)
        if (!exact) OutlinedButton(onClick = {
            context.startActivity(Intent(AndroidSettings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }) { Text("السماح بالمنبّهات الدقيقة") }
    } else Text("التنبيهات في وقتها بالضبط مفعّلة ✓", fontSize = 13.sp)
}

// ------------------------------------------------------------------ reminder times

@Composable
fun ReminderTimesScreen(nav: NavHostController) {
    val c = LocalContainer.current
    val p = LocalProfile.current
    val launch = rememberLaunch()
    val stored by remember(p.id) { c.db.taskTimes().observe(p.id) }.collectAsState(initial = null)
    val times = remember { mutableStateListOf<TaskTimeEntity>() }
    var draft by remember(p.id) { mutableStateOf(p) }
    LaunchedEffect(stored) {
        stored?.let { s ->
            times.clear()
            val byType = s.associateBy { it.type }
            times.addAll(com.alhusun.khamsa.notify.ReminderScheduler.defaultTimes().map { d -> byType[d.type] ?: d.copy(profileId = p.id) })
        }
    }
    Column(Modifier.fillMaxSize()) {
        HusunTopBar("مواعيد المهام", onBack = { nav.popBackStack() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(12.dp)) {
            Text("لكل مهمة تذكير مستقل يصل حتى والتطبيق مغلق، وتذكير ثانٍ لطيف إذا لم تُنجز. لا تصل التذكيرات في وقت واحد: يُفصل بينها ٣ دقائق على الأقل.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            VSpace(8.dp)
            PrayerLocationEditor(draft) { draft = it }
            VSpace(8.dp)
            TaskTimesEditor(times, draft) { i, t -> times[i] = t }
            VSpace(8.dp)
            ExactAlarmButton()
        }
        Button(onClick = {
            launch {
                c.repo.updateProfile(draft, regenerateToday = false)
                c.db.taskTimes().upsertAll(times.map { it.copy(profileId = p.id) })
                c.scheduler.rescheduleAll()
                nav.popBackStack()
            }
        }, Modifier.fillMaxWidth().padding(16.dp)) { Text("حفظ المواعيد") }
    }
}

/** Editor for the reminder of each task: on/off, fixed time or relative to a prayer, alarm or notification. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskTimesEditor(times: List<TaskTimeEntity>, profile: ProfileEntity, onChange: (Int, TaskTimeEntity) -> Unit) {
    val hasLocation = profile.prayerLat != 0.0 || profile.prayerLng != 0.0
    val prayerToday = remember(profile.prayerLat, profile.prayerLng, profile.prayerMethod, profile.asrHanafi) {
        if (hasLocation) PrayerTimes.compute(LocalDate.now(), profile.prayerLat, profile.prayerLng, PrayerMethod.of(profile.prayerMethod), profile.asrHanafi) else null
    }
    var editing by remember { mutableStateOf<Int?>(null) }
    times.forEachIndexed { i, t ->
        val type = TaskType.of(t.type)
        SectionCard(Modifier.padding(vertical = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(type.title, fontWeight = FontWeight.Bold)
                    val effective = if (t.mode == 1 && prayerToday != null) Math.floorMod(prayerToday[t.prayer] + t.offsetMinutes, 1440) else t.minuteOfDay
                    Text(
                        if (t.mode == 1) "${if (t.offsetMinutes >= 0) "بعد" else "قبل"} ${PRAYER_NAMES[t.prayer]} بـ${ar(kotlin.math.abs(t.offsetMinutes))} دقيقة" + (if (prayerToday != null) " (اليوم ${hhmm(effective)})" else " — حدّد مدينتك")
                        else "الساعة ${hhmm(t.minuteOfDay)}",
                        fontSize = 13.sp, color = MaterialTheme.colorScheme.primary,
                    )
                }
                Switch(t.enabled, { onChange(i, t.copy(enabled = it)) })
            }
            if (t.enabled) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(t.mode == 0, { onChange(i, t.copy(mode = 0)) }, label = { Text("وقت محدد") })
                FilterChip(t.mode == 1, { onChange(i, t.copy(mode = 1)) }, label = { Text("مرتبط بالصلاة") })
                FilterChip(t.alarmStyle, { onChange(i, t.copy(alarmStyle = !t.alarmStyle)) }, label = { Text(if (t.alarmStyle) "منبّه" else "إشعار") })
                TextButton(onClick = { editing = i }) { Text("تعديل الوقت") }
            }
        }
    }
    editing?.let { i ->
        val t = times[i]
        if (t.mode == 0) TimePickDialog(t.minuteOfDay, onDismiss = { editing = null }) { m -> onChange(i, t.copy(minuteOfDay = m)); editing = null }
        else PrayerOffsetDialog(t, onDismiss = { editing = null }) { nt -> onChange(i, nt); editing = null }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun TimePickDialog(minute: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val state = rememberTimePickerState(initialHour = minute / 60, initialMinute = minute % 60, is24Hour = false)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("اختر الوقت") },
        text = {
            androidx.compose.runtime.CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) { TimeInput(state) }
        },
        confirmButton = { TextButton(onClick = { onPick(state.hour * 60 + state.minute) }) { Text("موافق") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PrayerOffsetDialog(t: TaskTimeEntity, onDismiss: () -> Unit, onOk: (TaskTimeEntity) -> Unit) {
    var prayer by remember { mutableIntStateOf(t.prayer) }
    var before by remember { mutableStateOf(t.offsetMinutes < 0) }
    var minutes by remember { mutableStateOf(kotlin.math.abs(t.offsetMinutes).toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("الربط بالصلاة") },
        text = {
            Column {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    PRAYER_NAMES.forEachIndexed { idx, n -> FilterChip(prayer == idx, { prayer = idx }, label = { Text(n) }) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(!before, { before = false }, label = { Text("بعدها") })
                    FilterChip(before, { before = true }, label = { Text("قبلها") })
                }
                OutlinedTextField(minutes, { minutes = it.filter(Char::isDigit).take(3) }, label = { Text("بكم دقيقة") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
            }
        },
        confirmButton = {
            TextButton(onClick = { val m = minutes.toIntOrNull() ?: 0; onOk(t.copy(prayer = prayer, offsetMinutes = if (before) -m else m)) }) { Text("موافق") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } },
    )
}

/** Choose a city (or coordinates) and calculation method for prayer-linked reminders. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PrayerLocationEditor(p: ProfileEntity, onChange: (ProfileEntity) -> Unit) {
    var pick by remember { mutableStateOf(false) }
    SectionCard {
        Text("أوقات الصلاة (للربط بالصلاة)", fontWeight = FontWeight.Bold)
        val has = p.prayerLat != 0.0 || p.prayerLng != 0.0
        if (has) {
            val t = PrayerTimes.compute(LocalDate.now(), p.prayerLat, p.prayerLng, PrayerMethod.of(p.prayerMethod), p.asrHanafi)
            Text("${p.prayerCity.ifBlank { "موقع مخصّص" }} — ${PrayerMethod.of(p.prayerMethod).label}", fontSize = 13.sp)
            if (t != null) Text(PRAYER_NAMES.indices.joinToString(" • ") { "${PRAYER_NAMES[it]} ${hhmm(t[it])}" }, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
        } else Text("لم تُحدَّد المدينة — تُستخدم الأوقات الثابتة.", fontSize = 13.sp)
        TextButton(onClick = { pick = true }) { Text(if (has) "تغيير المدينة" else "اختيار المدينة") }
    }
    if (pick) {
        var lat by remember { mutableStateOf(if (p.prayerLat != 0.0) p.prayerLat.toString() else "") }
        var lng by remember { mutableStateOf(if (p.prayerLng != 0.0) p.prayerLng.toString() else "") }
        var method by remember { mutableStateOf(PrayerMethod.of(p.prayerMethod)) }
        var hanafi by remember { mutableStateOf(p.asrHanafi) }
        AlertDialog(
            onDismissRequest = { pick = false },
            title = { Text("المدينة وطريقة الحساب") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        CITIES.forEach { city ->
                            FilterChip(p.prayerCity == city.name, {
                                onChange(p.copy(prayerCity = city.name, prayerLat = city.lat, prayerLng = city.lng, prayerMethod = city.method.name)); pick = false
                            }, label = { Text(city.name) })
                        }
                    }
                    VSpace(8.dp)
                    Text("أو أدخل الإحداثيات:", fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(lat, { lat = it }, label = { Text("خط العرض") }, modifier = Modifier.weight(1f), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                        OutlinedTextField(lng, { lng = it }, label = { Text("خط الطول") }, modifier = Modifier.weight(1f), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    }
                    Text("طريقة الحساب:", fontWeight = FontWeight.Bold)
                    PrayerMethod.entries.forEach { m -> Choice(m.label, method == m) { method = m } }
                    Row(verticalAlignment = Alignment.CenterVertically) { Switch(hanafi, { hanafi = it }); Text("  العصر على المذهب الحنفي") }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val a = lat.toDoubleOrNull(); val b = lng.toDoubleOrNull()
                    onChange(if (a != null && b != null && a in -90.0..90.0 && b in -180.0..180.0)
                        p.copy(prayerCity = "", prayerLat = a, prayerLng = b, prayerMethod = method.name, asrHanafi = hanafi)
                    else p.copy(prayerMethod = method.name, asrHanafi = hanafi))
                    pick = false
                }) { Text("حفظ") }
            },
            dismissButton = { TextButton(onClick = { pick = false }) { Text("إلغاء") } },
        )
    }
}

// ------------------------------------------------------------------ downloads

@Composable
fun DownloadsScreen(nav: NavHostController) {
    val c = LocalContainer.current
    val p = LocalProfile.current
    val q = LocalQuran.current
    val context = LocalContext.current
    var reciter by remember { mutableStateOf(p.reciter) }
    val works by remember(reciter) { WorkManager.getInstance(context).getWorkInfosByTagFlow("reciter:$reciter") }.collectAsState(initial = emptyList())
    var refresh by remember { mutableIntStateOf(0) }
    val running = works.any { it.state == WorkInfo.State.RUNNING || it.state == WorkInfo.State.ENQUEUED }
    val status = remember(reciter, refresh, works.map { it.state }) { (1..30).map { AudioStore.juzStatus(context, q, reciter, it) } }
    LaunchedEffect(running) { while (running) { kotlinx.coroutines.delay(2000); refresh++ } }
    Column(Modifier.fillMaxSize()) {
        HusunTopBar("تنزيل التلاوات", onBack = { nav.popBackStack() })
        LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
                Text("نزّل التلاوة لتعمل دون اتصال. بدون تنزيل تُشغَّل التلاوة من الإنترنت.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                var menu by remember { mutableStateOf(false) }
                OutlinedButton(onClick = { menu = true }) { Text(Reciters.label(reciter)) }
                if (menu) AlertDialog(
                    onDismissRequest = { menu = false }, title = { Text("القارئ") },
                    text = { LazyColumn { items(Reciters.list) { r -> Choice("${r.name} — ${r.style}", r.id == reciter) { reciter = r.id; menu = false } } } },
                    confirmButton = { TextButton(onClick = { menu = false }) { Text("إغلاق") } },
                )
                val total = status.sumOf { it.second }
                val have = status.sumOf { it.first }
                Text("المنزَّل: ${ar(have)} من ${ar(total)} آية • ${ar(AudioStore.sizeBytes(context, reciter) / (1024 * 1024))} م.ب", fontWeight = FontWeight.Bold)
                LinearProgressIndicator(progress = { if (total == 0) 0f else have.toFloat() / total }, Modifier.fillMaxWidth().padding(vertical = 4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { DownloadWorker.enqueue(context, reciter, (1..30).toList().toIntArray()) }, enabled = !running) { Text("تنزيل القرآن كاملًا") }
                    if (running) OutlinedButton(onClick = { WorkManager.getInstance(context).cancelAllWorkByTag("reciter:$reciter") }) { Text("إيقاف") }
                }
                works.firstOrNull { it.state == WorkInfo.State.RUNNING }?.progress?.let { pr ->
                    val d = pr.getInt(DownloadWorker.KEY_DONE, 0); val t = pr.getInt(DownloadWorker.KEY_TOTAL, 0)
                    if (t > 0) Text("جارٍ التنزيل: ${ar(d)} / ${ar(t)}", color = MaterialTheme.colorScheme.primary)
                }
            }
            items((1..30).toList()) { j ->
                val (have, total) = status[j - 1]
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("الجزء ${ar(j)}", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                    Text(if (have == total) "منزَّل ✓" else "${ar(have)}/${ar(total)}", Modifier.padding(horizontal = 8.dp), fontSize = 13.sp)
                    if (have < total) TextButton(onClick = { DownloadWorker.enqueue(context, reciter, intArrayOf(j)) }) { Text("تنزيل") }
                    else TextButton(onClick = { AudioStore.deleteJuz(context, q, reciter, j); refresh++ }) { Text("حذف") }
                }
            }
        }
    }
    c.hashCode()
}

// ------------------------------------------------------------------ profiles

@Composable
fun ProfilesScreen(nav: NavHostController) {
    val c = LocalContainer.current
    val active = LocalProfile.current
    val launch = rememberLaunch()
    val profiles by c.repo.observeProfiles().collectAsState(initial = emptyList())
    var delete by remember { mutableStateOf<ProfileEntity?>(null) }
    Column(Modifier.fillMaxSize()) {
        HusunTopBar("الطلاب", onBack = { nav.popBackStack() })
        LazyColumn(Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item { Text("يمكن لجهاز واحد متابعة أكثر من طالب (مثل أب يتابع أبناءه). لكل طالب خطته وتذكيراته وتقدّمه.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(profiles, key = { it.id }) { pr ->
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(pr.name + if (pr.id == active.id) " ✓" else "", style = MaterialTheme.typography.titleMedium)
                            Text("بدأ ${com.alhusun.khamsa.share.Dates.gregorian(LocalDate.ofEpochDay(pr.startDate))}", fontSize = 12.sp)
                        }
                        if (pr.id != active.id) TextButton(onClick = { c.prefs.activeProfile = pr.id; nav.popBackStack("home", false) }) { Text("تبديل") }
                        if (profiles.size > 1) TextButton(onClick = { delete = pr }) { Text("حذف") }
                    }
                }
            }
        }
        Button(onClick = { nav.navigate("onboarding") }, Modifier.fillMaxWidth().padding(16.dp)) { Text("إضافة طالب") }
    }
    delete?.let { pr ->
        AlertDialog(
            onDismissRequest = { delete = null },
            title = { Text("حذف ${pr.name}؟") },
            text = { Text("سيُحذف تقدّم هذا الطالب وتسجيلاته نهائيًا من الجهاز. خذ نسخة احتياطية أولًا إن أردت.") },
            confirmButton = { TextButton(onClick = { delete = null; launch { c.repo.deleteProfile(pr.id); c.scheduler.rescheduleAll() } }) { Text("حذف") } },
            dismissButton = { TextButton(onClick = { delete = null }) { Text("إلغاء") } },
        )
    }
}

// ------------------------------------------------------------------ account, backup & sync

@Composable
fun AccountScreen(nav: NavHostController) {
    val c = LocalContainer.current
    val context = LocalContext.current
    val launch = rememberLaunch()
    val tick by c.prefs.changes.collectAsState()
    var message by remember { mutableStateOf<String?>(null) }
    var pendingRestore by remember { mutableStateOf<BackupFile?>(null) }
    var server by remember { mutableStateOf(c.prefs.serverUrl) }
    var user by remember { mutableStateOf(c.prefs.username) }
    var pass by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) launch {
            runCatching { context.contentResolver.openOutputStream(uri)!!.use { Backup.export(c.db, it) } }
                .onSuccess { message = "تم حفظ النسخة الاحتياطية" }.onFailure { message = "تعذّر الحفظ: ${it.message}" }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) launch {
            runCatching { context.contentResolver.openInputStream(uri)!!.use { Backup.parse(it) } }
                .onSuccess { pendingRestore = it }.onFailure { message = "ملف غير صالح: ${it.message}" }
        }
    }
    fun auth(register: Boolean) {
        busy = true
        launch {
            runCatching {
                c.prefs.serverUrl = server
                val api = SyncClient(c.prefs.serverUrl)
                val r = if (register) api.register(user.trim(), pass) else api.login(user.trim(), pass)
                c.prefs.token = r.token; c.prefs.username = r.username; pass = ""
            }.onSuccess { message = if (register) "تم إنشاء الحساب" else "تم تسجيل الدخول" }.onFailure { message = "تعذّر: ${it.message}" }
            busy = false
        }
    }

    Column(Modifier.fillMaxSize()) {
        HusunTopBar("النسخ الاحتياطي والمزامنة", onBack = { nav.popBackStack() })
        Column(Modifier.verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            message?.let { Text(it, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold) }
            SectionCard {
                Text("نسخة احتياطية محلية", style = MaterialTheme.typography.titleMedium)
                Text("تحفظ تقدّم جميع الطلاب في ملف تختار مكانه (التسجيلات الصوتية تبقى على الجهاز).", fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { exportLauncher.launch("alhusun-backup-${LocalDate.now().format(DateTimeFormatter.ISO_DATE)}.json") }) { Text("حفظ نسخة") }
                    OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) }) { Text("استعادة") }
                }
            }
            SectionCard {
                Text("الحساب والمزامنة السحابية (اختياري)", style = MaterialTheme.typography.titleMedium)
                Text("لا يلزم أي حساب لاستخدام التطبيق. الحساب يتيح نسخًا احتياطيًا سحابيًا والحلقات المتصلة على خادم مزامنة «الحصون الخمسة» الذي يشغّله مسجدك أو مدرستك أو أنت.", fontSize = 13.sp)
                if (c.prefs.token.isEmpty()) {
                    OutlinedTextField(server, { server = it }, label = { Text("عنوان الخادم (https://...)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(user, { user = it }, label = { Text("اسم المستخدم") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(pass, { pass = it }, label = { Text("كلمة المرور (٨ أحرف على الأقل)") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { auth(false) }, enabled = !busy && server.isNotBlank() && user.isNotBlank() && pass.length >= 8) { Text("دخول") }
                        OutlinedButton(onClick = { auth(true) }, enabled = !busy && server.isNotBlank() && user.isNotBlank() && pass.length >= 8) { Text("إنشاء حساب") }
                    }
                } else {
                    Text("متصل باسم ${c.prefs.username} على ${c.prefs.serverUrl}", fontWeight = FontWeight.Bold)
                    if (c.prefs.lastSync > 0) Text("آخر مزامنة: ${java.time.Instant.ofEpochMilli(c.prefs.lastSync).atZone(java.time.ZoneId.systemDefault()).toLocalDate().let { com.alhusun.khamsa.share.Dates.gregorian(it) }}", fontSize = 13.sp)
                    Row(verticalAlignment = Alignment.CenterVertically) { Switch(c.prefs.autoSync, { c.prefs.autoSync = it }); Text("  رفع نسخة تلقائيًا كل يوم") }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            busy = true
                            launch {
                                runCatching { SyncClient(c.prefs.serverUrl, c.prefs.token).uploadBackup(Backup.build(c.db)); c.prefs.lastSync = System.currentTimeMillis() }
                                    .onSuccess { message = "تم الرفع" }.onFailure { message = "تعذّر الرفع: ${it.message}" }
                                busy = false
                            }
                        }, enabled = !busy) { Text("رفع الآن") }
                        OutlinedButton(onClick = {
                            busy = true
                            launch {
                                runCatching { SyncClient(c.prefs.serverUrl, c.prefs.token).downloadBackup() }
                                    .onSuccess { pendingRestore = it }.onFailure { message = "تعذّر التنزيل: ${it.message}" }
                                busy = false
                            }
                        }, enabled = !busy) { Text("استعادة من السحابة") }
                    }
                    TextButton(onClick = { c.prefs.token = ""; c.prefs.username = "" }) { Text("تسجيل الخروج") }
                }
            }
            tick.hashCode()
        }
    }
    pendingRestore?.let { file ->
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = { Text("استعادة النسخة؟") },
            text = { Text("تحتوي على ${ar(file.profiles.size)} طالب: ${file.profiles.joinToString("، ") { it.profile.name }}. ستُستبدل كل البيانات الحالية على الجهاز بها.") },
            confirmButton = {
                TextButton(onClick = {
                    pendingRestore = null
                    launch {
                        runCatching { val id = Backup.restore(c.db, file); c.prefs.activeProfile = id; c.scheduler.rescheduleAll() }
                            .onSuccess { message = "تمت الاستعادة"; nav.popBackStack("home", false) }.onFailure { message = "تعذّرت الاستعادة: ${it.message}" }
                    }
                }) { Text("استعادة") }
            },
            dismissButton = { TextButton(onClick = { pendingRestore = null }) { Text("إلغاء") } },
        )
    }
}
