package com.alhusun.khamsa.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.material.icons.automirrored.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import com.alhusun.khamsa.ui.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.alhusun.khamsa.audio.AudioState
import com.alhusun.khamsa.audio.Reciters
import com.alhusun.khamsa.data.TaskEntity
import com.alhusun.khamsa.domain.TaskType
import com.alhusun.khamsa.quran.AyahKey
import com.alhusun.khamsa.quran.MushafLine
import com.alhusun.khamsa.quran.QuranData
import com.alhusun.khamsa.quran.ar
import com.alhusun.khamsa.ui.Cairo
import com.alhusun.khamsa.ui.MushafOrnament
import com.alhusun.khamsa.ui.Hafs
import com.alhusun.khamsa.ui.LocalContainer
import com.alhusun.khamsa.ui.LocalHusunColors
import com.alhusun.khamsa.ui.LocalProfile
import com.alhusun.khamsa.ui.LocalQuran
import com.alhusun.khamsa.ui.VSpace
import com.alhusun.khamsa.ui.star
import com.alhusun.khamsa.ui.ornateFrame
import com.alhusun.khamsa.ui.rubElHizb
import androidx.compose.ui.draw.drawBehind
import kotlinx.coroutines.launch

private const val MARKER_SCALE = 1.25f

/** Ayah-end ornament: a gold rosette ring with the ayah number in Arabic-Indic digits. */
@Composable
fun AyahMarker(n: Int, fontSize: TextUnit, modifier: Modifier = Modifier) {
    val hc = LocalHusunColors.current
    val gold = if (hc.dark) hc.gold else Color(0xFF8A6A1F) // darker gold for text contrast on cream
    val size = with(LocalDensity.current) { (fontSize * MARKER_SCALE).toDp() }
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        androidx.compose.foundation.Canvas(Modifier.matchParentSize()) {
            val r = this.size.minDimension / 2
            star(center, r * 0.98f, 12, gold.copy(alpha = 0.35f), 0.86f)
            drawCircle(hc.page, r * 0.78f, center)
            drawCircle(gold, r * 0.78f, center, style = androidx.compose.ui.graphics.drawscope.Stroke(r * 0.09f))
            drawCircle(gold, r * 0.62f, center, style = androidx.compose.ui.graphics.drawscope.Stroke(r * 0.04f))
        }
        Text(ar(n), fontSize = fontSize * (if (n >= 100) 0.36f else 0.44f), color = hc.pageText, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
    }
}

/** Gold medallion with the page number (Arabic-Indic digits). */
@Composable
private fun PageMedallion(page: Int) {
    val gold = com.alhusun.khamsa.ui.HusunPalette.Gold
    Box(Modifier.size(44.dp).semantics { contentDescription = "صفحة ${ar(page)}" }, contentAlignment = Alignment.Center) {
        androidx.compose.foundation.Canvas(Modifier.matchParentSize()) {
            val r = size.minDimension / 2
            star(center, r, 8, gold, 0.80f)
            drawCircle(com.alhusun.khamsa.ui.HusunPalette.GoldLight, r * 0.62f, center)
        }
        Text(ar(page), color = com.alhusun.khamsa.ui.HusunPalette.GreenDark, fontWeight = FontWeight.Bold, fontSize = if (page >= 100) 11.sp else 13.sp, maxLines = 1)
    }
}

