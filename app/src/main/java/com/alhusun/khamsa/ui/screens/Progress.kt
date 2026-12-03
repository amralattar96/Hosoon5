package com.alhusun.khamsa.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import com.alhusun.khamsa.quran.QuranData
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.alhusun.khamsa.data.DayStat
import com.alhusun.khamsa.data.ProgressStats
import com.alhusun.khamsa.data.TaskStatus
import com.alhusun.khamsa.domain.Levels
import com.alhusun.khamsa.quran.ar
import com.alhusun.khamsa.share.Dates
import com.alhusun.khamsa.share.Sharing
import com.alhusun.khamsa.ui.HusunTopBar
import com.alhusun.khamsa.ui.LocalContainer
import com.alhusun.khamsa.ui.LocalHusunColors
import com.alhusun.khamsa.ui.LocalProfile
import com.alhusun.khamsa.ui.ProgressRing
import com.alhusun.khamsa.ui.SectionCard
import com.alhusun.khamsa.ui.StatTile
import com.alhusun.khamsa.ui.VSpace
import com.alhusun.khamsa.ui.rememberLaunch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import java.util.Locale

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun ProgressScreen(nav: NavHostController) {
    val c = LocalContainer.current
    val p = LocalProfile.current
    val hc = LocalHusunColors.current
    val context = LocalContext.current
    val launch = rememberLaunch()
    val memorized by remember(p.id) { c.repo.observeMemorized(p.id) }.collectAsState(initial = emptyList())
    val today by remember(p.id) { c.repo.observeDay(p.id, LocalDate.now()) }.collectAsState(initial = emptyList())
    var stats by remember { mutableStateOf<ProgressStats?>(null) }
    var weekly by remember { mutableStateOf<List<Pair<LocalDate, Int>>>(emptyList()) }
    var heat by remember { mutableStateOf<List<DayStat>>(emptyList()) }
    LaunchedEffect(p, memorized, today.count { it.status == TaskStatus.DONE }) {
        stats = c.repo.stats(p.id)
        weekly = c.repo.weeklyNewPages(p.id, 10)
        val end = LocalDate.now()
        heat = c.repo.dayStats(p.id, end.minusWeeks(25).with(TemporalAdjusters.previousOrSame(DayOfWeek.of(p.firstTubeDay))), end)
    }
    Column(Modifier.fillMaxSize()) {
        HusunTopBar("التقدّم والإنجاز", onBack = { nav.popBackStack() })
        val s = stats ?: run { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }; return@Column }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            com.alhusun.khamsa.ui.HeroCard {
                val cream = com.alhusun.khamsa.ui.HusunPalette.Cream
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ProgressRing((s.percent / 100).toFloat(), Modifier.size(132.dp), color = hc.gold, track = cream.copy(alpha = 0.15f), stroke = 11.dp) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(ar("%.1f".format(Locale.US, s.percent)) + "٪", fontWeight = FontWeight.Bold, fontSize = 22.sp, color = cream)
                            Text("من القرآن", fontSize = 12.sp, color = cream.copy(alpha = 0.8f))
                        }
                    }
                    Column(Modifier.padding(start = 16.dp)) {
                        val level = Levels.of(s.points)
                        val next = Levels.next(s.points)
                        Text("المستوى: ${level.name}", style = MaterialTheme.typography.titleMedium, color = cream)
                        Text("${ar(s.points)} نقطة", fontWeight = FontWeight.Bold, color = com.alhusun.khamsa.ui.HusunPalette.GoldLight)
                        if (next != null) {
                            com.alhusun.khamsa.ui.GoldProgressBar((s.points - level.minPoints).toFloat() / (next.minPoints - level.minPoints), Modifier.padding(vertical = 6.dp))
                            Text("بقي ${ar(next.minPoints - s.points)} نقطة لمستوى «${next.name}»", fontSize = 12.sp, color = cream.copy(alpha = 0.8f))
                        }
                        Text("النقاط على الالتزام والمراجعة لا على السرعة", fontSize = 11.sp, color = cream.copy(alpha = 0.7f))
                    }
                }
            }
            SectionCard {
                Text("شارات الأجزاء", style = MaterialTheme.typography.titleMedium)
                Text("${ar(s.completedJuz.size)} من ٣٠ جزءًا", color = hc.textSecondary, fontSize = 13.sp)
                VSpace(8.dp)
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..30).forEach { j ->
                        val got = j in s.completedJuz
                        Box(
                            Modifier.size(30.dp).clip(androidx.compose.foundation.shape.CircleShape)
                                .background(if (got) hc.gold else hc.goldLight.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center,
                        ) { Text(ar(j), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (got) com.alhusun.khamsa.ui.HusunPalette.GreenDark else hc.textSecondary) }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile(ar(s.memorizedPages), "صفحة محفوظة", Modifier.weight(1f))
                StatTile(ar(s.completedJuz.size), "جزءًا مكتملًا", Modifier.weight(1f), hc.gold)
                StatTile(ar(s.streak), "يومًا متتاليًا", Modifier.weight(1f), hc.gold)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile(ar(s.bestStreak), "أطول سلسلة", Modifier.weight(1f))
                StatTile(ar(s.reviewedPages), "صفحة روجعت", Modifier.weight(1f))
                StatTile(ar(s.weakCount), "صفحة ضعيفة", Modifier.weight(1f), hc.missed)
            }
            SectionCard {
                Text("الختم المتوقّع", style = MaterialTheme.typography.titleMedium)
                Text((if (s.memorizedPages >= QuranData.PAGES - 2) "تمّ الحفظ بحمد الله — " else "") + (s.expectedFinish?.let { "${Dates.gregorian(it)} — ${Dates.hijri(it)}" } ?: ""), color = if (hc.dark) hc.goldLight else MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                Text("يتحدّث تلقائيًا حسب تقدّمك الفعلي وسرعتك.", fontSize = 12.sp)
            }
            SectionCard {
                Text("هذا الأسبوع", style = MaterialTheme.typography.titleMedium)
                StatLine("حفظ جديد", "${ar(s.weekPagesNew)} صفحة")
                StatLine("مراجعة", "${ar(s.weekPagesReviewed)} صفحة")
                StatLine("الالتزام بالخطة", "${ar(s.weekCommitment)}٪")
                VSpace(6.dp)
                Text("هذا الشهر", style = MaterialTheme.typography.titleMedium)
                StatLine("حفظ جديد", "${ar(s.monthPagesNew)} صفحة")
                StatLine("مراجعة", "${ar(s.monthPagesReviewed)} صفحة")
                StatLine("الالتزام بالخطة", "${ar(s.monthCommitment)}٪")
                StatLine("الاختبار العشوائي", "${ar(s.correctTests)} صحيحة من ${ar(s.totalTests)}")
            }
            SectionCard {
                Text("الحفظ الجديد في الأسابيع الأخيرة", style = MaterialTheme.typography.titleMedium)
                VSpace(8.dp)
                WeeklyBars(weekly)
            }
            SectionCard {
                Text("خريطة الالتزام اليومية", style = MaterialTheme.typography.titleMedium)
                Text("كل مربع يوم: درجات الأخضر حسب نسبة ما أنجزت، والذهبي يوم بدأته ولم تكمله، والباهت يوم فائت.", fontSize = 12.sp, color = hc.textSecondary)
                VSpace(8.dp)
                Heatmap(heat, DayOfWeek.of(p.firstTubeDay))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                com.alhusun.khamsa.ui.SecondaryButton("الأوسمة", { nav.navigate("badges") }, Modifier.weight(1f), icon = Icons.Outlined.EmojiEvents)
                com.alhusun.khamsa.ui.SecondaryButton("الضعيفة", { nav.navigate("weak") }, Modifier.weight(1f), icon = Icons.Outlined.Warning)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                com.alhusun.khamsa.ui.SecondaryButton("اختبار", { nav.navigate("test") }, Modifier.weight(1f), icon = Icons.Outlined.Quiz)
                com.alhusun.khamsa.ui.SecondaryButton("تقرير", { launch { Sharing.shareText(context, Sharing.weeklyReport(c.repo, p.id)) } }, Modifier.weight(1f), icon = Icons.Outlined.Share)
            }
        }
    }
}

