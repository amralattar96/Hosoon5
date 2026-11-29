package com.alhusun.khamsa.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFloatingActionButton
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.navigation.NavHostController
import com.alhusun.khamsa.data.Rating
import com.alhusun.khamsa.data.RecordingEntity
import com.alhusun.khamsa.domain.BadgeDef
import com.alhusun.khamsa.domain.Badges
import com.alhusun.khamsa.quran.Ayah
import com.alhusun.khamsa.quran.ar
import com.alhusun.khamsa.share.Dates
import com.alhusun.khamsa.share.Recorder
import com.alhusun.khamsa.share.RecordingPlayer
import com.alhusun.khamsa.share.Sharing
import com.alhusun.khamsa.ui.BadgeMedallion
import com.alhusun.khamsa.ui.EmptyNote
import com.alhusun.khamsa.ui.Hafs
import com.alhusun.khamsa.ui.HusunTopBar
import com.alhusun.khamsa.ui.LocalContainer
import com.alhusun.khamsa.ui.LocalHusunColors
import com.alhusun.khamsa.ui.LocalProfile
import com.alhusun.khamsa.ui.LocalQuran
import com.alhusun.khamsa.ui.SectionCard
import com.alhusun.khamsa.ui.VSpace
import com.alhusun.khamsa.ui.openMushaf
import com.alhusun.khamsa.ui.rememberLaunch
import kotlinx.coroutines.delay
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

// ------------------------------------------------------------------ badges

@Composable
fun BadgesScreen(nav: NavHostController) {
    val c = LocalContainer.current
    val p = LocalProfile.current
    val context = LocalContext.current
    val earned by remember(p.id) { c.repo.observeBadges(p.id) }.collectAsState(initial = emptyList())
    val map = earned.associateBy { it.badgeId }
    var detail by remember { mutableStateOf<BadgeDef?>(null) }
    Column(Modifier.fillMaxSize()) {
        HusunTopBar("الأوسمة والشهادات", onBack = { nav.popBackStack() })
        LazyVerticalGrid(GridCells.Adaptive(104.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text("وسام لكل جزء تُتمّه (${ar(earned.count { it.badgeId.startsWith("juz_") })} من ٣٠)", style = MaterialTheme.typography.titleMedium)
            }
            items(Badges.juzBadges) { b -> BadgeCell(b, map.containsKey(b.id)) { detail = b } }
            item(span = { GridItemSpan(maxLineSpan) }) { Text("محطّات خاصة", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp)) }
            items(Badges.milestones) { b -> BadgeCell(b, map.containsKey(b.id)) { detail = b } }
        }
    }
    detail?.let { b ->
        val got = map[b.id]
        AlertDialog(
            onDismissRequest = { detail = null },
            title = { Text(b.title) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    BadgeMedallion(b, got != null, Modifier.size(140.dp))
                    VSpace(8.dp)
                    Text(b.subtitle, textAlign = TextAlign.Center)
                    if (got != null) {
                        val d = Instant.ofEpochMilli(got.awardedAt).atZone(ZoneId.systemDefault()).toLocalDate()
                        Text("نلته في ${Dates.gregorian(d)}", color = MaterialTheme.colorScheme.primary)
                    } else Text("لم تنله بعد — واصل!", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                if (got != null && (b.juz > 0 || b.id == "m30")) Button(onClick = {
                    Sharing.shareCertificate(context, p.name, b, Instant.ofEpochMilli(got.awardedAt).atZone(ZoneId.systemDefault()).toLocalDate())
                }) { Text("مشاركة الشهادة") }
            },
            dismissButton = { TextButton(onClick = { detail = null }) { Text("إغلاق") } },
        )
    }
}

