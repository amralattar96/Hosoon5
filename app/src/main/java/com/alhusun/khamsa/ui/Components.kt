package com.alhusun.khamsa.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alhusun.khamsa.domain.BadgeDef
import com.alhusun.khamsa.quran.ar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

fun DrawScope.star(center: Offset, r: Float, points: Int, color: Color, innerRatio: Float = 0.6f, rotation: Float = 0f) {
    val path = Path()
    val n = points * 2
    for (i in 0 until n) {
        val rr = if (i % 2 == 0) r else r * innerRatio
        val a = PI * i / points - PI / 2 + rotation
        val x = center.x + (rr * cos(a)).toFloat()
        val y = center.y + (rr * sin(a)).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, color)
}

/** Subtle repeating eight-pointed star pattern used behind headers. */
@Composable
fun IslamicPattern(modifier: Modifier = Modifier, color: Color = Color.White.copy(alpha = 0.08f), cell: Dp = 44.dp) {
    Canvas(modifier) {
        val c = cell.toPx()
        var y = 0f
        var row = 0
        while (y < size.height + c) {
            var x = if (row % 2 == 0) 0f else c / 2
            while (x < size.width + c) {
                star(Offset(x, y), c * 0.32f, 8, color, 0.7f)
                x += c
            }
            y += c * 0.75f; row++
        }
    }
}

/**
 * Screen header: bold title with a short gold bar under it (36×3dp), optional back arrow and actions,
 * on the cream background.
 */
@Composable
fun HusunTopBar(title: String, onBack: (() -> Unit)? = null, actions: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).statusBarsPadding()
            .padding(start = if (onBack != null) 4.dp else 16.dp, end = 8.dp, top = 8.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, "رجوع", tint = MaterialTheme.colorScheme.onBackground)
        }
        Column(Modifier.weight(1f).padding(start = if (onBack != null) 4.dp else 0.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground, maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            GoldUnderline()
        }
        Row(verticalAlignment = Alignment.CenterVertically) { actions() }
    }
}

/** The short gold bar under every screen title. */
@Composable
fun GoldUnderline(modifier: Modifier = Modifier) =
    Box(modifier.padding(top = 2.dp).size(36.dp, 3.dp).clip(RoundedCornerShape(50)).background(LocalHusunColors.current.gold))

/** White card: ~24dp corners, a very light shadow. [accent] adds a thin colored edge on the start side. */
@Composable
fun SectionCard(modifier: Modifier = Modifier, accent: Color? = null, container: Color? = null, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth().cardEnter(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = container ?: LocalHusunColors.current.card),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        // The accent edge is drawn behind the content (no intrinsic measuring, which squashes FlowRow content).
        val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
        Column(
            Modifier.fillMaxWidth().then(
                if (accent == null) Modifier else Modifier.drawBehind {
                    val w = 4.dp.toPx(); val inset = 18.dp.toPx()
                    if (size.height > 2 * inset) drawRoundRect(
                        accent, topLeft = androidx.compose.ui.geometry.Offset(if (rtl) size.width - w else 0f, inset),
                        size = androidx.compose.ui.geometry.Size(w, size.height - 2 * inset),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(w / 2, w / 2),
                    )
                }
            ).padding(start = if (accent != null) 20.dp else 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
            content = content,
        )
    }
}

/** Icons of the five fortresses: open book, clock, history, shield, pen. */
fun fortressIcon(n: Int): ImageVector = when (n) {
    1 -> Icons.AutoMirrored.Outlined.MenuBook
    2 -> Icons.Outlined.Schedule
    3 -> Icons.Outlined.History
    4 -> Icons.Outlined.Shield
    else -> Icons.Outlined.Edit
}

