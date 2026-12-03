package com.alhusun.khamsa.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.alhusun.khamsa.quran.ar
import com.alhusun.khamsa.ui.HusunTopBar
import com.alhusun.khamsa.ui.LocalContainer
import com.alhusun.khamsa.ui.LocalHusunColors
import com.alhusun.khamsa.ui.SectionCard
import com.alhusun.khamsa.ui.VSpace

/** «مصادر البيانات»: every bundled dataset, its source and licence (all offline, inside the app). */
@Composable
fun DataSourcesScreen(nav: NavHostController) {
    val c = LocalContainer.current
    val hc = LocalHusunColors.current
    Column(Modifier.fillMaxSize()) {
        HusunTopBar("مصادر البيانات", onBack = { nav.popBackStack() })
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("كل البيانات التالية مضمّنة في التطبيق وتعمل دون اتصال. لا يُغيَّر نص القرآن الكريم بأي حال.", color = hc.textSecondary, style = MaterialTheme.typography.bodyMedium)
            Source("نص المصحف", listOf(
                "الرسم العثماني برواية حفص عن عاصم — مجمع الملك فهد لطباعة المصحف الشريف (نص QPC Hafs)، عبر واجهة Quran.com.",
                "الخط: «KFGQPC Uthmanic Hafs» من مجمع الملك فهد.",
            ))
            Source("ترقيم الصفحات والأسطر", listOf(
                "مصحف المدينة: ٦٠٤ صفحات × ١٥ سطرًا (بيانات Quran.com)، ومطابقة بدايات الصفحات لبيانات Tanzil.",
                "أسماء السور ومكان النزول: بيانات Tanzil.net (رخصة CC BY 3.0).",
            ))
            Source("مصحف التجويد الملوّن والنص الإملائي", listOf(
                "نص التجويد المرمَّز والنص الإملائي من واجهة Quran.com (Tanzil / QUL)، ويُعرض التجويد بخط Amiri Quran (رخصة OFL).",
            ))
            Source("التفسير الموضوعي (مصحف التفسير الموضوعي الملون)", listOf(
                "مشتق من «QSAC — Quran Semantic Annotation Corpus» لأحمد بلال (٢٠٢٦)، github.com/dev-ahmadbilal/quran-semantic-annotation-corpus — رخصة CC BY 4.0.",
                "التغييرات: استُخدمت الوسوم الموضوعية لكل آية فقط، وجُمعت الآيات المتتالية في مقاطع بحسب تشابه وسومها، " +
                    "وعناوين المقاطع عربية كُتبت لهذا التطبيق، وصُحّح بعض الحدود والعناوين يدويًا.",
                "عدد المقاطع: ${ar(c.themes.segmentCount)} مقطعًا تغطي ${ar(6236)} آية. التقسيم اجتهادي للمساعدة على الفهم والحفظ، وليس تفسيرًا معتمدًا.",
                "لم تُنسخ حدود أو عناوين أي مصحف مطبوع.",
            ))
            Source("التلاوات", listOf(
                "everyayah.com — تلاوات لكل آية (الافتراضي: الشيخ محمد صديق المنشاوي، مرتّل).",
                "mp3quran.net — قائمة القرّاء وتلاوات السور.",
            ))
            Source("الخطوط", listOf("Cairo (رخصة OFL)، Amiri Quran (رخصة OFL)، KFGQPC Uthmanic Hafs."))
            VSpace(8.dp)
        }
    }
}

@Composable
private fun Source(title: String, lines: List<String>) {
    SectionCard {
        Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
        lines.forEach { Text("• $it", fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp)) }
    }
}
