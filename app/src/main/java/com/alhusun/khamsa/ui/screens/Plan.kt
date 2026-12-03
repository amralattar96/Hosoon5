package com.alhusun.khamsa.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import com.alhusun.khamsa.ui.rememberLaunch
import com.alhusun.khamsa.ui.Pill
import com.alhusun.khamsa.ui.LocalCelebrate
import com.alhusun.khamsa.data.TaskEntity
import com.alhusun.khamsa.data.DayStat
import com.alhusun.khamsa.data.HusunRepository
import com.alhusun.khamsa.data.TaskStatus
import com.alhusun.khamsa.domain.MemoUnit
import com.alhusun.khamsa.domain.PageRange
import com.alhusun.khamsa.domain.PlanEngine
import com.alhusun.khamsa.domain.TaskType
import com.alhusun.khamsa.quran.QuranData
import com.alhusun.khamsa.quran.ar
import com.alhusun.khamsa.share.Dates
import com.alhusun.khamsa.ui.HusunTopBar
import com.alhusun.khamsa.ui.LocalContainer
import com.alhusun.khamsa.ui.LocalHusunColors
import com.alhusun.khamsa.ui.LocalProfile
import com.alhusun.khamsa.ui.LocalQuran
import com.alhusun.khamsa.ui.SectionCard
import com.alhusun.khamsa.ui.VSpace
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