/** A fortress icon inside its fixed light-tint circle. */
@Composable
fun FortressIcon(n: Int, size: Dp = 44.dp) {
    val hc = LocalHusunColors.current
    Box(Modifier.size(size).clip(CircleShape).background(hc.fortressTint[(n - 1).coerceIn(0, 4)]), contentAlignment = Alignment.Center) {
        Icon(fortressIcon(n), null, tint = if (hc.dark) hc.goldLight else MaterialTheme.colorScheme.primary, modifier = Modifier.size(size * 0.52f))
    }
}

/** Kept for existing call sites: the fortress number becomes its icon circle. */
@Composable
fun FortressBadge(n: Int, @Suppress("UNUSED_PARAMETER") color: Color, size: Dp = 34.dp) = FortressIcon(n, size)

/** Any icon inside a soft colored circle (settings rows, list rows). */
@Composable
fun IconCircle(icon: ImageVector, tint: Color = LocalHusunColors.current.fortressTint[0], size: Dp = 40.dp, iconColor: Color? = null) {
    val hc = LocalHusunColors.current
    Box(Modifier.size(size).clip(CircleShape).background(tint), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = iconColor ?: if (hc.dark) hc.goldLight else MaterialTheme.colorScheme.primary, modifier = Modifier.size(size * 0.55f))
    }
}

/** Row of a grouped settings card: icon circle, title, description, chevron on the opposite side. */
@Composable
fun SettingsRow(
    icon: ImageVector, title: String, description: String? = null, tint: Color = LocalHusunColors.current.fortressTint[0],
    danger: Boolean = false, trailing: (@Composable () -> Unit)? = null, onClick: () -> Unit,
) {
    val hc = LocalHusunColors.current
    val red = MaterialTheme.colorScheme.error
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconCircle(icon, if (danger) red.copy(alpha = 0.10f) else tint, iconColor = if (danger) red else null)
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = if (danger) red else MaterialTheme.colorScheme.onSurface)
            if (description != null) Text(description, style = MaterialTheme.typography.bodyMedium, color = hc.textSecondary)
        }
        if (trailing != null) trailing()
        else Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, null, tint = hc.textSecondary.copy(alpha = 0.6f))
    }
}

/** A white card grouping several [SettingsRow]s, separated by hairlines. */
@Composable
fun GroupedCard(modifier: Modifier = Modifier, title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth()) {
        if (title != null) Text(title, style = MaterialTheme.typography.titleSmall, color = LocalHusunColors.current.textSecondary,
            modifier = Modifier.padding(start = 8.dp, bottom = 6.dp))
        Card(
            Modifier.fillMaxWidth().cardEnter(), shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = LocalHusunColors.current.card),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        ) { Column(Modifier.padding(vertical = 6.dp), content = content) }
    }
}

@Composable
fun RowDivider() = androidx.compose.material3.HorizontalDivider(Modifier.padding(start = 70.dp, end = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)

/** Primary button: full width, ~56dp, fully rounded, green with bold cream text. */
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, icon: ImageVector? = null, gold: Boolean = false) {
    val hc = LocalHusunColors.current
    androidx.compose.material3.Button(
        onClick = onClick, enabled = enabled, modifier = modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(50),
        colors = if (gold) androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = hc.gold, contentColor = HusunPalette.GreenDark)
        else androidx.compose.material3.ButtonDefaults.buttonColors(),
    ) {
        if (icon != null) { Icon(icon, null, Modifier.size(20.dp)); HSpace(8.dp) }
        Text(text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

/** Secondary button: gold outline. */
@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, icon: ImageVector? = null) {
    androidx.compose.material3.OutlinedButton(
        onClick = onClick, enabled = enabled, modifier = modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(50),
        border = androidx.compose.foundation.BorderStroke(1.5.dp, LocalHusunColors.current.gold),
    ) {
        if (icon != null) { Icon(icon, null, Modifier.size(20.dp)); HSpace(8.dp) }
        Text(text, fontWeight = FontWeight.Bold)
    }
}

/** Capsule chip: selected = primary green with cream text, unselected = white with grey text. */
@Composable
fun HusunChip(selected: Boolean, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val hc = LocalHusunColors.current
    val bg = if (selected) MaterialTheme.colorScheme.secondaryContainer else hc.card
    val fg = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else hc.textSecondary
    Box(
        modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(50)).background(bg)
            .then(if (selected) Modifier else Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(50)))
            .clickable(onClick = onClick).semantics { this.selected = selected }.padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = fg, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, fontSize = 14.sp) }
}