@Composable
private fun StatLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun WeeklyBars(data: List<Pair<LocalDate, Int>>) {
    val hc = LocalHusunColors.current
    val max = (data.maxOfOrNull { it.second } ?: 0).coerceAtLeast(7)
    val barColor = hc.gold
    val track = MaterialTheme.colorScheme.surfaceVariant
    Column {
        Canvas(Modifier.fillMaxWidth().height(140.dp)) {
            val n = data.size.coerceAtLeast(1)
            val slot = size.width / n
            val bw = slot * 0.6f
            data.forEachIndexed { i, (_, v) ->
                // RTL: most recent week on the left end of reading order (rightmost is oldest).
                val x = size.width - (i + 1) * slot + (slot - bw) / 2
                drawRoundRect(track, Offset(x, 0f), Size(bw, size.height), CornerRadius(8f, 8f))
                val h = size.height * v / max
                drawRoundRect(barColor, Offset(x, size.height - h), Size(bw, h), CornerRadius(8f, 8f))
            }
        }
        Row(Modifier.fillMaxWidth()) {
            data.forEach { (d, v) ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(ar(v), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(Dates.short(d), fontSize = 9.sp, textAlign = TextAlign.Center, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun Heatmap(days: List<DayStat>, weekStart: DayOfWeek) {
    val hc = LocalHusunColors.current
    val empty = MaterialTheme.colorScheme.surfaceVariant
    val green = if (hc.dark) com.alhusun.khamsa.ui.HusunPalette.NightSuccess else com.alhusun.khamsa.ui.HusunPalette.Green
    if (days.isEmpty()) { Text("لا بيانات بعد"); return }
    val start = days.first().date.with(TemporalAdjusters.previousOrSame(weekStart))
    val byDate = days.associateBy { it.date }
    val weeks = ((days.last().date.toEpochDay() - start.toEpochDay()) / 7 + 1).toInt()
    val cell = 14.dp
    Row(Modifier.horizontalScroll(rememberScrollState(), reverseScrolling = true)) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            (0..6).forEach { r -> Text(WEEKDAYS_AR[weekStart.plus(r.toLong())]!!.take(2), fontSize = 9.sp, modifier = Modifier.height(cell)) }
        }
        Canvas(Modifier.padding(start = 4.dp).size(width = (cell + 3.dp) * weeks, height = (cell + 3.dp) * 7)) {
            val c = cell.toPx()
            val g = 3.dp.toPx()
            for (w in 0 until weeks) for (r in 0..6) {
                val d = start.plusDays((w * 7 + r).toLong())
                val st = byDate[d]
                val color = when {
                    st == null -> empty.copy(alpha = 0.4f)
                    d == LocalDate.now() && !st.committed -> empty
                    st.committed -> green.copy(alpha = 0.40f + 0.60f * (if (st.total == 0) 1f else st.done.toFloat() / st.total))
                    st.done > 0 -> hc.gold.copy(alpha = 0.6f)
                    else -> green.copy(alpha = 0.10f)
                }
                drawRoundRect(color, Offset(w * (c + g), r * (c + g)), Size(c, c), CornerRadius(4f, 4f))
            }
        }
    }
}