@Composable
fun PlanScreen(nav: NavHostController) {
    val c = LocalContainer.current
    val p = LocalProfile.current
    val q = LocalQuran.current
    val memorized by remember(p.id) { c.repo.observeMemorized(p.id) }.collectAsState(initial = null)
    val todayTasks by remember(p.id) { c.repo.observeDay(p.id, LocalDate.now()) }.collectAsState(initial = emptyList())
    var projection by remember { mutableStateOf<HusunRepository.Projection?>(null) }
    var history by remember { mutableStateOf<List<DayStat>>(emptyList()) }
    LaunchedEffect(p, memorized, todayTasks.count { it.status == TaskStatus.DONE }) {
        projection = withContext(Dispatchers.Default) { c.repo.projection(p) }
        history = c.repo.dayStats(p.id, LocalDate.ofEpochDay(p.startDate), LocalDate.now())
    }
    var tab by remember { mutableIntStateOf(0) }
    var dayDetail by remember { mutableStateOf<PlanEngine.ProjectedDay?>(null) }
    // Interactive table: tasks of today and earlier days are stored and can be ticked / unticked.
    val weekStart = c.repo.weekStartFor(p)
    val recent by remember(p.id, weekStart) { c.db.tasks().observeRange(p.id, weekStart.toEpochDay(), LocalDate.now().toEpochDay()) }.collectAsState(initial = emptyList())
    var checkDay by remember { mutableStateOf<LocalDate?>(null) }
    var rateTask by remember { mutableStateOf<TaskEntity?>(null) }
    var streak by remember { mutableIntStateOf(0) }
    val launch = rememberLaunch()
    val celebrate = LocalCelebrate.current
    LaunchedEffect(p.id, recent.count { it.status == TaskStatus.DONE }) { streak = c.repo.streaks(p.id).first }
    val toggle: (TaskEntity) -> Unit = { t ->
        when {
            t.status == TaskStatus.DONE -> launch { c.repo.undoTask(t.id) }
            t.status != TaskStatus.PENDING -> {}
            t.type == TaskType.NEW_MEMO.id -> rateTask = t
            else -> launch { celebrate(c.repo.completeTask(t.id)) }
        }
    }

    Column(Modifier.fillMaxSize()) {
        HusunTopBar("جدول الحفظ والمراجعة")
        val proj = projection
        if (proj == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Column
        }
        val finish = PlanEngine.expectedCompletion(proj.days)
        SectionCard(Modifier.padding(horizontal = 16.dp)) {
            if (finish == null) Text("أتممت الحفظ — الجدول يعرض المراجعة فقط.", fontWeight = FontWeight.Bold)
            else {
                Text("الختم المتوقع بإذن الله", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${Dates.gregorian(finish)} — ${Dates.hijri(finish)}", style = MaterialTheme.typography.titleLarge, color = if (LocalHusunColors.current.dark) LocalHusunColors.current.goldLight else MaterialTheme.colorScheme.primary)
                Text("بقي ${ar(proj.days.size)} يومًا من الحفظ بسرعة " + (if (p.halfPagesPerDay == 1) "نصف صفحة" else "${formatAmount(p.halfPagesPerDay, halves = true)} صفحة") + " يوميًا. يُعاد الحساب تلقائيًا عند تغيير السرعة أو فوات يوم.", fontSize = 13.sp)
            }
        }
        TabRow(
            tab, Modifier.padding(top = 8.dp, start = 16.dp, end = 16.dp).clip(RoundedCornerShape(50)),
            containerColor = LocalHusunColors.current.card, contentColor = MaterialTheme.colorScheme.onSurface,
            indicator = { pos -> androidx.compose.material3.TabRowDefaults.SecondaryIndicator(Modifier.tabIndicatorOffset(pos[tab]), color = LocalHusunColors.current.gold, height = 3.dp) },
            divider = {},
        ) {
            Tab(tab == 0, { tab = 0 }, text = { Text("اليوم") })
            Tab(tab == 1, { tab = 1 }, text = { Text("أسبوعي") })
            Tab(tab == 2, { tab = 2 }, text = { Text("شهري") })
            Tab(tab == 3, { tab = 3 }, text = { Text("الأجزاء") })
        }
        val today = LocalDate.now()
        when (tab) {
            0 -> LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item { DayProgressHeader(todayTasks, streak) }
                item { SectionCard { TaskChecklist(q, todayTasks, p, toggle) } }
            }
            1 -> WeeklyTable(q, proj.days, DayOfWeek.of(p.firstTubeDay), recent.filter { it.date < today.toEpochDay() }.groupBy { it.date }, p, toggle) { dayDetail = it }
            2 -> MonthlyCalendar(proj.days, history, DayOfWeek.of(p.firstTubeDay), onStored = { checkDay = it }) { dayDetail = it }
            else -> JuzSchedule(q, proj.days, memorized?.map { it.page }?.toSet() ?: emptySet())
        }
    }
    checkDay?.let { date ->
        val tasks by remember(date) { c.repo.observeDay(p.id, date) }.collectAsState(initial = emptyList())
        AlertDialog(
            onDismissRequest = { checkDay = null },
            title = { Text("${Dates.dayName(date)} ${Dates.gregorian(date)}") },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) { TaskChecklist(q, tasks, p, toggle) } },
            confirmButton = { TextButton(onClick = { checkDay = null }) { Text("إغلاق") } },
        )
    }
    rateTask?.let { t ->
        RatingDialog(onDismiss = { rateTask = null }) { r -> rateTask = null; launch { celebrate(c.repo.completeTask(t.id, r)) } }
    }
    dayDetail?.let { d ->
        AlertDialog(
            onDismissRequest = { dayDetail = null },
            title = { Text("اليوم ${ar(d.dayNumber)} — ${Dates.dayName(d.date)} ${Dates.gregorian(d.date)}") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    d.tasks.forEach { t ->
                        Text(t.type.title + " (${ar(t.minutes)} د)", fontWeight = FontWeight.Bold)
                        val line = when (t.type) {
                            TaskType.NEW_MEMO, TaskType.NIGHTLY_PREP, TaskType.PRE_PREP -> t.units.joinToString("، ") { unitLabel(q, it) }
                            TaskType.READING, TaskType.LISTENING -> hizbRunLabel(t.extra, maxOf(1, t.extra2))
                            else -> rangesLabel(q, t.ranges)
                        }
                        Text(line, fontSize = 14.sp)
                        VSpace(6.dp)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { dayDetail = null }) { Text("إغلاق") } },
        )
    }
}