/** Quantity editor with − and + buttons. */
@Composable
fun Stepper(value: String, onMinus: () -> Unit, onPlus: () -> Unit, minusEnabled: Boolean = true, plusEnabled: Boolean = true) {
    val hc = LocalHusunColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        StepButton("−", "إنقاص", minusEnabled, onMinus)
        Text(value, Modifier.widthIn(min = 56.dp), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.onSurface)
        StepButton("+", "زيادة", plusEnabled, onPlus)
    }
}

@Composable
private fun StepButton(sign: String, label: String, enabled: Boolean, onClick: () -> Unit) {
    val hc = LocalHusunColors.current
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(if (enabled) MaterialTheme.colorScheme.primary else hc.textSecondary.copy(alpha = 0.2f))
            .clickable(enabled = enabled, onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Text(sign, color = MaterialTheme.colorScheme.onPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold) }
}

/** Completion mark: a ring that fills with gold when the task is done, with a soft gold pulse. */
@Composable
fun CompletionCircle(done: Boolean, label: String?, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val hc = LocalHusunColors.current
    val reduce = rememberReduceMotion()
    val fill by androidx.compose.animation.core.animateFloatAsState(if (done) 1f else 0f, tween(if (reduce) 0 else 350), label = "fill")
    val pulse = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(done) {
        if (done && !reduce) { pulse.snapTo(0f); pulse.animateTo(1f, tween(700)) }
    }
    Box(
        modifier.size(48.dp).clip(CircleShape).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .then(if (label != null) Modifier.semantics { contentDescription = label } else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(30.dp)) {
            val r = size.minDimension / 2
            val p = pulse.value
            if (p in 0.01f..0.99f) drawCircle(hc.gold.copy(alpha = 0.35f * (1 - p)), r * (1f + 0.6f * p))
            drawCircle(hc.gold.copy(alpha = 0.9f), r * fill)
            drawCircle(if (done) hc.gold else hc.textSecondary.copy(alpha = 0.45f), r - 1.dp.toPx(), style = Stroke(2.dp.toPx()))
        }
        if (done) Icon(Icons.Outlined.Check, null, tint = Color.White, modifier = Modifier.size(18.dp))
    }
}

/** Thin progress bar: gold on a pale track, green when complete. */
@Composable
fun GoldProgressBar(fraction: Float, modifier: Modifier = Modifier) {
    val hc = LocalHusunColors.current
    val reduce = rememberReduceMotion()
    val f by androidx.compose.animation.core.animateFloatAsState(fraction.coerceIn(0f, 1f), tween(if (reduce) 0 else 400), label = "bar")
    Box(modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)).background(hc.gold.copy(alpha = 0.15f))) {
        Box(Modifier.fillMaxWidth(f).fillMaxHeight().clip(RoundedCornerShape(50)).background(if (f >= 1f) hc.done else hc.gold))
    }
}

/**
 * Dark-green hero card with a faint eight-point-star / Arabic lattice watermark (decoration only,
 * never behind Quran text).
 */
@Composable
fun HeroCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val hc = LocalHusunColors.current
    Box(
        modifier.fillMaxWidth().cardEnter().clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(HusunPalette.Green, HusunPalette.GreenDark))),
    ) {
        StarWatermark(Modifier.matchParentSize())
        Column(Modifier.padding(20.dp), content = content)
    }
}

