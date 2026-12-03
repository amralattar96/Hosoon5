package com.alhusun.khamsa

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.alhusun.khamsa.quran.AyahKey
import com.alhusun.khamsa.quran.ar
import com.github.takahirom.roborazzi.captureScreenRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** «مصحف التفسير الموضوعي الملون» on screen (acceptance tests 2, 3, 6, 11). */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = TestHusunApp::class, sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class ThematicMushafTest {
    private val app: HusunApp = ApplicationProvider.getApplicationContext()
    init {
        runBlocking { app.container.db.reset().all() }
        app.container.prefs.theme = 1
        app.container.prefs.mushafEdition = 5
        app.container.prefs.themeLegend = true
        app.container.prefs.themeTintMedium = false
        app.container.prefs.lastPage = 499 // Al-Jathiyah
    }

    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private fun shot(name: String) { rule.waitForIdle(); captureScreenRoboImage("build/outputs/roborazzi/$name.png") }
    private fun waitText(t: String) = rule.waitUntil(30_000) { rule.onAllNodesWithText(t, substring = true).fetchSemanticsNodes().isNotEmpty() }

    @Test fun alJathiyahPageIsTintedWithItsLegend() {
        waitText("اليوم ")
        rule.onAllNodesWithText("المصحف").onFirst().performClick()
        waitText("التفسير الموضوعي")
        val q = runBlocking { app.container.quran() }
        assertEquals(499, app.container.prefs.lastPage)
        shot("40_thematic_499")
        // The legend lists exactly the segments intersecting the page, with Arabic-Indic ranges.
        val onPage = app.container.themes.intersecting(q.pageAyahs(499).map { AyahKey(it.sura, it.ayah) })
        assertTrue(onPage.size >= 2)
        for (t in onPage) {
            rule.onAllNodes(hasText(t.title)).onFirst().performScrollTo()
            assertTrue(t.title, rule.onAllNodesWithText(t.title).fetchSemanticsNodes().isNotEmpty())
        }
        val first = onPage.first { it.sura == 45 }
        assertTrue(rule.onAllNodesWithText("الآيات ${ar(first.from)}–${ar(first.to)}").fetchSemanticsNodes().isNotEmpty())
        // Tapping a legend row highlights that segment; tapping again clears it.
        val row = rule.onAllNodes(hasText(first.title)).onFirst()
        row.performClick(); rule.waitForIdle()
        rule.onAllNodes(androidx.compose.ui.test.isSelectable() and hasText(first.title)).onFirst().assertIsSelected()
        shot("41_thematic_focus")
        rule.onAllNodes(hasText(first.title)).onFirst().performClick(); rule.waitForIdle()
        rule.onAllNodes(androidx.compose.ui.test.isSelectable() and hasText(first.title)).onFirst().assertIsNotSelected()
        // Collapse the legend: only its title and the number of themes remain, remembered for this student.
        rule.onAllNodes(hasContentDescription("طي التفسير الموضوعي") and hasAnyAncestor(hasTestTag("thematic_page_499"))).onFirst().performScrollTo().performClick()
        rule.waitForIdle()
        val pid = runBlocking { app.container.repo.activeProfile()!!.id }
        assertTrue(app.container.prefs.themeLegendCollapsed(pid))
        waitText(ar(onPage.size) + (if (onPage.size in 3..10) " مواضيع" else " موضوع"))
    }

    @Test fun verseSheetSurahThemesAndSearch() {
        waitText("اليوم ")
        rule.onAllNodesWithText("المصحف").onFirst().performClick()
        waitText("التفسير الموضوعي")
        val q = runBlocking { app.container.quran() }
        val th = app.container.themes
        // Tapping a verse opens its sheet with the theme title, range and the theme actions; existing actions stay.
        rule.onAllNodes(hasTestTag("thematic_text") and hasAnyAncestor(hasTestTag("thematic_page_499"))).onLast().performClick()
        waitText("بداية الموضوع")
        for (t in listOf("موضوعات السورة", "ابدأ الحفظ من هنا", "تكرار الآية", "تشغيل من هنا", "تسجيل تلاوتي")) waitText(t)
        shot("43_thematic_sheet")
        // «موضوعات السورة»: Al-Jathiyah's index; picking its last theme opens that theme's first page.
        rule.onAllNodesWithText("موضوعات السورة").onFirst().performClick()
        waitText("موضوعات سورة الجاثية")
        shot("44_thematic_surah_index")
        val last = th.ofSura(45).last()
        rule.onAllNodesWithText(last.title).onFirst().performScrollTo().performClick()
        rule.waitUntil(10_000) { app.container.prefs.lastPage == q.pageOf(45, last.from) }
        // Theme search from the top bar: diacritics/hamza-insensitive, partial.
        rule.onAllNodes(hasContentDescription("البحث في الموضوعات")).onFirst().performClick()
        rule.onAllNodes(hasTestTag("theme_search")).onFirst().performTextInput("اصحاب الكَهف")
        val hit = th.search("أصحاب الكهف").first { it.sura == 18 }
        waitText(hit.title)
        shot("45_thematic_search")
        rule.onAllNodesWithText(hit.title).onFirst().performClick()
        rule.waitUntil(10_000) { app.container.prefs.lastPage == q.pageOf(18, hit.from) }
        // The found theme is highlighted in the legend of its page.
        rule.waitUntil(10_000) {
            rule.onAllNodes(androidx.compose.ui.test.isSelectable() and hasText(hit.title)).fetchSemanticsNodes().any {
                it.config.getOrElse(androidx.compose.ui.semantics.SemanticsProperties.Selected) { false }
            }
        }
    }

    @Test fun startMemorizingFromAVerse() {
        app.container.prefs.lastPage = 300
        waitText("اليوم ")
        rule.onAllNodesWithText("المصحف").onFirst().performClick()
        waitText("التفسير الموضوعي")
        rule.onAllNodes(hasTestTag("thematic_text") and hasAnyAncestor(hasTestTag("thematic_page_300"))).onFirst().performClick()
        rule.onAllNodesWithText("ابدأ الحفظ من هنا").onFirst().performClick()
        // The M12 «نقطة البداية» screen opens on the page before the verse's page, with its preview.
        waitText("نقطة البداية")
        waitText(ar(299))
    }

    @Test fun dataSourcesCreditTheThemeDataset() {
        waitText("اليوم ")
        rule.onAllNodesWithText("المصحف").onFirst().performClick()
        waitText("التفسير الموضوعي")
        rule.onAllNodes(hasContentDescription("المصاحف والقرّاء")).onFirst().performClick()
        waitText("المصاحف")
        rule.onAllNodes(androidx.compose.ui.test.hasScrollToNodeAction()).onFirst()
            .performScrollToNode(hasText("مصادر البيانات"))
        waitText("آيات مظللة حسب الموضوع مع مفتاح ألوان")
        rule.onAllNodesWithText("مصادر البيانات").onFirst().performClick()
        waitText("QSAC")
        waitText("CC BY 4.0")
        waitText(ar(app.container.themes.segmentCount) + " مقطعًا")
        shot("46_data_sources")
    }

    @Test fun nightModeAndMediumTint() {
        app.container.prefs.theme = 2
        app.container.prefs.themeTintMedium = true
        waitText("اليوم ")
        rule.onAllNodesWithText("المصحف").onFirst().performClick()
        waitText("التفسير الموضوعي")
        shot("42_thematic_night")
    }
}
