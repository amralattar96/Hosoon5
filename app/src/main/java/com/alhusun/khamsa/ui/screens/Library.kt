package com.alhusun.khamsa.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import com.alhusun.khamsa.ui.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.alhusun.khamsa.audio.AyahReciter
import com.alhusun.khamsa.audio.ReciterCatalog
import com.alhusun.khamsa.audio.SurahReciter
import com.alhusun.khamsa.domain.RecitationMatcher
import com.alhusun.khamsa.quran.AyahKey
import com.alhusun.khamsa.quran.MushafEdition
import com.alhusun.khamsa.quran.ar
import com.alhusun.khamsa.ui.HusunTopBar
import com.alhusun.khamsa.ui.LocalContainer
import com.alhusun.khamsa.ui.LocalHusunColors
import com.alhusun.khamsa.ui.LocalProfile
import com.alhusun.khamsa.ui.LocalQuran
import com.alhusun.khamsa.ui.Pill
import com.alhusun.khamsa.ui.SectionCard
import com.alhusun.khamsa.ui.VSpace
import com.alhusun.khamsa.ui.rememberLaunch
import com.alhusun.khamsa.work.SurahDownloadWorker

private fun matches(query: String, vararg fields: String): Boolean {
    if (query.isBlank()) return true
    val q = RecitationMatcher.skeleton(query).ifEmpty { query.trim().lowercase() }
    return fields.any { f -> RecitationMatcher.skeleton(f).contains(q) || f.lowercase().contains(query.trim().lowercase()) }
}

/** "المصاحف والقرّاء": Mushaf editions and a searchable list of reciters with details and playback. */
@Composable
fun LibraryScreen(nav: NavHostController, initialTab: Int = 0) {
    var tab by remember { mutableIntStateOf(initialTab) }
    Column(Modifier.fillMaxSize()) {
        HusunTopBar("المصاحف والقرّاء", onBack = { nav.popBackStack() })
        TabRow(tab) {
            Tab(tab == 0, { tab = 0 }, text = { Text("المصاحف") })
            Tab(tab == 1, { tab = 1 }, text = { Text("القرّاء") })
        }
        if (tab == 0) EditionsList(nav) else RecitersList(nav)
    }
}

