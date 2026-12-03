package com.alhusun.khamsa.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import com.alhusun.khamsa.ui.CompletionCircle
import com.alhusun.khamsa.ui.FortressIcon
import com.alhusun.khamsa.ui.GoldProgressBar
import com.alhusun.khamsa.ui.GoldUnderline
import com.alhusun.khamsa.ui.HSpace
import com.alhusun.khamsa.ui.HeroCard
import com.alhusun.khamsa.ui.HusunPalette
import com.alhusun.khamsa.ui.IconCircle
import com.alhusun.khamsa.ui.LocalCelebrate
import com.alhusun.khamsa.ui.LocalContainer
import com.alhusun.khamsa.ui.LocalHusunColors
import com.alhusun.khamsa.ui.LocalProfile
import com.alhusun.khamsa.ui.LocalQuran
import com.alhusun.khamsa.ui.Pill
import com.alhusun.khamsa.ui.PrimaryButton
import com.alhusun.khamsa.ui.ProgressRing
import com.alhusun.khamsa.ui.SectionCard
import com.alhusun.khamsa.ui.VSpace
import com.alhusun.khamsa.ui.rememberLaunch
import java.time.LocalDate
import java.util.Locale

@Composable
fun HomeScreen(nav: NavHostController) {
    val c = LocalContainer.current
    val p = LocalProfile.current
    val q = LocalQuran.current
    val launch = rememberLaunch()
    val celebrate = LocalCelebrate.current
    c.prefs.changes.collectAsState().value // the start-point card can be closed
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
    var streak by remember { mutableIntStateOf(0) }
    var fromScratch by remember { mutableStateOf(false) }
    val doneCount = tasks.count { it.status == TaskStatus.DONE }
    LaunchedEffect(p, memorized.size, doneCount) {
        streak = c.repo.streaks(p.id).first
        fromScratch = c.repo.planStartsFromScratch(p.id)
    }
    val dayNo = today.toEpochDay() - p.startDate + 1
    val context = androidx.compose.ui.platform.LocalContext.current
    var notifAllowed by remember { mutableStateOf(com.alhusun.khamsa.notify.Notifications.canPost(context)) }
    val notifLauncher = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { notifAllowed = it }
    val finished = memorized.size >= QuranData.PAGES

    fun complete(t: TaskEntity) {
        if (t.type == TaskType.NEW_MEMO.id) rateTask = t
        else launch { celebrate(c.repo.completeTask(t.id)) }
    }

    // Read outside the list builder so closing the card recomposes the list.
    val showStartCard = fromScratch && !c.prefs.startPointCardDismissed(p.id)

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            HomeHeader(
                name = p.name, profiles = profiles.map { it.id to it.name }, onSwitch = { c.prefs.activeProfile = it },
                onAddProfile = { nav.navigate("add_student") }, onBell = { nav.navigate("fortress_alarms") },
            )
        }
        item {
            val pending = tasks.filter { it.status != TaskStatus.DONE }
            TodayHero(
                dayNo = dayNo, today = today, memorizedAll = memorized.size, memorizedPages = memorized.count { it.source != com.alhusun.khamsa.data.Source.BASE },
                pagesToday = tasks.filter { TaskType.of(it.type).fortress >= 3 }.sumOf { it.pageCount },
                minutes = pending.sumOf { it.minutes }, streak = streak, done = doneCount, total = tasks.size,
                next = pending.minByOrNull { it.sortOrder }, onStart = { t -> nav.navigate("task/${t.id}") }, onProgress = { nav.navigate("progress") },
            )
        }
        if (showStartCard) item {
            StartPointCard(onOpen = { nav.navigate("start_point") }, onClose = { c.prefs.dismissStartPointCard(p.id) })
        }
        if (!notifAllowed) item {
            SectionCard(accent = LocalHusunColors.current.gold) {
                Text("فعّل التنبيهات لتصلك تذكيرات المهام في وقتها حتى والتطبيق مغلق.")
                VSpace(8.dp)
                PrimaryButton("تفعيل التنبيهات", onClick = {
                    if (android.os.Build.VERSION.SDK_INT >= 33) notifLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                })
            }
        }
        if (finished) item {
            SectionCard(container = LocalHusunColors.current.doneTint) {
                Text("ما شاء الله! أتممت حفظ القرآن الكريم كاملًا", style = MaterialTheme.typography.titleMedium)
                Text("تستمر خطة المراجعة والقراءة لتثبيت الحفظ.", color = LocalHusunColors.current.textSecondary)
            }
        }
        val grouped = tasks.groupBy { TaskType.of(it.type).fortress }
        for (f in 1..5) {
            item(key = "f$f") {
                FortressCard(
                    f, grouped[f].orEmpty(), q, p, finished,
                    onStart = { t -> nav.navigate("task/${t.id}") }, onDone = ::complete,
                    onUndo = { t -> launch { c.repo.undoTask(t.id) } },
                )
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
private fun HomeHeader(name: String, profiles: List<Pair<Long, String>>, onSwitch: (Long) -> Unit, onAddProfile: () -> Unit, onBell: () -> Unit) {
    val hc = LocalHusunColors.current
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("الحصون الخمسة", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
            GoldUnderline()
            Row(
                Modifier.padding(top = 4.dp).clip(RoundedCornerShape(50)).clickable { menu = true }.padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("السلام عليكم، $name", color = hc.textSecondary, style = MaterialTheme.typography.bodyMedium)
                Icon(Icons.Outlined.SwapHoriz, "تبديل الطالب", tint = hc.gold, modifier = Modifier.padding(start = 6.dp).size(18.dp))
                DropdownMenu(menu, { menu = false }) {
                    profiles.forEach { (id, n) -> DropdownMenuItem(text = { Text(n) }, onClick = { menu = false; onSwitch(id) }) }
                    DropdownMenuItem(text = { Text("+ إضافة طالب") }, onClick = { menu = false; onAddProfile() })
                }
            }
        }
        Box(
            Modifier.size(48.dp).clip(androidx.compose.foundation.shape.CircleShape).background(hc.card).clickable(onClick = onBell)
                .semantics { contentDescription = "منبّهات الحصون" },
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Outlined.NotificationsNone, null, tint = MaterialTheme.colorScheme.onBackground) }
    }
}