internal const val BASMALA = "بِسۡمِ ٱللَّهِ ٱلرَّحۡمَٰنِ ٱلرَّحِيمِ"

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun MushafScreen(nav: NavHostController, initialPage: Int, taskId: Long) {
    val c = LocalContainer.current
    val q = LocalQuran.current
    val p = LocalProfile.current
    val hc = LocalHusunColors.current
    val prefsTick by c.prefs.changes.collectAsState()
    val start = (if (initialPage in 1..604) initialPage else c.prefs.lastPage).coerceIn(1, 604)
    val pager = rememberPagerState(initialPage = start - 1) { QuranData.PAGES }
    val scope = rememberCoroutineScope()
    val audio by c.audio.state.collectAsState()
    val task by remember(taskId) { c.db.tasks().observe(taskId) }.collectAsState(initial = null)
    val page = pager.currentPage + 1
    var selected by remember { mutableStateOf<AyahKey?>(null) }
    var showIndex by remember { mutableStateOf(false) }
    var showDisplay by remember { mutableStateOf(false) }
    var showLegend by remember { mutableStateOf(false) }
    var memoMode by remember { mutableStateOf(false) }
    val revealed = remember { mutableStateMapOf<Int, Int>() }
    var repeatAyah by remember { mutableIntStateOf(1) }
    var repeatPage by remember { mutableIntStateOf(1) }
    var followAudio by remember { mutableStateOf(true) }
    val edition = remember(prefsTick) { com.alhusun.khamsa.quran.MushafEdition.of(c.prefs.mushafEdition) }
    val textMode = remember(prefsTick) { c.prefs.textMode } || edition.textOnly
    val textScale = remember(prefsTick) { c.prefs.textScale }
    val thematic = edition == com.alhusun.khamsa.quran.MushafEdition.THEMATIC
    val themes = if (thematic) remember { c.themes } else null
    // «مصحف التفسير الموضوعي»: the highlighted theme segment (legend tap); other verses dim.
    var focus by remember { mutableStateOf<com.alhusun.khamsa.quran.Theme?>(null) }
    var themesOfSura by remember { mutableStateOf<Int?>(null) }
    var themeSearch by remember { mutableStateOf(false) }
    /** Opens the first page of [t] and highlights the segment. */
    fun goToTheme(t: com.alhusun.khamsa.quran.Theme) {
        focus = t
        val sp = q.pageOf(t.sura, t.from)
        if (sp != page) scope.launch { pager.scrollToPage(sp - 1) }
    }

    LaunchedEffect(page) { c.prefs.lastPage = page }
    // Follow the recitation to the next page.
    LaunchedEffect(audio.current) {
        val cur = audio.current ?: return@LaunchedEffect
        val ap = q.pageOf(cur.sura, cur.ayah)
        if (followAudio && audio.playing && ap != page) pager.animateScrollToPage(ap - 1)
    }

    Column(Modifier.fillMaxSize().background(hc.page)) {
        // Top bar: dark green, cream text, gold page medallion.
        val onBar = com.alhusun.khamsa.ui.HusunPalette.Cream
        // One more icon (theme search) in the thematic edition: slightly narrower buttons keep the title readable.
        val ib = if (thematic) Modifier.size(40.dp) else Modifier
        Row(
            Modifier.fillMaxWidth().background(if (hc.dark) com.alhusun.khamsa.ui.HusunPalette.NightSurface else com.alhusun.khamsa.ui.HusunPalette.Green)
                .statusBarsPadding().padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(modifier = ib, onClick = { showIndex = true }) { Icon(Icons.AutoMirrored.Outlined.FormatListBulleted, "الفهرس", tint = onBar) }
            IconButton(modifier = ib, onClick = { nav.navigate("library") }) { Icon(Icons.AutoMirrored.Outlined.LibraryBooks, "المصاحف والقرّاء", tint = onBar) }
            if (thematic) IconButton(modifier = ib, onClick = { themeSearch = true }) { Icon(Icons.Outlined.Search, "البحث في الموضوعات", tint = onBar) }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("سورة " + q.surasOnPage(page).joinToString(" • ") { q.sura(it).name }, fontFamily = Cairo, fontWeight = FontWeight.Bold, fontSize = if (thematic) 15.sp else 17.sp,
                    maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, color = onBar)
                Text(if (thematic) "ج ${ar(q.juzOfPage(page))} • ح ${ar(q.hizbOfPage(page))}" else "الجزء ${ar(q.juzOfPage(page))} • الحزب ${ar(q.hizbOfPage(page))}",
                    fontSize = 12.sp, maxLines = 1, softWrap = false, color = onBar.copy(alpha = 0.75f))
            }
            PageMedallion(page)
            IconButton(modifier = ib, onClick = { memoMode = !memoMode; revealed.clear() }) {
                Icon(if (memoMode) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, "وضع التسميع", tint = if (memoMode) hc.gold else onBar)
            }
            IconButton(modifier = ib, onClick = { showDisplay = true }) { Icon(Icons.Outlined.TextFields, "إعدادات العرض", tint = onBar) }
            IconButton(modifier = ib, onClick = { c.prefs.theme = if (hc.dark) 1 else 2 }) { Icon(if (hc.dark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode, "الوضع الليلي", tint = onBar) }
        }
        task?.let { TaskBanner(q, it) { pg -> scope.launch { pager.animateScrollToPage(pg - 1) } } }
        if (memoMode) MemoBar(
            revealedCount = revealed[page] ?: 0, total = q.pageAyahs(page).size,
            onNext = { revealed[page] = ((revealed[page] ?: 0) + 1).coerceAtMost(q.pageAyahs(page).size) },
            onAll = { revealed[page] = q.pageAyahs(page).size }, onHide = { revealed[page] = 0 },
        )
        if (edition == com.alhusun.khamsa.quran.MushafEdition.TAJWEED) Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
            TextButton(onClick = { showLegend = !showLegend }) { Text(if (showLegend) "إخفاء دليل ألوان التجويد" else "دليل ألوان التجويد") }
            if (showLegend) TajweedLegend()
        }
        if (themes != null && themeSearch) ThemeSearchPanel(q, themes, c.prefs.themeTintMedium, Modifier.weight(1f), onDismiss = { themeSearch = false }) { t ->
            themeSearch = false; selected = null; goToTheme(t)
        }
        else HorizontalPager(pager, Modifier.weight(1f), beyondViewportPageCount = 1, key = { it }) { idx ->
            val pg = idx + 1
            val visible: Set<AyahKey>? = if (!memoMode) null else q.pageAyahs(pg).take(revealed[pg] ?: 0).map { it.key }.toSet()
            val hidden: (AyahKey) -> Boolean = { k -> visible != null && k !in visible }
            val highlight = audio.current?.takeIf { audio.active && !audio.basmala }
            if (themes != null) ThematicPage(
                q, pg, themes, textScale, medium = c.prefs.themeTintMedium, playing = highlight, selected = selected, hidden = hidden, focus = focus,
                showLegend = c.prefs.themeLegend, legendCollapsed = c.prefs.themeLegendCollapsed(p.id),
                onToggleLegend = { c.prefs.setThemeLegendCollapsed(p.id, !c.prefs.themeLegendCollapsed(p.id)) },
                onSelect = { selected = it },
                // A segment that starts on another page: go to its first page, then highlight it.
                onLegendTap = { t -> if (focus == t) focus = null else goToTheme(t) },
            )
            else if (textMode) TextPage(q, pg, textScale, highlight, selected, hidden, edition) { selected = it }
            else MushafPage(q, pg, highlight, selected, hidden, basmalaPlaying = audio.active && audio.basmala && audio.current?.let { q.pageOf(it.sura, 1) == pg } == true) { selected = it }
        }
        // Selected ayah actions
        selected?.let { k ->
            Surface(color = hc.card, shadowElevation = 4.dp) {
                Column(Modifier.fillMaxWidth().padding(8.dp)) {
                    Text("${q.sura(k.sura).name} — الآية ${ar(k.ayah)}", fontWeight = FontWeight.Bold)
                    val kt = themes?.of(k.sura, k.ayah)
                    if (kt != null) {
                        ThemeSheetInfo(kt, c.prefs.themeTintMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TextButton(onClick = { selected = AyahKey(kt.sura, kt.from); goToTheme(kt) }) { Text("بداية الموضوع") }
                            TextButton(onClick = { themesOfSura = kt.sura }) { Text("موضوعات السورة") }
                            TextButton(onClick = {
                                // M12 «نقطة البداية»: the pages before this verse's page count as memorized.
                                nav.navigate("start_point?page=${q.pageOf(k.sura, k.ayah) - 1}"); selected = null
                            }) { Text("ابدأ الحفظ من هنا") }
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = {
                            c.audio.play(listOf(k), p.reciter, "${q.sura(k.sura).name} ${ar(k.ayah)}", repeatEach = 1, repeatAll = repeatAyah.let { if (it == 0) 0 else it }, speed = c.prefs.playbackSpeed)
                            selected = null
                        }) { Text("تكرار الآية" + if (repeatAyah == 0) " ∞" else " ×${ar(repeatAyah)}") }
                        TextButton(onClick = {
                            val list = q.ayahs.subList(q.indexOf(k), q.indexOf(q.pageAyahs(q.pageOf(k.sura, k.ayah)).last().key) + 1).map { it.key }
                            c.audio.play(list, p.reciter, "من ${q.sura(k.sura).name} ${ar(k.ayah)}", repeatEach = 1, repeatAll = 1, speed = c.prefs.playbackSpeed)
                            selected = null
                        }) { Text("تشغيل من هنا") }
                        TextButton(onClick = { nav.navigate("recordings?page=${q.pageOf(k.sura, k.ayah)}"); selected = null }) { Text("تسجيل تلاوتي") }
                        TextButton(onClick = { selected = null }) { Text("إغلاق") }
                    }
                }
            }
        }
        AudioBar(
            audio = audio, repeatAyah = repeatAyah, repeatPage = repeatPage, speed = c.prefs.playbackSpeed,
            onPlayPage = {
                val ayahs = q.pageAyahs(page).map { it.key }
                c.audio.play(ayahs, p.reciter, "صفحة ${ar(page)}", repeatEach = if (repeatAyah == 0) 1 else repeatAyah, repeatAll = repeatPage, speed = c.prefs.playbackSpeed)
                followAudio = true
            },
            onToggle = { c.audio.toggle() }, onStop = { c.audio.stop() }, onNext = { c.audio.next() }, onPrev = { c.audio.previous() },
            onRepeatAyah = { repeatAyah = it }, onRepeatPage = { repeatPage = it },
            onSpeed = { c.prefs.playbackSpeed = it; c.audio.setSpeed(it) },
            onRecord = { nav.navigate("recordings?page=$page") },
            reciter = Reciters.label(p.reciter),
        )
    }

    if (themes != null) themesOfSura?.let { s ->
        SurahThemesDialog(q, themes, s, c.prefs.themeTintMedium, onDismiss = { themesOfSura = null }) { t -> themesOfSura = null; selected = null; goToTheme(t) }
    }
    if (showIndex) IndexDialog(q, onDismiss = { showIndex = false }) { pg -> showIndex = false; scope.launch { pager.scrollToPage(pg - 1) } }
    if (showDisplay) AlertDialog(
        onDismissRequest = { showDisplay = false },
        title = { Text("إعدادات العرض") },
        text = {
            Column {
                Text("طريقة العرض")
                Row {
                    FilterChip(!c.prefs.textMode, { c.prefs.textMode = false }, label = { Text("صفحة المصحف") })
                    Box(Modifier.size(8.dp))
                    FilterChip(c.prefs.textMode, { c.prefs.textMode = true }, label = { Text("نص بخط كبير") })
                }
                VSpace(8.dp)
                Text("حجم الخط (في وضع النص): ${ar((c.prefs.textScale * 100).toInt())}٪")
                Slider(c.prefs.textScale, { c.prefs.textScale = it }, valueRange = 0.8f..2.2f)
                Text("صفحة المصحف تُعرض بسطورها الخمسة عشر كما في مصحف المدينة، وتتّسع لعرض الشاشة. لخط أكبر استخدم وضع النص أو أدر الجهاز.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (thematic) {
                    VSpace(10.dp)
                    Text("مصحف التفسير الموضوعي", fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("إظهار مفتاح الألوان", Modifier.weight(1f))
                        androidx.compose.material3.Switch(c.prefs.themeLegend, { c.prefs.themeLegend = it })
                    }
                    Text("درجة التظليل")
                    Row {
                        FilterChip(!c.prefs.themeTintMedium, { c.prefs.themeTintMedium = false }, label = { Text("خفيف") })
                        Box(Modifier.size(8.dp))
                        FilterChip(c.prefs.themeTintMedium, { c.prefs.themeTintMedium = true }, label = { Text("متوسط") })
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { showDisplay = false }) { Text("تم") } },
    )
}

@Composable
private fun TaskBanner(q: QuranData, t: TaskEntity, onGo: (Int) -> Unit) {
    val hc = LocalHusunColors.current
    val type = TaskType.of(t.type)
    val ranges = com.alhusun.khamsa.domain.PageRange.decodeAll(t.ranges)
    Row(
        Modifier.fillMaxWidth().background(hc.fortress[type.fortress - 1].copy(alpha = 0.15f)).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(type.title + ": ", fontWeight = FontWeight.Bold)
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ranges.take(3).forEach { r ->
                Text(if (r.from == r.to) "ص ${ar(r.from)}" else "ص ${ar(r.from)}–${ar(r.to)}", color = hc.fortress[type.fortress - 1],
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { onGo(r.from) }.padding(4.dp))
            }
        }
    }
}