/** Islamic geometric watermark at ~7% opacity: eight-pointed stars on an Arabic lattice. */
@Composable
fun StarWatermark(modifier: Modifier = Modifier, color: Color = HusunPalette.GoldLight.copy(alpha = 0.07f)) {
    Canvas(modifier) {
        val sw = 1.dp.toPx()
        val big = size.height * 0.75f
        // A large eight-pointed star on the end side, plus a light lattice.
        val c = Offset(size.width * 0.12f, size.height * 0.5f)
        rubElHizb(c, big * 0.62f, color, strokeWidth = sw * 2)
        rubElHizb(c, big * 0.42f, color, strokeWidth = sw * 1.5f)
        drawCircle(color, big * 0.18f, c, style = Stroke(sw * 1.5f))
        val cell = 48.dp.toPx()
        var y = 0f
        while (y < size.height + cell) {
            var x = 0f
            while (x < size.width + cell) {
                star(Offset(x, y), cell * 0.16f, 8, color, 0.55f)
                x += cell
            }
            y += cell
        }
    }
}

/** True when the system "remove animations" setting is on. */
@Composable
fun rememberReduceMotion(): Boolean {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    return remember {
        runCatching { android.provider.Settings.Global.getFloat(ctx.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
            .getOrDefault(false)
    }
}

/** Card entrance: fade in with a small rise (200ms); skipped when animations are reduced. */
fun Modifier.cardEnter(): Modifier = composed {
    val reduce = rememberReduceMotion()
    var shown by remember { mutableStateOf(reduce) }
    LaunchedEffect(Unit) { shown = true }
    val t by androidx.compose.animation.core.animateFloatAsState(if (shown) 1f else 0f, tween(if (reduce) 0 else 200), label = "enter")
    graphicsLayer { alpha = 0.0f + t; translationY = (1f - t) * 12.dp.toPx() }
}

/** Badge medallion drawn from its design (star points, palette, ornament). */
@Composable
fun BadgeMedallion(def: BadgeDef, earned: Boolean, modifier: Modifier = Modifier, label: String? = null) {
    val d = def.design
    val primary = if (earned) d.primary else HusunPalette.TextSecondary.copy(alpha = 0.45f)
    val secondary = if (earned) d.secondary else HusunPalette.GoldLight.copy(alpha = 0.35f)
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2
            star(center, r, d.points, secondary, 0.78f)
            star(center, r * 0.86f, d.points, primary, 0.78f, rotation = (PI / d.points).toFloat())
            drawCircle(secondary, r * 0.55f, center)
            drawCircle(primary, r * 0.48f, center)
            when (d.ornament) {
                0 -> drawCircle(secondary, r * 0.40f, center, style = Stroke(r * 0.04f))
                1 -> star(center, r * 0.42f, 4, secondary.copy(alpha = 0.35f), 0.5f)
                2 -> rotate(22.5f) { drawRect(secondary.copy(alpha = 0.3f), Offset(center.x - r * 0.28f, center.y - r * 0.28f), Size(r * 0.56f, r * 0.56f)) }
                else -> star(center, r * 0.42f, 12, secondary.copy(alpha = 0.3f), 0.8f)
            }
        }
        Text(
            label ?: if (def.juz > 0) ar(def.juz) else "★",
            color = secondary, fontWeight = FontWeight.Bold, fontFamily = Cairo,
            fontSize = 22.sp, textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun ProgressRing(fraction: Float, modifier: Modifier = Modifier, color: Color = LocalHusunColors.current.gold, track: Color = LocalHusunColors.current.gold.copy(alpha = 0.15f), stroke: Dp = 10.dp, center: @Composable () -> Unit = {}) {
    val reduce = rememberReduceMotion()
    val animated by androidx.compose.animation.core.animateFloatAsState(fraction, tween(if (reduce) 0 else 600), label = "ring")
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val s = stroke.toPx()
            val tl = Offset(s / 2, s / 2)
            val sz = Size(size.width - s, size.height - s)
            drawArc(track, 0f, 360f, false, tl, sz, style = Stroke(s))
            drawArc(color, -90f, 360f * animated.coerceIn(0f, 1f), false, tl, sz, style = Stroke(s, cap = androidx.compose.ui.graphics.StrokeCap.Round))
        }
        center()
    }
}

@Composable
fun StatTile(value: String, label: String, modifier: Modifier = Modifier, color: Color = if (LocalHusunColors.current.dark) LocalHusunColors.current.goldLight else MaterialTheme.colorScheme.primary) {
    Column(
        modifier.clip(RoundedCornerShape(24.dp)).background(LocalHusunColors.current.card).padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, color = color, fontSize = 24.sp, fontWeight = FontWeight.Bold, fontFamily = Cairo)
        Text(label, style = MaterialTheme.typography.bodyMedium, color = LocalHusunColors.current.textSecondary, textAlign = TextAlign.Center)
    }
}

