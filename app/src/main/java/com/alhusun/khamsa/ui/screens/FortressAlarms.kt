package com.alhusun.khamsa.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.alhusun.khamsa.data.FortressAlarmEntity
import com.alhusun.khamsa.domain.FORTRESS_NAMES
import com.alhusun.khamsa.ui.FortressBadge
import com.alhusun.khamsa.ui.HusunTopBar
import com.alhusun.khamsa.ui.LocalContainer
import com.alhusun.khamsa.ui.LocalHusunColors
import com.alhusun.khamsa.ui.LocalProfile
import com.alhusun.khamsa.ui.SectionCard
import com.alhusun.khamsa.ui.rememberLaunch

fun defaultFortressAlarm(pid: Long, f: Int) = FortressAlarmEntity(
    profileId = pid, fortress = f, enabled = false,
    minuteOfDay = when (f) { 1 -> 7 * 60; 2 -> 21 * 60 + 30; 3 -> 17 * 60 + 30; 4 -> 16 * 60; else -> 6 * 60 },
    label = "حان وقت " + FORTRESS_NAMES[f]!!.substringAfter(": "),
)

/** "منبّهات الحصون": the student's own alarm for each fortress (time, label, on/off). */
@Composable
fun FortressAlarmsScreen(nav: NavHostController) {
    val c = LocalContainer.current
    val p = LocalProfile.current
    val hc = LocalHusunColors.current
    val launch = rememberLaunch()
    val stored by remember(p.id) { c.db.fortressAlarms().observe(p.id) }.collectAsState(initial = null)
    val drafts = remember { mutableStateMapOf<Int, FortressAlarmEntity>() }
    var picking by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(stored) {
        val s = stored ?: return@LaunchedEffect
        val by = s.associateBy { it.fortress }
        for (f in 1..5) drafts[f] = by[f] ?: defaultFortressAlarm(p.id, f)
    }

    Column(Modifier.fillMaxSize()) {
        HusunTopBar("منبّهات الحصون", onBack = { nav.popBackStack() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("اضبط منبّهًا خاصًّا لكل حصن في الوقت الذي يناسبك. يرنّ في وقته حتى والتطبيق مغلق وبعد إعادة تشغيل الهاتف، وعند الضغط عليه يفتح مهمة ذلك الحصن. لا يرنّ إذا أنجزت مهام الحصن.",
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            for (f in 1..5) {
                val a = drafts[f] ?: continue
                SectionCard(accent = hc.fortress[f - 1]) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FortressBadge(f, hc.fortress[f - 1])
                        Text(FORTRESS_NAMES[f]!!, Modifier.weight(1f).padding(horizontal = 8.dp), style = MaterialTheme.typography.titleMedium)
                        Switch(a.enabled, { drafts[f] = a.copy(enabled = it) })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("الوقت: ${hhmm(a.minuteOfDay)}", Modifier.weight(1f))
                        OutlinedButton(onClick = { picking = f }) { Text("تغيير الوقت") }
                    }
                    OutlinedTextField(a.label, { drafts[f] = a.copy(label = it.take(60)) }, label = { Text("عنوان المنبّه") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            }
            ExactAlarmButton()
        }
        Button(onClick = {
            launch {
                drafts.values.forEach { c.db.fortressAlarms().upsert(it) }
                c.scheduler.rescheduleFortressAlarms()
                nav.popBackStack()
            }
        }, Modifier.fillMaxWidth().padding(16.dp)) { Text("حفظ المنبّهات") }
    }
    picking?.let { f ->
        val a = drafts[f]!!
        TimePickDialog(a.minuteOfDay, onDismiss = { picking = null }) { m -> drafts[f] = a.copy(minuteOfDay = m); picking = null }
    }
}
