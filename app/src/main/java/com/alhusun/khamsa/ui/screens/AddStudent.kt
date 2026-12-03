package com.alhusun.khamsa.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import com.alhusun.khamsa.ui.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.alhusun.khamsa.quran.ar
import com.alhusun.khamsa.ui.HusunTopBar
import com.alhusun.khamsa.ui.LocalContainer
import com.alhusun.khamsa.ui.LocalQuran
import com.alhusun.khamsa.ui.SectionCard
import com.alhusun.khamsa.ui.VSpace
import com.alhusun.khamsa.ui.rememberLaunch

/**
 * Adds another student on this device (e.g. a parent tracking a child). A single short form — the app
 * itself has no intro or first-run wizard: the first student is created silently with the defaults.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddStudentScreen(nav: NavHostController) {
    val c = LocalContainer.current
    val q = LocalQuran.current
    val launch = rememberLaunch()
    var name by remember { mutableStateOf("") }
    val priorJuz = remember { mutableStateListOf<Int>() }
    var knowsFirstPages by remember { mutableStateOf(true) }
    var startText by remember { mutableStateOf("3") }
    var saving by remember { mutableStateOf(false) }

    fun prior(): Set<Int> = priorJuz.flatMap { q.juzPages(it) }.toSet()
    fun suggestedStart(): Int = (3..604).firstOrNull { it !in prior() } ?: 1

    Column(Modifier.fillMaxSize().imePadding()) {
        HusunTopBar("إضافة طالب", onBack = { nav.popBackStack() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionCard {
                OutlinedTextField(name, { name = it }, label = { Text("اسم الطالب") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                VSpace(8.dp)
                Text("الأجزاء التي يحفظها (اختياري):", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..30).forEach { j ->
                        FilterChip(j in priorJuz, {
                            if (j in priorJuz) priorJuz.remove(j) else priorJuz.add(j)
                            startText = suggestedStart().toString()
                        }, label = { Text(ar(j)) })
                    }
                }
                VSpace(8.dp)
                OutlinedTextField(startText, { startText = it.filter(Char::isDigit).take(3) }, label = { Text("صفحة البدء") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(),
                    supportingText = { startText.toIntOrNull()?.takeIf { it in 1..604 }?.let { Text(q.pageLabel(it)) } })
                if (startText == "3") Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { knowsFirstPages = !knowsFirstPages }) {
                    Checkbox(knowsFirstPages, { knowsFirstPages = it })
                    Text("يحفظ الفاتحة وأول البقرة (ص ١ و٢)")
                }
                Text("يُطبَّق مصحف المدينة وتلاوة الشيخ المنشاوي وخطة الكتاب افتراضيًا، ويمكن تعديل الأوراد لاحقًا من «المزيد».", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Button(
            enabled = !saving && name.isNotBlank() && (startText.toIntOrNull() ?: 0) in 1..604,
            onClick = {
                saving = true
                launch {
                    val start = startText.toInt()
                    val base = if (knowsFirstPages && start == 3) setOf(1, 2) else emptySet()
                    val pid = c.repo.createDefaultProfile(name.trim(), start, prior(), base)
                    c.repo.ensureDay(pid)
                    c.scheduler.rescheduleAll()
                    nav.popBackStack("home", false)
                }
            },
            modifier = Modifier.fillMaxWidth().padding(16.dp),
        ) { Text("إضافة") }
    }
}

@Composable
fun Choice(text: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(12.dp))
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .clickable(onClick = onClick).padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected, onClick)
        Text(text)
    }
}
