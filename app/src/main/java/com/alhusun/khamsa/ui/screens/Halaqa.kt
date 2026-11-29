package com.alhusun.khamsa.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.alhusun.khamsa.data.CircleEntity
import com.alhusun.khamsa.data.CircleEntryEntity
import com.alhusun.khamsa.data.Halaqa
import com.alhusun.khamsa.data.SyncClient
import com.alhusun.khamsa.quran.ar
import com.alhusun.khamsa.share.Dates
import com.alhusun.khamsa.share.Sharing
import com.alhusun.khamsa.ui.EmptyNote
import com.alhusun.khamsa.ui.HusunTopBar
import com.alhusun.khamsa.ui.LocalContainer
import com.alhusun.khamsa.ui.LocalHusunColors
import com.alhusun.khamsa.ui.LocalProfile
import com.alhusun.khamsa.ui.SectionCard
import com.alhusun.khamsa.ui.VSpace
import com.alhusun.khamsa.ui.rememberLaunch

@Composable
fun HalaqaScreen(nav: NavHostController) {
    val c = LocalContainer.current
    val p = LocalProfile.current
    val launch = rememberLaunch()
    val circles by remember(p.id) { c.db.halaqa().observeCircles(p.id) }.collectAsState(initial = emptyList())
    var create by remember { mutableStateOf(false) }
    var join by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val loggedIn = c.prefs.token.isNotEmpty() && c.prefs.serverUrl.isNotEmpty()

    Column(Modifier.fillMaxSize()) {
        HusunTopBar("الحلقة", onBack = { nav.popBackStack() })
        LazyColumn(Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Text("انضم مع زملائك إلى حلقة وتابعوا معًا جدول الالتزام الأسبوعي: نسبة ما أُنجز من خطة الأسبوع، لا سرعة الحفظ. «وفي ذلك فليتنافس المتنافسون».", color = MaterialTheme.colorScheme.onSurfaceVariant)
                VSpace(8.dp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { create = true }, Modifier.weight(1f)) { Text("إنشاء حلقة") }
                    OutlinedButton(onClick = { join = true }, Modifier.weight(1f)) { Text("الانضمام برمز") }
                }
                message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
            }
            if (circles.isEmpty()) item { EmptyNote("لم تنضم إلى أي حلقة بعد") }
            items(circles, key = { it.id }) { circle -> CircleCard(circle, loggedIn) { message = it } }
        }
    }
    if (create) CircleDialog(
        title = "إنشاء حلقة", askName = true, loggedIn = loggedIn, onDismiss = { create = false },
    ) { name, _, online ->
        create = false
        launch {
            runCatching {
                val code = if (online) SyncClient(c.prefs.serverUrl, c.prefs.token).createCircle(name).code else Halaqa.newCircleCode()
                c.db.halaqa().insertCircle(CircleEntity(profileId = p.id, name = name, code = code, online = online))
                message = "أُنشئت الحلقة. رمزها: $code — شاركه مع زملائك."
            }.onFailure { message = "تعذّر الإنشاء: ${it.message}" }
        }
    }
    if (join) CircleDialog(
        title = "الانضمام إلى حلقة", askName = false, loggedIn = loggedIn, onDismiss = { join = false },
    ) { name, code, online ->
        join = false
        launch {
            runCatching {
                val info = if (online) SyncClient(c.prefs.serverUrl, c.prefs.token).joinCircle(code) else SyncClient.CircleInfo(code.uppercase(), name.ifBlank { "حلقة $code" })
                c.db.halaqa().insertCircle(CircleEntity(profileId = p.id, name = info.name, code = info.code, online = online))
                message = "انضممت إلى «${info.name}»"
            }.onFailure { message = "تعذّر الانضمام: ${it.message}" }
        }
    }
}

@Composable
private fun CircleDialog(title: String, askName: Boolean, loggedIn: Boolean, onDismiss: () -> Unit, onOk: (String, String, Boolean) -> Unit) {
    var name by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var online by remember { mutableStateOf(loggedIn) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(online, { if (loggedIn) online = true }, label = { Text("عبر الخادم") }, enabled = loggedIn)
                    FilterChip(!online, { online = false }, label = { Text("دون اتصال (برموز)") })
                }
                if (!loggedIn) Text("للحلقات المتصلة أنشئ حسابًا من «الحساب والمزامنة». الحلقة دون اتصال تعمل بتبادل رمز أسبوعي عبر أي تطبيق مراسلة.", fontSize = 12.sp)
                if (askName || !online) OutlinedTextField(name, { name = it }, label = { Text("اسم الحلقة") }, singleLine = true)
                if (!askName) OutlinedTextField(code, { code = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(8) }, label = { Text("رمز الحلقة") }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(onClick = { onOk(name.trim(), code.trim(), online) }, enabled = if (askName) name.isNotBlank() else code.length >= 4) { Text("موافق") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } },
    )
}