@Composable
private fun TodayHero(
    dayNo: Long, today: LocalDate, memorizedAll: Int, memorizedPages: Int, pagesToday: Int, minutes: Int, streak: Int,
    done: Int, total: Int, next: TaskEntity?, onStart: (TaskEntity) -> Unit, onProgress: () -> Unit,
) {
    val cream = HusunPalette.Cream
    val soft = HusunPalette.Cream.copy(alpha = 0.78f)
    HeroCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("خطة اليوم", color = HusunPalette.GoldLight, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text("اليوم ${ar(dayNo)} من الخطة", color = cream, style = MaterialTheme.typography.headlineSmall)
                Text("${Dates.dayName(today)} ${Dates.hijri(today)}", color = soft, fontSize = 13.sp)
                Text("أنجزت ${ar(done)} من ${ar(total)} مهمة", color = soft, fontSize = 13.sp)
            }
            val pct = memorizedAll * 100.0 / QuranData.PAGES
            ProgressRing(
                (memorizedAll / QuranData.PAGES.toFloat()), Modifier.size(104.dp).clip(androidx.compose.foundation.shape.CircleShape).clickable(onClick = onProgress)
                    .semantics { contentDescription = "التقدّم والإنجاز" },
                color = HusunPalette.Gold, track = cream.copy(alpha = 0.15f), stroke = 9.dp,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(ar("%.1f".format(Locale.US, pct)) + "٪", color = cream, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                    Text("${ar(memorizedPages)} صفحة", color = soft, fontSize = 11.sp)
                }
            }
        }
        VSpace(14.dp)
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(cream.copy(alpha = 0.08f)).padding(vertical = 10.dp)) {
            HeroStat(ar(pagesToday), "صفحات اليوم", Modifier.weight(1f))
            HeroStat(ar(minutes), "دقيقة متبقية", Modifier.weight(1f))
            HeroStat(ar(streak), "أيام متتالية", Modifier.weight(1f), icon = true)
        }
        VSpace(14.dp)
        if (next != null) PrimaryButton("ابدأ ورد اليوم", onClick = { onStart(next) }, gold = true, icon = Icons.Outlined.PlayArrow)
        else Text("أتممت ورد اليوم، تقبّل الله منك", color = HusunPalette.GoldLight, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

@Composable
private fun HeroStat(value: String, label: String, modifier: Modifier, icon: Boolean = false) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon) Icon(Icons.Outlined.LocalFireDepartment, null, tint = HusunPalette.GoldLight, modifier = Modifier.size(18.dp))
            Text(value, color = HusunPalette.Cream, fontWeight = FontWeight.Bold, fontSize = 20.sp)
        }
        Text(label, color = HusunPalette.Cream.copy(alpha = 0.78f), fontSize = 12.sp)
    }
}

