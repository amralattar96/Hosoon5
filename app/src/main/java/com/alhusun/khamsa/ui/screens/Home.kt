package com.alhusun.khamsa.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.alhusun.khamsa.data.Rating
import com.alhusun.khamsa.data.TaskEntity
import com.alhusun.khamsa.data.TaskStatus
import com.alhusun.khamsa.domain.FORTRESS_NAMES
import com.alhusun.khamsa.domain.TaskType
import com.alhusun.khamsa.quran.QuranData
import com.alhusun.khamsa.quran.ar
import com.alhusun.khamsa.share.Dates
import com.alhusun.khamsa.ui.Amiri
import com.alhusun.khamsa.ui.FortressBadge
import com.alhusun.khamsa.ui.IslamicPattern
import com.alhusun.khamsa.ui.ornateFrame
import com.alhusun.khamsa.ui.LocalCelebrate
import com.alhusun.khamsa.ui.LocalContainer
import com.alhusun.khamsa.ui.LocalHusunColors
import com.alhusun.khamsa.ui.LocalProfile
import com.alhusun.khamsa.ui.LocalQuran
import com.alhusun.khamsa.ui.Pill
import com.alhusun.khamsa.ui.ProgressRing
import com.alhusun.khamsa.ui.SectionCard
import com.alhusun.khamsa.ui.VSpace
import com.alhusun.khamsa.ui.rememberLaunch
import java.time.LocalDate

@Composable
fun HomeScreen(nav: NavHostController) {
    val c = LocalContainer.current
    val p = LocalProfile.current
    val q = LocalQuran.current
    val launch = rememberLaunch()
    val celebrate = LocalCelebrate.current
    var today by remember { mutableStateOf(LocalDate.now()) }
    LaunchedEffect(p.id) {
        // Generate today's plan (rolling over unfinished tasks) and refresh at midnight.
        while (true) {
            today = LocalDate.now()
            c.repo.ensureDay(p.id, today)
            val ms = java.time.Duration.between(java.time.LocalDateTime.now(), today.plusDays(1).atStartOfDay()).toMillis()
            kotlinx.coroutines.delay(ms.coerceAtLeast(1000) + 500)
        }
    }
    val tasks by remember(p.id, today) { c.repo.observeDay(p.id, today) }.collectAsState(initial = emptyList())
    val memorized by remember(p.id) { c.repo.observeMemorized(p.id) }.collectAsState(initial = emptyList())
    val profiles by c.repo.observeProfiles().collectAsState(initial = emptyList())
    var rateTask by remember { mutableStateOf<TaskEntity?>(null) }
    val dayNo = today.toEpochDay() - p.startDate + 1
    val context = androidx.compose.ui.platform.LocalContext.current
    var notifAllowed by remember { mutableStateOf(com.alhusun.khamsa.notify.Notifications.canPost(context)) }
    val notifLauncher = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { notifAllowed = it }

    fun complete(t: TaskEntity) {
        if (t.type == TaskType.NEW_MEMO.id) rateTask = t
        else launch { celebrate(c.repo.completeTask(t.id)) }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp)) {
        item {
            Header(
                name = p.name, dayNo = dayNo, today = today,
                memorized = memorized.size, done = tasks.count { it.status == TaskStatus.DONE }, total = tasks.size,
                minutes = tasks.filter { it.status != TaskStatus.DONE }.sumOf { it.minutes },
                profiles = profiles.map { it.id to it.name }, onSwitch = { c.prefs.activeProfile = it },
                onAddProfile = { nav.navigate("add_student") },
            )
        }
        if (!notifAllowed) item {
            SectionCard(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), accent = LocalHusunColors.current.gold) {
                Text("فعّل التنبيهات لتصلك تذكيرات المهام في وقتها حتى والتطبيق مغلق.")
                Button(onClick = {
                    if (android.os.Build.VERSION.SDK_INT >= 33) notifLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                }) { Text("تفعيل التنبيهات") }
            }
        }
        if (memorized.size >= QuranData.PAGES) item {
            SectionCard(Modifier.padding(16.dp)) {
                Text("ما شاء الله! أتممت حفظ القرآن الكريم كاملًا", style = MaterialTheme.typography.titleLarge)
                Text("تستمر خطة المراجعة والقراءة لتثبيت الحفظ.")
            }
        }
        val grouped = tasks.groupBy { TaskType.of(it.type).fortress }
        for (f in 1..5) {
            val list = grouped[f].orEmpty()
            item(key = "h$f") { FortressHeader(f, list) }
            if (list.isEmpty()) item(key = "e$f") {
                Text(
                    when (f) {
                        3 -> "لا مراجعة للبعيد اليوم — تبدأ بعد أن يتجاوز المحفوظ ٢٠ صفحة، في يوم الأنبوب المخصّص"
                        4 -> "تبدأ مراجعة القريب غدًا بصفحة واحدة، ثم تزيد حتى ٢٠ صفحة"
                        else -> "لا مهام في هذا الحصن اليوم"
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                )
            }
            items(list, key = { it.id }) { t ->
                TaskCard(q, t, p, onStart = { nav.navigate("task/${t.id}") }, onDone = { complete(t) }, onUndo = { launch { c.repo.undoTask(t.id) } })
            }
        }
    }

    rateTask?.let { t ->
        RatingDialog(onDismiss = { rateTask = null }) { rating ->
            rateTask = null
            launch { celebrate(c.repo.completeTask(t.id, rating)) }
        }
    }
}

