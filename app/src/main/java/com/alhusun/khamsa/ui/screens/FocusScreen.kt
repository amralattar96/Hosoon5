package com.alhusun.khamsa.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import com.alhusun.khamsa.ui.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavHostController
import com.alhusun.khamsa.focus.FocusPolicy
import com.alhusun.khamsa.quran.ar
import com.alhusun.khamsa.ui.HusunTopBar
import com.alhusun.khamsa.ui.LocalContainer
import com.alhusun.khamsa.ui.LocalHusunColors
import com.alhusun.khamsa.ui.ProgressRing
import com.alhusun.khamsa.ui.SectionCard
import kotlinx.coroutines.delay

/** "وضع التركيز": lock distracting apps during a memorization session. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusScreen(nav: NavHostController) {
    val c = LocalContainer.current
    val hc = LocalHusunColors.current
    val context = LocalContext.current
    c.prefs.changes.collectAsState().value
    var usage by remember { mutableStateOf(FocusPolicy.hasUsageAccess(context)) }
    var overlay by remember { mutableStateOf(FocusPolicy.canShowOverApps(context)) }
    val enabled = usage && overlay
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { usage = FocusPolicy.hasUsageAccess(context); overlay = FocusPolicy.canShowOverApps(context) }
    }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val endAt = c.prefs.focusEndAt
    val active = endAt > now
    LaunchedEffect(active) { while (active) { delay(1000); now = System.currentTimeMillis() } }
    var minutes by remember { mutableIntStateOf(60) }
    var custom by remember { mutableStateOf("") }
    var explain by remember { mutableStateOf(false) }
    var confirmEnd by remember { mutableStateOf(false) }
    val essentials = remember { FocusPolicy.essentials(context) }
    val apps = remember { FocusPolicy.launchableApps(context).filter { it.second != context.packageName } }
    val allowed = c.prefs.focusAllowed

    Column(Modifier.fillMaxSize()) {
        HusunTopBar("وضع التركيز", onBack = { nav.popBackStack() })
        LazyColumn(Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Text("أثناء جلسة الحفظ تُقفل التطبيقات المشتّتة. الهاتف والرسائل والمنبّه والإعدادات ولوحة المفاتيح والشاشة الرئيسية وهذا التطبيق لا تُقفل أبدًا.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            item {
                SectionCard(accent = if (enabled) hc.done else hc.missed) {
                    Text("الأذونات المطلوبة", fontWeight = FontWeight.Bold)
                    Text("تُستخدم أثناء الجلسة فقط لمعرفة التطبيق المفتوح وعرض شاشة القفل فوقه، دون قراءة محتوى الشاشة ودون إرسال أي بيانات.", fontSize = 13.sp)
                    PermissionRow("الوصول إلى بيانات الاستخدام", "لمعرفة التطبيق المفتوح الآن", usage) {
                        context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                    PermissionRow("الظهور فوق التطبيقات الأخرى", "لعرض شاشة القفل فوق التطبيق المقفل", overlay) {
                        context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                    if (!enabled) Text("فعّل الإذنين ثم ارجع إلى هذه الصفحة.", color = hc.missed, fontSize = 13.sp)
                }
            }
            item {
                SectionCard(accent = hc.gold) {
                    if (active) {
                        val left = endAt - now
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ProgressRing(1f, Modifier.padding(end = 12.dp).size(64.dp), color = hc.gold) {
                                Text(ar(((left + 59_999) / 60_000).toInt()), fontWeight = FontWeight.Bold)
                            }
                            Column(Modifier.weight(1f)) {
                                Text("الجلسة جارية", style = MaterialTheme.typography.titleMedium)
                                Text("بقي ${ar(((left + 59_999) / 60_000).toInt())} دقيقة — التطبيقات غير المسموح بها مقفلة")
                            }
                        }
                        Button(onClick = { confirmEnd = true }, Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = hc.missed)) { Text("إنهاء الجلسة الآن") }
                    } else {
                        Text("مدة الجلسة", fontWeight = FontWeight.Bold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(30, 60, 90, 120).forEach { m -> FilterChip(minutes == m && custom.isBlank(), { minutes = m; custom = "" }, label = { Text("${ar(m)} دقيقة") }) }
                        }
                        OutlinedTextField(custom, { custom = it.filter(Char::isDigit).take(3) }, label = { Text("مدة أخرى بالدقائق") }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                        val dur = custom.toIntOrNull()?.coerceIn(5, 600) ?: minutes
                        Button(onClick = {
                            if (!enabled) explain = true else {
                                c.prefs.focusEndAt = System.currentTimeMillis() + dur * 60_000L
                                com.alhusun.khamsa.focus.FocusMonitorService.start(context)
                            }
                            now = System.currentTimeMillis()
                        }, Modifier.fillMaxWidth()) { Text("ابدأ جلسة ${ar(dur)} دقيقة") }
                    }
                }
            }
            item { Text("التطبيقات المسموح بها أثناء الجلسة", style = MaterialTheme.typography.titleMedium) }
            items(apps, key = { it.second }) { (label, pkg) ->
                val essential = pkg in essentials
                val isAllowed = essential || pkg in allowed
                Row(
                    Modifier.fillMaxWidth().toggleable(isAllowed, enabled = !essential) { on ->
                        c.prefs.focusAllowed = if (on) allowed + pkg else allowed - pkg
                    }.padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(isAllowed, null, enabled = !essential)
                    Column(Modifier.weight(1f)) {
                        Text(label)
                        if (essential) Text("أساسي — لا يُقفل أبدًا", fontSize = 11.sp, color = hc.done)
                    }
                }
            }
        }
    }
    if (explain) AlertDialog(
        onDismissRequest = { explain = false },
        title = { Text("تفعيل وضع التركيز") },
        text = { Text("يحتاج وضع التركيز إذنين من إعدادات الهاتف:\n١. «الوصول إلى بيانات الاستخدام» لمعرفة التطبيق المفتوح.\n٢. «الظهور فوق التطبيقات الأخرى» لعرض شاشة القفل.\n\nاضغط على كل إذن في الصفحة واختر «الحصون الخمسة» ثم فعّله. يمكنك إلغاؤهما في أي وقت.") },
        confirmButton = { TextButton(onClick = { explain = false }) { Text("حسنًا") } },
    )
    if (confirmEnd) AlertDialog(
        onDismissRequest = { confirmEnd = false },
        title = { Text("إنهاء جلسة التركيز؟") },
        text = { Text("ستُفتح كل التطبيقات مرة أخرى.") },
        confirmButton = { TextButton(onClick = { confirmEnd = false; c.prefs.focusEndAt = 0L; com.alhusun.khamsa.focus.FocusMonitorService.stop(context) }) { Text("إنهاء") } },
        dismissButton = { OutlinedButton(onClick = { confirmEnd = false }) { Text("متابعة الجلسة") } },
    )
}


@Composable
private fun PermissionRow(title: String, why: String, granted: Boolean, onEnable: () -> Unit) {
    val hc = LocalHusunColors.current
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text((if (granted) "✓ " else "✗ ") + title, color = if (granted) hc.done else hc.missed, fontWeight = FontWeight.Bold)
            Text(why, fontSize = 12.sp)
        }
        if (!granted) OutlinedButton(onClick = onEnable) { Text("تفعيل") }
    }
}
