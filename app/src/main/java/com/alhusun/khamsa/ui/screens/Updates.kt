package com.alhusun.khamsa.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.alhusun.khamsa.BuildConfig
import com.alhusun.khamsa.data.Changelog
import com.alhusun.khamsa.data.ReleaseNote
import com.alhusun.khamsa.quran.ar
import com.alhusun.khamsa.share.Dates
import com.alhusun.khamsa.ui.HusunTopBar
import com.alhusun.khamsa.ui.LocalContainer
import com.alhusun.khamsa.ui.LocalHusunColors
import com.alhusun.khamsa.ui.Pill
import com.alhusun.khamsa.ui.SectionCard
import com.alhusun.khamsa.ui.rememberLaunch
import java.time.LocalDate

/** "التحديثات": every update with version, date and what changed, newest first. */
@Composable
fun UpdatesScreen(nav: NavHostController) {
    val c = LocalContainer.current
    val hc = LocalHusunColors.current
    val launch = rememberLaunch()
    var notes by remember { mutableStateOf(c.releaseNotes) }
    var status by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { notes.firstOrNull()?.let { c.prefs.lastSeenRelease = it.version } }

    Column(Modifier.fillMaxSize()) {
        HusunTopBar("التحديثات", onBack = { nav.popBackStack() })
        LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("الإصدار المثبّت: ${ar(BuildConfig.VERSION_NAME)}", Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(onClick = {
                        status = "جارٍ التحقق…"
                        launch {
                            Changelog.fetchOnline(BuildConfig.RELEASES_URL)
                                .onSuccess { online ->
                                    notes = Changelog.merge(c.releaseNotes, online)
                                    status = if (online.isEmpty()) "لا توجد إصدارات منشورة بعد" else "تم التحقق"
                                    notes.firstOrNull()?.let { c.prefs.lastSeenRelease = it.version }
                                }
                                .onFailure { status = "تعذّر الاتصال — تُعرض التحديثات المضمّنة في التطبيق" }
                        }
                    }) { Text("تحقّق من الإصدارات") }
                }
                status?.let { Text(it, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary) }
            }
            items(notes, key = { it.version + it.online }) { n -> NoteCard(n, installed = Changelog.versionKey(n.version) == Changelog.versionKey(BuildConfig.VERSION_NAME), hc.gold) }
        }
    }
}

@Composable
private fun NoteCard(n: ReleaseNote, installed: Boolean, accent: androidx.compose.ui.graphics.Color) {
    SectionCard(accent = accent) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("الإصدار ${ar(n.version)}", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            if (installed) Pill("المثبّت", MaterialTheme.colorScheme.primary)
            else if (n.online) Pill("متاح", accent)
        }
        val date = runCatching { Dates.gregorian(LocalDate.parse(n.date)) }.getOrDefault(ar(n.date))
        Text(date, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        n.changes.forEach { Text("• $it", modifier = Modifier.padding(top = 4.dp)) }
        if (n.changes.isEmpty()) Text("—", fontWeight = FontWeight.Light)
    }
}