@Composable
private fun Header(
    name: String, dayNo: Long, today: LocalDate, memorized: Int, done: Int, total: Int, minutes: Int,
    profiles: List<Pair<Long, String>>, onSwitch: (Long) -> Unit, onAddProfile: () -> Unit,
) {
    val hc = LocalHusunColors.current
    var menu by remember { mutableStateOf(false) }
    Box(
        Modifier.fillMaxWidth().padding(12.dp).clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF14513F), Color(0xFF0E3B2E)))),
    ) {
        com.alhusun.khamsa.ui.LatticePattern(Modifier.matchParentSize(), color = Color.White.copy(alpha = 0.07f))
        Box(Modifier.matchParentSize().padding(6.dp).ornateFrame(hc.gold.copy(alpha = 0.8f), radius = 20.dp))
        Row(Modifier.padding(22.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { menu = true }) {
                    Text("السلام عليكم، $name", color = Color.White, fontFamily = Amiri, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Icon(Icons.Filled.SwapHoriz, "تبديل الطالب", tint = Color(0xFFE8C872), modifier = Modifier.padding(start = 6.dp).size(20.dp))
                    DropdownMenu(menu, { menu = false }) {
                        profiles.forEach { (id, n) -> DropdownMenuItem(text = { Text(n) }, onClick = { menu = false; onSwitch(id) }) }
                        DropdownMenuItem(text = { Text("+ إضافة طالب") }, onClick = { menu = false; onAddProfile() })
                    }
                }
                Text("${Dates.dayName(today)} ${Dates.hijri(today)}", color = Color(0xFFE8C872))
                Text(Dates.gregorian(today), color = Color(0xFFCFE3DA), fontSize = 14.sp)
                VSpace(8.dp)
                Text("اليوم ${ar(dayNo)} من الخطة", color = Color.White, fontWeight = FontWeight.Bold)
                Text("أنجزت ${ar(done)} من ${ar(total)} مهمة • المتبقي نحو ${ar(minutes)} دقيقة", color = Color(0xFFCFE3DA), fontSize = 14.sp)
            }
            ProgressRing(memorized / 604f, Modifier.size(96.dp), color = hc.gold, track = Color.White.copy(alpha = 0.15f)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(ar(memorized), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    Text("صفحة", color = Color(0xFFCFE3DA), fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun FortressHeader(f: Int, list: List<TaskEntity>) {
    val hc = LocalHusunColors.current
    if (f > 1) com.alhusun.khamsa.ui.OrnamentDivider(Modifier.padding(top = 10.dp))
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        FortressBadge(f, hc.fortress[f - 1])
        Text(FORTRESS_NAMES[f]!!.substringAfter(": "), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 10.dp).weight(1f))
        if (list.isNotEmpty()) {
            val d = list.count { it.status == TaskStatus.DONE }
            Pill("${ar(d)}/${ar(list.size)}", if (d == list.size) hc.done else hc.fortress[f - 1])
        }
    }
}

@Composable
fun TaskCard(q: QuranData, t: TaskEntity, p: com.alhusun.khamsa.data.ProfileEntity, onStart: () -> Unit, onDone: () -> Unit, onUndo: () -> Unit) {
    val hc = LocalHusunColors.current
    val type = TaskType.of(t.type)
    val done = t.status == TaskStatus.DONE
    SectionCard(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), accent = if (done) hc.done else hc.fortress[type.fortress - 1]) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(type.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Pill("${ar(t.minutes)} د", hc.fortress[type.fortress - 1])
        }
        if (t.rolledFrom != 0L) Text("⟲ مؤجّلة من ${Dates.short(LocalDate.ofEpochDay(t.rolledFrom))}", color = hc.missed, fontSize = 13.sp)
        VSpace(4.dp)
        describe(q, t, p).forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
        VSpace(8.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (done) {
                Icon(Icons.Filled.CheckCircle, null, tint = hc.done)
                Text("تمّت", color = hc.done, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = onUndo) { Text("تراجع") }
            } else {
                FilledTonalButton(onClick = onStart) {
                    Icon(Icons.Filled.Timer, null, Modifier.size(18.dp)); Text(" ابدأ")
                }
                Button(onClick = onDone, colors = ButtonDefaults.buttonColors(containerColor = hc.done)) { Text("تمّ ✓") }
            }
        }
    }
}

@Composable
fun RatingDialog(onDismiss: () -> Unit, onRate: (Int) -> Unit) {
    val hc = LocalHusunColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("كيف كان حفظك لهذه الصفحة؟") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("قيّم نفسك بصدق؛ الصفحات الضعيفة تدخل قائمة مراجعة خاصة.")
                Button(onClick = { onRate(Rating.MASTERED) }, Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = hc.done)) { Text("متقنة") }
                Button(onClick = { onRate(Rating.NEEDS_REVIEW) }, Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = hc.gold)) { Text("تحتاج مراجعة") }
                Button(onClick = { onRate(Rating.WEAK) }, Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = hc.missed)) { Text("ضعيفة") }
            }
        },
        confirmButton = {},
        dismissButton = { OutlinedButton(onClick = onDismiss) { Text("لاحقًا") } },
    )
}
