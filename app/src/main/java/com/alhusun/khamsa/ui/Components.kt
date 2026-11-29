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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HusunTopBar(title: String, onBack: (() -> Unit)? = null, actions: @Composable () -> Unit = {}) {
    CenterAlignedTopAppBar(
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        navigationIcon = {
            if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "رجوع") }
        },
        actions = { actions() },
        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = MaterialTheme.colorScheme.background),
    )
}

@Composable
fun SectionCard(modifier: Modifier = Modifier, accent: Color? = null, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            if (accent != null) Box(Modifier.width(5.dp).fillMaxHeight().background(accent))
            Column(Modifier.padding(16.dp), content = content)
        }
    }
}

@Composable
fun FortressBadge(n: Int, color: Color, size: Dp = 34.dp) {
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) { star(center, this.size.minDimension / 2, 8, color, 0.72f) }
        Text(ar(n), color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.42f).sp)
    }
}

/** Badge medallion drawn from its design (star points, palette, ornament). */
@Composable
fun BadgeMedallion(def: BadgeDef, earned: Boolean, modifier: Modifier = Modifier, label: String? = null) {
    val d = def.design
    val primary = if (earned) d.primary else Color(0xFF9E9E9E)
    val secondary = if (earned) d.secondary else Color(0xFFE0E0E0)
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
            color = secondary, fontWeight = FontWeight.Bold, fontFamily = Amiri,
            fontSize = 22.sp, textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun ProgressRing(fraction: Float, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary, track: Color = MaterialTheme.colorScheme.surfaceVariant, stroke: Dp = 10.dp, center: @Composable () -> Unit = {}) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val s = stroke.toPx()
            val tl = Offset(s / 2, s / 2)
            val sz = Size(size.width - s, size.height - s)
            drawArc(track, 0f, 360f, false, tl, sz, style = Stroke(s))
            drawArc(color, -90f, 360f * fraction.coerceIn(0f, 1f), false, tl, sz, style = Stroke(s, cap = androidx.compose.ui.graphics.StrokeCap.Round))
        }
        center()
    }
}

@Composable
fun StatTile(value: String, label: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surface).padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, color = color, fontSize = 24.sp, fontWeight = FontWeight.Bold, fontFamily = Amiri)
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@Composable
fun Pill(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text, color = color, fontSize = 13.sp, fontWeight = FontWeight.Bold,
        modifier = modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.12f)).padding(horizontal = 10.dp, vertical = 3.dp),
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
