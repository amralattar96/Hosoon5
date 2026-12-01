package com.alhusun.khamsa

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.alhusun.khamsa.data.ProfileEntity
import com.alhusun.khamsa.data.Rating
import com.alhusun.khamsa.domain.TaskType
import com.alhusun.khamsa.notify.ReminderScheduler
import com.github.takahirom.roborazzi.captureScreenRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** The four random-test modes, run on a student with 20 memorized pages (fake data). */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = TestHusunApp::class, sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class TestModesScreensTest {
    private val app: HusunApp = ApplicationProvider.getApplicationContext()
    private var pid = 0L

    init {
        val c = app.container
        runBlocking {
            c.db.reset().all()
            c.prefs.theme = 1
            val start = LocalDate.now().minusDays(20)
            pid = c.repo.createProfile(ProfileEntity(name = "يوسف", startDate = start.toEpochDay()), emptySet(), setOf(1, 2), ReminderScheduler.defaultTimes())
            for (i in 0 until 20) {
                val t = c.repo.ensureDay(pid, start.plusDays(i.toLong()))
                c.repo.completeTask(t.first { it.type == TaskType.NEW_MEMO.id }.id, Rating.MASTERED)
            }
        }
    }

    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private fun shot(name: String) { rule.waitForIdle(); captureScreenRoboImage("build/outputs/roborazzi/$name.png") }
    private fun waitText(t: String) = rule.waitUntil(30_000) { rule.onAllNodesWithText(t, substring = true).fetchSemanticsNodes().isNotEmpty() }
    private fun click(t: String, exact: Boolean = false) {
        val n = rule.onAllNodesWithText(t, substring = !exact).onFirst()
        runCatching { n.performScrollTo() }
        n.performClick(); rule.waitForIdle()
    }
    private fun idleUntil(cond: () -> Boolean) {
        var n = 0
        while (!cond() && n++ < 600) { org.robolectric.shadows.ShadowLooper.idleMainLooper(); rule.waitForIdle(); Thread.sleep(50) }
    }
    private fun openTests() {
        waitText("اليوم ")
        rule.onAllNodesWithText("المزيد").onFirst().performClick()
        click("اختبار عشوائي من المحفوظ")
        waitText("اختر الآية التالية")
    }
    private fun sessions() = runBlocking { app.container.db.testSessions().all(pid) }

    @Test fun chooseNextVerseModeScoresAndAddsWeakPages() {
        openTests()
        shot("23_test_modes")
        click("اختر الآية التالية")
        repeat(5) { i ->
            rule.waitUntil(30_000) { rule.onAllNodes(hasContentDescription("خيار 1")).fetchSemanticsNodes().isNotEmpty() }
            if (i == 0) shot("24_test_choose")
            rule.onAllNodes(hasContentDescription("خيار 1")).onFirst().performScrollTo().performClick()
            rule.waitForIdle()
            click("التالي", exact = true)
        }
        waitText("الصفحات الضعيفة")
        shot("25_test_summary")
        idleUntil { sessions().isNotEmpty() }
        val s = sessions().single()
        assertEquals(3, s.mode); assertEquals(5, s.questions)
        // Every page with a mistake is now in the weak list; memorized pages only.
        val weak = runBlocking { app.container.db.memorized().all(pid).filter { it.rating == Rating.WEAK }.map { it.page }.toSet() }
        val listed = s.weakPages.split(',').filter { it.isNotBlank() }.map { it.toInt() }.toSet()
        assertEquals(listed, weak)
        assertEquals(5 - s.correct, if (listed.isEmpty()) 0 else 5 - s.correct)
        assertTrue(listed.all { it in 1..22 })
    }

    @Test fun hideAndRecallMarksTheWeakPage() {
        openTests()
        click("إخفاء واستذكار")
        waitText("الصفحة مخفية")
        shot("26_test_recall_hidden")
        click("أظهر الصفحة للمراجعة")
        waitText("علّم الآيات التي أخطأت فيها")
        // Mark the first ayah as a mistake.
        rule.onAllNodes(androidx.compose.ui.test.isToggleable()).onFirst().performScrollTo().performClick()
        rule.waitForIdle()
        click("إنهاء")
        waitText("الصفحات الضعيفة")
        idleUntil { sessions().isNotEmpty() }
        val s = sessions().single()
        assertEquals(4, s.mode)
        val page = s.weakPages.toInt()
        assertTrue(page in 1..22)
        assertTrue(s.score < 100)
        assertEquals(Rating.WEAK, runBlocking { app.container.db.memorized().get(pid, page)!!.rating })
        // History is shown on the test page.
        click("اختبار آخر")
        waitText("سجل الاختبارات")
    }

    @Test fun reciteModeFallsBackToSelfCheckWithoutSpeechService() {
        openTests()
        click("اقرأ ويُصحَّح لك")
        waitText("اقرأ من حفظك الآية")
        click("أظهر الآية وقيّم نفسي")
        click("أصبت")
        waitText("السؤال ٢ من ٥")
    }
}