@Composable
fun Pill(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text, color = color, fontSize = 13.sp, fontWeight = FontWeight.Bold,
        modifier = modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.12f)).padding(horizontal = 10.dp, vertical = 2.dp),
    )
}

@Composable
fun Dot(color: Color, size: Dp = 10.dp) = Box(Modifier.size(size).clip(CircleShape).background(color))

@Composable
fun Celebration(modifier: Modifier = Modifier, colors: List<Color>) {
    val t = rememberInfiniteTransition(label = "confetti")
    val phase by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart), label = "p")
    Canvas(modifier) {
        val n = 36
        for (i in 0 until n) {
            val seed = (i * 73 % 100) / 100f
            val x = size.width * ((i * 37 % 100) / 100f)
            val y = ((phase + seed) % 1f) * size.height
            val c = colors[i % colors.size]
            rotate(360f * ((phase + seed) % 1f), Offset(x, y)) {
                if (i % 3 == 0) star(Offset(x, y), 10f, 5, c, 0.5f)
                else drawRect(c, Offset(x - 5f, y - 3f), Size(10f, 6f))
            }
        }
    }
}

@Composable
fun EmptyNote(text: String) {
    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@Composable
fun VSpace(h: Dp) = Spacer(Modifier.height(h))

@Composable
fun HSpace(w: Dp) = Spacer(Modifier.width(w))

@Composable
fun LabeledRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = FontWeight.Bold)
    }
}

// ------------------------------------------------------------------ geometric ornaments (M7)

/** Rub al-hizb ۞: two overlapping squares forming an eight-pointed star. */
fun DrawScope.rubElHizb(center: Offset, r: Float, color: Color, strokeWidth: Float? = null) {
    for (rot in listOf(0f, 45f)) rotate(rot, center) {
        val half = r * 0.72f
        if (strokeWidth == null) drawRect(color, Offset(center.x - half, center.y - half), Size(half * 2, half * 2))
        else drawRect(color, Offset(center.x - half, center.y - half), Size(half * 2, half * 2), style = Stroke(strokeWidth))
    }
}