@Composable
private fun StartPointCard(onOpen: () -> Unit, onClose: () -> Unit) {
    val hc = LocalHusunColors.current
    SectionCard(accent = hc.gold) {
        Row(verticalAlignment = Alignment.Top) {
            IconCircle(Icons.Outlined.Flag, hc.fortressTint[2])
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text("بدأت الحفظ قبل كده؟", style = MaterialTheme.typography.titleMedium)
                Text("حدد واقف فين ونكمل معاك", color = hc.textSecondary, style = MaterialTheme.typography.bodyMedium)
            }
            IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) { Icon(Icons.Outlined.Close, "إغلاق", tint = hc.textSecondary) }
        }
        VSpace(8.dp)
        PrimaryButton("حدد نقطة البداية", onClick = onOpen)
    }
}

/** Short goal line of a fortress: what to do today and how much. */
private fun fortressGoal(list: List<TaskEntity>): String {
    val pending = list.filter { it.status != TaskStatus.DONE }
    val pages = list.sumOf { it.pageCount }
    val minutes = list.sumOf { it.minutes }
    val parts = ArrayList<String>()
    if (pages > 0) parts += "${ar(pages)} صفحة"
    parts += "${ar(minutes)} دقيقة"
    val head = if (pending.isEmpty()) "اكتمل اليوم" else "هدف اليوم: " + pending.joinToString("، ") { TaskType.of(it.type).title.substringBefore(" (") }
    return head + "\n" + parts.joinToString(" • ")
}

@Composable
private fun FortressCard(
    f: Int, list: List<TaskEntity>, q: QuranData, p: com.alhusun.khamsa.data.ProfileEntity, finished: Boolean,
    onStart: (TaskEntity) -> Unit, onDone: (TaskEntity) -> Unit, onUndo: (TaskEntity) -> Unit,
) {
    val hc = LocalHusunColors.current
    val doneN = list.count { it.status == TaskStatus.DONE }
    val allDone = list.isNotEmpty() && doneN == list.size
    var expanded by rememberSaveable(f, allDone) { mutableStateOf(!allDone) }
    SectionCard(container = if (allDone) hc.doneTint else null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FortressIcon(f)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(FORTRESS_NAMES[f]!!.substringAfter(": "), style = MaterialTheme.typography.titleMedium)
                Text(
                    when {
                        list.isNotEmpty() -> fortressGoal(list)
                        f == 5 && finished -> "أتممت الحفظ — وضع المراجعة"
                        f == 3 -> "لا مراجعة للبعيد اليوم — تبدأ بعد أن يتجاوز المحفوظ ٢٠ صفحة، في يوم الأنبوب المخصّص"
                        f == 4 -> "تبدأ مراجعة القريب غدًا بصفحة واحدة، ثم تزيد حتى ٢٠ صفحة"
                        else -> "لا مهام في هذا الحصن اليوم"
                    },
                    style = MaterialTheme.typography.bodyMedium, color = hc.textSecondary,
                )
            }
            if (list.isNotEmpty()) {
                CompletionCircle(
                    allDone, "إنجاز ${FORTRESS_NAMES[f]!!.substringBefore(":")}",
                    onClick = { list.filter { it.status != TaskStatus.DONE }.minByOrNull { it.sortOrder }?.let(onDone) },
                )
            } else if (f == 5 && finished) CompletionCircle(true, "أتممت الحفظ")
        }
        if (list.isNotEmpty()) {
            VSpace(10.dp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                GoldProgressBar(doneN / list.size.toFloat(), Modifier.weight(1f))
                HSpace(10.dp)
                Pill("${ar(doneN)}/${ar(list.size)}", if (allDone) hc.done else hc.gold)
                IconButton(onClick = { expanded = !expanded }, modifier = Modifier.size(40.dp)) {
                    Icon(if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, if (expanded) "إخفاء المهام" else "عرض المهام", tint = hc.textSecondary)
                }
            }
            if (expanded) list.forEach { t ->
                HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                TaskRow(q, t, p, onStart = { onStart(t) }, onDone = { onDone(t) }, onUndo = { onUndo(t) })
            }
        }
    }
}