@Composable
private fun CircleCard(circle: CircleEntity, loggedIn: Boolean, onMessage: (String) -> Unit) {
    val c = LocalContainer.current
    val p = LocalProfile.current
    val hc = LocalHusunColors.current
    val context = LocalContext.current
    val launch = rememberLaunch()
    val week = remember(p) { c.repo.weekStartFor(p).toEpochDay() }
    val entries by remember(circle.id, week) { c.db.halaqa().observeEntries(circle.id, week) }.collectAsState(initial = emptyList())
    var paste by remember { mutableStateOf("") }
    var confirmLeave by remember { mutableStateOf(false) }

    suspend fun refreshSelf(): Halaqa.WeeklyCode {
        val w = c.repo.weekSummary(p.id)
        c.db.halaqa().replaceEntry(CircleEntryEntity(circleId = circle.id, memberName = p.name, weekStart = week, commitment = w.commitment,
            pagesMemorized = w.pagesMemorized, pagesReviewed = w.pagesReviewed, streak = w.streak, updatedAt = System.currentTimeMillis(), isSelf = true))
        return Halaqa.WeeklyCode(p.name, circle.code, week, w.commitment, w.pagesMemorized, w.pagesReviewed, w.streak)
    }

    suspend fun syncOnline() {
        if (!circle.online || !loggedIn) return
        val me = refreshSelf()
        val api = SyncClient(c.prefs.serverUrl, c.prefs.token)
        api.report(circle.code, SyncClient.CircleReport(me.n, me.w, me.k, me.m, me.r, me.s))
        val board = api.leaderboard(circle.code, week)
        for (m in board.members) if (m.displayName != p.name) c.db.halaqa().replaceEntry(
            CircleEntryEntity(circleId = circle.id, memberName = m.displayName, weekStart = week, commitment = m.commitment,
                pagesMemorized = m.pagesMemorized, pagesReviewed = m.pagesReviewed, streak = m.streak, updatedAt = System.currentTimeMillis()))
    }

    LaunchedEffect(circle.id) {
        runCatching { if (circle.online) syncOnline() else refreshSelf() }.onFailure { onMessage("تعذّر تحديث الحلقة: ${it.message}") }
    }

    SectionCard(accent = hc.gold) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(circle.name, style = MaterialTheme.typography.titleMedium)
                Text("الرمز: ${circle.code} • ${if (circle.online) "متصلة" else "دون اتصال"} • أسبوع ${Dates.short(java.time.LocalDate.ofEpochDay(week))}", fontSize = 12.sp)
            }
            TextButton(onClick = { confirmLeave = true }) { Text("مغادرة") }
        }
        VSpace(6.dp)
        Text("جدول الالتزام الأسبوعي", fontWeight = FontWeight.Bold)
        entries.forEachIndexed { i, e ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(10.dp))
                    .background(if (e.isSelf) hc.gold.copy(alpha = 0.15f) else androidx.compose.ui.graphics.Color.Transparent).padding(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(ar(i + 1) + ".", Modifier.padding(end = 6.dp), fontWeight = FontWeight.Bold)
                Column(Modifier.weight(1f)) {
                    Text(e.memberName + if (e.isSelf) " (أنت)" else "", fontWeight = FontWeight.Bold)
                    LinearProgressIndicator(progress = { e.commitment / 100f }, Modifier.fillMaxWidth().padding(vertical = 2.dp), color = hc.done)
                    Text("حفظ ${ar(e.pagesMemorized)} ص • مراجعة ${ar(e.pagesReviewed)} ص • ${ar(e.streak)} يومًا متتاليًا", fontSize = 11.sp)
                }
                Text("${ar(e.commitment)}٪", Modifier.padding(start = 8.dp), fontWeight = FontWeight.Bold, color = hc.done)
            }
        }
        VSpace(6.dp)
        if (circle.online) {
            FilledTonalButton(onClick = { launch { runCatching { syncOnline(); onMessage("تم التحديث") }.onFailure { onMessage("تعذّر التحديث: ${it.message}") } } }) { Text("تحديث الجدول") }
        } else {
            FilledTonalButton(onClick = {
                launch { Sharing.shareText(context, "رمز التزامي الأسبوعي في حلقة «${circle.name}» (الحصون الخمسة):\n" + Halaqa.encode(refreshSelf())) }
            }) { Text("مشاركة رمزي الأسبوعي") }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(paste, { paste = it }, label = { Text("الصق رمز زميل") }, singleLine = true, modifier = Modifier.weight(1f))
                TextButton(onClick = {
                    val code = Halaqa.decode(paste)
                    when {
                        code == null -> onMessage("الرمز غير صالح")
                        code.c != circle.code -> onMessage("هذا الرمز لحلقة أخرى (${code.c})")
                        else -> launch {
                            c.db.halaqa().replaceEntry(CircleEntryEntity(circleId = circle.id, memberName = code.n, weekStart = code.w, commitment = code.k,
                                pagesMemorized = code.m, pagesReviewed = code.r, streak = code.s, updatedAt = System.currentTimeMillis()))
                            paste = ""
                            onMessage(if (code.w == week) "أُضيف ${code.n}" else "أُضيف ${code.n} لأسبوع آخر")
                        }
                    }
                }) { Text("إضافة") }
            }
        }
    }
    if (confirmLeave) AlertDialog(
        onDismissRequest = { confirmLeave = false },
        title = { Text("مغادرة الحلقة؟") },
        text = { Text("ستُحذف بيانات هذه الحلقة من جهازك.") },
        confirmButton = {
            TextButton(onClick = {
                confirmLeave = false
                launch {
                    if (circle.online && loggedIn) runCatching { SyncClient(c.prefs.serverUrl, c.prefs.token).leaveCircle(circle.code) }
                    c.db.halaqa().deleteEntries(circle.id); c.db.halaqa().deleteCircle(circle.id)
                }
            }) { Text("مغادرة") }
        },
        dismissButton = { TextButton(onClick = { confirmLeave = false }) { Text("إلغاء") } },
    )
}