@Composable
private fun BadgeCell(b: BadgeDef, earned: Boolean, onClick: () -> Unit) {
    Column(Modifier.clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        BadgeMedallion(b, earned, Modifier.fillMaxWidth().aspectRatio(1f).padding(6.dp))
        Text(b.title, fontSize = 12.sp, textAlign = TextAlign.Center, fontWeight = if (earned) FontWeight.Bold else FontWeight.Normal,
            color = if (earned) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
    }
}

// ------------------------------------------------------------------ weak pages

@Composable
fun WeakPagesScreen(nav: NavHostController) {
    val c = LocalContainer.current
    val p = LocalProfile.current
    val q = LocalQuran.current
    val hc = LocalHusunColors.current
    val launch = rememberLaunch()
    val weak by remember(p.id) { c.repo.observeWeak(p.id) }.collectAsState(initial = emptyList())
    val all by remember(p.id) { c.repo.observeMemorized(p.id) }.collectAsState(initial = emptyList())
    var markPage by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize()) {
        HusunTopBar("الصفحات الضعيفة", onBack = { nav.popBackStack() })
        LazyColumn(Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Text("الصفحات التي قيّمتها «ضعيفة» تُضاف إلى مهمة مراجعة إضافية يومية. بعد مراجعتها اضغط «تمّت المراجعة» فتخرج من القائمة.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (weak.isEmpty()) item { EmptyNote("لا صفحات ضعيفة — ما شاء الله") }
            items(weak, key = { it.page }) { w ->
                SectionCard(accent = hc.missed) {
                    Text(q.pageLabel(w.page), style = MaterialTheme.typography.titleMedium)
                    Text("ضعيفة منذ ${Dates.short(LocalDate.ofEpochDay(w.weakSince))} • روجعت ${ar(w.weakReviews)} مرة", fontSize = 13.sp)
                    VSpace(6.dp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { nav.openMushaf(w.page) }) { Text("افتح") }
                        Button(onClick = { launch { c.repo.resolveWeak(p.id, w.page, mastered = false) } }) { Text("تمّت المراجعة") }
                        Button(onClick = { launch { c.repo.resolveWeak(p.id, w.page, mastered = true) } }, colors = ButtonDefaults.buttonColors(containerColor = hc.done)) { Text("أتقنتها") }
                    }
                }
            }
            item {
                SectionCard {
                    Text("وضع علامة «ضعيفة» على صفحة محفوظة", style = MaterialTheme.typography.titleMedium)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(markPage, { markPage = it.filter(Char::isDigit).take(3) }, label = { Text("رقم الصفحة") }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        TextButton(onClick = {
                            val pg = markPage.toIntOrNull() ?: return@TextButton
                            if (all.any { it.page == pg }) launch { c.repo.setRating(p.id, pg, Rating.WEAK); markPage = "" }
                        }) { Text("إضافة") }
                    }
                    val pg = markPage.toIntOrNull()
                    if (pg != null && all.none { it.page == pg }) Text("هذه الصفحة ليست ضمن المحفوظ", color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
                }
            }
        }
    }
}

// ------------------------------------------------------------------ random test

@Composable
fun RandomTestScreen(nav: NavHostController) {
    val c = LocalContainer.current
    val p = LocalProfile.current
    val q = LocalQuran.current
    val hc = LocalHusunColors.current
    val launch = rememberLaunch()
    val memorized by remember(p.id) { c.repo.observeMemorized(p.id) }.collectAsState(initial = null)
    var current by remember { mutableStateOf<Ayah?>(null) }
    var revealed by remember { mutableStateOf(false) }
    var score by remember { mutableIntStateOf(0) }
    var count by remember { mutableIntStateOf(0) }
    fun pick() {
        val pages = memorized?.map { it.page } ?: return
        if (pages.isEmpty()) { current = null; return }
        val page = pages.random()
        current = q.pageAyahs(page).random()
        revealed = false
    }
    LaunchedEffect(memorized != null) { if (current == null) pick() }
    Column(Modifier.fillMaxSize()) {
        HusunTopBar("اختبار عشوائي", onBack = { nav.popBackStack() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp)) {
            val a = current
            if (memorized?.isEmpty() == true || a == null) { EmptyNote("احفظ بعض الصفحات أولًا ثم اختبر نفسك هنا"); return@Column }
            Text("النتيجة: ${ar(score)} من ${ar(count)}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            VSpace(8.dp)
            SectionCard {
                Text("اقرأ من حفظك الآية ${ar(a.ayah)} من سورة ${q.sura(a.sura).name}", style = MaterialTheme.typography.titleMedium)
                val prev = q.ayahOrNull(a.sura, a.ayah - 1)
                if (prev != null) {
                    Text("وقبلها قوله تعالى:", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(prev.text, fontFamily = Hafs, fontSize = 22.sp, lineHeight = 44.sp)
                } else Text("وهي أول آية في السورة", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("تبدأ بـ: «${a.text.split(' ').take(2).joinToString(" ")} …»", fontFamily = Hafs, fontSize = 20.sp)
            }
            VSpace(12.dp)
            if (!revealed) Button(onClick = { revealed = true }, Modifier.fillMaxWidth()) { Text("قرأتها — أظهر الآية") }
            else {
                SectionCard(accent = hc.gold) {
                    Text(androidx.compose.ui.text.buildAnnotatedString {
                        append(a.text + " ")
                        withStyle(androidx.compose.ui.text.SpanStyle(fontFamily = com.alhusun.khamsa.ui.Amiri, color = hc.gold)) { append("\uFD3F" + ar(a.ayah) + "\uFD3E") }
                    }, fontFamily = Hafs, fontSize = 24.sp, lineHeight = 48.sp)
                    Text(q.pageLabel(a.page), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = { c.audio.play(listOf(a.key), p.reciter, "اختبار", speed = c.prefs.playbackSpeed) }) { Text("استمع إليها") }
                }
                VSpace(8.dp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        launch { c.repo.recordTest(p.id, a.sura, a.ayah, a.page, true) }
                        score++; count++; pick()
                    }, Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = hc.done)) { Text("أصبت") }
                    Button(onClick = {
                        launch { c.repo.recordTest(p.id, a.sura, a.ayah, a.page, false) }
                        count++; pick()
                    }, Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = hc.gold)) { Text("أخطأت") }
                }
                TextButton(onClick = {
                    launch { c.repo.recordTest(p.id, a.sura, a.ayah, a.page, false); c.repo.setRating(p.id, a.page, Rating.WEAK) }
                    count++; pick()
                }) { Text("أخطأت — أضف الصفحة إلى الضعيفة") }
            }
        }
    }
}