@Composable
private fun MemoBar(revealedCount: Int, total: Int, onNext: () -> Unit, onAll: () -> Unit, onHide: () -> Unit) {
    val hc = LocalHusunColors.current
    Row(Modifier.fillMaxWidth().background(hc.gold.copy(alpha = 0.18f)).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("وضع التسميع: ${ar(revealedCount)}/${ar(total)}", Modifier.weight(1f), fontWeight = FontWeight.Bold)
        TextButton(onClick = onNext, enabled = revealedCount < total) { Text("أظهر الآية التالية") }
        TextButton(onClick = onAll) { Text("الكل") }
        TextButton(onClick = onHide) { Text("إخفاء") }
    }
}

private data class WordRef(val text: String, val key: AyahKey, val isEnd: Boolean)

/** A Mushaf page drawn with its exact 15 lines, fitted to the screen width. */
@Composable
fun MushafPage(
    q: QuranData, page: Int, highlight: AyahKey?, selected: AyahKey?, hidden: (AyahKey) -> Boolean,
    basmalaPlaying: Boolean = false, onSelect: (AyahKey?) -> Unit,
) {
    val hc = LocalHusunColors.current
    val lines = remember(page, q) { q.pageLines(page) }
    val words = remember(page, q) {
        lines.map { l -> if (l is MushafLine.Words) l.segments.flatMap { s -> s.words.mapIndexed { i, w -> WordRef(w, AyahKey(s.sura, s.ayah), s.endsAyah && i == s.words.lastIndex) } } else emptyList() }
    }
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 8.dp)) {
        val widthPx = with(density) { maxWidth.toPx() }
        // Fit the widest line to the width.
        val base = 20.sp
        val fontSize: TextUnit = remember(page, widthPx, q) {
            val style = TextStyle(fontFamily = Hafs, fontSize = base)
            var maxW = 1f
            for (lw in words) {
                if (lw.isEmpty()) continue
                val markerW = with(density) { (base * MARKER_SCALE).toPx() }
                val w = lw.sumOf { if (it.isEnd) markerW.toDouble() else measurer.measure(it.text, style).size.width.toDouble() }.toFloat() + lw.size * with(density) { 3.dp.toPx() }
                if (w > maxW) maxW = w
            }
            (base.value * (widthPx / maxW)).coerceIn(12f, 34f).sp
        }
        val lineHeight: Dp = with(density) { (fontSize.toPx() * 2.05f).toDp() }
        val centered = page <= 2
        Column(Modifier.fillMaxWidth().ornateFrame(hc.gold, radius = 6.dp, corners = false).padding(horizontal = 8.dp, vertical = 6.dp)) {
            lines.forEachIndexed { i, line ->
                when (line) {
                    is MushafLine.SuraHeader -> SuraHeaderLine(q.sura(line.sura).name, lineHeight)
                    is MushafLine.Basmala -> Box(Modifier.fillMaxWidth().height(lineHeight).background(if (basmalaPlaying) hc.highlight else Color.Transparent), contentAlignment = Alignment.Center) {
                        Text(BASMALA, fontFamily = Hafs, fontSize = fontSize, color = hc.pageText)
                    }
                    is MushafLine.Words -> Row(
                        Modifier.fillMaxWidth().height(lineHeight),
                        horizontalArrangement = if (centered) Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally) else Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        for (w in words[i]) {
                            val isHidden = hidden(w.key) && !w.isEnd
                            val bg = when {
                                w.key == highlight -> hc.highlight
                                w.key == selected -> hc.gold.copy(alpha = 0.22f)
                                else -> Color.Transparent
                            }
                            val tap = Modifier.pointerInput(w.key) { detectTapGestures(onTap = { onSelect(w.key) }) }
                            if (w.isEnd) {
                                AyahMarker(w.key.ayah, fontSize, Modifier.background(bg).then(tap))
                            } else Text(
                                w.text, fontFamily = Hafs, fontSize = fontSize, maxLines = 1, softWrap = false,
                                color = if (isHidden) Color.Transparent else hc.pageText,
                                modifier = Modifier
                                    .background(bg)
                                    .then(if (isHidden) Modifier.background(if (hc.dark) hc.gold.copy(alpha = 0.16f) else com.alhusun.khamsa.ui.HusunPalette.Green.copy(alpha = 0.13f), RoundedCornerShape(6.dp)) else Modifier)
                                    .then(tap),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SuraHeaderLine(name: String, height: Dp) {
    val hc = LocalHusunColors.current
    Box(
        Modifier.fillMaxWidth().height(height).padding(vertical = 2.dp)
            .border(1.5.dp, hc.gold, RoundedCornerShape(50))
            .background(hc.gold.copy(alpha = 0.10f), RoundedCornerShape(50))
            .drawBehind {
                // Rub al-hizb medallions at both ends of the surah title band.
                val r = size.height * 0.30f
                rubElHizb(androidx.compose.ui.geometry.Offset(size.height * 0.55f, size.height / 2), r, hc.gold.copy(alpha = 0.8f), strokeWidth = 1.dp.toPx())
                rubElHizb(androidx.compose.ui.geometry.Offset(size.width - size.height * 0.55f, size.height / 2), r, hc.gold.copy(alpha = 0.8f), strokeWidth = 1.dp.toPx())
            },
        contentAlignment = Alignment.Center,
    ) {
        Text("سُورَةُ $name", fontFamily = MushafOrnament, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = hc.pageText)
    }
}

/** The page's ayahs as flowing text with adjustable size. */
@Composable
fun TextPage(
    q: QuranData, page: Int, scale: Float, highlight: AyahKey?, selected: AyahKey?, hidden: (AyahKey) -> Boolean,
    edition: com.alhusun.khamsa.quran.MushafEdition = com.alhusun.khamsa.quran.MushafEdition.MADINAH, onSelect: (AyahKey?) -> Unit,
) {
    val c = LocalContainer.current
    val tajweed = if (edition == com.alhusun.khamsa.quran.MushafEdition.TAJWEED) c.tajweedText else null
    val imlaei = if (edition == com.alhusun.khamsa.quran.MushafEdition.IMLAEI) c.imlaeiText else null
    val font = if (edition.textOnly) com.alhusun.khamsa.ui.AmiriQuran else Hafs
    val hc = LocalHusunColors.current
    val selColor = hc.gold.copy(alpha = 0.22f)
    val ayahs = q.pageAyahs(page)
    val ranges = ArrayList<Pair<IntRange, AyahKey>>()
    val text: AnnotatedString = buildAnnotatedString {
        for (a in ayahs) {
            if (a.ayah == 1) {
                if (length > 0) append("\n")
                withStyle(SpanStyle(fontFamily = MushafOrnament, fontWeight = FontWeight.Bold, color = hc.gold)) { append("سُورَةُ ${q.sura(a.sura).name}\n") }
                if (a.sura != 1 && a.sura != 9) append("$BASMALA\n")
            }
            val start = length
            val bg = when { a.key == highlight -> hc.highlight; a.key == selected -> selColor; else -> Color.Transparent }
            val isHidden = hidden(a.key)
            withStyle(SpanStyle(background = if (isHidden) (if (hc.dark) hc.gold.copy(alpha = 0.16f) else com.alhusun.khamsa.ui.HusunPalette.Green.copy(alpha = 0.13f)) else bg, color = if (isHidden) Color.Transparent else hc.pageText)) {
                val runs = tajweed?.get(a.key)
                when {
                    runs != null -> runs.forEach { r ->
                        val color = r.rule?.let { com.alhusun.khamsa.quran.TajweedRules.rules.getOrNull(it)?.second }
                        if (color != null && !isHidden) withStyle(SpanStyle(color = color)) { append(r.text) } else append(r.text)
                    }
                    imlaei != null -> append(imlaei[a.key] ?: a.text)
                    else -> append(a.text)
                }
            }
            append(" ")
            withStyle(SpanStyle(color = hc.gold, fontFamily = MushafOrnament)) { append("\uFD3F" + ar(a.ayah) + "\uFD3E") }
            append(" ")
            ranges += (start until length) to a.key
        }
    }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text(
            text, fontFamily = font, fontSize = (24 * scale).sp, lineHeight = (24 * scale * 2.0f).sp, textAlign = TextAlign.Justify,
            onTextLayout = { layout = it },
            modifier = Modifier.fillMaxWidth().pointerInput(page) {
                detectTapGestures { pos ->
                    val off = layout?.getOffsetForPosition(pos) ?: return@detectTapGestures
                    onSelect(ranges.firstOrNull { off in it.first }?.second)
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AudioBar(
    audio: AudioState, repeatAyah: Int, repeatPage: Int, speed: Float, reciter: String,
    onPlayPage: () -> Unit, onToggle: () -> Unit, onStop: () -> Unit, onNext: () -> Unit, onPrev: () -> Unit,
    onRepeatAyah: (Int) -> Unit, onRepeatPage: (Int) -> Unit, onSpeed: (Float) -> Unit, onRecord: () -> Unit,
) {
    var options by remember { mutableStateOf(false) }
    Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
            audio.error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (audio.active) {
                    IconButton(onClick = onPrev) { Icon(Icons.Outlined.SkipPrevious, "السابق") }
                    IconButton(onClick = onToggle) { Icon(if (audio.playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, "تشغيل/إيقاف") }
                    IconButton(onClick = onNext) { Icon(Icons.Outlined.SkipNext, "التالي") }
                    IconButton(onClick = onStop) { Icon(Icons.Outlined.Stop, "إيقاف") }
                } else {
                    Button(onClick = onPlayPage) { Icon(Icons.Outlined.PlayArrow, null); Text(" استمع للصفحة") }
                }
                Column(Modifier.weight(1f).padding(horizontal = 6.dp).clickable { options = !options }) {
                    Text(reciter, fontSize = 12.sp, maxLines = 1)
                    Text("تكرار الآية: ${if (repeatAyah == 0) "∞" else ar(repeatAyah)} • الصفحة: ${if (repeatPage == 0) "∞" else ar(repeatPage)} • السرعة ${ar(speed.toString())}×", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary, maxLines = 1)
                }
                IconButton(onClick = onRecord) { Icon(Icons.Outlined.Mic, "تسجيل") }
            }
            if (options) {
                Text("تكرار كل آية", fontSize = 13.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1, 3, 5, 10, 0).forEach { n -> FilterChip(repeatAyah == n, { onRepeatAyah(n) }, label = { Text(if (n == 0) "∞" else ar(n)) }) }
                }
                Text("تكرار الصفحة (١٠ مرات للتحضير الليلي)", fontSize = 13.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1, 3, 5, 10, 0).forEach { n -> FilterChip(repeatPage == n, { onRepeatPage(n) }, label = { Text(if (n == 0) "∞" else ar(n)) }) }
                }
                Text("سرعة التلاوة", fontSize = 13.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0.75f, 1f, 1.25f, 1.5f, 2f).forEach { s -> FilterChip(speed == s, { onSpeed(s) }, label = { Text(ar(s.toString()) + "×") }) }
                }
            }
        }
    }
}

@Composable
fun AudioMiniBar(audio: AudioState, onToggle: () -> Unit, onStop: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(14.dp)) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onToggle) { Icon(if (audio.playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, null) }
            Text(audio.title + "  (${ar(audio.index + 1)}/${ar(audio.count)})", Modifier.weight(1f), maxLines = 1)
            IconButton(onClick = onStop) { Icon(Icons.Outlined.Stop, null) }
        }
    }
}

@Composable
private fun IndexDialog(q: QuranData, onDismiss: () -> Unit, onGo: (Int) -> Unit) {
    var tab by remember { mutableIntStateOf(0) }
    var pageText by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("الفهرس") },
        text = {
            Column(Modifier.height(460.dp)) {
                TabRow(tab) {
                    Tab(tab == 0, { tab = 0 }, text = { Text("السور") })
                    Tab(tab == 1, { tab = 1 }, text = { Text("الأجزاء") })
                    Tab(tab == 2, { tab = 2 }, text = { Text("صفحة") })
                }
                when (tab) {
                    0 -> LazyColumn { items(q.suras) { s ->
                        Row(Modifier.fillMaxWidth().clickable { onGo(q.suraStartPage(s.index)) }.padding(10.dp)) {
                            Text("${ar(s.index)}. ${s.name}", Modifier.weight(1f), fontFamily = Cairo, fontSize = 18.sp)
                            Text("${s.revelation} • ${ar(s.ayahCount)} آية • ص ${ar(q.suraStartPage(s.index))}", fontSize = 12.sp)
                        }
                    } }
                    1 -> LazyColumn { items((1..30).toList()) { j ->
                        Row(Modifier.fillMaxWidth().clickable { onGo(q.juzStartPage(j)) }.padding(12.dp)) {
                            Text("الجزء ${ar(j)}", Modifier.weight(1f), fontFamily = Cairo, fontSize = 18.sp)
                            Text("ص ${ar(q.juzStartPage(j))}–${ar(q.juzEndPage(j))}", fontSize = 13.sp)
                        }
                    } }
                    else -> Column(Modifier.padding(top = 16.dp)) {
                        OutlinedTextField(pageText, { pageText = it.filter(Char::isDigit).take(3) }, label = { Text("رقم الصفحة (١–٦٠٤)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                        VSpace(8.dp)
                        Button(onClick = { pageText.toIntOrNull()?.takeIf { it in 1..604 }?.let(onGo) }) { Text("اذهب") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("إغلاق") } },
    )
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TajweedLegend() {
    val seen = HashSet<String>()
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        com.alhusun.khamsa.quran.TajweedRules.rules.forEach { (name, color) ->
            if (!seen.add(name)) return@forEach
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.border(1.dp, color.copy(alpha = 0.5f), RoundedCornerShape(50)).padding(horizontal = 8.dp, vertical = 2.dp)) {
                Box(Modifier.size(10.dp).background(color, RoundedCornerShape(50)))
                Text(" $name", fontSize = 12.sp)
            }
        }
    }
}