@Composable
private fun EditionsList(nav: NavHostController) {
    val c = LocalContainer.current
    val hc = LocalHusunColors.current
    c.prefs.changes.collectAsState().value
    val current = c.prefs.mushafEdition
    var confirm by remember { mutableStateOf<MushafEdition?>(null) }
    LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("كل المصاحف بترقيم صفحات مصحف المدينة (٦٠٤ صفحات)، فلا تتغيّر خطة الحفظ عند التبديل بينها.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(MushafEdition.entries) { e ->
            SectionCard(accent = if (e.id == current) hc.gold else null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(e.title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    if (e.id == current) Pill("المختار", hc.done)
                }
                e.subtitle?.let { Text(it, color = hc.textSecondary, style = MaterialTheme.typography.bodyMedium) }
                e.details.forEach { Text("• $it", fontSize = 14.sp) }
                if (e == com.alhusun.khamsa.quran.MushafEdition.THEMATIC) androidx.compose.material3.TextButton(onClick = { nav.navigate("data_sources") }) { Text("مصادر البيانات") }
                if (e.id != current) OutlinedButton(onClick = {
                    // Switching between the two printed layouts moves 19 late page boundaries.
                    if ((e.id == 1) != (current == 1)) confirm = e else c.prefs.mushafEdition = e.id
                }, modifier = Modifier.semantics { contentDescription = "اختيار ${e.title}" }) { Text("اختيار هذا المصحف") }
            }
        }
    }
    confirm?.let { e ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("تغيير طبعة المصحف") },
            text = { Text("ستُعرض الصفحات حسب «${e.title}». الطبعتان تختلفان في بداية ١٩ صفحة في الأجزاء الأخيرة، وأرقام صفحاتك المحفوظة تبقى كما هي.") },
            confirmButton = { TextButton(onClick = { c.prefs.mushafEdition = e.id; confirm = null }) { Text("تغيير") } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("إلغاء") } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecitersList(nav: NavHostController) {
    val c = LocalContainer.current
    val p = LocalProfile.current
    val context = LocalContext.current
    val launch = rememberLaunch()
    c.prefs.changes.collectAsState().value
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableIntStateOf(0) } // 0 all, 1 per-ayah, 2 full surahs
    var refreshNote by remember { mutableStateOf<String?>(null) }
    var surahList by remember { mutableStateOf(ReciterCatalog.mp3Quran(context)) }
    val ayahList = remember { ReciterCatalog.everyAyah(context) }
    val ayahShown = ayahList.filter { filter != 2 && matches(query, it.ar, it.en, it.style) }
    val surahShown = surahList.filter { filter != 1 && matches(query, it.name, *it.moshaf.map { m -> m.name }.toTypedArray()) }
    LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            OutlinedTextField(query, { query = it }, leadingIcon = { Icon(Icons.Outlined.Search, null) }, label = { Text("ابحث عن قارئ أو رواية") },
                singleLine = true, modifier = Modifier.fillMaxWidth())
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(filter == 0, { filter = 0 }, label = { Text("الكل") })
                FilterChip(filter == 1, { filter = 1 }, label = { Text("آية بآية (${ar(ayahList.size)})") })
                FilterChip(filter == 2, { filter = 2 }, label = { Text("سور كاملة (${ar(surahList.size)})") })
            }
            Text("«آية بآية» تتيح تلاوة الصفحة وتمييز الآية والتكرار؛ «سور كاملة» تلاوة السورة كاملة بروايات متعددة.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (ayahShown.isNotEmpty()) item { Text("آية بآية — everyayah.com", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) }
        items(ayahShown, key = { "a" + it.id }) { r -> AyahReciterRow(r, r.id == p.reciter) { nav.navigate("reciter/ayah/${r.id}") } }
        if (surahShown.isNotEmpty()) item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("سور كاملة — mp3quran.net", Modifier.weight(1f), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                TextButton(onClick = {
                    refreshNote = "جارٍ التحديث…"
                    launch {
                        ReciterCatalog.refresh(context).onSuccess { n -> surahList = ReciterCatalog.mp3Quran(context); refreshNote = "تم التحديث: ${ar(n)} قارئًا" }
                            .onFailure { refreshNote = "تعذّر الاتصال — تُعرض القائمة المحفوظة" }
                    }
                }) { Text("تحديث القائمة") }
            }
            refreshNote?.let { Text(it, fontSize = 12.sp) }
        }
        items(surahShown, key = { "s" + it.id }) { r -> SurahReciterRow(r, r.moshaf.any { it.id == c.prefs.surahMoshaf }) { nav.navigate("reciter/surah/${r.id}") } }
        if (ayahShown.isEmpty() && surahShown.isEmpty()) item { Text("لا نتائج", color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun AyahReciterRow(r: AyahReciter, chosen: Boolean, onClick: () -> Unit) {
    val hc = LocalHusunColors.current
    SectionCard(Modifier.clickable(onClick = onClick).semantics { contentDescription = "القارئ ${r.ar} ${r.bitrate}" }, accent = if (chosen) hc.gold else null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(r.ar, fontWeight = FontWeight.Bold)
                Text("${r.style} • ${r.bitrate} • آية بآية", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (chosen) Pill("الافتراضي", hc.done)
        }
    }
}

@Composable
private fun SurahReciterRow(r: SurahReciter, chosen: Boolean, onClick: () -> Unit) {
    val hc = LocalHusunColors.current
    SectionCard(Modifier.clickable(onClick = onClick), accent = if (chosen) hc.gold else null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(r.name, fontWeight = FontWeight.Bold)
                Text(r.moshaf.joinToString(" • ") { it.name }, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
            }
            if (chosen) Pill("قارئ السور", hc.done)
        }
    }
}

/** Details of one reciter, with playback, default selection and offline download. */
@Composable
fun ReciterDetailScreen(nav: NavHostController, kind: String, id: String) {
    val context = LocalContext.current
    if (kind == "ayah") {
        val r = ReciterCatalog.everyAyah(context).firstOrNull { it.id == id } ?: return
        AyahReciterDetail(nav, r)
    } else {
        val r = ReciterCatalog.mp3Quran(context).firstOrNull { it.id.toString() == id } ?: return
        SurahReciterDetail(nav, r)
    }
}

@Composable
private fun AyahReciterDetail(nav: NavHostController, r: AyahReciter) {
    val c = LocalContainer.current
    val p = LocalProfile.current
    val q = LocalQuran.current
    val hc = LocalHusunColors.current
    val launch = rememberLaunch()
    val audio by c.audio.state.collectAsState()
    Column(Modifier.fillMaxSize()) {
        HusunTopBar(r.ar, onBack = { nav.popBackStack() })
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionCard(accent = hc.gold) {
                Text(r.ar, style = MaterialTheme.typography.titleLarge)
                if (r.en != r.ar) Text(r.en, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LabeledLine("نوع التلاوة", r.style)
                LabeledLine("الجودة", r.bitrate)
                LabeledLine("التقسيم", "آية بآية — للمصحف كاملًا")
                LabeledLine("المصدر", "everyayah.com (تشغيل مباشر أو تنزيل)")
            }
            FilledTonalButton(onClick = { c.audio.play(q.ayahs.filter { it.sura == 1 }.map { it.key }, r.id, "الفاتحة — ${r.ar}", speed = c.prefs.playbackSpeed) }, Modifier.fillMaxWidth()) {
                Icon(Icons.Outlined.PlayArrow, null); Text("  استمع للفاتحة")
            }
            FilledTonalButton(onClick = { c.audio.play(listOf(AyahKey(2, 255)), r.id, "آية الكرسي — ${r.ar}", speed = c.prefs.playbackSpeed) }, Modifier.fillMaxWidth()) {
                Icon(Icons.Outlined.PlayArrow, null); Text("  استمع لآية الكرسي")
            }
            if (p.reciter == r.id) Text("✓ هذا هو القارئ الافتراضي للصفحات والتحضير والاستماع", color = hc.done, fontWeight = FontWeight.Bold)
            else Button(onClick = { launch { c.repo.updateProfile(p.copy(reciter = r.id), regenerateToday = false) } }, Modifier.fillMaxWidth()) { Text("اجعله القارئ الافتراضي") }
            OutlinedButton(onClick = {
                launch { if (p.reciter != r.id) c.repo.updateProfile(p.copy(reciter = r.id), regenerateToday = false); nav.navigate("downloads") }
            }, Modifier.fillMaxWidth()) { Icon(Icons.Outlined.Download, null); Text("  تنزيل للاستماع دون اتصال") }
            if (audio.active) AudioMiniBar(audio, onToggle = { c.audio.toggle() }, onStop = { c.audio.stop() })
        }
    }
}

@Composable
private fun LabeledLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
        Text(value, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SurahReciterDetail(nav: NavHostController, r: SurahReciter) {
    val c = LocalContainer.current
    val q = LocalQuran.current
    val hc = LocalHusunColors.current
    val context = LocalContext.current
    c.prefs.changes.collectAsState().value
    var moshafId by remember { mutableIntStateOf(r.moshaf.firstOrNull { it.id == c.prefs.surahMoshaf }?.id ?: r.moshaf.first().id) }
    val m = r.moshaf.first { it.id == moshafId }
    val audio by c.audio.state.collectAsState()
    val works by remember(moshafId) { WorkManager.getInstance(context).getWorkInfosByTagFlow(SurahDownloadWorker.tag(moshafId)) }.collectAsState(initial = emptyList())
    var refresh by remember { mutableIntStateOf(0) }
    val running = works.any { it.state == WorkInfo.State.RUNNING || it.state == WorkInfo.State.ENQUEUED }
    LaunchedEffect(running) { while (running) { kotlinx.coroutines.delay(1500); refresh++ } }
    val downloaded = remember(moshafId, refresh, works.map { it.state }) { m.surahSet.filter { ReciterCatalog.surahFile(context, m.id, it).exists() }.toSet() }
    Column(Modifier.fillMaxSize()) {
        HusunTopBar(r.name, onBack = { nav.popBackStack() })
        LazyColumn(Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
                SectionCard(accent = hc.gold) {
                    Text(r.name, style = MaterialTheme.typography.titleLarge)
                    if (r.moshaf.size > 1) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        r.moshaf.forEach { mm -> FilterChip(mm.id == moshafId, { moshafId = mm.id }, label = { Text(mm.name) }) }
                    }
                    LabeledLine("الرواية / النوع", m.name)
                    LabeledLine("السور المتاحة", "${ar(m.surahSet.size)} من ١١٤")
                    LabeledLine("المنزَّل", "${ar(downloaded.size)} سورة")
                    LabeledLine("المصدر", "mp3quran.net (تشغيل مباشر أو تنزيل)")
                }
                VSpace(6.dp)
                if (c.prefs.surahMoshaf == m.id) Text("✓ قارئ السور المختار", color = hc.done, fontWeight = FontWeight.Bold)
                else Button(onClick = { c.prefs.surahMoshaf = m.id }, Modifier.fillMaxWidth()) { Text("اختره قارئًا للسور") }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { SurahDownloadWorker.enqueue(context, m.id, m.surahSet.toIntArray()) }, enabled = !running) { Text("تنزيل كل السور") }
                    if (running) OutlinedButton(onClick = { WorkManager.getInstance(context).cancelAllWorkByTag(SurahDownloadWorker.tag(m.id)) }) { Text("إيقاف") }
                }
                if (audio.active) AudioMiniBar(audio, onToggle = { c.audio.toggle() }, onStop = { c.audio.stop() })
            }
            items(m.surahSet.toList(), key = { it }) { s ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("${ar(s)}. ${q.sura(s).name}", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                    IconButton(onClick = {
                        val list = m.surahSet.toList()
                        c.audio.playSurahs(m, r.name, list, list.indexOf(s), c.prefs.playbackSpeed)
                    }, modifier = Modifier.semantics { contentDescription = "تشغيل سورة ${q.sura(s).name}" }) { Icon(Icons.Outlined.PlayArrow, null) }
                    if (s in downloaded) {
                        Icon(Icons.Outlined.CheckCircle, "منزّلة", tint = hc.done)
                        IconButton(onClick = { ReciterCatalog.surahFile(context, m.id, s).delete(); refresh++ }) { Icon(Icons.Outlined.Delete, "حذف") }
                    } else IconButton(onClick = { SurahDownloadWorker.enqueue(context, m.id, intArrayOf(s)) }) { Icon(Icons.Outlined.Download, "تنزيل") }
                }
            }
        }
    }
}
