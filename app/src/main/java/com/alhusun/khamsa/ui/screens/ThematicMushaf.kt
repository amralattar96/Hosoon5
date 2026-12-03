package com.alhusun.khamsa.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alhusun.khamsa.quran.AyahKey
import com.alhusun.khamsa.quran.QuranData
import com.alhusun.khamsa.quran.Theme
import com.alhusun.khamsa.quran.ThemeData
import com.alhusun.khamsa.quran.ar
import com.alhusun.khamsa.ui.Hafs
import com.alhusun.khamsa.ui.HusunPalette
import com.alhusun.khamsa.ui.LocalHusunColors
import com.alhusun.khamsa.ui.MushafOrnament
import com.alhusun.khamsa.ui.ThemeTints
import com.alhusun.khamsa.ui.ornateFrame

/** «الآيات ١–٤» / «الآية ٥». */
fun themeRange(t: Theme): String = if (t.from == t.to) "الآية ${ar(t.from)}" else "الآيات ${ar(t.from)}–${ar(t.to)}"

/**
 * A page of «مصحف التفسير الموضوعي الملون»: justified Uthmani text (Madinah page numbering) where each verse's
 * background is its theme segment's tint. The tint spans the verse, its end marker and the spaces between
 * verses of the same segment, so every segment reads as one continuous block. The Quranic text is never altered.
 */
@Composable
fun ThematicPage(
    q: QuranData, page: Int, themes: ThemeData, scale: Float, medium: Boolean,
    playing: AyahKey?, selected: AyahKey?, hidden: (AyahKey) -> Boolean, focus: Theme?,
    showLegend: Boolean, legendCollapsed: Boolean, onToggleLegend: () -> Unit,
    onSelect: (AyahKey?) -> Unit, onLegendTap: (Theme) -> Unit,
) {
    val hc = LocalHusunColors.current
    val dark = hc.dark
    val ayahs = q.pageAyahs(page)
    // Consecutive verses of the same surah form one paragraph; a new surah starts with its header band.
    val groups = remember(page, q) {
        val out = ArrayList<List<com.alhusun.khamsa.quran.Ayah>>()
        for (a in ayahs) if (out.isEmpty() || out.last().last().sura != a.sura) out += listOf(a) else out[out.lastIndex] = out.last() + a
        out
    }
    val onPage = remember(page, q, themes) { themes.intersecting(ayahs.map { it.key }) }
    val playingColor = if (dark) HusunPalette.GoldLight else Color(0xFF5C430E)
    val selectedColor = if (dark) Color(0xFFB9E4C6) else HusunPalette.Green
    Column(Modifier.fillMaxSize().testTag("thematic_page_$page").verticalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 8.dp)) {
        Column(Modifier.fillMaxWidth().ornateFrame(hc.gold, radius = 6.dp, corners = false).padding(horizontal = 10.dp, vertical = 8.dp)) {
            for (g in groups) {
                if (g.first().ayah == 1) {
                    SuraHeaderLine(q.sura(g.first().sura).name, 44.dp)
                    if (g.first().sura != 1 && g.first().sura != 9) Box(Modifier.fillMaxWidth().padding(vertical = 2.dp), contentAlignment = Alignment.Center) {
                        Text(BASMALA, fontFamily = Hafs, fontSize = (22 * scale).sp, color = hc.pageText)
                    }
                }
                val ranges = ArrayList<Pair<IntRange, AyahKey>>()
                val text: AnnotatedString = buildAnnotatedString {
                    for (a in g) {
                        val t = themes.of(a.sura, a.ayah)
                        val dim = focus != null && t != focus
                        val tint = t?.let { ThemeTints.tint(it.colorIndex, dark, medium) } ?: Color.Transparent
                        val isHidden = hidden(a.key)
                        val textColor = when {
                            isHidden -> Color.Transparent
                            a.key == playing -> playingColor
                            a.key == selected -> selectedColor
                            else -> hc.pageText
                        }
                        val start = length
                        // Background over the verse, its marker and the following space: one continuous block.
                        withStyle(SpanStyle(background = if (dim) tint.copy(alpha = 0.35f) else tint)) {
                            withStyle(SpanStyle(
                                color = if (dim && !isHidden) textColor.copy(alpha = 0.35f) else textColor,
                                // The playing verse stays visible over the tint with an underline, not a background.
                                textDecoration = if (a.key == playing || a.key == selected) TextDecoration.Underline else null,
                            )) { append(a.text) }
                            append(" ")
                            withStyle(SpanStyle(color = (if (dark) hc.gold else Color(0xFF7A5C17)).let { if (dim) it.copy(alpha = 0.35f) else it }, fontFamily = MushafOrnament)) {
                                append("﴿" + ar(a.ayah) + "﴾")
                            }
                            append(" ")
                        }
                        ranges += (start until length) to a.key
                    }
                }
                var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
                Text(
                    text, fontFamily = Hafs, fontSize = (22 * scale).sp, lineHeight = (22 * scale * 1.95f).sp, textAlign = TextAlign.Justify,
                    onTextLayout = { layout = it },
                    modifier = Modifier.fillMaxWidth().testTag("thematic_text").pointerInput(page, g.first().key) {
                        detectTapGestures { pos ->
                            val off = layout?.getOffsetForPosition(pos) ?: return@detectTapGestures
                            onSelect(ranges.firstOrNull { off in it.first }?.second)
                        }
                    },
                )
            }
        }
        Text(ar(page), Modifier.fillMaxWidth().padding(top = 4.dp), textAlign = TextAlign.Center, color = hc.pageText, fontWeight = FontWeight.Bold)
        if (showLegend) ThemeLegend(q, onPage, focus, medium, legendCollapsed, onToggleLegend, onLegendTap)
    }
}