/** One task inside its fortress card: what to do exactly, and start / done / undo. */
@Composable
private fun TaskRow(q: QuranData, t: TaskEntity, p: com.alhusun.khamsa.data.ProfileEntity, onStart: () -> Unit, onDone: () -> Unit, onUndo: () -> Unit) {
    val hc = LocalHusunColors.current
    val type = TaskType.of(t.type)
    val done = t.status == TaskStatus.DONE
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(type.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Pill("${ar(t.minutes)} د", hc.gold)
        }
        if (t.rolledFrom != 0L) Text("⟲ مؤجّلة من ${Dates.short(LocalDate.ofEpochDay(t.rolledFrom))}", color = hc.missed, fontSize = 13.sp)
        describe(q, t, p).forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = hc.textSecondary) }
        VSpace(6.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (done) {
                Text("تمّت ✓", color = hc.done, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = onUndo) { Text("تراجع") }
            } else {
                OutlinedButton(
                    onClick = onStart, modifier = Modifier.height(44.dp),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, hc.gold),
                ) { Icon(Icons.Outlined.Timer, null, Modifier.size(18.dp)); Text(" ابدأ") }
                Button(onClick = onDone, modifier = Modifier.height(44.dp)) { Text("تمّ ✓") }
            }
        }
    }
}

/** Kept for other screens: a task as its own card. */
@Composable
fun TaskCard(q: QuranData, t: TaskEntity, p: com.alhusun.khamsa.data.ProfileEntity, onStart: () -> Unit, onDone: () -> Unit, onUndo: () -> Unit) {
    SectionCard { TaskRow(q, t, p, onStart, onDone, onUndo) }
}

@Composable
fun RatingDialog(onDismiss: () -> Unit, onRate: (Int) -> Unit) {
    val hc = LocalHusunColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = hc.card,
        title = { Text("كيف كان حفظك لهذه الصفحة؟", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("قيّم نفسك بصدق؛ الصفحات الضعيفة تدخل قائمة مراجعة خاصة.", color = hc.textSecondary)
                Button(onClick = { onRate(Rating.MASTERED) }, Modifier.fillMaxWidth().height(48.dp), colors = ButtonDefaults.buttonColors(containerColor = hc.done, contentColor = if (hc.dark) HusunPalette.GreenDark else androidx.compose.ui.graphics.Color.White)) { Text("متقنة") }
                Button(onClick = { onRate(Rating.NEEDS_REVIEW) }, Modifier.fillMaxWidth().height(48.dp), colors = ButtonDefaults.buttonColors(containerColor = hc.gold, contentColor = HusunPalette.GreenDark)) { Text("تحتاج مراجعة") }
                Button(onClick = { onRate(Rating.WEAK) }, Modifier.fillMaxWidth().height(48.dp), colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError)) { Text("ضعيفة") }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("لاحقًا") } },
    )
}
