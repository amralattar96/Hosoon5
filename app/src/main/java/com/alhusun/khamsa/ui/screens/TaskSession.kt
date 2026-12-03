package com.alhusun.khamsa.ui.screens

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.alhusun.khamsa.data.TaskStatus
import com.alhusun.khamsa.domain.TaskType
import com.alhusun.khamsa.quran.ar
import com.alhusun.khamsa.share.Chime
import com.alhusun.khamsa.ui.Cairo
import com.alhusun.khamsa.ui.MushafOrnament
import com.alhusun.khamsa.ui.FortressBadge
import com.alhusun.khamsa.ui.HusunTopBar
import com.alhusun.khamsa.ui.LocalCelebrate
import com.alhusun.khamsa.ui.LocalContainer
import com.alhusun.khamsa.ui.LocalHusunColors
import com.alhusun.khamsa.ui.LocalProfile
import com.alhusun.khamsa.ui.LocalQuran
import com.alhusun.khamsa.ui.ProgressRing
import com.alhusun.khamsa.ui.SectionCard
import com.alhusun.khamsa.ui.VSpace
import com.alhusun.khamsa.ui.openMushaf
import com.alhusun.khamsa.ui.rememberLaunch
import kotlinx.coroutines.delay

@Composable
fun TaskSessionScreen(nav: NavHostController, taskId: Long) {
    val c = LocalContainer.current
    val q = LocalQuran.current
    val p = LocalProfile.current
    val hc = LocalHusunColors.current
    val launch = rememberLaunch()
    val celebrate = LocalCelebrate.current
    val context = LocalContext.current
    val task by remember(taskId) { c.db.tasks().observe(taskId) }.collectAsState(initial = null)
    val audio by c.audio.state.collectAsState()
    val t = task ?: run { HusunTopBar("المهمة", onBack = { nav.popBackStack() }); return }
    val type = TaskType.of(t.type)
    val totalMs = t.minutes * 60_000L

    var remaining by rememberSaveable(taskId) { mutableStateOf(totalMs) }
    var running by rememberSaveable(taskId) { mutableStateOf(false) }
    var endAt by rememberSaveable(taskId) { mutableStateOf(0L) }
    var finished by rememberSaveable(taskId) { mutableStateOf(false) }
    var rate by remember { mutableStateOf(false) }

    val view = LocalView.current
    DisposableEffect(running) {
        view.keepScreenOn = running
        onDispose { view.keepScreenOn = false }
    }
    LaunchedEffect(running) {
        while (running) {
            remaining = (endAt - System.currentTimeMillis()).coerceAtLeast(0)
            if (remaining == 0L) {
                running = false; finished = true
                Chime.play(); vibrate(context)
            }
            delay(250)
        }
    }

    Column(Modifier.fillMaxSize()) {
        HusunTopBar(type.title, onBack = { nav.popBackStack() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FortressBadge(type.fortress, hc.fortress[type.fortress - 1])
                Text(com.alhusun.khamsa.domain.FORTRESS_NAMES[type.fortress]!!, modifier = Modifier.padding(start = 8.dp), style = MaterialTheme.typography.titleMedium)
            }
            VSpace(16.dp)
            ProgressRing(if (totalMs == 0L) 0f else remaining.toFloat() / totalMs, Modifier.size(230.dp), color = hc.fortress[type.fortress - 1], stroke = 14.dp) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val s = (remaining + 999) / 1000
                    Text(ar("%02d:%02d".format(s / 60, s % 60)), fontFamily = Cairo, fontSize = 52.sp, fontWeight = FontWeight.Bold)
                    Text(if (finished) "انتهى الوقت" else "من ${ar(t.minutes)} دقيقة", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            VSpace(12.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = { running = false; remaining = totalMs; finished = false }) { Icon(Icons.Outlined.Refresh, "إعادة") }
                LargeFloatingActionButton(onClick = {
                    if (running) { running = false } else {
                        if (remaining == 0L) remaining = totalMs
                        endAt = System.currentTimeMillis() + remaining; finished = false; running = true
                    }
                }, containerColor = hc.fortress[type.fortress - 1], contentColor = androidx.compose.ui.graphics.Color.White) {
                    Icon(if (running) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, if (running) "إيقاف مؤقت" else "ابدأ المؤقت")
                }
            }
            VSpace(16.dp)
            SectionCard {
                Text("المطلوب اليوم", style = MaterialTheme.typography.titleMedium)
                describe(q, t, p).forEach { Text(it) }
            }
            VSpace(12.dp)
            val ayahs = remember(t.id) { taskAyahs(q, t) }
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = { nav.openMushaf(firstPage(t), t.id) }, Modifier.fillMaxWidth()) {
                    Icon(Icons.AutoMirrored.Outlined.MenuBook, null); Text("  افتح في المصحف")
                }
                when (type) {
                    TaskType.NIGHTLY_PREP -> {
                        FilledTonalButton(onClick = { // The book specifies Sheikh Al-Minshawi for nightly preparation.
                            c.audio.play(ayahs, com.alhusun.khamsa.audio.Reciters.DEFAULT, "التحضير الليلي — ${ar(p.nightlyListenTimes)} مرات", repeatAll = p.nightlyListenTimes, speed = c.prefs.playbackSpeed) }, Modifier.fillMaxWidth()) {
                            Icon(Icons.Outlined.Repeat, null); Text("  استمع ${ar(p.nightlyListenTimes)} مرات (المنشاوي)")
                        }
                    }
                    TaskType.LISTENING -> FilledTonalButton(onClick = { c.audio.play(ayahs, p.reciter, hizbRunLabel(t.extra, maxOf(1, t.extra2)), speed = c.prefs.playbackSpeed) }, Modifier.fillMaxWidth()) {
                        Icon(Icons.Outlined.Headphones, null); Text("  تشغيل " + hizbRunLabel(t.extra, maxOf(1, t.extra2)))
                    }
                    TaskType.READING -> {}
                    else -> FilledTonalButton(onClick = { c.audio.play(ayahs, p.reciter, type.title, speed = c.prefs.playbackSpeed) }, Modifier.fillMaxWidth()) {
                        Icon(Icons.Outlined.Headphones, null); Text("  استمع للتلاوة")
                    }
                }
                if (type == TaskType.NEW_MEMO || type == TaskType.PRE_PREP || type == TaskType.NEAR_REVIEW || type == TaskType.WEAK_REVIEW) {
                    FilledTonalButton(onClick = { nav.navigate("recordings?page=${firstPage(t)}") }, Modifier.fillMaxWidth()) {
                        Icon(Icons.Outlined.Mic, null); Text("  سجّل تلاوتك واستمع لنطقك")
                    }
                }
                if (audio.active) {
                    AudioMiniBar(audio, onToggle = { c.audio.toggle() }, onStop = { c.audio.stop() })
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(16.dp)) {
            if (t.status == TaskStatus.DONE) {
                OutlinedButton(onClick = { launch { c.repo.undoTask(t.id) } }, Modifier.fillMaxWidth()) { Text("تمّت ✓ — تراجع") }
            } else {
                Button(
                    onClick = {
                        running = false
                        if (type == TaskType.NEW_MEMO) rate = true
                        else launch { celebrate(c.repo.completeTask(t.id)); nav.popBackStack() }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = hc.done),
                ) { Text("تمّت المهمة ✓", fontSize = 18.sp) }
            }
        }
    }
    if (rate) RatingDialog(onDismiss = { rate = false }) { r ->
        rate = false
        launch { celebrate(c.repo.completeTask(t.id, r)); nav.popBackStack() }
    }
}

private fun vibrate(context: Context) {
    val v: Vibrator? = if (Build.VERSION.SDK_INT >= 31) context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    else @Suppress("DEPRECATION") context.getSystemService(Vibrator::class.java)
    v?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 300, 200, 300), -1))
}