private fun pagesText(units: List<MemoUnit>): String {
    if (units.isEmpty()) return "—"
    val pages = units.map { it.page }.distinct()
    val half = units.size == 1 && units[0].half != 0
    val r = if (pages.size == 1) "ص ${ar(pages[0])}" else "ص ${ar(pages.first())}–${ar(pages.last())}"
    return if (half) r + if (units[0].half == 1) " (١/٢)" else " (٢/٢)" else r
}

@Composable
private fun WeeklyTable(
    q: QuranData, days: List<PlanEngine.ProjectedDay>, weekStart: DayOfWeek,
    pastDays: Map<Long, List<TaskEntity>>, p: com.alhusun.khamsa.data.ProfileEntity, onToggle: (TaskEntity) -> Unit,
    onDay: (PlanEngine.ProjectedDay) -> Unit,
) {
    val weeks = remember(days) { days.groupBy { it.date.with(TemporalAdjusters.previousOrSame(weekStart)) }.toList() }
    var expanded by remember { mutableStateOf(weeks.firstOrNull()?.first) }
    val hc = LocalHusunColors.current
    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (pastDays.isNotEmpty()) item(key = "past") {
            SectionCard {
                Text("ما مضى من هذا الأسبوع — اضغط لتسجيل الإنجاز", fontWeight = FontWeight.Bold)
                pastDays.toSortedMap().forEach { (d, tasks) ->
                    val date = LocalDate.ofEpochDay(d)
                    Text("${Dates.dayName(date)} ${Dates.short(date)}", color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp))
                    TaskChecklist(q, tasks, p, onToggle)
                }
            }
        }
        items(weeks, key = { it.first.toEpochDay() }) { (ws, list) ->
            val newPages = list.flatMap { it.newUnits }.map { it.page }.distinct()
            SectionCard(Modifier.clickable { expanded = if (expanded == ws) null else ws }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("أسبوع ${Dates.short(ws)} – ${Dates.short(ws.plusDays(6))}", fontWeight = FontWeight.Bold)
                        Text("الحفظ: " + if (newPages.isEmpty()) "—" else "ص ${ar(newPages.first())} إلى ص ${ar(newPages.last())} (${q.sura(q.surasOnPage(newPages.first()).first()).name})", fontSize = 14.sp)
                    }
                    Text("${ar(newPages.size)} ص", color = hc.gold, fontWeight = FontWeight.Bold)
                }
                if (expanded == ws) {
                    VSpace(8.dp)
                    Row(Modifier.fillMaxWidth()) {
                        listOf("اليوم", "الحفظ", "القريب", "البعيد").forEachIndexed { i, h ->
                            Text(h, Modifier.weight(if (i == 0) 1.3f else 1f), fontWeight = FontWeight.Bold, fontSize = 13.sp, textAlign = TextAlign.Center)
                        }
                    }
                    list.forEach { d ->
                        val near = d.task(TaskType.NEAR_REVIEW)
                        val far = d.task(TaskType.FAR_REVIEW)
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                .background(if (d.date == LocalDate.now()) hc.todayTint else Color.Transparent)
                                .clickable { onDay(d) }.padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("${Dates.dayName(d.date)}\n${Dates.short(d.date)}", Modifier.weight(1.3f), fontSize = 12.sp, textAlign = TextAlign.Center)
                            Text(pagesText(d.newUnits), Modifier.weight(1f), fontSize = 12.sp, textAlign = TextAlign.Center, color = hc.fortress[4])
                            Text(near?.let { r -> r.ranges.let { if (it.isEmpty()) "—" else "${ar(it.first().from)}–${ar(it.last().to)}" } } ?: "—", Modifier.weight(1f), fontSize = 12.sp, textAlign = TextAlign.Center, color = hc.fortress[3])
                            Text(far?.let { r -> "${ar(r.pageCount)} ص" } ?: "—", Modifier.weight(1f), fontSize = 12.sp, textAlign = TextAlign.Center, color = hc.fortress[2])
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthlyCalendar(days: List<PlanEngine.ProjectedDay>, history: List<DayStat>, weekStart: DayOfWeek, onStored: (LocalDate) -> Unit, onDay: (PlanEngine.ProjectedDay) -> Unit) {
    val hc = LocalHusunColors.current
    val byDate = remember(days) { days.associateBy { it.date } }
    val hist = remember(history) { history.associateBy { it.date } }
    var month by remember { mutableStateOf(YearMonth.now()) }
    val last = days.lastOrNull()?.date?.let { YearMonth.from(it) } ?: YearMonth.now()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { month = month.minusMonths(1) }) { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, "السابق") }
            Text(
                month.month.getDisplayName(TextStyle.FULL_STANDALONE, Locale.forLanguageTag("ar")) + " " + ar(month.year),
                Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium,
            )
            IconButton(onClick = { if (month < last) month = month.plusMonths(1) }) { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, "التالي") }
        }
        val order = (0..6).map { weekStart.plus(it.toLong()) }
        Row { order.forEach { Text(WEEKDAYS_AR[it]!!.take(3), Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 12.sp) } }
        val first = month.atDay(1)
        val lead = Math.floorMod(first.dayOfWeek.value - weekStart.value, 7)
        val cells = lead + month.lengthOfMonth()
        val rows = (cells + 6) / 7
        for (r in 0 until rows) {
            Row {
                for (col in 0..6) {
                    val dayIdx = r * 7 + col - lead + 1
                    Box(Modifier.weight(1f).aspectRatio(0.8f).padding(2.dp)) {
                        if (dayIdx in 1..month.lengthOfMonth()) {
                            val date = month.atDay(dayIdx)
                            val pd = byDate[date]
                            val hs = hist[date]
                            val doneDay = hs != null && hs.committed && !date.isAfter(LocalDate.now())
                            val bg = when {
                                date == LocalDate.now() -> hc.todayTint
                                hs != null && date < LocalDate.now() && !hs.committed -> hc.missed.copy(alpha = 0.10f)
                                pd != null || hs != null -> hc.card
                                else -> Color.Transparent
                            }
                            Column(
                                Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp)).background(bg).clickable(enabled = pd != null || (hs != null && hs.total > 0)) {
                                    if (hs != null && hs.total > 0 && !date.isAfter(LocalDate.now())) onStored(date) else pd?.let(onDay)
                                }.padding(2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box(
                                    Modifier.size(24.dp).clip(androidx.compose.foundation.shape.CircleShape)
                                        .background(if (doneDay) hc.gold else Color.Transparent),
                                    contentAlignment = Alignment.Center,
                                ) { Text(ar(dayIdx), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (doneDay) com.alhusun.khamsa.ui.HusunPalette.GreenDark else MaterialTheme.colorScheme.onSurface) }
                                pd?.let {
                                    Text(pagesText(it.newUnits).removePrefix("ص "), fontSize = 11.sp, color = hc.fortress[4], textAlign = TextAlign.Center, maxLines = 2)
                                    if (it.task(TaskType.FAR_REVIEW) != null) Text("ب${ar(it.task(TaskType.FAR_REVIEW)!!.pageCount)}", fontSize = 10.sp, color = hc.fortress[2])
                                }
                            }
                        }
                    }
                }
            }
        }
        VSpace(8.dp)
        Text("في كل خانة: صفحة الحفظ، و«ب» عدد صفحات مراجعة البعيد. الدائرة الذهبية يوم مُنجز، والوردي يوم فائت، واليوم مميّز بلون كريمي ذهبي. اضغط على اليوم أو يوم مضى لتسجيل إنجاز مهامه، وعلى يوم قادم لعرض خطته.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun JuzSchedule(q: QuranData, days: List<PlanEngine.ProjectedDay>, memorized: Set<Int>) {
    val hc = LocalHusunColors.current
    val completion = remember(days) {
        val done = memorized.toMutableSet()
        val map = HashMap<Int, LocalDate>()
        for (d in days) {
            d.newUnits.filter { it.half != 1 }.forEach { done += it.page }
            for (j in 1..30) if (j !in map && q.juzPages(j).all { it in done } && !q.juzPages(j).all { it in memorized }) map[j] = d.date
        }
        map
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp)) {
        items((1..30).toList()) { j ->
            val pages = q.juzPages(j)
            val have = pages.count { it in memorized }
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("الجزء ${ar(j)}", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                Text("ص ${ar(pages.first)}–${ar(pages.last)}", Modifier.weight(1f), fontSize = 13.sp)
                val status = when {
                    have == pages.count() -> "مكتمل ✓"
                    completion[j] != null -> Dates.short(completion[j]!!) + " " + ar(completion[j]!!.year)
                    else -> "—"
                }
                Text(status, Modifier.weight(1.2f), color = if (have == pages.count()) hc.done else MaterialTheme.colorScheme.primary, textAlign = TextAlign.End, fontSize = 13.sp)
            }
        }
    }
}