/** «التفسير الموضوعي»: every segment intersecting the page, in verse order, with its colour, title and full range. */
@Composable
fun ThemeLegend(
    q: QuranData, onPage: List<Theme>, focus: Theme?, medium: Boolean,
    collapsed: Boolean, onToggle: () -> Unit, onTap: (Theme) -> Unit,
) {
    val hc = LocalHusunColors.current
    val manySuras = onPage.map { it.sura }.distinct().size > 1
    Column(
        Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(16.dp)).background(hc.card)
            .border(1.dp, hc.gold.copy(alpha = 0.6f), RoundedCornerShape(16.dp)).padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable(onClick = onToggle)
                .semantics { contentDescription = if (collapsed) "إظهار التفسير الموضوعي" else "طي التفسير الموضوعي" },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("التفسير الموضوعي", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            if (collapsed) Text("${ar(onPage.size)} ${if (onPage.size in 3..10) "مواضيع" else "موضوع"}", color = hc.textSecondary, fontSize = 13.sp)
            Icon(if (collapsed) Icons.Outlined.ExpandMore else Icons.Outlined.ExpandLess, null, tint = hc.textSecondary)
        }
        if (!collapsed) onPage.forEach { t ->
            val isFocus = t == focus
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(10.dp))
                    .background(if (isFocus) hc.gold.copy(alpha = 0.16f) else Color.Transparent)
                    .clickable { onTap(t) }.semantics { selected = isFocus }.padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ThemeChip(t, medium)
                Text(t.title, Modifier.weight(1f).padding(horizontal = 10.dp), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                Text((if (manySuras) q.sura(t.sura).name + " " else "") + themeRange(t), fontSize = 13.sp, color = hc.textSecondary)
            }
        }
    }
}

/** Legend-row and verse-sheet colour chip. */
@Composable
fun ThemeChip(t: Theme, medium: Boolean, modifier: Modifier = Modifier) {
    val hc = LocalHusunColors.current
    Box(modifier.size(18.dp).clip(RoundedCornerShape(5.dp)).background(ThemeTints.tint(t.colorIndex, hc.dark, medium))
        .border(1.dp, ThemeTints.border(t.colorIndex, hc.dark), RoundedCornerShape(5.dp)))
}