// ------------------------------------------------------------------ recordings

@Composable
fun RecordingsScreen(nav: NavHostController, page: Int) {
    val c = LocalContainer.current
    val p = LocalProfile.current
    val q = LocalQuran.current
    val hc = LocalHusunColors.current
    val context = LocalContext.current
    val launch = rememberLaunch()
    val recordings by remember(p.id) { c.repo.observeRecordings(p.id) }.collectAsState(initial = emptyList())
    val recorder = remember { Recorder(context) }
    val player = remember { RecordingPlayer() }
    var recording by remember { mutableStateOf(false) }
    var elapsed by remember { mutableLongStateOf(0L) }
    var playing by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var targetPage by remember { mutableIntStateOf(if (page in 1..604) page else c.prefs.lastPage) }
    var pending by remember { mutableStateOf(false) }

    fun startRec() {
        val f = File(c.repo.recordingsDir(p.id), "p${targetPage}_${System.currentTimeMillis()}.m4a")
        runCatching { recorder.start(f); recording = true; error = null }.onFailure { error = "تعذّر بدء التسجيل" }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok && pending) startRec() else if (!ok) error = "يلزم السماح باستخدام الميكروفون للتسجيل"
        pending = false
    }
    DisposableEffect(Unit) { onDispose { recorder.stop(); player.stop() } }
    LaunchedEffect(recording) {
        val start = System.currentTimeMillis()
        while (recording) { elapsed = System.currentTimeMillis() - start; delay(200) }
    }
    Column(Modifier.fillMaxSize()) {
        HusunTopBar("تسجيل تلاوتي", onBack = { nav.popBackStack() })
        Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("سجّل تلاوتك لصفحة ثم استمع إليها لتصحيح نطقك بنفسك. التسجيلات محفوظة على جهازك فقط.", textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
            VSpace(8.dp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { if (targetPage > 1) targetPage-- }, enabled = !recording) { Text("‹") }
                Text(q.pageLabel(targetPage), style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = { if (targetPage < 604) targetPage++ }, enabled = !recording) { Text("›") }
            }
            VSpace(8.dp)
            LargeFloatingActionButton(
                onClick = {
                    if (recording) {
                        recording = false
                        recorder.stop()?.let { (f, dur) ->
                            launch { c.repo.addRecording(RecordingEntity(profileId = p.id, page = targetPage, fileName = f.name, createdAt = System.currentTimeMillis(), durationMs = dur)) }
                        }
                    } else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) startRec()
                    else { pending = true; permission.launch(Manifest.permission.RECORD_AUDIO) }
                },
                containerColor = if (recording) hc.missed else MaterialTheme.colorScheme.primaryContainer,
            ) { Icon(if (recording) Icons.Filled.Stop else Icons.Filled.FiberManualRecord, if (recording) "إيقاف" else "تسجيل", tint = if (recording) androidx.compose.ui.graphics.Color.White else hc.missed) }
            if (recording) Text("جارٍ التسجيل ${ar("%d:%02d".format(elapsed / 60000, (elapsed / 1000) % 60))}", color = hc.missed)
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            FilledTonalButton(onClick = { nav.openMushaf(targetPage) }) { Text("افتح الصفحة في المصحف") }
        }
        LazyColumn(Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (recordings.isEmpty()) item { EmptyNote("لا تسجيلات بعد") }
            items(recordings, key = { it.id }) { r ->
                val f = File(c.repo.recordingsDir(p.id), r.fileName)
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = {
                            if (playing == f.absolutePath) { player.stop(); playing = null }
                            else if (f.exists()) { player.play(f) { playing = null }; playing = f.absolutePath }
                        }) { Icon(if (playing == f.absolutePath) Icons.Filled.Stop else Icons.Filled.PlayArrow, "تشغيل") }
                        Column(Modifier.weight(1f)) {
                            Text(q.pageLabel(r.page), fontWeight = FontWeight.Bold)
                            val d = Instant.ofEpochMilli(r.createdAt).atZone(ZoneId.systemDefault())
                            Text("${Dates.short(d.toLocalDate())} • ${ar("%d:%02d".format(r.durationMs / 60000, (r.durationMs / 1000) % 60))}", fontSize = 13.sp)
                        }
                        IconButton(onClick = { if (playing == f.absolutePath) player.stop(); launch { c.repo.deleteRecording(r) } }) { Icon(Icons.Filled.Delete, "حذف") }
                    }
                }
            }
        }
    }
    Box(Modifier)
}