/** Today's progress, per-fortress progress and the current streak (updates as tasks are ticked). */
@Composable
private fun DayProgressHeader(tasks: List<TaskEntity>, streak: Int) {
    val hc = LocalHusunColors.current
    val done = tasks.count { it.status == TaskStatus.DONE }
    SectionCard(accent = hc.gold) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("إنجاز اليوم: ${ar(done)} من ${ar(tasks.size)}", Modifier.weight(1f), fontWeight = FontWeight.Bold)
            Icon(Icons.Outlined.LocalFireDepartment, null, tint = hc.gold, modifier = Modifier.size(18.dp))
            Text(" ${ar(streak)} يومًا متتاليًا", color = hc.textSecondary)
        }
        com.alhusun.khamsa.ui.GoldProgressBar(if (tasks.isEmpty()) 0f else done.toFloat() / tasks.size, Modifier.padding(vertical = 8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (f in 1..5) {
                val list = tasks.filter { TaskType.of(it.type).fortress == f }
                if (list.isEmpty()) continue
                val d = list.count { it.status == TaskStatus.DONE }
                Pill("${ar(f)}: ${ar(d)}/${ar(list.size)}", if (d == list.size) hc.done else hc.gold)
            }
        }
    }
}

/** A tickable task table: tap a row to mark it done or not done. Carried-over tasks are shown but not tickable. */
@Composable
fun TaskChecklist(q: QuranData, tasks: List<TaskEntity>, p: com.alhusun.khamsa.data.ProfileEntity, onToggle: (TaskEntity) -> Unit) {
    val hc = LocalHusunColors.current
    if (tasks.isEmpty()) { Text("لا مهام في هذا اليوم", color = hc.textSecondary); return }
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text("", Modifier.weight(0.5f))
        Text("المهمة", Modifier.weight(2f), fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Text("الورد", Modifier.weight(2.4f), fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Text("د", Modifier.weight(0.6f), fontWeight = FontWeight.Bold, fontSize = 13.sp, textAlign = TextAlign.Center)
    }
    tasks.sortedBy { it.sortOrder }.forEach { t ->
        val type = TaskType.of(t.type)
        val done = t.status == TaskStatus.DONE
        val active = t.status == TaskStatus.PENDING || done
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                .background(if (done) hc.doneTint else androidx.compose.ui.graphics.Color.Transparent)
                .clickable(enabled = active) { onToggle(t) }
                .semantics(mergeDescendants = true) { contentDescription = (if (done) "تمّت: " else "لم تتم: ") + type.title }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(0.5f), contentAlignment = Alignment.Center) { com.alhusun.khamsa.ui.CompletionCircle(done, null) }
            Text(type.title, Modifier.weight(2f), fontSize = 14.sp, color = if (hc.dark) hc.goldLight else MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
            Text(
                when (t.status) {
                    TaskStatus.ROLLED -> "نُقلت إلى يوم لاحق"
                    TaskStatus.MISSED -> "فاتت"
                    else -> describe(q, t, p).first().lineSequence().first()
                },
                Modifier.weight(2.4f), fontSize = 13.sp, maxLines = 2,
            )
            Text(ar(t.minutes), Modifier.weight(0.6f), fontSize = 13.sp, textAlign = TextAlign.Center)
        }
    }
}