/** A thin band of linked eight-pointed stars, used under screen titles. */
@Composable
fun GeometricBand(modifier: Modifier = Modifier, color: Color = LocalHusunColors.current.gold) {
    Canvas(modifier.fillMaxWidth().height(14.dp)) {
        val y = size.height / 2
        val step = 26.dp.toPx()
        drawLine(color.copy(alpha = 0.35f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
        val count = (size.width / step).toInt()
        val start = (size.width - count * step) / 2 + step / 2
        for (i in 0 until count) {
            val c = Offset(start + i * step, y)
            if (i % 2 == 0) rubElHizb(c, 5.dp.toPx(), color.copy(alpha = 0.7f))
            else star(c, 3.dp.toPx(), 4, color.copy(alpha = 0.45f), 0.45f)
        }
    }
}

/** Ornamental divider: line — rub al-hizb — line. */
@Composable
fun OrnamentDivider(modifier: Modifier = Modifier, color: Color = LocalHusunColors.current.gold) {
    Canvas(modifier.fillMaxWidth().height(18.dp)) {
        val y = size.height / 2
        val cx = size.width / 2
        val r = 6.dp.toPx()
        val sw = 1.dp.toPx()
        drawLine(color.copy(alpha = 0.5f), Offset(size.width * 0.08f, y), Offset(cx - r * 1.8f, y), sw)
        drawLine(color.copy(alpha = 0.5f), Offset(cx + r * 1.8f, y), Offset(size.width * 0.92f, y), sw)
        rubElHizb(Offset(cx, y), r, color, strokeWidth = sw * 1.3f)
        drawCircle(color, r * 0.28f, Offset(cx, y))
        star(Offset(cx - r * 2.6f, y), r * 0.45f, 4, color.copy(alpha = 0.6f), 0.4f)
        star(Offset(cx + r * 2.6f, y), r * 0.45f, 4, color.copy(alpha = 0.6f), 0.4f)
    }
}

/** Interlaced octagon / eight-star lattice (girih style), drawn as thin lines for header backgrounds. */
@Composable
fun LatticePattern(modifier: Modifier = Modifier, color: Color = Color.White.copy(alpha = 0.10f), cell: Dp = 56.dp) {
    Canvas(modifier) {
        val c = cell.toPx()
        val sw = 1.dp.toPx()
        var y = 0f
        while (y < size.height + c) {
            var x = 0f
            while (x < size.width + c) {
                val center = Offset(x, y)
                // Octagon
                val oct = Path()
                for (i in 0 until 8) {
                    val a = PI / 8 + i * PI / 4
                    val p = Offset(center.x + (c * 0.42f * cos(a)).toFloat(), center.y + (c * 0.42f * sin(a)).toFloat())
                    if (i == 0) oct.moveTo(p.x, p.y) else oct.lineTo(p.x, p.y)
                }
                oct.close()
                drawPath(oct, color, style = Stroke(sw))
                rubElHizb(center, c * 0.26f, color, strokeWidth = sw)
                // Small star at the cell corner joints
                star(Offset(x + c / 2, y + c / 2), c * 0.09f, 4, color, 0.45f)
                x += c
            }
            y += c
        }
    }
}

/** Double gold frame with small stars at the corners (for Mushaf pages and feature cards). */
fun Modifier.ornateFrame(color: Color, radius: Dp = 10.dp, corners: Boolean = true): Modifier = this.drawBehind {
    val sw = 1.dp.toPx()
    val inset = 3.dp.toPx()
    val rr = androidx.compose.ui.geometry.CornerRadius(radius.toPx(), radius.toPx())
    drawRoundRect(color.copy(alpha = 0.75f), cornerRadius = rr, style = Stroke(sw * 1.4f))
    drawRoundRect(color.copy(alpha = 0.35f), topLeft = Offset(inset, inset), size = Size(size.width - inset * 2, size.height - inset * 2),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius((radius.toPx() - inset).coerceAtLeast(0f)), style = Stroke(sw))
    if (corners) {
        val r = 5.dp.toPx()
        val d = 9.dp.toPx()
        for (p in listOf(Offset(d, d), Offset(size.width - d, d), Offset(d, size.height - d), Offset(size.width - d, size.height - d))) {
            rubElHizb(p, r, color.copy(alpha = 0.55f))
        }
    }
}

/**
 * Drop-in for Material's FilterChip with the app's chip style: full capsule, selected = primary green with
 * cream text, unselected = white with grey text.
 */
@Composable
fun FilterChip(selected: Boolean, onClick: () -> Unit, label: @Composable () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val hc = LocalHusunColors.current
    val bg = if (selected) MaterialTheme.colorScheme.secondaryContainer else hc.card
    val fg = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else hc.textSecondary
    Box(
        modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(50)).background(bg)
            .then(if (selected) Modifier else Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(50)))
            .clickable(enabled = enabled, onClick = onClick).semantics { this.selected = selected }
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f }.padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides fg,
            androidx.compose.material3.LocalTextStyle provides MaterialTheme.typography.bodyMedium.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal),
        ) { label() }
    }
}
