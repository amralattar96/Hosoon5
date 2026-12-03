package com.alhusun.khamsa.focus

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.alhusun.khamsa.MainActivity
import com.alhusun.khamsa.container
import com.alhusun.khamsa.quran.ar
import com.alhusun.khamsa.ui.HusunTheme
import kotlinx.coroutines.delay

/** Shown instead of a blocked app during a focus session. */
class BlockActivity : ComponentActivity() {
    companion object { const val EXTRA_PACKAGE = "pkg" }

    private fun goHome() = startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)).also { finish() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) { override fun handleOnBackPressed() = goHome() })
        val prefs = container.prefs
        setContent {
            HusunTheme(prefs.theme) {
                var left by remember { mutableLongStateOf(prefs.focusEndAt - System.currentTimeMillis()) }
                LaunchedEffect(Unit) { while (left > 0) { delay(1000); left = prefs.focusEndAt - System.currentTimeMillis() } ; finish() }
                Box(Modifier.fillMaxSize().background(com.alhusun.khamsa.ui.HusunPalette.GreenDark), contentAlignment = Alignment.Center) {
                    com.alhusun.khamsa.ui.StarWatermark(Modifier.fillMaxSize())
                    Column(Modifier.padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text("وضع التركيز مفعّل", style = MaterialTheme.typography.headlineMedium, color = com.alhusun.khamsa.ui.HusunPalette.GoldLight)
                        Text("هذا التطبيق مقفل الآن حتى تنتهي جلسة الحفظ.\n«وَرَتِّلِ الْقُرْآنَ تَرْتِيلًا»", color = com.alhusun.khamsa.ui.HusunPalette.Cream, textAlign = TextAlign.Center)
                        val m = (left.coerceAtLeast(0) + 59_999) / 60_000
                        Text("بقي ${ar(m)} دقيقة", color = com.alhusun.khamsa.ui.HusunPalette.Cream, style = MaterialTheme.typography.titleLarge)
                        Button(onClick = {
                            startActivity(Intent(this@BlockActivity, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)); finish()
                        }, Modifier.fillMaxWidth()) { Text("العودة إلى الحصون الخمسة") }
                        OutlinedButton(onClick = { goHome() }, Modifier.fillMaxWidth()) { Text("الشاشة الرئيسية", color = com.alhusun.khamsa.ui.HusunPalette.Cream) }
                        Text("يمكن إنهاء الجلسة مبكرًا من داخل التطبيق فقط: المزيد ← وضع التركيز. الهاتف والرسائل والمنبّه والإعدادات تعمل دائمًا.",
                            color = com.alhusun.khamsa.ui.HusunPalette.Cream.copy(alpha = 0.85f), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}
